use std::sync::Mutex;
use std::time::{Duration, Instant};

use anyhow::{anyhow, bail, Context, Result};
use base64::Engine;
use serde::{Deserialize, Serialize};
use serde_json::{json, Value};
use tauri::{Manager, WebviewUrl, WebviewWindowBuilder};

use crate::app::Ctx;
use crate::storage::secret::SecretFile;

const CLIENT_ID: &str = "00000000402b5328";
const REDIRECT: &str = "https://login.live.com/oauth20_desktop.srf";

#[derive(Serialize, Deserialize, Clone, Default)]
pub struct Account {
    pub uuid: String,
    pub name: String,
    pub refresh: String,
}

#[derive(Serialize, Deserialize, Clone, Default)]
pub struct Accounts {
    #[serde(default)]
    pub list: Vec<Account>,
    #[serde(default)]
    pub cur: Option<String>,
}

#[derive(Clone)]
pub struct McSession {
    pub token: String,
    pub uuid: String,
    pub name: String,
    pub xuid: String,
    pub demo: bool,
    pub at: Instant,
}

#[derive(Default)]
pub struct AuthState {
    cache: Mutex<Option<McSession>>,
    refresh_lock: tokio::sync::Mutex<()>,
}

fn store(ctx: &Ctx) -> SecretFile {
    SecretFile {
        new: ctx.ud_file("accounts.v2"),
        legacy: Some(ctx.ud_file("accounts.json")),
        legacy_encrypted: false,
    }
}

pub fn load(ctx: &Ctx) -> Accounts {
    store(ctx)
        .read(&ctx.ud)
        .and_then(|t| serde_json::from_str(&t).ok())
        .unwrap_or_default()
}

fn save(ctx: &Ctx, a: &Accounts) -> Result<()> {
    store(ctx).write(&serde_json::to_string(a)?)
}

pub fn public(a: &Accounts) -> Value {
    json!({ "list": a.list.iter().map(|x| json!({ "uuid": x.uuid, "name": x.name })).collect::<Vec<_>>(), "cur": a.cur })
}

pub fn current_uuid(ctx: &Ctx) -> Option<String> {
    load(ctx).cur
}

#[derive(Deserialize)]
struct MsToken {
    access_token: String,
    refresh_token: String,
}

async fn ms_token(http: &reqwest::Client, form: &[(&str, &str)]) -> Result<MsToken> {
    let r = http
        .post("https://login.live.com/oauth20_token.srf")
        .form(form)
        .timeout(Duration::from_secs(20))
        .send()
        .await?;
    if !r.status().is_success() {
        bail!(
            "Microsoft rechazó el inicio de sesión ({}). Vuelve a añadir la cuenta.",
            r.status().as_u16()
        );
    }
    Ok(r.json().await?)
}

async fn post_json(http: &reqwest::Client, url: &str, body: Value) -> Result<(u16, Value)> {
    let r = http
        .post(url)
        .header("Accept", "application/json")
        .json(&body)
        .timeout(Duration::from_secs(20))
        .send()
        .await?;
    let st = r.status().as_u16();
    let j = r.json::<Value>().await.unwrap_or(Value::Null);
    Ok((st, j))
}

fn xsts_error(code: u64) -> &'static str {
    match code {
        2_148_916_233 => "Esta cuenta de Microsoft no tiene perfil de Xbox. Entra una vez en xbox.com para crearlo.",
        2_148_916_235 => "Xbox Live no está disponible en tu país.",
        2_148_916_236 | 2_148_916_237 => "La cuenta necesita verificación de adulto (Corea del Sur).",
        2_148_916_238 => "Es una cuenta infantil: un adulto debe añadirla a una familia de Microsoft.",
        _ => "Xbox Live rechazó la cuenta.",
    }
}

async fn xsts(http: &reqwest::Client, xbl: &str, party: &str) -> Result<(String, String)> {
    let (_, j) = post_json(http, "https://xsts.auth.xboxlive.com/xsts/authorize", json!({
        "Properties": { "SandboxId": "RETAIL", "UserTokens": [xbl] }, "RelyingParty": party, "TokenType": "JWT"
    })).await?;
    if let Some(code) = j.get("XErr").and_then(Value::as_u64) {
        bail!(xsts_error(code));
    }
    let uhs = j["DisplayClaims"]["xui"][0]["uhs"]
        .as_str()
        .context("Xbox no devolvió el usuario")?
        .to_string();
    let tok = j["Token"]
        .as_str()
        .context("Xbox no devolvió el token")?
        .to_string();
    Ok((uhs, tok))
}

