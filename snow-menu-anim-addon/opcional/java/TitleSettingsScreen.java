package cc.snow.menuanim;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * "Personalizar menu": cada jugador elige su fondo (aldeas de bloques, estrellas, panorama, imagen propia, color), el color de acento,
 * velocidad de giro, zoom, tamaño de la skin y que elementos del menu quiere ver. Se guarda solo (config/snow-menu-title.json)
 * y se ve al instante porque la vista previa es el propio fondo del menu.
 */
public final class TitleSettingsScreen extends Screen {
    private static final int PANEL = 0xE0141824, LINE = 0x30FFFFFF, TXT = 0xFFE6EDF5, SUB = 0xFF8B9BB0, SLOT = 0xA0202838, DARK = 0xFF0B1A2A;
    private static final int LABEL = 0, BG = 1, SLIDER = 2, SWATCH = 3, TOGGLE = 4, BTN = 5;
    private static final String[] SL_KEYS = {"dim", "spin", "zoom", "skinSize"};
    private static final String[] SL_LABELS = {"Oscurecer fondo", "Velocidad de giro", "Zoom del escenario", "Tamaño del personaje"};
    private static final int[] SL_MIN = {0, 0, 60, 60}, SL_MAX = {100, 100, 150, 140};
    private static final String[] TG_KEYS = {"panel", "media", "fps", "hint", "name", "skin", "follow"};
    private static final String[] TG_LABELS = {"Panel Jugar", "Tarjeta de música", "FPS y ms", "Atajo del Snow Menu", "Tu nombre", "Personaje (skin)", "Cámara sigue al personaje"};

    private static final class Ctl {
        int type, idx, x, y, w, h;
        String label;
    }

    private final Screen parent;
    private final List<Ctl> ctls = new ArrayList<>();
    private int pX, pY, pW, pH, viewTop, viewBot;
    private double scroll;
    private Ctl drag;

    public TitleSettingsScreen(Screen parent) {
        super(Text.literal("Personalizar menú"));
        this.parent = parent;
    }

    // ---------------- valores ----------------
    private static int get(String k) {
        return switch (k) {
            case "dim" -> TitleConfig.dim;
            case "spin" -> TitleConfig.spin;
            case "zoom" -> TitleConfig.zoom;
            default -> TitleConfig.skinSize;
        };
    }

    private static void put(String k, int v) {
        switch (k) {
            case "dim" -> TitleConfig.dim = v;
            case "spin" -> TitleConfig.spin = v;
            case "zoom" -> TitleConfig.zoom = v;
            default -> TitleConfig.skinSize = v;
        }
    }

