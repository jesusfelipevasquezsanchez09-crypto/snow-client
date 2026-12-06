use std::path::{Path, PathBuf};
use std::time::Duration;

use anyhow::{bail, Result};
use serde_json::json;

use crate::app::Ctx;
use crate::{net, storage};

pub fn java_major(mc: &str) -> u32 {
    let p: Vec<i64> = mc.split('.').map(|n| n.parse().unwrap_or(-1)).collect();
    let (a, b, c) = (
        p.first().copied().unwrap_or(0),
        p.get(1).copied().unwrap_or(0),
        p.get(2).copied().unwrap_or(0).max(0),
    );
    if a >= 26 {
        return 25;
    }
    if a == 1 {
        if b >= 21 || (b == 20 && c >= 5) {
            return 21;
        }
        if b >= 17 {
            return 17;
        }
        return 8;
    }
    21
}

fn find_javaw(dir: &Path) -> Option<PathBuf> {
    let mut stack = vec![dir.to_path_buf()];
    while let Some(c) = stack.pop() {
        for e in std::fs::read_dir(&c).ok()?.flatten() {
            let p = e.path();
            if p.is_dir() {
                stack.push(p);
            } else if e.file_name() == "javaw.exe" && c.file_name().is_some_and(|n| n == "bin") {
                return Some(p);
            }
        }
    }
    None
}

pub fn extract_zip(zip_path: &Path, dir: &Path) -> Result<()> {
    let f = std::fs::File::open(zip_path)?;
    let mut z = zip::ZipArchive::new(std::io::BufReader::new(f))?;
    for i in 0..z.len() {
        let mut e = z.by_index(i)?;
        let Some(rel) = e.enclosed_name() else {
            continue;
        };
        let out = dir.join(rel);
        if e.is_dir() {
            std::fs::create_dir_all(&out)?;
            continue;
        }
        if let Some(p) = out.parent() {
            std::fs::create_dir_all(p)?;
        }
        let mut w = std::io::BufWriter::new(std::fs::File::create(&out)?);
        std::io::copy(&mut e, &mut w)?;
    }
    Ok(())
}

pub fn ensure_java<'a>(
    ctx: &'a Ctx,
    root: &'a Path,
    mc: &'a str,
    custom: &'a str,
) -> futures_util::future::BoxFuture<'a, Result<PathBuf>> {
    Box::pin(async move {
        if !custom.is_empty() {
            return Ok(PathBuf::from(custom));
        }
        let major = java_major(mc);
        let runtime = root.join("runtime");
        let dir = runtime.join(format!("java{major}"));
        let cache_file = runtime.join("java-paths.json");
        let mut cache = storage::read_json_or(&cache_file, json!({}));
        if let Some(p) = cache[major.to_string()]
            .as_str()
            .map(PathBuf::from)
            .filter(|p| p.exists())
        {
            return Ok(p);
        }
        let found = {
            let d = dir.clone();
            tokio::task::spawn_blocking(move || find_javaw(&d)).await?
        };
        if let Some(j) = found {
            cache[major.to_string()] = json!(j.display().to_string());
            storage::write_json(&cache_file, &cache)?;
            return Ok(j);
        }
        ctx.notify(&format!("Descargando Java {major} (solo la primera vez)…"));
        let url = format!("https://api.adoptium.net/v3/binary/latest/{major}/ga/windows/x64/jre/hotspot/normal/eclipse");
        let zip = runtime.join(format!("java{major}.zip"));
        net::download_retry(
            &ctx.http,
            &url,
            &zip,
            net::Expect::default(),
            Duration::from_secs(600),
        )
        .await?;
        {
            let (z, d) = (zip.clone(), dir.clone());
            tokio::task::spawn_blocking(move || extract_zip(&z, &d)).await??;
        }
        let _ = std::fs::remove_file(&zip);
        let d = dir.clone();
        let Some(j) = tokio::task::spawn_blocking(move || find_javaw(&d)).await? else {
            bail!("No se pudo instalar Java {major}");
        };
        cache[major.to_string()] = json!(j.display().to_string());
        storage::write_json(&cache_file, &cache)?;
        Ok(j)
    })
}

pub fn console_java(javaw: &Path) -> PathBuf {
    let name = javaw
        .file_name()
        .map(|n| n.to_string_lossy().to_lowercase())
        .unwrap_or_default();
    if name.starts_with("javaw") {
        javaw.with_file_name(name.replacen("javaw", "java", 1))
    } else {
        javaw.to_path_buf()
    }
}

#[cfg(test)]
mod tests {
    use super::java_major;

    #[test]
    fn java_major_matches_main_js() {
        assert_eq!(java_major("1.19"), 17);
        assert_eq!(java_major("1.20.4"), 17);
        assert_eq!(java_major("1.20.5"), 21);
        assert_eq!(java_major("1.21.11"), 21);
        assert_eq!(java_major("1.16.5"), 8);
        assert_eq!(java_major("26.1"), 25);
    }
}
