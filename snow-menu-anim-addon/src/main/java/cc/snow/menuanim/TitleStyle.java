package cc.snow.menuanim;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Lo que dibuja el menu de titulo con el tema del jugador: fondo (gif aleatorio u otro, con parallax y suavizado), particulas,
 * panel izquierdo con el logo y las filas de botones (fuente y color elegidos), todo con animaciones. SnowScreens lo llama por reflexion.
 */
public final class TitleStyle {
    static final Identifier LOGO = Identifier.of("snow_menu_anim", "textures/gui/title/logo.png");
    private static final int STARS = 30;
    private static final Identifier[] STAR_FRAMES = new Identifier[STARS];

    static {
        for (int i = 0; i < STARS; i++)
            STAR_FRAMES[i] = Identifier.of("snow_menu_anim", "textures/gui/title/bg/f" + (i < 10 ? "0" : "") + i + ".png");
    }

    private static Identifier customTex;
    private static long customMod = -1;
    private static int customW = 1, customH = 1, customN;
    private static long introStart = System.currentTimeMillis();
    private static int rowCount;
    private static final Map<String, Float> HOV = new HashMap<>();
    private static final Map<String, Long> HOV_T = new HashMap<>();

    private TitleStyle() {
    }

    // ---------------- animacion: utilidades ----------------
    /** Reinicia la animacion de entrada (SnowScreens la llama cada vez que se abre el menu de titulo). */
    public static void begin() {
        introStart = System.currentTimeMillis();
        HOV.clear();
        HOV_T.clear();
    }

    private static float introT() {
        return TitleConfig.introAnim ? (System.currentTimeMillis() - introStart) / 1000f : 99f;
    }

    private static float smx = -1f, smy = -1f;
    private static long smT;

    /** Mouse suavizado (sigue al cursor con inercia) para el parallax. */
    private static void smooth(int mx, int my, int w, int h) {
        long now = System.nanoTime();
        float dt = smT == 0 ? 1f : Math.min(0.1f, (now - smT) / 1e9f);
        smT = now;
        if (smx < 0) {
            smx = w / 2f;
            smy = h / 2f;
        }
        float k = 1f - (float) Math.exp(-dt * 4.5f);
        smx += (mx - smx) * k;
        smy += (my - smy) * k;
    }

    /** Salida con rebote suave: pasa un poco de 1 y vuelve. */
    private static float back(float x, float s) {
        x = Math.max(0f, Math.min(1f, x)) - 1f;
        return 1f + (s + 1f) * x * x * x + s * x * x;
    }

    private static float ease(float x) {
        x = Math.max(0f, Math.min(1f, x));
        float u = 1f - x;
        return 1f - u * u * u;
    }

    private static int mulAlpha(int argb, float f) {
        int a = (int) (((argb >>> 24) & 255) * Math.max(0f, Math.min(1f, f)));
        return (argb & 0xFFFFFF) | (a << 24);
    }

