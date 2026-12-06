use std::sync::Mutex;
use std::time::Duration;

use anyhow::{anyhow, bail, Result};
use futures_util::future::BoxFuture;
use serde::{Deserialize, Serialize};
use serde_json::{json, Value};

use crate::app::Ctx;
use crate::auth::{self, AuthState};
use crate::storage::secret::SecretFile;

#[derive(Serialize, Deserialize, Clone)]
pub struct Session {
    #[serde(default)]
    pub id: String,
    #[serde(default)]
    pub name: String,
    pub key: String,
}

#[derive(Debug)]
pub struct RpcError {
    pub msg: String,
    pub code: Option<String>,
}
impl std::fmt::Display for RpcError {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str(&self.msg)
    }
}
impl std::error::Error for RpcError {}

#[derive(Default)]
pub struct Snow {
    cache: Mutex<Option<Session>>,
    login_lock: tokio::sync::Mutex<()>,
}

fn store(ctx: &Ctx) -> SecretFile {
    SecretFile {
        new: ctx.ud_file("snow-session.v2"),
        legacy: Some(ctx.ud_file("snow-session.bin")),
        legacy_encrypted: true,
    }
}

pub fn on(ctx: &Ctx) -> bool {
    !ctx.cfg.supabase_url.is_empty() && !ctx.cfg.supabase_key.is_empty()
}

impl Snow {
    fn load(&self, ctx: &Ctx) -> Option<Session> {
        if let Some(s) = self.cache.lock().ok()?.clone() {
            return Some(s);
        }
        let s: Session = serde_json::from_str(&store(ctx).read(&ctx.ud)?).ok()?;
        if let Ok(mut c) = self.cache.lock() {
            *c = Some(s.clone());
        }
        Some(s)
    }

    fn put(&self, ctx: &Ctx, s: &Session) {
        let _ = store(ctx).write(&serde_json::to_string(s).unwrap_or_default());
        if let Ok(mut c) = self.cache.lock() {
            *c = Some(s.clone());
        }
    }

    pub fn login<'a>(
        &'a self,
        ctx: &'a Ctx,
        auth_state: &'a AuthState,
    ) -> futures_util::future::BoxFuture<'a, Result<Session>> {
        Box::pin(async move {
            let _g = self.login_lock.lock().await;
            let tok = auth::mc_token(ctx, auth_state).await?;
            let r = ctx
                .http
                .post(format!("{}/functions/v1/snow-login", ctx.cfg.supabase_url))
                .header("apikey", &ctx.cfg.supabase_key)
                .bearer_auth(&ctx.cfg.supabase_key)
                .json(&json!({ "mcToken": tok }))
                .timeout(Duration::from_secs(15))
                .send()
                .await?;
            let st = r.status();
            let j: Value = r.json().await.unwrap_or(Value::Null);
            let key = j["key"].as_str().filter(|k| !k.is_empty());
            let Some(key) = key.filter(|_| st.is_success()) else {
                bail!(
                    "{}",
                    j["error"]
                        .as_str()
                        .map(str::to_string)
                        .unwrap_or_else(|| format!(
                            "No se pudo conectar con Snow ({})",
                            st.as_u16()
                        ))
                );
            };
            let s = Session {
                id: j["id"].as_str().unwrap_or("").into(),
                name: j["name"].as_str().unwrap_or("").into(),
                key: key.into(),
            };
            self.put(ctx, &s);
            Ok(s)
        })
    }

    pub fn session<'a>(
        &'a self,
        ctx: &'a Ctx,
        auth_state: &'a AuthState,
    ) -> futures_util::future::BoxFuture<'a, Result<Session>> {
        Box::pin(async move {
            if !on(ctx) {
                bail!("El servidor de Snow no está configurado");
            }
            let cur = auth::current_uuid(ctx)
                .unwrap_or_default()
                .replace('-', "")
                .to_lowercase();
            if let Some(s) = self.load(ctx) {
                if !s.key.is_empty() && (cur.is_empty() || s.id == cur) {
                    return Ok(s);
                }
            }
            self.login(ctx, auth_state).await
        })
    }

    pub async fn key(&self, ctx: &Ctx, auth_state: &AuthState) -> String {
        self.session(ctx, auth_state)
            .await
            .map(|s| s.key)
            .unwrap_or_default()
    }

    pub fn reset(&self, ctx: &Ctx) {
        if let Ok(mut c) = self.cache.lock() {
            *c = None;
        }
        store(ctx).remove();
    }

    pub fn rpc<'a>(
        &'a self,
        ctx: &'a Ctx,
        auth_state: &'a AuthState,
        func: &'a str,
        args: Value,
        with_key: bool,
    ) -> BoxFuture<'a, Result<Value>> {
        Box::pin(async move {
            if !with_key {
                return call(ctx, func, args).await;
            }
            let s = self.session(ctx, auth_state).await?;
            match call(ctx, func, with_p_key(&args, &s.key)).await {
                Err(e)
                    if e.downcast_ref::<RpcError>().and_then(|r| r.code.as_deref())
                        == Some("28000") =>
                {
                    let s = self.login(ctx, auth_state).await?;
                    call(ctx, func, with_p_key(&args, &s.key)).await
                }
                other => other,
            }
        })
    }
}

fn with_p_key(args: &Value, key: &str) -> Value {
    let mut o = json!({ "p_key": key });
    if let (Some(dst), Some(src)) = (o.as_object_mut(), args.as_object()) {
        for (k, v) in src {
            dst.insert(k.clone(), v.clone());
        }
    }
    o
}

pub fn call<'a>(
    ctx: &'a Ctx,
    func: &'a str,
    args: Value,
) -> futures_util::future::BoxFuture<'a, Result<Value>> {
    Box::pin(async move {
        if !func.chars().all(|c| c.is_ascii_alphanumeric() || c == '_') {
            bail!("Función no válida");
        }
        let r = ctx
            .http
            .post(format!("{}/rest/v1/rpc/{func}", ctx.cfg.supabase_url))
            .header("apikey", &ctx.cfg.supabase_key)
            .bearer_auth(&ctx.cfg.supabase_key)
            .json(&args)
            .timeout(Duration::from_secs(12))
            .send()
            .await?;
        let st = r.status();
        let text = r.text().await.unwrap_or_default();
        let j: Value = serde_json::from_str(&text).unwrap_or(Value::Null);
        if !st.is_success() {
            let msg = j["message"]
                .as_str()
                .map(str::to_string)
                .unwrap_or_else(|| format!("El servidor de Snow respondió {}", st.as_u16()));
            return Err(anyhow!(RpcError {
                msg,
                code: j["code"].as_str().map(str::to_string)
            }));
        }
        Ok(j)
    })
}