    private static int dk(int argb, float f) {
        int r = (int) (((argb >> 16) & 255) * f), g = (int) (((argb >> 8) & 255) * f), b = (int) ((argb & 255) * f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    // ---------------- distribucion ----------------
    private Ctl add(int type, int idx, String label, int x, int y, int w, int h) {
        Ctl c = new Ctl();
        c.type = type;
        c.idx = idx;
        c.label = label;
        c.x = x;
        c.y = y;
        c.w = w;
        c.h = h;
        ctls.add(c);
        return c;
    }

    private void layout() {
        ctls.clear();
        pW = (int) Math.min(270, width * 0.46);
        pX = width - pW - 10;
        pY = 10;
        pH = height - 20;
        viewTop = pY + 30;
        viewBot = pY + pH - 34;
        int x = pX + 12, iw = pW - 24;
        int y0 = viewTop - (int) scroll, y = y0;

        add(LABEL, 0, "FONDO", x, y, iw, 12);
        y += 16;
        int cw = (iw - 6) / 2, n = TitleConfig.BG_IDS.length;
        for (int i = 0; i < n; i++) add(BG, i, TitleConfig.BG_NAMES[i], x + (i % 2) * (cw + 6), y + (i / 2) * 40, cw, 34);
        y += ((n + 1) / 2) * 40 + 4;

        add(LABEL, 0, "AJUSTES", x, y, iw, 12);
        y += 16;
        for (int i = 0; i < SL_KEYS.length; i++) {
            add(SLIDER, i, SL_LABELS[i], x, y, iw, 26);
            y += 30;
        }
        y += 2;

        add(LABEL, 0, "COLOR DE ACENTO", x, y, iw, 12);
        y += 16;
        for (int i = 0; i < TitleConfig.ACCENTS.length; i++) add(SWATCH, i, null, x + i * 30, y, 24, 24);
        y += 32;

        add(LABEL, 0, "ELEMENTOS DEL MENÚ", x, y, iw, 12);
        y += 16;
        for (int i = 0; i < TG_KEYS.length; i++) {
            add(TOGGLE, i, TG_LABELS[i], x, y, iw, 18);
            y += 20;
        }
        int contentH = y - y0 + 6;
        double max = Math.max(0, contentH - (viewBot - viewTop));
        scroll = Math.max(0, Math.min(max, scroll));

        int bw = (iw - 6) / 2;
        add(BTN, 0, "Restablecer", x, pY + pH - 28, bw, 20);
        add(BTN, 1, "Listo", x + bw + 6, pY + pH - 28, bw, 20);
    }

    private static boolean in(double mx, double my, Ctl c) {
        return mx >= c.x && mx < c.x + c.w && my >= c.y && my < c.y + c.h;
    }

    // ---------------- ciclo de vida ----------------
    @Override
    public void close() {
        TitleConfig.save();
        MinecraftClient.getInstance().setScreen(parent);
    }

    // ---------------- entrada ----------------
    private void sliderTo(Ctl c, double mx) {
        double f = Math.max(0, Math.min(1, (mx - c.x) / (double) c.w));
        int v = (int) Math.round(SL_MIN[c.idx] + f * (SL_MAX[c.idx] - SL_MIN[c.idx]));
        put(SL_KEYS[c.idx], v);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        TitleConfig.ensure();
        layout();
        for (Ctl c : ctls) {
            if (c.type == LABEL || !in(mx, my, c)) continue;
            if (c.type != BTN && (my < viewTop || my >= viewBot)) continue;
            switch (c.type) {
                case BG -> {
                    TitleConfig.background = TitleConfig.BG_IDS[c.idx];
                    TitleConfig.save();
                }
                case SLIDER -> {
                    drag = c;
                    sliderTo(c, mx);
                }
                case SWATCH -> {
                    TitleConfig.accentIdx = c.idx;
                    TitleConfig.save();
                }
                case TOGGLE -> {
                    TitleConfig.setFlag(TG_KEYS[c.idx], !TitleConfig.flag(TG_KEYS[c.idx]));
                    TitleConfig.save();
                }
                default -> {
                    if (c.idx == 0) TitleConfig.reset();
                    else close();
                }
            }
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (drag != null) {
            sliderTo(drag, mx);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (drag != null) {
            drag = null;
            TitleConfig.save();
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double ha, double va) {
        scroll -= va * 20;
        return true;
    }

    // ---------------- dibujo ----------------
    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        TitleConfig.ensure();
        layout();
        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        int acc = TitleConfig.accent();

        // la vista previa es el propio fondo del menu
        TitleWorld.background(ctx, width, height);
        if (TitleConfig.skin) {
            int size = Math.max(30, (int) (height * 0.30));
            TitlePlayer.draw(ctx, (width - pW - 10) / 2, height / 2 + size + height / 20, size, mx, my);
        }
        String tip = "Los cambios se guardan solos";
        ctx.drawText(tr, tip, 14, height - 16, SUB, false);
        if (TitleConfig.background.equals("imagen") && !Files.exists(TitleConfig.imageFile())) {
            String t2 = "Pon tu imagen (PNG) en: config/snow-menu/fondo.png";
            ctx.drawText(tr, t2, 14, height - 28, 0xFFFFD84A, false);
        }

        Ui.rbox(ctx, pX, pY, pX + pW, pY + pH, PANEL, LINE);
        ctx.drawText(tr, Text.literal("PERSONALIZAR MENÚ").formatted(Formatting.BOLD), pX + 12, pY + 11, acc, true);
        ctx.fill(pX + 12, pY + 24, pX + pW - 12, pY + 25, LINE);

        ctx.enableScissor(pX, viewTop, pX + pW, viewBot);
        for (Ctl c : ctls) {
            if (c.type == BTN || c.y + c.h < viewTop || c.y > viewBot) continue;
            switch (c.type) {
                case LABEL -> ctx.drawText(tr, Text.literal(c.label).formatted(Formatting.BOLD), c.x, c.y + 2, SUB, false);
                case BG -> {
                    boolean sel = TitleConfig.BG_IDS[c.idx].equals(TitleConfig.background), hov = in(mx, my, c) && my >= viewTop && my < viewBot;
                    Ui.rbox(ctx, c.x, c.y, c.x + c.w, c.y + c.h, hov ? 0xC02A3A55 : SLOT, sel ? acc : LINE);
                    int th = c.idx == 6 ? dk(acc, 0.35f) : TitleConfig.BG_THUMB[c.idx];
                    ctx.fill(c.x + 4, c.y + 4, c.x + 30, c.y + c.h - 4, th);
                    ctx.drawText(tr, tr.trimToWidth(c.label, c.w - 38), c.x + 35, c.y + 7, sel ? 0xFFFFFFFF : TXT, false);
                    if (c.idx == 5) {
                        boolean ok = Files.exists(TitleConfig.imageFile());
                        ctx.drawText(tr, ok ? "fondo.png listo" : "falta fondo.png", c.x + 35, c.y + 19, ok ? 0xFF55FF77 : 0xFFFFD84A, false);
                    }
                }
                case SLIDER -> {
                    String k = SL_KEYS[c.idx];
                    int v = get(k);
                    ctx.drawText(tr, c.label, c.x, c.y, TXT, false);
                    String vs = k.equals("zoom") || k.equals("skinSize") ? v + "%" : String.valueOf(v);
                    ctx.drawText(tr, vs, c.x + c.w - tr.getWidth(vs), c.y, SUB, false);
                    float f = (v - SL_MIN[c.idx]) / (float) (SL_MAX[c.idx] - SL_MIN[c.idx]);
                    int tx = c.x + (int) (f * c.w);
                    ctx.fill(c.x, c.y + 16, c.x + c.w, c.y + 20, 0xFF2A3547);
                    ctx.fill(c.x, c.y + 16, tx, c.y + 20, acc);
                    Ui.rbox(ctx, tx - 3, c.y + 13, tx + 3, c.y + 23, 0xFFFFFFFF, 0xFFFFFFFF);
                }
                case SWATCH -> {
                    boolean sel = c.idx == TitleConfig.accentIdx;
                    ctx.fill(c.x, c.y, c.x + c.w, c.y + c.h, TitleConfig.ACCENTS[c.idx]);
                    if (sel) {
                        ctx.fill(c.x - 2, c.y - 2, c.x + c.w + 2, c.y - 1, 0xFFFFFFFF);
                        ctx.fill(c.x - 2, c.y + c.h + 1, c.x + c.w + 2, c.y + c.h + 2, 0xFFFFFFFF);
                        ctx.fill(c.x - 2, c.y - 1, c.x - 1, c.y + c.h + 1, 0xFFFFFFFF);
                        ctx.fill(c.x + c.w + 1, c.y - 1, c.x + c.w + 2, c.y + c.h + 1, 0xFFFFFFFF);
                    }
                }
                default -> {
                    boolean on = TitleConfig.flag(TG_KEYS[c.idx]);
                    ctx.drawText(tr, c.label, c.x, c.y + 5, TXT, false);
                    int sx = c.x + c.w - 26, sy = c.y + 3;
                    Ui.rbox(ctx, sx, sy, sx + 26, sy + 12, on ? acc : 0xFF2A3547, on ? acc : LINE);
                    int kx = on ? sx + 16 : sx + 2;
                    ctx.fill(kx, sy + 2, kx + 8, sy + 10, 0xFFFFFFFF);
                }
            }
        }
        ctx.disableScissor();

        for (Ctl c : ctls) {
            if (c.type != BTN) continue;
            boolean hov = in(mx, my, c);
            boolean main = c.idx == 1;
            int bg = main ? (hov ? 0xFFA6E6FF : acc) : (hov ? 0xC02A3A55 : SLOT);
            Ui.rbox(ctx, c.x, c.y, c.x + c.w, c.y + c.h, bg, main ? bg : (hov ? acc : LINE));
            ctx.drawText(tr, c.label, c.x + (c.w - tr.getWidth(c.label)) / 2, c.y + 6, main ? DARK : TXT, false);
        }
    }
}
