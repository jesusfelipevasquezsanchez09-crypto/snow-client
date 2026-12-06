use std::collections::HashSet;
use std::path::{Path, PathBuf};
use std::time::Duration;

use anyhow::{bail, Result};
use futures_util::future::BoxFuture;
use serde_json::{json, Map, Value};

use crate::app::Ctx;
use crate::net;
use crate::storage;

const API: &str = "https://api.modrinth.com/v2";
const UA: &str = "SnowClient/1.0.0 (snow-client launcher)";

async fn jget(ctx: &Ctx, url: &str) -> Result<Value> {
    let r = ctx
        .http
        .get(url)
        .header("User-Agent", UA)
        .timeout(Duration::from_secs(8))
        .send()
        .await?;
    if !r.status().is_success() {
        bail!("Modrinth respondió {}", r.status().as_u16());
    }
    Ok(r.json().await?)
}

fn enc(s: &str) -> String {
    url::form_urlencoded::byte_serialize(s.as_bytes()).collect()
}

pub fn search<'a>(
    ctx: &'a Ctx,
    a: &'a Value,
    default_loader: &'a str,
) -> futures_util::future::BoxFuture<'a, Result<Value>> {
    Box::pin(async move {
        let q = a["q"].as_str().unwrap_or("");
        let ver = a["ver"].as_str().unwrap_or("");
        let loader = a["loader"].as_str().unwrap_or(default_loader);
        let mut facets = vec![vec!["project_type:mod".to_string()]];
        if !ver.is_empty() {
            facets.push(vec![format!("versions:{ver}")]);
        }
        if !loader.is_empty() {
            facets.push(vec![format!("categories:{loader}")]);
        }
        for c in a["cats"]
            .as_array()
            .into_iter()
            .flatten()
            .filter_map(Value::as_str)
        {
            facets.push(vec![format!("categories:{c}")]);
        }
        let sort = a["sort"].as_str().unwrap_or("relevance");
        let idx = if ["relevance", "downloads", "follows", "newest", "updated"].contains(&sort) {
            sort
        } else {
            "relevance"
        };
        let offset = a["offset"].as_i64().unwrap_or(0).max(0);
        let u = format!(
            "{API}/search?query={}&facets={}&index={idx}&offset={offset}&limit=20",
            enc(q),
            enc(&serde_json::to_string(&facets)?)
        );
        let r = jget(ctx, &u).await?;
        let hits: Vec<Value> = r["hits"].as_array().into_iter().flatten().map(|h| {
        let cats = h["categories"].as_array().cloned().unwrap_or_default();
        json!({
            "id": h["project_id"], "slug": h["slug"], "name": h["title"], "author": h["author"], "desc": h["description"],
            "icon": h["icon_url"].as_str().unwrap_or(""), "downloads": h["downloads"], "versions": h["versions"],
            "tags": if h["display_categories"].is_array() { h["display_categories"].clone() } else { h["categories"].clone() },
            "loaders": cats.iter().filter(|c| matches!(c.as_str(), Some("fabric" | "forge" | "neoforge" | "quilt"))).cloned().collect::<Vec<_>>()
        })
    }).collect();
        Ok(json!({ "total": r["total_hits"], "hits": hits }))
    })
}

pub async fn best_version(ctx: &Ctx, id: &str, ver: &str, loader: &str) -> Result<Option<Value>> {
    let u = format!(
        "{API}/project/{}/version?game_versions={}&loaders={}",
        enc(id),
        enc(&format!("[\"{ver}\"]")),
        enc(&format!("[\"{loader}\"]"))
    );
    let mut vs: Vec<Value> = jget(ctx, &u).await?.as_array().cloned().unwrap_or_default();
    let rank = |v: &Value| match v["version_type"].as_str() {
        Some("release") => 0,
        Some("beta") => 1,
        Some("alpha") => 2,
        _ => 3,
    };
    vs.sort_by(|a, b| {
        rank(a).cmp(&rank(b)).then_with(|| {
            b["date_published"]
                .as_str()
                .unwrap_or("")
                .cmp(a["date_published"].as_str().unwrap_or(""))
        })
    });
    Ok(vs.into_iter().next())
}

