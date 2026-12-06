package cc.snow.menuanim;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * "Ahora suena" para el menu de titulo (solo Windows): un DISCO DE VINILO que gira con la portada de la cancion en el centro,
 * el nombre debajo y los botones anterior / pausa / siguiente / repetir / volumen -  +. Gira solo mientras suena.
 * Usa un ayudante de PowerShell (snow-media.ps1) que habla con la sesion de medios de Windows. Todo es local.
 * SnowScreens lo llama por reflexion: si falta este archivo, el menu funciona igual sin el cuadro.
 */
public final class MediaWidget {
    private static final boolean WIN = System.getProperty("os.name", "").toLowerCase().contains("win");
    private static final int S = 256;

    private static volatile Path dir;
    private static volatile boolean ok, hasThumb;
    private static volatile String title = "", artist = "", status = "", repeat = "";
    private static volatile int thumbVer = -1;
    private static boolean started;
    private static Process proc;
    private static long lastStart;

    private static int loadedVer = -2, discN;
    private static Identifier disc;
    private static float angle;
    private static long lastNs;

    private MediaWidget() {
    }

    // ---------------- hilo de fondo ----------------
    private static void ensure() {
        if (started) return;
        started = true;
        Thread t = new Thread(MediaWidget::loop, "snow-media");
        t.setDaemon(true);
        t.start();
    }

