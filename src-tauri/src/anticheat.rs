use std::collections::{HashMap, HashSet};
use std::io::{Cursor, Read, Seek};
use std::path::Path;
use std::sync::Mutex;

use anyhow::{bail, Result};
use serde_json::{json, Value};

const BLOCK_IDS: &[(&str, &str)] = &[
    ("meteor-client", "Meteor Client"),
    ("meteor-rejects", "Meteor Rejects"),
    ("wurst", "Wurst"),
    ("aristois", "Aristois"),
    ("bleachhack", "BleachHack"),
    ("liquidbounce", "LiquidBounce"),
    ("thunderhack", "ThunderHack"),
    ("coffeeclient", "Coffee Client"),
    ("boze", "Boze"),
    ("rusherhack", "RusherHack"),
    ("kamiblue", "KAMI Blue"),
    ("salhack", "SalHack"),
    ("bleach-hack", "BleachHack"),
    ("baritone", "Baritone (bot)"),
    ("seedcracker", "SeedCracker"),
    ("seedcrackerx", "SeedCrackerX"),
    ("xray", "X-Ray"),
    ("advancedxray", "Advanced X-Ray"),
    ("advanced-xray", "Advanced X-Ray"),
    ("xrayfabric", "X-Ray"),
    ("xray-fabric", "X-Ray"),
    ("autoclicker", "Autoclicker"),
    ("auto-clicker", "Autoclicker"),
    ("krypton-client", "Krypton"),
];
const BLOCK_PKGS: &[(&str, &str)] = &[
    ("meteordevelopment/meteorclient/", "Meteor Client"),
    ("anticope/rejects/", "Meteor Rejects"),
    ("net/wurstclient/", "Wurst"),
    ("me/aristois/", "Aristois"),
    ("org/bleachhack/", "BleachHack"),
    ("net/ccbluex/liquidbounce/", "LiquidBounce"),
    ("thunder/hack/", "ThunderHack"),
    ("dev/thunderhack/", "ThunderHack"),
    ("org/rusherhack/", "RusherHack"),
    ("baritone/api/", "Baritone (bot)"),
    ("kassuk/addon/seedcracker/", "SeedCracker"),
    ("coffee/client/", "Coffee Client"),
    ("dev/boze/", "Boze"),
    ("skid/krypton/", "Krypton"),
];
const BAD_JVM: &[(&str, &str)] = &[
    (r"(?i)^-javaagent:", "agente de Java (-javaagent)"),
    (r"(?i)^-agentpath:", "agente nativo (-agentpath)"),
    (r"(?i)^-agentlib:", "agente nativo (-agentlib)"),
    (
        r"(?i)^-Dfabric\.addMods=",
        "mods cargados desde fuera de la carpeta (-Dfabric.addMods)",
    ),
    (
        r"(?i)^-Dfabric\.loadMods=",
        "mods cargados desde fuera (-Dfabric.loadMods)",
    ),
    (
        r"(?i)^-Dfabric\.debug\.loadLate=",
        "carga tardía de mods (-Dfabric.debug.loadLate)",
    ),
    (
        r"(?i)^-Xbootclasspath",
        "clases inyectadas (-Xbootclasspath)",
    ),
];

fn norm(s: &str) -> String {
    s.to_lowercase()
        .chars()
        .filter(|c| c.is_ascii_lowercase() || c.is_ascii_digit() || *c == '-')
        .collect()
}

pub struct Rules {
    ids: HashMap<String, String>,
    pkgs: Vec<(String, String)>,
    allow: HashSet<String>,
    key: String,
}

