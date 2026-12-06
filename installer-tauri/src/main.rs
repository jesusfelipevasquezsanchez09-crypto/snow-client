#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

mod shortcut;

use std::io::{Read, Seek, SeekFrom};
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::Mutex;
use std::time::{Duration, Instant};

use anyhow::{bail, Context, Result};
use serde_json::{json, Value};
use tauri::webview::Color;
use tauri::{AppHandle, Emitter, Manager, WebviewUrl, WebviewWindowBuilder};

const APP_EXE: &str = "Snow Client.exe";
const MAGIC: &[u8; 8] = b"SNOWPAY1";
const AUMID: &str = "cc.snow.client";

const BRIDGE: &str = r#"(function(){
  var T = window.__TAURI_INTERNALS__; if (!T || window.setup) return;
  var cbs = [];
  T.invoke('plugin:event|listen', { event: 'setup:event', target: { kind: 'Any' }, handler: T.transformCallback(function (e) {
    var p = e.payload || {}; cbs.forEach(function (cb) { try { cb(p.n, p.d); } catch (x) { console.error(x); } });
  }) });
  window.setup = Object.freeze({
    start: function (o) { return T.invoke('setup_start', { opts: o || {} }); },
    play: function () { return T.invoke('setup_play'); },
    close: function () { return T.invoke('setup_window', { action: 'close' }); },
    minimize: function () { return T.invoke('setup_window', { action: 'min' }); },
    on: function (cb) { if (typeof cb === 'function') cbs.push(cb); }
  });
  document.addEventListener('mousedown', function (e) {
    if (e.button !== 0) return;
    for (var n = e.target; n && n.nodeType === 1; n = n.parentElement) {
      var r = getComputedStyle(n).getPropertyValue('-webkit-app-region');
      if (r === 'no-drag') return;
      if (r === 'drag') { e.preventDefault(); T.invoke('setup_window', { action: 'drag' }); return; }
    }
  }, true);
})();"#;

static BUSY: AtomicBool = AtomicBool::new(false);
static RESULT: Mutex<Option<PathBuf>> = Mutex::new(None);

fn test_mode() -> bool {
    std::env::var_os("SNOW_INSTALL_TEST").is_some()
}

fn env_dir(var: &str, fallback: impl FnOnce() -> PathBuf) -> PathBuf {
    std::env::var_os(var)
        .map(PathBuf::from)
        .unwrap_or_else(fallback)
}

fn install_dir() -> PathBuf {
    env_dir("SNOW_INSTALL_DIR", || {
        env_dir("LOCALAPPDATA", || PathBuf::from("."))
            .join("Programs")
            .join("Snow Client")
    })
}

fn reg_key() -> &'static str {
    if test_mode() {
        r"Software\Microsoft\Windows\CurrentVersion\Uninstall\SnowClientTest"
    } else {
        r"Software\Microsoft\Windows\CurrentVersion\Uninstall\SnowClient"
    }
}

fn log(msg: &str) {
    use std::io::Write;
    let f = std::env::temp_dir().join("snow-setup-install.log");
    if let Ok(mut file) = std::fs::OpenOptions::new()
        .create(true)
        .append(true)
        .open(f)
    {
        let _ = writeln!(file, "{msg}");
    }
}

fn send(app: &AppHandle, n: &str, d: Value) {
    let _ = app.emit_to("main", "setup:event", json!({ "n": n, "d": d }));
}

struct Slice {
    f: std::fs::File,
    start: u64,
    len: u64,
    pos: u64,
}
impl Read for Slice {
    fn read(&mut self, buf: &mut [u8]) -> std::io::Result<usize> {
        let left = self.len.saturating_sub(self.pos);
        if left == 0 {
            return Ok(0);
        }
        let n = (buf.len() as u64).min(left) as usize;
        self.f.seek(SeekFrom::Start(self.start + self.pos))?;
        let r = self.f.read(&mut buf[..n])?;
        self.pos += r as u64;
        Ok(r)
    }
}
impl Seek for Slice {
    fn seek(&mut self, to: SeekFrom) -> std::io::Result<u64> {
        let p = match to {
            SeekFrom::Start(p) => p as i64,
            SeekFrom::End(d) => self.len as i64 + d,
            SeekFrom::Current(d) => self.pos as i64 + d,
        };
        if p < 0 {
            return Err(std::io::Error::new(
                std::io::ErrorKind::InvalidInput,
                "posición negativa",
            ));
        }
        self.pos = p as u64;
        Ok(self.pos)
    }
}

