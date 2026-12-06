use std::sync::atomic::Ordering;

use tauri::menu::{CheckMenuItem, Menu, MenuItem, PredefinedMenuItem};
use tauri::tray::{MouseButton, MouseButtonState, TrayIconBuilder, TrayIconEvent};
use tauri::webview::Color;
use tauri::{AppHandle, Manager, WebviewUrl, WebviewWindowBuilder, WindowEvent};

use crate::app::{Ctx, Shared};
use crate::storage::{self, legacy_ls};

pub const AUMID: &str = "cc.snow.client";
const RUN_KEY: &str = r"Software\Microsoft\Windows\CurrentVersion\Run";

pub fn create_main(app: &AppHandle, ctx: &Ctx, hidden: bool) -> tauri::Result<()> {
    let mut builder = WebviewWindowBuilder::new(app, "main", WebviewUrl::App("index.html".into()))
        .title("Snow Client")
        .inner_size(1280.0, 800.0)
        .min_inner_size(980.0, 640.0)
        .decorations(false)
        .background_color(Color(10, 26, 46, 255))
        .visible(!hidden)
        .disable_drag_drop_handler()
        .initialization_script(crate::BRIDGE)
        .on_navigation(|url| {
            let local =
                url.scheme() == "tauri" || url.host_str().is_some_and(|h| h == "tauri.localhost");
            if !local && matches!(url.scheme(), "http" | "https") {
                open_external(url.as_str());
            }
            local
        });
    builder = builder.additional_browser_args(&browser_args(ctx));
    if let Some(script) = legacy_import_script(ctx) {
        builder = builder.initialization_script(&script);
    }
    if std::env::var_os("SNOW_USERDATA").is_some() {
        builder = builder.data_directory(ctx.ud.join("EBWebView"));
    }
    let win = builder.build()?;
    if hidden {
        set_webview_visible(app, false);
    }
    if let Ok(Some(icon)) = tauri::image::Image::from_path(ctx.base.join("icon.png")).map(Some) {
        let _ = win.set_icon(icon);
    }
    Ok(())
}

fn browser_args(ctx: &Ctx) -> String {
    let mut args = String::from("--disable-features=msWebOOUI,msPdfOOUI,msSmartScreenProtection");
    match ctx.set_str("hw").as_deref() {
        Some("off") => args.push_str(" --disable-gpu --disable-gpu-compositing"),
        Some("on") => args.push_str(" --ignore-gpu-blocklist --enable-gpu-rasterization"),
        _ => {}
    }
    const ENV: &str = "WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS";
    let extra = std::env::var("SNOW_WV2_ORIG")
        .or_else(|_| std::env::var(ENV))
        .unwrap_or_default();
    if !extra.trim().is_empty() {
        std::env::set_var("SNOW_WV2_ORIG", &extra);
        args.push(' ');
        args.push_str(extra.trim());
        std::env::set_var(ENV, &args);
    }
    args
}

fn legacy_import_script(ctx: &Ctx) -> Option<String> {
    if ctx.ud_file("tauri-import.json").exists() {
        return None;
    }
    match legacy_ls::read_electron_local_storage(&ctx.ud) {
        Ok(data) if !data.is_empty() => Some(legacy_ls::import_script(&data)),
        Ok(_) => None,
        Err(e) => {
            eprintln!("[Snow] No se pudo leer el localStorage de Electron: {e:#}");
            None
        }
    }
}

pub fn open_external(url: &str) {
    if url.starts_with("http://") || url.starts_with("https://") {
        let _ = tauri_plugin_opener::open_url(url, None::<&str>);
    }
}

pub fn show_main(app: &AppHandle) {
    set_webview_visible(app, true);
    if let Some(w) = app.get_webview_window("main") {
        let _ = w.unminimize();
        let _ = w.show();
        let _ = w.set_focus();
    }
}

fn bg_on(ctx: &Ctx) -> bool {
    ctx.set_on("bgNotify")
}

pub fn setup_tray(app: &AppHandle, ctx: &Shared) -> tauri::Result<()> {
    let open = MenuItem::with_id(app, "open", "Abrir Snow Client", true, None::<&str>)?;
    let notify = CheckMenuItem::with_id(
        app,
        "bg",
        "Avisos de novedades (iniciar con Windows)",
        true,
        bg_on(ctx),
        None::<&str>,
    )?;
    let quit_item = MenuItem::with_id(app, "quit", "Salir", true, None::<&str>)?;
    let menu = Menu::with_items(
        app,
        &[
            &open,
            &PredefinedMenuItem::separator(app)?,
            &notify,
            &PredefinedMenuItem::separator(app)?,
            &quit_item,
        ],
    )?;
    let icon = tauri::image::Image::from_path(ctx.base.join("icon.png"))
        .ok()
        .or_else(|| app.default_window_icon().cloned());
    let mut tray = TrayIconBuilder::with_id("main")
        .tooltip("Snow Client")
        .menu(&menu)
        .show_menu_on_left_click(false);
    if let Some(icon) = icon {
        tray = tray.icon(icon);
    }
    let ctx_menu = ctx.clone();
    tray.on_menu_event(move |app, ev| match ev.id().as_ref() {
        "open" => show_main(app),
        "bg" => {
            let on = !bg_on(&ctx_menu);
            let mut set = ctx_menu.set();
            set["bgNotify"] = serde_json::Value::String(if on { "on" } else { "off" }.into());
            let _ = ctx_menu.save_settings(set);
            apply_login_item(&ctx_menu);
            let _ = notify.set_checked(on);
        }
        "quit" => quit(app),
        _ => {}
    })
    .on_tray_icon_event(|tray, ev| {
        if let TrayIconEvent::Click {
            button: MouseButton::Left,
            button_state: MouseButtonState::Up,
            ..
        } = ev
        {
            show_main(tray.app_handle());
        }
    })
    .build(app)?;
    Ok(())
}

