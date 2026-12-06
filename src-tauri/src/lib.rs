mod anticheat;
mod app;
mod auth;
mod commands;
mod cosmetics;
mod desktop;
mod discord;
mod menupack;
mod minecraft;
mod mods;
mod net;
mod news;
mod remote;
mod skins;
mod snow;
mod storage;
mod themepack;
mod updates;

use std::sync::Arc;

use tauri::http::{header, Response, StatusCode};
use tauri::Manager;

const BRIDGE: &str = include_str!("bridge.js");

#[tauri::command]
async fn bolt_call(
    state: tauri::State<'_, app::Shared>,
    cmd: String,
    args: serde_json::Value,
) -> Result<serde_json::Value, String> {
    let ctx = state.inner().clone();
    let task = tauri::async_runtime::spawn(async move { commands::dispatch(ctx, cmd, args).await });
    match task.await {
        Ok(r) => r.map_err(|e| {
            #[cfg(debug_assertions)]
            eprintln!("[bolt] {e:#}");
            e.to_string()
        }),
        Err(_) => Err("Error interno del launcher".into()),
    }
}

fn snowpick(app: &tauri::AppHandle, req: &tauri::http::Request<Vec<u8>>) -> Response<Vec<u8>> {
    let not_found = || {
        Response::builder()
            .status(StatusCode::NOT_FOUND)
            .body(Vec::new())
            .unwrap_or_default()
    };
    let Some(ctx) = app.try_state::<app::Shared>() else {
        return not_found();
    };
    let token = req.uri().path().trim_start_matches('/');
    let Some(path) = ctx.news.picked_path(token) else {
        return not_found();
    };
    let Ok(data) = std::fs::read(&path) else {
        return not_found();
    };
    let mime = match path
        .extension()
        .map(|e| e.to_string_lossy().to_lowercase())
        .as_deref()
    {
        Some("png") => "image/png",
        Some("jpg" | "jpeg") => "image/jpeg",
        Some("gif") => "image/gif",
        Some("webp") => "image/webp",
        Some("mp4") => "video/mp4",
        Some("webm") => "video/webm",
        _ => "application/octet-stream",
    };
    let len = data.len();
    let range = req
        .headers()
        .get(header::RANGE)
        .and_then(|v| v.to_str().ok())
        .and_then(|r| r.strip_prefix("bytes="))
        .and_then(|r| {
            let (a, b) = r.split_once('-')?;
            let start: usize = a.parse().ok()?;
            let end: usize = if b.is_empty() {
                len.saturating_sub(1)
            } else {
                b.parse().ok()?
            };
            (start <= end && end < len).then_some((start, end))
        });
    let b = Response::builder()
        .header(header::CONTENT_TYPE, mime)
        .header(header::ACCEPT_RANGES, "bytes");
    match range {
        Some((s, e)) => b
            .status(StatusCode::PARTIAL_CONTENT)
            .header(header::CONTENT_RANGE, format!("bytes {s}-{e}/{len}"))
            .body(data[s..=e].to_vec())
            .unwrap_or_default(),
        None => b.body(data).unwrap_or_default(),
    }
}

fn wait_previous() {
    let args: Vec<String> = std::env::args().collect();
    let Some(pid) = args
        .iter()
        .position(|a| a == "--after")
        .and_then(|i| args.get(i + 1))
        .and_then(|p| p.parse::<u32>().ok())
    else {
        return;
    };
    use windows::Win32::System::Threading::{
        OpenProcess, WaitForSingleObject, PROCESS_SYNCHRONIZE,
    };
    unsafe {
        if let Ok(h) = OpenProcess(PROCESS_SYNCHRONIZE, false, pid) {
            WaitForSingleObject(h, 15_000);
            let _ = windows::Win32::Foundation::CloseHandle(h);
        }
    }
    std::thread::sleep(std::time::Duration::from_millis(1500));
}

pub fn restart(app: &tauri::AppHandle) {
    let spawned = std::env::current_exe().and_then(|exe| {
        std::process::Command::new(exe)
            .arg("--after")
            .arg(std::process::id().to_string())
            .spawn()
    });
    if spawned.is_ok() {
        desktop::quit(app);
    } else {
        app.restart();
    }
}

pub fn run() {
    wait_previous();
    let hidden = std::env::args().any(|a| a == "--hidden");
    let mut builder = tauri::Builder::default();
    if std::env::var_os("SNOW_USERDATA").is_none() {
        builder = builder.plugin(tauri_plugin_single_instance::init(|app, _args, _cwd| {
            desktop::show_main(app)
        }));
    }
    let result = builder
        .plugin(tauri_plugin_dialog::init())
        .plugin(tauri_plugin_opener::init())
        .register_uri_scheme_protocol("snowpick", |ctx, req| snowpick(ctx.app_handle(), &req))
        .invoke_handler(tauri::generate_handler![bolt_call])
        .setup(move |app| {
            let ctx = Arc::new(app::Ctx::new(app.handle().clone())?);
            app.manage(ctx.clone());
            unsafe {
                let _ = windows::Win32::UI::Shell::SetCurrentProcessExplicitAppUserModelID(
                    &windows::core::HSTRING::from(desktop::AUMID),
                );
            }
            desktop::create_main(app.handle(), &ctx, hidden)?;
            desktop::setup_tray(app.handle(), &ctx)?;
            desktop::apply_login_item(&ctx);
            discord::start(ctx.clone());
            news::start_polling(ctx);
            Ok(())
        })
        .on_window_event(desktop::on_window_event)
        .run(tauri::generate_context!());
    if let Err(e) = result {
        fatal(&format!(
            "Snow Client no pudo iniciarse.

{e}

Si ya estaba abierto, ciérralo desde la bandeja (Salir) o reinicia el PC y vuelve a intentarlo."
        ));
    }
}

fn fatal(msg: &str) {
    use windows::core::HSTRING;
    use windows::Win32::UI::WindowsAndMessaging::{MessageBoxW, MB_ICONERROR, MB_OK};
    unsafe {
        MessageBoxW(
            None,
            &HSTRING::from(msg),
            &HSTRING::from("Snow Client"),
            MB_OK | MB_ICONERROR,
        );
    }
}
