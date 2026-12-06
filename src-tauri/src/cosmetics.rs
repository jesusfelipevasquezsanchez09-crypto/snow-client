use std::path::Path;

use anyhow::Result;
use base64::Engine;
use serde_json::{json, Map, Value};

use crate::storage;

pub const SLOTS: [&str; 5] = ["cape", "wings", "hat", "aura", "pet"];
const PET_POSES: [&str; 6] = ["fly", "stand", "sit", "sleep", "fire", "play"];

fn safe(s: &str) -> String {
    s.chars()
        .filter(|c| c.is_ascii_alphanumeric() || matches!(c, '_' | '.' | '-'))
        .take(64)
        .collect()
}

fn str_of(v: &Value) -> String {
    match v {
        Value::String(s) => s.clone(),
        Value::Null => String::new(),
        o => o.to_string(),
    }
}

pub fn clean(state: &Value) -> Value {
    let mut eq = Map::new();
    for s in SLOTS {
        let v = &state["equipped"][s];
        let truthy = !(v.is_null() || v.as_str() == Some("") || v.as_bool() == Some(false));
        eq.insert(
            s.into(),
            if truthy {
                json!(safe(&str_of(v)))
            } else {
                Value::Null
            },
        );
    }
    let re = regex::Regex::new(r"^data:image/png;base64,([A-Za-z0-9+/=]+)$").expect("regex fija");
    let mut custom = vec![];
    for c in state["custom"].as_array().into_iter().flatten() {
        let src = c["png"]
            .as_str()
            .map(str::to_string)
            .or_else(|| {
                c["b64"]
                    .as_str()
                    .filter(|b| !b.is_empty())
                    .map(|b| format!("data:image/png;base64,{b}"))
            })
            .unwrap_or_default();
        let Some(m) = re.captures(&src) else { continue };
        if m[1].len() > 700_000 {
            continue;
        }
        let name: String = c["name"]
            .as_str()
            .filter(|s| !s.is_empty())
            .unwrap_or("Capa propia")
            .chars()
            .take(40)
            .collect();
        custom.push(json!({ "id": safe(&str_of(&c["id"])), "name": name, "b64": &m[1] }));
    }
    let pose = state["petPose"]
        .as_str()
        .filter(|p| PET_POSES.contains(p))
        .unwrap_or("fly");
    let owned = state["owned"].as_array().map(|a| {
        Value::Array(
            a.iter()
                .map(|x| safe(&str_of(x)))
                .filter(|s| !s.is_empty())
                .take(500)
                .map(Value::String)
                .collect(),
        )
    });
    json!({ "enabled": state["enabled"].as_bool() != Some(false), "equipped": eq, "custom": custom, "petPose": pose, "owned": owned })
}

pub fn read(file: &Path, default: Value) -> Value {
    storage::read_json(file).unwrap_or(default)
}

pub fn save_master(file: &Path, state: &Value) -> Result<Value> {
    let s = clean(state);
    storage::write_json(file, &s)?;
    Ok(s)
}

pub fn install(
    inst_dir: &Path,
    state: &Value,
    api: &str,
    secret: &str,
    anon: &str,
) -> Result<Value> {
    let s = clean(state);
    let cfg = inst_dir.join("config");
    let capes = cfg.join("snow-cosmetics").join("capes");
    std::fs::create_dir_all(&capes)?;
    for e in std::fs::read_dir(&capes)?.flatten() {
        let _ = std::fs::remove_file(e.path());
    }
    let mut out = json!({ "version": 1, "enabled": s["enabled"], "equipped": s["equipped"], "petPose": s["petPose"], "customCapes": {}, "customNames": {} });
    if !s["owned"].is_null() {
        out["owned"] = s["owned"].clone();
    }
    if !api.is_empty() {
        out["api"] = json!(api.trim_end_matches('/'));
        if !secret.is_empty() {
            out["secret"] = json!(secret);
        }
        if !anon.is_empty() {
            out["anon"] = json!(anon);
        }
    }
    for c in s["custom"].as_array().into_iter().flatten() {
        let id = c["id"].as_str().unwrap_or("");
        let bytes = base64::engine::general_purpose::STANDARD
            .decode(c["b64"].as_str().unwrap_or(""))
            .unwrap_or_default();
        std::fs::write(capes.join(format!("{id}.png")), bytes)?;
        out["customCapes"][id] = json!(format!("snow-cosmetics/capes/{id}.png"));
        out["customNames"][id] = c["name"].clone();
    }
    storage::write_json(&cfg.join("snow-cosmetics.json"), &out)?;
    Ok(out)
}

