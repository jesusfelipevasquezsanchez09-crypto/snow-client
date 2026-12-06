use std::path::Path;
use std::time::Duration;

use anyhow::{bail, Context, Result};
use futures_util::StreamExt;
use serde_json::Value;
use sha1::{Digest, Sha1};
use tokio::io::AsyncWriteExt;

pub fn fetch_json<'a>(
    http: &'a reqwest::Client,
    url: &'a str,
) -> futures_util::future::BoxFuture<'a, Result<Value>> {
    Box::pin(async move {
        let r = http
            .get(url)
            .timeout(Duration::from_secs(30))
            .send()
            .await?;
        if !r.status().is_success() {
            let host = url::Url::parse(url)
                .ok()
                .and_then(|u| u.host_str().map(str::to_string))
                .unwrap_or_default();
            bail!("HTTP {} en {}", r.status().as_u16(), host);
        }
        Ok(r.json().await?)
    })
}

#[derive(Default, Clone)]
pub struct Expect<'a> {
    pub sha1: Option<&'a str>,
    pub size: Option<u64>,
}

pub fn download<'a>(
    http: &'a reqwest::Client,
    url: &'a str,
    dest: &'a Path,
    expect: Expect<'a>,
    timeout: Duration,
) -> futures_util::future::BoxFuture<'a, Result<u64>> {
    Box::pin(async move {
        if let Some(dir) = dest.parent() {
            tokio::fs::create_dir_all(dir).await?;
        }
        let part = dest.with_extension(match dest.extension() {
            Some(e) => format!("{}.part", e.to_string_lossy()),
            None => "part".into(),
        });
        let result = async {
            let r = http.get(url).timeout(timeout).send().await?;
            if !r.status().is_success() {
                bail!("Descarga fallida ({})", r.status().as_u16());
            }
            let mut file = tokio::fs::File::create(&part).await?;
            let mut hasher = expect.sha1.map(|_| Sha1::new());
            let mut got = 0u64;
            let mut stream = r.bytes_stream();
            while let Some(chunk) = stream.next().await {
                let chunk = chunk?;
                got += chunk.len() as u64;
                if let Some(h) = hasher.as_mut() {
                    h.update(&chunk);
                }
                file.write_all(&chunk).await?;
            }
            file.flush().await?;
            drop(file);
            if let Some(size) = expect.size {
                if size != got {
                    bail!("tamaño incorrecto ({got} de {size} bytes)");
                }
            }
            if let (Some(h), Some(want)) = (hasher, expect.sha1) {
                let have = hex::encode(h.finalize());
                if !have.eq_ignore_ascii_case(want) {
                    bail!("el archivo descargado está dañado (SHA-1 distinto)");
                }
            }
            Ok(got)
        }
        .await;
        match result {
            Ok(n) => {
                let _ = tokio::fs::remove_file(dest).await;
                tokio::fs::rename(&part, dest)
                    .await
                    .with_context(|| format!("no se pudo guardar {}", dest.display()))?;
                Ok(n)
            }
            Err(e) => {
                let _ = tokio::fs::remove_file(&part).await;
                Err(e)
            }
        }
    })
}

pub fn download_retry<'a>(
    http: &'a reqwest::Client,
    url: &'a str,
    dest: &'a Path,
    expect: Expect<'a>,
    timeout: Duration,
) -> futures_util::future::BoxFuture<'a, Result<u64>> {
    Box::pin(async move {
        match download(http, url, dest, expect.clone(), timeout).await {
            Ok(n) => Ok(n),
            Err(_) => {
                tokio::time::sleep(Duration::from_millis(400)).await;
                download(http, url, dest, expect, timeout).await
            }
        }
    })
}

pub fn sha256_file(path: &Path) -> Result<String> {
    use sha2::Sha256;
    use std::io::Read;
    let mut f = std::fs::File::open(path)?;
    let mut h = Sha256::new();
    let mut buf = vec![0u8; 1 << 16];
    loop {
        let n = f.read(&mut buf)?;
        if n == 0 {
            break;
        }
        h.update(&buf[..n]);
    }
    Ok(hex::encode(h.finalize()))
}
