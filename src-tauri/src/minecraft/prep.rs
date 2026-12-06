use std::path::Path;

use futures_util::future::join_all;
use serde_json::{json, Map, Value};

use crate::app::Ctx;
use crate::{mods, storage};

pub const FPS_MODS: [(&str, &str); 7] = [
    ("AANobbMI", "Sodium"),
    ("5ZwdcRci", "ImmediatelyFast"),
    ("NNAgCjsB", "Entity Culling"),
    ("moreculling", "MoreCulling"),
    ("uXXizFIs", "FerriteCore"),
    ("g96Z4WVZ", "BadOptimizations"),
    ("dynamic-fps", "Dynamic FPS"),
];
pub const OPT_MODS: [(&str, &str); 4] = [
    ("PtjYWJkn", "Sodium Extra"),
    ("Bh37bMuy", "Reese's Sodium Options"),
    ("RSeLon5O", "Particle Core"),
    ("Nz0RSWrF", "Lazy Language Loader"),
];
pub const OPT_MARKER: &str = ".snow-optimizada";
pub const FPS_RETIRED: [(&str, &str); 4] = [
    ("gvQqBUqZ", "Lithium"),
    ("fQEb0iXm", "Krypton"),
    ("OVuFYfre", "Enhanced Block Entities"),
    ("modernfix", "ModernFix"),
];
pub const FABRIC_API: &str = "P7dR8mSH";
pub const WAVEY_ID: &str = "kYuIpRLv";

fn parse_ver(v: &str) -> Option<(i64, i64, i64)> {
    let re = regex::Regex::new(r"^(\d+)\.(\d+)(?:\.(\d+))?").ok()?;
    let c = re.captures(v)?;
    Some((
        c[1].parse().ok()?,
        c[2].parse().ok()?,
        c.get(3).and_then(|m| m.as_str().parse().ok()).unwrap_or(0),
    ))
}

pub fn at_least_119(v: &str) -> bool {
    match parse_ver(v) {
        Some((a, b, _)) => {
            if a != 1 {
                a > 1
            } else {
                b >= 19
            }
        }
        None => false,
    }
}

pub fn at_least_1165(v: &str) -> bool {
    match parse_ver(v) {
        Some((a, b, c)) => {
            if a != 1 {
                a > 1
            } else {
                b > 16 || (b == 16 && c >= 5)
            }
        }
        None => false,
    }
}

pub fn retire_fps_mods(ctx: &Ctx, dir: &Path) {
    let meta_path = dir.join(".snow-mods.json");
    let Some(mut meta) = storage::read_json(&meta_path).and_then(|v| v.as_object().cloned()) else {
        return;
    };
    let mut changed = false;
    let files: Vec<(String, String)> = meta
        .iter()
        .filter_map(|(f, i)| {
            let id = i["id"].as_str()?;
            FPS_RETIRED
                .iter()
                .find(|(rid, _)| *rid == id)
                .map(|(_, name)| (f.clone(), (*name).to_string()))
        })
        .collect();
    for (file, name) in files {
        let p = dir.join(&file);
        if p.exists() && std::fs::remove_file(&p).is_err() {
            continue;
        }
        meta.remove(&file);
        changed = true;
        ctx.log(format!(
            "[Snow FPS Boost] {name} quitado: no ayuda jugando en una network."
        ));
    }
    if changed {
        let _ = storage::write_json(&meta_path, &meta);
    }
}