async fn project_info(ctx: &Ctx, id: &str) -> Value {
    match jget(ctx, &format!("{API}/project/{}", enc(id))).await {
        Ok(p) => {
            json!({ "name": p["title"], "icon": p["icon_url"].as_str().unwrap_or(""), "slug": p["slug"] })
        }
        Err(_) => json!({}),
    }
}

fn meta_file(dir: &Path) -> PathBuf {
    dir.join(".snow-mods.json")
}

pub fn read_meta(dir: &Path) -> Map<String, Value> {
    storage::read_json(&meta_file(dir))
        .and_then(|v| v.as_object().cloned())
        .unwrap_or_default()
}

fn write_meta(dir: &Path, m: &Map<String, Value>) -> Result<()> {
    std::fs::create_dir_all(dir)?;
    storage::write_json(&meta_file(dir), m)
}

pub fn list(dir: &Path) -> Value {
    let Ok(rd) = std::fs::read_dir(dir) else {
        return json!([]);
    };
    let meta = read_meta(dir);
    let mut out: Vec<Value> = rd.flatten().filter_map(|e| {
        let f = e.file_name().to_string_lossy().to_string();
        let enabled = f.ends_with(".jar");
        if !enabled && !f.ends_with(".jar.disabled") {
            return None;
        }
        let base = f.trim_end_matches(".disabled").to_string();
        let m = meta.get(&base).cloned().unwrap_or(json!({}));
        let s = |k: &str| m[k].as_str().unwrap_or("").to_string();
        Some(json!({
            "file": f, "enabled": enabled, "id": m["id"], "slug": m["slug"],
            "name": if s("name").is_empty() { base.trim_end_matches(".jar").to_string() } else { s("name") },
            "author": s("author"), "icon": s("icon"), "ver": s("ver")
        }))
    }).collect();
    out.sort_by(|a, b| {
        a["name"]
            .as_str()
            .unwrap_or("")
            .to_lowercase()
            .cmp(&b["name"].as_str().unwrap_or("").to_lowercase())
    });
    for v in &mut out {
        for k in ["id", "slug"] {
            if v[k].is_null() || v[k].as_str() == Some("") {
                v[k] = Value::Null;
            }
        }
    }
    Value::Array(out)
}

fn drop_other_versions(dir: &Path, cur: &mut Map<String, Value>, id: &str, keep: &str) {
    let old: Vec<String> = cur
        .iter()
        .filter(|(f, m)| m["id"].as_str() == Some(id) && f.as_str() != keep)
        .map(|(f, _)| f.clone())
        .collect();
    for f in old {
        let _ = std::fs::remove_file(dir.join(&f));
        let _ = std::fs::remove_file(dir.join(format!("{f}.disabled")));
        cur.remove(&f);
    }
}

pub fn install<'a>(
    ctx: &'a Ctx,
    dir: &'a Path,
    id: &'a str,
    ver: &'a str,
    loader: &'a str,
    meta: Value,
    seen: &'a mut HashSet<String>,
) -> BoxFuture<'a, Result<()>> {
    Box::pin(async move {
        if !seen.insert(id.to_string()) {
            return Ok(());
        }
        let name_hint = meta["name"].as_str().unwrap_or("Este mod").to_string();
        let Some(v) = best_version(ctx, id, ver, loader).await? else {
            bail!("{name_hint} no tiene versión para {ver} ({loader})");
        };
        let files = v["files"].as_array().cloned().unwrap_or_default();
        let Some(file) = files
            .iter()
            .find(|f| f["primary"].as_bool() == Some(true))
            .or(files.first())
            .cloned()
        else {
            bail!("El mod no tiene archivos");
        };
        let filename = file["filename"].as_str().unwrap_or("").to_string();
        if filename.is_empty() || filename.contains(['/', '\\']) || filename.contains("..") {
            bail!("Nombre de archivo no válido");
        }
        let info = if meta["name"].is_string() {
            meta.clone()
        } else {
            let mut i = project_info(ctx, id).await;
            if let (Some(dst), Some(src)) = (i.as_object_mut(), meta.as_object()) {
                for (k, val) in src {
                    dst.insert(k.clone(), val.clone());
                }
            }
            i
        };
        let mut cur = read_meta(dir);
        drop_other_versions(dir, &mut cur, id, &filename);
        let shown = info["name"]
            .as_str()
            .filter(|s| !s.is_empty())
            .unwrap_or(&filename)
            .to_string();
        ctx.notify(&format!("Descargando {shown}…"));
        let sha1 = file["hashes"]["sha1"].as_str();
        let url = file["url"].as_str().unwrap_or("");
        if !url.starts_with("https://") {
            bail!("Enlace de descarga no válido");
        }
        net::download(
            &ctx.http,
            url,
            &dir.join(&filename),
            net::Expect {
                sha1,
                size: file["size"].as_u64(),
            },
            Duration::from_secs(60),
        )
        .await?;
        let mut cur = read_meta(dir);
        drop_other_versions(dir, &mut cur, id, &filename);
        cur.insert(filename.clone(), json!({
            "id": id, "slug": info["slug"], "name": info["name"], "author": info["author"].as_str().unwrap_or(""),
            "icon": info["icon"].as_str().unwrap_or(""), "ver": v["version_number"], "vid": v["id"]
        }));
        write_meta(dir, &cur)?;
        for d in v["dependencies"].as_array().into_iter().flatten() {
            let Some(pid) = d["project_id"].as_str() else {
                continue;
            };
            if d["dependency_type"].as_str() != Some("required") {
                continue;
            }
            if read_meta(dir)
                .values()
                .any(|m| m["id"].as_str() == Some(pid))
            {
                continue;
            }
            let _ = install(ctx, dir, pid, ver, loader, json!({}), seen).await;
        }
        Ok(())
    })
}

