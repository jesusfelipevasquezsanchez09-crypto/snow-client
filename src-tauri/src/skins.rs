use std::collections::HashMap;
use std::sync::Mutex;
use std::time::{Duration, Instant};

use anyhow::{bail, Result};
use base64::Engine;
use serde_json::{json, Value};

use crate::app::Ctx;
use crate::net;

const TTL: Duration = Duration::from_secs(600);

#[derive(Default)]
pub struct SkinCache {
    mem: Mutex<HashMap<String, (Instant, Value)>>,
    busy: tokio::sync::Mutex<()>,
}

async fn fetch_png(ctx: &Ctx, url: &str) -> Result<Vec<u8>> {
    let r = ctx
        .http
        .get(url)
        .timeout(Duration::from_secs(15))
        .send()
        .await?;
    if !r.status().is_success() {
        bail!("HTTP {}", r.status().as_u16());
    }
    let b = r.bytes().await?.to_vec();
    if b.len() < 8 || &b[1..4] != b"PNG" {
        bail!("No es PNG");
    }
    Ok(b)
}

pub fn guess_slim(buf: &[u8]) -> bool {
    let mut dec = png::Decoder::new(buf);
    dec.set_transformations(png::Transformations::EXPAND | png::Transformations::STRIP_16);
    let Ok(mut r) = dec.read_info() else {
        return false;
    };
    let mut out = vec![0; r.output_buffer_size()];
    let Ok(info) = r.next_frame(&mut out) else {
        return false;
    };
    if info.height < 64 || info.color_type != png::ColorType::Rgba {
        return false;
    }
    let i = ((20 * info.width + 55) * 4 + 3) as usize;
    out.get(i) == Some(&0)
}

fn data_url(b: &[u8]) -> String {
    format!(
        "data:image/png;base64,{}",
        base64::engine::general_purpose::STANDARD.encode(b)
    )
}

async fn from_mojang(ctx: &Ctx, id: &str) -> Result<(Vec<u8>, bool)> {
    let p = net::fetch_json(
        &ctx.http,
        &format!("https://sessionserver.mojang.com/session/minecraft/profile/{id}"),
    )
    .await?;
    let Some(tex) = p["properties"]
        .as_array()
        .into_iter()
        .flatten()
        .find(|x| x["name"] == "textures")
    else {
        bail!("Sin skin")
    };
    let raw =
        base64::engine::general_purpose::STANDARD.decode(tex["value"].as_str().unwrap_or(""))?;
    let t: Value = serde_json::from_slice(&raw)?;
    let skin = &t["textures"]["SKIN"];
    let Some(url) = skin["url"].as_str().filter(|u| {
        u.starts_with("http://textures.minecraft.net/")
            || u.starts_with("https://textures.minecraft.net/")
    }) else {
        bail!("Sin skin")
    };
    let url = url.replacen("http://", "https://", 1);
    Ok((
        fetch_png(ctx, &url).await?,
        skin["metadata"]["model"] == "slim",
    ))
}

impl SkinCache {
    pub fn get<'a>(
        &'a self,
        ctx: &'a Ctx,
        uuid: &'a str,
        name: &'a str,
    ) -> futures_util::future::BoxFuture<'a, Result<Value>> {
        Box::pin(async move {
            let id: String = uuid.chars().filter(|c| c.is_ascii_hexdigit()).collect();
            if id.is_empty() {
                bail!("Sin cuenta");
            }
            if let Some((t, v)) = self.mem.lock().ok().and_then(|m| m.get(&id).cloned()) {
                if t.elapsed() < TTL {
                    return Ok(v);
                }
            }
            let _g = self.busy.lock().await;
            if let Some((t, v)) = self.mem.lock().ok().and_then(|m| m.get(&id).cloned()) {
                if t.elapsed() < TTL {
                    return Ok(v);
                }
            }
            let mut res: Option<Value> = None;
            if let Ok((b, slim)) = from_mojang(ctx, &id).await {
                res = Some(json!({ "png": data_url(&b), "slim": slim }));
            }
            let mut backups = vec![
                format!("https://crafatar.com/skins/{id}"),
                format!("https://mc-heads.net/skin/{id}"),
            ];
            if !name.is_empty() {
                backups.push(format!(
                    "https://mc-heads.net/skin/{}",
                    url::form_urlencoded::byte_serialize(name.as_bytes()).collect::<String>()
                ));
            }
            for u in backups {
                if res.is_some() {
                    break;
                }
                if let Ok(b) = fetch_png(ctx, &u).await {
                    res = Some(json!({ "png": data_url(&b), "slim": guess_slim(&b) }));
                }
            }
            let file = ctx.ud.join("skin-cache").join(format!("{id}.json"));
            if let Some(v) = res {
                if let Ok(mut m) = self.mem.lock() {
                    m.insert(id.clone(), (Instant::now(), v.clone()));
                }
                let _ = std::fs::create_dir_all(file.parent().unwrap_or(&ctx.ud));
                let _ = std::fs::write(&file, v.to_string());
                return Ok(v);
            }
            if let Some(d) = crate::storage::read_json(&file).filter(|d| d["png"].is_string()) {
                if let Ok(mut m) = self.mem.lock() {
                    m.insert(
                        id,
                        (Instant::now() - TTL + Duration::from_secs(60), d.clone()),
                    );
                }
                return Ok(d);
            }
            bail!("No se pudo obtener la skin")
        })
    }
}