fn dynfps_default() -> Value {
    json!({ "enabled": true, "uncap_menu_frame_rate": false, "ignore_initial_click": "disabled", "idle": { "timeout": 300, "condition": "vanilla" },
      "battery_tracker": { "enabled": false, "critical_level": 10, "switch_states": false, "notifications": true, "show_when_debug": false, "display": { "condition": "critical", "placement": "top_left" } },
      "volume_transition_speed": { "up": 1.0, "down": 0.5 },
      "states": {
        "hovered": { "frame_rate_target": 60, "enable_vsync": "false", "volume_multipliers": {}, "graphics_state": "default", "show_toasts": true, "run_garbage_collector": false },
        "unfocused": { "frame_rate_target": 1, "enable_vsync": "false", "volume_multipliers": { "master": 0.25 }, "graphics_state": "default", "show_toasts": false, "run_garbage_collector": false },
        "invisible": { "frame_rate_target": 0, "enable_vsync": "false", "volume_multipliers": { "master": 0.0 }, "graphics_state": "default", "show_toasts": false, "run_garbage_collector": false },
        "unplugged": { "frame_rate_target": -1, "enable_vsync": "true", "volume_multipliers": {}, "graphics_state": "default", "show_toasts": true, "run_garbage_collector": false },
        "abandoned": { "frame_rate_target": 10, "enable_vsync": "false", "volume_multipliers": {}, "graphics_state": "default", "show_toasts": false, "run_garbage_collector": false }
      }, "download_natives": true, "mock_battery_data": false })
}

pub fn tune_dynamic_fps(ctx: &Ctx, inst: &Path) -> anyhow::Result<()> {
    let mark = inst.join("config").join(".snow-dynfps");
    if mark.exists() {
        return Ok(());
    }
    let meta = storage::read_json(&inst.join("mods").join(".snow-mods.json")).unwrap_or(json!({}));
    let ver = meta
        .as_object()
        .into_iter()
        .flat_map(|m| m.values())
        .find(|x| x["id"].as_str() == Some("dynamic-fps"))
        .and_then(|x| x["ver"].as_str())
        .unwrap_or("")
        .to_string();
    let major: i64 = ver
        .chars()
        .take_while(char::is_ascii_digit)
        .collect::<String>()
        .parse()
        .unwrap_or(0);
    if major < 3 {
        return Ok(());
    }
    let f = inst.join("config").join("dynamic_fps.json");
    let Some(mut c) = storage::read_json(&f).filter(Value::is_object) else {
        return Ok(());
    };
    let def = dynfps_default();
    if !c["states"].is_object() {
        c["states"] = json!({});
    }
    let mut st = |k: &str, patch: Value| {
        let mut merged = def["states"][k].as_object().cloned().unwrap_or_default();
        if let Some(cur) = c["states"][k].as_object() {
            for (kk, v) in cur {
                merged.insert(kk.clone(), v.clone());
            }
        }
        for (kk, v) in patch.as_object().cloned().unwrap_or_default() {
            merged.insert(kk, v);
        }
        c["states"][k] = Value::Object(merged);
    };
    st(
        "hovered",
        json!({ "frame_rate_target": -1, "volume_multipliers": {} }),
    );
    st(
        "unfocused",
        json!({ "frame_rate_target": 60, "volume_multipliers": {}, "show_toasts": true }),
    );
    st("invisible", json!({ "volume_multipliers": {} }));
    std::fs::create_dir_all(inst.join("config"))?;
    std::fs::write(&f, serde_json::to_string_pretty(&c)?)?;
    std::fs::write(&mark, "ok")?;
    ctx.log("[Snow FPS Boost] Dynamic FPS ajustado: fuera de foco 60 FPS y volumen normal (para directos).");
    Ok(())
}

fn simplify(s: &str) -> String {
    s.to_lowercase()
        .chars()
        .filter(|c| c.is_ascii_alphanumeric())
        .collect()
}

pub fn is_optimized(dir: &Path) -> bool {
    dir.join(OPT_MARKER).exists()
}

