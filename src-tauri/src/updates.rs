use std::path::PathBuf;
use std::sync::Mutex;
use std::time::{Duration, Instant};

use anyhow::{bail, Context, Result};
use base64::Engine;
use ed25519_dalek::{Signature, Verifier, VerifyingKey};
use futures_util::StreamExt;
use serde_json::{json, Value};
use tokio::io::AsyncWriteExt;

use crate::app::Ctx;

pub const UPDATE_PUBLIC_KEY: &str = include_str!("../update-key.pub");
const CONTEXT: &[u8] = b"snow-client-update-v1\n";

#[derive(Default)]
pub struct Updates {
    verified: Mutex<Option<PathBuf>>,
}

fn verifying_key() -> Result<VerifyingKey> {
    let raw = base64::engine::general_purpose::STANDARD.decode(UPDATE_PUBLIC_KEY.trim())?;
    let bytes: [u8; 32] = raw
        .try_into()
        .map_err(|_| anyhow::anyhow!("clave pública inválida"))?;
    Ok(VerifyingKey::from_bytes(&bytes)?)
}

pub fn signed_message(sha256_hex: &str) -> Vec<u8> {
    let mut m = CONTEXT.to_vec();
    m.extend_from_slice(sha256_hex.as_bytes());
    m
}

pub fn verify(sha256_hex: &str, sig_b64: &str) -> Result<()> {
    let raw = base64::engine::general_purpose::STANDARD
        .decode(sig_b64.trim())
        .context("firma ilegible")?;
    let sig = Signature::from_slice(&raw).map_err(|_| anyhow::anyhow!("firma ilegible"))?;
    verifying_key()?
        .verify(&signed_message(sha256_hex), &sig)
        .map_err(|_| anyhow::anyhow!("la firma no coincide"))
}

impl Updates {
    pub fn download<'a>(
        &'a self,
        ctx: &'a Ctx,
        url: &'a str,
    ) -> futures_util::future::BoxFuture<'a, Result<Value>> {
        Box::pin(async move {
            if !url.to_lowercase().starts_with("https://") {
                bail!("Enlace de actualización no válido");
            }
            let lower = url.to_lowercase();
            let is_zip = lower.split('?').next().is_some_and(|u| u.ends_with(".zip"));
            if is_zip {
                bail!("Esta versión solo instala actualizaciones .exe firmadas");
            }
            let file = std::env::temp_dir().join("SnowClient-Update.exe");
            let part = file.with_extension("exe.part");
            let sig = ctx
                .http
                .get(format!("{url}.sig"))
                .timeout(Duration::from_secs(20))
                .send()
                .await?;
            if !sig.status().is_success() {
                bail!(
                    "La actualización no está firmada ({}). Descárgala desde la página oficial.",
                    sig.status().as_u16()
                );
            }
            let sig = sig.text().await?;
            let r = ctx.http.get(url).send().await?;
            if !r.status().is_success() {
                bail!("No se pudo descargar ({})", r.status().as_u16());
            }
            let total = r.content_length().unwrap_or(0);
            let mut got = 0u64;
            let mut last = Instant::now();
            let mut out = tokio::fs::File::create(&part).await?;
            let mut stream = r.bytes_stream();
            let mut failed: Option<String> = None;
            while let Some(chunk) = stream.next().await {
                let chunk = match chunk {
                    Ok(c) => c,
                    Err(e) => {
                        failed = Some(e.to_string());
                        break;
                    }
                };
                got += chunk.len() as u64;
                if let Err(e) = out.write_all(&chunk).await {
                    failed = Some(e.to_string());
                    break;
                }
                if last.elapsed() > Duration::from_millis(120) {
                    last = Instant::now();
                    ctx.send("update:progress", json!({ "got": got, "total": total }));
                }
            }
            if failed.is_none() {
                if let Err(e) = out.flush().await {
                    failed = Some(e.to_string());
                }
            }
            drop(out);
            if let Some(e) = failed {
                let _ = tokio::fs::remove_file(&part).await;
                bail!("Se cortó la descarga: {e}");
            }
            if total > 0 && got < total {
                let _ = tokio::fs::remove_file(&part).await;
                bail!("Descarga incompleta, inténtalo de nuevo");
            }
            let check = {
                let p = part.clone();
                tokio::task::spawn_blocking(move || -> Result<String> {
                    let mut head = [0u8; 2];
                    use std::io::Read;
                    std::fs::File::open(&p)?.read_exact(&mut head)?;
                    if &head != b"MZ" {
                        bail!("El archivo descargado no es un instalador de Windows");
                    }
                    crate::net::sha256_file(&p)
                })
                .await?
            };
            let sha = match check {
                Ok(s) => s,
                Err(e) => {
                    let _ = tokio::fs::remove_file(&part).await;
                    return Err(e);
                }
            };
            if let Err(e) = verify(&sha, &sig) {
                let _ = tokio::fs::remove_file(&part).await;
                bail!("La actualización no es auténtica ({e}). No se instalará.");
            }
            let _ = tokio::fs::remove_file(&file).await;
            tokio::fs::rename(&part, &file).await?;
            ctx.send(
                "update:progress",
                json!({ "got": got, "total": if total > 0 { total } else { got } }),
            );
            if let Ok(mut v) = self.verified.lock() {
                *v = Some(file.clone());
            }
            Ok(json!(file.display().to_string()))
        })
    }

    pub fn install(&self, ctx: &Ctx, file: &str) -> Result<Value> {
        let ok = self
            .verified
            .lock()
            .ok()
            .and_then(|v| v.clone())
            .is_some_and(|v| v == PathBuf::from(file));
        if !ok || !PathBuf::from(file).exists() {
            bail!("Archivo de actualización no válido");
        }
        let mut cmd = std::process::Command::new(file);
        #[cfg(windows)]
        {
            use std::os::windows::process::CommandExt;
            cmd.creation_flags(0x0000_0008 | 0x0000_0200);
        }
        cmd.spawn().context("No se pudo abrir el instalador")?;
        let app = ctx.app.clone();
        tauri::async_runtime::spawn(async move {
            tokio::time::sleep(Duration::from_millis(500)).await;
            crate::desktop::quit(&app);
        });
        Ok(json!(true))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    #[ignore = "necesita installer/dist/SnowClient-Setup.exe y su .sig"]
    fn real_installer_signature_verifies_and_tampering_fails() {
        let dist = std::path::Path::new(env!("CARGO_MANIFEST_DIR")).join("../installer/dist");
        let exe = dist.join("SnowClient-Setup.exe");
        let sig = std::fs::read_to_string(dist.join("SnowClient-Setup.exe.sig")).unwrap();
        let sha = crate::net::sha256_file(&exe).unwrap();
        verify(&sha, &sig).expect("la firma del instalador debe ser válida");
        let mut other = sha.into_bytes();
        other[0] = if other[0] == b'0' { b'1' } else { b'0' };
        assert!(verify(std::str::from_utf8(&other).unwrap(), &sig).is_err());
    }

    #[test]
    fn rejects_bad_signatures() {
        assert!(verify("00", "AAAA").is_err());
        assert!(verify(
            "00",
            &base64::engine::general_purpose::STANDARD.encode([0u8; 64])
        )
        .is_err());
    }
}