fn payload() -> Result<zip::ZipArchive<std::io::BufReader<Slice>>> {
    let (f, start, len) = if let Some(p) = std::env::var_os("SNOW_INSTALL_PAYLOAD") {
        let f = std::fs::File::open(p)?;
        let len = f.metadata()?.len();
        (f, 0, len)
    } else {
        let mut f = std::fs::File::open(std::env::current_exe()?)?;
        let total = f.metadata()?.len();
        if total < 16 {
            bail!("El instalador está dañado (sin paquete)");
        }
        f.seek(SeekFrom::Start(total - 16))?;
        let mut tail = [0u8; 16];
        f.read_exact(&mut tail)?;
        if &tail[8..] != MAGIC {
            bail!(
                "El instalador está dañado: falta el paquete de Snow Client. Descárgalo de nuevo."
            );
        }
        let len = u64::from_le_bytes(tail[..8].try_into()?);
        if len + 16 > total {
            bail!("El instalador está dañado (tamaño del paquete)");
        }
        (f, total - 16 - len, len)
    };
    let reader = std::io::BufReader::with_capacity(
        1 << 20,
        Slice {
            f,
            start,
            len,
            pos: 0,
        },
    );
    Ok(zip::ZipArchive::new(reader)?)
}

fn close_running(dir: &Path) {
    use windows::Win32::Foundation::CloseHandle;
    use windows::Win32::System::Diagnostics::ToolHelp::{
        CreateToolhelp32Snapshot, Process32FirstW, Process32NextW, PROCESSENTRY32W,
        TH32CS_SNAPPROCESS,
    };
    use windows::Win32::System::Threading::{
        OpenProcess, QueryFullProcessImageNameW, TerminateProcess, PROCESS_NAME_WIN32,
        PROCESS_QUERY_LIMITED_INFORMATION, PROCESS_TERMINATE,
    };
    let want = dir.to_string_lossy().to_lowercase();
    unsafe {
        let Ok(snap) = CreateToolhelp32Snapshot(TH32CS_SNAPPROCESS, 0) else {
            return;
        };
        let mut e = PROCESSENTRY32W {
            dwSize: std::mem::size_of::<PROCESSENTRY32W>() as u32,
            ..Default::default()
        };
        let mut ok = Process32FirstW(snap, &mut e).is_ok();
        while ok {
            if let Ok(h) = OpenProcess(
                PROCESS_QUERY_LIMITED_INFORMATION | PROCESS_TERMINATE,
                false,
                e.th32ProcessID,
            ) {
                let mut buf = [0u16; 1024];
                let mut n = buf.len() as u32;
                if QueryFullProcessImageNameW(
                    h,
                    PROCESS_NAME_WIN32,
                    windows::core::PWSTR(buf.as_mut_ptr()),
                    &mut n,
                )
                .is_ok()
                {
                    let path = String::from_utf16_lossy(&buf[..n as usize]).to_lowercase();
                    if path.starts_with(&want) && path.ends_with(".exe") {
                        log(&format!("cerrando {path}"));
                        let _ = TerminateProcess(h, 0);
                    }
                }
                let _ = CloseHandle(h);
            }
            ok = Process32NextW(snap, &mut e).is_ok();
        }
        let _ = CloseHandle(snap);
    }
}

fn remove_old(dir: &Path) {
    if !dir.exists() {
        return;
    }
    let stamp = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.as_millis())
        .unwrap_or(0);
    let trash = PathBuf::from(format!("{}.old-{stamp}", dir.display()));
    for _ in 0..10 {
        if std::fs::rename(dir, &trash).is_ok() {
            std::thread::spawn(move || {
                let _ = std::fs::remove_dir_all(&trash);
            });
            return;
        }
        std::thread::sleep(Duration::from_millis(300));
    }
    let _ = std::fs::remove_dir_all(dir);
}

