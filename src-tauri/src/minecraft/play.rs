use std::path::{Path, PathBuf};
use std::process::Stdio;
use std::sync::Mutex;
use std::time::{Duration, Instant};

use anyhow::{anyhow, bail, Result};
use serde_json::{json, Value};
use tokio::io::{AsyncBufReadExt, AsyncRead, BufReader};
use tokio::sync::{mpsc, oneshot};

use crate::app::{Ctx, Shared};
use crate::commands::{now_ms, s};
use crate::minecraft::{java, launch, loaders, prep};
use crate::{anticheat, auth, cosmetics, menupack, remote, snow, themepack};

#[derive(Clone)]
struct RunInfo {
    ver: String,
    loader: String,
    preparing: bool,
}

#[derive(Default)]
pub struct Game {
    run: Mutex<Option<RunInfo>>,
    running: Mutex<Option<GameProc>>,
}

struct GameProc {
    start: i64,
    kill: Option<oneshot::Sender<()>>,
}

impl Game {
    pub fn state(&self) -> Value {
        let run = self.run.lock().ok().and_then(|r| r.clone());
        let Some(r) = run else {
            return json!({ "running": false });
        };
        let (running, start) = self
            .running
            .lock()
            .ok()
            .and_then(|g| g.as_ref().map(|p| p.start))
            .map(|st| (true, st))
            .unwrap_or((false, 0));
        let mut v = json!({ "running": running, "start": start, "ver": r.ver, "loader": r.loader });
        if r.preparing {
            v["preparing"] = json!(true);
        }
        v
    }

    pub fn is_running(&self) -> bool {
        self.running.lock().map(|g| g.is_some()).unwrap_or(false)
    }

    pub fn playing_version(&self) -> Option<String> {
        self.run
            .lock()
            .ok()?
            .as_ref()
            .filter(|r| !r.preparing)
            .map(|r| r.ver.clone())
    }

    fn set_run(&self, r: Option<RunInfo>) {
        if let Ok(mut g) = self.run.lock() {
            *g = r;
        }
    }

    pub fn stop(&self) {
        if let Ok(mut g) = self.running.lock() {
            if let Some(p) = g.as_mut() {
                if let Some(k) = p.kill.take() {
                    let _ = k.send(());
                }
            }
        }
    }
}

pub async fn push_cosmetics(ctx: Shared, st: Value) {
    if !snow::on(&ctx) || st.is_null() {
        return;
    }
    let cape = st["equipped"]["cape"].as_str().unwrap_or("").to_string();
    let custom = st["custom"]
        .as_array()
        .into_iter()
        .flatten()
        .find(|c| !cape.is_empty() && c["id"].as_str() == Some(cape.as_str()))
        .cloned();
    let mut look =
        json!({ "enabled": st["enabled"], "equipped": st["equipped"], "petPose": st["petPose"] });
    if let Some(c) = custom {
        look["customCape"] = c["b64"].clone();
    }
    if let Err(e) = ctx
        .snow
        .rpc(
            &ctx,
            &ctx.auth,
            "snow_equip",
            json!({ "p_look": look }),
            true,
        )
        .await
    {
        ctx.log(format!(
            "[Snow Cosmetics] No se pudieron compartir tus cosméticos: {e}"
        ));
    }
}

fn cos_file(ctx: &Ctx) -> PathBuf {
    ctx.ud_file("cosmetics.json")
}