pub fn ensure_fps_boost<'a>(
    ctx: &'a Ctx,
    dir: &'a Path,
    mc: &'a str,
    opt: bool,
) -> futures_util::future::BoxFuture<'a, anyhow::Result<()>> {
    Box::pin(async move {
        if !at_least_1165(mc) {
            return Ok(());
        }
        std::fs::create_dir_all(dir)?;
        let meta = mods::read_meta(dir);
        let existing: Vec<String> = std::fs::read_dir(dir)?
            .flatten()
            .map(|e| e.file_name().to_string_lossy().to_lowercase())
            .filter(|f| f.ends_with(".jar"))
            .collect();
        let skip_path = dir.join(".snow-fps-skip.json");
        let mut skip = storage::read_json(&skip_path)
            .and_then(|v| v.as_object().cloned())
            .unwrap_or_default();
        const WEEK: i64 = 7 * 86_400_000;
        let now = crate::commands::now_ms();
        let extra: &[(&str, &str)] = if opt { &OPT_MODS } else { &[] };
        let tasks: Vec<(&str, &str)> = FPS_MODS
            .iter()
            .chain(extra)
            .copied()
            .filter(|(id, name)| {
                let known = meta.values().any(|x| x["id"].as_str() == Some(*id));
                let named = existing
                    .iter()
                    .any(|f| simplify(f).contains(&simplify(name)));
                let sk = &skip.get(*id).cloned().unwrap_or(Value::Null);
                let skipped =
                    sk["mc"].as_str() == Some(mc) && now - sk["t"].as_i64().unwrap_or(0) < WEEK;
                !known && !named && !skipped
            })
            .collect();
        if tasks.is_empty() {
            return Ok(());
        }
        ctx.notify(&format!(
            "Snow FPS Boost: preparando {} optimizaciones en paralelo…",
            tasks.len()
        ));
        let results = join_all(tasks.iter().map(|(id, name)| async move {
            let r = mods::install_one(ctx, dir, id, mc, "fabric", json!({ "name": name })).await;
            if r.is_ok() {
                ctx.log(format!(
                    "[Snow FPS Boost] {name} instalado para Minecraft {mc}."
                ));
            }
            r
        }))
        .await;
        let mut skip_changed = false;
        for ((id, name), r) in tasks.iter().zip(results) {
            if let Err(e) = r {
                let msg = e.to_string();
                ctx.log(format!("[Snow FPS Boost] {name} omitido para {mc}: {msg}"));
                if msg.to_lowercase().contains("no tiene versi") {
                    skip.insert((*id).to_string(), json!({ "mc": mc, "t": now }));
                    skip_changed = true;
                }
            }
        }
        if skip_changed {
            let _ = std::fs::write(&skip_path, Value::Object(skip).to_string());
        }
        Ok(())
    })
}

fn mc_minor_of(v: &str) -> i64 {
    regex::Regex::new(r"^1\.(\d+)")
        .ok()
        .and_then(|r| r.captures(v))
        .and_then(|c| c[1].parse().ok())
        .unwrap_or(99)
}