fn extract(dir: &Path, mut progress: impl FnMut(f64)) -> Result<()> {
    let mut z = payload()?;
    let total: u64 = (0..z.len())
        .filter_map(|i| z.by_index_raw(i).ok().map(|e| e.size()))
        .sum();
    let mut done = 0u64;
    let mut last = Instant::now();
    let mut buf = vec![0u8; 1 << 20];
    for i in 0..z.len() {
        let mut e = z.by_index(i)?;
        let Some(rel) = e.enclosed_name() else {
            bail!("Ruta inválida en el paquete: {}", e.name())
        };
        let out = dir.join(rel);
        if e.is_dir() {
            std::fs::create_dir_all(&out)?;
            continue;
        }
        if let Some(p) = out.parent() {
            std::fs::create_dir_all(p)?;
        }
        let mut w = std::io::BufWriter::with_capacity(
            1 << 20,
            std::fs::File::create(&out)
                .with_context(|| format!("no se pudo crear {}", out.display()))?,
        );
        loop {
            let n = e.read(&mut buf)?;
            if n == 0 {
                break;
            }
            std::io::Write::write_all(&mut w, &buf[..n])?;
            done += n as u64;
            if last.elapsed() > Duration::from_millis(60) {
                last = Instant::now();
                progress(if total > 0 {
                    done as f64 / total as f64
                } else {
                    1.0
                });
            }
        }
    }
    progress(1.0);
    Ok(())
}

fn dir_size(d: &Path) -> u64 {
    std::fs::read_dir(d)
        .map(|rd| {
            rd.flatten()
                .map(|e| {
                    let p = e.path();
                    if p.is_dir() {
                        dir_size(&p)
                    } else {
                        e.metadata().map(|m| m.len()).unwrap_or(0)
                    }
                })
                .sum()
        })
        .unwrap_or(0)
}

fn install(app: &AppHandle, opts: &Value) -> Result<PathBuf> {
    let prog = |p: f64| send(app, "progress", json!(p.clamp(0.0, 1.0)));
    let step = |s: &str| send(app, "step", json!(s));
    let dir = install_dir();
    log(&format!(
        "inicio dir={} prueba={}",
        dir.display(),
        test_mode()
    ));

    step("prepare");
    prog(0.02);
    if let Some(v) = opts["terms"].as_str().filter(|v| !v.is_empty()) {
        let ud = if test_mode() {
            std::env::var_os("SNOW_USERDATA").map(PathBuf::from)
        } else {
            std::env::var_os("APPDATA").map(|a| PathBuf::from(a).join("snow-client"))
        };
        if let Some(ud) = ud {
            let _ = std::fs::create_dir_all(&ud);
            let _ = std::fs::write(
                ud.join("terms.json"),
                json!({ "version": v, "at": now_iso_secs(), "from": "installer" }).to_string(),
            );
        }
    }
    close_running(&dir);
    remove_old(&dir);
    std::fs::create_dir_all(&dir)?;
    prog(0.05);

    step("extract");
    extract(&dir, |f| prog(0.05 + 0.81 * f))?;
    let exe = dir.join(APP_EXE);
    if !exe.exists() {
        bail!("El paquete no contiene {APP_EXE}");
    }
    log("extracción lista");

    step("shortcuts");
    prog(0.88);
    let (desktop, start_menu) = if test_mode() {
        (
            dir.join("_prueba")
                .join("Escritorio")
                .join("Snow Client.lnk"),
            dir.join("_prueba").join("Inicio").join("Snow Client.lnk"),
        )
    } else {
        let user = env_dir("USERPROFILE", || PathBuf::from("."));
        let appdata = env_dir("APPDATA", || PathBuf::from("."));
        (
            shortcut::desktop_dir()
                .unwrap_or(user.join("Desktop"))
                .join("Snow Client.lnk"),
            appdata
                .join("Microsoft")
                .join("Windows")
                .join("Start Menu")
                .join("Programs")
                .join("Snow Client.lnk"),
        )
    };
    let uninstall = dir.join("uninstall.cmd");
    std::fs::write(&uninstall, [
        "@echo off".to_string(),
        format!("powershell -NoProfile -Command \"Get-Process | Where-Object {{ $_.Path -like '{}\\*' }} | Stop-Process -Force\" >nul 2>&1", dir.display()),
        format!("del \"{}\" >nul 2>&1", desktop.display()),
        format!("del \"{}\" >nul 2>&1", start_menu.display()),
        format!("reg delete \"HKCU\\{}\" /f >nul 2>&1", reg_key()),
        if test_mode() {
            "rem (prueba) no se toca el inicio con Windows".to_string()
        } else {
            format!("reg delete \"HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run\" /v {AUMID} /f >nul 2>&1")
        },
        "rem los datos del jugador (%APPDATA%\\snow-client y %APPDATA%\\.snowclient) no se borran".to_string(),
        format!("start \"\" /min cmd /c \"ping -n 3 127.0.0.1 >nul & rmdir /s /q \"{}\"\"", dir.display()),
        "exit".to_string(),
    ].join("\r\n"))?;
    let desktop_on = opts["desktop"].as_bool() != Some(false);
    if !desktop_on {
        let _ = std::fs::remove_file(&desktop);
    }
    let links: Vec<&PathBuf> = if desktop_on {
        vec![&desktop, &start_menu]
    } else {
        vec![&start_menu]
    };
    for lnk in links {
        if let Some(p) = lnk.parent() {
            let _ = std::fs::create_dir_all(p);
        }
        if let Err(e) = shortcut::create(lnk, &exe, &dir, AUMID) {
            log(&format!("acceso directo {} falló: {e:#}", lnk.display()));
        }
    }
    prog(0.94);

    step("register");
    let hkcu = winreg::RegKey::predef(winreg::enums::HKEY_CURRENT_USER);
    let (key, _) = hkcu.create_subkey(reg_key())?;
    let version = app.package_info().version.to_string();
    key.set_value("DisplayName", &"Snow Client")?;
    key.set_value("DisplayVersion", &version)?;
    key.set_value("Publisher", &"SnowMC Network")?;
    key.set_value("DisplayIcon", &exe.display().to_string())?;
    key.set_value("InstallLocation", &dir.display().to_string())?;
    key.set_value(
        "UninstallString",
        &format!("cmd /c \"{}\"", uninstall.display()),
    )?;
    key.set_value("NoModify", &1u32)?;
    key.set_value("NoRepair", &1u32)?;
    key.set_value("EstimatedSize", &((dir_size(&dir) / 1024) as u32))?;
    prog(1.0);
    log("instalación completa");
    Ok(exe)
}

