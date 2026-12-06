use std::collections::HashSet;
use std::path::PathBuf;
use std::time::Duration;

use anyhow::{bail, Result};
use base64::Engine;
use serde_json::{json, Value};

use crate::app::{Ctx, Shared};
use crate::minecraft::{play, prep};
use crate::{anticheat, auth, cosmetics, desktop, mods, net, remote, skins, snow, storage};

pub fn s(a: &Value, k: &str) -> String {
    match a.get(k) {
        Some(Value::String(v)) => v.clone(),
        Some(Value::Number(n)) => n.to_string(),
        Some(Value::Bool(b)) => b.to_string(),
        _ => String::new(),
    }
}

pub fn int(a: &Value, k: &str) -> i64 {
    match a.get(k) {
        Some(Value::Number(n)) => n.as_f64().map(|f| f.floor() as i64).unwrap_or(0),
        Some(Value::String(t)) => t
            .trim()
            .parse::<f64>()
            .map(|f| f.floor() as i64)
            .unwrap_or(0),
        _ => 0,
    }
}

fn auto_mod_ids() -> HashSet<&'static str> {
    let mut s: HashSet<&str> = prep::FPS_MODS.iter().map(|(id, _)| *id).collect();
    s.extend(prep::OPT_MODS.iter().map(|(id, _)| *id));
    s.extend(prep::FPS_RETIRED.iter().map(|(id, _)| *id));
    s.insert(prep::FABRIC_API);
    s.insert(prep::WAVEY_ID);
    s
}

fn valid_mod_id(id: &str) -> bool {
    (2..=64).contains(&id.len())
        && id
            .chars()
            .all(|c| c.is_ascii_alphanumeric() || c == '_' || c == '-')
}

async fn mc_token(ctx: &Ctx) -> Result<String> {
    auth::mc_token(ctx, &ctx.auth).await
}

async fn pick_jars(ctx: &Ctx) -> Option<Vec<PathBuf>> {
    use tauri_plugin_dialog::DialogExt;
    let mut b = ctx
        .app
        .dialog()
        .file()
        .set_title("Añadir mods")
        .add_filter("Mods (.jar)", &["jar"]);
    if let Some(w) = ctx.main_window() {
        b = b.set_parent(&w);
    }
    let (tx, rx) = tokio::sync::oneshot::channel();
    b.pick_files(move |f| {
        let _ = tx.send(f);
    });
    let files = rx.await.ok().flatten()?;
    Some(
        files
            .into_iter()
            .filter_map(|f| f.into_path().ok())
            .collect(),
    )
}

pub fn dispatch(
    ctx: Shared,
    cmd: String,
    a: Value,
) -> futures_util::future::BoxFuture<'static, Result<Value>> {
    Box::pin(async move { dispatch_inner(ctx, &cmd, a).await })
}

