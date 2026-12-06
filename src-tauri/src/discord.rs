use std::fs::File;
use std::io::{Read, Write};
use std::sync::mpsc::{channel, Sender};
use std::sync::{Mutex, OnceLock};
use std::time::{Duration, Instant};

use serde_json::{json, Value};

use crate::app::Shared;

const APP_ID: &str = "1574358108581531672";
const LOGO: &str = "logo";
const SNOW_HOST: &str = "snowmc.us";
const SNOW_DISCORD: &str = "https://discord.gg/RBJ2B2b5sM";
const SUPPORT: &str = "https://discord.com/users/1364992412803403886";
const MIN_GAP: Duration = Duration::from_secs(4);

#[derive(Clone, Debug, PartialEq)]
enum Place {
    Menu,
    Single,
    Server(String),
}

#[derive(Clone, Debug, PartialEq)]
struct Game {
    mc: String,
    loader: String,
    start: u64,
    place: Place,
}

struct State {
    page: String,
    player: String,
    game: Option<Game>,
}

static STATE: Mutex<State> = Mutex::new(State {
    page: String::new(),
    player: String::new(),
    game: None,
});
static WAKE: OnceLock<Sender<()>> = OnceLock::new();
static STATUS: Mutex<Option<Value>> = Mutex::new(None);

pub fn status() -> Value {
    STATUS
        .lock()
        .ok()
        .and_then(|s| s.clone())
        .unwrap_or_else(|| json!({ "connected": false }))
}

fn set_status(v: Value) {
    if let Ok(mut s) = STATUS.lock() {
        *s = Some(v);
    }
}

fn now_s() -> u64 {
    std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.as_secs())
        .unwrap_or(0)
}

pub fn wake() {
    if let Some(w) = WAKE.get() {
        let _ = w.send(());
    }
}

fn update(f: impl FnOnce(&mut State)) {
    if let Ok(mut s) = STATE.lock() {
        f(&mut s);
    }
    wake();
}

pub fn set_page(page: &str, player: &str) {
    let (page, player) = (page.to_string(), player.to_string());
    update(|s| {
        s.page = page;
        s.player = player;
    });
}

pub fn game_start(mc: &str, loader: &str) {
    let g = Game {
        mc: mc.to_string(),
        loader: loader.to_string(),
        start: now_s(),
        place: Place::Menu,
    };
    update(|s| s.game = Some(g));
}

pub fn game_end() {
    update(|s| s.game = None);
}

pub fn game_line(line: &str) {
    let place = if let Some(rest) = line.split("[SnowRPC] ").nth(1) {
        let rest = rest.trim();
        if let Some(h) = rest.strip_prefix("servidor ") {
            Place::Server(h.trim().to_lowercase())
        } else if rest == "mundo" {
            Place::Single
        } else if rest == "menu" {
            Place::Menu
        } else {
            return;
        }
    } else if let Some(rest) = line.split("Connecting to ").nth(1) {
        Place::Server(rest.split(',').next().unwrap_or("").trim().to_lowercase())
    } else if line.contains("Starting integrated minecraft server") {
        Place::Single
    } else if line.contains("Stopping server") {
        Place::Menu
    } else {
        return;
    };
    let mut changed = false;
    if let Ok(mut s) = STATE.lock() {
        if let Some(g) = s.game.as_mut().filter(|g| g.place != place) {
            g.place = place;
            changed = true;
        }
    }
    if changed {
        wake();
    }
}

fn page_text(page: &str) -> &'static str {
    match page {
        "cosmetics" => "Eligiendo cosméticos",
        "skins" => "Cambiando de skin",
        "shop" => "Mirando la tienda",
        "mods" => "Gestionando sus mods",
        "explore" => "Buscando mods",
        "srv" => "Viendo sus servidores",
        "assoc" => "Viendo servidores asociados",
        "events" => "Viendo los eventos",
        "set" => "En la configuración",
        _ => "En el menú principal",
    }
}

fn public_host(h: &str) -> Option<&str> {
    let ip = h
        .chars()
        .all(|c| c.is_ascii_digit() || c == '.' || c == ':');
    (!h.is_empty() && !ip && h != "localhost" && h.contains('.')).then_some(h)
}

fn is_snow(h: &str) -> bool {
    h == SNOW_HOST || h.ends_with(".snowmc.us")
}

