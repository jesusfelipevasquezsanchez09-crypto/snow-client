use std::path::Path;
use std::process::Stdio;
use std::time::Duration;

use anyhow::{bail, Result};
use serde_json::{json, Value};
use tokio::io::{AsyncBufReadExt, BufReader};

use crate::app::Ctx;
use crate::{net, storage};

pub fn ensure_fabric<'a>(
    ctx: &'a Ctx,
    root: &'a Path,
    mc: &'a str,
) -> futures_util::future::BoxFuture<'a, Result<String>> {
    Box::pin(async move {
        let vdir = root.join("versions");
        if let Ok(rd) = std::fs::read_dir(&vdir) {
            let mut names: Vec<String> = rd
                .flatten()
                .map(|e| e.file_name().to_string_lossy().to_string())
                .filter(|n| n.starts_with("fabric-loader-") && n.ends_with(&format!("-{mc}")))
                .collect();
            names.sort();
            if let Some(ready) = names
                .into_iter()
                .find(|n| vdir.join(n).join(format!("{n}.json")).exists())
            {
                return Ok(ready);
            }
        }
        let loaders = net::fetch_json(
            &ctx.http,
            &format!("https://meta.fabricmc.net/v2/versions/loader/{mc}"),
        )
        .await?;
        let list = loaders.as_array().cloned().unwrap_or_default();
        let Some(pick) = list
            .iter()
            .find(|x| x["loader"]["stable"].as_bool() == Some(true))
            .or(list.first())
        else {
            bail!("Fabric no soporta Minecraft {mc}");
        };
        let l = pick["loader"]["version"].as_str().unwrap_or("").to_string();
        let id = format!("fabric-loader-{l}-{mc}");
        let f = vdir.join(&id).join(format!("{id}.json"));
        if !f.exists() {
            let prof = net::fetch_json(
                &ctx.http,
                &format!("https://meta.fabricmc.net/v2/versions/loader/{mc}/{l}/profile/json"),
            )
            .await?;
            storage::write_json(&f, &prof)?;
        }
        Ok(id)
    })
}

fn find_forge(root: &Path, fv: &str, mc: &str) -> Option<String> {
    std::fs::read_dir(root.join("versions"))
        .ok()?
        .flatten()
        .map(|e| e.file_name().to_string_lossy().to_string())
        .find(|d| d.contains("forge") && d.contains(fv) && d.contains(mc))
}

pub fn ensure_forge<'a>(
    ctx: &'a Ctx,
    root: &'a Path,
    mc: &'a str,
    javaw: &'a Path,
) -> futures_util::future::BoxFuture<'a, Result<String>> {
    Box::pin(async move {
        let promos = net::fetch_json(
            &ctx.http,
            "https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json",
        )
        .await?;
        let p = &promos["promos"];
        let Some(fv) = p[format!("{mc}-recommended")]
            .as_str()
            .or(p[format!("{mc}-latest")].as_str())
            .map(str::to_string)
        else {
            bail!("Forge no tiene versión para Minecraft {mc}");
        };
        if let Some(id) = find_forge(root, &fv, mc) {
            return Ok(id);
        }
        let jar = root
            .join("runtime")
            .join(format!("forge-{mc}-{fv}-installer.jar"));
        ctx.notify(&format!("Descargando Forge {fv}…"));
        let url = format!("https://maven.minecraftforge.net/net/minecraftforge/forge/{mc}-{fv}/forge-{mc}-{fv}-installer.jar");
        net::download_retry(
            &ctx.http,
            &url,
            &jar,
            net::Expect::default(),
            Duration::from_secs(300),
        )
        .await?;
        let pf = root.join("launcher_profiles.json");
        if !pf.exists() {
            storage::write_json(
                &pf,
                &json!({ "profiles": {}, "selectedProfile": "", "clientToken": "snow", "authenticationDatabase": {}, "launcherVersion": { "name": "snow", "format": 21 } }),
            )?;
        }
        ctx.notify("Instalando Forge (puede tardar unos minutos)…");
        let java = super::java::console_java(javaw);
        let mut cmd = tokio::process::Command::new(&java);
        cmd.arg("-Djavax.net.ssl.trustStoreType=Windows-ROOT")
            .arg("-jar")
            .arg(&jar)
            .arg("--installClient")
            .arg(root)
            .current_dir(root)
            .stdout(Stdio::piped())
            .stderr(Stdio::piped());
        #[cfg(windows)]
        cmd.creation_flags(0x0800_0000);
        let mut child = cmd.spawn()?;
        let (out, err) = (child.stdout.take(), child.stderr.take());
        let pump = |r: Option<Box<dyn tokio::io::AsyncRead + Unpin + Send>>| async move {
            let mut lines = vec![];
            if let Some(r) = r {
                let mut br = BufReader::new(r).lines();
                while let Ok(Some(l)) = br.next_line().await {
                    if !l.trim().is_empty() {
                        ctx.log(format!("[Forge] {l}"));
                        lines.push(l);
                    }
                }
            }
            lines
        };
        let (o, e, status) = tokio::join!(
            pump(out.map(|x| Box::new(x) as _)),
            pump(err.map(|x| Box::new(x) as _)),
            child.wait()
        );
        let status = status?;
        let tail: Vec<String> = o.into_iter().chain(e).collect();
        if !status.success() {
            let last = tail
                .iter()
                .rev()
                .take(2)
                .rev()
                .cloned()
                .collect::<Vec<_>>()
                .join(" ");
            bail!(
                "El instalador de Forge falló (código {}). {last}",
                status.code().unwrap_or(-1)
            );
        }
        let _ = std::fs::remove_file(&jar);
        find_forge(root, &fv, mc)
            .ok_or_else(|| anyhow::anyhow!("Forge se instaló pero no se encontró su versión"))
    })
}

pub fn read_version_json(root: &Path, id: &str) -> Option<Value> {
    storage::read_json(&root.join("versions").join(id).join(format!("{id}.json")))
}