async fn dispatch_inner(ctx: Shared, cmd: &str, a: Value) -> Result<Value> {
    let c: &Ctx = &ctx;
    match cmd {
        "inst:open" => {
            let d = c.inst_dir(&a);
            std::fs::create_dir_all(d.join("mods"))?;
            tauri_plugin_opener::open_path(&d, None::<&str>)?;
            Ok(json!(true))
        }
        "inst:optimize" => {
            if a["off"].as_bool() == Some(true) {
                let _ = std::fs::remove_file(c.inst_dir(&a).join(prep::OPT_MARKER));
                return Ok(json!(true));
            }
            let mc = s(&a, "ver");
            if !prep::at_least_1165(&mc) {
                bail!("Las instancias optimizadas necesitan Minecraft 1.16.5 o superior.");
            }
            let dir = c.inst_dir(&a);
            let mods_d = dir.join("mods");
            std::fs::create_dir_all(&mods_d)?;
            std::fs::write(dir.join(prep::OPT_MARKER), "1")?;
            let _ = std::fs::remove_file(dir.join(".snow-perf"));
            prep::apply_perf_options(&dir, &mc, "max")?;
            let _ = prep::tune_dynamic_fps(c, &dir);
            prep::ensure_fabric_api(c, &mods_d, &mc, "Instancia optimizada").await;
            prep::ensure_fps_boost(c, &mods_d, &mc, true).await?;
            let n = mods::read_meta(&mods_d)
                .values()
                .filter(|m| {
                    m["id"].as_str().is_some_and(|id| {
                        prep::FPS_MODS.iter().chain(&prep::OPT_MODS).any(|(x, _)| *x == id)
                    })
                })
                .count();
            Ok(json!({ "mods": n }))
        }
        "inst:share" => {
            let dir = c.inst_dir(&a);
            let meta = mods::read_meta(&dir.join("mods"));
            let skip = auto_mod_ids();
            let list: Vec<Value> = meta
                .values()
                .filter(|m| m["id"].as_str().is_some_and(|id| !skip.contains(id)))
                .map(|m| json!({ "id": m["id"], "name": m["name"].as_str().filter(|n| !n.is_empty()).or(m["id"].as_str()) }))
                .take(60)
                .collect();
            let snow_cfg = storage::read_json(&dir.join("config").join("snow-client.json"))
                .unwrap_or(Value::Null);
            let ram = a["ram"]
                .as_f64()
                .or_else(|| s(&a, "ram").parse().ok())
                .filter(|r| *r > 0.0)
                .unwrap_or(4096.0);
            let name: String = s(&a, "name").chars().take(28).collect();
            let data = json!({ "v": 1, "name": name, "ver": a["ver"], "loader": a["loader"], "ram": ram, "mods": list, "snow": snow_cfg });
            let code = c
                .snow
                .rpc(
                    c,
                    &c.auth,
                    "snow_share_put",
                    json!({ "p_data": data }),
                    true,
                )
                .await?;
            Ok(json!({ "code": code, "mods": list.len() }))
        }
        "inst:get" => {
            let code = s(&a, "code").trim().to_uppercase();
            let mut d = c
                .snow
                .rpc(
                    c,
                    &c.auth,
                    "snow_share_get",
                    json!({ "p_code": code }),
                    false,
                )
                .await?;
            let ver_re = regex::Regex::new(r"^\d+(\.\d+){1,2}$")?;
            let ver_ok = d["ver"].as_str().is_some_and(|v| ver_re.is_match(v));
            let loader_ok = matches!(
                d["loader"].as_str(),
                Some("fabric" | "forge" | "quilt" | "vanilla")
            );
            if !d.is_object() || !ver_ok || !loader_ok {
                bail!("El código no trae una instancia válida");
            }
            let mods_list: Vec<Value> = d["mods"]
                .as_array()
                .cloned()
                .unwrap_or_default()
                .into_iter()
                .filter(|m| m["id"].as_str().is_some_and(valid_mod_id))
                .take(60)
                .map(|m| {
                    let name: String = m["name"]
                        .as_str()
                        .or(m["id"].as_str())
                        .unwrap_or("")
                        .chars()
                        .take(60)
                        .collect();
                    json!({ "id": m["id"], "name": name })
                })
                .collect();
            d["mods"] = Value::Array(mods_list);
            let name: String = d["name"].as_str().unwrap_or("").chars().take(28).collect();
            d["name"] = json!(name);
            d["ram"] = json!(d["ram"]
                .as_f64()
                .filter(|r| *r > 0.0)
                .unwrap_or(4096.0)
                .clamp(1024.0, 16384.0));
            if !d["snow"].is_null() && !d["snow"].is_object() {
                d["snow"] = Value::Null;
            }
            Ok(d)
        }
        "inst:apply" => {
            let dir = c.inst_dir(&json!({ "ver": a["ver"], "loader": a["loader"] }));
            let mods_d = dir.join("mods");
            std::fs::create_dir_all(&mods_d)?;
            if a["snow"].is_object() {
                std::fs::create_dir_all(dir.join("config"))?;
                std::fs::write(
                    dir.join("config").join("snow-client.json"),
                    a["snow"].to_string(),
                )?;
            }
            let (ver, loader) = (s(&a, "ver"), s(&a, "loader"));
            let (mut ok, mut bad) = (0, Vec::<String>::new());
            for m in a["mods"].as_array().cloned().unwrap_or_default() {
                let id = m["id"].as_str().unwrap_or("");
                let name = m["name"].as_str().unwrap_or(id).to_string();
                if valid_mod_id(id)
                    && mods::install_one(c, &mods_d, id, &ver, &loader, json!({ "name": name }))
                        .await
                        .is_ok()
                {
                    ok += 1;
                } else {
                    bad.push(name);
                }
            }
            Ok(json!({ "ok": ok, "bad": bad }))
        }

        "settings:get" => Ok(c.set()),
        "settings:save" => {
            let mut next = json!({});
            if let Some(bg) = c.set().get("bgNotify") {
                next["bgNotify"] = bg.clone();
            }
            if let (Some(dst), Some(src)) = (next.as_object_mut(), a.as_object()) {
                for (k, v) in src {
                    dst.insert(k.clone(), v.clone());
                }
            }
            c.save_settings(next)?;
            crate::discord::wake();
            Ok(json!(true))
        }
        "win" => {
            if let Some(w) = c.main_window() {
                match a.as_str().unwrap_or("") {
                    "min" => w.minimize()?,
                    "max" => {
                        if w.is_maximized()? {
                            w.unmaximize()?
                        } else {
                            w.maximize()?
                        }
                    }
                    "close" => w.close()?,
                    "tray" => desktop::to_tray(&c.app),
                    "drag" => w.start_dragging()?,
                    _ => {}
                }
            }
            Ok(json!(true))
        }
        "app:restart" => {
            crate::restart(&c.app);
            Ok(json!(true))
        }
        "app:quit" => {
            desktop::quit(&c.app);
            Ok(json!(true))
        }
        "app:version" => Ok(json!(c.version)),
        "discord:status" => Ok(crate::discord::status()),
        "discord:page" => {
            crate::discord::set_page(&s(&a, "page"), &s(&a, "player"));
            Ok(json!(true))
        }
        "update:download" => c.updates.download(c, &s(&a, "url")).await,
        "update:install" => c.updates.install(c, &s(&a, "file")),
        "open:ext" => {
            let url = s(&a, "url");
            let l = url.to_lowercase();
            if !(l.starts_with("http://") || l.starts_with("https://")) {
                bail!("Enlace no válido");
            }
            desktop::open_external(&url);
            Ok(json!(true))
        }
        "partners:list" => {
            let cfg = c.remote.get(c).await;
            Ok(match cfg.get("partners") {
                Some(Value::Array(list)) => Value::Array(list.clone()),
                _ => json!([]),
            })
        }
        "patchnotes" => Ok(json!([])),
        "terms:get" => {
            let t = storage::read_json_or(&c.ud_file("terms.json"), json!({}));
            Ok(json!(t
                .get("version")
                .and_then(Value::as_str)
                .unwrap_or("")))
        }
        "terms:accept" => {
            storage::write_json(
                &c.ud_file("terms.json"),
                &json!({ "version": s(&a, "version"), "at": now_iso() }),
            )?;
            Ok(json!(true))
        }
        "legacy:imported" => {
            let keys = a.get("keys").cloned().unwrap_or(Value::Null);
            storage::write_json(
                &c.ud_file("tauri-import.json"),
                &json!({ "at": now_iso(), "keys": keys }),
            )?;
            Ok(json!(true))
        }

        "shop:info" => {
            if snow::on(c) {
                return Ok(json!("supabase"));
            }
            let cfg = storage::read_json_or(&c.base.join("app-config.json"), json!({}));
            Ok(json!(cfg["shopApi"]
                .as_str()
                .unwrap_or("")
                .trim_end_matches('/')))
        }
        "shop:call" => {
            let route = s(&a, "route");
            let b = a["body"].clone();
            if snow::on(c) {
                return match route.as_str() {
                    "shop" => c.snow.rpc(c, &c.auth, "snow_shop", json!({}), false).await,
                    "me" => c.snow.rpc(c, &c.auth, "snow_me", json!({}), true).await,
                    "claim" => c.snow.rpc(c, &c.auth, "snow_claim", json!({}), true).await,
                    "buy" => {
                        c.snow
                            .rpc(c, &c.auth, "snow_buy", json!({ "p_id": s(&b, "id") }), true)
                            .await
                    }
                    "redeem" => {
                        c.snow
                            .rpc(
                                c,
                                &c.auth,
                                "snow_redeem",
                                json!({ "p_code": s(&b, "code") }),
                                true,
                            )
                            .await
                    }
                    _ => bail!("Los pagos aún no están disponibles"),
                };
            }
            let cfg = storage::read_json_or(&c.base.join("app-config.json"), json!({}));
            let base = cfg["shopApi"]
                .as_str()
                .unwrap_or("")
                .trim_end_matches('/')
                .to_string();
            if base.is_empty() {
                bail!("La tienda en línea no está configurada");
            }
            if !regex::Regex::new(r"^[a-zA-Z-]+(\?[\w=&%-]*)?$")?.is_match(&route) {
                bail!("Ruta no válida");
            }
            let method = reqwest::Method::from_bytes(s(&a, "method").to_uppercase().as_bytes())
                .unwrap_or(reqwest::Method::GET);
            let mut req = c.http.request(method, format!("{base}/api/{route}"));
            if route != "shop" {
                req = req.bearer_auth(mc_token(c).await?);
            }
            if !b.is_null() {
                req = req.json(&b);
            }
            let r = req.send().await?;
            let st = r.status();
            let j: Value = r.json().await.unwrap_or(json!({}));
            if !st.is_success() {
                bail!(
                    "{}",
                    j["error"]
                        .as_str()
                        .map(str::to_string)
                        .unwrap_or_else(|| format!("El servidor respondió {}", st.as_u16()))
                );
            }
            Ok(j)
        }

        "social:get" => {
            let st = match c.game.playing_version() {
                Some(v) => json!({ "p_status": "playing", "p_detail": format!("Minecraft {v}") }),
                None => json!({ "p_status": "launcher", "p_detail": null }),
            };
            c.snow.rpc(c, &c.auth, "snow_social", st, true).await
        }
        "social:friend" => {
            c.snow
                .rpc(
                    c,
                    &c.auth,
                    "snow_friend",
                    json!({ "p_name": s(&a, "name"), "p_action": s(&a, "action") }),
                    true,
                )
                .await
        }
        "chat:send" => {
            c.snow
                .rpc(
                    c,
                    &c.auth,
                    "snow_chat_send",
                    json!({ "p_to": s(&a, "to"), "p_body": s(&a, "body") }),
                    true,
                )
                .await
        }
        "chat:poll" => {
            c.snow
                .rpc(
                    c,
                    &c.auth,
                    "snow_chat_poll",
                    json!({ "p_after": int(&a, "after").max(0) }),
                    true,
                )
                .await
        }
        "global:poll" => {
            c.snow
                .rpc(
                    c,
                    &c.auth,
                    "snow_global_poll",
                    json!({ "p_after": int(&a, "after").max(0) }),
                    true,
                )
                .await
        }
        "global:send" => {
            c.snow
                .rpc(
                    c,
                    &c.auth,
                    "snow_global_send",
                    json!({ "p_body": s(&a, "body") }),
                    true,
                )
                .await
        }
        "global:mod" => {
            let minutes = Some(int(&a, "minutes")).filter(|m| *m != 0).unwrap_or(10);
            let args =
                json!({ "p_id": int(&a, "id"), "p_action": s(&a, "action"), "p_minutes": minutes });
            c.snow.rpc(c, &c.auth, "snow_global_mod", args, true).await
        }
        "news:list" => {
            c.snow
                .rpc(c, &c.auth, "snow_news", json!({ "p_limit": 60 }), false)
                .await
        }
        "news:can" => Ok(c
            .snow
            .rpc(c, &c.auth, "snow_news_can", json!({}), true)
            .await
            .unwrap_or(json!(false))),
        "news:pick" => c.news.pick(c).await,
        "news:upload" => c.news.upload(c, &s(&a, "path")).await,
        "news:post" => {
            let data = if a["data"].is_object() {
                a["data"].clone()
            } else {
                json!({})
            };
            c.snow
                .rpc(
                    c,
                    &c.auth,
                    "snow_news_post",
                    json!({ "p_data": data }),
                    true,
                )
                .await
        }
        "news:hide" => {
            c.snow
                .rpc(
                    c,
                    &c.auth,
                    "snow_news_hide",
                    json!({ "p_id": int(&a, "id") }),
                    true,
                )
                .await
        }
        "links:get" => c.snow.rpc(c, &c.auth, "snow_links", json!({}), true).await,
        "links:unlink" => {
            c.snow
                .rpc(
                    c,
                    &c.auth,
                    "snow_unlink",
                    json!({ "p_provider": s(&a, "provider") }),
                    true,
                )
                .await
        }
        "links:start" => {
            let key = c.snow.session(c, &c.auth).await?.key;
            let r = c
                .http
                .post(format!(
                    "{}/functions/v1/snow-link/start",
                    c.cfg.supabase_url
                ))
                .header("apikey", &c.cfg.supabase_key)
                .bearer_auth(&c.cfg.supabase_key)
                .json(&json!({ "key": key, "provider": s(&a, "provider") }))
                .timeout(Duration::from_secs(15))
                .send()
                .await?;
            let st = r.status();
            let j: Value = r.json().await.unwrap_or(json!({}));
            let Some(url) = j["url"].as_str().filter(|_| st.is_success()) else {
                bail!(
                    "{}",
                    j["error"]
                        .as_str()
                        .unwrap_or("No se pudo iniciar la vinculación")
                );
            };
            desktop::open_external(url);
            Ok(json!(true))
        }

        "remote:get" => {
            let v = c.remote.get(c).await;
            let d = c.inst_dir(&json!({}));
            if d.exists() {
                let _ = prep::write_ranks(c, &d);
            }
            Ok(v)
        }
        "admin:auth" => c.remote.auth(&s(&a, "password")).await,
        "admin:status" => c.remote.status(c),
        "admin:repo" => c.remote.set_repo(c, &a),
        "admin:token" => c.remote.set_token(c, &s(&a, "token")),
        "admin:load" => c.remote.load_current(c).await,
        "admin:publish" => {
            c.remote
                .publish(c, &c.snow, &c.auth, a["config"].clone())
                .await
        }

        "versions" => {
            let m = net::fetch_json(
                &c.http,
                "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json",
            )
            .await?;
            let list = m["versions"]
                .as_array()
                .into_iter()
                .flatten()
                .filter(|v| {
                    v["type"] == "release" && v["id"].as_str().is_some_and(prep::at_least_119)
                })
                .map(|v| v["id"].clone())
                .collect();
            Ok(Value::Array(list))
        }
        "repair" => {
            let v = s(&a, "version");
            if v.is_empty() || v.contains(['/', '\\']) || v.contains("..") {
                bail!("Versión no válida");
            }
            let d = c.root(&a).join("versions").join(&v);
            if d.exists() {
                std::fs::remove_dir_all(&d)?;
            }
            Ok(json!(true))
        }
        "play" => play::play(ctx.clone(), a).await,
        "game:status" => Ok(c.game.state()),
        "game:stop" => {
            c.game.stop();
            Ok(json!(true))
        }

        "mods:search" => {
            let def = match c.set_str("loader").as_deref() {
                Some("forge") => "forge",
                _ => "fabric",
            };
            mods::search(c, &a, def).await
        }
        "mods:list" => Ok(mods::list(&c.inst_dir(&a).join("mods"))),
        "mods:install" => {
            let cache = remote::cached(c);
            let meta = if a["meta"].is_object() {
                a["meta"].clone()
            } else {
                json!({})
            };
            let slug = meta["slug"]
                .as_str()
                .map(str::to_string)
                .unwrap_or_else(|| s(&a, "id"));
            let blocked = anticheat::is_blocked_id(&slug, cache.as_ref()).or_else(|| {
                anticheat::is_blocked_id(meta["name"].as_str().unwrap_or(""), cache.as_ref())
            });
            if let Some(b) = blocked {
                bail!("Snow Anticheat: {b} no está permitido en Snow Client.");
            }
            let loader = Some(s(&a, "loader"))
                .filter(|l| !l.is_empty())
                .unwrap_or_else(|| "fabric".into());
            mods::install_one(
                c,
                &c.inst_dir(&a).join("mods"),
                &s(&a, "id"),
                &s(&a, "ver"),
                &loader,
                meta,
            )
            .await?;
            Ok(json!(true))
        }
        "mods:toggle" => {
            mods::toggle(&c.inst_dir(&a).join("mods"), &s(&a, "file"))?;
            Ok(json!(true))
        }
        "mods:del" => {
            mods::del(&c.inst_dir(&a).join("mods"), &s(&a, "file"))?;
            Ok(json!(true))
        }
        "mods:add" => {
            let Some(files) = pick_jars(c).await else {
                return Ok(json!(0));
            };
            let cache = remote::cached(c);
            let rules = anticheat::rules(cache.as_ref());
            let (mut ok, mut bad) = (Vec::new(), Vec::new());
            for f in files {
                match anticheat::check_jar(&f, &rules) {
                    Some(h) => bad.push(format!(
                        "{} ({})",
                        f.file_name()
                            .map(|n| n.to_string_lossy().to_string())
                            .unwrap_or_default(),
                        h.name
                    )),
                    None => ok.push(f),
                }
            }
            let n = mods::add_files(&c.inst_dir(&a).join("mods"), &ok)?;
            if !bad.is_empty() {
                let rest = if n > 0 {
                    format!(". Los demás ({n}) se añadieron.")
                } else {
                    String::new()
                };
                bail!("Snow Anticheat no permite: {}{rest}", bad.join(", "));
            }
            Ok(json!(n))
        }
        "mods:update" => {
            let loader = Some(s(&a, "loader"))
                .filter(|l| !l.is_empty())
                .unwrap_or_else(|| "fabric".into());
            Ok(json!(
                mods::update(c, &c.inst_dir(&a).join("mods"), &s(&a, "ver"), &loader).await?
            ))
        }

        "cosmetics:get" => Ok(cosmetics::read(
            &c.ud_file("cosmetics.json"),
            json!({ "enabled": true, "equipped": {}, "custom": [] }),
        )),
        "cosmetics:save" => {
            let st = cosmetics::save_master(&c.ud_file("cosmetics.json"), &a)?;
            let key = c.snow.key(c, &c.auth).await;
            let _ = cosmetics::install(
                &c.inst_dir(&json!({})),
                &st,
                &c.cfg.supabase_url,
                &key,
                &c.cfg.supabase_key,
            );
            let (c2, st2) = (ctx.clone(), st.clone());
            tokio::spawn(play::push_cosmetics(c2, st2));
            Ok(json!(true))
        }
        "cosmetics:asset" => {
            let rel = s(&a, "path").replace('\\', "/");
            let ok = rel.starts_with("cosmetics/")
                && rel.to_lowercase().ends_with(".png")
                && !rel.split('/').any(|p| p == ".." || p.is_empty());
            let asset = if ok {
                c.app.asset_resolver().get(rel.clone())
            } else {
                None
            };
            let Some(asset) = asset.filter(|a| a.bytes().starts_with(b"\x89PNG")) else {
                bail!("Recurso no válido")
            };
            Ok(
                json!({ "data": format!("data:image/png;base64,{}", base64::engine::general_purpose::STANDARD.encode(asset.bytes())) }),
            )
        }
        "cosmetics:skin" => c.skins.get(c, &s(&a, "uuid"), &s(&a, "name")).await,
        "skin:png" => skins::skin_png(c, &a).await,
        "skin" => {
            skins::upload_skin(
                c,
                &mc_token(c).await?,
                &s(&a, "src"),
                a["slim"].as_bool().unwrap_or(false),
            )
            .await
        }
        "capes:list" => skins::capes_list(c, &mc_token(c).await?).await,
        "capes:set" => skins::capes_set(c, &mc_token(c).await?, &s(&a, "id")).await,

        "acc:list" => Ok(auth::public(&auth::load(c))),
        "acc:add" => {
            let r = auth::add_account(c, &c.auth).await?;
            c.snow.reset(c);
            Ok(r)
        }
        "acc:use" => auth::use_account(c, &c.auth, a.as_str().unwrap_or("")),
        "acc:del" => auth::del_account(c, &c.auth, a.as_str().unwrap_or("")),

        "logs:share" => {
            let r = c
                .http
                .post("https://api.mclo.gs/1/log")
                .form(&[("content", s(&a, "text"))])
                .send()
                .await?;
            let j: Value = r.json().await?;
            if j["success"].as_bool() != Some(true) {
                bail!("{}", j["error"].as_str().unwrap_or("No se pudo subir"));
            }
            Ok(j["url"].clone())
        }
        "srv:list" => Ok(
            json!({ "list": [], "ip": "127.0.0.1", "maxram": total_ram_mb(), "domain": "localhost" }),
        ),
        "srv:pubip" => Ok(
            match net::fetch_json(&c.http, "https://api.ipify.org?format=json").await {
                Ok(j) => j["ip"].clone(),
                Err(_) => json!("127.0.0.1"),
            },
        ),
        "srv:world" | "srv:start" | "srv:stop" | "srv:cmd" | "srv:del" | "srv:open" => {
            bail!("Los servidores propios aún no están disponibles en esta versión")
        }
        _ => bail!("Comando desconocido: {cmd}"),
    }
}

