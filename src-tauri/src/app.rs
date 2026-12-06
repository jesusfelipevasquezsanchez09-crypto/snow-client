use std::path::{Path, PathBuf};
use std::sync::atomic::AtomicBool;
use std::sync::{Arc, Mutex, RwLock};

use serde::Serialize;
use serde_json::{json, Value};
use tauri::{AppHandle, Emitter, Manager};

use crate::storage;

#[derive(Clone, Default)]
pub struct AppConfig {
    pub supabase_url: String,
    pub supabase_key: String,
}

#[derive(Default)]
pub struct Progress {
    pub pct: f64,
    pub done: Vec<String>,
    pub msg: String,
}

pub struct Ctx {
    pub app: AppHandle,
    pub ud: PathBuf,
    pub base: PathBuf,
    pub cfg: AppConfig,
    pub http: reqwest::Client,
    pub settings: RwLock<Value>,
    pub lp: Mutex<Progress>,
    pub quitting: AtomicBool,
    pub version: String,
    pub auth: crate::auth::AuthState,
    pub snow: crate::snow::Snow,
    pub remote: crate::remote::Remote,
    pub game: crate::minecraft::play::Game,
    pub skins: crate::skins::SkinCache,
    pub news: crate::news::News,
    pub updates: crate::updates::Updates,
}

pub type Shared = Arc<Ctx>;

const UA: &str = "SnowClient/1.0.0";

fn appdata() -> PathBuf {
    std::env::var_os("APPDATA")
        .map(PathBuf::from)
        .unwrap_or_else(|| PathBuf::from("."))
}

pub fn user_data_dir() -> PathBuf {
    std::env::var_os("SNOW_USERDATA")
        .map(PathBuf::from)
        .unwrap_or_else(|| appdata().join("snow-client"))
}

pub fn base_dir() -> PathBuf {
    let exe_dir = std::env::current_exe()
        .ok()
        .and_then(|p| p.parent().map(Path::to_path_buf));
    if let Some(d) = &exe_dir {
        if d.join("app-config.json").exists() {
            return d.clone();
        }
    }
    PathBuf::from(env!("CARGO_MANIFEST_DIR")).join("..")
}

impl Ctx {
    pub fn new(app: AppHandle) -> anyhow::Result<Self> {
        let ud = user_data_dir();
        std::fs::create_dir_all(&ud)?;
        let base = base_dir();
        let raw = storage::read_json(&base.join("app-config.json")).unwrap_or(Value::Null);
        let cfg = AppConfig {
            supabase_url: raw["supabaseUrl"]
                .as_str()
                .unwrap_or("")
                .trim_end_matches('/')
                .to_string(),
            supabase_key: raw["supabaseKey"].as_str().unwrap_or("").to_string(),
        };
        let http = reqwest::Client::builder()
            .user_agent(UA)
            .connect_timeout(std::time::Duration::from_secs(15))
            .gzip(true)
            .build()?;
        let settings = storage::read_json(&ud.join("settings.json"))
            .filter(Value::is_object)
            .unwrap_or_else(|| json!({}));
        let version = app.package_info().version.to_string();
        Ok(Self {
            app,
            ud,
            base,
            cfg,
            http,
            settings: RwLock::new(settings),
            lp: Mutex::new(Progress::default()),
            quitting: AtomicBool::new(false),
            version,
            auth: Default::default(),
            snow: Default::default(),
            remote: Default::default(),
            game: Default::default(),
            skins: Default::default(),
            news: Default::default(),
            updates: Default::default(),
        })
    }

    pub fn ud_file(&self, name: &str) -> PathBuf {
        self.ud.join(name)
    }

    pub fn asset(&self, rel: &str) -> PathBuf {
        self.base.join("assets").join(rel)
    }

    pub fn set(&self) -> Value {
        self.settings
            .read()
            .map(|s| s.clone())
            .unwrap_or_else(|_| json!({}))
    }

    pub fn set_str(&self, key: &str) -> Option<String> {
        self.settings.read().ok()?.get(key).and_then(|v| match v {
            Value::String(s) => Some(s.clone()),
            Value::Number(n) => Some(n.to_string()),
            _ => None,
        })
    }

