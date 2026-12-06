use std::io::{Read, Write};
use std::path::Path;

use anyhow::{bail, Result};
use serde_json::json;
use zip::write::SimpleFileOptions;

const NAME: &str = "SnowMenu.zip";

fn ver(v: &str) -> [i64; 3] {
    let mut p = v.split('.').map(|n| n.parse::<i64>().unwrap_or(0));
    [
        p.next().unwrap_or(0),
        p.next().unwrap_or(0),
        p.next().unwrap_or(0),
    ]
}

fn cmp(a: &str, b: &str) -> std::cmp::Ordering {
    ver(a).cmp(&ver(b))
}

pub fn ge(mc: &str, v: &str) -> bool {
    ver(mc)[0] >= 26 || cmp(mc, v).is_ge()
}

pub fn pack_format(mc: &str) -> i64 {
    const T: &[(&str, i64)] = &[
        ("1.8", 1),
        ("1.9", 2),
        ("1.11", 3),
        ("1.13", 4),
        ("1.15", 5),
        ("1.16.2", 6),
        ("1.17", 7),
        ("1.18", 8),
        ("1.19", 9),
        ("1.19.3", 12),
        ("1.19.4", 13),
        ("1.20", 15),
        ("1.20.2", 18),
        ("1.20.3", 22),
        ("1.20.5", 32),
        ("1.21", 34),
        ("1.21.2", 42),
        ("1.21.4", 46),
        ("1.21.5", 55),
        ("1.21.6", 63),
        ("1.21.7", 64),
        ("1.21.9", 69),
        ("1.21.11", 75),
    ];
    T.iter()
        .filter(|(v, _)| ge(mc, v))
        .map(|(_, n)| *n)
        .last()
        .unwrap_or(1)
}

pub(crate) struct Rgba {
    pub w: u32,
    pub h: u32,
    pub data: Vec<u8>,
}

pub(crate) fn read_png(bytes: &[u8]) -> Result<Rgba> {
    let mut dec = png::Decoder::new(bytes);
    dec.set_transformations(png::Transformations::EXPAND | png::Transformations::STRIP_16);
    let mut r = dec.read_info()?;
    let mut buf = vec![0; r.output_buffer_size()];
    let info = r.next_frame(&mut buf)?;
    buf.truncate(info.buffer_size());
    let (w, h) = (info.width, info.height);
    let data = match info.color_type {
        png::ColorType::Rgba => buf,
        png::ColorType::Rgb => buf
            .chunks_exact(3)
            .flat_map(|p| [p[0], p[1], p[2], 255])
            .collect(),
        png::ColorType::GrayscaleAlpha => buf
            .chunks_exact(2)
            .flat_map(|p| [p[0], p[0], p[0], p[1]])
            .collect(),
        png::ColorType::Grayscale => buf.iter().flat_map(|&g| [g, g, g, 255]).collect(),
        png::ColorType::Indexed => bail!("formato PNG no soportado"),
    };
    Ok(Rgba { w, h, data })
}

pub(crate) fn write_png(img: &Rgba) -> Result<Vec<u8>> {
    let mut out = Vec::new();
    {
        let mut enc = png::Encoder::new(&mut out, img.w, img.h);
        enc.set_color(png::ColorType::Rgba);
        enc.set_depth(png::BitDepth::Eight);
        enc.write_header()?.write_image_data(&img.data)?;
    }
    Ok(out)
}

