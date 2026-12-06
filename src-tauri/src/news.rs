use std::collections::HashMap;
use std::path::PathBuf;
use std::sync::Mutex;
use std::time::Duration;

use anyhow::{bail, Result};
use serde_json::{json, Value};

use crate::app::{Ctx, Shared};
use crate::{desktop, snow, storage};

const MAX: u64 = 50 * 1024 * 1024;

fn mime(path: &std::path::Path) -> Option<&'static str> {
    match path.extension()?.to_string_lossy().to_lowercase().as_str() {
        "png" => Some("image/png"),
        "jpg" | "jpeg" => Some("image/jpeg"),
        "gif" => Some("image/gif"),
        "webp" => Some("image/webp"),
        "mp4" => Some("video/mp4"),
        "webm" => Some("video/webm"),
        _ => None,
    }
}

#[derive(Default)]
pub struct News {
    busy: tokio::sync::Mutex<()>,
    picked: Mutex<HashMap<String, PathBuf>>,
}

const MONTHS: [&str; 12] = [
    "enero",
    "febrero",
    "marzo",
    "abril",
    "mayo",
    "junio",
    "julio",
    "agosto",
    "septiembre",
    "octubre",
    "noviembre",
    "diciembre",
];

fn when(starts: &str) -> String {
    let re = regex::Regex::new(r"^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})").ok();
    let Some(c) = re.and_then(|r| r.captures(starts)) else {
        return String::new();
    };
    let p = |i: usize| c[i].parse::<i64>().unwrap_or(0);
    let offset_min = local_offset_minutes();
    let total = p(4) * 60 + p(5) + offset_min;
    let (mut d, mut mo) = (p(3), p(2));
    let mins = total.rem_euclid(1440);
    let day_shift = total.div_euclid(1440);
    d += day_shift;
    let dim = |m: i64, y: i64| match m {
        2 => {
            if (y % 4 == 0 && y % 100 != 0) || y % 400 == 0 {
                29
            } else {
                28
            }
        }
        4 | 6 | 9 | 11 => 30,
        _ => 31,
    };
    let y = p(1);
    if d < 1 {
        mo -= 1;
        if mo < 1 {
            mo = 12;
        }
        d = dim(mo, y);
    }
    if d > dim(mo, y) {
        d = 1;
        mo = if mo == 12 { 1 } else { mo + 1 };
    }
    format!(
        " · {d} de {}, {:02}:{:02}",
        MONTHS[(mo - 1).clamp(0, 11) as usize],
        mins / 60,
        mins % 60
    )
}

fn local_offset_minutes() -> i64 {
    use windows::Win32::System::Time::{GetTimeZoneInformation, TIME_ZONE_INFORMATION};
    let mut tz = TIME_ZONE_INFORMATION::default();
    let r = unsafe { GetTimeZoneInformation(&mut tz) };
    let dst = if r == 2 { tz.DaylightBias } else { 0 };
    -((tz.Bias + dst) as i64)
}

impl News {
    pub async fn poll(&self, ctx: &Ctx) {
        let Ok(_g) = self.busy.try_lock() else { return };
        if !snow::on(ctx) {
            return;
        }
        let Ok(list) = snow::call(ctx, "snow_news", json!({ "p_limit": 20 })).await else {
            return;
        };
        let Some(list) = list.as_array().filter(|l| !l.is_empty()) else {
            return;
        };
        let f = ctx.ud_file("news-seen.json");
        let mut seen = storage::read_json_or(&f, json!({}));
        let top = list
            .iter()
            .filter_map(|n| n["id"].as_i64())
            .max()
            .unwrap_or(0);
        let Some(last) = seen["last"].as_i64() else {
            seen["last"] = json!(top);
            let _ = std::fs::write(&f, seen.to_string());
            return;
        };
        let mut fresh: Vec<&Value> = list
            .iter()
            .filter(|n| n["id"].as_i64().unwrap_or(0) > last)
            .collect();
        if fresh.is_empty() {
            return;
        }
        fresh.sort_by_key(|n| n["id"].as_i64().unwrap_or(0));
        seen["last"] = json!(top);
        let _ = std::fs::write(&f, seen.to_string());
        ctx.send(
            "news:new",
            json!({ "ids": fresh.iter().map(|n| n["id"].clone()).collect::<Vec<_>>() }),
        );
        let visible = ctx
            .main_window()
            .and_then(|w| w.is_visible().ok())
            .unwrap_or(false);
        if !ctx.set_on("bgNotify") && !visible {
            return;
        }
        for n in fresh.iter().rev().take(3).rev() {
            let title = format!(
                "{}{}",
                if n["kind"] == "event" {
                    "📅 "
                } else {
                    "📢 "
                },
                n["title"].as_str().unwrap_or("")
            );
            let body: String = n["body"]
                .as_str()
                .unwrap_or("")
                .split_whitespace()
                .collect::<Vec<_>>()
                .join(" ")
                .chars()
                .take(180)
                .collect();
            let w = n["starts"].as_str().map(when).unwrap_or_default();
            desktop::toast(ctx, &title, &format!("{body}{w}"), n["id"].as_i64());
        }
    }