pub fn rules(remote: Option<&Value>) -> Rules {
    let r = remote
        .and_then(|v| v.get("anticheat"))
        .cloned()
        .unwrap_or(json!({}));
    let mut ids: HashMap<String, String> = BLOCK_IDS
        .iter()
        .map(|(k, v)| ((*k).to_string(), (*v).to_string()))
        .collect();
    let mut pkgs: Vec<(String, String)> = BLOCK_PKGS
        .iter()
        .map(|(k, v)| ((*k).to_string(), (*v).to_string()))
        .collect();
    let as_list = |v: &Value| -> Vec<Value> {
        match v {
            Value::Array(a) => a.clone(),
            Value::Null => vec![],
            o => vec![o.clone()],
        }
    };
    for x in as_list(&r["ids"]) {
        let (id, name) = match &x {
            Value::String(s) => (s.clone(), s.clone()),
            o => (
                o["id"].as_str().unwrap_or("").into(),
                o["name"].as_str().or(o["id"].as_str()).unwrap_or("").into(),
            ),
        };
        if !id.is_empty() {
            ids.insert(norm(&id), name);
        }
    }
    for x in as_list(&r["pkgs"]) {
        let (p, name) = match &x {
            Value::String(s) => (s.clone(), s.clone()),
            o => (
                o["pkg"].as_str().unwrap_or("").into(),
                o["name"]
                    .as_str()
                    .or(o["pkg"].as_str())
                    .unwrap_or("")
                    .into(),
            ),
        };
        if !p.is_empty() {
            pkgs.push((p.replace('.', "/"), name));
        }
    }
    let allow: HashSet<String> = as_list(&r["allow"])
        .iter()
        .filter_map(Value::as_str)
        .map(norm)
        .collect();
    for a in &allow {
        ids.remove(a);
    }
    let key = serde_json::to_string(&json!([r["ids"], r["pkgs"], r["allow"]])).unwrap_or_default();
    Rules {
        ids,
        pkgs,
        allow,
        key,
    }
}

fn read_text<R: Read + Seek>(zip: &mut zip::ZipArchive<R>, name: &str) -> String {
    let Ok(mut f) = zip.by_name(name) else {
        return String::new();
    };
    let mut s = String::new();
    let _ = f.read_to_string(&mut s);
    s
}

fn jar_ids<R: Read + Seek>(zip: &mut zip::ZipArchive<R>) -> Vec<String> {
    let mut out = vec![];
    if let Ok(j) = serde_json::from_str::<Value>(&read_text(zip, "fabric.mod.json")) {
        if let Some(id) = j["id"].as_str() {
            out.push(id.to_string());
        }
    }
    if let Ok(j) = serde_json::from_str::<Value>(&read_text(zip, "quilt.mod.json")) {
        if let Some(id) = j["quilt_loader"]["id"].as_str() {
            out.push(id.to_string());
        }
    }
    let mut toml = read_text(zip, "META-INF/mods.toml");
    if toml.is_empty() {
        toml = read_text(zip, "META-INF/neoforge.mods.toml");
    }
    if let Ok(re) = regex::Regex::new(r#"modId\s*=\s*"([^"]+)""#) {
        out.extend(re.captures_iter(&toml).map(|c| c[1].to_string()));
    }
    out
}

pub struct Hit {
    pub name: String,
    pub reason: String,
}

fn check_zip<R: Read + Seek>(mut zip: zip::ZipArchive<R>, r: &Rules) -> Option<Hit> {
    let mut ids = jar_ids(&mut zip);
    let names: Vec<String> = zip.file_names().map(str::to_string).collect();
    for n in &names {
        let lower = n.to_lowercase();
        if lower.starts_with("meta-inf/jars/") && lower.ends_with(".jar") {
            if let Ok(mut f) = zip.by_name(n) {
                let mut buf = Vec::new();
                if f.read_to_end(&mut buf).is_ok() {
                    if let Ok(mut inner) = zip::ZipArchive::new(Cursor::new(buf)) {
                        ids.extend(jar_ids(&mut inner));
                    }
                }
            }
            continue;
        }
        if !n.ends_with(".class") {
            continue;
        }
        if let Some((_, name)) = r.pkgs.iter().find(|(p, _)| n.starts_with(p.as_str())) {
            return Some(Hit {
                name: name.clone(),
                reason: format!("contiene código de {name}"),
            });
        }
    }
    for id in ids {
        let k = norm(&id);
        if let Some(name) = r.ids.get(&k).filter(|_| !r.allow.contains(&k)) {
            return Some(Hit {
                name: name.clone(),
                reason: format!("mod prohibido ({id})"),
            });
        }
    }
    None
}