fn xuid_of(mc_token: &str) -> String {
    let part = mc_token.split('.').nth(1).unwrap_or("");
    base64::engine::general_purpose::URL_SAFE_NO_PAD
        .decode(part.trim_end_matches('='))
        .ok()
        .and_then(|b| serde_json::from_slice::<Value>(&b).ok())
        .and_then(|v| v.get("xuid").and_then(Value::as_str).map(str::to_string))
        .unwrap_or_default()
}

async fn full_login(http: &reqwest::Client, ms: MsToken) -> Result<(McSession, String)> {
    let (_, xbl) = post_json(http, "https://user.auth.xboxlive.com/user/authenticate", json!({
        "Properties": { "AuthMethod": "RPS", "SiteName": "user.auth.xboxlive.com", "RpsTicket": format!("d={}", ms.access_token) },
        "RelyingParty": "http://auth.xboxlive.com", "TokenType": "JWT"
    })).await?;
    let xbl_token = xbl["Token"]
        .as_str()
        .context("Xbox Live no respondió")?
        .to_string();
    let (uhs, xsts_token) = xsts(http, &xbl_token, "rp://api.minecraftservices.com/").await?;
    let (st, mc) = post_json(
        http,
        "https://api.minecraftservices.com/authentication/login_with_xbox",
        json!({
            "identityToken": format!("XBL3.0 x={uhs};{xsts_token}")
        }),
    )
    .await?;
    if st >= 400 {
        bail!("Minecraft rechazó el inicio de sesión ({st}).");
    }
    let token = mc["access_token"]
        .as_str()
        .context("Minecraft no devolvió el token")?
        .to_string();
    let r = http
        .get("https://api.minecraftservices.com/minecraft/profile")
        .bearer_auth(&token)
        .timeout(Duration::from_secs(20))
        .send()
        .await?;
    let profile: Value = r.json().await.unwrap_or(Value::Null);
    let xuid = xuid_of(&token);
    let (uuid, name, demo) = if let (Some(id), Some(name)) =
        (profile["id"].as_str(), profile["name"].as_str())
    {
        (id.to_string(), name.to_string(), false)
    } else {
        let r = http
            .get("https://api.minecraftservices.com/entitlements/mcstore")
            .bearer_auth(&token)
            .send()
            .await?;
        let ent: Value = r.json().await.unwrap_or(Value::Null);
        let owns = ent["items"].as_array().is_some_and(|it| {
            it.iter().any(|i| {
                matches!(
                    i["name"].as_str(),
                    Some("game_minecraft" | "product_minecraft")
                )
            })
        });
        if !owns {
            bail!("Esta cuenta de Microsoft no tiene Minecraft Java.");
        }
        bail!("Tu cuenta aún no tiene nombre de jugador. Abre el launcher oficial de Minecraft una vez para elegirlo.");
    };
    Ok((
        McSession {
            token,
            uuid,
            name,
            xuid,
            demo,
            at: Instant::now(),
        },
        ms.refresh_token,
    ))
}

impl AuthState {
    pub fn session<'a>(
        &'a self,
        ctx: &'a Ctx,
    ) -> futures_util::future::BoxFuture<'a, Result<Option<McSession>>> {
        Box::pin(async move {
            let _guard = self.refresh_lock.lock().await;
            let mut acc = load(ctx);
            let Some(cur) = acc.cur.clone() else {
                return Ok(None);
            };
            let Some(i) = acc.list.iter().position(|x| x.uuid == cur) else {
                return Ok(None);
            };
            if let Some(s) = self.cache.lock().ok().and_then(|c| c.clone()) {
                if s.uuid == cur && s.at.elapsed() < Duration::from_secs(20 * 3600) {
                    return Ok(Some(s));
                }
            }
            let refresh = acc.list[i].refresh.clone();
            let ms = ms_token(
                &ctx.http,
                &[
                    ("client_id", CLIENT_ID),
                    ("refresh_token", &refresh),
                    ("grant_type", "refresh_token"),
                ],
            )
            .await?;
            let (s, new_refresh) = full_login(&ctx.http, ms).await?;
            acc.list[i].refresh = new_refresh;
            acc.list[i].name = s.name.clone();
            save(ctx, &acc)?;
            if let Ok(mut c) = self.cache.lock() {
                *c = Some(s.clone());
            }
            Ok(Some(s))
        })
    }

    pub fn forget(&self) {
        if let Ok(mut c) = self.cache.lock() {
            *c = None;
        }
    }
}