    pub fn pick<'a>(&'a self, ctx: &'a Ctx) -> futures_util::future::BoxFuture<'a, Result<Value>> {
        Box::pin(async move {
            use tauri_plugin_dialog::DialogExt;
            let mut b = ctx
                .app
                .dialog()
                .file()
                .set_title("Elegir imagen o vídeo")
                .add_filter(
                    "Imagen o vídeo",
                    &["png", "jpg", "jpeg", "gif", "webp", "mp4", "webm"],
                );
            if let Some(w) = ctx.main_window() {
                b = b.set_parent(&w);
            }
            let (tx, rx) = tokio::sync::oneshot::channel();
            b.pick_file(move |f| {
                let _ = tx.send(f);
            });
            let Some(f) = rx.await.ok().flatten() else {
                return Ok(Value::Null);
            };
            let path = f.into_path()?;
            let Some(kind) = mime(&path) else {
                bail!("Formato no permitido")
            };
            let size = std::fs::metadata(&path)?.len();
            if size > MAX {
                bail!("El archivo pesa más de 50 MB");
            }
            let token = uuid::Uuid::new_v4().simple().to_string();
            let ext = path
                .extension()
                .map(|e| e.to_string_lossy().to_lowercase())
                .unwrap_or_default();
            if let Ok(mut p) = self.picked.lock() {
                p.insert(token.clone(), path.clone());
            }
            Ok(json!({
                "path": path.display().to_string(), "name": path.file_name().map(|n| n.to_string_lossy().to_string()).unwrap_or_default(),
                "type": kind, "size": size, "kind": if kind.starts_with("video") { "video" } else { "image" },
                "url": format!("http://snowpick.localhost/{token}.{ext}")
            }))
        })
    }

    pub fn picked_path(&self, token: &str) -> Option<PathBuf> {
        let t = token.split('.').next().unwrap_or("");
        self.picked.lock().ok()?.get(t).cloned()
    }

    fn was_picked(&self, path: &std::path::Path) -> bool {
        self.picked
            .lock()
            .map(|p| p.values().any(|x| x == path))
            .unwrap_or(false)
    }

    pub fn upload<'a>(
        &'a self,
        ctx: &'a Ctx,
        file: &'a str,
    ) -> futures_util::future::BoxFuture<'a, Result<Value>> {
        Box::pin(async move {
            let path = PathBuf::from(file);
            let Some(kind) = mime(&path) else {
                bail!("Archivo no válido")
            };
            if !path.exists() || !self.was_picked(&path) {
                bail!("Archivo no válido");
            }
            let buf = tokio::fs::read(&path).await?;
            if buf.len() as u64 > MAX {
                bail!("El archivo pesa más de 50 MB");
            }
            let key = ctx.snow.session(ctx, &ctx.auth).await?.key;
            let r = ctx
                .http
                .post(format!(
                    "{}/functions/v1/snow-news-upload",
                    ctx.cfg.supabase_url
                ))
                .header("Content-Type", kind)
                .header("x-snow-key", key)
                .header("apikey", &ctx.cfg.supabase_key)
                .bearer_auth(&ctx.cfg.supabase_key)
                .body(buf)
                .timeout(Duration::from_secs(180))
                .send()
                .await?;
            let st = r.status();
            let j: Value = r.json().await.unwrap_or(json!({}));
            if !st.is_success() || !j["url"].is_string() {
                bail!(
                    "{}",
                    j["error"].as_str().unwrap_or("No se pudo subir el archivo")
                );
            }
            Ok(j)
        })
    }
}

pub fn start_polling(ctx: Shared) {
    tauri::async_runtime::spawn(async move {
        tokio::time::sleep(Duration::from_secs(8)).await;
        let mut tick = tokio::time::interval(Duration::from_secs(120));
        loop {
            tick.tick().await;
            ctx.news.poll(&ctx).await;
        }
    });
}

#[cfg(test)]
mod tests {
    #[test]
    fn when_formats_spanish_date() {
        let s = super::when("2026-11-20T18:00:00Z");
        assert!(
            s.starts_with(" · ") && s.contains("de noviembre") || s.contains("de diciembre"),
            "{s}"
        );
    }
}