pub fn now_iso() -> String {
    let d = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .unwrap_or_default();
    iso_from_millis(d.as_millis() as i64)
}

pub fn now_ms() -> i64 {
    std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.as_millis() as i64)
        .unwrap_or(0)
}

pub fn iso_from_millis(ms: i64) -> String {
    let secs = ms.div_euclid(1000);
    let millis = ms.rem_euclid(1000);
    let days = secs.div_euclid(86_400);
    let rem = secs.rem_euclid(86_400);
    let (h, m, sec) = (rem / 3600, (rem % 3600) / 60, rem % 60);
    let z = days + 719_468;
    let era = z.div_euclid(146_097);
    let doe = z.rem_euclid(146_097);
    let yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365;
    let y = yoe + era * 400;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
    let mp = (5 * doy + 2) / 153;
    let d = doy - (153 * mp + 2) / 5 + 1;
    let mo = if mp < 10 { mp + 3 } else { mp - 9 };
    let y = if mo <= 2 { y + 1 } else { y };
    format!("{y:04}-{mo:02}-{d:02}T{h:02}:{m:02}:{sec:02}.{millis:03}Z")
}

pub fn total_ram_mb() -> u64 {
    use windows::Win32::System::SystemInformation::{GlobalMemoryStatusEx, MEMORYSTATUSEX};
    let mut st = MEMORYSTATUSEX {
        dwLength: std::mem::size_of::<MEMORYSTATUSEX>() as u32,
        ..Default::default()
    };
    if unsafe { GlobalMemoryStatusEx(&mut st) }.is_ok() {
        st.ullTotalPhys / 1_048_576
    } else {
        0
    }
}

pub fn free_ram_mb() -> u64 {
    use windows::Win32::System::SystemInformation::{GlobalMemoryStatusEx, MEMORYSTATUSEX};
    let mut st = MEMORYSTATUSEX {
        dwLength: std::mem::size_of::<MEMORYSTATUSEX>() as u32,
        ..Default::default()
    };
    if unsafe { GlobalMemoryStatusEx(&mut st) }.is_ok() {
        st.ullAvailPhys / 1_048_576
    } else {
        0
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn iso_matches_javascript_format() {
        assert_eq!(iso_from_millis(0), "1970-01-01T00:00:00.000Z");
        assert_eq!(
            iso_from_millis(1_795_000_000_123),
            "2026-11-18T11:06:40.123Z"
        );
    }
}