pub fn mc_token<'a>(
    ctx: &'a Ctx,
    st: &'a AuthState,
) -> futures_util::future::BoxFuture<'a, Result<String>> {
    Box::pin(async move {
        st.session(ctx)
            .await?
            .map(|s| s.token)
            .ok_or_else(|| anyhow!("Inicia sesión con Microsoft primero"))
    })
}

fn login_link() -> String {
    format!(
        "https://login.live.com/oauth20_authorize.srf?client_id={CLIENT_ID}&response_type=code&redirect_uri={}&scope=XboxLive.signin%20offline_access&prompt=select_account&mkt=en-US",
        urlencode(REDIRECT)
    )
}

fn urlencode(s: &str) -> String {
    url::form_urlencoded::byte_serialize(s.as_bytes()).collect()
}

pub fn add_account<'a>(
    ctx: &'a Ctx,
    st: &'a AuthState,
) -> futures_util::future::BoxFuture<'a, Result<Value>> {
    Box::pin(async move {
        let (tx, rx) = tokio::sync::oneshot::channel::<Result<String>>();
        let tx = std::sync::Arc::new(Mutex::new(Some(tx)));
        if let Some(old) = ctx.app.get_webview_window("mslogin") {
            let _ = old.close();
        }
        let tx_nav = tx.clone();
        let win = WebviewWindowBuilder::new(
            &ctx.app,
            "mslogin",
            WebviewUrl::External(login_link().parse()?),
        )
        .title("Iniciar sesión con Microsoft")
        .inner_size(520.0, 700.0)
        .resizable(false)
        .center()
        .on_navigation(move |u| {
            if u.as_str().starts_with(REDIRECT) {
                let q: std::collections::HashMap<_, _> = u.query_pairs().into_owned().collect();
                let res = match (q.get("code"), q.get("error")) {
                    (Some(c), _) => Ok(c.clone()),
                    (None, Some(e)) if e == "access_denied" => {
                        Err(anyhow!("Se canceló el inicio de sesión"))
                    }
                    (None, e) => Err(anyhow!(
                        "Microsoft devolvió un error: {}",
                        e.cloned().unwrap_or_default()
                    )),
                };
                if let Some(t) = tx_nav.lock().ok().and_then(|mut t| t.take()) {
                    let _ = t.send(res);
                }
                return false;
            }
            true
        })
        .build()?;
        let tx_close = tx.clone();
        win.on_window_event(move |ev| {
            if let tauri::WindowEvent::Destroyed = ev {
                if let Some(t) = tx_close.lock().ok().and_then(|mut t| t.take()) {
                    let _ = t.send(Err(anyhow!("Se cerró la ventana de inicio de sesión")));
                }
            }
        });
        let code = rx
            .await
            .map_err(|_| anyhow!("Se cerró la ventana de inicio de sesión"))?;
        let _ = win.close();
        let code = code?;
        let ms = ms_token(
            &ctx.http,
            &[
                ("client_id", CLIENT_ID),
                ("code", &code),
                ("grant_type", "authorization_code"),
                ("redirect_uri", REDIRECT),
            ],
        )
        .await?;
        let (s, refresh) = full_login(&ctx.http, ms).await?;
        let mut a = load(ctx);
        if let Some(e) = a.list.iter_mut().find(|x| x.uuid == s.uuid) {
            e.refresh = refresh;
            e.name = s.name.clone();
        } else {
            a.list.push(Account {
                uuid: s.uuid.clone(),
                name: s.name.clone(),
                refresh,
            });
        }
        a.cur = Some(s.uuid.clone());
        save(ctx, &a)?;
        if let Ok(mut c) = st.cache.lock() {
            *c = Some(s);
        }
        Ok(public(&a))
    })
}

pub fn use_account(ctx: &Ctx, st: &AuthState, uuid: &str) -> Result<Value> {
    let mut a = load(ctx);
    if a.list.iter().any(|x| x.uuid == uuid) {
        a.cur = Some(uuid.to_string());
        st.forget();
    }
    save(ctx, &a)?;
    Ok(public(&a))
}

pub fn del_account(ctx: &Ctx, st: &AuthState, uuid: &str) -> Result<Value> {
    let mut a = load(ctx);
    a.list.retain(|x| x.uuid != uuid);
    if a.cur.as_deref() == Some(uuid) {
        a.cur = a.list.first().map(|x| x.uuid.clone());
        st.forget();
    }
    save(ctx, &a)?;
    Ok(public(&a))
}

pub fn offline(name: &str) -> McSession {
    let id = uuid::Uuid::new_v4().to_string();
    McSession {
        token: id.clone(),
        uuid: id,
        name: name.to_string(),
        xuid: String::new(),
        demo: false,
        at: Instant::now(),
    }
}
