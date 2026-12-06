package cc.snow.cosmetics.ui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;

public final class Gfx {
    private final DrawContext ctx;
    private final TextRenderer tr;

    public Gfx(DrawContext ctx, TextRenderer tr) {
        this.ctx = ctx;
        this.tr = tr;
    }

    public DrawContext ctx() {
        return ctx;
    }

    public static volatile long fills;

    public void fill(int x1, int y1, int x2, int y2, int argb) {
        if (x2 > x1 && y2 > y1) { fills++; ctx.fill(x1, y1, x2, y2, argb); }
    }

    public void text(String s, int x, int y, int argb) {
        put(styled(s), x, y, argb);
    }

    private void put(Text t, int x, int y, int argb) {
        ctx.drawText(tr, t, x, y, argb, false);
    }

    public int width(String s) {
        return tr.getWidth(styled(s));
    }

    public void push(int x, int y, float scale) {
        cc.snow.cosmetics.V.push(ctx, x, y, scale);
    }

    public void pop() {
        cc.snow.cosmetics.V.pop(ctx);
    }

    public static float zoom = 1f;
    private static final String[] FONTS = {"ui", "ui_b", "ui_s", "ui_sb", "ic1", "ic2"};
    private static final Style[] STYLES = new Style[FONTS.length * 9];

    private static int over() {
        MinecraftClient c = MinecraftClient.getInstance();
        double s = c == null || c.getWindow() == null ? 2 : c.getWindow().getScaleFactor();
        return Math.max(1, Math.min(8, (int) Math.round(s * zoom)));
    }

    private static Style st(int kind) {
        int i = kind * 9 + over();
        Style s = STYLES[i];
        if (s == null) {
            Identifier f = Identifier.of("snow_cosmetics", FONTS[kind] + "_o" + (i % 9));
            s = STYLES[i] = Style.EMPTY.withFont(f);
        }
        return s;
    }
    public static final int IC1 = 10, IC2 = 22;
    private boolean bold, small;

    public boolean isBold() {
        return bold;
    }

    public void bold(boolean b) {
        bold = b;
    }

    public void small(boolean s) {
        small = s;
    }

    @SuppressWarnings("unchecked")
    private static final java.util.HashMap<String, Text>[] CACHE = new java.util.HashMap[36];

    private Identifier font;

    public void textT(Text t, int x, int y, int argb) {
        put(t, x, y, argb);
    }

    public int widthT(Text t) {
        return tr.getWidth(t);
    }

    public static Text colored(String s, Identifier f, int argb) {
        return Text.literal(s).setStyle(Style.EMPTY.withFont(f).withColor(argb & 0xFFFFFF));
    }

    public static Text fontText(String s, Identifier f) {
        return Text.literal(s).setStyle(Style.EMPTY.withFont(f));
    }

    public void font(Identifier f) {
        font = f;
    }

    private Text styled(String s) {
        if (font != null) return Text.literal(s).setStyle(Style.EMPTY.withFont(font));
        int ci = ((bold ? 1 : 0) + (small ? 2 : 0)) * 9 + over();
        java.util.HashMap<String, Text> c = CACHE[ci];
        if (c == null) c = CACHE[ci] = new java.util.HashMap<>();
        Text t = c.get(s);
        if (t == null) {
            if (c.size() >= 2048) c.clear();
            t = build(s);
            c.put(s, t);
        }
        return t;
    }

    private Text build(String s) {
        Style st = st((bold ? 1 : 0) + (small ? 2 : 0));
        boolean special = false;
        for (int i = 0; i < s.length() && !special; i++) {
            char c = s.charAt(i);
            special = c == '\u2665' || c == '\u221e' || c == '\u2605';
        }
        if (!special) return Text.literal(s).setStyle(st);
        MutableText out = Text.empty();
        StringBuilder run = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            String g = c == '\u2665' ? Glyphs.of("heart") : c == '\u221e' ? Glyphs.of("infinity") : c == '\u2605' ? Glyphs.of("star") : null;
            if (g == null) {
                run.append(c);
                continue;
            }
            if (run.length() > 0) out.append(Text.literal(run.toString()).setStyle(st));
            run.setLength(0);
            out.append(Text.literal(g).setStyle(st(4)));
        }
        if (run.length() > 0) out.append(Text.literal(run.toString()).setStyle(st));
        return out;
    }

    public void icon(String glyph, boolean big, int cx, int cy, int argb) {
        Text t = Text.literal(glyph).setStyle(st(big ? 5 : 4));
        int size = big ? IC2 : IC1;
        put(t, cx - tr.getWidth(t) / 2, Math.round(cy - 7 + 0.375f * size), argb);
    }

    public void tex(Identifier id, int x, int y, int w, int tw, int th) {
        push(x, y, w / (float) tw);
        cc.snow.cosmetics.V.tex(ctx, id, 0, 0, 0f, 0f, tw, th, tw, th);
        pop();
    }

    public void region(Identifier id, int x, int y, int dw, int u, int v, int rw, int rh, int tw, int th) {
        push(x, y, dw / (float) rw);
        cc.snow.cosmetics.V.tex(ctx, id, 0, 0, (float) u, (float) v, rw, rh, tw, th);
        pop();
    }

    public boolean preview(int x1, int y1, int x2, int y2, int mx, int my) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null) return false;
        InventoryScreen.drawEntity(ctx, x1, y1, x2, y2, Math.min(70, (y2 - y1) / 3), 0.0625f, mx, my, client.player);
        return true;
    }

    public static void click(float pitch) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c != null) cc.snow.cosmetics.V.sound(SoundEvents.UI_BUTTON_CLICK, pitch, 0.7f);
    }

    public static int mix(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int aa = (a >>> 24) & 255, ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int ba = (b >>> 24) & 255, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return ((int) (aa + (ba - aa) * t) << 24) | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    public static int alpha(int rgb, int a) {
        return (Math.max(0, Math.min(255, a)) << 24) | (rgb & 0xFFFFFF);
    }
}