pub fn quit(app: &AppHandle) {
    if let Some(ctx) = app.try_state::<Shared>() {
        ctx.quitting.store(true, Ordering::SeqCst);
    }
    app.exit(0);
}

pub fn apply_login_item(ctx: &Ctx) {
    if cfg!(debug_assertions)
        || std::env::var_os("SNOW_USERDATA").is_some()
        || !ctx.base.join("app-config.json").exists()
        || ctx.base.ends_with("..")
    {
        return;
    }
    let Ok(exe) = std::env::current_exe() else {
        return;
    };
    let hkcu = winreg::RegKey::predef(winreg::enums::HKEY_CURRENT_USER);
    let Ok((key, _)) = hkcu.create_subkey(RUN_KEY) else {
        return;
    };
    if bg_on(ctx) {
        let _ = key.set_value(AUMID, &format!("\"{}\" --hidden", exe.display()));
    } else {
        let _ = key.delete_value(AUMID);
    }
}

pub fn set_webview_visible(app: &AppHandle, visible: bool) {
    static LAST: std::sync::atomic::AtomicU8 = std::sync::atomic::AtomicU8::new(2);
    if LAST.swap(visible as u8, Ordering::SeqCst) == visible as u8 {
        return;
    }
    let app = app.clone();
    tauri::async_runtime::spawn(async move {
        if let Some(w) = app.get_webview_window("main") {
            let _ = w.with_webview(move |pw| unsafe {
                let _ = pw.controller().SetIsVisible(visible);
            });
        }
    });
}

pub fn on_window_event(window: &tauri::Window, event: &WindowEvent) {
    if window.label() != "main" {
        return;
    }
    if let WindowEvent::Resized(_) = event {
        let app = window.app_handle().clone();
        tauri::async_runtime::spawn(async move {
            tokio::time::sleep(std::time::Duration::from_millis(30)).await;
            if let Some(w) = app.get_webview_window("main") {
                let visible = !w.is_minimized().unwrap_or(false) && w.is_visible().unwrap_or(true);
                set_webview_visible(&app, visible);
            }
        });
        return;
    }
    if let WindowEvent::CloseRequested { api, .. } = event {
        let app = window.app_handle();
        let Some(ctx) = app.try_state::<Shared>() else {
            return;
        };
        let mode = ctx.set_str("closeMode").unwrap_or_default();
        if ctx.quitting.load(Ordering::SeqCst) || mode == "quit" || app.tray_by_id("main").is_none() {
            ctx.quitting.store(true, Ordering::SeqCst);
            app.exit(0);
            return;
        }
        api.prevent_close();
        if mode == "tray" {
            to_tray(app);
        } else {
            ctx.send("win:ask-close", true);
        }
    }
}

pub fn to_tray(app: &AppHandle) {
    if let Some(w) = app.get_webview_window("main") {
        let _ = w.hide();
    }
    set_webview_visible(app, false);
    if let Some(ctx) = app.try_state::<Shared>() {
        first_close_hint(&ctx);
    }
}

fn first_close_hint(ctx: &Ctx) {
    let f = ctx.ud_file("news-seen.json");
    let mut seen = storage::read_json_or(&f, serde_json::json!({}));
    if seen.get("hint").is_some() {
        return;
    }
    seen["hint"] = 1.into();
    let _ = std::fs::write(&f, seen.to_string());
    toast(
        ctx,
        "Snow Client sigue en segundo plano",
        "Te avisaremos de los eventos y anuncios. Para cerrarlo del todo: clic derecho en el icono de la bandeja → Salir.",
        None,
    );
}

pub fn toast(ctx: &Ctx, title: &str, body: &str, news_id: Option<i64>) {
    use tauri_winrt_notification::{Duration as TD, Toast};
    let app_id = if ctx.base.ends_with("..") {
        Toast::POWERSHELL_APP_ID
    } else {
        AUMID
    };
    let app = ctx.app.clone();
    let icon = ctx.base.join("icon.png");
    let mut t = Toast::new(app_id)
        .title(title)
        .text1(body)
        .duration(TD::Short);
    if icon.exists() {
        t = t.icon(
            &icon,
            tauri_winrt_notification::IconCrop::Square,
            "Snow Client",
        );
    }
    let _ = t
        .on_activated(move |_| {
            show_main(&app);
            if let (Some(id), Some(c)) = (news_id, app.try_state::<Shared>()) {
                c.send("news:open", serde_json::json!({ "id": id }));
            }
            Ok(())
        })
        .show();
}
