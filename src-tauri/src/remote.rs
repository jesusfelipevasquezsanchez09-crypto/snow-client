use std::sync::Mutex;
use std::time::{Duration, Instant};

use anyhow::{bail, Result};
use base64::Engine;
use serde_json::{json, Value};
use sha2::{Digest, Sha256};

use crate::app::Ctx;
use crate::auth::AuthState;
use crate::snow::{self, Snow};
use crate::storage::{self, secret::SecretFile};

const PASS_HASH: &str = "9f505a1e7bbd538c0a2d7bc3f19d56985a90d69c82e068d902a2a987024e42d5";
const RANK_ORDER: [&str; 13] = [
    "owner",
    "manager",
    "admin",
    "srmod",
    "mod",
    "srstaff",
    "staff",
    "partner",
    "famoso",
    "mediaplus",
    "media",
    "snowplus",
    "comprador",
];

#[derive(Default)]
pub struct Admin {
    ok: bool,
    pass: String,
    fails: u32,
    lock_until: Option<Instant>,
}

#[derive(Default)]
pub struct Remote {
    admin: Mutex<Admin>,
}

pub fn cached(ctx: &Ctx) -> Option<Value> {
    storage::read_json(&ctx.ud_file("remote-cache.json"))
}

fn token_store(ctx: &Ctx) -> SecretFile {
    SecretFile {
        new: ctx.ud_file("admin-token.v2"),
        legacy: Some(ctx.ud_file("admin-token.bin")),
        legacy_encrypted: true,
    }
}

fn repo_info(ctx: &Ctx) -> (String, String, String) {
    let o = storage::read_json_or(&ctx.ud_file("admin-repo.json"), json!({}));
    let app = storage::read_json_or(&ctx.base.join("app-config.json"), json!({}));
    let pick = |k: &str, d: &str| {
        o[k].as_str()
            .filter(|s| !s.is_empty())
            .or_else(|| app[k].as_str().filter(|s| !s.is_empty()))
            .unwrap_or(d)
            .to_string()
    };
    (
        pick("repo", ""),
        pick("branch", "main"),
        pick("path", "snow-config.json"),
    )
}

fn raw_url(ctx: &Ctx) -> String {
    let (repo, branch, path) = repo_info(ctx);
    if repo.is_empty() {
        String::new()
    } else {
        format!("https://raw.githubusercontent.com/{repo}/{branch}/{path}")
    }
}

impl Remote {
    pub fn get<'a>(&'a self, ctx: &'a Ctx) -> futures_util::future::BoxFuture<'a, Value> {
        Box::pin(async move {
            let mut cfg = self.get_config(ctx).await;
            if let Some(rel) = latest_release(ctx).await {
                if with_release(&mut cfg, rel) {
                    let _ = storage::write_json(&ctx.ud_file("remote-cache.json"), &cfg);
                }
            }
            cfg
        })
    }

    fn get_config<'a>(&'a self, ctx: &'a Ctx) -> futures_util::future::BoxFuture<'a, Value> {
        Box::pin(async move {
            if snow::on(ctx) {
                if let Ok(j) = snow::call(ctx, "snow_config", json!({})).await {
                    if j.is_object() {
                        let _ = storage::write_json(&ctx.ud_file("remote-cache.json"), &j);
                        return j;
                    }
                }
                return cached(ctx).unwrap_or(Value::Null);
            }
            let u = raw_url(ctx);
            if !u.is_empty() {
                let url = format!("{u}?t={}", crate::commands::now_ms());
                if let Ok(r) = ctx
                    .http
                    .get(url)
                    .header("Cache-Control", "no-cache")
                    .send()
                    .await
                {
                    if r.status().is_success() {
                        if let Ok(j) = r.json::<Value>().await {
                            let _ = storage::write_json(&ctx.ud_file("remote-cache.json"), &j);
                            return j;
                        }
                    }
                }
            }
            cached(ctx).unwrap_or(Value::Null)
        })
    }