    private static void loop() {
        try {
            dir = Files.createTempDirectory("snowmedia");
            try (InputStream in = MediaWidget.class.getResourceAsStream("/assets/snow_menu_anim/snow-media.ps1")) {
                if (in == null) return;
                Files.copy(in, dir.resolve("snow-media.ps1"), StandardCopyOption.REPLACE_EXISTING);
            }
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                if (proc != null) proc.destroyForcibly();
            }));
        } catch (Throwable e) {
            return;
        }
        while (true) {
            try {
                if ((proc == null || !proc.isAlive()) && System.currentTimeMillis() - lastStart > 5000) {
                    lastStart = System.currentTimeMillis();
                    proc = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass",
                            "-WindowStyle", "Hidden", "-File", dir.resolve("snow-media.ps1").toString(), "-Dir", dir.toString())
                            .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
                }
                readState();
                Thread.sleep(500);
            } catch (InterruptedException e) {
                return;
            } catch (Throwable ignored) {
            }
        }
    }

    private static String str(JsonObject o, String k) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : "";
    }

    private static void readState() throws Exception {
        Path f = dir.resolve("state.json");
        if (!Files.exists(f)) return;
        String raw = Files.readString(f, StandardCharsets.UTF_8);
        if (raw.startsWith("\uFEFF")) raw = raw.substring(1);
        JsonObject o = JsonParser.parseString(raw).getAsJsonObject();
        boolean good = o.has("ok") && o.get("ok").getAsBoolean();
        if (good) {
            title = str(o, "title");
            artist = str(o, "artist");
            status = str(o, "status");
            repeat = str(o, "repeat");
            hasThumb = o.has("hasThumb") && o.get("hasThumb").getAsBoolean();
            thumbVer = o.has("thumb") ? o.get("thumb").getAsInt() : 0;
        }
        ok = good;
    }

    private static void send(String cmd) {
        try {
            if (dir != null) Files.writeString(dir.resolve("cmd.txt"), cmd, StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
        }
    }

    // ---------------- disco ----------------
    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private static int abgr(int a, int r, int g, int b) {
        return (a << 24) | (b << 16) | (g << 8) | r;
    }

    private static float hash(int x, int y) {
        float n = (float) Math.sin(x * 12.9898 + y * 78.233) * 43758.5453f;
        return n - (float) Math.floor(n);
    }

    /** Compone el vinilo: halo cian, surcos, destello, y la portada recortada en circulo como etiqueta. cov puede ser null. */
    private static NativeImage buildDisc(NativeImage cov) {
        NativeImage img = new NativeImage(NativeImage.Format.RGBA, S, S, true);
        float R = 96f, label = R * 0.5f, hole = 5f, mid = S / 2f;
        for (int y = 0; y < S; y++) {
            for (int x = 0; x < S; x++) {
                float dx = x + .5f - mid, dy = y + .5f - mid;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                float cd = clamp01(R - d + .5f);
                float ha = d > R ? (d < R + 16f ? 0.30f * (float) Math.pow(1f - (d - R) / 16f, 2) : 0f) : 0.30f;
                float r, g, b;
                if (d <= R + 1) {
                    if (d < hole) {
                        r = 8; g = 10; b = 16;
                    } else if (d < label) {
                        if (d > label - 2f) {
                            r = 18; g = 18; b = 24;
                        } else if (cov != null) {
                            int sx = Math.min(cov.getWidth() - 1, (int) ((dx / label * .5f + .5f) * cov.getWidth()));
                            int sy = Math.min(cov.getHeight() - 1, (int) ((dy / label * .5f + .5f) * cov.getHeight()));
                            int c = cov.getColor(Math.max(0, sx), Math.max(0, sy));
                            r = c & 255; g = (c >> 8) & 255; b = (c >> 16) & 255;
                            float sh = 1f - .25f * clamp01((d - (label - 10f)) / 8f);
                            r *= sh; g *= sh; b *= sh;
                        } else {
                            float u = clamp01(dy / label * .5f + .5f);
                            r = 0 + 79 * u; g = 242 - 70 * u; b = 254;
                        }
                    } else {
                        float a = (float) Math.atan2(dy, dx);
                        float s = (float) Math.max(0, Math.cos(2 * (a - .9f)));
                        s = (float) Math.pow(s, 10) * 70f;
                        float v = 22f + 5f * (float) Math.sin(d * 1.4f) + 4f * hash((int) (d * 2), 3) + s;
                        if (d > R - 3f) v += 16f;
                        r = v; g = v; b = v + 5f;
                    }
                } else {
                    r = g = b = 0;
                }
                float hr = 0, hg = 242, hb = 254;
                float outA = cd + ha * (1f - cd);
                if (outA <= 0.001f) {
                    img.setColor(x, y, 0);
                    continue;
                }
                float k1 = cd / outA, k2 = ha * (1f - cd) / outA;
                int rr = Math.min(255, (int) (r * k1 + hr * k2)), gg = Math.min(255, (int) (g * k1 + hg * k2)), bb = Math.min(255, (int) (b * k1 + hb * k2));
                img.setColor(x, y, abgr((int) (outA * 255), rr, gg, bb));
            }
        }
        return img;
    }

    private static void dropDisc(MinecraftClient c) {
        if (disc != null) {
            c.getTextureManager().destroyTexture(disc);
            disc = null;
        }
    }

    private static void loadDisc(MinecraftClient c) {
        NativeImage cov = null;
        try {
            Path p = dir == null ? null : dir.resolve("thumb.png");
            if (hasThumb && p != null && Files.exists(p)) {
                try (InputStream in = Files.newInputStream(p)) {
                    cov = NativeImage.read(in);
                }
            }
        } catch (Throwable e) {
            cov = null;
        }
        try {
            NativeImage img = buildDisc(cov);
            Identifier id = Identifier.of("snow_menu_anim", "disc/" + (++discN));
            NativeImageBackedTexture tex = new NativeImageBackedTexture(img);
            c.getTextureManager().registerTexture(id, tex);
            try {
                tex.setFilter(true, false);
            } catch (Throwable ignored) {
            }
            dropDisc(c);
            disc = id;
        } catch (Throwable e) {
            dropDisc(c);
        } finally {
            if (cov != null) cov.close();
        }
    }

    // ---------------- tarjeta (abajo a la izquierda del menu) ----------------
    public static boolean available() {
        return WIN;
    }

    private static int bx(int x, int cw, int i) {
        return x + (cw - 130) / 2 + i * 22;
    }

    private static int by(int y, int ch) {
        return y + ch - 22;
    }

    /** Devuelve true si el clic cayo en la tarjeta. Botones: anterior, pausa, siguiente, repetir, volumen -, volumen +. */
    public static boolean clickCard(int x, int y, int cw, int ch, double mx, double my) {
        try {
            if (!WIN || !Ui.in(mx, my, x, y, cw, ch)) return false;
            int yy = by(y, ch);
            if (my >= yy && my < yy + 16) {
                String[] cmds = {"prev", "toggle", "next", "repeat", "voldown", "volup"};
                for (int i = 0; i < 6; i++) {
                    int b = bx(x, cw, i);
                    if (mx >= b && mx < b + 20) {
                        send(cmds[i]);
                        if (i == 1) status = "Playing".equals(status) ? "Paused" : "Playing";
                        return true;
                    }
                }
            }
            double dx = mx - (x + 36), dy = my - (y + 32);
            if (dx * dx + dy * dy <= 28 * 28) {
                send("toggle");
                status = "Playing".equals(status) ? "Paused" : "Playing";
            }
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    public static void drawCard(DrawContext ctx, int x, int y, int cw, int ch, int mx, int my) {
        if (!WIN) return;
        try {
            ensure();
            renderCard(ctx, x, y, cw, ch, mx, my);
        } catch (Throwable ignored) {
        }
    }

    private static void renderCard(DrawContext ctx, int x, int y, int cw, int ch, int mx, int my) {
        MinecraftClient c = MinecraftClient.getInstance();
        TextRenderer tr = c.textRenderer;
        if (disc == null || thumbVer != loadedVer) {
            loadedVer = thumbVer;
            loadDisc(c);
        }
        boolean playing = ok && "Playing".equals(status);
        long now = System.nanoTime();
        float dt = lastNs == 0 ? 0f : Math.min(.1f, (now - lastNs) / 1e9f);
        lastNs = now;
        if (playing) angle = (angle + dt * 60f) % 360f;

        int acc = TitleConfig.accent();
        Ui.rbox(ctx, x, y, x + cw, y + ch, 0xC0141824, 0x30FFFFFF);

        // disco girando (la textura incluye el halo)
        if (disc != null) {
            int size = 56 * S / 192;
            MatrixStack ms = ctx.getMatrices();
            ms.push();
            try {
                ms.translate(x + 36, y + 32, 0);
                ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(angle));
                ctx.drawTexture(disc, -size / 2, -size / 2, size, size, 0f, 0f, S, S, S, S);
            } finally {
                ms.pop();
            }
        }

        // textos
        String t1 = ok ? (title.isEmpty() ? "Sin titulo" : title) : "Nada sonando";
        String t2 = ok ? artist : "Reproduce algo en otra app";
        int tw = cw - 72 - 8;
        ctx.drawText(tr, Text.literal(tr.trimToWidth(t1, tw)).formatted(Formatting.BOLD), x + 72, y + 14, 0xFFFFFFFF, true);
        ctx.drawText(tr, tr.trimToWidth(t2, tw), x + 72, y + 27, 0xFF8B9BB0, false);
        if (ok) ctx.drawText(tr, playing ? "Sonando" : "En pausa", x + 72, y + 39, playing ? acc : 0xFF5E6E85, false);

        // botones
        int yy = by(y, ch);
        for (int i = 0; i < 6; i++) {
            int b = bx(x, cw, i);
            boolean hov = mx >= b && mx < b + 20 && my >= yy && my < yy + 16;
            boolean act = i == 3 && ok && !repeat.isEmpty() && !"None".equals(repeat);
            ctx.fill(b, yy, b + 20, yy + 16, hov ? ((acc & 0xFFFFFF) | 0x40000000) : 0x28101722);
            if (hov) ctx.fill(b, yy + 15, b + 20, yy + 16, acc);
            int col = hov ? acc : act ? acc : (ok || i >= 4 ? 0xFFE6EDF5 : 0xFF55657A);
            int icx = b + 10, icy = yy + 8;
            switch (i) {
                case 0 -> {
                    ctx.fill(icx - 3, icy - 5, icx - 1, icy + 5, col);
                    Ui.tri(ctx, icx + 5, icy, true, col);
                }
                case 1 -> {
                    if (playing) {
                        ctx.fill(icx - 3, icy - 5, icx - 1, icy + 5, col);
                        ctx.fill(icx + 1, icy - 5, icx + 3, icy + 5, col);
                    } else {
                        Ui.tri(ctx, icx - 2, icy, false, col);
                    }
                }
                case 2 -> {
                    Ui.tri(ctx, icx - 5, icy, false, col);
                    ctx.fill(icx + 1, icy - 5, icx + 3, icy + 5, col);
                }
                case 3 -> {
                    ctx.fill(icx - 5, icy - 3, icx + 5, icy - 2, col);
                    ctx.fill(icx - 5, icy + 2, icx + 5, icy + 3, col);
                    ctx.fill(icx - 5, icy - 3, icx - 4, icy + 3, col);
                    ctx.fill(icx + 4, icy - 3, icx + 5, icy + 3, col);
                    ctx.fill(icx + 2, icy - 5, icx + 3, icy - 1, col);
                    if ("Track".equals(repeat)) ctx.drawText(tr, "1", icx - 2, icy - 4, col, false);
                }
                default -> {
                    ctx.fill(icx - 7, icy - 2, icx - 4, icy + 2, col);
                    Ui.tri(ctx, icx - 1, icy, true, col);
                    ctx.fill(icx + 3, icy, icx + 8, icy + 1, col);
                    if (i == 5) ctx.fill(icx + 5, icy - 2, icx + 6, icy + 3, col);
                }
            }
        }
    }
}