fn loader_name(l: &str) -> &str {
    match l {
        "fabric" => "Fabric",
        "forge" => "Forge",
        "quilt" => "Quilt",
        "neoforge" => "NeoForge",
        _ => "Vanilla",
    }
}

fn activity(s: &State, version: &str, launched: u64) -> Value {
    let (details, state, start, large_text) = match &s.game {
        Some(g) => {
            let ver = format!("Minecraft {} · {}", g.mc, loader_name(&g.loader));
            match &g.place {
                Place::Server(h) if is_snow(h) => (
                    "Jugando en SnowMC".to_string(),
                    format!("snowmc.us · {ver}"),
                    g.start,
                    "SnowMC Network · snowmc.us",
                ),
                Place::Server(h) => (
                    match public_host(h) {
                        Some(h) => format!("Jugando en {h}"),
                        None => "Jugando en un servidor".to_string(),
                    },
                    ver,
                    g.start,
                    "Snow Client",
                ),
                Place::Single => (
                    "En un mundo de un jugador".to_string(),
                    ver,
                    g.start,
                    "Snow Client",
                ),
                Place::Menu => (
                    "En los menús de Minecraft".to_string(),
                    ver,
                    g.start,
                    "Snow Client",
                ),
            }
        }
        None => (
            page_text(&s.page).to_string(),
            format!("Snow Client {version}"),
            launched,
            "Snow Client · launcher de SnowMC",
        ),
    };
    let mut assets = json!({ "large_image": LOGO, "large_text": large_text });
    let valid_name = (1..=16).contains(&s.player.len())
        && s.player
            .chars()
            .all(|c| c.is_ascii_alphanumeric() || c == '_');
    if valid_name {
        assets["small_image"] = json!(format!("https://mc-heads.net/avatar/{}/64", s.player));
        assets["small_text"] = json!(s.player);
    }
    json!({
        "details": details,
        "state": state,
        "timestamps": { "start": start },
        "assets": assets,
        "buttons": [
            { "label": "Discord de Snow Client", "url": SNOW_DISCORD },
            { "label": "Soporte", "url": SUPPORT }
        ]
    })
}

fn write_frame(f: &mut File, op: u32, body: &Value) -> std::io::Result<()> {
    let b = serde_json::to_vec(body)?;
    let mut out = Vec::with_capacity(8 + b.len());
    out.extend_from_slice(&op.to_le_bytes());
    out.extend_from_slice(&(b.len() as u32).to_le_bytes());
    out.extend_from_slice(&b);
    f.write_all(&out)?;
    f.flush()
}

fn read_frame(f: &mut File) -> std::io::Result<Value> {
    let mut h = [0u8; 8];
    f.read_exact(&mut h)?;
    let len = u32::from_le_bytes([h[4], h[5], h[6], h[7]]) as usize;
    if len > 1 << 20 {
        return Err(std::io::Error::other("respuesta demasiado grande"));
    }
    let mut b = vec![0; len];
    f.read_exact(&mut b)?;
    Ok(serde_json::from_slice(&b).unwrap_or(Value::Null))
}

fn connect() -> Option<File> {
    let r = (0..10).find_map(|i| {
        let mut f = std::fs::OpenOptions::new()
            .read(true)
            .write(true)
            .open(format!(r"\\.\pipe\discord-ipc-{i}"))
            .ok()?;
        write_frame(&mut f, 0, &json!({ "v": 1, "client_id": APP_ID })).ok()?;
        let r = read_frame(&mut f).ok()?;
        (r["evt"] == "READY").then(|| (f, r["data"]["user"]["username"].clone()))
    });
    set_status(json!({ "connected": r.is_some(), "user": r.as_ref().map(|x| x.1.clone()) }));
    r.map(|x| x.0)
}

fn set_activity(f: &mut File, act: Option<&Value>) -> std::io::Result<()> {
    let mut args = json!({ "pid": std::process::id() });
    if let Some(a) = act {
        args["activity"] = a.clone();
    }
    write_frame(
        f,
        1,
        &json!({ "cmd": "SET_ACTIVITY", "args": args, "nonce": now_s().to_string() }),
    )?;
    let r = read_frame(f)?;
    if let Ok(mut s) = STATUS.lock() {
        if let Some(st) = s.as_mut() {
            if r["evt"] == "ERROR" {
                st["error"] = r["data"]["message"].clone();
            } else {
                st["activity"] = r["data"].clone();
                st["error"] = Value::Null;
            }
        }
    }
    Ok(())
}

