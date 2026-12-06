use std::collections::HashSet;
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicUsize, Ordering};
use std::time::Duration;

use anyhow::{bail, Context, Result};
use futures_util::{stream, StreamExt};
use serde_json::{json, Value};

use crate::app::Ctx;
use crate::{net, storage};

pub struct Auth {
    pub access_token: String,
    pub client_token: String,
    pub uuid: String,
    pub name: String,
    pub xuid: String,
    pub user_type: String,
    pub demo: bool,
}

pub struct Opts {
    pub root: PathBuf,
    pub mc: String,
    pub custom: Option<String>,
    pub game_dir: PathBuf,
    pub mem_max: String,
    pub mem_min: String,
    pub custom_args: Vec<String>,
    pub window: Option<(String, String)>,
    pub join: Option<(String, String)>,
    pub auth: Auth,
    pub forge: bool,
}

pub struct Prepared {
    pub args: Vec<String>,
    pub cwd: PathBuf,
}

pub type OnProgress<'a> = &'a (dyn Fn(&str, usize, usize) + Sync);

const META: &str = "https://launchermeta.mojang.com";
const RESOURCES: &str = "https://resources.download.minecraft.net";

fn minor(id: &str) -> (i64, i64, i64) {
    let p: Vec<i64> = id.split('.').map(|n| n.parse().unwrap_or(0)).collect();
    (
        p.first().copied().unwrap_or(0),
        p.get(1).copied().unwrap_or(0),
        p.get(2).copied().unwrap_or(0),
    )
}

fn modern_natives(id: &str) -> bool {
    let (a, b, _) = minor(id);
    a >= 26 || (a == 1 && b >= 19)
}

fn version_json<'a>(
    ctx: &'a Ctx,
    o: &'a Opts,
    directory: &'a Path,
) -> futures_util::future::BoxFuture<'a, Result<Value>> {
    Box::pin(async move {
        let local = directory.join(format!("{}.json", o.mc));
        if let Some(v) = storage::read_json(&local) {
            return Ok(v);
        }
        let cache = o.root.join("cache").join("json");
        let manifest = match net::fetch_json(
            &ctx.http,
            &format!("{META}/mc/game/version_manifest.json"),
        )
        .await
        {
            Ok(m) => {
                let _ = storage::write_json(&cache.join("version_manifest.json"), &m);
                m
            }
            Err(e) => storage::read_json(&cache.join("version_manifest.json")).ok_or(e)?,
        };
        let Some(url) = manifest["versions"]
            .as_array()
            .into_iter()
            .flatten()
            .find(|v| v["id"].as_str() == Some(o.mc.as_str()))
            .and_then(|v| v["url"].as_str())
        else {
            bail!(
                "No se encontró Minecraft {} en el manifiesto de versiones",
                o.mc
            );
        };
        let v = match net::fetch_json(&ctx.http, url).await {
            Ok(v) => {
                let _ = storage::write_json(&cache.join(format!("{}.json", o.mc)), &v);
                v
            }
            Err(e) => storage::read_json(&cache.join(format!("{}.json", o.mc))).ok_or(e)?,
        };
        Ok(v)
    })
}

fn skip_by_rule(lib: &Value) -> bool {
    let Some(rules) = lib["rules"].as_array() else {
        return false;
    };
    if rules.len() > 1 {
        if rules[0]["action"] == "allow"
            && rules[1]["action"] == "disallow"
            && rules[1]["os"]["name"] == "osx"
        {
            return false;
        }
        return true;
    }
    match rules.first() {
        Some(r) if r["action"] == "allow" && r["os"].is_object() => {
            r["os"]["name"].as_str() != Some("windows")
        }
        _ => false,
    }
}

struct LibFile {
    path: PathBuf,
    url: Option<String>,
    sha1: Option<String>,
    size: Option<u64>,
}