async fn prepare_instance(ctx: &Ctx, dir: &Path, mc: &str, loader: &str, root: &Path) {
    let mods_d = dir.join("mods");
    let fabric = loader == "fabric";
    prep::remove_fake_fps_addon(ctx, &mods_d);
    if fabric {
        if let Err(e) = prep::ensure_menu_anim_addon(ctx, &mods_d, mc).await {
            ctx.log(format!("[Snow Menu Animations] {e}"));
        }
    }
    prep::retire_fps_mods(ctx, &mods_d);
    if loader != "vanilla" && ctx.set_str("autoupd").as_deref() == Some("on") {
        match crate::mods::update(ctx, &mods_d, mc, loader).await {
            Ok(0) => ctx.log("[Snow] Mods al día"),
            Ok(n) => ctx.log(format!(
                "[Snow] {n} mod{} actualizado{}",
                if n > 1 { "s" } else { "" },
                if n > 1 { "s" } else { "" }
            )),
            Err(e) => ctx.log(format!("[Snow] No se pudieron actualizar los mods: {e}")),
        }
    }
    let ultra = ctx.set_str("ultraFps").as_deref() != Some("off");
    let opt = fabric && prep::is_optimized(dir);
    if fabric && (ctx.set_on("fpsBoost") || ultra || opt) && prep::at_least_1165(mc) {
        if let Err(e) = prep::ensure_fps_boost(ctx, &mods_d, mc, opt).await {
            ctx.log(format!(
                "[Snow FPS Boost] No se pudo completar el perfil: {e}"
            ));
        }
        if let Err(e) = prep::tune_dynamic_fps(ctx, dir) {
            ctx.log(format!(
                "[Snow FPS Boost] No se pudo ajustar Dynamic FPS: {e}"
            ));
        }
    }
    let mode = if ultra {
        "ultra".to_string()
    } else if opt {
        "max".to_string()
    } else {
        ctx.set_str("perfMode")
            .filter(|s| !s.is_empty())
            .unwrap_or_else(|| "balanced".into())
    };
    if let Err(e) = prep::apply_perf_options(dir, mc, &mode) {
        ctx.log(format!(
            "[Snow Rendimiento] No se pudieron ajustar las opciones de video: {e}"
        ));
    }
    let ui = fabric && cosmetics::group_for(mc).is_some();
    let menu_on = ctx.set_str("menuTheme").as_deref() != Some("off");
    if let Err(e) = menupack::install(dir, mc, menu_on, root, ui, &ctx.asset("menupack")) {
        ctx.log(format!("[Snow] No se pudo aplicar el tema del menú: {e}"));
    }
    if let Err(e) = prep::install_loading_video(ctx, dir) {
        ctx.log(format!("[Snow] No se pudo poner el vídeo de carga: {e}"));
    }
    if let Err(e) = prep::write_perf_config(ctx, dir) {
        ctx.log(format!(
            "[Snow Rendimiento] No se pudo guardar la optimización: {e}"
        ));
    }
    if let Err(e) = prep::write_ranks(ctx, dir) {
        ctx.log(format!("[Snow] No se pudieron escribir los rangos: {e}"));
    }
    let cs = cosmetics::read(&cos_file(ctx), json!({}));
    let key = ctx.snow.key(ctx, &ctx.auth).await;
    if let Err(e) = cosmetics::install(dir, &cs, &ctx.cfg.supabase_url, &key, &ctx.cfg.supabase_key)
    {
        ctx.log(format!("[Snow] No se pudieron aplicar los cosméticos: {e}"));
    }
    let cape_mod_on = ctx.set_str("capeMod").as_deref() != Some("off");
    let mut in_game = false;
    if fabric && cape_mod_on {
        match cosmetics::install_mod(&mods_d, mc, &ctx.asset("snowcosmetics")) {
            Ok(r) => {
                ctx.log(format!("[Snow Cosmetics] {}", r.msg));
                if r.ok {
                    in_game = true;
                    prep::ensure_fabric_api(ctx, &mods_d, mc, "Snow Cosmetics").await;
                    prep::ensure_wavey_capes(ctx, dir, &mods_d, mc).await;
                }
            }
            Err(e) => ctx.log(format!(
                "[Snow Cosmetics] No se pudo instalar el mod de cosméticos: {e}"
            )),
        }
    } else if fabric {
        cosmetics::remove_mod(&mods_d);
    }
    if fabric && cape_mod_on && !in_game {
        match cosmetics::install_cape_mod(&mods_d, mc, &ctx.asset("snowcape")) {
            Ok(r) => {
                ctx.log(format!("[Snow] {}", r.msg));
                if r.ok {
                    prep::ensure_fabric_api(ctx, &mods_d, mc, "Snow").await;
                }
            }
            Err(e) => ctx.log(format!("[Snow] No se pudo instalar el mod de capas: {e}")),
        }
    }
    if fabric {
        prep::ensure_declared_deps(ctx, &mods_d, mc).await;
    }
}

const FT: [(&str, &str); 6] = [
    ("assets", "Descargando recursos"),
    ("assets-copy", "Copiando recursos"),
    ("natives", "Preparando librerías nativas"),
    ("classes", "Descargando librerías"),
    ("classes-custom", "Descargando librerías del loader"),
    ("classes-maven-custom", "Descargando librerías del loader"),
];