pub fn skin_png<'a>(
    ctx: &'a Ctx,
    a: &'a Value,
) -> futures_util::future::BoxFuture<'a, Result<Value>> {
    Box::pin(async move {
        let url = a["url"].as_str().unwrap_or("");
        let name = a["name"].as_str().unwrap_or("");
        let u = if !url.is_empty() {
            if !url.to_lowercase().starts_with("https://") {
                bail!("La URL tiene que empezar por https://");
            }
            url.to_string()
        } else if (2..=16).contains(&name.len())
            && name.chars().all(|c| c.is_ascii_alphanumeric() || c == '_')
        {
            format!("https://mc-heads.net/skin/{name}")
        } else {
            bail!("Nombre de usuario no válido");
        };
        let b = fetch_png(ctx, &u).await?;
        Ok(json!({ "png": data_url(&b), "slim": guess_slim(&b) }))
    })
}

pub fn upload_skin<'a>(
    ctx: &'a Ctx,
    token: &'a str,
    src: &'a str,
    slim: bool,
) -> futures_util::future::BoxFuture<'a, Result<Value>> {
    Box::pin(async move {
        let Some(b64) = src.strip_prefix("data:image/png;base64,") else {
            bail!("Usa un archivo PNG para cambiar la skin")
        };
        let buf = base64::engine::general_purpose::STANDARD.decode(b64)?;
        let part = reqwest::multipart::Part::bytes(buf)
            .file_name("skin.png")
            .mime_str("image/png")?;
        let form = reqwest::multipart::Form::new()
            .text("variant", if slim { "slim" } else { "classic" })
            .part("file", part);
        let r = ctx
            .http
            .post("https://api.minecraftservices.com/minecraft/profile/skins")
            .bearer_auth(token)
            .multipart(form)
            .send()
            .await?;
        if !r.status().is_success() {
            bail!("No se pudo cambiar la skin ({})", r.status().as_u16());
        }
        Ok(json!(true))
    })
}

pub fn capes_list<'a>(
    ctx: &'a Ctx,
    token: &'a str,
) -> futures_util::future::BoxFuture<'a, Result<Value>> {
    Box::pin(async move {
        let r = ctx
            .http
            .get("https://api.minecraftservices.com/minecraft/profile")
            .bearer_auth(token)
            .send()
            .await?;
        if !r.status().is_success() {
            bail!("No se pudieron cargar las capas");
        }
        let p: Value = r.json().await?;
        Ok(Value::Array(p["capes"].as_array().into_iter().flatten().map(|c| json!({ "id": c["id"], "name": c["alias"], "url": c["url"], "active": c["state"] == "ACTIVE" })).collect()))
    })
}

pub fn capes_set<'a>(
    ctx: &'a Ctx,
    token: &'a str,
    id: &'a str,
) -> futures_util::future::BoxFuture<'a, Result<Value>> {
    Box::pin(async move {
        let u = "https://api.minecraftservices.com/minecraft/profile/capes/active";
        let req = if id.is_empty() {
            ctx.http.delete(u)
        } else {
            ctx.http.put(u).json(&json!({ "capeId": id }))
        };
        let r = req.bearer_auth(token).send().await?;
        if !r.status().is_success() {
            bail!("No se pudo cambiar la capa");
        }
        Ok(json!(true))
    })
}
