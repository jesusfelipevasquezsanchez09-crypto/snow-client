use std::io::{Read, Write};
use std::path::{Path, PathBuf};

use anyhow::{Context, Result};
use serde_json::json;
use zip::write::SimpleFileOptions;

use crate::menupack::{self, ge, pack_format, read_png, write_png};

pub const NAME: &str = "SnowTheme.zip";
const REV: u32 = 1;

const DIRS: &[&str] = &[
    "assets/minecraft/textures/gui/container/",
    "assets/minecraft/textures/gui/sprites/container/",
    "assets/minecraft/textures/gui/sprites/recipe_book/",
];
const FILES: &[&str] = &["assets/minecraft/textures/gui/recipe_book.png"];

fn tint(px: &mut [u8]) {
    let (r, g, b) = (px[0] as i32, px[1] as i32, px[2] as i32);
    if px[3] == 0 || r.max(g).max(b) - r.min(g).min(b) > 14 {
        return;
    }
    let v = (r + g + b) as f32 / 3.0;
    px[0] = (v * 0.80) as u8;
    px[1] = (v * 0.89) as u8;
    px[2] = (v * 1.07).min(255.0) as u8;
}

fn client_jar(root: &Path, mc: &str, custom: Option<&str>) -> Option<PathBuf> {
    [Some(mc), custom]
        .into_iter()
        .flatten()
        .map(|id| root.join("versions").join(id).join(format!("{id}.jar")))
        .find(|p| p.exists())
}

fn build(jar: &Path, mc: &str, dest: &Path) -> Result<usize> {
    let mut z = zip::ZipArchive::new(std::io::BufReader::new(std::fs::File::open(jar)?))?;
    let names: Vec<String> = z
        .file_names()
        .filter(|n| {
            n.ends_with(".png") && (DIRS.iter().any(|d| n.starts_with(d)) || FILES.contains(n))
        })
        .map(str::to_string)
        .collect();
    let mut meta = json!({ "pack": { "pack_format": pack_format(mc), "description": "§bSnow Client §7- tema del juego" } });
    if ge(mc, "1.20.2") {
        meta["pack"]["supported_formats"] = json!({ "min_inclusive": 1, "max_inclusive": 999 });
    }
    if ge(mc, "1.21.9") {
        meta["pack"]["min_format"] = json!(1);
        meta["pack"]["max_format"] = json!(999);
    }
    let tmp = dest.with_extension("zip.tmp");
    let mut n = 0;
    {
        let mut zw = zip::ZipWriter::new(std::io::BufWriter::new(std::fs::File::create(&tmp)?));
        let opts =
            SimpleFileOptions::default().compression_method(zip::CompressionMethod::Deflated);
        zw.start_file("pack.mcmeta", opts)?;
        zw.write_all(&serde_json::to_vec(&meta)?)?;
        for name in names {
            let mut bytes = Vec::new();
            z.by_name(&name)?.read_to_end(&mut bytes)?;
            let Ok(mut img) = read_png(&bytes) else {
                continue;
            };
            img.data.chunks_exact_mut(4).for_each(tint);
            zw.start_file(name.as_str(), opts)?;
            zw.write_all(&write_png(&img)?)?;
            let m = format!("{name}.mcmeta");
            if let Ok(mut e) = z.by_name(&m) {
                let mut mb = Vec::new();
                e.read_to_end(&mut mb)?;
                zw.start_file(m.as_str(), opts)?;
                zw.write_all(&mb)?;
            }
            n += 1;
        }
        zw.finish()?.flush()?;
    }
    std::fs::rename(&tmp, dest).or_else(|_| {
        std::fs::copy(&tmp, dest)?;
        std::fs::remove_file(&tmp)
    })?;
    Ok(n)
}

pub fn install(dir: &Path, mc: &str, on: bool, root: &Path, custom: Option<&str>) -> Result<usize> {
    if !on {
        menupack::disable_pack(dir, NAME);
        return Ok(0);
    }
    let packs = dir.join("resourcepacks");
    std::fs::create_dir_all(&packs)?;
    let dest = packs.join(NAME);
    let stamp = packs.join("SnowTheme.ver");
    let want = format!("{mc}:{REV}");
    let mut n = 0;
    if !dest.exists() || std::fs::read_to_string(&stamp).ok().as_deref() != Some(want.as_str()) {
        let jar = client_jar(root, mc, custom).context("no está el jar de Minecraft")?;
        n = build(&jar, mc, &dest)?;
        std::fs::write(&stamp, &want)?;
    }
    menupack::enable_pack(dir, mc, NAME)?;
    Ok(n)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn tint_only_greys() {
        let mut bg = [198, 198, 198, 255];
        tint(&mut bg);
        assert_eq!(bg, [158, 176, 211, 255]);
        let mut red = [200, 40, 40, 255];
        tint(&mut red);
        assert_eq!(red, [200, 40, 40, 255]);
        let mut clear = [198, 198, 198, 0];
        tint(&mut clear);
        assert_eq!(clear[0], 198);
    }

    #[test]
    fn options_keep_menu_pack() {
        let dir = std::env::temp_dir().join(format!("snow-theme-test-{}", std::process::id()));
        std::fs::create_dir_all(&dir).unwrap();
        let opt = dir.join("options.txt");
        std::fs::write(
            &opt,
            "fov:0.0
resourcePacks:[\"vanilla\",\"file/SnowMenu.zip\"]
",
        )
        .unwrap();
        menupack::enable_pack(&dir, "1.21.11", NAME).unwrap();
        let t = std::fs::read_to_string(&opt).unwrap();
        assert!(
            t.contains(r#"resourcePacks:["vanilla","file/SnowMenu.zip","file/SnowTheme.zip"]"#),
            "{t}"
        );
        install(&dir, "1.21.11", false, &dir, None).unwrap();
        let t = std::fs::read_to_string(&opt).unwrap();
        assert!(
            t.contains(r#"resourcePacks:["vanilla","file/SnowMenu.zip"]"#),
            "{t}"
        );
        assert!(t.contains("fov:0.0"));
        let _ = std::fs::remove_dir_all(&dir);
    }
}

#[cfg(test)]
mod real_jar {
    #[test]
    #[ignore]
    fn build_from_jar() {
        let (Ok(jar), Ok(out)) = (
            std::env::var("SNOW_THEME_JAR"),
            std::env::var("SNOW_THEME_OUT"),
        ) else {
            return;
        };
        let mc = std::env::var("SNOW_THEME_MC").unwrap_or_else(|_| "1.21.11".into());
        let n = super::build(std::path::Path::new(&jar), &mc, std::path::Path::new(&out)).unwrap();
        assert!(n > 10, "solo {n} texturas");
        println!("texturas: {n}");
    }
}