struct FileProgress<'a> {
    ctx: &'a Ctx,
    seen: Mutex<(Vec<String>, Instant)>,
}

impl FileProgress<'_> {
    fn on(&self, kind: &str, task: usize, total: usize) {
        let Ok(mut g) = self.seen.lock() else { return };
        if !g.0.iter().any(|k| k == kind) {
            g.0.push(kind.to_string());
        }
        let k = g.0.iter().position(|x| x == kind).unwrap_or(0) as i32;
        let f = if total > 0 {
            (task as f64 / total as f64).min(1.0)
        } else {
            0.0
        };
        let frac = 1.0 - 0.55f64.powi(k) * (1.0 - 0.45 * f);
        let label = FT
            .iter()
            .find(|(t, _)| *t == kind)
            .map(|(_, l)| (*l).to_string())
            .unwrap_or_else(|| format!("Descargando {kind}"));
        let msg = if total > 0 {
            format!("{label} · {task}/{total}…")
        } else {
            format!("{label}…")
        };
        self.ctx.lp_set_raw(36.0 + 60.0 * frac, msg);
        if g.1.elapsed() > Duration::from_millis(80) || task == total {
            g.1 = Instant::now();
            self.ctx.lp_flush();
        }
    }
}

pub async fn play(ctx: Shared, a: Value) -> Result<Value> {
    let started = Instant::now();
    if let Some(pu) = remote::pending_update(&ctx) {
        bail!(
            "Hay una actualización nueva ({}). Descárgala para poder jugar.",
            pu["version"].as_str().unwrap_or("")
        );
    }
    if ctx.game.is_running() {
        bail!("Minecraft ya está en ejecución");
    }
    if ctx
        .game
        .run
        .lock()
        .map(|r| r.as_ref().is_some_and(|r| r.preparing))
        .unwrap_or(false)
    {
        bail!("Minecraft ya se está preparando");
    }
    ctx.lp_reset();
    let user_jvm: Vec<String> = s(&a, "jvm")
        .split_whitespace()
        .map(str::to_string)
        .collect();
    if let Some(bad) = anticheat::check_jvm(&user_jvm) {
        bail!(bad);
    }
    let mc = s(&a, "version");
    if mc.is_empty()
        || !mc
            .chars()
            .all(|c| c.is_ascii_alphanumeric() || matches!(c, '.' | '-' | '_'))
    {
        bail!("Versión no válida");
    }
    let loader = Some(s(&a, "loader"))
        .filter(|l| !l.is_empty())
        .unwrap_or_else(|| "fabric".into());
    ctx.game.set_run(Some(RunInfo {
        ver: mc.clone(),
        loader: loader.clone(),
        preparing: true,
    }));
    ctx.send("game:state", ctx.game.state());
    let result = play_inner(&ctx, &a, &mc, &loader, user_jvm).await;
    ctx.log(format!(
        "[Snow Tiempos] Total en el launcher: {:.1} s",
        started.elapsed().as_secs_f64()
    ));
    if result.is_err() && !ctx.game.is_running() {
        ctx.game.set_run(None);
        ctx.send("game:state", json!({ "running": false }));
    }
    result
}