pub fn apply_perf_options(dir: &Path, mc: &str, mode: &str) -> anyhow::Result<()> {
    if mode == "off" {
        return Ok(());
    }
    let marker = dir.join(".snow-perf");
    if std::fs::read_to_string(&marker)
        .map(|s| s.trim() == mode)
        .unwrap_or(false)
    {
        return Ok(());
    }
    let f = dir.join("options.txt");
    let mut lines: Vec<String> = std::fs::read_to_string(&f)
        .map(|t| {
            t.lines()
                .filter(|l| !l.is_empty())
                .map(str::to_string)
                .collect()
        })
        .unwrap_or_default();
    fn get(lines: &[String], k: &str) -> Option<String> {
        lines
            .iter()
            .find(|x| x.starts_with(&format!("{k}:")))
            .map(|l| l[k.len() + 1..].to_string())
    }
    fn set(lines: &mut Vec<String>, k: &str, v: impl std::fmt::Display) {
        let l = format!("{k}:{v}");
        match lines.iter().position(|x| x.starts_with(&format!("{k}:"))) {
            Some(i) => lines[i] = l,
            None => lines.push(l),
        }
    }
    fn cap(lines: &mut Vec<String>, k: &str, max: i64) {
        let c = get(lines, k).and_then(|v| {
            let t = v.trim();
            let num: String = t
                .chars()
                .enumerate()
                .take_while(|(i, ch)| ch.is_ascii_digit() || (*i == 0 && *ch == '-'))
                .map(|(_, ch)| ch)
                .collect();
            num.parse::<i64>().ok()
        });
        if !c.is_some_and(|c| c <= max) {
            set(lines, k, max);
        }
    }
    let m = mc_minor_of(mc);
    let ultra = mode == "ultra";
    let max = mode == "max" || ultra;
    set(&mut lines, "maxFps", 260);
    set(&mut lines, "enableVsync", "false");
    set(&mut lines, "entityShadows", "false");
    set(&mut lines, "biomeBlendRadius", if max { 0 } else { 2 });
    set(&mut lines, "particles", if max { 2 } else { 1 });
    cap(&mut lines, "renderDistance", if max { 8 } else { 12 });
    if m >= 18 {
        cap(&mut lines, "simulationDistance", if max { 6 } else { 10 });
        set(
            &mut lines,
            "entityDistanceScaling",
            if max { "0.6" } else { "0.8" },
        );
    }
    if ultra {
        cap(&mut lines, "renderDistance", 5);
        cap(&mut lines, "maxFps", 260);
        set(&mut lines, "particles", 2);
        set(&mut lines, "renderClouds", "\"false\"");
        set(&mut lines, "fancyGraphics", "false");
        set(&mut lines, "bobView", "false");
        set(&mut lines, "glintSpeed", "0.0");
        set(&mut lines, "glintStrength", "0.0");
        if m >= 18 {
            cap(&mut lines, "simulationDistance", 5);
            set(&mut lines, "entityDistanceScaling", "0.5");
            set(&mut lines, "fovEffectScale", "0.0");
            set(&mut lines, "screenEffectScale", "0.0");
        }
        if m >= 19 {
            set(&mut lines, "darknessEffectScale", "0.0");
            set(&mut lines, "damageTiltStrength", "0.0");
        }
    }
    if max {
        set(&mut lines, "graphicsMode", 0);
        set(&mut lines, "mipmapLevels", 0);
        if m >= 18 {
            set(&mut lines, "ao", "false");
            set(&mut lines, "cloudRenderMode", "\"off\"");
        }
    }
    std::fs::create_dir_all(dir)?;
    std::fs::write(&f, lines.join("\n") + "\n")?;
    std::fs::write(&marker, mode)?;
    Ok(())
}

pub fn write_perf_config(ctx: &Ctx, dir: &Path) -> anyhow::Result<()> {
    let n = |k: &str, d: i64| {
        ctx.set_str(k)
            .and_then(|v| v.trim().parse::<f64>().ok())
            .map(|f| f.trunc() as i64)
            .unwrap_or(d)
    };
    let body = json!({
        "cosmetics": n("cosDist", 16), "cloth": n("clothDist", 12), "skins3d": n("skinDist", 12),
        "engine": engine_config(Some(engine_mode(ctx, dir).as_str())),
    })
    .to_string();
    storage::write_if_changed(&dir.join("config").join("snow-perf.json"), &body)
}

pub fn engine_mode(ctx: &Ctx, dir: &Path) -> String {
    let m = ctx.set_str("snowEngine").unwrap_or_else(|| "balanced".into());
    if m != "off" && is_optimized(dir) {
        "max".into()
    } else {
        m
    }
}

pub fn engine_config(mode: Option<&str>) -> Value {
    match mode.unwrap_or("balanced") {
        "off" => json!({ "on": false }),
        "max" => json!({ "on": true, "decor": 20, "mobs": 32, "blocks": 16, "particles": 20, "signs": 10, "labels": 16, "hud": 20 }),
        _ => json!({ "on": true, "decor": 48, "mobs": 64, "blocks": 48, "particles": 48, "signs": 24, "labels": 32, "hud": 60 }),
    }
}

pub fn engine_jvm_arg(mode: Option<&str>) -> Option<String> {
    (mode != Some("off")).then(|| "-Dsnow.engine=1".to_string())
}

pub fn install_loading_video(ctx: &Ctx, dir: &Path) -> anyhow::Result<()> {
    let dst = dir.join("config").join("snow-loading.bin");
    let src = ctx.asset("loading/snow-loading.bin");
    if ctx.set_str("loadVideo").as_deref() == Some("off") || !src.exists() {
        let _ = std::fs::remove_file(&dst);
        return Ok(());
    }
    std::fs::create_dir_all(dst.parent().unwrap_or(dir))?;
    let differs = std::fs::metadata(&dst)
        .map(|m| m.len() != std::fs::metadata(&src).map(|s| s.len()).unwrap_or(0))
        .unwrap_or(true);
    if differs {
        std::fs::copy(&src, &dst)?;
    }
    Ok(())
}