    fn need(&self) -> Result<()> {
        if !self.admin.lock().map(|a| a.ok).unwrap_or(false) {
            bail!("Acceso de administrador requerido");
        }
        Ok(())
    }

    pub fn auth<'a>(
        &'a self,
        password: &'a str,
    ) -> futures_util::future::BoxFuture<'a, Result<Value>> {
        Box::pin(async move {
            if let Ok(a) = self.admin.lock() {
                if a.lock_until.is_some_and(|t| Instant::now() < t) {
                    bail!("Demasiados intentos. Espera un minuto.");
                }
            }
            tokio::time::sleep(Duration::from_millis(600)).await;
            let h = hex::encode(Sha256::digest(
                format!("snow-admin-v1:{password}").as_bytes(),
            ));
            let ok = h.len() == PASS_HASH.len()
                && h.bytes()
                    .zip(PASS_HASH.bytes())
                    .fold(0u8, |acc, (x, y)| acc | (x ^ y))
                    == 0;
            let mut a = self
                .admin
                .lock()
                .map_err(|_| anyhow::anyhow!("estado bloqueado"))?;
            if !ok {
                a.fails += 1;
                if a.fails >= 5 {
                    a.lock_until = Some(Instant::now() + Duration::from_secs(60));
                    a.fails = 0;
                }
                bail!("Contraseña incorrecta");
            }
            a.fails = 0;
            a.ok = true;
            a.pass = password.to_string();
            Ok(json!(true))
        })
    }

    pub fn status(&self, ctx: &Ctx) -> Result<Value> {
        self.need()?;
        if snow::on(ctx) {
            return Ok(json!({ "supabase": true }));
        }
        let (repo, branch, path) = repo_info(ctx);
        Ok(
            json!({ "hasToken": token_store(ctx).read(&ctx.ud).is_some(), "url": raw_url(ctx), "repo": repo, "branch": branch, "path": path }),
        )
    }

    pub fn set_repo(&self, ctx: &Ctx, a: &Value) -> Result<Value> {
        self.need()?;
        let repo = a["repo"].as_str().unwrap_or("");
        let ok = regex::Regex::new(r"^[\w.-]+/[\w.-]+$")?.is_match(repo);
        if !ok {
            bail!("El repositorio debe tener el formato usuario/repositorio");
        }
        let branch = a["branch"]
            .as_str()
            .filter(|s| !s.is_empty())
            .unwrap_or("main");
        let path = a["path"]
            .as_str()
            .filter(|s| !s.is_empty())
            .unwrap_or("snow-config.json");
        storage::write_json(
            &ctx.ud_file("admin-repo.json"),
            &json!({ "repo": repo, "branch": branch, "path": path }),
        )?;
        self.status(ctx)
    }

    pub fn set_token(&self, ctx: &Ctx, token: &str) -> Result<Value> {
        self.need()?;
        let t = token.trim();
        if t.is_empty() {
            token_store(ctx).remove()
        } else {
            token_store(ctx).write(t)?
        }
        Ok(json!(true))
    }

    pub fn load_current<'a>(
        &'a self,
        ctx: &'a Ctx,
    ) -> futures_util::future::BoxFuture<'a, Result<Value>> {
        Box::pin(async move {
            self.need()?;
            let v = self.get(ctx).await;
            Ok(if v.is_null() { json!({}) } else { v })
        })
    }

    pub fn publish<'a>(
        &'a self,
        ctx: &'a Ctx,
        snow_state: &'a Snow,
        auth_state: &'a AuthState,
        cfg: Value,
    ) -> futures_util::future::BoxFuture<'a, Result<Value>> {
        Box::pin(async move {
            self.need()?;
            let pass = self
                .admin
                .lock()
                .map(|a| a.pass.clone())
                .unwrap_or_default();
            let mut data = cfg.clone();
            if let Some(o) = data.as_object_mut() {
                o.remove("rev");
            }
            if snow::on(ctx) {
                let rev = snow_state
                    .rpc(
                        ctx,
                        auth_state,
                        "snow_admin_publish",
                        json!({ "p_pass": pass, "p_data": data }),
                        false,
                    )
                    .await?;
                let mut cache = cfg;
                cache["rev"] = rev.clone();
                storage::write_json(&ctx.ud_file("remote-cache.json"), &cache)?;
                return Ok(rev);
            }
            let (repo, branch, path) = repo_info(ctx);
            let Some(tok) = token_store(ctx).read(&ctx.ud) else {
                bail!("Falta el token de GitHub")
            };
            if repo.is_empty() {
                bail!("Configura primero el repositorio de GitHub");
            }
            let rev = crate::commands::now_ms();
            data["rev"] = json!(rev);
            let api = format!("https://api.github.com/repos/{repo}/contents/{path}");
            let gh = |req: reqwest::RequestBuilder| {
                req.bearer_auth(&tok)
                    .header("User-Agent", "SnowClient-Admin")
                    .header("Accept", "application/vnd.github+json")
            };
            let g = gh(ctx.http.get(format!("{api}?ref={branch}")))
                .send()
                .await?;
            let sha = if g.status().is_success() {
                g.json::<Value>().await?["sha"].as_str().map(str::to_string)
            } else if g.status().as_u16() != 404 {
                bail!(
                    "GitHub respondió {} (revisa repositorio y token)",
                    g.status().as_u16()
                );
            } else {
                None
            };
            let content =
                base64::engine::general_purpose::STANDARD.encode(storage::to_json_1(&data)?);
            let mut body = json!({ "message": format!("Actualización Snow Client {}", crate::commands::now_iso()), "branch": branch, "content": content });
            if let Some(sha) = sha {
                body["sha"] = json!(sha);
            }
            let p = gh(ctx.http.put(&api)).json(&body).send().await?;
            if !p.status().is_success() {
                bail!("No se pudo publicar ({}). El token necesita permiso \"Contents: Read and write\".", p.status().as_u16());
            }
            storage::write_json(&ctx.ud_file("remote-cache.json"), &data)?;
            Ok(json!(rev))
        })
    }
}