fn build_widgets(root: &Path, mc: &str, a: &Path) -> Result<Option<Vec<u8>>> {
    let jar = root.join("versions").join(mc).join(format!("{mc}.jar"));
    let Ok(f) = std::fs::File::open(&jar) else {
        return Ok(None);
    };
    let mut z = zip::ZipArchive::new(std::io::BufReader::new(f))?;
    let Ok(mut e) = z.by_name("assets/minecraft/textures/gui/widgets.png") else {
        return Ok(None);
    };
    let mut bytes = Vec::new();
    e.read_to_end(&mut bytes)?;
    let mut base = read_png(&bytes)?;
    for (file, y0) in [
        ("button_disabled", 46u32),
        ("button", 66),
        ("button_highlighted", 86),
    ] {
        let b = read_png(&std::fs::read(
            a.join("sprites").join("widget").join(format!("{file}.png")),
        )?)?;
        for y in 0..b.h {
            let dst = (((y0 + y) * base.w) * 4) as usize;
            let row = &b.data[(y * b.w * 4) as usize..((y + 1) * b.w * 4) as usize];
            if dst + row.len() <= base.data.len() {
                base.data[dst..dst + row.len()].copy_from_slice(row);
            }
        }
    }
    Ok(Some(write_png(&base)?))
}