pub fn write_ranks(ctx: &Ctx, inst: &Path) -> anyhow::Result<()> {
    let names: Map<String, Value> = crate::remote::ranks_map(ctx);
    let body = storage::to_json_1(&json!({ "version": 1, "names": names }))?;
    storage::write_if_changed(&inst.join("config").join("snow-ranks.json"), &body)
}

pub fn remove_fake_fps_addon(ctx: &Ctx, dir: &Path) {
    let Ok(rd) = std::fs::read_dir(dir) else {
        return;
    };
    for e in rd.flatten() {
        let f = e.file_name().to_string_lossy().to_string();
        let l = f.to_lowercase();
        if l.starts_with("snow-fps-fake-")
            && l.ends_with(".jar")
            && std::fs::remove_file(e.path()).is_ok()
        {
            ctx.log(format!("[Snow] Quitado el contador de FPS falso ({f})."));
        }
    }
}

fn has_fabric_api(mods_dir: &Path) -> bool {
    std::fs::read_dir(mods_dir)
        .map(|rd| {
            rd.flatten().any(|e| {
                let f = e.file_name().to_string_lossy().to_lowercase();
                f.starts_with("fabric-api") && f.ends_with(".jar")
            })
        })
        .unwrap_or(false)
}

fn scan_jar<R: std::io::Read + std::io::Seek>(
    z: &mut zip::ZipArchive<R>,
    provided: &mut std::collections::HashSet<String>,
    mut needed: Option<&mut std::collections::HashSet<String>>,
) {
    use std::io::Read;
    let read = |z: &mut zip::ZipArchive<R>, name: &str| -> Option<Vec<u8>> {
        let mut f = z.by_name(name).ok()?;
        let mut b = Vec::new();
        f.read_to_end(&mut b).ok()?;
        Some(b)
    };
    if let Some(j) =
        read(z, "fabric.mod.json").and_then(|b| serde_json::from_slice::<Value>(&b).ok())
    {
        if let Some(id) = j["id"].as_str() {
            provided.insert(id.to_string());
        }
        for p in j["provides"]
            .as_array()
            .into_iter()
            .flatten()
            .filter_map(Value::as_str)
        {
            provided.insert(p.to_string());
        }
        if let (Some(n), Some(d)) = (needed.as_deref_mut(), j["depends"].as_object()) {
            n.extend(d.keys().cloned());
        }
    }
    let nested: Vec<String> = z
        .file_names()
        .filter(|n| n.starts_with("META-INF/jars/") && n.ends_with(".jar"))
        .map(str::to_string)
        .collect();
    for name in nested {
        if let Some(b) = read(z, &name) {
            if let Ok(mut inner) = zip::ZipArchive::new(std::io::Cursor::new(b)) {
                scan_jar(&mut inner, provided, None);
            }
        }
    }
}