fn lib_file(lib: &Value, libdir: &Path) -> Option<LibFile> {
    let name = lib["name"].as_str()?;
    let p: Vec<&str> = name.split(':').collect();
    let art = &lib["downloads"]["artifact"];
    let (dir, file) = if let Some(path) = art["path"].as_str() {
        let (d, f) = path.rsplit_once('/').unwrap_or(("", path));
        (libdir.join(d), f.to_string())
    } else {
        if p.len() < 3 {
            return None;
        }
        let f = format!(
            "{}-{}{}.jar",
            p[1],
            p[2],
            p.get(3).map(|c| format!("-{c}")).unwrap_or_default()
        );
        (libdir.join(p[0].replace('.', "/")).join(p[1]).join(p[2]), f)
    };
    let url = if let Some(base) = lib["url"].as_str() {
        (p.len() >= 3).then(|| format!("{base}{}/{}/{}/{file}", p[0].replace('.', "/"), p[1], p[2]))
    } else {
        art["url"]
            .as_str()
            .filter(|u| !u.is_empty())
            .map(str::to_string)
    };
    Some(LibFile {
        path: dir.join(file),
        url,
        sha1: art["sha1"].as_str().map(str::to_string),
        size: art["size"].as_u64(),
    })
}

fn libraries<'a>(
    ctx: &'a Ctx,
    libs: Vec<Value>,
    libdir: &'a Path,
    kind: &'a str,
    progress: OnProgress<'a>,
) -> futures_util::future::BoxFuture<'a, Result<Vec<String>>> {
    Box::pin(async move {
        let total = libs.len();
        let done = AtomicUsize::new(0);
        let files: Vec<Option<LibFile>> = libs
            .iter()
            .map(|l| {
                if skip_by_rule(l) {
                    None
                } else {
                    lib_file(l, libdir)
                }
            })
            .collect();
        let done = &done;
        let jobs: Vec<futures_util::future::BoxFuture<'_, Result<()>>> = files
            .iter()
            .map(
                |f: &Option<LibFile>| -> futures_util::future::BoxFuture<'_, Result<()>> {
                    Box::pin(async move {
                        if let Some(f) = f {
                            let ok_size = std::fs::metadata(&f.path)
                                .ok()
                                .map(|m| f.size.is_none_or(|s| s == m.len()));
                            if ok_size != Some(true) {
                                if let Some(url) = &f.url {
                                    net::download_retry(
                                        &ctx.http,
                                        url,
                                        &f.path,
                                        net::Expect {
                                            sha1: f.sha1.as_deref(),
                                            size: f.size,
                                        },
                                        Duration::from_secs(120),
                                    )
                                    .await
                                    .with_context(|| {
                                        format!(
                                            "No se pudo descargar {}",
                                            f.path
                                                .file_name()
                                                .map(|n| n.to_string_lossy().to_string())
                                                .unwrap_or_default()
                                        )
                                    })?;
                                }
                            }
                        }
                        let n = done.fetch_add(1, Ordering::Relaxed) + 1;
                        progress(kind, n, total);
                        Ok(())
                    })
                },
            )
            .collect();
        let results: Vec<Result<()>> = stream::iter(jobs).buffered(8).collect().await;
        for r in results {
            if let Err(e) = r {
                ctx.log(format!("[Snow Lanzador] {e:#}"));
            }
        }
        Ok(files
            .into_iter()
            .flatten()
            .map(|f| f.path.display().to_string())
            .collect())
    })
}

fn classpath<'a>(
    ctx: &'a Ctx,
    vanilla: &'a Value,
    custom: Option<&'a Value>,
    libdir: &'a Path,
    progress: OnProgress<'a>,
) -> futures_util::future::BoxFuture<'a, Result<Vec<String>>> {
    Box::pin(async move {
        let mut out = Vec::new();
        let mut custom_names: HashSet<String> = HashSet::new();
        if let Some(c) = custom {
            if let Some(maven) = c["mavenFiles"].as_array() {
                libraries(ctx, maven.clone(), libdir, "classes-maven-custom", progress).await?;
            }
            let libs: Vec<Value> = c["libraries"]
                .as_array()
                .cloned()
                .unwrap_or_default()
                .into_iter()
                .filter(|l| !l.is_null())
                .collect();
            custom_names = libs
                .iter()
                .filter_map(|l| l["name"].as_str()?.split(':').nth(1).map(str::to_string))
                .collect();
            out.extend(libraries(ctx, libs, libdir, "classes-custom", progress).await?);
        }
        let parsed: Vec<Value> = vanilla["libraries"]
            .as_array()
            .into_iter()
            .flatten()
            .filter(|l| l["downloads"]["artifact"].is_object() && !skip_by_rule(l))
            .filter(|l| {
                !l["name"]
                    .as_str()
                    .and_then(|n| n.split(':').nth(1))
                    .is_some_and(|a| custom_names.contains(a))
            })
            .cloned()
            .collect();
        out.extend(libraries(ctx, parsed, libdir, "classes", progress).await?);
        let mut seen = HashSet::new();
        out.retain(|p| seen.insert(p.clone()));
        Ok(out)
    })
}