pub fn build(mc: &str, dest: &Path, root: Option<&Path>, ui: bool, a: &Path) -> Result<()> {
    let mut entries: Vec<(String, Vec<u8>)> = Vec::new();
    let mut meta = json!({ "pack": { "pack_format": pack_format(mc), "description": "§bSnow Client §7- tema del menú" } });
    if ge(mc, "1.20.2") {
        meta["pack"]["supported_formats"] = json!({ "min_inclusive": 1, "max_inclusive": 999 });
    }
    if ge(mc, "1.21.9") {
        meta["pack"]["min_format"] = json!(1);
        meta["pack"]["max_format"] = json!(999);
    }
    entries.push(("pack.mcmeta".into(), serde_json::to_vec(&meta)?));
    let add = |entries: &mut Vec<(String, Vec<u8>)>, src: &str, dst: String| -> Result<()> {
        entries.push((dst, std::fs::read(a.join(src))?));
        Ok(())
    };
    let t = "assets/minecraft/textures/gui/";
    for i in 0..6 {
        add(
            &mut entries,
            &format!("title/background/panorama_{i}.png"),
            format!("{t}title/background/panorama_{i}.png"),
        )?;
    }
    if !ge(mc, "1.20.5") {
        add(
            &mut entries,
            "options_background.png",
            format!("{t}options_background.png"),
        )?;
    }
    if ge(mc, "1.20.5") {
        add(
            &mut entries,
            "menu_background.png",
            format!("{t}menu_background.png"),
        )?;
    }
    if ge(mc, "1.20.2") {
        for n in [
            "menu_list_background",
            "inworld_menu_list_background",
            "header_separator",
            "footer_separator",
        ] {
            add(&mut entries, &format!("{n}.png"), format!("{t}{n}.png"))?;
        }
        let nine = |w: u32, h: u32, border: serde_json::Value| {
            serde_json::to_vec(
                &json!({ "gui": { "scaling": { "type": "nine_slice", "width": w, "height": h, "border": border } } }),
            )
        };
        let widgets: [(&str, u32, u32, u32); 11] = [
            ("button", 200, 20, 3),
            ("button_highlighted", 200, 20, 3),
            ("button_disabled", 200, 20, 3),
            ("text_field", 200, 20, 1),
            ("text_field_highlighted", 200, 20, 1),
            ("slider", 200, 20, 3),
            ("slider_highlighted", 200, 20, 3),
            ("slider_handle", 8, 20, 3),
            ("slider_handle_highlighted", 8, 20, 3),
            ("scroller", 6, 32, 2),
            ("scroller_background", 6, 32, 2),
        ];
        for (n, w, h, b) in widgets {
            add(
                &mut entries,
                &format!("sprites/widget/{n}.png"),
                format!("{t}sprites/widget/{n}.png"),
            )?;
            entries.push((
                format!("{t}sprites/widget/{n}.png.mcmeta"),
                nine(w, h, json!(b))?,
            ));
        }
        let tab_b = nine(
            130,
            24,
            json!({ "left": 2, "top": 2, "right": 2, "bottom": 0 }),
        )?;
        for n in [
            "tab_selected",
            "tab_selected_highlighted",
            "tab_unselected",
            "tab_unselected_highlighted",
        ] {
            add(
                &mut entries,
                &format!("sprites/tab/{n}.png"),
                format!("{t}sprites/tab/{n}.png"),
            )?;
            entries.push((format!("{t}sprites/tab/{n}.png.mcmeta"), tab_b.clone()));
        }
    }
    add(
        &mut entries,
        "title/background/panorama_overlay.png",
        format!("{t}title/background/panorama_overlay.png"),
    )?;
    let mut sj = serde_json::Map::new();
    for (ev, f, vol) in [
        ("ui.button.click", "click", 0.9),
        ("ui.toast.in", "toast_in", 0.8),
        ("ui.toast.out", "toast_out", 0.8),
    ] {
        sj.insert(ev.into(), json!({ "replace": true, "sounds": [{ "name": format!("snowmenu/{f}"), "volume": vol }] }));
        add(
            &mut entries,
            &format!("sounds/{f}.ogg"),
            format!("assets/minecraft/sounds/snowmenu/{f}.ogg"),
        )?;
    }
    entries.push((
        "assets/minecraft/sounds.json".into(),
        serde_json::to_vec(&sj)?,
    ));
    add(&mut entries, "pack.png", "pack.png".into())?;
    if ui {
        let clear = write_png(&Rgba {
            w: 1,
            h: 1,
            data: vec![0; 4],
        })?;
        entries.push((format!("{t}title/minecraft.png"), clear.clone()));
        entries.push((format!("{t}title/edition.png"), clear));
        entries.push(("assets/minecraft/texts/splashes.txt".into(), Vec::new()));
    } else if ge(mc, "1.19.3") {
        add(
            &mut entries,
            "title/minecraft.png",
            format!("{t}title/minecraft.png"),
        )?;
        add(
            &mut entries,
            "title/edition.png",
            format!("{t}title/edition.png"),
        )?;
    } else {
        add(
            &mut entries,
            "title/minecraft_legacy.png",
            format!("{t}title/minecraft.png"),
        )?;
        add(
            &mut entries,
            "title/edition.png",
            format!("{t}title/edition.png"),
        )?;
    }
    if !ge(mc, "1.20.2") {
        if let Some(root) = root {
            if let Ok(Some(w)) = build_widgets(root, mc, a) {
                entries.push((format!("{t}widgets.png"), w));
            }
        }
    }
    if let Some(dir) = dest.parent() {
        std::fs::create_dir_all(dir)?;
    }
    let tmp = dest.with_extension("zip.tmp");
    {
        let mut zw = zip::ZipWriter::new(std::io::BufWriter::new(std::fs::File::create(&tmp)?));
        let opts =
            SimpleFileOptions::default().compression_method(zip::CompressionMethod::Deflated);
        for (name, data) in &entries {
            zw.start_file(name.as_str(), opts)?;
            zw.write_all(data)?;
        }
        zw.finish()?.flush()?;
    }
    std::fs::rename(&tmp, dest).or_else(|_| {
        std::fs::copy(&tmp, dest)?;
        std::fs::remove_file(&tmp)
    })?;
    Ok(())
}

pub fn enable(dir: &Path, mc: &str) -> Result<()> {
    enable_pack(dir, mc, NAME)
}