pub async fn ensure_declared_deps(ctx: &Ctx, mods_dir: &Path, mc: &str) {
    const BUILTIN: [&str; 5] = ["minecraft", "java", "fabricloader", "fabric", "mixinextras"];
    let jars: Vec<std::path::PathBuf> = std::fs::read_dir(mods_dir)
        .map(|rd| {
            rd.flatten()
                .map(|e| e.path())
                .filter(|p| p.extension().is_some_and(|x| x == "jar"))
                .collect()
        })
        .unwrap_or_default();
    let mut names: Vec<String> = jars
        .iter()
        .filter_map(|p| p.file_name().map(|n| n.to_string_lossy().to_string()))
        .collect();
    names.sort();
    let stamp = names.join("|");
    let mark = mods_dir.join(".snow-deps-check");
    if std::fs::read_to_string(&mark).ok().as_deref() == Some(stamp.as_str()) {
        return;
    }
    let (mut provided, mut needed) = (
        std::collections::HashSet::new(),
        std::collections::HashSet::new(),
    );
    for j in &jars {
        let Ok(f) = std::fs::File::open(j) else {
            continue;
        };
        if let Ok(mut z) = zip::ZipArchive::new(std::io::BufReader::new(f)) {
            scan_jar(&mut z, &mut provided, Some(&mut needed));
        }
    }
    let missing: Vec<String> = needed
        .into_iter()
        .filter(|id| {
            !provided.contains(id) && !BUILTIN.contains(&id.as_str()) && !id.starts_with("fabric-")
        })
        .collect();
    let mut all_ok = true;
    for id in missing {
        match mods::install_one(ctx, mods_dir, &id, mc, "fabric", json!({ "name": id })).await {
            Ok(()) => ctx.log(format!(
                "[Snow] Dependencia instalada: {id} (la pedía otro mod y no venía declarada)."
            )),
            Err(e) => {
                all_ok = false;
                ctx.log(format!(
                    "[Snow] Falta la dependencia «{id}» y no se pudo instalar: {e}"
                ));
            }
        }
    }
    if all_ok {
        let mut n: Vec<String> = std::fs::read_dir(mods_dir)
            .map(|rd| {
                rd.flatten()
                    .filter_map(|e| {
                        let f = e.file_name().to_string_lossy().to_string();
                        f.ends_with(".jar").then_some(f)
                    })
                    .collect()
            })
            .unwrap_or_default();
        n.sort();
        let _ = std::fs::write(&mark, n.join("|"));
    }
}

pub async fn ensure_fabric_api(ctx: &Ctx, mods_dir: &Path, mc: &str, who: &str) {
    if has_fabric_api(mods_dir) {
        return;
    }
    ctx.notify("Instalando Fabric API…");
    if let Err(e) = mods::install_one(
        ctx,
        mods_dir,
        FABRIC_API,
        mc,
        "fabric",
        json!({ "name": "Fabric API" }),
    )
    .await
    {
        ctx.log(format!("[{who}] No se pudo instalar Fabric API: {e}"));
    }
}

pub fn ensure_menu_anim_addon<'a>(
    ctx: &'a Ctx,
    mods_dir: &'a Path,
    mc: &'a str,
) -> futures_util::future::BoxFuture<'a, anyhow::Result<()>> {
    Box::pin(async move {
        let name = "snow-menu-anim-1.21.1.jar";
        let target = mods_dir.join(name);
        if ctx.set_str("menuAnim").as_deref() == Some("off") || mc != "1.21.1" {
            let _ = std::fs::remove_file(&target);
            return Ok(());
        }
        let source = ctx.asset(&format!("snowmenuanim/{name}"));
        if !source.exists() {
            ctx.log("[Snow Menu Animations] No se encontró el addon compilado. Consulta snow-menu-anim-addon/LEEME.md para compilarlo.");
            return Ok(());
        }
        std::fs::create_dir_all(mods_dir)?;
        let differs = std::fs::metadata(&target)
            .map(|m| m.len() != std::fs::metadata(&source).map(|s| s.len()).unwrap_or(0))
            .unwrap_or(true);
        if differs {
            std::fs::copy(&source, &target)?;
        }
        ctx.log("[Snow Menu Animations] Animaciones del menú instaladas para Fabric 1.21.1.");
        ensure_fabric_api(ctx, mods_dir, mc, "Snow Menu Animations").await;
        Ok(())
    })
}

