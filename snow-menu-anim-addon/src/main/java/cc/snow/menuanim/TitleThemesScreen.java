package cc.snow.menuanim;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * "Temas": cada jugador cambia el fondo (gif aleatorio, uno de tus gifs, estrellas, imagen propia o color), la FUENTE de las letras
 * y el COLOR de los botones. Se ve en vivo (el fondo y el panel de la izquierda cambian al instante) y se guarda solo.
 */
public final class TitleThemesScreen extends Screen {
    private static final int PANEL = 0xE0141824, LINE = 0x30FFFFFF, TXT = 0xFFE6EDF5, SUB = 0xFF8B9BB0, SLOT = 0xA0202838, DARK = 0xFF0B1A2A;
    private static final int LABEL = 0, BG = 1, SLIDER = 2, FONT = 3, SWATCH = 4, HUE = 5, BTN = 6, TOGGLE = 7, SEG = 8;
    private static final String[] SL_KEYS = {"dim", "speed", "parallax"};
    private static final String[] SL_LABELS = {"Oscurecer fondo", "Velocidad del gif", "Parallax con el mouse"};
    private static final int[] SL_MIN = {0, 50, 0}, SL_MAX = {100, 200, 100};
    private static final String[] TG_KEYS = {"intro", "smooth", "logo"};
    private static final String[] TG_LABELS = {"Entrada animada del menú", "Suavizar el movimiento del gif", "Vaivén y brillo del logo"};
    private static final String[] PT_NAMES = {"Ninguna", "Polvo", "Nieve", "Luciérn.", "Fugaces"};
    private static final String[] PREVIEW = {"Un jugador", "Multijugador", "Servidores Asociados", "Cosméticos", "TIENDA", "Temas", "SALIR DEL JUEGO"};

    private static final class Ctl {
        int type, idx, x, y, w, h;
        String label;
    }

    private final Screen parent;
    private final List<Ctl> ctls = new ArrayList<>();
    private final String[] bgIds, bgNames;
    private int pX, pY, pW, pH, viewTop, viewBot;
    private double scroll;
    private Ctl drag;
    private final long openT = System.currentTimeMillis();

    public TitleThemesScreen(Screen parent) {
        super(Text.literal("Temas"));
        this.parent = parent;
        TitleStyle.begin();
        int g = TitleGifs.IDS.length;
        bgIds = new String[g + 4];
        bgNames = new String[g + 4];
        bgIds[0] = "aleatorio";
        bgNames[0] = "Aleatorio al iniciar";
        for (int i = 0; i < g; i++) {
            bgIds[i + 1] = TitleGifs.IDS[i];
            bgNames[i + 1] = TitleGifs.NAMES[i];
        }
        bgIds[g + 1] = "estrellas";
        bgNames[g + 1] = "Estrellas";
        bgIds[g + 2] = "imagen";
        bgNames[g + 2] = "Imagen propia (PNG)";
        bgIds[g + 3] = "color";
        bgNames[g + 3] = "Color liso";
    }

    private static int get(String k) {
        return k.equals("dim") ? TitleConfig.dim : k.equals("speed") ? TitleConfig.speed : TitleConfig.parallax;
    }