fn now_iso_secs() -> String {
    let s = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.as_secs())
        .unwrap_or(0);
    format!("{s}")
}

#[tauri::command]
fn setup_start(app: AppHandle, opts: Value) {
    if BUSY.swap(true, Ordering::SeqCst) {
        return;
    }
    std::thread::spawn(move || match install(&app, &opts) {
        Ok(exe) => {
            let dir = exe.parent().map(Path::to_path_buf).unwrap_or_default();
            if let Ok(mut r) = RESULT.lock() {
                *r = Some(exe);
            }
            send(&app, "done", json!({ "dir": dir.display().to_string() }));
        }
        Err(e) => {
            BUSY.store(false, Ordering::SeqCst);
            log(&format!("ERROR {e:#}"));
            send(&app, "error", json!(e.to_string()));
        }
    });
}

#[tauri::command]
fn setup_play(app: AppHandle) {
    if let Some(exe) = RESULT.lock().ok().and_then(|r| r.clone()) {
        let mut cmd = std::process::Command::new(&exe);
        if let Some(d) = exe.parent() {
            cmd.current_dir(d);
        }
        {
            use std::os::windows::process::CommandExt;
            cmd.creation_flags(0x0000_0008 | 0x0000_0200);
        }
        let _ = cmd.spawn();
    }
    std::thread::spawn(move || {
        std::thread::sleep(Duration::from_millis(400));
        app.exit(0);
    });
}

#[tauri::command]
fn setup_window(app: AppHandle, action: String) {
    let Some(w) = app.get_webview_window("main") else {
        return;
    };
    match action.as_str() {
        "close" => app.exit(0),
        "min" => {
            let _ = w.minimize();
        }
        "drag" => {
            let _ = w.start_dragging();
        }
        _ => {}
    }
}

fn message(text: &str, ask: bool) -> bool {
    use windows::core::HSTRING;
    use windows::Win32::UI::WindowsAndMessaging::{
        MessageBoxW, IDOK, IDYES, MB_ICONERROR, MB_ICONINFORMATION, MB_OK, MB_YESNO,
    };
    let flags = if ask {
        MB_YESNO | MB_ICONINFORMATION
    } else {
        MB_OK | MB_ICONERROR
    };
    let r = unsafe {
        MessageBoxW(
            None,
            &HSTRING::from(text),
            &HSTRING::from("Snow Client Setup"),
            flags,
        )
    };
    r == IDYES || r == IDOK
}