    pub fn set_on(&self, key: &str) -> bool {
        self.set_str(key).as_deref() != Some("off")
    }

    pub fn save_settings(&self, value: Value) -> anyhow::Result<()> {
        storage::write_json(&self.ud_file("settings.json"), &value)?;
        if let Ok(mut s) = self.settings.write() {
            *s = value;
        }
        Ok(())
    }

    pub fn root(&self, a: &Value) -> PathBuf {
        if let Some(r) = a
            .get("root")
            .and_then(Value::as_str)
            .filter(|s| !s.is_empty())
        {
            return PathBuf::from(r);
        }
        if let Some(p) = self.set_str("path").filter(|s| !s.is_empty()) {
            return PathBuf::from(p);
        }
        std::env::var_os("SNOW_GAMEROOT")
            .map(PathBuf::from)
            .unwrap_or_else(|| appdata().join(".snowclient"))
    }

    pub fn inst_dir(&self, a: &Value) -> PathBuf {
        let loader = a
            .get("loader")
            .and_then(Value::as_str)
            .filter(|s| !s.is_empty())
            .map(str::to_string)
            .or_else(|| self.set_str("loader"))
            .unwrap_or_else(|| "fabric".into());
        let ver = a
            .get("ver")
            .and_then(Value::as_str)
            .filter(|s| !s.is_empty())
            .map(str::to_string)
            .or_else(|| self.set_str("ver"))
            .unwrap_or_else(|| "1.21.1".into());
        self.root(a)
            .join("instances")
            .join(format!("{}-{}", safe_seg(&loader), safe_seg(&ver)))
    }

    pub fn send(&self, name: &str, data: impl Serialize) {
        let _ = self
            .app
            .emit_to("main", "bolt:event", json!({ "n": name, "d": data }));
    }

    pub fn log(&self, msg: impl Into<String>) {
        self.send("game:log", json!({ "m": msg.into() }));
    }

    fn lp_send(&self, lp: &Progress) {
        self.send(
            "progress",
            json!({ "msg": lp.msg, "pct": lp.pct.round() as i64, "done": lp.done }),
        );
    }

    pub fn lp_reset(&self) {
        if let Ok(mut lp) = self.lp.lock() {
            *lp = Progress::default();
        }
    }

    pub fn lp_to(&self, pct: f64, msg: Option<&str>) {
        if let Ok(mut lp) = self.lp.lock() {
            lp.pct = pct.max(lp.pct).clamp(0.0, 100.0);
            if let Some(m) = msg {
                lp.msg = m.to_string();
            }
            self.lp_send(&lp);
        }
    }

    pub fn lp_done(&self, step: &str, add: f64, msg: Option<&str>) {
        let pct = {
            let Ok(mut lp) = self.lp.lock() else { return };
            if !lp.done.iter().any(|s| s == step) {
                lp.done.push(step.to_string());
            }
            lp.pct + add
        };
        self.lp_to(pct, msg);
    }

    pub fn notify(&self, msg: &str) {
        if let Ok(mut lp) = self.lp.lock() {
            lp.msg = msg.to_string();
            self.lp_send(&lp);
        }
    }

    pub fn lp_set_raw(&self, pct: f64, msg: String) {
        if let Ok(mut lp) = self.lp.lock() {
            lp.pct = lp.pct.max(pct);
            lp.msg = msg;
        }
    }

    pub fn lp_flush(&self) {
        if let Ok(lp) = self.lp.lock() {
            self.lp_send(&lp);
        }
    }

    pub fn main_window(&self) -> Option<tauri::WebviewWindow> {
        self.app.get_webview_window("main")
    }
}

pub fn safe_seg(s: &str) -> String {
    s.chars()
        .filter(|c| c.is_ascii_alphanumeric() || matches!(c, '.' | '-' | '_'))
        .collect()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn safe_seg_removes_path_tricks() {
        assert_eq!(safe_seg("1.21.1"), "1.21.1");
        assert_eq!(safe_seg("../../x"), "....x");
        assert_eq!(safe_seg("fab\\ric"), "fabric");
    }
}