    private static void put(String k, int v) {
        if (k.equals("dim")) TitleConfig.dim = v;
        else if (k.equals("speed")) TitleConfig.speed = v;
        else TitleConfig.parallax = v;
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
        int cw = (iw - 6) / 2, n = bgIds.length;
        for (int i = 0; i < n; i++) add(BG, i, bgNames[i], x + (i % 2) * (cw + 6), y + (i / 2) * 42, cw, 36);
        y += ((n + 1) / 2) * 42 + 4;

        add(LABEL, 0, "AJUSTES DEL FONDO", x, y, iw, 12);
        y += 16;
        for (int i = 0; i < SL_KEYS.length; i++) {
            add(SLIDER, i, SL_LABELS[i], x, y, iw, 26);
            y += 30;
        }
        y += 2;

        add(LABEL, 0, "ANIMACIONES", x, y, iw, 12);
        y += 16;
        for (int i = 0; i < TG_KEYS.length; i++) {
            add(TOGGLE, i, TG_LABELS[i], x, y, iw, 18);
            y += 20;
        }
        y += 4;
        add(LABEL, 0, "PARTÍCULAS", x, y, iw, 12);
        y += 16;
        int sw = (iw - 12) / 5;
        for (int i = 0; i < PT_NAMES.length; i++) add(SEG, i, PT_NAMES[i], x + i * (sw + 3), y, sw, 20);
        y += 30;

        add(LABEL, 0, "FUENTE DE LAS LETRAS", x, y, iw, 12);
        y += 16;
        for (int i = -1; i < TitleConfig.FONT_IDS.length; i++) {
            add(FONT, i, i < 0 ? "Minecraft (original)" : TitleConfig.FONT_NAMES[i], x, y, iw, 20);
            y += 22;
        }
        y += 6;

        add(LABEL, 0, "COLOR DE LOS BOTONES", x, y, iw, 12);
        y += 16;
        for (int i = 0; i < TitleConfig.ACCENTS.length; i++) add(SWATCH, i, null, x + (i % 8) * 30, y + (i / 8) * 30, 24, 24);
        y += 62;
        add(HUE, 0, "Color personalizado", x, y, iw, 26);
        y += 32;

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
        if (c.type == HUE) {
            TitleConfig.hue = (int) Math.round(f * 359);
            TitleConfig.accentIdx = -1;
        } else {
            put(SL_KEYS[c.idx], (int) Math.round(SL_MIN[c.idx] + f * (SL_MAX[c.idx] - SL_MIN[c.idx])));
        }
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
                    TitleConfig.background = bgIds[c.idx];
                    TitleConfig.save();
                }
                case SLIDER, HUE -> {
                    drag = c;
                    sliderTo(c, mx);
                }
                case FONT -> {
                    TitleConfig.fontIdx = c.idx;
                    TitleConfig.save();
                }
                case TOGGLE -> {
                    boolean nv = !TitleConfig.flag(TG_KEYS[c.idx]);
                    TitleConfig.setFlag(TG_KEYS[c.idx], nv);
                    TitleConfig.save();
                    if (c.idx == 0 && nv) TitleStyle.begin();
                }
                case SEG -> {
                    TitleConfig.particles = c.idx;
                    TitleConfig.save();
                }
                case SWATCH -> {
                    TitleConfig.accentIdx = c.idx;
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
    private void thumb(DrawContext ctx, int i, int x, int y, int w, int h, int acc) {
        int g = TitleGifs.IDS.length;
        if (i >= 1 && i <= g) {
            int gi = i - 1, gw = TitleGifs.W[gi], gh = TitleGifs.H[gi];
            int rw = Math.min(gw, gh * w / h), rh = rw * h / w;
            ctx.drawTexture(TitleGifs.frame(gi, 0), x, y, w, h, (gw - rw) / 2f, (gh - rh) / 2f, rw, rh, gw, gh);
        } else if (bgIds[i].equals("estrellas")) {
            ctx.drawTexture(Identifier.of("snow_menu_anim", "textures/gui/title/bg/f09.png"), x, y, w, h, 0f, 0f, 307, 242, 480, 242);
        } else if (bgIds[i].equals("aleatorio")) {
            ctx.fillGradient(x, y, x + w, y + h, 0xFF7C5CD6, 0xFF2A7CD6);
            ctx.drawText(MinecraftClient.getInstance().textRenderer, "?", x + w / 2 - 2, y + h / 2 - 4, 0xFFFFFFFF, true);
        } else if (bgIds[i].equals("imagen")) {
            ctx.fill(x, y, x + w, y + h, 0xFF3A4252);
            ctx.drawText(MinecraftClient.getInstance().textRenderer, "PNG", x + w / 2 - 9, y + h / 2 - 4, 0xFFBFC8D8, false);
        } else {
            ctx.fillGradient(x, y, x + w, y + h, TitleStyle.shade(acc, 0.38f), TitleStyle.shade(acc, 0.08f));
        }
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        TitleConfig.ensure();
        layout();
        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        int acc = TitleConfig.accent();

        // vista previa en vivo: el fondo y el panel de la izquierda
        TitleStyle.background(ctx, width, height, mx, my);
        int panelW = Math.min(190, (int) (width * 0.30));
        int logoW = panelW - 36, logoX = (panelW - logoW) / 2, logoY = 16;
        TitleStyle.panel(ctx, width, height, panelW, logoX, logoY, logoW);
        int rowH = Math.max(18, Math.min(26, (height - (logoY + logoW * 192 / 512 + 34) - 10) / PREVIEW.length));
        int ry = logoY + logoW * 192 / 512 + 34;
        for (int i = 0; i < PREVIEW.length; i++) {
            boolean hov = mx >= 0 && mx < panelW && my >= ry && my < ry + rowH;
            TitleStyle.row(ctx, 0, ry, panelW, ry + rowH, PREVIEW[i], i == 4 ? 1 : i == PREVIEW.length - 1 ? 2 : 0, hov);
            ry += rowH;
        }
        if (TitleConfig.background.equals("imagen") && !Files.exists(TitleConfig.imageFile()))
            ctx.drawText(tr, "Pon tu imagen (PNG) en: config/snow-menu/fondo.png", panelW + 12, height - 16, 0xFFFFD84A, false);

        float oe = Math.min(1f, (System.currentTimeMillis() - openT) / 450f);
        int shift = (int) ((1f - (1f - (1f - oe) * (1f - oe) * (1f - oe))) * (pW + 20));
        float pulse = (float) (0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 350.0));
        net.minecraft.client.util.math.MatrixStack ms = ctx.getMatrices();
        ms.push();
        ms.translate(shift, 0f, 0f);
        Ui.rbox(ctx, pX, pY, pX + pW, pY + pH, PANEL, LINE);
        ctx.drawText(tr, Text.literal("TEMAS").formatted(Formatting.BOLD), pX + 12, pY + 11, acc, true);
        ctx.fill(pX + 12, pY + 24, pX + pW - 12, pY + 25, LINE);

        ctx.enableScissor(pX + shift, viewTop, pX + pW + shift, viewBot);
        for (Ctl c : ctls) {
            if (c.type == BTN || c.y + c.h < viewTop || c.y > viewBot) continue;
            boolean hov = in(mx, my, c) && my >= viewTop && my < viewBot;
            switch (c.type) {
                case LABEL -> ctx.drawText(tr, Text.literal(c.label).formatted(Formatting.BOLD), c.x, c.y + 2, SUB, false);
                case BG -> {
                    boolean sel = bgIds[c.idx].equals(TitleConfig.background);
                    Ui.rbox(ctx, c.x, c.y, c.x + c.w, c.y + c.h, hov ? 0xC02A3A55 : SLOT, sel ? TitleStyle.lighten(acc) & 0xFFFFFF | ((int) (150 + 105 * pulse) << 24) : LINE);
                    thumb(ctx, c.idx, c.x + 3, c.y + 3, 38, c.h - 6, acc);
                    int tw = c.w - 48;
                    List<net.minecraft.text.OrderedText> ls = tr.wrapLines(Text.literal(c.label), tw);
                    for (int k = 0; k < Math.min(2, ls.size()); k++) ctx.drawText(tr, ls.get(k), c.x + 45, c.y + 7 + k * 10, sel ? 0xFFFFFFFF : TXT, false);
                    if (c.idx == bgIds.length - 2 && !Files.exists(TitleConfig.imageFile())) ctx.drawText(tr, "falta fondo.png", c.x + 45, c.y + 25, 0xFFFFD84A, false);
                }
                case SLIDER, HUE -> {
                    boolean hue = c.type == HUE;
                    int v = hue ? TitleConfig.hue : get(SL_KEYS[c.idx]);
                    int mn = hue ? 0 : SL_MIN[c.idx], mxv = hue ? 359 : SL_MAX[c.idx];
                    ctx.drawText(tr, c.label, c.x, c.y, TXT, false);
                    String vs = hue ? (TitleConfig.accentIdx < 0 ? "activo" : "") : (c.idx == 1 || c.idx == 2 ? v + "%" : String.valueOf(v));
                    ctx.drawText(tr, vs, c.x + c.w - tr.getWidth(vs), c.y, SUB, false);
                    float f = (v - mn) / (float) (mxv - mn);
                    int tx = c.x + (int) (f * c.w);
                    if (hue) {
                        for (int px = 0; px < c.w; px++) ctx.fill(c.x + px, c.y + 16, c.x + px + 1, c.y + 20, TitleConfig.hueColor((int) (px * 359f / c.w)));
                    } else {
                        ctx.fill(c.x, c.y + 16, c.x + c.w, c.y + 20, 0xFF2A3547);
                        ctx.fill(c.x, c.y + 16, tx, c.y + 20, acc);
                    }
                    Ui.rbox(ctx, tx - 3, c.y + 13, tx + 3, c.y + 23, 0xFFFFFFFF, 0xFFFFFFFF);
                }
                case TOGGLE -> {
                    boolean on = TitleConfig.flag(TG_KEYS[c.idx]);
                    ctx.drawText(tr, c.label, c.x, c.y + 5, TXT, false);
                    int sx = c.x + c.w - 26, sy = c.y + 3;
                    Ui.rbox(ctx, sx, sy, sx + 26, sy + 12, on ? acc : 0xFF2A3547, on ? acc : LINE);
                    int kx = on ? sx + 16 : sx + 2;
                    ctx.fill(kx, sy + 2, kx + 8, sy + 10, 0xFFFFFFFF);
                }
                case SEG -> {
                    boolean sel = c.idx == TitleConfig.particles;
                    Ui.rbox(ctx, c.x, c.y, c.x + c.w, c.y + c.h, sel ? acc : (hov ? 0xC02A3A55 : SLOT), sel ? acc : LINE);
                    ctx.drawText(tr, c.label, c.x + (c.w - tr.getWidth(c.label)) / 2, c.y + 6, sel ? DARK : TXT, false);
                }
                case FONT -> {
                    boolean sel = c.idx == TitleConfig.fontIdx;
                    Ui.rbox(ctx, c.x, c.y, c.x + c.w, c.y + c.h, hov ? 0xC02A3A55 : SLOT, sel ? acc : LINE);
                    ctx.drawText(tr, c.label, c.x + 8, c.y + 6, sel ? 0xFFFFFFFF : SUB, false);
                    Text sample = TitleStyle.textWith("Jugar 123", c.idx, false);
                    ctx.drawText(tr, sample, c.x + c.w - 8 - tr.getWidth(sample), c.y + 6, sel ? acc : TXT, false);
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
                }
            }
        }
        ctx.disableScissor();

        for (Ctl c : ctls) {
            if (c.type != BTN) continue;
            boolean hov = in(mx, my, c), main = c.idx == 1;
            int bg = main ? (hov ? TitleStyle.lighten(acc) : acc) : (hov ? 0xC02A3A55 : SLOT);
            Ui.rbox(ctx, c.x, c.y, c.x + c.w, c.y + c.h, bg, main ? bg : (hov ? acc : LINE));
            ctx.drawText(tr, c.label, c.x + (c.w - tr.getWidth(c.label)) / 2, c.y + 6, main ? DARK : TXT, false);
        }
        ms.pop();
    }
}