pub fn ranks_map(ctx: &Ctx) -> serde_json::Map<String, Value> {
    let mut out = serde_json::Map::new();
    let Some(c) = cached(ctx) else { return out };
    let Some(src) = c.get("ranks").and_then(Value::as_object) else {
        return out;
    };
    for id in RANK_ORDER {
        for n in src.get(id).and_then(Value::as_array).into_iter().flatten() {
            let k: String = n
                .as_str()
                .unwrap_or("")
                .chars()
                .filter(|c| c.is_ascii_alphanumeric() || *c == '_')
                .take(16)
                .collect::<String>()
                .to_lowercase();
            if !k.is_empty() && !out.contains_key(&k) {
                out.insert(k, json!(id));
            }
        }
    }
    out
}

fn newer(a: &str, b: &str) -> bool {
    let p = |s: &str| {
        s.split('.')
            .map(|n| n.parse::<i64>().unwrap_or(0))
            .collect::<Vec<_>>()
    };
    let (x, y) = (p(a), p(b));
    for i in 0..3 {
        let (xi, yi) = (
            x.get(i).copied().unwrap_or(0),
            y.get(i).copied().unwrap_or(0),
        );
        if xi != yi {
            return xi > yi;
        }
    }
    false
}

fn releases_repo(ctx: &Ctx) -> Option<String> {
    let app = storage::read_json_or(&ctx.base.join("app-config.json"), json!({}));
    app["releases"]
        .as_str()
        .map(str::trim)
        .filter(|r| {
            r.split('/').count() == 2
                && r.chars()
                    .all(|c| c.is_ascii_alphanumeric() || "-_./".contains(c))
        })
        .map(str::to_string)
}