pub fn enable_pack(dir: &Path, mc: &str, name: &str) -> Result<()> {
    let f = dir.join("options.txt");
    let legacy = !ge(mc, "1.13");
    let entry = if legacy {
        name.to_string()
    } else {
        format!("file/{name}")
    };
    let mut lines: Vec<String> = match std::fs::read_to_string(&f) {
        Ok(text) => text
            .split('\n')
            .map(|l| l.trim_end_matches('\r').to_string())
            .collect(),
        Err(_) => Vec::new(),
    };
    let i = lines.iter().position(|l| l.starts_with("resourcePacks:"));
    let mut arr: Vec<String> = i
        .and_then(|i| serde_json::from_str(&lines[i]["resourcePacks:".len()..]).ok())
        .unwrap_or_default();
    arr.retain(|x| x != name && *x != format!("file/{name}"));
    if !legacy && !arr.iter().any(|x| x == "vanilla") {
        arr.insert(0, "vanilla".into());
    }
    arr.push(entry);
    let line = format!("resourcePacks:{}", serde_json::to_string(&arr)?);
    match i {
        Some(i) => lines[i] = line,
        None => lines.push(line),
    }
    let n = lines.len();
    let kept: Vec<&String> = lines
        .iter()
        .enumerate()
        .filter(|(k, l)| !l.is_empty() || *k < n - 1)
        .map(|(_, l)| l)
        .collect();
    let body = kept
        .iter()
        .map(|s| s.as_str())
        .collect::<Vec<_>>()
        .join("\n")
        + "\n";
    std::fs::write(&f, body)?;
    Ok(())
}

pub fn disable(dir: &Path) {
    disable_pack(dir, NAME)
}

pub fn disable_pack(dir: &Path, name: &str) {
    let f = dir.join("options.txt");
    let Ok(text) = std::fs::read_to_string(&f) else {
        return;
    };
    let mut lines: Vec<String> = text
        .split('\n')
        .map(|l| l.trim_end_matches('\r').to_string())
        .collect();
    let Some(i) = lines.iter().position(|l| l.starts_with("resourcePacks:")) else {
        return;
    };
    let Ok(mut arr) = serde_json::from_str::<Vec<String>>(&lines[i][14..]) else {
        return;
    };
    arr.retain(|x| x != name && *x != format!("file/{name}"));
    lines[i] = format!(
        "resourcePacks:{}",
        serde_json::to_string(&arr).unwrap_or_else(|_| "[]".into())
    );
    let _ = std::fs::write(&f, lines.join("\n"));
}

pub fn install(dir: &Path, mc: &str, on: bool, root: &Path, ui: bool, assets: &Path) -> Result<()> {
    let cfg = dir.join("config");
    let _ = std::fs::create_dir_all(&cfg);
    let _ = std::fs::write(
        cfg.join("snow-menu.json"),
        json!({ "ui": on && ui }).to_string(),
    );
    if !on {
        disable(dir);
        return Ok(());
    }
    build(
        mc,
        &dir.join("resourcepacks").join(NAME),
        Some(root),
        ui,
        assets,
    )?;
    enable(dir, mc)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn pack_format_matches_js_table() {
        assert_eq!(pack_format("1.19"), 9);
        assert_eq!(pack_format("1.20.1"), 15);
        assert_eq!(pack_format("1.21.1"), 34);
        assert_eq!(pack_format("1.21.11"), 75);
        assert_eq!(pack_format("26.1"), 75);
    }

    #[test]
    fn enable_adds_pack_after_vanilla_once() {
        let dir =
            std::env::temp_dir().join(format!("snow-menupack-{}", uuid::Uuid::new_v4().simple()));
        std::fs::create_dir_all(&dir).unwrap();
        std::fs::write(
            dir.join("options.txt"),
            "version:3955\nresourcePacks:[\"file/SnowMenu.zip\"]\nfov:0.0\n",
        )
        .unwrap();
        enable(&dir, "1.21.1").unwrap();
        enable(&dir, "1.21.1").unwrap();
        let t = std::fs::read_to_string(dir.join("options.txt")).unwrap();
        assert!(
            t.contains("resourcePacks:[\"vanilla\",\"file/SnowMenu.zip\"]"),
            "{t}"
        );
        assert!(t.ends_with("fov:0.0\n"));
        let _ = std::fs::remove_dir_all(dir);
    }
}