pub fn start(ctx: Shared) {
    let (tx, rx) = channel::<()>();
    if WAKE.set(tx).is_err() {
        return;
    }
    let launched = now_s();
    std::thread::spawn(move || {
        let mut conn: Option<File> = None;
        let mut sent: Option<Value> = None;
        let mut last_try: Option<Instant> = None;
        let mut last_send: Option<Instant> = None;
        loop {
            let _ = rx.recv_timeout(Duration::from_secs(15));
            std::thread::sleep(Duration::from_millis(250));
            while rx.try_recv().is_ok() {}
            if !ctx.set_on("discord") {
                if let Some(mut c) = conn.take() {
                    let _ = set_activity(&mut c, None);
                    set_status(json!({ "connected": false, "off": true }));
                }
                sent = None;
                continue;
            }
            if conn.is_none() {
                if last_try.is_some_and(|t| t.elapsed() < Duration::from_secs(15)) {
                    continue;
                }
                last_try = Some(Instant::now());
                conn = connect();
                sent = None;
            }
            let Some(c) = conn.as_mut() else {
                continue;
            };
            if let Some(wait) = last_send.map(|t| MIN_GAP.saturating_sub(t.elapsed())) {
                std::thread::sleep(wait);
            }
            let act = match STATE.lock() {
                Ok(s) => activity(&s, &ctx.version, launched),
                Err(_) => continue,
            };
            if sent.as_ref() == Some(&act) {
                continue;
            }
            match set_activity(c, Some(&act)) {
                Ok(()) => {
                    sent = Some(act);
                    last_send = Some(Instant::now());
                }
                Err(_) => {
                    conn = None;
                    set_status(json!({ "connected": false }));
                }
            }
        }
    });
}

#[cfg(test)]
mod tests {
    use super::*;

    fn st(game: Option<Game>) -> State {
        State {
            page: "cosmetics".into(),
            player: "SantiivlogDev".into(),
            game,
        }
    }

    fn game(place: Place) -> Option<Game> {
        Some(Game {
            mc: "1.21.11".into(),
            loader: "fabric".into(),
            start: 10,
            place,
        })
    }

    #[test]
    fn launcher_pages() {
        let a = activity(&st(None), "1.0.8", 5);
        assert_eq!(a["details"], "Eligiendo cosméticos");
        assert_eq!(a["state"], "Snow Client 1.0.8");
        assert_eq!(a["timestamps"]["start"], 5);
        assert_eq!(a["assets"]["small_text"], "SantiivlogDev");
    }

    #[test]
    fn in_game_places() {
        let a = activity(&st(game(Place::Server("snowmc.us".into()))), "1.0.8", 5);
        assert_eq!(a["details"], "Jugando en SnowMC");
        assert_eq!(a["state"], "snowmc.us · Minecraft 1.21.11 · Fabric");
        assert_eq!(a["timestamps"]["start"], 10);
        let a = activity(
            &st(game(Place::Server("play.hypixel.net".into()))),
            "1.0.8",
            5,
        );
        assert_eq!(a["details"], "Jugando en play.hypixel.net");
        let a = activity(&st(game(Place::Server("192.168.1.5".into()))), "1.0.8", 5);
        assert_eq!(a["details"], "Jugando en un servidor");
        let a = activity(&st(game(Place::Single)), "1.0.8", 5);
        assert_eq!(a["details"], "En un mundo de un jugador");
    }

    #[test]
    fn log_lines() {
        let place = |l: &str| {
            if let Ok(mut s) = STATE.lock() {
                s.game = game(Place::Menu);
            }
            game_line(l);
            STATE.lock().unwrap().game.as_ref().map(|g| g.place.clone())
        };
        assert_eq!(
            place("[12:00:01] [Render thread/INFO]: Connecting to SnowMC.us, 25565"),
            Some(Place::Server("snowmc.us".into()))
        );
        assert_eq!(
            place("[Server thread/INFO]: Starting integrated minecraft server version 1.21.11"),
            Some(Place::Single)
        );
        assert_eq!(
            place("[Render thread/INFO]: [SnowRPC] menu"),
            Some(Place::Menu)
        );
        assert_eq!(
            place("[Render thread/INFO]: [SnowRPC] servidor play.snowmc.us"),
            Some(Place::Server("play.snowmc.us".into()))
        );
        STATE.lock().unwrap().game = None;
    }
}