pub async fn ensure_wavey_capes(ctx: &Ctx, inst: &Path, mods_dir: &Path, mc: &str) {
    let mut on = true;
    if let Some(c) = storage::read_json(&inst.join("config").join("snow-client.json")) {
        let prof = c["profile"].as_str().unwrap_or("Default").to_string();
        if c["profiles"][&prof]["cape-physics"]["on"].as_bool() == Some(false) {
            on = false;
        }
    }
    let list = mods::list(mods_dir);
    let mine: Vec<&Value> = list
        .as_array()
        .into_iter()
        .flatten()
        .filter(|m| m["id"].as_str() == Some(WAVEY_ID))
        .collect();
    if !on {
        for m in mine {
            let _ = std::fs::remove_file(mods_dir.join(m["file"].as_str().unwrap_or("_")));
        }
        return;
    }
    if mine.iter().any(|m| m["enabled"].as_bool() == Some(true)) {
        return;
    }
    match mods::install_one(
        ctx,
        mods_dir,
        WAVEY_ID,
        mc,
        "fabric",
        json!({ "name": "Wavey Capes" }),
    )
    .await
    {
        Ok(()) => ctx.log("[Snow] Capa Realista: Wavey Capes instalado."),
        Err(e) => ctx.log(format!(
            "[Snow] Capa Realista: se usa la capa propia de Snow ({e})"
        )),
    }
}

pub fn gpu_pref_value(old: &str) -> String {
    let mut v: Vec<&str> = old
        .split(';')
        .filter(|x| !x.is_empty() && !x.starts_with("GpuPreference="))
        .collect();
    v.push("GpuPreference=2");
    v.join(";") + ";"
}

pub fn prefer_high_gpu(ctx: &Ctx, javaw: &Path) {
    let Some(d) = javaw.parent() else { return };
    let hkcu = winreg::RegKey::predef(winreg::enums::HKEY_CURRENT_USER);
    let Ok((key, _)) = hkcu.create_subkey(r"Software\Microsoft\DirectX\UserGpuPreferences") else {
        ctx.log("[Snow] No se pudo elegir la gráfica dedicada.");
        return;
    };
    for exe in ["java.exe", "javaw.exe"] {
        let f = d.join(exe);
        if !f.exists() {
            continue;
        }
        let name = f.display().to_string();
        let old: String = key.get_value(&name).unwrap_or_default();
        let new = gpu_pref_value(&old);
        if old != new {
            if let Err(e) = key.set_value(&name, &new) {
                ctx.log(format!("[Snow] No se pudo elegir la gráfica dedicada: {e}"));
            }
        }
    }
}

const PERF_JVM: [&str; 17] = [
    "-XX:+UnlockExperimentalVMOptions",
    "-XX:+UseG1GC",
    "-XX:+ParallelRefProcEnabled",
    "-XX:MaxGCPauseMillis=50",
    "-XX:+DisableExplicitGC",
    "-XX:G1NewSizePercent=30",
    "-XX:G1MaxNewSizePercent=40",
    "-XX:G1HeapRegionSize=16M",
    "-XX:G1ReservePercent=20",
    "-XX:G1HeapWastePercent=5",
    "-XX:G1MixedGCCountTarget=4",
    "-XX:InitiatingHeapOccupancyPercent=15",
    "-XX:G1MixedGCLiveThresholdPercent=90",
    "-XX:G1RSetUpdatingPauseTimePercent=5",
    "-XX:SurvivorRatio=32",
    "-XX:+PerfDisableSharedMem",
    "-XX:MaxTenuringThreshold=1",
];
const JVM_BASE: [&str; 9] = [
    "-XX:+IgnoreUnrecognizedVMOptions",
    "-XX:+UnlockExperimentalVMOptions",
    "-XX:+DisableExplicitGC",
    "-XX:+PerfDisableSharedMem",
    "-XX:+UseFastUnorderedTimeStamps",
    "-XX:ReservedCodeCacheSize=400M",
    "-XX:NonNMethodCodeHeapSize=12M",
    "-XX:ProfiledCodeHeapSize=194M",
    "-XX:NonProfiledCodeHeapSize=194M",
];
const GC_G1: [&str; 15] = [
    "-XX:+UseG1GC",
    "-XX:MaxGCPauseMillis=37",
    "-XX:+ParallelRefProcEnabled",
    "-XX:G1NewSizePercent=23",
    "-XX:G1MaxNewSizePercent=40",
    "-XX:G1ReservePercent=20",
    "-XX:G1HeapRegionSize=16M",
    "-XX:G1MixedGCCountTarget=3",
    "-XX:InitiatingHeapOccupancyPercent=20",
    "-XX:G1MixedGCLiveThresholdPercent=90",
    "-XX:G1RSetUpdatingPauseTimePercent=0",
    "-XX:SurvivorRatio=32",
    "-XX:MaxTenuringThreshold=1",
    "-XX:G1SATBBufferEnqueueingThresholdPercent=30",
    "-XX:G1ConcMarkStepDurationMillis=5.0",
];
const GC_ZGC: [&str; 1] = ["-XX:+UseZGC"];