fn natives<'a>(
    ctx: &'a Ctx,
    o: &'a Opts,
    vanilla: &'a Value,
    progress: OnProgress<'a>,
) -> futures_util::future::BoxFuture<'a, Result<PathBuf>> {
    Box::pin(async move {
        let id = vanilla["id"].as_str().unwrap_or(&o.mc);
        if modern_natives(id) {
            return Ok(o.root.clone());
        }
        let dir = o.root.join("natives").join(id);
        if std::fs::read_dir(&dir)
            .map(|mut r| r.next().is_some())
            .unwrap_or(false)
        {
            return Ok(dir);
        }
        std::fs::create_dir_all(&dir)?;
        let list: Vec<Value> = vanilla["libraries"]
            .as_array()
            .into_iter()
            .flatten()
            .filter(|l| l["downloads"]["classifiers"].is_object() && !skip_by_rule(l))
            .filter_map(|l| {
                l["downloads"]["classifiers"]["natives-windows"]
                    .as_object()
                    .map(|o| Value::Object(o.clone()))
            })
            .collect();
        let total = list.len();
        for (i, n) in list.iter().enumerate() {
            let (Some(url), Some(path)) = (n["url"].as_str(), n["path"].as_str()) else {
                continue;
            };
            let jar = dir.join(path.rsplit('/').next().unwrap_or("native.jar"));
            net::download_retry(
                &ctx.http,
                url,
                &jar,
                net::Expect {
                    sha1: n["sha1"].as_str(),
                    size: None,
                },
                Duration::from_secs(120),
            )
            .await?;
            let (j, d) = (jar.clone(), dir.clone());
            let _ = tokio::task::spawn_blocking(move || super::java::extract_zip(&j, &d)).await;
            let _ = std::fs::remove_file(&jar);
            progress("natives", i + 1, total);
        }
        Ok(dir)
    })
}