fn play_inner<'a>(
    ctx: &'a Shared,
    a: &'a Value,
    mc: &'a str,
    loader: &'a str,
    user_jvm: Vec<String>,
) -> futures_util::future::BoxFuture<'a, Result<Value>> {
    Box::pin(async move {
        let root = ctx.root(a);
        let dir = ctx.inst_dir(&json!({ "root": a.get("root").cloned().unwrap_or(Value::Null), "ver": mc, "loader": loader }));
        std::fs::create_dir_all(dir.join("mods"))?;
        let t0 = Instant::now();
        let lap = |n: &str| {
            ctx.log(format!(
                "[Snow Tiempos] {n}: {:.1} s desde que pulsaste Jugar",
                t0.elapsed().as_secs_f64()
            ))
        };
        let auth_fut = ctx.auth.session(ctx);
        tokio::pin!(auth_fut);
        let mut auth_res: Option<Result<Option<auth::McSession>>> = None;

        ctx.lp_to(4.0, Some("Comprobando Java y preparando mods…"));
        let custom_java = s(a, "java");
        let java_f = async {
            let j = java::ensure_java(ctx, &root, mc, &custom_java).await?;
            ctx.lp_done("java", 12.0, Some("Java listo"));
            anyhow::Ok(j)
        };
        let fabric_f = async {
            if loader == "fabric" {
                loaders::ensure_fabric(ctx, &root, mc).await.map(Some)
            } else {
                Ok(None)
            }
        };
        let prep_f = async {
            prepare_instance(ctx, &dir, mc, loader, &root).await;
            lap("Mods y ajustes listos");
            ctx.lp_done("mods", 14.0, Some("Mods y ajustes listos"));
        };
        let joined = async { tokio::join!(java_f, fabric_f, prep_f) };
        tokio::pin!(joined);
        let (javaw, fabric_id) = loop {
            tokio::select! {
                r = &mut auth_fut, if auth_res.is_none() => { auth_res = Some(r); }
                (j, f, ()) = &mut joined => break (j?, f?),
            }
        };
        lap("Java y Fabric listos");
        prep::prefer_high_gpu(ctx, &javaw);
        {
            let mods_d = dir.join("mods");
            let cache = remote::cached(ctx);
            let hits = anticheat::scan(&mods_d, cache.as_ref());
            if !hits.is_empty() {
                let q = anticheat::quarantine(&mods_d, &hits)?;
                for h in &hits {
                    ctx.log(format!(
                        "[Snow Anticheat] {}: {}. Movido a {q}",
                        h["file"].as_str().unwrap_or(""),
                        h["reason"].as_str().unwrap_or("")
                    ));
                }
                ctx.send("anticheat", json!({ "hits": hits, "dir": q }));
                let n = hits.len();
                ctx.notify(&format!(
                    "Snow Anticheat apartó {n} mod{} prohibido{}",
                    if n > 1 { "s" } else { "" },
                    if n > 1 { "s" } else { "" }
                ));
            }
        }
        let custom = match loader {
            "fabric" => fabric_id,
            "forge" => Some(loaders::ensure_forge(ctx, &root, mc, &javaw).await?),
            _ => None,
        };
        ctx.lp_to(32.0, Some("Validando tu cuenta…"));
        let session = match auth_res {
            Some(r) => r,
            None => auth_fut.await,
        }
        .map_err(|e| anyhow!("No se pudo validar tu cuenta de Microsoft: {e}"))?;
        lap("Cuenta validada");
        ctx.lp_done(
            "cuenta",
            4.0,
            Some(&format!("Comprobando archivos de Minecraft {mc}…")),
        );
        let logged = session.is_some();
        if logged {
            let c = ctx.clone();
            let st = cosmetics::read(&cos_file(&c), json!({}));
            tokio::spawn(push_cosmetics(c, st));
        }
        let session = session.unwrap_or_else(|| auth::offline("Jugador"));

        let mut ram_mb = a["ram"]
            .as_f64()
            .or_else(|| s(a, "ram").parse().ok())
            .filter(|r| *r > 0.0)
            .unwrap_or(4096.0) as u64;
        let free_mb = crate::commands::free_ram_mb();
        if ram_mb as f64 > free_mb as f64 * 0.6 && free_mb > 2048 {
            ram_mb = 2048.max((free_mb as f64 * 0.6).floor() as u64);
        }
        let ram = format!("{ram_mb}M");
        let perf_on = ctx.set_str("ultraFps").as_deref() != Some("off")
            || ctx.set_str("perfMode").as_deref() != Some("off");
        let has_gc = user_jvm
            .iter()
            .any(|x| regex::Regex::new(r"^-XX:\+Use\w*GC$").is_ok_and(|r| r.is_match(x)));
        let mut custom_args = if perf_on && !has_gc {
            let mut v = prep::gc_args(ctx.set_str("gc").as_deref(), mc);
            v.extend(user_jvm);
            v
        } else {
            user_jvm
        };
        if let Some(arg) = prep::engine_jvm_arg(ctx.set_str("snowEngine").as_deref()) {
            custom_args.insert(0, arg);
        }
        if ctx.set_str("debug").as_deref() == Some("on") {
            if loader == "fabric" {
                custom_args.insert(0, "-Dfabric.log.level=debug".into());
            }
            custom_args.insert(0, "-Dsnow.perflog=true".into());
            ctx.log(format!(
                "[Snow Depuración] Minecraft {mc} ({loader}) · RAM {ram} · {} MB libres · instancia {}",
                free_mb,
                dir.display()
            ));
        }
        let mem_min = if perf_on && free_mb > ram_mb + 1500 {
            ram.clone()
        } else {
            "1024M".into()
        };
        let (w, h) = (s(a, "w"), s(a, "h"));
        let window = (!w.is_empty() && !h.is_empty() && w != "0" && h != "0").then(|| (w, h));
        let join = {
            let j = s(a, "join");
            regex::Regex::new(r"^([^:\s]+)(?::(\d{1,5}))?$")
                .ok()
                .and_then(|re| {
                    re.captures(j.trim()).map(|c| {
                        (
                            c[1].to_string(),
                            c.get(2)
                                .map(|p| p.as_str().to_string())
                                .unwrap_or_else(|| "25565".into()),
                        )
                    })
                })
        };
        if let Some((host, port)) = &join {
            let shown = if s(a, "join").contains(':') {
                format!("{host}:{port}")
            } else {
                host.clone()
            };
            ctx.log(format!("[Snow] Entrando automáticamente a {shown}"));
        }
        let opts = launch::Opts {
            root: root.clone(),
            mc: mc.to_string(),
            custom: custom.clone(),
            game_dir: dir.clone(),
            mem_max: ram,
            mem_min,
            custom_args,
            window,
            join,
            auth: launch::Auth {
                access_token: session.token.clone(),
                client_token: uuid::Uuid::new_v4().to_string(),
                uuid: session.uuid.clone(),
                name: session.name.clone(),
                xuid: session.xuid.clone(),
                user_type: if logged {
                    "msa".into()
                } else {
                    "mojang".into()
                },
                demo: session.demo,
            },
            forge: loader == "forge",
        };
        lap("Entregando a Minecraft (comprobación de archivos del juego)");
        let fp = FileProgress {
            ctx,
            seen: Mutex::new((Vec::new(), Instant::now())),
        };
        let prepared = launch::prepare(ctx, &opts, &|k, t, n| fp.on(k, t, n)).await?;
        let theme_on = ctx.set_str("theme").as_deref() != Some("off");
        match themepack::install(&dir, mc, theme_on, &root, custom.as_deref()) {
            Ok(0) => {}
            Ok(n) => ctx.log(format!(
                "[Snow] Tema Snow generado para {mc} ({n} texturas)"
            )),
            Err(e) => ctx.log(format!("[Snow] No se pudo aplicar el tema Snow: {e}")),
        }
        ctx.log(format!("[Snow Lanzador] Java: {}", javaw.display()));
        ctx.log(format!(
            "[Snow Lanzador] Argumentos: {}",
            launch::redacted(&prepared.args, &session.token)
        ));
        spawn_game(
            ctx.clone(),
            &javaw,
            prepared,
            dir.clone(),
            mc.to_string(),
            loader.to_string(),
            s(a, "perf") == "save",
        )?;
        lap("Proceso de Minecraft iniciado");
        ctx.lp_done("archivos", 0.0, None);
        ctx.lp_done("juego", 100.0, Some(&format!("¡Minecraft {mc} iniciado!")));
        Ok(json!(true))
    })
}