    private static int lerpColor(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t), g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t),
                bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    // ---------------- texto con la fuente elegida ----------------
    public static Text text(String s, boolean bold) {
        TitleConfig.ensure();
        return textWith(s, TitleConfig.fontIdx, bold);
    }

    public static Text textWith(String s, int fontIdx, boolean bold) {
        MutableText t = Text.literal(s);
        Identifier f = TitleConfig.fontId(fontIdx);
        if (f != null) t = t.styled(st -> st.withFont(f));
        if (bold && f == null) t = t.formatted(Formatting.BOLD);
        return t;
    }

    public static int accent() {
        return TitleConfig.accent();
    }

    static int lighten(int argb) {
        int r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
        return 0xFF000000 | ((r + (255 - r) * 40 / 100) << 16) | ((g + (255 - g) * 40 / 100) << 8) | (b + (255 - b) * 40 / 100);
    }

    static int shade(int argb, float f) {
        int r = (int) (((argb >> 16) & 255) * f), g = (int) (((argb >> 8) & 255) * f), b = (int) ((argb & 255) * f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    // ---------------- fondo ----------------
    /** Dibuja el fondo elegido con parallax, suavizado, particulas y fundido de entrada. Devuelve true si lo dibujo. */
    public static boolean background(DrawContext ctx, int w, int h, int mx, int my) {
        try {
            TitleConfig.ensure();
            smooth(mx, my, w, h);
            mx = (int) smx;
            my = (int) smy;
            String bg = TitleConfig.background;
            int gi = bg.equals("aleatorio") ? TitleGifs.SESSION : TitleGifs.index(bg);
            if (gi >= 0) {
                gif(ctx, gi, w, h, mx, my);
            } else if (bg.equals("estrellas")) {
                stars(ctx, w, h, mx, my);
            } else if (bg.equals("imagen")) {
                if (!image(ctx, w, h, mx, my)) gif(ctx, TitleGifs.SESSION, w, h, mx, my);
            } else if (bg.equals("color")) {
                int a = TitleConfig.accent();
                ctx.fillGradient(0, 0, w, h, shade(a, 0.38f), shade(a, 0.08f));
            } else {
                gif(ctx, TitleGifs.SESSION, w, h, mx, my);
            }
            int d = TitleConfig.dim;
            int a1 = Math.min(255, (int) (d * 2.55f * 0.30f)), a2 = Math.min(255, (int) (d * 2.55f * 0.85f));
            ctx.fillGradient(0, 0, w, h, (a1 << 24) | 0x050811, (a2 << 24) | 0x050811);
            particles(ctx, w, h);
            float it = introT();
            if (it < 0.9f) ctx.fill(0, 0, w, h, ((int) ((1f - ease(it / 0.9f)) * 255f) << 24) | 0x050811);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Dibuja una textura cubriendo la pantalla con zoom lento y parallax del mouse; next/frac = mezcla con el cuadro siguiente. */
    private static void cover(DrawContext ctx, Identifier tex, Identifier next, float frac, int tw, int th, int w, int h, int mx, int my) {
        float t = System.currentTimeMillis() / 1000f;
        double zoom = (1.08 + 0.025 * Math.sin(t / 18.0)) * (1.0 + 0.10 * (1f - ease(introT() / 1.3f)));
        double k = Math.max(w / (double) tw, h / (double) th) * zoom;
        int bw = (int) Math.ceil(tw * k), bh = (int) Math.ceil(th * k);
        double par = TitleConfig.parallax / 100.0;
        int ox = (int) (-(mx / (double) Math.max(1, w) - 0.5) * (bw - w) * par), oy = (int) (-(my / (double) Math.max(1, h) - 0.5) * (bh - h) * par);
        int x0 = (w - bw) / 2 + ox, y0 = (h - bh) / 2 + oy;
        ctx.drawTexture(tex, x0, y0, bw, bh, 0f, 0f, tw, th, tw, th);
        if (next != null && frac > 0.01f) {
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1f, 1f, 1f, frac);
            ctx.drawTexture(next, x0, y0, bw, bh, 0f, 0f, tw, th, tw, th);
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        }
    }

    static void gif(DrawContext ctx, int gi, int w, int h, int mx, int my) {
        double pos = System.currentTimeMillis() * (TitleConfig.speed / 100.0) / TitleGifs.MS[gi];
        int n = TitleGifs.COUNT[gi], fi = (int) (pos % n);
        float frac = (float) (pos - Math.floor(pos));
        cover(ctx, TitleGifs.frame(gi, fi), TitleConfig.smooth ? TitleGifs.frame(gi, fi + 1) : null, frac, TitleGifs.W[gi], TitleGifs.H[gi], w, h, mx, my);
    }

    private static void stars(DrawContext ctx, int w, int h, int mx, int my) {
        double pos = System.currentTimeMillis() * (TitleConfig.speed / 100.0) / 100.0;
        int fi = (int) (pos % STARS);
        float frac = (float) (pos - Math.floor(pos));
        cover(ctx, STAR_FRAMES[fi], TitleConfig.smooth ? STAR_FRAMES[(fi + 1) % STARS] : null, frac, 480, 242, w, h, mx, my);
    }

    private static boolean image(DrawContext ctx, int w, int h, int mx, int my) {
        try {
            Path p = TitleConfig.imageFile();
            if (!Files.exists(p)) return false;
            long m = Files.getLastModifiedTime(p).toMillis();
            MinecraftClient c = MinecraftClient.getInstance();
            if (m != customMod) {
                customMod = m;
                try (InputStream in = Files.newInputStream(p)) {
                    NativeImage img = NativeImage.read(in);
                    Identifier id = Identifier.of("snow_menu_anim", "title/custom/" + (++customN));
                    c.getTextureManager().registerTexture(id, new NativeImageBackedTexture(img));
                    if (customTex != null) c.getTextureManager().destroyTexture(customTex);
                    customTex = id;
                    customW = img.getWidth();
                    customH = img.getHeight();
                }
            }
            if (customTex == null) return false;
            cover(ctx, customTex, null, 0f, customW, customH, w, h, mx, my);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    // ---------------- particulas ----------------
    private static double fr(double v) {
        return v - Math.floor(v);
    }

    private static void particles(DrawContext ctx, int w, int h) {
        int mode = TitleConfig.particles;
        if (mode <= 0) return;
        double t = System.currentTimeMillis() / 1000.0;
        double mxn = smx < 0 ? 0 : (smx / w - 0.5), myn = smy < 0 ? 0 : (smy / h - 0.5);
        int n = mode == 1 ? 70 : mode == 2 ? 45 : mode == 3 ? 26 : 28;
        for (int i = 0; i < n; i++) {
            double r1 = fr(Math.sin(i * 12.9898) * 43758.5453), r2 = fr(Math.sin(i * 78.233 + 1.7) * 12345.678), r3 = fr(Math.sin(i * 37.719 + 4.2) * 9871.31);
            double depth = 0.4 + r3 * 1.2;                       // las mas cercanas se mueven mas con el mouse
            double px = -mxn * 26 * depth, py = -myn * 16 * depth;
            if (mode == 1) {                                     // nieve
                double x = ((r1 * w + Math.sin(t * 0.6 + i) * 14 + t * 6) % w + w) % w + px, y = (r2 * h + t * (16 + r3 * 26)) % h + py;
                int s = r3 > 0.72 ? 2 : 1;
                ctx.fill((int) x, (int) y, (int) x + s, (int) y + s, 0x99FFFFFF);
            } else if (mode == 2 || mode == 4) {                 // polvo (y fondo de las estrellas fugaces)
                double x = ((r1 * w + Math.sin(t * 0.2 + i * 2) * 30) % w + w) % w + px, y = (((r2 * h - t * (3 + r3 * 5)) % h) + h) % h + py;
                int a = (int) ((0.18 + 0.32 * (0.5 + 0.5 * Math.sin(t * 1.4 + i))) * 255);
                ctx.fill((int) x, (int) y, (int) x + 1, (int) y + 1, (a << 24) | 0xF2E6C8);
            } else {                                             // luciernagas
                double x = r1 * w + Math.sin(t * 0.4 + i) * 40 + px, y = r2 * h + Math.cos(t * 0.3 + i * 1.3) * 30 + py;
                double g = 0.5 + 0.5 * Math.sin(t * 1.2 + i * 2);
                int a = (int) (g * 255), a2 = (int) (g * 46);
                ctx.fill((int) x - 1, (int) y - 1, (int) x + 2, (int) y + 2, (a2 << 24) | 0xFFF2A0);
                ctx.fill((int) x, (int) y, (int) x + 1, (int) y + 1, (a << 24) | 0xFFF7C0);
            }
        }
        if (mode == 4) {                                         // estrella fugaz cada pocos segundos
            double cyc = 5.5, dur = 1.0;
            int k = (int) (t / cyc);
            double ph = t - k * cyc;
            if (ph < dur) {
                double f = ph / dur;
                double sx = (0.10 + 0.60 * fr(Math.sin(k * 91.7) * 1000.0)) * w, sy = (0.04 + 0.26 * fr(Math.sin(k * 33.3) * 777.0)) * h;
                double hx = sx + f * w * 0.28, hy = sy + f * h * 0.16;
                double fade = Math.sin(Math.PI * f);
                for (int j = 0; j < 18; j++) {
                    double tx = hx - j * w * 0.0105, ty = hy - j * h * 0.006;
                    int a = (int) (fade * (1.0 - j / 18.0) * 255);
                    int sz = j < 3 ? 2 : 1;
                    ctx.fill((int) tx, (int) ty, (int) tx + sz, (int) ty + sz, (a << 24) | 0xFFFFFF);
                }
            }
        }
    }

    // ---------------- panel izquierdo ----------------
    /** Panel de cristal pegado a la izquierda con el logo y "SNOW CLIENT" (entra deslizandose; el logo flota y brilla). */
    public static void panel(DrawContext ctx, int w, int h, int panelW, int logoX, int logoY, int logoW) {
        try {
            TitleConfig.ensure();
            rowCount = 0;
            TextRenderer tr = MinecraftClient.getInstance().textRenderer;
            float it = introT(), t = System.currentTimeMillis() / 1000f;
            int off = (int) ((1f - ease(it / 0.55f)) * panelW);
            ctx.fill(-off, 0, panelW - off, h, 0xCC0B101A);
            ctx.fill(panelW - 1 - off, 0, panelW - off, h, 0x22FFFFFF);

            int lh = logoW * 192 / 512;
            float le = ease((it - 0.10f) / 0.60f);
            boolean fx = TitleConfig.logoFx;
            int ly = logoY + (int) ((1f - back((it - 0.10f) / 0.70f, 1.9f)) * -34f + (fx ? Math.sin(t * 1.6) * 2.0 : 0.0));
            int lx = logoX - off / 2;
            int acc = accent();
            RenderSystem.enableBlend();
            if (fx) {   // halo que late detras del logo
                float pulse = (float) (0.5 + 0.5 * Math.sin(t * 2.0));
                RenderSystem.setShaderColor(((acc >> 16) & 255) / 255f, ((acc >> 8) & 255) / 255f, (acc & 255) / 255f, (0.16f + 0.14f * pulse) * le);
                int gw = logoW + logoW / 12, gh = lh + lh / 12;
                ctx.drawTexture(LOGO, lx - (gw - logoW) / 2, ly - (gh - lh) / 2, gw, gh, 0f, 0f, 512, 192, 512, 192);
            }
            RenderSystem.setShaderColor(1f, 1f, 1f, le);
            ctx.drawTexture(LOGO, lx, ly, logoW, lh, 0f, 0f, 512, 192, 512, 192);
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            if (fx && it > 0.9f) {   // brillo que cruza el logo (solo donde el logo tiene pixeles)
                float f = (t % 5.5f) / 0.9f;
                if (f < 1f) {
                    int bw = Math.max(6, logoW / 6), bx = lx + (int) ((-0.2f + 1.4f * f) * logoW);
                    int sx1 = Math.max(lx, bx), sx2 = Math.min(lx + logoW, bx + bw);
                    if (sx2 > sx1) {
                        ctx.enableScissor(sx1, ly, sx2, ly + lh);
                        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
                        RenderSystem.setShaderColor(1f, 1f, 1f, 0.85f * (float) Math.sin(Math.PI * f));
                        ctx.drawTexture(LOGO, lx, ly, logoW, lh, 0f, 0f, 512, 192, 512, 192);
                        RenderSystem.defaultBlendFunc();
                        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
                        ctx.disableScissor();
                    }
                }
            }

            String full = "SNOW CLIENT";
            int cnt = Math.max(0, Math.min(full.length(), (int) (full.length() * ease((it - 0.40f) / 0.70f) + 0.5f)));
            Text brandFull = text(full, true);
            if (cnt > 0) ctx.drawText(tr, text(full.substring(0, cnt), true), (panelW - tr.getWidth(brandFull)) / 2 - off, logoY + lh + 6, lighten(acc), false);
        } catch (Throwable ignored) {
        }
    }

    /** Una fila de boton: entra deslizandose, el resaltado crece suave al pasar el mouse y la linea inferior se rellena de color. */
    public static void row(DrawContext ctx, int x1, int y1, int x2, int y2, String label, int kind, boolean hov) {
        try {
            TitleConfig.ensure();
            TextRenderer tr = MinecraftClient.getInstance().textRenderer;
            int acc = accent();
            boolean q = kind == 2, a = kind == 1;

            float it = introT();
            int idx = rowCount++;
            float px = (it - 0.25f - 0.07f * idx) / 0.50f;
            float p = ease(px);
            if (p <= 0.01f) return;
            int sx = (int) ((1f - back(px, 1.35f)) * -44f);
            boolean pressed = hov && MinecraftClient.getInstance().mouse.wasLeftButtonClicked();

            long now = System.nanoTime();
            float hv = HOV.getOrDefault(label, 0f);
            float dt = Math.min(0.1f, (now - HOV_T.getOrDefault(label, now)) / 1e9f);
            hv += ((hov ? 1f : 0f) - hv) * (1f - (float) Math.exp(-dt * 16f));
            HOV.put(label, hv);
            HOV_T.put(label, now);

            int hovCol = q ? 0xFFFF6B7A : acc, baseCol = a ? lighten(acc) : 0xFFE6EDF5;
            int col = mulAlpha(lerpColor(baseCol, hovCol, hv), p);
            int rowW = x2 - x1;
            if (hv > 0.01f) {
                ctx.fill(x1 + sx, y1, x1 + sx + (int) (rowW * hv), y2 - 1, mulAlpha(q ? 0x26FF4757 : ((acc & 0xFFFFFF) | 0x26000000), hv * p));
                ctx.fill(x1 + sx, y1, x1 + sx + 2, y2 - 1, mulAlpha(hovCol, hv * p));
            }
            ctx.fill(x1 + 10 + sx, y2 - 1, x2 - 10 + sx, y2, mulAlpha(0x30FFFFFF, p));
            if (hv > 0.01f) ctx.fill(x1 + 10 + sx, y2 - 1, x1 + 10 + sx + (int) ((rowW - 20) * hv), y2, mulAlpha(hovCol, p));
            if (pressed) ctx.fill(x1 + sx, y1, x2 + sx, y2 - 1, mulAlpha(0x30FFFFFF, p));
            if (hv > 0.05f) {   // flechita que aparece a la derecha
                int cx = x2 - 22 + sx + (int) ((1f - hv) * -8f), cy = (y1 + y2) / 2;
                int ca = mulAlpha(hovCol, hv * p);
                for (int d = 0; d < 4; d++) {
                    ctx.fill(cx + d, cy - 3 + d, cx + d + 1, cy - 2 + d, ca);
                    ctx.fill(cx + d, cy + 3 - d, cx + d + 1, cy + 4 - d, ca);
                }
            }

            Text t = text(label.toUpperCase(), true);
            float k = Math.max(1f, Math.min(1.7f, (y2 - y1) / 22f));
            float room = rowW - 28f, need = tr.getWidth(t) * k;
            if (need > room) k = Math.max(0.6f, k * room / need);
            MatrixStack ms = ctx.getMatrices();
            ms.push();
            try {
                ms.translate(x1 + 16 + sx + 5f * hv + (pressed ? 2f : 0f), (y1 + y2) / 2f - 4f * k + (pressed ? 1f : 0f), 0f);
                ms.scale(k, k, 1f);
                ctx.drawText(tr, t, 0, 0, col, false);
            } finally {
                ms.pop();
            }
        } catch (Throwable ignored) {
        }
    }

    public static void openThemes(Screen parent) {
        MinecraftClient.getInstance().setScreen(new TitleThemesScreen(parent));
    }
}