fn assets<'a>(
    ctx: &'a Ctx,
    o: &'a Opts,
    vanilla: &'a Value,
    progress: OnProgress<'a>,
) -> futures_util::future::BoxFuture<'a, Result<PathBuf>> {
    Box::pin(async move {
        let dir = o.root.join("assets");
        let asset_id = o.custom.clone().unwrap_or_else(|| o.mc.clone());
        let index_file = dir.join("indexes").join(format!("{asset_id}.json"));
        if !index_file.exists() {
            let url = vanilla["assetIndex"]["url"]
                .as_str()
                .context("La versión no tiene índice de recursos")?;
            net::download_retry(
                &ctx.http,
                url,
                &index_file,
                net::Expect {
                    sha1: vanilla["assetIndex"]["sha1"].as_str(),
                    size: None,
                },
                Duration::from_secs(60),
            )
            .await?;
        }
        let index = storage::read_json(&index_file).context("Índice de recursos dañado")?;
        let objects = index["objects"].as_object().cloned().unwrap_or_default();
        let total = objects.len();
        progress("assets", 0, total);
        let mut unique: Vec<(String, u64)> = Vec::new();
        let mut seen = HashSet::new();
        for v in objects.values() {
            if let Some(h) = v["hash"].as_str() {
                if h.len() > 2
                    && h.chars().all(|c| c.is_ascii_hexdigit())
                    && seen.insert(h.to_string())
                {
                    unique.push((h.to_string(), v["size"].as_u64().unwrap_or(0)));
                }
            }
        }
        let objdir = dir.join("objects");
        let missing: Vec<(String, u64)> = unique
            .into_iter()
            .filter(|(h, size)| {
                std::fs::metadata(objdir.join(&h[..2]).join(h))
                    .map(|m| m.len() != *size)
                    .unwrap_or(true)
            })
            .collect();
        let have = total - missing.len().min(total);
        let done = AtomicUsize::new(have);
        progress("assets", have, total);
        let failed = AtomicUsize::new(0);
        let (done, failed_ref, objdir_ref) = (&done, &failed, &objdir);
        let jobs: Vec<futures_util::future::BoxFuture<'_, ()>> = missing
            .iter()
            .map(
                |item: &(String, u64)| -> futures_util::future::BoxFuture<'_, ()> {
                    Box::pin(async move {
                        let (h, size) = item;
                        let url = format!("{RESOURCES}/{}/{h}", &h[..2]);
                        let dest = objdir_ref.join(&h[..2]).join(h);
                        if net::download_retry(
                            &ctx.http,
                            &url,
                            &dest,
                            net::Expect {
                                sha1: Some(h),
                                size: Some(*size),
                            },
                            Duration::from_secs(60),
                        )
                        .await
                        .is_err()
                        {
                            failed_ref.fetch_add(1, Ordering::Relaxed);
                        }
                        progress("assets", done.fetch_add(1, Ordering::Relaxed) + 1, total);
                    })
                },
            )
            .collect();
        stream::iter(jobs)
            .buffer_unordered(16)
            .collect::<Vec<()>>()
            .await;
        let failed = failed.load(Ordering::Relaxed);
        if failed > 0 {
            ctx.log(format!("[Snow Lanzador] No se pudieron descargar {failed} recursos; el juego puede mostrar sonidos o texturas faltantes."));
        }
        if matches!(vanilla["assets"].as_str(), Some("legacy" | "pre-1.6")) {
            let legacy = o.root.join("resources");
            for (name, v) in &objects {
                let Some(h) = v["hash"].as_str() else {
                    continue;
                };
                let to = legacy.join(name);
                if !to.exists() && !name.contains("..") {
                    if let Some(p) = to.parent() {
                        let _ = std::fs::create_dir_all(p);
                    }
                    let _ = std::fs::copy(objdir.join(&h[..2]).join(h), &to);
                }
            }
            return Ok(legacy);
        }
        Ok(dir)
    })
}

fn substitute(s: &str, map: &[(&str, String)]) -> String {
    let mut out = s.to_string();
    for (k, v) in map {
        if out.contains(k) {
            out = out.replace(k, v);
        }
    }
    out
}

fn forge_jvm(custom: &Value, map: &[(&str, String)]) -> Vec<String> {
    let mut out = vec![];
    for a in custom["arguments"]["jvm"].as_array().into_iter().flatten() {
        match a {
            Value::String(s) => out.push(substitute(s, map)),
            Value::Object(o) => {
                let ok = o
                    .get("rules")
                    .and_then(Value::as_array)
                    .is_none_or(|rules| {
                        rules.iter().all(|r| {
                            let os_match = r["os"]["name"].as_str().is_none_or(|n| n == "windows");
                            if r["action"] == "allow" {
                                os_match
                            } else {
                                !os_match
                            }
                        })
                    });
                if ok {
                    match &o["value"] {
                        Value::String(s) => out.push(substitute(s, map)),
                        Value::Array(v) => out.extend(
                            v.iter()
                                .filter_map(Value::as_str)
                                .map(|s| substitute(s, map)),
                        ),
                        _ => {}
                    }
                }
            }
            _ => {}
        }
    }
    out
}