fn spawn_game(
    ctx: Shared,
    javaw: &Path,
    p: launch::Prepared,
    dir: PathBuf,
    mc: String,
    loader: String,
    power_save: bool,
) -> Result<()> {
    let mut cmd = tokio::process::Command::new(javaw);
    cmd.env("SHIM_MCCOMPAT", "0x800000001");
    cmd.args(&p.args)
        .current_dir(&p.cwd)
        .stdin(Stdio::null())
        .stdout(Stdio::piped())
        .stderr(Stdio::piped());
    const DETACHED: u32 = 0x0000_0008 | 0x0000_0200;
    const BREAKAWAY: u32 = 0x0100_0000;
    const ABOVE_NORMAL: u32 = 0x0000_8000;
    const BELOW_NORMAL: u32 = 0x0000_4000;
    let prio = if power_save {
        BELOW_NORMAL
    } else {
        ABOVE_NORMAL
    };
    cmd.creation_flags(DETACHED | BREAKAWAY | prio);
    let mut child = match cmd.spawn() {
        Ok(c) => c,
        Err(_) => {
            cmd.creation_flags(DETACHED | prio);
            cmd.spawn()
                .map_err(|e| anyhow!("No se pudo iniciar Minecraft (revisa la consola): {e}"))?
        }
    };
    let (kill_tx, kill_rx) = oneshot::channel();
    if let Ok(mut g) = ctx.game.running.lock() {
        *g = Some(GameProc {
            start: now_ms(),
            kill: Some(kill_tx),
        });
    }
    crate::discord::game_start(&mc, &loader);
    ctx.game.set_run(Some(RunInfo {
        ver: mc,
        loader,
        preparing: false,
    }));
    ctx.send("game:state", ctx.game.state());

    let (tx, mut rx) = mpsc::unbounded_channel::<String>();
    pump(child.stdout.take(), tx.clone());
    pump(child.stderr.take(), tx);
    let c_log = ctx.clone();
    tokio::spawn(async move {
        let mut buf: Vec<String> = Vec::new();
        let mut tick = tokio::time::interval(Duration::from_millis(100));
        loop {
            tokio::select! {
                line = rx.recv() => match line {
                    Some(l) => { crate::discord::game_line(&l); buf.push(l) }
                    None => { if !buf.is_empty() { c_log.log(buf.join("\n")); } break; }
                },
                _ = tick.tick() => if !buf.is_empty() { c_log.log(std::mem::take(&mut buf).join("\n")); },
            }
        }
    });

    let c_stats = ctx.clone();
    let stats = tokio::spawn(async move {
        let mut cpu = CpuMeter::default();
        let mut tick = tokio::time::interval(Duration::from_secs(2));
        loop {
            tick.tick().await;
            let total = crate::commands::total_ram_mb();
            let used = total.saturating_sub(crate::commands::free_ram_mb());
            c_stats.send("game:stats", json!({ "cpu": cpu.sample(), "ram": used }));
        }
    });

    tokio::spawn(async move {
        let code = tokio::select! {
            r = child.wait() => r.ok().and_then(|s| s.code()),
            _ = kill_rx => { let _ = child.start_kill(); child.wait().await.ok().and_then(|s| s.code()) }
        };
        stats.abort();
        crate::discord::game_end();
        if let Ok(mut g) = ctx.game.running.lock() {
            *g = None;
        }
        ctx.game.set_run(None);
        ctx.send("game:state", json!({ "running": false }));
        if let Some(c) = code.filter(|c| *c != 0) {
            ctx.log(format!(
                "[Snow Lanzador] Minecraft se cerró con el código {c}."
            ));
        }
        let _ = cosmetics::sync_from_instance(&dir, &cos_file(&ctx));
    });
    Ok(())
}