fn update_from_release(rel: &Value) -> Option<Value> {
    if rel["draft"] == true || rel["prerelease"] == true {
        return None;
    }
    let version = rel["tag_name"]
        .as_str()?
        .trim_start_matches(['v', 'V'])
        .to_string();
    let assets = rel["assets"].as_array()?;
    let url = |name: &str| {
        assets
            .iter()
            .find(|a| a["name"] == name)
            .and_then(|a| a["browser_download_url"].as_str())
            .filter(|u| u.starts_with("https://"))
            .map(str::to_string)
    };
    let exe = url("SnowClient-Setup.exe")?;
    url("SnowClient-Setup.exe.sig")?;
    let notes = rel["body"].as_str().unwrap_or("").trim().to_string();
    Some(json!({ "version": version, "url": exe, "notes": notes, "from": "github" }))
}

fn with_release(cfg: &mut Value, rel: Value) -> bool {
    let cur = cfg["update"]["version"].as_str().unwrap_or("0");
    let Some(v) = rel["version"].as_str() else {
        return false;
    };
    if !newer(v, cur) || !cfg.is_object() && !cfg.is_null() {
        return false;
    }
    if cfg.is_null() {
        *cfg = json!({});
    }
    cfg["update"] = rel;
    true
}

async fn latest_release(ctx: &Ctx) -> Option<Value> {
    static LAST: Mutex<Option<(Instant, Option<Value>)>> = Mutex::new(None);
    if let Ok(l) = LAST.lock() {
        if let Some((_, v)) = l
            .as_ref()
            .filter(|(t, _)| t.elapsed() < Duration::from_secs(20 * 60))
        {
            return v.clone();
        }
    }
    let repo = releases_repo(ctx)?;
    let got = async {
        let r = ctx
            .http
            .get(format!(
                "https://api.github.com/repos/{repo}/releases/latest"
            ))
            .header("User-Agent", "SnowClient")
            .header("Accept", "application/vnd.github+json")
            .timeout(Duration::from_secs(10))
            .send()
            .await
            .ok()?;
        if !r.status().is_success() {
            return None;
        }
        update_from_release(&r.json::<Value>().await.ok()?)
    }
    .await;
    if let Ok(mut l) = LAST.lock() {
        *l = Some((Instant::now(), got.clone()));
    }
    got
}

pub fn pending_update(ctx: &Ctx) -> Option<Value> {
    let u = cached(ctx)?.get("update")?.clone();
    let v = u.get("version")?.as_str()?.to_string();
    newer(&v, &ctx.version).then_some(u)
}

#[cfg(test)]
mod tests {
    use super::newer;

    #[test]
    fn release_becomes_update_only_if_newer_and_signed() {
        use super::{update_from_release, with_release};
        use serde_json::json;
        let rel = json!({ "tag_name": "v1.0.9", "body": "Mejoras", "assets": [
            { "name": "SnowClient-Setup.exe", "browser_download_url": "https://github.com/x/y/releases/download/v1.0.9/SnowClient-Setup.exe" },
            { "name": "SnowClient-Setup.exe.sig", "browser_download_url": "https://github.com/x/y/releases/download/v1.0.9/SnowClient-Setup.exe.sig" }
        ]});
        let u = update_from_release(&rel).unwrap();
        assert_eq!(u["version"], "1.0.9");
        let mut cfg = json!({ "update": { "version": "1.0.8", "url": "https://a" }, "ranks": {} });
        assert!(with_release(&mut cfg, u.clone()));
        assert_eq!(cfg["update"]["version"], "1.0.9");
        assert!(cfg["ranks"].is_object());
        let mut newer_panel = json!({ "update": { "version": "1.1.0" } });
        assert!(!with_release(&mut newer_panel, u));
        let mut unsigned = rel.clone();
        unsigned["assets"].as_array_mut().unwrap().pop();
        assert!(update_from_release(&unsigned).is_none());
    }

    #[test]
    fn version_comparison_matches_launcher() {
        assert!(newer("1.0.7", "1.0.6"));
        assert!(!newer("1.0.6", "1.0.6"));
        assert!(newer("1.1", "1.0.9"));
        assert!(!newer("1.0.5", "1.0.6"));
    }
}