pub fn gc_args(gc: Option<&str>, mc: &str) -> Vec<String> {
    let jv = super::java::java_major(mc);
    let mut out: Vec<String> = JVM_BASE.iter().map(|s| (*s).to_string()).collect();
    if jv >= 25 {
        out.push("-XX:+UseCompactObjectHeaders".into());
    }
    let gc_set: &[&str] = match gc {
        Some("aikar") => &PERF_JVM,
        Some("zgc") if jv >= 17 => &GC_ZGC,
        _ => &GC_G1,
    };
    out.extend(gc_set.iter().map(|s| (*s).to_string()));
    if gc == Some("zgc") && (21..=22).contains(&jv) {
        out.push("-XX:+ZGenerational".into());
    }
    out.dedup();
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn snow_engine_presets_and_jvm_flag() {
        assert_eq!(gpu_pref_value(""), "GpuPreference=2;");
        assert_eq!(gpu_pref_value("GpuPreference=1;AutoHDREnable=2097;"), "AutoHDREnable=2097;GpuPreference=2;");
        assert_eq!(engine_config(None)["blocks"], 48);
        assert_eq!(engine_config(Some("max"))["blocks"], 24);
        assert_eq!(engine_config(Some("off"))["on"], false);
        assert_eq!(engine_jvm_arg(Some("off")), None);
        assert_eq!(
            engine_jvm_arg(Some("balanced")).as_deref(),
            Some("-Dsnow.engine=1")
        );
    }

    #[test]
    fn version_checks_match_main_js() {
        assert!(at_least_119("1.19"));
        assert!(at_least_119("26.1"));
        assert!(!at_least_119("1.18.2"));
        assert!(at_least_1165("1.16.5"));
        assert!(!at_least_1165("1.16.4"));
    }

    #[test]
    fn gc_args_follow_java_version() {
        let has = |v: &[String], f: &str| v.iter().any(|x| x == f);
        let g1 = gc_args(None, "1.21.1");
        assert_eq!(g1[0], "-XX:+IgnoreUnrecognizedVMOptions");
        assert!(has(&g1, "-XX:+UseG1GC") && has(&g1, "-XX:ReservedCodeCacheSize=400M"));
        assert!(!has(&g1, "-XX:+UseCompactObjectHeaders"));
        assert!(has(&gc_args(None, "26.1"), "-XX:+UseCompactObjectHeaders"));
        assert!(has(&gc_args(Some("zgc"), "1.21.1"), "-XX:+ZGenerational"));
        assert!(!has(&gc_args(Some("zgc"), "26.1"), "-XX:+ZGenerational"));
        assert!(!has(&gc_args(Some("zgc"), "1.20.1"), "-XX:+ZGenerational"));
        assert!(has(
            &gc_args(Some("aikar"), "1.21.1"),
            "-XX:G1HeapWastePercent=5"
        ));
    }

    #[test]
    fn perf_options_balanced() {
        let dir = std::env::temp_dir().join(format!("snow-perf-{}", uuid::Uuid::new_v4().simple()));
        std::fs::create_dir_all(&dir).unwrap();
        std::fs::write(dir.join("options.txt"), "renderDistance:20\nmaxFps:120\n").unwrap();
        apply_perf_options(&dir, "1.21.1", "balanced").unwrap();
        let t = std::fs::read_to_string(dir.join("options.txt")).unwrap();
        assert!(
            t.contains("renderDistance:12")
                && t.contains("maxFps:260")
                && t.contains("simulationDistance:10"),
            "{t}"
        );
        let _ = std::fs::remove_dir_all(dir);
    }
}