pub fn sync_from_instance(inst_dir: &Path, master_file: &Path) -> Option<Value> {
    let inst = storage::read_json(&inst_dir.join("config").join("snow-cosmetics.json"))
        .filter(Value::is_object)?;
    let master = read(master_file, json!({}));
    let merged = json!({
        "enabled": inst["enabled"].as_bool() != Some(false),
        "equipped": if inst["equipped"].is_object() { inst["equipped"].clone() } else { json!({}) },
        "custom": if master["custom"].is_array() { master["custom"].clone() } else { json!([]) },
        "petPose": if inst["petPose"].is_string() { inst["petPose"].clone() } else { master["petPose"].clone() },
        "owned": master["owned"],
    });
    save_master(master_file, &merged).ok()
}

const GROUPS: &[(&str, &[&str])] = &[
    ("1.19", &["1.19", "1.19.1", "1.19.2"]),
    ("1.19.3", &["1.19.3", "1.19.4"]),
    ("1.20", &["1.20", "1.20.1"]),
    ("1.20.2", &["1.20.2", "1.20.3", "1.20.4"]),
    ("1.20.5", &["1.20.5", "1.20.6"]),
    ("1.21", &["1.21", "1.21.1"]),
    ("1.21.2", &["1.21.2", "1.21.3", "1.21.4"]),
    ("1.21.5", &["1.21.5"]),
    ("1.21.6", &["1.21.6", "1.21.7", "1.21.8"]),
    ("1.21.9", &["1.21.9", "1.21.10"]),
    ("1.21.11", &["1.21.11"]),
    ("26.1", &["26.1", "26.1.1", "26.1.2"]),
    ("26.2", &["26.2"]),
    ("26.3", &["26.3"]),
];

pub fn group_for(mc: &str) -> Option<&'static str> {
    GROUPS
        .iter()
        .find(|(_, vs)| vs.contains(&mc))
        .map(|(g, _)| *g)
}

fn is_ours(f: &str) -> bool {
    let l = f.to_lowercase();
    l.starts_with("snow-cosmetics-") && (l.ends_with(".jar") || l.ends_with(".jar.disabled"))
}

fn is_old_cape(f: &str) -> bool {
    let l = f.to_lowercase();
    l.starts_with("snow-cape-") && (l.ends_with(".jar") || l.ends_with(".jar.disabled"))
}

fn same_content(a: &Path, b: &Path) -> bool {
    match (std::fs::metadata(a), std::fs::metadata(b)) {
        (Ok(x), Ok(y)) if x.len() == y.len() => {
            crate::net::sha256_file(a).ok() == crate::net::sha256_file(b).ok()
        }
        _ => false,
    }
}

pub struct Installed {
    pub ok: bool,
    pub msg: String,
}

pub fn install_mod(mods_dir: &Path, mc: &str, bundled: &Path) -> Result<Installed> {
    let g = group_for(mc);
    std::fs::create_dir_all(mods_dir)?;
    let want = g.map(|g| format!("snow-cosmetics-{g}.jar"));
    for e in std::fs::read_dir(mods_dir)?.flatten() {
        let f = e.file_name().to_string_lossy().to_string();
        if (is_ours(&f) && Some(&f) != want.as_ref()) || is_old_cape(&f) {
            let _ = std::fs::remove_file(e.path());
        }
    }
    let (Some(g), Some(want)) = (g, want) else {
        let all: Vec<&str> = GROUPS.iter().flat_map(|(_, v)| v.iter().copied()).collect();
        return Ok(Installed { ok: false, msg: format!("Los cosméticos dentro del juego están disponibles para Fabric {} (esta instancia usa {mc}).", all.join(", ")) });
    };
    let mut src = bundled.join(&want);
    if !src.exists() && g == "1.21" {
        src = bundled.join("snow-cosmetics-1.21.1.jar");
    }
    if !src.exists() {
        return Ok(Installed { ok: false, msg: format!("Falta el mod de cosméticos compilado para {mc} (grupo {g}). Ejecuta compilar-cosmeticos.bat {g}") });
    }
    let target = mods_dir.join(&want);
    if !target.exists() || !same_content(&target, &src) {
        std::fs::copy(&src, &target)?;
    }
    Ok(Installed {
        ok: true,
        msg: format!(
            "Cosméticos dentro del juego instalados (grupo {g}, tecla K o botón «Cosméticos»)."
        ),
    })
}

pub fn remove_mod(mods_dir: &Path) {
    if let Ok(rd) = std::fs::read_dir(mods_dir) {
        for e in rd.flatten() {
            if is_ours(&e.file_name().to_string_lossy()) {
                let _ = std::fs::remove_file(e.path());
            }
        }
    }
}

