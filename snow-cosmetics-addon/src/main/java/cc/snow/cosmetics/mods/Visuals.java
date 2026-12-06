package cc.snow.cosmetics.mods;

import cc.snow.cosmetics.SnowCosmetics;
import cc.snow.cosmetics.mixin.GameRendererAccessor;
import cc.snow.cosmetics.mixin.OverlayTextureAccessor;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

public final class Visuals {
    private Visuals() {
    }

    private static boolean failed;
    private static String hitKey = "";
    private static PostEffectProcessor blurProc;
    private static String blurKey;
    private static int curPct = 100;
    private static int curFilter = -1, curColorId = -1;

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(Visuals::tick);
    }

    private static void tick(MinecraftClient c) {
        if (failed) return;
        try {
            hitColor(c);
            blur(c);
            rescale(c);
        } catch (Throwable t) {
            failed = true;
            SnowCosmetics.LOG.warn("Visuals desactivado: {}", t.toString());
        }
    }

    private static void hitColor(MinecraftClient c) {
        boolean on = O.on("hit-color");
        String key = on ? O.s("hit-color", "Color de Destello") + "|" + O.n("hit-color", "Opacidad de Destello", 70) : "off";
        if (key.equals(hitKey)) return;
        NativeImageBackedTexture tex = ((OverlayTextureAccessor) c.gameRenderer.getOverlayTexture()).snow$texture();
        NativeImage img = tex == null ? null : tex.getImage();
        if (img == null) return;
        int abgr;
        if (!on) {
            abgr = 0xB20000FF;
        } else {
            String s = O.s("hit-color", "Color de Destello");
            int r = 255, g = 0, b = 0;
            if (s.startsWith("Blanco")) {
                r = 225;
                g = 245;
                b = 255;
            } else if (s.startsWith("Cian")) {
                r = 0;
                g = 242;
                b = 254;
            }
            int a = Math.max(10, Math.min(100, O.n("hit-color", "Opacidad de Destello", 70))) * 255 / 100;
            abgr = (a << 24) | (b << 16) | (g << 8) | r;
        }
        for (int y = 0; y < 8; y++) for (int x = 0; x < 16; x++) img.setColor(x, y, abgr);
        tex.upload();
        hitKey = key;
    }

    private static final float[] BLUR = {0.30f, 0.40f, 0.50f, 0.60f, 0.68f, 0.75f, 0.81f, 0.86f, 0.90f, 0.93f};

    private static void blur(MinecraftClient c) {
        GameRendererAccessor acc = (GameRendererAccessor) c.gameRenderer;
        boolean want = O.on("motion-blur") && c.world != null && c.player != null;
        if (want) {
            int lvl = Math.max(1, Math.min(10, O.n("motion-blur", "Intensidad de Desenfoque", 4)));
            String key = "snow_blur_" + lvl;
            PostEffectProcessor cur = acc.snow$post();
            if (cur != null && cur != blurProc) return;
            if (cur == null || !key.equals(blurKey)) {
                acc.snow$loadPost(Identifier.of("minecraft", "shaders/post/" + key + ".json"));
                blurProc = acc.snow$post();
                blurKey = key;
            }
        } else if (blurProc != null) {
            if (acc.snow$post() == blurProc) c.gameRenderer.disablePostProcessor();
            blurProc = null;
            blurKey = null;
        }
    }

    public static float blurAmount(int level) {
        return BLUR[Math.max(1, Math.min(10, level)) - 1];
    }

    public static int scaled(Object fb, int v) {
        if (curPct >= 100) return v;
        MinecraftClient c = MinecraftClient.getInstance();
        if (c == null || c.getFramebuffer() != fb) return v;
        return Math.max(1, Math.round(v * curPct / 100f));
    }

    private static void rescale(MinecraftClient c) {
        boolean menu = c.currentScreen != null && !(c.currentScreen instanceof ChatScreen);
        int pct = O.on("rescale") && c.world != null && !menu ? Math.max(50, Math.min(100, O.n("rescale", "Escala de Resolución", 100))) : 100;
        Framebuffer fb = c.getFramebuffer();
        if (pct != curPct) {
            curPct = pct;
            fb.resize(c.getWindow().getFramebufferWidth(), c.getWindow().getFramebufferHeight(), MinecraftClient.IS_SYSTEM_MAC);
        }
        if (curPct >= 100) {
            curFilter = -1;
            return;
        }
        int filter = O.s("rescale", "Filtro de Escalado").startsWith("Bilineal") ? 9729 : 9728;
        if (filter != curFilter || fb.getColorAttachment() != curColorId) {
            fb.setTexFilter(filter);
            curFilter = filter;
            curColorId = fb.getColorAttachment();
        }
    }
}