fn pump<R: AsyncRead + Unpin + Send + 'static>(r: Option<R>, tx: mpsc::UnboundedSender<String>) {
    let Some(r) = r else { return };
    tokio::spawn(async move {
        let mut br = BufReader::new(r);
        let mut line = Vec::new();
        while br.read_until(b'\n', &mut line).await.unwrap_or(0) > 0 {
            let s = String::from_utf8_lossy(&line)
                .trim_end_matches(['\r', '\n'])
                .to_string();
            line.clear();
            if tx.send(s).is_err() {
                break;
            }
        }
    });
}

#[derive(Default)]
struct CpuMeter {
    last: Option<(u64, u64)>,
}

impl CpuMeter {
    fn sample(&mut self) -> f64 {
        use windows::Win32::Foundation::FILETIME;
        use windows::Win32::System::Threading::GetSystemTimes;
        let (mut idle, mut kernel, mut user) = (
            FILETIME::default(),
            FILETIME::default(),
            FILETIME::default(),
        );
        if unsafe { GetSystemTimes(Some(&mut idle), Some(&mut kernel), Some(&mut user)) }.is_err() {
            return 0.0;
        }
        let ft = |f: FILETIME| ((f.dwHighDateTime as u64) << 32) | f.dwLowDateTime as u64;
        let (i, t) = (ft(idle), ft(kernel) + ft(user));
        let out = match self.last {
            Some((li, lt)) if t > lt => (1.0 - (i - li) as f64 / (t - lt) as f64) * 100.0,
            _ => 0.0,
        };
        self.last = Some((i, t));
        (out.clamp(0.0, 100.0) * 10.0).round() / 10.0
    }
}
