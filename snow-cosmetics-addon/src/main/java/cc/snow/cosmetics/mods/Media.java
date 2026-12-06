package cc.snow.cosmetics.mods;

import cc.snow.cosmetics.SnowCosmetics;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Base64;

public final class Media {
    private Media() {
    }

    public static volatile String title = "", artist = "", status = "none";
    public static volatile long posMs, posAt, durMs;
    private static volatile String coverFile = "";
    private static String coverLoaded = "";
    private static final Identifier TEX = Identifier.of("snow_cosmetics", "media_cover");
    private static boolean hasTex;
    private static Process proc;
    private static Path dir;
    private static boolean started, failed;

    public static final int W = 168, H = 38;
    private static final String[] BTN = {"|<", "||", ">|", "-", "+"};
    private static final int[] KEY = {177, 179, 176, 174, 175};
    private static final int BW = 28, BH = 12;

    public static boolean supported() {
        return System.getProperty("os.name", "").toLowerCase().contains("win");
    }

    public static boolean available() {
        return supported() && !failed;
    }

    private static Path script(String name) throws Exception {
        if (dir == null) dir = Files.createTempDirectory("snow-media");
        Path p = dir.resolve(name);
        try (InputStream in = Media.class.getResourceAsStream("/" + name)) {
            Files.copy(in, p, StandardCopyOption.REPLACE_EXISTING);
        }
        return p;
    }

    private static long num(String s) {
        try {
            return Long.parseLong(s.trim());
        } catch (Exception e) {
            return 0;
        }
    }

    public static void start() {
        if (started || !supported()) return;
        started = true;
        Thread t = new Thread(() -> {
            try {
                Path ps = script("snow_media.ps1");
                script("snow_mediakey.ps1");
                ProcessBuilder pb = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass",
                        "-File", ps.toString(), "-Cover", dir.resolve("cover").toString());
                pb.redirectErrorStream(false);
                proc = pb.start();
                try (BufferedReader r = new BufferedReader(new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = r.readLine()) != null) {
                        String[] f = line.trim().split("\\|", -1);
                        if (f.length < 4) continue;
                        title = d(f[0]);
                        artist = d(f[1]);
                        status = d(f[2]);
                        coverFile = d(f[3]);
                        if (f.length >= 7) {
                            posMs = num(f[4]);
                            posAt = num(f[5]);
                            durMs = num(f[6]);
                        }
                    }
                }
            } catch (Exception e) {
                SnowCosmetics.LOG.warn("Media player no disponible: {}", e.toString());
            }
            failed = true;
        }, "snow-media");
        t.setDaemon(true);
        t.start();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            if (proc != null) proc.destroy();
        }));
    }

    private static String d(String b64) {
        try {
            return new String(Base64.getDecoder().decode(b64), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    public static void press(int i) {
        if (!supported()) return;
        Thread t = new Thread(() -> {
            try {
                Path ps = script("snow_mediakey.ps1");
                new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-File", ps.toString(),
                        "-Key", String.valueOf(KEY[i]), "-Times", i >= 3 ? "3" : "1").start();
            } catch (Exception ignored) {
            }
        }, "snow-media-key");
        t.setDaemon(true);
        t.start();
    }

    private static void loadCover(MinecraftClient c) {
        String f = coverFile;
        if (f.equals(coverLoaded)) return;
        coverLoaded = f;
        if (f.isEmpty()) {
            hasTex = false;
            return;
        }
        try (InputStream in = new FileInputStream(new File(f))) {
            NativeImage img = NativeImage.read(in);
            c.getTextureManager().registerTexture(TEX, cc.snow.cosmetics.V.texture(img));
            hasTex = true;
        } catch (Exception e) {
            hasTex = false;
        }
    }

    public static void draw(DrawContext ctx, int x, int y, boolean controls) {
        MinecraftClient c = MinecraftClient.getInstance();
        start();
        int alpha = Math.max(10, O.n("media-player", "Transparencia", 80)) * 255 / 100;
        ctx.fill(x, y, x + W, y + H, (alpha * 3 / 4) << 24);
        ctx.fill(x, y, x + 1, y + H, 0xFF00F2FE);
        loadCover(c);
        int tx = x + 5;
        if (O.b("media-player", "Mostrar Carátula")) {
            if (hasTex) cc.snow.cosmetics.V.tex(ctx, TEX, x + 4, y + 3, 0f, 0f, 32, 32, 32, 32);
            else {
                ctx.fill(x + 4, y + 3, x + 36, y + 35, 0x55FFFFFF);
                ctx.drawText(c.textRenderer, "♪", x + 17, y + 14, 0xFFFFFFFF, true);
            }
            tx = x + 41;
        }
        String t, a;
        if (!supported()) {
            t = "No disponible";
            a = "Solo en Windows";
        } else if (failed) {
            t = "No disponible";
            a = "Falló PowerShell";
        } else if (status.equals("none") || title.isEmpty()) {
            t = "Nada sonando";
            a = "Abre YouTube o Spotify";
        } else {
            t = title;
            a = artist;
        }
        int maxw = x + W - tx - 4;
        ctx.drawText(c.textRenderer, c.textRenderer.trimToWidth(t, maxw), tx, y + 6, 0xFFFFFFFF, true);
        ctx.drawText(c.textRenderer, c.textRenderer.trimToWidth(a, maxw), tx, y + 18, 0xFF9AA0A6, true);
        if (status.equals("Playing")) ctx.fill(tx, y + H - 4, tx + 18, y + H - 3, 0xFF00F2FE);
        if (controls) {
            for (int i = 0; i < 5; i++) {
                int bx = x + i * (BW + 2), by = y + H + 2;
                String lbl = i == 1 && !status.equals("Playing") ? ">" : BTN[i];
                ctx.fill(bx, by, bx + BW, by + BH, 0xCC101826);
                ctx.fill(bx, by, bx + BW, by + 1, 0xFF00F2FE);
                ctx.drawText(c.textRenderer, lbl, bx + (BW - c.textRenderer.getWidth(lbl)) / 2, by + 2, 0xFFFFFFFF, true);
            }
            ctx.drawText(c.textRenderer, "Vol", x + 3 * (BW + 2) + 2, y + H + 2 + BH + 2, 0xFF9AA0A6, false);
        }
    }

    public static boolean click(int x, int y, double mx, double my) {
        int by = y + H + 2;
        if (my < by || my > by + BH) return false;
        for (int i = 0; i < 5; i++) {
            int bx = x + i * (BW + 2);
            if (mx >= bx && mx <= bx + BW) {
                press(i);
                return true;
            }
        }
        return false;
    }
}