fn webview2_installed() -> bool {
    use winreg::enums::{HKEY_CURRENT_USER, HKEY_LOCAL_MACHINE};
    const ID: &str = r"Microsoft\EdgeUpdate\Clients\{F3017226-FE2A-4295-8BDF-00C3A9A7E4C5}";
    let keys = [
        (HKEY_LOCAL_MACHINE, format!(r"SOFTWARE\WOW6432Node\{ID}")),
        (HKEY_LOCAL_MACHINE, format!(r"SOFTWARE\{ID}")),
        (HKEY_CURRENT_USER, format!(r"Software\{ID}")),
    ];
    keys.iter().any(|(root, path)| {
        winreg::RegKey::predef(*root)
            .open_subkey(path)
            .and_then(|k| k.get_value::<String, _>("pv"))
            .is_ok_and(|v| !v.is_empty() && v != "0.0.0.0")
    })
}

fn hidden_cmd(exe: &str) -> std::process::Command {
    use std::os::windows::process::CommandExt;
    let mut c = std::process::Command::new(exe);
    c.creation_flags(0x0800_0000);
    c
}

fn ensure_webview2() -> bool {
    let force = test_mode() && std::env::var_os("SNOW_FORCE_WEBVIEW2").is_some();
    if webview2_installed() && !force {
        return true;
    }
    log("WebView2 no está instalado");
    if !force
        && !message(
            "Snow Client necesita Microsoft Edge WebView2, un componente gratuito de Windows.

¿Descargarlo e instalarlo ahora? (tarda menos de un minuto)",
            true,
        )
    {
        return false;
    }
    let file = std::env::temp_dir().join("MicrosoftEdgeWebview2Setup.exe");
    let _ = std::fs::remove_file(&file);
    let got = hidden_cmd("curl.exe")
        .args(["-fsSL", "--retry", "3", "-o"])
        .arg(&file)
        .arg("https://go.microsoft.com/fwlink/p/?LinkId=2124703")
        .status()
        .is_ok_and(|s| s.success())
        && file.exists();
    let signed = got
        && hidden_cmd("powershell.exe")
            .args(["-NoProfile", "-Command"])
            .arg(format!(
                "$s = Get-AuthenticodeSignature -LiteralPath '{}'; if ($s.Status -eq 'Valid' -and $s.SignerCertificate.Subject -like '*O=Microsoft Corporation*') {{ exit 0 }} else {{ exit 1 }}",
                file.display()
            ))
            .status()
            .is_ok_and(|s| s.success());
    log(&format!(
        "WebView2: descargado={got} firma_microsoft={signed}"
    ));
    if signed {
        let ok = hidden_cmd(&file.to_string_lossy())
            .args(["/silent", "/install"])
            .status()
            .is_ok_and(|s| s.success());
        log(&format!("WebView2: instalador terminó ok={ok}"));
    }
    let _ = std::fs::remove_file(&file);
    if webview2_installed() {
        return true;
    }
    message(
        "No se pudo instalar Microsoft Edge WebView2.

Descárgalo desde https://go.microsoft.com/fwlink/p/?LinkId=2124703 (Microsoft), instálalo y vuelve a abrir este instalador.",
        false,
    );
    false
}

fn main() {
    let _ = std::fs::write(std::env::temp_dir().join("snow-setup-install.log"), "");
    if !ensure_webview2() {
        return;
    }
    tauri::Builder::default()
        .plugin(tauri_plugin_single_instance::init(|app, _, _| {
            if let Some(w) = app.get_webview_window("main") {
                let _ = w.unminimize();
                let _ = w.set_focus();
            }
        }))
        .invoke_handler(tauri::generate_handler![
            setup_start,
            setup_play,
            setup_window
        ])
        .setup(|app| {
            let w = WebviewWindowBuilder::new(app, "main", WebviewUrl::App("index.html".into()))
                .title("Snow Client Setup")
                .inner_size(760.0, 460.0)
                .resizable(false)
                .maximizable(false)
                .decorations(false)
                .center()
                .background_color(Color(5, 13, 24, 255))
                .initialization_script(BRIDGE)
                .build()?;
            if let Some(icon) = app.default_window_icon().cloned() {
                let _ = w.set_icon(icon);
            }
            Ok(())
        })
        .run(tauri::generate_context!())
        .expect("no se pudo abrir el instalador");
}
