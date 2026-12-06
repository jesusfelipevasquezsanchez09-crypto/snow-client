package cc.snow.cosmetics;

import cc.snow.cosmetics.ui.Gfx;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.nio.file.Files;
import java.nio.file.Path;

public final class LoadingVideo {
    private LoadingVideo() {
    }

    private static final Identifier ID = Identifier.of("snow_cosmetics", "loading_video");
    private static boolean tried, ok;
    private static int w, h, fps;
    private static byte[][] jpg;
    private static NativeImageBackedTexture tex;
    private static NativeImage back;
    private static volatile int backFrame = -1;
    private static int shown = -1;
    private static volatile float alpha = 1f;
    private static volatile boolean stop;
    private static long start;

    public static boolean available() {
        if (!tried) {
            tried = true;
            try {
                load();
            } catch (Throwable e) {
                SnowCosmetics.LOG.warn("Vídeo de carga no disponible: {}", e.toString());
                ok = false;
            }
        }
        return ok && !stop;
    }

    private static void load() throws Exception {
        Path f = MinecraftClient.getInstance().runDirectory.toPath().resolve("config").resolve("snow-loading.bin");
        if (!Files.isRegularFile(f) || Files.size(f) > 64L << 20) {
            SnowCosmetics.LOG.info("Vídeo de carga: no está {} (pantalla de carga normal)", f);
            return;
        }
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(Files.readAllBytes(f)))) {
            byte[] magic = new byte[4];
            in.readFully(magic);
            if (!"SNLV".equals(new String(magic, java.nio.charset.StandardCharsets.US_ASCII))) return;
            w = in.readInt();
            h = in.readInt();
            fps = Math.max(1, Math.min(60, in.readInt()));
            int n = in.readInt();
            if (w <= 0 || h <= 0 || w > 1920 || h > 1080 || n <= 0 || n > 2000) return;
            int[] len = new int[n];
            for (int i = 0; i < n; i++) len[i] = in.readInt();
            jpg = new byte[n][];
            for (int i = 0; i < n; i++) {
                jpg[i] = new byte[len[i]];
                in.readFully(jpg[i]);
            }
        }
        back = new NativeImage(w, h, true);
        tex = V.texture(new NativeImage(w, h, true));
        MinecraftClient.getInstance().getTextureManager().registerTexture(ID, tex);
        BufferedImage first = ImageIO.read(new ByteArrayInputStream(jpg[0]));
        if (first != null && first.getWidth() == w && first.getHeight() == h) {
            int[] px = first.getRGB(0, 0, w, h, null, 0, w);
            for (int y = 0, i = 0; y < h; y++)
                for (int x = 0; x < w; x++, i++) V.pixelArgb(back, x, y, px[i] | 0xFF000000);
            backFrame = 0;
        }
        start = System.currentTimeMillis();
        Thread t = new Thread(LoadingVideo::decodeLoop, "snow-loading-video");
        t.setDaemon(true);
        t.start();
        ok = true;
        SnowCosmetics.LOG.info("Vídeo de carga: {} fotogramas {}x{} a {} fps", jpg.length, w, h, fps);
    }

    private static void decodeLoop() {
        int last = -1;
        float lastA = -1f;
        while (!stop) {
            try {
                int f = (int) ((System.currentTimeMillis() - start) * fps / 1000 % jpg.length);
                float a = alpha;
                if (f != last || a != lastA) {
                    BufferedImage img = ImageIO.read(new ByteArrayInputStream(jpg[f]));
                    if (img != null && img.getWidth() == w && img.getHeight() == h) {
                        int[] px = img.getRGB(0, 0, w, h, null, 0, w);
                        int al = Math.round(255 * a) << 24;
                        synchronized (LoadingVideo.class) {
                            if (stop) return;
                            for (int y = 0, i = 0; y < h; y++)
                                for (int x = 0; x < w; x++, i++) V.pixelArgb(back, x, y, (px[i] & 0xFFFFFF) | al);
                            backFrame = f;
                        }
                    }
                    last = f;
                    lastA = a;
                }
                Thread.sleep(Math.max(2, 1000 / fps / 3));
            } catch (InterruptedException e) {
                return;
            } catch (Throwable e) {
                SnowCosmetics.LOG.warn("Vídeo de carga: {}", e.toString());
                stop = true;
            }
        }
    }

    public static void draw(Gfx g, int sw, int sh, float fade, float progress) {
        if (!available()) return;
        alpha = fade;
        int bf = backFrame;
        if (bf >= 0 && bf != shown) {
            synchronized (LoadingVideo.class) {
                tex.getImage().copyFrom(back);
            }
            tex.upload();
            shown = bf;
        }
        if (shown < 0) return;
        float sc = Math.max(sw / (float) w, sh / (float) h);
        int dw = Math.round(w * sc), dh = Math.round(h * sc);
        g.tex(ID, (sw - dw) / 2, (sh - dh) / 2, dw, w, h);
        int bw = Math.min(220, sw / 3), bx = (sw - bw) / 2, by = sh - 22;
        int a = Math.round(255 * fade);
        g.fill(bx - 1, by - 1, bx + bw + 1, by + 3, (Math.round(a * 0.35f) << 24));
        g.fill(bx, by, bx + Math.round(bw * Math.max(0f, Math.min(1f, progress))), by + 2, (a << 24) | 0xE8F4FF);
    }

    public static void done() {
        if (stop || !ok) return;
        stop = true;
        jpg = null;
    }
}