fn game_args(o: &Opts, vanilla: &Value, custom: Option<&Value>, assets_root: &Path) -> Vec<String> {
    let pick = |v: &Value| -> Vec<Value> {
        if let Some(s) = v["minecraftArguments"].as_str() {
            s.split(' ').map(|x| json!(x)).collect()
        } else {
            v["arguments"]["game"]
                .as_array()
                .cloned()
                .unwrap_or_default()
        }
    };
    let merged = custom
        .filter(|c| c.get("minecraftArguments").is_some() || c.get("arguments").is_some())
        .unwrap_or(vanilla);
    let mut args = pick(merged);
    let legacy = matches!(vanilla["assets"].as_str(), Some("legacy" | "pre-1.6"));
    if args.len() < if legacy { 5 } else { 11 } {
        args.extend(pick(vanilla));
    }
    let a = &o.auth;
    let fields: [(&str, String); 16] = [
        ("${auth_access_token}", a.access_token.clone()),
        ("${auth_session}", a.access_token.clone()),
        ("${auth_player_name}", a.name.clone()),
        ("${auth_uuid}", a.uuid.clone()),
        (
            "${auth_xuid}",
            if a.xuid.is_empty() {
                a.access_token.clone()
            } else {
                a.xuid.clone()
            },
        ),
        ("${user_properties}", "{}".into()),
        ("${user_type}", a.user_type.clone()),
        ("${version_name}", o.mc.clone()),
        (
            "${assets_index_name}",
            o.custom.clone().unwrap_or_else(|| o.mc.clone()),
        ),
        ("${game_directory}", o.game_dir.display().to_string()),
        ("${assets_root}", assets_root.display().to_string()),
        ("${game_assets}", assets_root.display().to_string()),
        ("${version_type}", "release".into()),
        ("${clientid}", a.client_token.clone()),
        (
            "${resolution_width}",
            o.window
                .as_ref()
                .map(|w| w.0.clone())
                .unwrap_or_else(|| "856".into()),
        ),
        (
            "${resolution_height}",
            o.window
                .as_ref()
                .map(|w| w.1.clone())
                .unwrap_or_else(|| "482".into()),
        ),
    ];
    let mut out: Vec<String> = Vec::new();
    let mut appended: Vec<String> = Vec::new();
    for v in args {
        match v {
            Value::String(s) => out.push(
                fields
                    .iter()
                    .find(|(k, _)| *k == s)
                    .map(|(_, v)| v.clone())
                    .unwrap_or(s),
            ),
            Value::Number(n) => out.push(n.to_string()),
            Value::Object(obj) if obj.get("rules").is_none() => match obj.get("value") {
                Some(Value::String(s)) => appended.push(s.clone()),
                Some(Value::Array(vs)) => {
                    appended.extend(vs.iter().filter_map(Value::as_str).map(str::to_string))
                }
                _ => {}
            },
            _ => {}
        }
    }
    out.extend(appended);
    if a.demo {
        out.push("--demo".into());
    }
    if let Some((w, h)) = &o.window {
        out.extend(["--width".into(), w.clone(), "--height".into(), h.clone()]);
    }
    if let Some((host, port)) = &o.join {
        let (maj, min, _) = minor(&o.mc);
        if maj >= 26 || (maj == 1 && min >= 20) {
            out.extend(["--quickPlayMultiplayer".into(), format!("{host}:{port}")]);
        } else {
            out.extend([
                "--server".into(),
                host.clone(),
                "--port".into(),
                port.clone(),
            ]);
        }
    }
    out
}