static CACHE: Mutex<Option<HashMap<String, Option<(String, String)>>>> = Mutex::new(None);

pub fn check_jar(file: &Path, r: &Rules) -> Option<Hit> {
    let meta = std::fs::metadata(file).ok()?;
    let mtime = meta
        .modified()
        .ok()
        .and_then(|t| t.duration_since(std::time::UNIX_EPOCH).ok())
        .map(|d| d.as_millis())
        .unwrap_or(0);
    let ck = format!("{}|{}|{}|{}", file.display(), meta.len(), mtime, r.key);
    if let Ok(c) = CACHE.lock() {
        if let Some(hit) = c.as_ref().and_then(|m| m.get(&ck)) {
            return hit.clone().map(|(name, reason)| Hit { name, reason });
        }
    }
    let hit = std::fs::File::open(file)
        .ok()
        .and_then(|f| zip::ZipArchive::new(std::io::BufReader::new(f)).ok())
        .and_then(|z| check_zip(z, r));
    if let Ok(mut c) = CACHE.lock() {
        c.get_or_insert_with(HashMap::new)
            .insert(ck, hit.as_ref().map(|h| (h.name.clone(), h.reason.clone())));
    }
    hit
}

pub fn scan(mods_dir: &Path, remote: Option<&Value>) -> Vec<Value> {
    let Ok(rd) = std::fs::read_dir(mods_dir) else {
        return vec![];
    };
    let r = rules(remote);
    rd.flatten()
        .filter_map(|e| {
            let f = e.file_name().to_string_lossy().to_string();
            let lower = f.to_lowercase();
            if !(lower.ends_with(".jar") || lower.ends_with(".zip")) {
                return None;
            }
            check_jar(&e.path(), &r)
                .map(|h| json!({ "file": f, "name": h.name, "reason": h.reason }))
        })
        .collect()
}

pub fn quarantine(mods_dir: &Path, hits: &[Value]) -> Result<String> {
    if hits.is_empty() {
        return Ok(String::new());
    }
    let q = mods_dir
        .parent()
        .unwrap_or(mods_dir)
        .join("mods-bloqueados");
    std::fs::create_dir_all(&q)?;
    for h in hits {
        let file = h["file"].as_str().unwrap_or("");
        let src = mods_dir.join(file);
        let mut dst = q.join(file);
        if dst.exists() {
            dst = q.join(format!("{}-{file}", crate::commands::now_ms()));
        }
        if std::fs::rename(&src, &dst).is_err()
            && (std::fs::copy(&src, &dst).is_err() || std::fs::remove_file(&src).is_err())
        {
            bail!("No se pudo apartar {file} (¿está abierto?). Bórralo a mano para poder jugar.");
        }
    }
    Ok(q.display().to_string())
}

pub fn check_jvm(args: &[String]) -> Option<String> {
    for a in args {
        for (re, why) in BAD_JVM {
            if regex::Regex::new(re).is_ok_and(|r| r.is_match(a)) {
                return Some(format!("Snow Anticheat: los argumentos de Java incluyen un {why}. Quítalo en Ajustes > Argumentos JVM para poder jugar."));
            }
        }
    }
    None
}

pub fn is_blocked_id(id: &str, remote: Option<&Value>) -> Option<String> {
    let r = rules(remote);
    let k = norm(id);
    r.ids.get(&k).filter(|_| !r.allow.contains(&k)).cloned()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn blocks_known_cheat_ids_and_jvm_agents() {
        assert_eq!(
            is_blocked_id("Meteor-Client", None).as_deref(),
            Some("Meteor Client")
        );
        assert!(is_blocked_id("sodium", None).is_none());
        assert!(check_jvm(&["-javaagent:x.jar".into()]).is_some());
        assert!(check_jvm(&["-Xmx4G".into()]).is_none());
    }

    #[test]
    fn remote_allow_list_unblocks_id() {
        let remote = json!({ "anticheat": { "allow": ["xray"] } });
        assert!(is_blocked_id("xray", Some(&remote)).is_none());
    }
}