const CAPE_GROUPS: &[(&str, &str, &str)] = &[
    ("1.14-1.15.2", "1.14", "1.15.2"),
    ("1.16-1.16.5", "1.16", "1.16.5"),
    ("1.17-1.17.1", "1.17", "1.17.1"),
    ("1.18-1.19.3", "1.18", "1.19.3"),
    ("1.19.4-1.20.1", "1.19.4", "1.20.1"),
    ("1.20.2-1.20.4", "1.20.2", "1.20.4"),
    ("1.20.5-1.21.1", "1.20.5", "1.21.1"),
    ("1.21.2-1.21.4", "1.21.2", "1.21.4"),
    ("1.21.5-1.21.8", "1.21.5", "1.21.8"),
    ("1.21.9-1.21.10", "1.21.9", "1.21.10"),
    ("1.21.11", "1.21.11", "1.21.11"),
    ("26.1", "26.1", "26.1.99"),
    ("26.2", "26.2", "26.2.99"),
    ("26.3", "26.3", "26.3.99"),
];

pub fn cmp_ver(a: &str, b: &str) -> std::cmp::Ordering {
    let p = |s: &str| {
        s.split('.')
            .map(|n| n.parse::<i64>().unwrap_or(0))
            .collect::<Vec<_>>()
    };
    let (x, y) = (p(a), p(b));
    for i in 0..x.len().max(y.len()) {
        let o = x
            .get(i)
            .copied()
            .unwrap_or(0)
            .cmp(&y.get(i).copied().unwrap_or(0));
        if o.is_ne() {
            return o;
        }
    }
    std::cmp::Ordering::Equal
}

pub fn install_cape_mod(mods_dir: &Path, mc: &str, bundled: &Path) -> Result<Installed> {
    let Some((group, _, _)) = CAPE_GROUPS
        .iter()
        .find(|(_, lo, hi)| cmp_ver(mc, lo).is_ge() && cmp_ver(mc, hi).is_le())
    else {
        return Ok(Installed {
            ok: false,
            msg: format!("No hay mod de capas para Minecraft {mc}"),
        });
    };
    let jars: Vec<String> = std::fs::read_dir(bundled)
        .map(|rd| {
            rd.flatten()
                .map(|e| e.file_name().to_string_lossy().to_string())
                .filter(|f| {
                    let l = f.to_lowercase();
                    l.starts_with("snow-cape-") && l.ends_with(".jar")
                })
                .collect()
        })
        .unwrap_or_default();
    let want = jars
        .into_iter()
        .find(|f| f.ends_with(&format!("+mc{group}.jar")));
    std::fs::create_dir_all(mods_dir)?;
    for e in std::fs::read_dir(mods_dir)?.flatten() {
        let f = e.file_name().to_string_lossy().to_string();
        if is_old_cape(&f) && Some(&f) != want.as_ref() {
            let _ = std::fs::remove_file(e.path());
        }
    }
    let Some(want) = want else {
        return Ok(Installed {
            ok: false,
            msg: format!(
                "Falta el jar del mod de capas para {mc} (grupo {group}) en assets/snowcape/"
            ),
        });
    };
    let (dst, src) = (mods_dir.join(&want), bundled.join(&want));
    if !dst.exists() || std::fs::metadata(&dst)?.len() != std::fs::metadata(&src)?.len() {
        std::fs::copy(&src, &dst)?;
    }
    Ok(Installed {
        ok: true,
        msg: format!("Mod de capas instalado: {want}"),
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn groups_match_cosmod_js() {
        assert_eq!(group_for("1.21.1"), Some("1.21"));
        assert_eq!(group_for("1.21.8"), Some("1.21.6"));
        assert_eq!(group_for("26.1.2"), Some("26.1"));
        assert_eq!(group_for("1.18.2"), None);
    }

    #[test]
    fn clean_keeps_only_valid_fields() {
        let s = clean(
            &json!({ "equipped": { "cape": "../x", "wings": "angel" }, "petPose": "dance", "custom": [{ "id": "a", "png": "data:image/png;base64,AAAA" }] }),
        );
        assert_eq!(s["equipped"]["cape"], "..x");
        assert_eq!(s["equipped"]["wings"], "angel");
        assert_eq!(s["equipped"]["hat"], Value::Null);
        assert_eq!(s["petPose"], "fly");
        assert_eq!(s["custom"][0]["b64"], "AAAA");
        assert_eq!(s["enabled"], true);
    }
}