pub fn prepare<'a>(
    ctx: &'a Ctx,
    o: &'a Opts,
    progress: OnProgress<'a>,
) -> futures_util::future::BoxFuture<'a, Result<Prepared>> {
    Box::pin(async move {
        std::fs::create_dir_all(&o.root)?;
        std::fs::create_dir_all(&o.game_dir)?;
        let dir_id = o.custom.clone().unwrap_or_else(|| o.mc.clone());
        let directory = o.root.join("versions").join(&dir_id);
        let vanilla = version_json(ctx, o, &directory).await?;
        let mc_path = directory.join(format!("{dir_id}.jar"));
        let natives_dir = natives(ctx, o, &vanilla, progress).await?;
        if !mc_path.exists() {
            ctx.log("[Snow Lanzador] Descargando el jar de Minecraft…");
            let c = &vanilla["downloads"]["client"];
            let url = c["url"]
                .as_str()
                .context("La versión no tiene jar de cliente")?;
            net::download_retry(
                &ctx.http,
                url,
                &mc_path,
                net::Expect {
                    sha1: c["sha1"].as_str(),
                    size: c["size"].as_u64(),
                },
                Duration::from_secs(300),
            )
            .await?;
            storage::write_json(&directory.join(format!("{}.json", o.mc)), &vanilla)?;
        }
        let custom = match &o.custom {
            Some(id) => Some(
                super::loaders::read_version_json(&o.root, id)
                    .with_context(|| format!("Falta el perfil de {id}"))?,
            ),
            None => None,
        };
        let libdir = o.root.join("libraries");
        let classes = classpath(ctx, &vanilla, custom.as_ref(), &libdir, progress).await?;
        let assets_root = assets(ctx, o, &vanilla, progress).await?;

        let vid = vanilla["id"].as_str().unwrap_or(&o.mc).to_string();
        let (_, vminor, vpatch) = minor(&vid);
        let mut jvm: Vec<String> = vec![
        "-XX:-UseAdaptiveSizePolicy".into(),
        "-XX:-OmitStackTraceInFastThrow".into(),
        "-Dfml.ignorePatchDiscrepancies=true".into(),
        "-Dfml.ignoreInvalidMinecraftCertificates=true".into(),
        format!("-Djava.library.path={}", natives_dir.display()),
        format!("-Xmx{}", o.mem_max),
        format!("-Xms{}", o.mem_min),
        "-XX:HeapDumpPath=MojangTricksIntelDriversForPerformance_javaw.exe_minecraft.exe.heapdump".into(),
    ];
        jvm.extend(o.custom_args.iter().cloned());
        if (vminor == 18 && vpatch == 0) || vminor == 17 {
            jvm.push("-Dlog4j2.formatMsgNoLookups=true".into());
        }
        if o.forge {
            if let Some(c) = &custom {
                let map = [
                    ("${library_directory}", libdir.display().to_string()),
                    ("${classpath_separator}", ";".to_string()),
                    ("${version_name}", dir_id.clone()),
                    ("${natives_directory}", natives_dir.display().to_string()),
                    ("${launcher_name}", "snow-client".to_string()),
                    ("${launcher_version}", ctx.version.clone()),
                ];
                jvm.extend(forge_jvm(c, &map));
            }
        }
        let main_class = custom
            .as_ref()
            .and_then(|c| c["mainClass"].as_str())
            .or(vanilla["mainClass"].as_str())
            .context("La versión no tiene clase principal")?
            .to_string();
        let mut cp = classes.join(";");
        cp.push(';');
        cp.push_str(&mc_path.display().to_string());
        let mut args = jvm;
        args.extend(["-cp".into(), cp, main_class]);
        args.extend(game_args(o, &vanilla, custom.as_ref(), &assets_root));
        Ok(Prepared {
            args,
            cwd: o.root.clone(),
        })
    })
}

pub fn redacted(args: &[String], token: &str) -> String {
    args.iter()
        .map(|a| {
            if !token.is_empty() && a.contains(token) {
                "********".to_string()
            } else {
                a.clone()
            }
        })
        .collect::<Vec<_>>()
        .join(" ")
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rule_parsing_matches_mclc() {
        assert!(!skip_by_rule(&json!({})));
        assert!(!skip_by_rule(
            &json!({ "rules": [{ "action": "allow", "os": { "name": "windows" } }] })
        ));
        assert!(skip_by_rule(
            &json!({ "rules": [{ "action": "allow", "os": { "name": "linux" } }] })
        ));
        assert!(!skip_by_rule(
            &json!({ "rules": [{ "action": "allow" }, { "action": "disallow", "os": { "name": "osx" } }] })
        ));
    }

    #[test]
    fn maven_path_from_name_with_custom_repo() {
        let f = lib_file(&json!({ "name": "net.fabricmc:intermediary:1.21.1", "url": "https://maven.fabricmc.net/" }), Path::new("L")).unwrap();
        assert_eq!(
            f.path,
            Path::new("L")
                .join("net/fabricmc")
                .join("intermediary")
                .join("1.21.1")
                .join("intermediary-1.21.1.jar")
        );
        assert_eq!(f.url.as_deref(), Some("https://maven.fabricmc.net/net/fabricmc/intermediary/1.21.1/intermediary-1.21.1.jar"));
    }

    #[test]
    fn redacts_token() {
        assert_eq!(
            redacted(&["--accessToken".into(), "abc".into()], "abc"),
            "--accessToken ********"
        );
    }
}
