package cc.snow.cosmetics.mods;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.io.File;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public final class Tweaks {
    private Tweaks() {
    }

    private static final Map<String, Object> SAVED = new HashMap<>();
    private static final Map<String, SimpleOption<?>> OPTS = new HashMap<>();

    @SuppressWarnings("unchecked")
    private static <T> void hold(String key, SimpleOption<T> opt, boolean on, T value) {
        if (on) {
            if (!SAVED.containsKey(key)) {
                SAVED.put(key, opt.getValue());
                OPTS.put(key, opt);
            }
            if (!Objects.equals(opt.getValue(), value)) opt.setValue(value);
        } else if (SAVED.containsKey(key)) {
            opt.setValue((T) SAVED.remove(key));
            OPTS.remove(key);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void restoreAll(MinecraftClient c) {
        for (Map.Entry<String, Object> e : SAVED.entrySet()) ((SimpleOption) OPTS.get(e.getKey())).setValue(e.getValue());
        SAVED.clear();
        OPTS.clear();
        c.options.write();
    }

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(Tweaks::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(Tweaks::restoreAll);
        cc.snow.cosmetics.V.onGameMessage(Tweaks::autoGG);
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> ScreenEvents.afterRender(screen).register((sc, ctx, mx, my, delta) -> {
            if (O.on("snow-particles") && !(sc instanceof cc.snow.cosmetics.SnowMenuScreen)) snow(ctx, sc.width, sc.height);
        }));
    }

    private static void tick(MinecraftClient c) {
        hold("sneak", c.options.getSneakToggled(), O.on("toggle-sneak"), true);
        soundMixer(c);
        hold("clouds", c.options.getCloudRenderMode(), O.on("custom-sky") && !O.b("custom-sky", "Mostrar Nubes"), net.minecraft.client.option.CloudRenderMode.OFF);
        guiScale(c);
        chat(c);
        cinematic(c);
        if (c.player == null || c.world == null) return;
        weather(c);
        heartbeat(c);
        pendingGG(c);
        screenshotTick(c);
    }

    private static final String[] MIX = {"Pasos", "Bloques", "Mobs", "Mobs", "Ambiente", "Ambiente", "Música"};
    private static final SoundCategory[] MIX_CAT = {SoundCategory.PLAYERS, SoundCategory.BLOCKS, SoundCategory.HOSTILE, SoundCategory.NEUTRAL,
            SoundCategory.AMBIENT, SoundCategory.WEATHER, SoundCategory.MUSIC};

    private static void soundMixer(MinecraftClient c) {
        boolean on = O.on("sound-mixer");
        for (int i = 0; i < MIX.length; i++) {
            var opt = cc.snow.cosmetics.V.soundOption(MIX_CAT[i]);
            if (opt != null) hold("snd" + i, opt, on, O.n("sound-mixer", MIX[i], 100) / 100.0);
        }
    }

    private static void guiScale(MinecraftClient c) {
        String s = O.s("gui-scale", "Escala");
        int v = s.startsWith("Auto") ? 0 : Math.max(0, O.n("gui-scale", "Escala", 0));
        int before = c.options.getGuiScale().getValue();
        hold("gui", c.options.getGuiScale(), O.on("gui-scale"), v);
        if (c.options.getGuiScale().getValue() != before) c.onResolutionChanged();
    }

private static void chat(MinecraftClient c) {
        boolean on = O.on("chat-tweaks");
        hold("chatBg", c.options.getTextBackgroundOpacity(), on, Math.max(0, Math.min(100, O.n("chat-tweaks", "Opacidad del Fondo", 0))) / 100.0);
        hold("chatText", c.options.getChatOpacity(), on, Math.max(10, Math.min(100, O.n("chat-tweaks", "Opacidad del Texto", 100))) / 100.0);
        hold("chatWidth", c.options.getChatWidth(), on, Math.max(30, Math.min(100, O.n("chat-tweaks", "Ancho (%)", 100))) / 100.0);
        hold("chatScale", c.options.getChatScale(), on, Math.max(50, Math.min(150, O.n("chat-tweaks", "Tamaño", 100))) / 100.0 * 1.0);
    }

    private static boolean cineOn, cineHidHud;

    private static void cinematic(MinecraftClient c) {
        boolean on = O.on("cinematic-camera");
        if (on != cineOn) {
            c.options.smoothCameraEnabled = on;
            if (on && O.b("cinematic-camera", "Ocultar HUD al Activar") && !c.options.hudHidden) {
                c.options.hudHidden = true;
                cineHidHud = true;
            } else if (!on && cineHidHud) {
                c.options.hudHidden = false;
                cineHidHud = false;
            }
            cineOn = on;
        } else if (on) c.options.smoothCameraEnabled = true;
    }

    private static boolean weatherOn;

    private static void weather(MinecraftClient c) {
        var w = c.world;
        if (O.on("weather-changer")) {
            String t = O.s("weather-changer", "Clima");
            w.setRainGradient(t.startsWith("Despejado") ? 0f : 1f);
            w.setThunderGradient(t.startsWith("Tormenta") ? 1f : 0f);
            weatherOn = true;
        } else if (weatherOn) {
            w.setRainGradient(w.getLevelProperties().isRaining() ? 1f : 0f);
            w.setThunderGradient(w.getLevelProperties().isThundering() ? 1f : 0f);
            weatherOn = false;
        }
    }

public static void onAttack(PlayerEntity p, net.minecraft.entity.Entity e) {
        if (!(e instanceof LivingEntity)) return;
        boolean crit = p.getAttackCooldownProgress(0.5f) > 0.9f && p.fallDistance > 0f && !p.isOnGround() && !p.isClimbing()
                && !p.isTouchingWater() && !p.hasStatusEffect(StatusEffects.BLINDNESS) && !p.hasVehicle() && !p.isSprinting();
        if (crit) Stats.lastCritAt = System.currentTimeMillis();
        if (O.on("hit-sounds")) {
            String s = O.s("hit-sounds", "Sonido");
            Object snd = s.startsWith("Campana") ? SoundEvents.BLOCK_NOTE_BLOCK_BELL : s.startsWith("Pop") ? SoundEvents.ENTITY_ITEM_PICKUP
                    : s.startsWith("Cristal") ? SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME : s.startsWith("Moneda") ? SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP
                    : SoundEvents.ENTITY_ARROW_HIT_PLAYER;
            Features.play(snd, O.n("hit-sounds", "Tono", 100) / 100f, O.n("hit-sounds", "Volumen", 60) / 100f);
        }
        if (O.on("crit-particles")) {
            if (!crit && !O.b("crit-particles", "También en Golpes Normales")) return;
            String col = O.s("crit-particles", "Color");
            ParticleEffect pt = col.startsWith("Cian") ? cc.snow.cosmetics.V.dust(0f, 0.95f, 1f)
                    : col.startsWith("Rojo") ? cc.snow.cosmetics.V.dust(1f, 0.15f, 0.2f)
                    : col.startsWith("Dorado") ? cc.snow.cosmetics.V.dust(1f, 0.8f, 0.15f) : ParticleTypes.CRIT;
            var w = MinecraftClient.getInstance().world;
            var r = w.getRandom();
            int n = Math.max(1, O.n("crit-particles", "Cantidad", 4)) * (crit ? 4 : 2);
            for (int i = 0; i < n; i++)
                cc.snow.cosmetics.V.particle(w, pt, e.getX() + (r.nextDouble() - 0.5) * e.getWidth(), e.getY() + r.nextDouble() * e.getHeight(),
                        e.getZ() + (r.nextDouble() - 0.5) * e.getWidth(), (r.nextDouble() - 0.5) * 0.6, r.nextDouble() * 0.4, (r.nextDouble() - 0.5) * 0.6);
        }
    }

    private static final String[] END = {"won the game", "winner", "you won", "victory", "1st killer", "game over", "ganador", "ganaste",
            "has ganado", "victoria", "ha ganado", "fin de la partida", "partida terminada"};
    private static long ggAt, lastGG;

    private static void autoGG(Text msg) {
        if (!O.on("auto-gg")) return;
        String t = msg.getString().toLowerCase(Locale.ROOT);
        long now = System.currentTimeMillis();
        if (now - lastGG < 15000 || ggAt > 0) return;
        for (String k : END)
            if (t.contains(k)) {
                ggAt = now + Math.max(0, O.n("auto-gg", "Retraso (segundos)", 1)) * 1000L;
                return;
            }
    }

    private static void pendingGG(MinecraftClient c) {
        if (ggAt == 0 || System.currentTimeMillis() < ggAt) return;
        ggAt = 0;
        lastGG = System.currentTimeMillis();
        String m = O.s("auto-gg", "Mensaje");
        cc.snow.cosmetics.V.chat(m.isEmpty() ? "gg" : m);
    }

    private static long lastBeat;

    private static boolean lowHealth(MinecraftClient c) {
        return O.on("low-health-warning") && c.player != null && !c.player.isCreative() && !c.player.isSpectator() && c.player.isAlive()
                && c.player.getHealth() <= O.n("low-health-warning", "Umbral (corazones)", 4) * 2f;
    }

    private static void heartbeat(MinecraftClient c) {
        if (!lowHealth(c) || !O.b("low-health-warning", "Sonido de Latido")) return;
        long now = System.currentTimeMillis();
        if (now - lastBeat > 900) {
            lastBeat = now;
            Features.play(SoundEvents.BLOCK_NOTE_BLOCK_BASEDRUM, 0.55f, 0.9f);
        }
    }

    public static void vignette(DrawContext ctx, int W, int H) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (!lowHealth(c) || !O.b("low-health-warning", "Viñeta Roja")) return;
        float pulse = 0.65f + 0.35f * (float) Math.sin(System.currentTimeMillis() / 140.0);
        int max = Math.round(O.n("low-health-warning", "Intensidad", 60) / 100f * 150 * pulse);
        int steps = 14, band = Math.max(2, Math.min(W, H) / 40);
        for (int i = 0; i < steps; i++) {
            int a = max * (steps - i) / steps / 3, o = i * band;
            int col = (a << 24) | 0xC00010;
            ctx.fill(o, o, W - o, o + band, col);
            ctx.fill(o, H - o - band, W - o, H - o, col);
            ctx.fill(o, o + band, o + band, H - o - band, col);
            ctx.fill(W - o - band, o + band, W - o, H - o - band, col);
        }
    }

    private static final float[][] FLAKES = new float[300][4];
    private static long lastSnow;

    static {
        java.util.Random r = new java.util.Random(11);
        for (float[] f : FLAKES) {
            f[0] = r.nextFloat();
            f[1] = r.nextFloat();
            f[2] = 0.4f + r.nextFloat() * 0.6f;
            f[3] = r.nextFloat() * 6.28f;
        }
    }

    public static void snow(DrawContext ctx, int W, int H) {
        long now = System.currentTimeMillis();
        float dt = lastSnow == 0 ? 0 : Math.min(0.1f, (now - lastSnow) / 1000f);
        lastSnow = now;
        int n = Math.max(10, Math.min(300, O.n("snow-particles", "Cantidad", 80)));
        float speed = O.n("snow-particles", "Velocidad", 100) / 100f;
        for (int i = 0; i < n; i++) {
            float[] f = FLAKES[i];
            f[1] += dt * 0.08f * f[2] * speed;
            f[3] += dt * 1.5f;
            if (f[1] > 1.02f) f[1] = -0.02f;
            int x = (int) ((f[0] + Math.sin(f[3]) * 0.01f) * W), y = (int) (f[1] * H), s = f[2] > 0.8f ? 2 : 1;
            ctx.fill(x, y, x + s, y + s, ((int) (120 + 135 * f[2]) << 24) | 0xFFFFFF);
        }
    }

    public static boolean snowInHud() {
        return O.on("snow-particles") && !O.b("snow-particles", "Solo en el Menú");
    }

    private static long shotAt;
    private static int shotTicks = -1;
    private static boolean shotHidHud;

    public static boolean onScreenshotKey() {
        if (!O.on("screenshot-tool")) return false;
        MinecraftClient c = MinecraftClient.getInstance();
        shotAt = System.currentTimeMillis();
        if (O.b("screenshot-tool", "Ocultar HUD al Capturar") && !c.options.hudHidden) {
            c.options.hudHidden = true;
            shotHidHud = true;
            shotTicks = 1;
            return true;
        }
        afterShot(c);
        return false;
    }

    private static void screenshotTick(MinecraftClient c) {
        if (shotTicks < 0 || shotTicks-- > 0) return;
        ScreenshotRecorder.saveScreenshot(c.runDirectory, c.getFramebuffer(), m -> c.execute(() -> c.inGameHud.getChatHud().addMessage(m)));
        if (shotHidHud) c.options.hudHidden = false;
        shotHidHud = false;
        afterShot(c);
    }

    private static void afterShot(MinecraftClient c) {
        if (O.b("screenshot-tool", "Sonido de Captura")) Features.play(SoundEvents.BLOCK_NOTE_BLOCK_HAT, 2.0f, 0.8f);
        if (!O.b("screenshot-tool", "Copiar al Portapapeles") || !System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) return;
        File dir = new File(c.runDirectory, "screenshots");
        long since = shotAt - 1000;
        Thread t = new Thread(() -> {
            for (int i = 0; i < 30; i++) {
                File newest = null;
                File[] fs = dir.listFiles((d, n) -> n.toLowerCase(Locale.ROOT).endsWith(".png"));
                if (fs != null) for (File f : fs) if (f.lastModified() >= since && (newest == null || f.lastModified() > newest.lastModified())) newest = f;
                if (newest != null && newest.length() > 0) {
                    try {
                        Thread.sleep(150);
                        String path = newest.getAbsolutePath().replace("'", "''");
                        new ProcessBuilder("powershell", "-NoProfile", "-STA", "-Command",
                                "Add-Type -AssemblyName System.Windows.Forms,System.Drawing; $i=[System.Drawing.Image]::FromFile('" + path + "'); [System.Windows.Forms.Clipboard]::SetImage($i); $i.Dispose()")
                                .redirectErrorStream(true).start().waitFor();
                        c.execute(() -> c.inGameHud.getChatHud().addMessage(Text.literal("§b[Snow] §fCaptura copiada al portapapeles.")));
                    } catch (Exception ignored) {
                    }
                    return;
                }
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }, "snow-screenshot-copy");
        t.setDaemon(true);
        t.start();
    }
}