pub fn install_one<'a>(
    ctx: &'a Ctx,
    dir: &'a Path,
    id: &'a str,
    ver: &'a str,
    loader: &'a str,
    meta: Value,
) -> futures_util::future::BoxFuture<'a, Result<()>> {
    Box::pin(async move {
        let mut seen = HashSet::new();
        install(ctx, dir, id, ver, loader, meta, &mut seen).await
    })
}

fn safe_file(dir: &Path, file: &str) -> Result<PathBuf> {
    if file.is_empty() || file.contains(['/', '\\']) || file.contains("..") {
        bail!("Archivo no válido");
    }
    Ok(dir.join(file))
}

pub fn toggle(dir: &Path, file: &str) -> Result<()> {
    let p = safe_file(dir, file)?;
    let to = match file.strip_suffix(".disabled") {
        Some(base) => dir.join(base),
        None => dir.join(format!("{file}.disabled")),
    };
    std::fs::rename(p, to)?;
    Ok(())
}

pub fn del(dir: &Path, file: &str) -> Result<()> {
    std::fs::remove_file(safe_file(dir, file)?)?;
    let base = file.trim_end_matches(".disabled");
    let mut m = read_meta(dir);
    if m.remove(base).is_some() {
        write_meta(dir, &m)?;
    }
    Ok(())
}

pub fn add_files(dir: &Path, files: &[PathBuf]) -> Result<usize> {
    std::fs::create_dir_all(dir)?;
    let mut n = 0;
    for f in files {
        if f.extension().is_some_and(|e| e == "jar") {
            if let Some(name) = f.file_name() {
                std::fs::copy(f, dir.join(name))?;
                n += 1;
            }
        }
    }
    Ok(n)
}

pub fn update<'a>(
    ctx: &'a Ctx,
    dir: &'a Path,
    ver: &'a str,
    loader: &'a str,
) -> futures_util::future::BoxFuture<'a, Result<usize>> {
    Box::pin(async move {
        let meta = read_meta(dir);
        let mut n = 0;
        for (file, m) in meta {
            let Some(id) = m["id"].as_str().map(str::to_string) else {
                continue;
            };
            let Ok(Some(v)) = best_version(ctx, &id, ver, loader).await else {
                continue;
            };
            if v["id"] == m["vid"] {
                continue;
            }
            let was_disabled = dir.join(format!("{file}.disabled")).exists();
            let info = json!({ "name": m["name"], "author": m["author"], "icon": m["icon"], "slug": m["slug"] });
            if install_one(ctx, dir, &id, ver, loader, info).await.is_ok() {
                if was_disabled {
                    let nm = read_meta(dir);
                    if let Some((nf, _)) = nm
                        .iter()
                        .find(|(_, x)| x["id"].as_str() == Some(id.as_str()))
                    {
                        let _ = toggle(dir, nf);
                    }
                }
                n += 1;
            }
        }
        Ok(n)
    })
}
