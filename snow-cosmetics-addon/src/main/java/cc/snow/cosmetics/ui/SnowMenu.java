package cc.snow.cosmetics.ui;

import cc.snow.cosmetics.Catalog;
import cc.snow.cosmetics.Config;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class SnowMenu {
    private enum View {HUB, MODS, EMOTES, COSMETICS, SETTINGS, EDIT}

    private record Hit(int x1, int y1, int x2, int y2, Runnable action) {
    }

    private record Cos(String id, String slot, String name, String desc, boolean custom) {
    }

    private static final int HEADER = 28, FOOT = 14, TW = 98, GAP = 6, DW = 160, TOP = 24, PADB = 8;
    private static final int WHITE = 0xFFFFFFFF, SUB = 0xFF8B949E, TXT = 0xFFE6EDF5, LINE = 0xFF2A3342, GOLD = 0xFFFFB23D;
    private static final int OK = 0xFF27AE60, BAD = 0xFFC0392B;
    private static final String[][] TABS = {{"MODS", "mods", "cubes"}, {"EMOTES", "emotes", "run"}, {"COSMÉTICOS", "cosmetics", "shirt"}, {"AJUSTES", "settings", "gear"}};
    private static final String[][] MOD_CHIPS_SHORT = {{"all", "TODOS", "2F6FD6"}, {"new", "NUEVO", "2A9D4A"}, {"hud", "HUD", "1F8AA8"}, {"combat", "COMBATE", "B8352B"}, {"tweaks", "AJUSTES", "B57A1C"}, {"fav", "★", "8A4FD1"}};
    private static final String[][] MOD_CHIPS = {{"all", "TODOS", "2F6FD6"}, {"new", "NUEVO", "2A9D4A"}, {"hud", "HUD", "1F8AA8"}, {"combat", "COMBATE", "B8352B"}, {"tweaks", "AJUSTES", "B57A1C"}, {"fav", "\u2605 FAVORITOS", "8A4FD1"}};
    private static final String[][] EMO_CHIPS = {{"all", "TODOS", "2F6FD6"}, {"new", "NUEVO", "2A9D4A"}, {"saludo", "SALUDOS", "2F6FD6"}, {"baile", "BAILES", "8A4FD1"}, {"accion", "ACCIÓN", "B57A1C"}};
    private static final String[][] SLOTS = {{"all", "Todos", "star"}, {"cape", "Capas", "flag"}, {"wings", "Alas", "feather"}, {"hat", "Sombreros", "hat"}, {"aura", "Auras", "sun"}, {"pet", "Mascotas", "dragon"}};
    private static final String[] SET_ICONS = {"gear", "eye", "shirt"};

    private View view = View.HUB;
    private int W, H, mx, my, px, py, pw, ph;
    private final List<Hit> hits = new ArrayList<>();
    private long lastNs = System.nanoTime();
    private float time;
    private String hint = "";
    private String toast = "";
    private float toastT;

    private String modFilter = "all", drawerMod;
    private String modQuery = "";

    private static String norm(String t) {
        return java.text.Normalizer.normalize(t.toLowerCase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    public boolean typed(String txt) {
        if (view != View.MODS || txt == null) return false;
        for (char c : txt.toCharArray()) if (c >= ' ' && c != 127 && modQuery.length() < 24) modQuery += c;
        modScroll = 0;
        return true;
    }

    private String keyWait;

    static String keyName(int code) {
        try {
            return net.minecraft.client.util.InputUtil.Type.KEYSYM.createFromCode(code).getLocalizedText().getString().toUpperCase(java.util.Locale.ROOT);
        } catch (Exception e) {
            return "TECLA " + code;
        }
    }

    public boolean key(int code) {
        if (keyWait != null) {
            String[] k = keyWait.split("\\|", 2);
            keyWait = null;
            if (code != 256) {
                ClientConfig.mod(k[0]).o.put(k[1], String.valueOf(code));
                ClientConfig.save();
                toast("Tecla: " + keyName(code));
            }
            return true;
        }
        if (view != View.MODS) return false;
        if (code == 259 && !modQuery.isEmpty()) {
            modQuery = modQuery.substring(0, modQuery.length() - 1);
            modScroll = 0;
            return true;
        }
        return false;
    }
    private int modScroll, emoScroll, cosScroll, setScroll, emoSel, setGroup;
    private int drawerScroll, dX, dY, dW, dH;
    private String emoFilter = "all", emoPreview = "";
    private float emoPreviewT;
    private String cosSlot = "all", cosFilter = "all";
    private final Map<String, String> trying = new HashMap<>();
    private final Map<String, String> tryOrig = new HashMap<>();
    private final float[][] flakes = new float[90][4];
    private final Map<String, Float> anims = new HashMap<>();
    private float dt, viewT, openT, drawerT, pitch = 1f;
    private int curTW = TW;
    private String grabbed;
    private boolean snap = true;
    private int grabDx, grabDy;

    private static float clamp01(float t) {
        return Math.max(0f, Math.min(1f, t));
    }

    private static float ease(float t) {
        t = clamp01(t);
        return 1f - (1f - t) * (1f - t) * (1f - t);
    }

    private float anim(String key, float target) {
        float v = anims.getOrDefault(key, target);
        v += (target - v) * Math.min(1f, dt * 14f);
        if (Math.abs(target - v) < 0.01f) v = target;
        anims.put(key, v);
        return v;
    }

    private void setView(View v) {
        if (view == View.HUB && v != View.HUB) openT = 0;
        viewT = 0;
        view = v;
    }

    private void setDrawer(String id) {
        if (id != null && !id.equals(drawerMod)) {
            drawerT = 0;
            drawerScroll = 0;
        }
        drawerMod = id;
    }

    public SnowMenu() {
        java.util.Random r = new java.util.Random(7);
        for (float[] f : flakes) {
            f[0] = r.nextFloat();
            f[1] = r.nextFloat();
            f[2] = 0.02f + r.nextFloat() * 0.05f;
            f[3] = r.nextFloat() - 0.5f;
        }
    }

    public void open(String tab) {
        view = switch (tab == null ? "" : tab) {
            case "mods" -> View.MODS;
            case "emotes" -> View.EMOTES;
            case "cosmetics" -> View.COSMETICS;
            case "settings" -> View.SETTINGS;
            case "hud" -> View.EDIT;
            default -> View.HUB;
        };
        viewT = 0;
        openT = 0;
    }

    public void resize(int w, int h) {
        W = w;
        H = h;
    }

    private float zoom = 1f;

    public float zoom() {
        return zoom;
    }

    public void frame(int w, int h) {
        float z = 1f;
        net.minecraft.client.MinecraftClient c = net.minecraft.client.MinecraftClient.getInstance();
        if (view != View.EDIT && c != null && c.getWindow() != null) {
            double s = c.getWindow().getScaleFactor();
            int k = (int) Math.floor(s * Math.min(w / 640f, h / 360f) + 1e-3);
            z = Math.max(1f, (float) (k / s));
        }
        zoom = z;
        resize(Math.round(w / z), Math.round(h / z));
    }

    public boolean back() {
        if (view == View.MODS && drawerMod == null && !modQuery.isEmpty()) {
            modQuery = "";
            modScroll = 0;
            return true;
        }
        if (drawerMod != null) {
            drawerMod = null;
            return true;
        }
        if (view == View.EDIT) {
            grabbed = null;
            ClientConfig.save();
            setView(View.MODS);
            return true;
        }
        if (view != View.HUB) {
            setView(View.HUB);
            return true;
        }
        return false;
    }

    public void onClose() {
        restoreTry();
        ClientConfig.save();
    }

    public void scroll(double amt) {
        int d = amt > 0 ? -1 : 1;
        if (drawerMod != null && mx >= dX && mx < dX + dW && my >= dY && my < dY + dH) {
            drawerScroll = Math.max(0, drawerScroll + d);
            return;
        }
        switch (view) {
            case MODS -> modScroll = Math.max(0, modScroll + d);
            case EMOTES -> emoScroll = Math.max(0, emoScroll + d);
            case COSMETICS -> cosScroll = Math.max(0, cosScroll + d);
            case SETTINGS -> setScroll = Math.max(0, setScroll + d);
            default -> {
            }
        }
    }

    public boolean click(int x, int y, int button) {
        mx = x;
        my = y;
        if (button != 0) return false;
        if (view == View.EDIT && grabbed != null) {
            grabbed = null;
            ClientConfig.save();
            if (ClientConfig.bool("sounds")) Gfx.click(0.8f);
            return true;
        }
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (x >= h.x1 && x < h.x2 && y >= h.y1 && y < h.y2) {
                h.action.run();
                if (ClientConfig.bool("sounds")) Gfx.click(pitch);
                pitch = 1f;
                return true;
            }
        }
        return false;
    }

    private int acc() {
        return switch (ClientConfig.setting("accent")) {
            case "Violeta" -> 0xFFA78BFA;
            case "Rosa" -> 0xFFFF69B4;
            case "Verde" -> 0xFF48FF8C;
            case "Naranja" -> 0xFFFFA63C;
            default -> 0xFF00F2FE;
        };
    }

    private int accA(int a) {
        return Gfx.alpha(acc(), a);
    }

    private boolean hover(int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void hit(int x, int y, int w, int h, Runnable r) {
        hits.add(new Hit(x, y, x + w, y + h, r));
    }

    private void centered(Gfx g, String s, int cx, int y, int col) {
        g.text(s, cx - g.width(s) / 2, y, col);
    }

    private void spacedFit(Gfx g, String s, int cx, int y, int col, int maxW) {
        if (!s.equals(s.toUpperCase()) || Fx.spacedWidth(g, s, 1, g.isBold()) > maxW) centered(g, fit(g, s, maxW), cx, y, col);
        else Fx.spacedCentered(g, s, cx, y, col, 1, g.isBold());
    }

    private String fit(Gfx g, String s, int maxW) {
        return Fx.fit(g, s, maxW);
    }

    private static int rgb(String hex) {
        return 0xFF000000 | Integer.parseInt(hex, 16);
    }

    private static int lighten(int c, float t) {
        return Gfx.mix(c, WHITE, t);
    }

    private static int darken(int c, float t) {
        return Gfx.mix(c, 0xFF000000, t);
    }

    private void button(Gfx g, int x, int y, int w, int h, String label, int bg, int fg, Runnable r) {
        buttonI(g, x, y, w, h, null, label, bg, fg, r);
    }

    private void buttonI(Gfx g, int x, int y, int w, int h, String icon, String label, int bg, int fg, Runnable r) {
        g.bold(true);
        g.small(true);
        float hv = anim("b" + x + "," + y + "," + w, hover(x, y, w, h) ? 1f : 0f);
        int top = Gfx.mix(lighten(bg, 0.10f), lighten(bg, 0.28f), hv), bot = Gfx.mix(darken(bg, 0.12f), bg, hv);
        Fx.rr(g, x, y, w, h, 3, Gfx.mix(darken(bg, 0.55f), acc(), hv * 0.7f));
        Fx.rrg(g, x + 1, y + 1, w - 2, h - 2, 2, top, bot);
        int ty = y + (h - 8) / 2;
        java.util.List<String> two = icon == null && h >= 20 && g.width(label) > w - 8 ? Fx.wrap(g, label, w - 8, 2) : null;
        if (two != null && two.size() > 1) {
            int t0 = y + (h - 8 * two.size()) / 2;
            for (int i = 0; i < two.size(); i++) centered(g, two.get(i), x + w / 2, t0 + i * 8, fg);
        } else if (icon != null) {
            int tw = g.width(label) + 12;
            Icons.draw(g, icon, x + (w - tw) / 2 + 5, y + h / 2, 1, fg);
            g.text(fit(g, label, w - 18), x + (w - tw) / 2 + 12, ty, fg);
        } else spacedFit(g, label, x + w / 2, ty, fg, w - 4);
        g.bold(false);
        g.small(false);
        hit(x, y, w, h, r);
    }

    private void toast(String s) {
        toast = s;
        toastT = 2.2f;
    }

    private void toggleSwitch(Gfx g, int x, int y, boolean on, Runnable r) {
        boolean hv = hover(x - 2, y - 2, 28, 16);
        float a = anim("sw" + x + "," + y, on ? 1f : 0f);
        if (a > 0.05f) Fx.glow(g, x, y, 24, 12, 6, acc() & 0xFFFFFF, (int) (34 * a), 2);
        Fx.rr(g, x, y, 24, 12, 6, Gfx.mix(0xFF2E3846, acc(), a));
        if (hv) Fx.rr(g, x, y, 24, 12, 6, 0x22FFFFFF);
        int kx = x + 2 + Math.round(a * 12);
        Fx.rr(g, kx, y + 2, 8, 8, 4, Gfx.mix(0xFFD8DEE6, WHITE, a));
        hit(x - 2, y - 2, 28, 16, () -> {
            pitch = on ? 0.75f : 1.3f;
            r.run();
        });
    }

    private void slider(Gfx g, int x, int y, int w, int val, int min, int max, java.util.function.IntConsumer set) {
        int fw = Math.max(0, Math.min(w, w * (val - min) / Math.max(1, max - min)));
        Fx.rr(g, x, y, w, 4, 2, 0xFF28313F);
        if (fw > 1) {
            Fx.rr(g, x, y, fw, 4, 2, Gfx.mix(0xFF4FACFE, acc(), 0.6f));
            Fx.glow(g, x, y, fw, 4, 2, acc() & 0xFFFFFF, 26, 2);
        }
        boolean hv = hover(x - 3, y - 5, w + 6, 14);
        int kr = hv ? 5 : 4;
        Fx.rr(g, x + fw - kr, y + 2 - kr, kr * 2, kr * 2, kr, hv ? WHITE : 0xFFE8EEF5);
        Fx.rr(g, x + fw - 2, y, 4, 4, 2, acc());
        hit(x - 3, y - 5, w + 6, 14, () -> {
            int nv = min + Math.round((mx - x) / (float) w * (max - min));
            set.accept(Math.max(min, Math.min(max, nv)));
        });
    }

    private void scrollbar(Gfx g, int x, int y, int h, int scroll, int vis, int total) {
        if (total <= vis) return;
        Fx.rr(g, x, y, 4, h, 2, 0xFF1B2230);
        int th = Math.max(10, h * vis / total);
        int ty = y + (h - th) * scroll / Math.max(1, total - vis);
        Fx.rr(g, x, ty, 4, th, 2, acc());
    }

    private void spacedTitle(Gfx g, String s, int x, int y) {
        g.small(true);
        Fx.spaced(g, s, x, y, SUB, 1);
        g.small(false);
    }

    private boolean compact() {
        return H < 300;
    }

    private int tileH() {
        return compact() ? 86 : 102;
    }

    public void render(Gfx g, int mouseX, int mouseY) {
        mx = mouseX;
        my = mouseY;
        hits.clear();
        hint = "";
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastNs) / 1e9f);
        lastNs = now;
        time += dt;
        this.dt = dt;
        viewT += dt;
        openT += dt;
        drawerT += dt;
        if (emoPreviewT > 0) emoPreviewT -= dt;
        if (toastT > 0) toastT -= dt;
        boolean calm = ClientConfig.bool("reduceAnim");

        if (view != View.EDIT) backdrop(g, calm);
        if (view == View.HUB) hub(g);
        else if (view == View.EDIT) editor(g);
        else panel(g);
        if (toastT > 0) {
            int w = g.width(toast) + 26, x = (W - w) / 2, y = H - 30 + Math.round((1f - Math.min(ease((2.2f - toastT) / 0.2f), ease(toastT / 0.25f))) * 16);
            Fx.shadow(g, x, y, w, 18, 5, 3, 120);
            Fx.rr(g, x, y, w, 18, 5, accA(0xC0));
            Fx.rr(g, x + 1, y + 1, w - 2, 16, 4, 0xF2101826);
            g.bold(true);
            g.text(toast, x + 13, y + 5, WHITE);
            g.bold(false);
        }
    }

    private void backdrop(Gfx g, boolean calm) {
        float k = Math.max(0.3f, ClientConfig.num("bgop") / 100f);
        Fx.vgrad(g, 0, 0, W, H, Gfx.alpha(0x101A2B, (int) (255 * k * 0.88f)), Gfx.alpha(0x04060C, (int) (255 * k * 0.96f)));
        float pulse = calm ? 0f : (float) Math.sin(time * 1.2f) * 0.5f + 0.5f;
        Fx.radial(g, W / 2, view == View.HUB ? H * 2 / 5 : H / 2, Math.round(W * 0.42f), Math.round(H * 0.5f), acc() & 0xFFFFFF, 20 + (int) (pulse * 6), 7);
        if (ClientConfig.bool("snow") && !calm) {
            for (float[] f : flakes) {
                f[1] += f[2] * dt;
                f[0] += f[3] * 0.01f * dt;
                if (f[1] > 1) {
                    f[1] = 0;
                    f[0] = (f[0] + 1.37f) % 1f;
                }
                int sx = (int) (((f[0] % 1f + 1f) % 1f) * W), sy = (int) (f[1] * H);
                int big = f[2] > 0.06f ? 2 : 1;
                int a = 0x66 + (int) (0x55 * (0.5f + 0.5f * Math.sin(time * 2f + f[0] * 40f)));
                g.fill(sx, sy, sx + big, sy + big, Gfx.alpha(0xFFFFFF, a));
                if (big == 2 && f[2] > 0.065f) {
                    g.fill(sx - 1, sy, sx + 3, sy + 1, Gfx.alpha(0xCFEFFF, 0x30));
                    g.fill(sx, sy - 1, sx + 1, sy + 3, Gfx.alpha(0xCFEFFF, 0x30));
                }
            }
        }
    }

    private void hub(Gfx g) {
        boolean calm = ClientConfig.bool("reduceAnim");
        int a = acc();
        int lh = Math.max(46, Math.min(104, H / 3)), lw = Logo.widthFor(lh);
        int btnH = 46, rowH = btnH + 12;
        int total = lh + 10 + 22 + 14 + rowH + 12 + 26;
        int top = Math.max(6, (H - total) / 2 - 8), lx = (W - lw) / 2;
        float intro = ease(openT / 0.5f);
        top += Math.round((1f - intro) * 12);
        int bob = calm ? 0 : Math.round((float) Math.sin(time * 1.6f) * 2f);

        Fx.radial(g, W / 2, top + lh / 2 + bob, lw + 36, lh / 2 + 22, a & 0xFFFFFF, 34 + (calm ? 0 : (int) ((Math.sin(time * 1.6f) + 1f) * 8)), 8);
        Logo.draw(g, lx, top + bob, lh, a, time, !calm);

        int y = top + lh + 10;
        Fx.spacedCentered(g, "SNOW CLIENT", W / 2, y, WHITE, 4);
        g.small(true);
        Fx.spacedCentered(g, "MENÚ UNIVERSAL", W / 2, y + 12, SUB, 1, false);
        g.small(false);
        y += 28;

        String[] labels = {"EMOTES", "COSMÉTICOS"};
        g.small(true);
        int sw1 = Math.max(64, Fx.spacedWidth(g, labels[0], 1) + 16), sw3 = Math.max(64, Fx.spacedWidth(g, labels[1], 1) + 16), mw = 110, gp = 6;
        g.small(false);
        int rw = sw1 + mw + sw3 + gp * 2 + 12, rx = (W - rw) / 2;
        Fx.shadow(g, rx, y, rw, rowH, 7, 4, 150);
        Fx.rr(g, rx, y, rw, rowH, 7, 0x1CFFFFFF);
        Fx.rr(g, rx + 1, y + 1, rw - 2, rowH - 2, 6, 0xC00A0F1A);
        int bx = rx + 6, by = y + 6;
        hubBtn(g, bx, by, sw1, btnH, "run", labels[0], false, View.EMOTES, 0);
        hubBtn(g, bx + sw1 + gp, by, mw, btnH, "cubes", "MODS", true, View.MODS, 1);
        hubBtn(g, bx + sw1 + mw + gp * 2, by, sw3, btnH, "shirt", labels[1], false, View.COSMETICS, 2);

        int gy = y + rowH + 10, gs = 26, gx = (W - gs) / 2;
        boolean hv = hover(gx, gy, gs, gs);
        float h = anim("gear", hv ? 1f : 0f);
        if (h > 0.02f) Fx.glow(g, gx, gy, gs, gs, 13, a & 0xFFFFFF, (int) (40 * h), 3);
        Fx.rr(g, gx, gy, gs, gs, 13, Gfx.mix(0xFF2A3342, a, h));
        Fx.rrg(g, gx + 1, gy + 1, gs - 2, gs - 2, 12, Gfx.mix(0xFF1B2433, 0xFF223044, h), Gfx.mix(0xFF111826, 0xFF182235, h));
        Icons.draw(g, "gear", gx + gs / 2, gy + gs / 2, 1, Gfx.mix(SUB, a, h));
        hit(gx, gy, gs, gs, () -> {
            pitch = 1.15f;
            setView(View.SETTINGS);
        });
        if (hv) hint = "";
        if (ClientConfig.bool("tutorial")) {
            String s1 = "Pulsa ", s2 = "K", s3 = " dentro del juego para abrir este menú";
            g.small(true);
            g.bold(true);
            int w2 = g.width(s2);
            g.bold(false);
            int w1 = g.width(s1), tw = w1 + w2 + g.width(s3), tx = (W - tw) / 2, ty = H - 22;
            g.text(s1, tx, ty, 0xFF8B949E);
            g.bold(true);
            g.text(s2, tx + w1, ty, a);
            g.bold(false);
            g.text(s3, tx + w1 + w2, ty, 0xFF8B949E);
            centered(g, "Disponible en Minecraft 1.19 \u2192 1.21.x (Fabric)", W / 2, ty + 10, 0xFF4F5968);
            g.small(false);
        }
    }

    private void hubBtn(Gfx g, int x, int y, int w, int h, String icon, String label, boolean main, View v, int n) {
        boolean hv = hover(x, y, w, h);
        float t = anim("hub" + label, hv ? 1f : 0f);
        float intro = ease((openT - 0.12f - n * 0.08f) / 0.4f);
        y -= Math.round(t * 3);
        y += Math.round((1f - intro) * 10);
        int a = acc();
        float pulse = main && !ClientConfig.bool("reduceAnim") ? (float) (Math.sin(time * 2.1f) * 0.5f + 0.5f) : 0f;
        if (main) Fx.glow(g, x, y, w, h, 8, a & 0xFFFFFF, 14 + (int) (pulse * 16) + (int) (t * 16), 4);
        else if (t > 0.02f) Fx.glow(g, x, y, w, h, 8, a & 0xFFFFFF, (int) (30 * t), 3);
        int border = main ? Gfx.mix(Gfx.mix(0xFF1B3946, a, 0.55f), a, t) : Gfx.mix(0xFF2A3342, a, t);
        Fx.rr(g, x, y, w, h, 8, border);
        int c1 = main ? Gfx.mix(Gfx.mix(0xFF10202C, a, 0.26f), a, t * 0.2f) : Gfx.mix(0xFF18202D, 0xFF223044, t);
        int c2 = main ? Gfx.mix(0xFF0E1620, a, 0.07f + t * 0.08f) : Gfx.mix(0xFF111824, 0xFF182235, t);
        Fx.rrg(g, x + 1, y + 1, w - 2, h - 2, 7, c1, c2);
        int fg = main ? WHITE : Gfx.mix(SUB, a, t);
        if (main) {
            int tw = Fx.spacedWidth(g, label, 3) + 22;
            int ix = x + (w - tw) / 2 + 9;
            Icons.draw(g, icon, ix, y + h / 2, 2, WHITE);
            Fx.spaced(g, label, ix + 15, y + h / 2 - 4, WHITE, 3);
        } else {
            Icons.draw(g, icon, x + w / 2, y + 17, 2, Gfx.mix(0xFFE6EDF5, a, t));
            g.small(true);
            Fx.spacedCentered(g, label, x + w / 2, y + h - 13, fg, 1);
            g.small(false);
        }
        hit(x, y, w, h, () -> {
            pitch = 1.15f;
            setView(v);
        });
    }

    private int panelRows() {
        int th = tileH();
        int over = HEADER + 1 + FOOT + TOP + PADB;
        return Math.max(1, Math.min(3, (H - 10 - over + GAP) / (th + GAP)));
    }

    private void panel(Gfx g) {
        int th = tileH();
        int over = HEADER + 1 + FOOT + TOP + PADB;
        pw = Math.min(W - 10, 650);
        ph = Math.min(H - 6, over + panelRows() * (th + GAP) - GAP);
        px = (W - pw) / 2;
        float oe = ease(openT / 0.28f);
        py = (H - ph) / 2 + Math.round((1f - oe) * 16);
        int a = acc();

        Fx.shadow(g, px, py, pw, ph, 8, 6, 170);
        Fx.rr(g, px - 1, py - 1, pw + 2, ph + 2, 8, Gfx.mix(0xFF2B3546, a, 0.18f));
        Fx.rrg(g, px, py, pw, HEADER, 7, 0xFF0F1622, 0xFF0A0F18, true, false);
        Fx.vgrad(g, px, py + HEADER, pw, ph - HEADER - FOOT, 0xF4121A29, 0xF40B101A);
        Fx.rrg(g, px, py + ph - FOOT, pw, FOOT, 7, 0xFF0A0F18, 0xFF080C14, false, true);
        g.fill(px, py + HEADER, px + pw, py + HEADER + 1, 0xFF1F2837);
        Fx.hgrad(g, px + pw / 4, py + HEADER, pw / 2, 1, Gfx.alpha(a & 0xFFFFFF, 0), accA(0x90));
        Fx.hgrad(g, px + pw / 2, py + HEADER, pw / 4, 1, accA(0x90), Gfx.alpha(a & 0xFFFFFF, 0));

        int lw = Logo.widthFor(20);
        Logo.draw(g, px + 10, py + 4, 20, a, time, !ClientConfig.bool("reduceAnim"));
        Fx.spaced(g, "SNOW", px + 16 + lw, py + (HEADER - 8) / 2, WHITE, 2);

        View[] vs = {View.MODS, View.EMOTES, View.COSMETICS, View.SETTINGS};
        g.small(true);
        int total = -5;
        int[] tws = new int[TABS.length];
        for (int i = 0; i < TABS.length; i++) {
            tws[i] = Fx.spacedWidth(g, TABS[i][0], 1) + 28;
            total += tws[i] + 5;
        }
        int x = Math.max(px + 24 + lw + 44, px + (pw - total) / 2);
        for (int i = 0; i < TABS.length; i++) {
            int w = tws[i];
            boolean on = view == vs[i];
            final View target = vs[i];
            int ty = py + 5, tH = HEADER - 10;
            boolean hv = hover(x, ty, w, tH);
            float ta = anim("tab" + i, on ? 1f : hv ? 0.4f : 0f);
            if (ta > 0.3f) Fx.glow(g, x, ty, w, tH, 4, a & 0xFFFFFF, (int) (22 * ta), 3);
            Fx.rr(g, x, ty, w, tH, 4, Gfx.mix(0xFF262F3E, a, ta));
            Fx.rrg(g, x + 1, ty + 1, w - 2, tH - 2, 3, Gfx.mix(0xFF18202D, Gfx.mix(0xFF0E1B26, a, 0.2f), ta), Gfx.mix(0xFF111824, Gfx.mix(0xFF0A141D, a, 0.1f), ta));
            Fx.spaced(g, TABS[i][0], x + 14, ty + (tH - 8) / 2, ta > 0.6f ? a : Gfx.mix(0xFFB4BCC8, WHITE, ta), 1);
            hit(x, ty, w, tH, () -> {
                pitch = 1.15f;
                setView(target);
                drawerMod = null;
            });
            x += w + 5;
        }
        g.small(false);
        int cx = px + pw - 24, cy = py + 5;
        boolean chv = hover(cx, cy, 18, 18);
        float cc = anim("close", chv ? 1f : 0f);
        Fx.rr(g, cx, cy, 18, 18, 4, Gfx.mix(0xFF262F3E, 0xFFFF4757, cc));
        Fx.rrg(g, cx + 1, cy + 1, 16, 16, 3, Gfx.mix(0xFF18202D, 0xFFE0414F, cc), Gfx.mix(0xFF111824, 0xFFB5303D, cc));
        Icons.draw(g, "close", cx + 9, cy + 9, 1, Gfx.mix(SUB, WHITE, cc));
        hit(cx, cy, 18, 18, () -> {
            pitch = 0.8f;
            setView(View.HUB);
        });

        int bx = px, by = py + HEADER + 1, bw = pw, bh = ph - HEADER - 1 - FOOT;
        switch (view) {
            case MODS -> mods(g, bx, by, bw, bh);
            case EMOTES -> emotes(g, bx, by, bw, bh);
            case COSMETICS -> cosmetics(g, bx, by, bw, bh);
            case SETTINGS -> settings(g, bx, by, bw, bh);
            default -> {
            }
        }
        float ve = ease(viewT / 0.2f);
        if (ve < 1f) Fx.vgrad(g, px, by, pw, bh, Gfx.alpha(0x0E131F, (int) ((1f - ve) * 235)), Gfx.alpha(0x0E131F, (int) ((1f - ve) * 235)));
        g.fill(px, py + ph - FOOT, px + pw, py + ph - FOOT + 1, 0xFF1B2332);
        g.small(true);
        if (!hint.isEmpty()) {
            Icons.draw(g, "snow", px + 12, py + ph - FOOT / 2, 1, accA(0xB0));
            g.text(fit(g, hint, pw - 150), px + 22, py + ph - FOOT + 3, SUB);
        } else Fx.spaced(g, "SNOW CLIENT", px + 10, py + ph - FOOT + 3, 0xFF4A5565, 1);
        String r = "ESC · volver";
        g.text(r, px + pw - 10 - g.width(r), py + ph - FOOT + 3, 0xFF4A5565);
        g.small(false);
        if (oe < 1f) Fx.rr(g, px - 1, py - 1, pw + 2, ph + 2, 8, Gfx.alpha(0x050811, (int) ((1f - oe) * 255)));
    }

    private int chipsWidth(Gfx g, String[][] defs) {
        return chipsWidth(g, defs, 1, 14);
    }

    private int chipsWidth(Gfx g, String[][] defs, int sp, int pad) {
        g.bold(true);
        g.small(true);
        int w = 0;
        for (String[] d : defs) w += Fx.spacedWidth(g, d[1], sp, true) + pad + 4;
        g.bold(false);
        g.small(false);
        return w;
    }

    private void chips(Gfx g, int x, int y, String[][] defs, String cur, java.util.function.Consumer<String> set) {
        chips(g, x, y, defs, cur, set, Integer.MAX_VALUE);
    }

    private void chips(Gfx g, int x, int y, String[][] defs, String cur, java.util.function.Consumer<String> set, int maxW) {
        int sp = 1, pad = 14;
        if (chipsWidth(g, defs, 1, 14) > maxW) {
            sp = 0;
            pad = 8;
        }
        g.bold(true);
        g.small(true);
        for (String[] d : defs) {
            int w = Fx.spacedWidth(g, d[1], sp, true) + pad;
            boolean on = d[0].equals(cur);
            boolean hv = hover(x, y, w, 14);
            int c = rgb(d[2]);
            float t = anim("chip" + d[0] + d[1], on ? 1f : hv ? 0.6f : 0f);
            if (on) Fx.glow(g, x, y, w, 14, 4, c & 0xFFFFFF, 28, 2);
            Fx.rrg(g, x, y, w, 14, 3, Gfx.mix(darken(c, 0.62f), lighten(c, 0.1f), t), Gfx.mix(darken(c, 0.72f), darken(c, 0.12f), t));
            if (on) Fx.hgrad(g, x + 3, y + 12, w - 6, 1, 0x55FFFFFF, 0xAAFFFFFF);
            Fx.spacedCentered(g, d[1], x + w / 2, y + 3, Gfx.mix(0xFF9AA3B0, WHITE, t), sp, true);
            final String key = d[0];
            hit(x, y, w, 14, () -> {
                viewT = 0.12f;
                set.accept(key);
            });
            x += w + 4;
        }
        g.bold(false);
        g.small(false);
    }

    private void sideBg(Gfx g, int bx, int by, int sw, int bh) {
        Fx.vgrad(g, bx, by, sw, bh, 0x70080C14, 0x90060910);
        g.fill(bx + sw, by, bx + sw + 1, by + bh, 0xFF1B2332);
    }

    private void sideBtn(Gfx g, int x, int y, int w, String label, String icon, boolean on, Runnable r) {
        boolean hv = hover(x, y, w, 16);
        float t = anim("sb" + x + "," + y + label, on ? 1f : hv ? 0.45f : 0f);
        if (t > 0.01f) {
            Fx.rrg(g, x, y, w, 16, 3, Gfx.mix(0xFF141B27, Gfx.mix(0xFF0F2430, acc(), 0.24f), t), Gfx.mix(0xFF111722, Gfx.mix(0xFF0B1822, acc(), 0.1f), t));
        } else Fx.rrg(g, x, y, w, 16, 3, 0xFF141B27, 0xFF111722);
        if (on) {
            Fx.rr(g, x, y + 2, 2, 12, 1, acc());
            Fx.glow(g, x, y + 2, 2, 12, 1, acc() & 0xFFFFFF, 30, 2);
        }
        int tx = x + 7;
        if ("dot".equals(icon)) tx = x + 17;
        else if (icon != null) {
            Icons.draw(g, icon, x + 12, y + 8, 1, Gfx.mix(0xFF7D8794, acc(), t));
            tx = x + 21;
        }
        g.bold(true);
        g.small(true);
        g.text(fit(g, label, w - (tx - x) - 4), tx, y + 4, Gfx.mix(0xFFC3CBD6, WHITE, t));
        g.bold(false);
        g.small(false);
        hit(x, y, w, 16, () -> {
            viewT = 0.05f;
            pitch = 1.15f;
            r.run();
        });
    }

    private void outline(Gfx g, int x, int y, int w, int h, int c) {
        g.fill(x - 1, y - 1, x + w + 1, y, c);
        g.fill(x - 1, y + h, x + w + 1, y + h + 1, c);
        g.fill(x - 1, y, x, y + h, c);
        g.fill(x + w, y, x + w + 1, y + h, c);
    }

    private void editor(Gfx g) {
        int a = acc();
        g.fill(0, 0, W, H, 0x33000000);
        if (snap) {
            for (int x = 0; x < W; x += 20) g.fill(x, 0, x + 1, H, 0x14FFFFFF);
            for (int y = 0; y < H; y += 20) g.fill(0, y, W, y + 1, 0x14FFFFFF);
        }
        g.fill(W / 2, 0, W / 2 + 1, H, 0x22FFFFFF);
        g.fill(0, H / 2, W, H / 2 + 1, 0x22FFFFFF);
        int shown = 0;
        Map<String, Hud.Box> lay = Hud.layout(g, W, H, true);
        for (Hud.Widget w : Hud.WIDGETS) {
            if (!Hud.enabled(w)) continue;
            shown++;
            Hud.Box b = lay.get(w.id());
            int[] s = {b.w(), b.h()}, p;
            boolean gr = w.id().equals(grabbed);
            if (gr) {
                int x = mx - grabDx, y = my - grabDy;
                if (!cc.snow.cosmetics.V.shift()) {
                    if (snap) {
                        x = Math.round(x / 4f) * 4;
                        y = Math.round(y / 4f) * 4;
                    }
                    int cxw = x + s[0] / 2, cyw = y + s[1] / 2;
                    if (Math.abs(cxw - W / 2) <= 5) x = W / 2 - s[0] / 2;
                    if (Math.abs(cyw - H / 2) <= 5) y = H / 2 - s[1] / 2;
                    if (x <= 5) x = 0;
                    if (y <= 5) y = 0;
                    if (W - (x + s[0]) <= 5) x = W - s[0];
                    if (H - (y + s[1]) <= 5) y = H - s[1];
                }
                x = Math.max(0, Math.min(W - s[0], x));
                y = Math.max(0, Math.min(H - s[1], y));
                Hud.setPos(w, x, y, s[0], s[1], W, H);
                p = new int[]{x, y};
            } else p = new int[]{b.x(), b.y()};
            boolean hv = hover(p[0], p[1], s[0], s[1]);
            float ha = anim("hud" + w.id(), gr ? 1f : hv ? 0.6f : 0f);
            Hud.drawAt(g, w, p[0], p[1], true);
            outline(g, p[0], p[1], s[0], s[1], gr ? WHITE : Gfx.mix(Gfx.alpha(a & 0xFFFFFF, 0x90), a, ha));
            if (gr || hv) {
                Fx.rr(g, p[0] - 1, p[1] - 12, g.width(w.name()) + 8, 11, 3, 0xEE0A0F18);
                g.text(w.name(), p[0] + 3, p[1] - 10, gr ? WHITE : a);
            }
            if (grabbed == null) {
                final String id = w.id();
                final int px0 = p[0], py0 = p[1];
                hit(p[0], p[1], s[0], s[1], () -> {
                    grabbed = id;
                    grabDx = mx - px0;
                    grabDy = my - py0;
                    pitch = 1.3f;
                });
            }
        }
        int bw = Math.min(W - 8, 330), bx = (W - bw) / 2, by = H - 58;
        Fx.shadow(g, bx, by, bw, 50, 7, 4, 140);
        Fx.rr(g, bx, by, bw, 50, 7, accA(0xB0));
        Fx.rrg(g, bx + 1, by + 1, bw - 2, 48, 6, 0xF0111926, 0xF00A0F18);
        Icons.draw(g, "edit", bx + 14, by + 10, 1, a);
        Fx.spaced(g, "EDITAR HUD", bx + 24, by + 6, WHITE, 2);
        g.small(true);
        g.text(fit(g, grabbed != null ? "Clic para soltar (se guarda solo) · Shift: mover libre sin imán" : shown == 0 ? "No tienes mods de HUD activados (FPS, CPS, Teclas...)" : "Clic en un elemento para moverlo · se guarda solo", bw - 16), bx + 8, by + 18, SUB);
        g.small(false);
        int bwid = (bw - 20) / 3;
        button(g, bx + 5, by + 31, bwid, 14, "CUADRÍCULA: " + (snap ? "SÍ" : "NO"), 0xFF2A3446, TXT, () -> snap = !snap);
        button(g, bx + 10 + bwid, by + 31, bwid, 14, "RESTABLECER", 0xFF2A3446, TXT, () -> {
            ClientConfig.hud.clear();
            ClientConfig.save();
            toast("Posiciones restablecidas");
        });
        button(g, bx + 15 + bwid * 2, by + 31, bwid, 14, "LISTO", Gfx.mix(0xFF18303C, a, 0.45f), WHITE, () -> {
            grabbed = null;
            ClientConfig.save();
            setView(View.MODS);
        });
    }

    private int catColor(String cat) {
        return switch (cat) {
            case "hud" -> 0xFF1F8AA8;
            case "combat" -> 0xFFB8352B;
            case "saludo" -> 0xFF2F6FD6;
            case "baile" -> 0xFF8A4FD1;
            default -> 0xFFB57A1C;
        };
    }

    private void tile(Gfx g, int x, int y, int idx, String key, int cat, String icon, String name, String desc, boolean isNew, boolean on,
                      String leftLabel, Runnable leftAct, String rightIcon, boolean rightLit, Runnable rightAct,
                      String stateLabel, Runnable stateAct, float bounce) {
        int th = tileH(), tw = curTW;
        float te = ease((viewT - idx * 0.03f) / 0.22f);
        boolean hv0 = hover(x, y, tw, th);
        float hl = anim("h" + key, hv0 ? 1f : 0f);
        int yy = y - Math.round(hl * 2) + Math.round((1f - te) * 10);
        boolean hv = hover(x, yy, tw, th);
        if (hl > 0.05f) Fx.shadow(g, x, yy, tw, th, 4, 3, (int) (110 * hl));
        Fx.rr(g, x, yy, tw, th, 4, Gfx.mix(0xFF2A3342, Gfx.mix(0xFF5A6678, acc(), 0.35f), hl));
        Fx.rrg(g, x + 1, yy + 1, tw - 2, th - 2, 3, Gfx.mix(0xFF1F2733, 0xFF252F3E, hl), Gfx.mix(0xFF171D28, 0xFF1A212D, hl));
        if (hv) hint = desc;

        int ps = compact() ? 28 : 32, ix = x + (tw - ps) / 2, iy = yy + 5 - Math.round(bounce);
        int cx = x + tw / 2;
        Fx.radial(g, cx, iy + ps / 2 + 2, tw / 2 - 6, ps / 2 + 10, acc() & 0xFFFFFF, 34, 5);
        Icons.draw(g, icon, ix + ps / 2, iy + ps / 2, 2, on ? 0xFFE6EDF5 : 0xFF7D8794);
        if (isNew) {
            g.bold(true);
            g.small(true);
            Fx.rrg(g, x + 4, yy + 4, 30, 11, 3, 0xFF34B85A, 0xFF1F8A41);
            centered(g, "NUEVO", x + 19, yy + 5, WHITE);
            g.bold(false);
            g.small(false);
        }
        int ty = iy + ps + 5;
        g.bold(true);
        centered(g, fit(g, name, tw - 8), cx, ty, WHITE);
        g.bold(false);
        ty += 11;
        if (!compact()) {
            g.small(true);
            List<String> lines = Fx.wrap(g, desc, tw - 12, 2);
            for (String l : lines) {
                centered(g, l, cx, ty, SUB);
                ty += 8;
            }
            g.small(false);
        }
        int by = yy + th - 31;
        int sqw = rightIcon == null ? 0 : 15;
        button(g, x + 5, by, tw - 10 - (sqw == 0 ? 0 : sqw + 3), 13, leftLabel, 0xFF3A4556, WHITE, leftAct);
        if (rightIcon != null) {
            boolean fh = hover(x + tw - 5 - sqw, by, sqw, 13);
            Fx.rr(g, x + tw - 5 - sqw, by, sqw, 13, 3, Gfx.mix(0xFF2A3342, GOLD, rightLit ? 0.8f : fh ? 0.4f : 0f));
            Fx.rrg(g, x + tw - 4 - sqw, by + 1, sqw - 2, 11, 2, fh ? 0xFF4B576A : 0xFF3A4556, 0xFF303A49);
            Icons.draw(g, rightIcon, x + tw - 5 - sqw / 2, by + 6, 1, rightLit ? 0xFFF1C40F : 0xFFCDD6E0);
            hit(x + tw - 5 - sqw, by, sqw, 13, rightAct);
        }
        int sy = yy + th - 17, sh = 12;
        boolean hs = hover(x + 4, sy, tw - 8, sh);
        float so = anim("st" + key, on ? 1f : 0f);
        int c1 = Gfx.mix(0xFFD54A3A, 0xFF35C072, so), c2 = Gfx.mix(0xFF962D22, 0xFF1D8148, so);
        if (hs) {
            c1 = lighten(c1, 0.18f);
            c2 = lighten(c2, 0.18f);
        }
        Fx.rrg(g, x + 4, sy, tw - 8, sh, 3, c1, c2);
        g.fill(x + 6, sy + 1, x + tw - 6, sy + 2, 0x30FFFFFF);
        g.bold(true);
        g.small(true);
        spacedFit(g, stateLabel, cx, sy + 2, WHITE, tw - 14);
        g.bold(false);
        g.small(false);
        hit(x + 4, sy, tw - 8, sh, stateAct);
        if (te < 1f) Fx.rr(g, x, yy, tw, th, 4, Gfx.alpha(0x0E131F, (int) ((1f - te) * 255)));
    }

    private int fitCols(int gw, int minW, int maxW) {
        int cols = Math.max(1, (gw + GAP) / (minW + GAP));
        curTW = Math.min(maxW, (gw + GAP) / cols - GAP);
        return cols;
    }

    private int gridX(int x, int w, int cols, int cw) {
        return x + Math.max(0, (w - (cols * (cw + GAP) - GAP)) / 2);
    }

    private List<MenuData.Mod> filteredMods() {
        List<MenuData.Mod> l = new ArrayList<>();
        String q = norm(modQuery.trim());
        for (MenuData.Mod m : MenuData.MODS) {
            if (!q.isEmpty() && !norm(m.name()).contains(q) && !norm(m.desc()).contains(q) && !m.id().contains(q.replace(' ', '-'))) continue;
            boolean ok = switch (modFilter) {
                case "all" -> true;
                case "new" -> m.isNew();
                case "fav" -> ClientConfig.fav.contains(m.id());
                default -> m.cat().equals(modFilter);
            };
            if (ok) l.add(m);
        }
        return l;
    }

    private static String freeProfileName(String base) {
        int n = 1;
        String name = base + " " + n;
        while (ClientConfig.profiles.containsKey(name)) name = base + " " + (++n);
        return name;
    }

    private static Map<String, ClientConfig.ModState> copyProfile(Map<String, ClientConfig.ModState> src) {
        Map<String, ClientConfig.ModState> copy = new java.util.LinkedHashMap<>();
        for (Map.Entry<String, ClientConfig.ModState> e : src.entrySet()) {
            ClientConfig.ModState st = new ClientConfig.ModState(e.getValue().on);
            st.o.putAll(e.getValue().o);
            copy.put(e.getKey(), st);
        }
        return copy;
    }

    private void mods(Gfx g, int bx, int by, int bw, int bh) {
        int sw = 104;
        sideBg(g, bx, by, sw, bh);
        spacedTitle(g, "PERFILES", bx + 9, by + 8);
        int by2 = by + bh - 6, bh2 = 14, gap = 3;
        int half = (sw - 12 - 3) / 2, yCode = by2 - bh2, yNew = yCode - bh2 - gap, yEdit = yNew - bh2 - gap - 2;
        int y = by + 21;
        for (String p : ClientConfig.profileNames()) {
            if (y + 17 > yEdit - 3) break;
            sideBtn(g, bx + 6, y, sw - 12, p, "dot", p.equals(ClientConfig.profile), () -> {
                ClientConfig.profile = p;
                ClientConfig.save();
                drawerMod = null;
                modScroll = 0;
                toast("Perfil «" + p + "» activado");
            });
            boolean onp = p.equals(ClientConfig.profile);
            Fx.ellipse(g, bx + 13, y + 8, 2, 2, onp ? acc() : 0xFF46505F);
            if (onp) Fx.radial(g, bx + 13, y + 8, 6, 6, acc() & 0xFFFFFF, 60, 3);
            y += 19;
        }
        buttonI(g, bx + 6, yEdit, sw - 12, bh2 + 2, "edit", "EDITAR HUD", Gfx.mix(0xFF18303C, acc(), 0.4f), WHITE, () -> {
            pitch = 1.15f;
            setView(View.EDIT);
        });
        if (hover(bx + 6, yNew, half, bh2)) hint = "Guarda los mods y opciones actuales como un perfil nuevo.";
        button(g, bx + 6, yNew, half, bh2, "NUEVO", 0xFF2A3446, TXT, () -> {
            String name = freeProfileName("Perfil");
            ClientConfig.profiles.put(name, copyProfile(ClientConfig.profiles.get(ClientConfig.profile)));
            ClientConfig.profile = name;
            ClientConfig.save();
            toast("Guardado como «" + name + "»");
        });
        if (hover(bx + 6, yCode, half, bh2)) hint = "Copia un código con este perfil para pasárselo a otro jugador.";
        button(g, bx + 6, yCode, half, bh2, "COPIAR", 0xFF2A3446, TXT, () -> {
            String code = ProfileCode.encode(ClientConfig.profiles.get(ClientConfig.profile));
            net.minecraft.client.MinecraftClient.getInstance().keyboard.setClipboard(code);
            toast("Código de «" + ClientConfig.profile + "» copiado: pásalo por Discord");
        });
        if (hover(bx + 9 + half, yCode, half, bh2)) hint = "Pega un código de perfil (SNOW1-…) copiado y se aplica al momento.";
        button(g, bx + 9 + half, yCode, half, bh2, "PEGAR", 0xFF2A3446, TXT, () -> {
            Map<String, ClientConfig.ModState> imp = ProfileCode.decode(net.minecraft.client.MinecraftClient.getInstance().keyboard.getClipboard());
            if (imp == null) {
                toast("Copia primero un código de perfil (empieza por SNOW1-)");
                return;
            }
            Map<String, ClientConfig.ModState> prof = ClientConfig.presetProfile("Importado");
            prof.putAll(imp);
            String name = freeProfileName("Importado");
            ClientConfig.profiles.put(name, prof);
            ClientConfig.profile = name;
            ClientConfig.save();
            drawerMod = null;
            modScroll = 0;
            toast("Perfil «" + name + "» importado y activado");
        });
        if (hover(bx + 9 + half, yNew, half, bh2)) hint = "Vuelve este perfil a como venía.";
        button(g, bx + 9 + half, yNew, half, bh2, "RESET", 0xFF2A3446, TXT, () -> {
            ClientConfig.profiles.put(ClientConfig.profile, ClientConfig.presetProfile(ClientConfig.profile));
            ClientConfig.save();
            toast("Perfil restablecido");
        });

        int mxs = bx + sw + 10;
        int areaW = bw - sw - 20 - (drawerMod != null ? DW + 6 : 0);
        int sbw = Math.min(140, Math.max(90, areaW / 4));
        String[][] modChips = MOD_CHIPS;
        if (Math.min(chipsWidth(g, MOD_CHIPS), chipsWidth(g, MOD_CHIPS, 0, 8)) + sbw + 14 > areaW) {
            modChips = MOD_CHIPS_SHORT;
            sbw = Math.max(46, Math.min(sbw, areaW - chipsWidth(g, MOD_CHIPS_SHORT, 0, 8) - 10));
        }
        boolean below = Math.min(chipsWidth(g, modChips), chipsWidth(g, modChips, 0, 8)) + sbw + 10 > areaW;
        if (below) sbw = areaW - 8;
        chips(g, mxs, by + 6, modChips, modFilter, k -> {
            modFilter = k;
            modScroll = 0;
        }, below ? areaW - 8 : areaW - sbw - 14);
        int sbx = below ? mxs : mxs + areaW - sbw - 8, sby = below ? by + 24 : by + 5, top = TOP + (below ? 20 : 0);
        boolean hasQ = !modQuery.isEmpty();
        Fx.rrg(g, sbx, sby, sbw, 16, 4, hasQ ? 0xFF1A2A3C : 0xFF141C28, hasQ ? 0xFF152232 : 0xFF111823);
        outline(g, sbx, sby, sbw, 16, hasQ ? Gfx.alpha(acc() & 0xFFFFFF, 0xC0) : 0xFF263244);
        Icons.draw(g, "search", sbx + 9, sby + 8, 1, hasQ ? acc() : 0xFF7D8899);
        g.small(true);
        String shown = hasQ ? modQuery : sbw < 80 ? "Buscar…" : "Buscar mod…";
        if (!hasQ && g.width(shown) > sbw - 24) shown = "";
        while (shown.length() > 1 && g.width(shown) > sbw - 34) shown = shown.substring(1);
        g.text(shown, sbx + 18, sby + 5, hasQ ? WHITE : 0xFF6B7686);
        if ((System.currentTimeMillis() / 500) % 2 == 0) g.fill(sbx + 18 + (hasQ ? g.width(shown) + 1 : 0), sby + 4, sbx + 19 + (hasQ ? g.width(shown) + 1 : 0), sby + 12, 0xAAFFFFFF);
        g.small(false);
        if (hasQ) {
            Icons.draw(g, "close", sbx + sbw - 9, sby + 8, 1, hover(sbx + sbw - 16, sby, 16, 16) ? WHITE : 0xFF8A95A6);
            hit(sbx + sbw - 16, sby, 16, 16, () -> {
                modQuery = "";
                modScroll = 0;
            });
        }
        List<MenuData.Mod> list = filteredMods();
        int th = tileH();
        int gy = by + top, gh = bh - top - PADB, gw = areaW - 8;
        int cols = fitCols(gw, TW, 124);
        int gx = gridX(mxs, gw, cols, curTW);
        int rows = (list.size() + cols - 1) / cols, vis = Math.max(1, (gh + GAP) / (th + GAP));
        modScroll = Math.max(0, Math.min(modScroll, Math.max(0, rows - vis)));
        if (list.isEmpty()) {
            Icons.draw(g, "star", mxs + gw / 2, gy + 30, 2, 0xFF3A4556);
            centered(g, modQuery.isEmpty() ? "No hay mods en este filtro." : "Ningún mod coincide con «" + modQuery + "».", mxs + gw / 2, gy + 48, SUB);
        }
        for (int i = modScroll * cols; i < Math.min(list.size(), (modScroll + vis) * cols); i++) {
            int r = i / cols - modScroll, c = i % cols;
            modTile(g, list.get(i), gx + c * (curTW + GAP), gy + r * (th + GAP), i - modScroll * cols);
        }
        scrollbar(g, mxs + areaW - 4, gy, gh, modScroll, vis, rows);
        hit(mxs + areaW - 6, gy, 8, gh / 2, () -> modScroll = Math.max(0, modScroll - 1));
        hit(mxs + areaW - 6, gy + gh / 2, 8, gh / 2, () -> modScroll++);
        if (drawerMod != null) drawer(g, bx + bw - DW - 6, by + 5, DW, bh - 10);
    }

    private void modTile(Gfx g, MenuData.Mod m, int x, int y, int idx) {
        ClientConfig.ModState st = ClientConfig.mod(m.id());
        boolean fav = ClientConfig.fav.contains(m.id());
        tile(g, x, y, idx, m.id(), catColor(m.cat()), Icons.forMod(m.id(), m.cat()), m.name(), m.desc(), m.isNew(), st.on,
            "OPCIONES", () -> setDrawer(m.id().equals(drawerMod) ? null : m.id()),
            fav ? "star" : "starO", fav, () -> {
                if (!ClientConfig.fav.remove(m.id())) ClientConfig.fav.add(m.id());
                ClientConfig.save();
            },
            st.on ? "ACTIVADO" : "DESACTIVADO", () -> {
                pitch = st.on ? 0.75f : 1.3f;
                st.on = !st.on;
                ClientConfig.save();
            }, 0f);
    }

    private void drawer(Gfx g, int x, int y, int w, int h) {
        MenuData.Mod m = null;
        for (MenuData.Mod q : MenuData.MODS) if (q.id().equals(drawerMod)) m = q;
        if (m == null) {
            drawerMod = null;
            return;
        }
        final MenuData.Mod mod = m;
        float de = ease(drawerT / 0.3f);
        x += Math.round((1f - de) * (w + 10));
        int a = acc();
        Fx.shadow(g, x, y, w, h, 6, 5, 160);
        Fx.rr(g, x, y, w, h, 6, Gfx.mix(0xFF2B3546, a, 0.5f));
        Fx.rrg(g, x + 1, y + 1, w - 2, h - 2, 5, 0xFF0F1622, 0xFF0A0F1A);
        Fx.rrg(g, x + 1, y + 1, w - 2, 24, 5, 0xFF141C2A, 0xFF0F1622, true, false);
        g.fill(x + 1, y + 25, x + w - 1, y + 26, LINE);
        Icons.draw(g, Icons.forMod(m.id(), m.cat()), x + 14, y + 13, 1, a);
        g.bold(true);
        g.text(fit(g, m.name(), w - 56), x + 25, y + 9, WHITE);
        g.bold(false);
        boolean chv = hover(x + w - 22, y + 5, 16, 16);
        Fx.rr(g, x + w - 22, y + 5, 16, 16, 4, chv ? 0xFFE0414F : 0xFF222B3A);
        Icons.draw(g, "close", x + w - 14, y + 13, 1, chv ? WHITE : SUB);
        hit(x + w - 22, y + 5, 16, 16, () -> drawerMod = null);
        ClientConfig.ModState st = ClientConfig.mod(m.id());
        int ry = y + 34;
        g.bold(true);
        g.text(fit(g, "Activar " + m.name(), w - 56), x + 10, ry + 2, TXT);
        g.bold(false);
        toggleSwitch(g, x + w - 36, ry, st.on, () -> {
            st.on = !st.on;
            ClientConfig.save();
        });
        ry += 22;
        g.fill(x + 10, ry - 4, x + w - 10, ry - 3, 0xFF1B2332);
        dX = x;
        dY = y;
        dW = w;
        dH = h;
        List<MenuData.Opt> opts = m.opts();
        int avail = y + h - 26 - ry, fit = 0;
        for (int i = opts.size() - 1, used = 0; i >= 0; i--) {
            used += optH(opts.get(i));
            if (used > avail) break;
            fit++;
        }
        drawerScroll = Math.max(0, Math.min(drawerScroll, opts.size() - fit));
        int optTop = ry, shown = 0;
        for (int oi = drawerScroll; oi < opts.size(); oi++) {
            MenuData.Opt o = opts.get(oi);
            if (ry + optH(o) - 2 > y + h - 26) break;
            shown++;
            String v = ClientConfig.opt(m, o);
            switch (o.type()) {
                case "toggle" -> {
                    g.bold(true);
                    g.text(fit(g, o.label(), w - 56), x + 10, ry + 2, TXT);
                    g.bold(false);
                    toggleSwitch(g, x + w - 36, ry, "true".equals(v), () -> {
                        st.o.put(o.label(), "true".equals(v) ? "false" : "true");
                        ClientConfig.save();
                    });
                    ry += 22;
                }
                case "key" -> {
                    g.bold(true);
                    g.text(fit(g, o.label(), w - 90), x + 10, ry + 2, TXT);
                    g.bold(false);
                    String kw = mod.id() + "|" + o.label();
                    boolean waiting = kw.equals(keyWait);
                    int code = 0;
                    try {
                        code = Integer.parseInt(v);
                    } catch (NumberFormatException ignored) {
                    }
                    String kt = waiting ? "PULSA UNA TECLA…" : keyName(code);
                    int kbw = Math.max(54, g.width(kt) + 14);
                    button(g, x + w - 10 - kbw, ry - 1, kbw, 14, kt, waiting ? Gfx.mix(0xFF18303C, a, 0.6f) : 0xFF2A3446, WHITE, () -> keyWait = waiting ? null : kw);
                    ry += 22;
                }
                case "select" -> {
                    g.bold(true);
                    g.text(fit(g, o.label(), w - 20), x + 10, ry, 0xFFC9D1D9);
                    g.bold(false);
                    selector(g, x + 10, ry + 10, w - 20, v, () -> {
                        int idx = 0;
                        for (int i = 0; i < o.options().length; i++) if (o.options()[i].equals(v)) idx = i;
                        st.o.put(o.label(), o.options()[(idx + 1) % o.options().length]);
                        if (o.label().equals("Posición")) ClientConfig.hud.remove(mod.id());
                        ClientConfig.save();
                    });
                    ry += 31;
                }
                default -> {
                    int val = 0;
                    try {
                        val = Integer.parseInt(v);
                    } catch (NumberFormatException ignored) {
                    }
                    g.bold(true);
                    g.text(fit(g, o.label(), w - 56), x + 10, ry, TXT);
                    String vs = String.valueOf(val);
                    g.text(vs, x + w - 10 - g.width(vs), ry, a);
                    g.bold(false);
                    slider(g, x + 12, ry + 15, w - 24, val, o.min(), o.max(), nv -> {
                        st.o.put(o.label(), String.valueOf(nv));
                        ClientConfig.save();
                    });
                    ry += 28;
                }
            }
        }
        if (shown < opts.size()) {
            scrollbar(g, x + w - 6, optTop, y + h - 30 - optTop, drawerScroll, shown, opts.size());
            if (drawerScroll + shown < opts.size()) Icons.draw(g, "down", x + w / 2, y + h - 30, 1, SUB);
        }
        button(g, x + 10, y + h - 24, w - 20, 15, "RESTABLECER MOD", 0xFF2A3446, TXT, () -> {
            st.o.clear();
            st.on = mod.on();
            ClientConfig.hud.remove(mod.id());
            ClientConfig.save();
            toast(mod.name() + " restablecido");
        });
    }

    private static int optH(MenuData.Opt o) {
        return switch (o.type()) {
            case "toggle", "key" -> 22;
            case "select" -> 31;
            default -> 28;
        };
    }

    private void selector(Gfx g, int x, int y, int w, String v, Runnable next) {
        boolean hv = hover(x, y, w, 14);
        Fx.rr(g, x, y, w, 14, 3, hv ? accA(0xC0) : 0xFF2A3342);
        Fx.rrg(g, x + 1, y + 1, w - 2, 12, 2, 0xFF182030, 0xFF121926);
        g.text(fit(g, v, w - 24), x + 7, y + 3, WHITE);
        Icons.draw(g, "down", x + w - 9, y + 7, 1, hv ? acc() : SUB);
        hit(x, y, w, 14, next);
    }

    private MenuData.Emote emote(String id) {
        if (id == null) return null;
        for (MenuData.Emote e : MenuData.EMOTES) if (e.id().equals(id)) return e;
        return null;
    }

    public static final boolean EMOTES_ON = false;

    private void emotes(Gfx g, int bx, int by, int bw, int bh) {
        if (!EMOTES_ON) {
            int a = acc(), cx = bx + bw / 2, cy = by + bh / 2;
            Fx.radial(g, cx, cy - 20, 70, 50, a & 0xFFFFFF, 30, 5);
            g.bold(true);
            Fx.spacedCentered(g, "EMOTES", cx, cy - 30, WHITE, 2, true);
            g.bold(false);
            Fx.spacedCentered(g, "PRÓXIMAMENTE", cx, cy - 14, a | 0xFF000000, 1, true);
            centered(g, "Bailes y gestos para usar en el juego. Llegan muy pronto.", cx, cy + 6, SUB);
            return;
        }
        int sw = 112;
        sideBg(g, bx, by, sw, bh);
        spacedTitle(g, "RUEDA DE EMOTES", bx + 9, by + 8);
        int cx = bx + sw / 2, cy = by + 82, rad = 40, a = acc();
        Fx.radial(g, cx, cy, rad + 14, rad + 14, a & 0xFFFFFF, 36, 5);
        Fx.rr(g, cx - rad - 12, cy - rad - 12, 2 * (rad + 12), 2 * (rad + 12), rad + 12, Gfx.alpha(0xFFFFFF, 0x12));
        Fx.rr(g, cx - rad - 11, cy - rad - 11, 2 * (rad + 11), 2 * (rad + 11), rad + 11, 0xFF0B1019);
        Fx.rr(g, cx - 20, cy - 20, 40, 40, 20, accA(0x70));
        Fx.rrg(g, cx - 19, cy - 19, 38, 38, 19, Gfx.mix(0xFF101A26, a, 0.22f), 0xFF0C121B);
        MenuData.Emote selE = emote(ClientConfig.emotes[emoSel]);
        Icons.draw(g, selE != null ? Icons.forEmote(selE.id()) : "plus", cx, cy - 4, 1, selE != null ? a : 0xFF4D5766);
        g.small(true);
        Fx.spacedCentered(g, "SLOT " + (emoSel + 1), cx, cy + 6, SUB, 1);
        g.small(false);
        for (int i = 0; i < 8; i++) {
            double ang = -Math.PI / 2 + i * Math.PI / 4;
            int sx = cx + (int) Math.round(Math.cos(ang) * rad) - 11, sy = cy + (int) Math.round(Math.sin(ang) * rad) - 11;
            MenuData.Emote e = emote(ClientConfig.emotes[i]);
            boolean sel = i == emoSel, hv = hover(sx, sy, 22, 22);
            float t = anim("slot" + i, sel ? 1f : hv ? 0.6f : 0f);
            if (t > 0.02f) Fx.glow(g, sx, sy, 22, 22, 11, a & 0xFFFFFF, (int) (36 * t), 3);
            Fx.rr(g, sx, sy, 22, 22, 11, Gfx.mix(0xFF2E3846, a, t));
            Fx.rrg(g, sx + 1, sy + 1, 20, 20, 10, Gfx.mix(0xFF1D2531, Gfx.mix(0xFF0F2430, a, 0.3f), t), Gfx.mix(0xFF151B26, Gfx.mix(0xFF0B1822, a, 0.12f), t));
            Icons.draw(g, e != null ? Icons.forEmote(e.id()) : "plus", sx + 11, sy + 11, 1, e != null ? Gfx.mix(0xFFE1E8F0, WHITE, t) : 0xFF4D5766);
            Fx.rr(g, sx - 2, sy - 3, 9, 9, 4, 0xFF0B1019);
            centered(g, String.valueOf(i + 1), sx + 2, sy - 3, SUB);
            if (hv) hint = e != null ? e.name() + " (clic para quitar)" : "Hueco " + (i + 1) + " vacío";
            final int idx = i;
            hit(sx, sy, 22, 22, () -> {
                if (emoSel == idx && ClientConfig.emotes[idx] != null) ClientConfig.emotes[idx] = null;
                emoSel = idx;
                ClientConfig.save();
            });
        }
        g.small(true);
        centered(g, "Mantén B en el juego", cx, cy + rad + 20, 0xFF8B949E);
        centered(g, "para abrir la rueda", cx, cy + rad + 29, 0xFF8B949E);
        g.small(false);
        int by2 = by + bh - 20;
        button(g, bx + 6, by2 - 20, sw - 12, 16, "VACIAR RUEDA", 0xFF2A3446, TXT, () -> {
            java.util.Arrays.fill(ClientConfig.emotes, null);
            ClientConfig.save();
        });
        button(g, bx + 6, by2, sw - 12, 16, "RUEDA POR DEFECTO", 0xFF2A3446, TXT, () -> {
            ClientConfig.resetEmotes();
            ClientConfig.save();
        });

        int mxs = bx + sw + 10;
        chips(g, mxs, by + 6, EMO_CHIPS, emoFilter, k -> {
            emoFilter = k;
            emoScroll = 0;
        });
        List<MenuData.Emote> list = new ArrayList<>();
        for (MenuData.Emote e : MenuData.EMOTES) {
            boolean ok = emoFilter.equals("all") || (emoFilter.equals("new") ? e.isNew() : e.cat().equals(emoFilter));
            if (ok) list.add(e);
        }
        int th = tileH();
        int areaW = bw - sw - 20;
        int gy = by + TOP, gh = bh - TOP - PADB, gw = areaW - 8;
        int cols = fitCols(gw, TW, 124);
        int gx = gridX(mxs, gw, cols, curTW);
        int rows = (list.size() + cols - 1) / cols, vis = Math.max(1, (gh + GAP) / (th + GAP));
        emoScroll = Math.max(0, Math.min(emoScroll, Math.max(0, rows - vis)));
        for (int i = emoScroll * cols; i < Math.min(list.size(), (emoScroll + vis) * cols); i++) {
            int r = i / cols - emoScroll, c = i % cols;
            emoTile(g, list.get(i), gx + c * (curTW + GAP), gy + r * (th + GAP), i - emoScroll * cols);
        }
        scrollbar(g, mxs + areaW - 4, gy, gh, emoScroll, vis, rows);
        hit(mxs + areaW - 6, gy, 8, gh / 2, () -> emoScroll = Math.max(0, emoScroll - 1));
        hit(mxs + areaW - 6, gy + gh / 2, 8, gh / 2, () -> emoScroll++);
    }

    private void emoTile(Gfx g, MenuData.Emote e, int x, int y, int idx) {
        int slot = -1;
        for (int i = 0; i < 8; i++) if (e.id().equals(ClientConfig.emotes[i])) slot = i;
        boolean on = slot >= 0;
        float bounce = e.id().equals(emoPreview) && emoPreviewT > 0 ? Math.abs((float) Math.sin(emoPreviewT * 9f)) * 5 : 0f;
        final int cur = slot;
        tile(g, x, y, idx, e.id(), catColor(e.cat()), Icons.forEmote(e.id()), e.name(), e.desc(), e.isNew(), on,
            "VISTA PREVIA", () -> {
                emoPreview = e.id();
                emoPreviewT = 1.1f;
            }, null, false, null,
            on ? "EN LA RUEDA · " + (slot + 1) : "EQUIPAR", () -> {
                pitch = cur >= 0 ? 0.75f : 1.3f;
                if (cur >= 0) ClientConfig.emotes[cur] = null;
                else {
                    int i = ClientConfig.emotes[emoSel] == null ? emoSel : -1;
                    for (int k = 0; k < 8 && i < 0; k++) if (ClientConfig.emotes[k] == null) i = k;
                    if (i < 0) i = emoSel;
                    ClientConfig.emotes[i] = e.id();
                    emoSel = (i + 1) % 8;
                }
                ClientConfig.save();
            }, bounce);
    }

    private List<Cos> cosList() {
        List<Cos> l = new ArrayList<>();
        l.add(new Cos(Catalog.CAPE_SNOW, "cape", "Snow Client", "La S de cristal de hielo, animada.", false));
        l.add(new Cos(Catalog.CAPE_EMBLEM, "cape", "Capa Emblema Snow", "El emblema de Snow con estrellas, del set Snow.", false));
        l.add(new Cos(Catalog.WINGS_DRAGON, "wings", "Alas de Dragón", "Alas de dragón 3D con membranas que brillan en morado.", false));
        l.add(new Cos(Catalog.WINGS_ANGEL, "wings", "Alas de Ángel", "Alas de ángel pixeladas estilo Lunar.", false));
        l.add(new Cos(Catalog.WINGS_NEGRAS, "wings", "Alas Negras", "Alas negras pequeñas con escamas, estilo Lunar.", false));
        l.add(new Cos(Catalog.WINGS_SNOW, "wings", "Alas Snow", "Alas de dragón lisas del set Snow.", false));
        l.add(new Cos(Catalog.HAT_CINTA, "hat", "Cinta Snow", "Cinta con estrellas y el emblema de Snow en el nudo.", false));
        for (String[] t : Catalog.THEMES) {
            l.add(new Cos("cape_" + t[0], "cape", "Capa " + t[1], "Set " + t[1] + " con el emblema de Snow.", false));
            l.add(new Cos("wings_" + t[0], "wings", "Alas " + t[1], "Alas de dragón del set " + t[1] + ".", false));
            l.add(new Cos("hat_cinta_" + t[0], "hat", "Cinta " + t[1], "Cinta del set " + t[1] + ".", false));
        }
        for (String[] p : Catalog.PETS) l.add(new Cos(p[0], "pet", p[1], p[2], false));
        for (Map.Entry<String, String> e : Config.customCapes.entrySet())
            l.add(new Cos(e.getKey(), "cape", Config.customNames.getOrDefault(e.getKey(), "Capa propia"), "Tu capa propia.", true));
        return l;
    }

    private boolean owned(Cos c) {
        return c.custom() || Config.isOwned(c.id());
    }

    private String savedEquipped(String slot) {
        return trying.containsKey(slot) ? tryOrig.get(slot) : Config.get(slot);
    }

    private void restoreTry() {
        for (String slot : new ArrayList<>(trying.keySet())) Config.set(slot, tryOrig.get(slot));
        trying.clear();
        tryOrig.clear();
    }

    private void tryOn(Cos c) {
        String slot = c.slot();
        if (c.id().equals(trying.get(slot))) {
            Config.set(slot, tryOrig.get(slot));
            trying.remove(slot);
            tryOrig.remove(slot);
            return;
        }
        if (!tryOrig.containsKey(slot)) tryOrig.put(slot, Config.get(slot));
        trying.put(slot, c.id());
        Config.set(slot, c.id());
    }

    private void cosmetics(Gfx g, int bx, int by, int bw, int bh) {
        int sw = 100, pv = bw >= 470 ? 124 : bw >= 380 ? 104 : 0;
        sideBg(g, bx, by, sw, bh);
        List<Cos> all = cosList();
        spacedTitle(g, "CATEGORÍAS", bx + 9, by + 8);
        int y = by + 21, step = Math.max(15, Math.min(19, (bh - 21 - 6) / SLOTS.length));
        for (String[] s : SLOTS) {
            int n = 0;
            for (Cos c : all) if (s[0].equals("all") || c.slot().equals(s[0])) n++;
            final String key = s[0];
            sideBtn(g, bx + 6, y, sw - 12, s[1], s[2], cosSlot.equals(key), () -> {
                cosSlot = key;
                cosScroll = 0;
            });
            String ns = String.valueOf(n);
            g.small(true);
            int nw = g.width(ns) + 8;
            g.small(false);
            Fx.rr(g, bx + sw - 6 - nw - 3, y + 3, nw, 10, 5, 0x22FFFFFF);
            g.small(true);
            g.text(ns, bx + sw - 6 - nw - 3 + 4, y + 4, 0xFFAEB7C3);
            g.small(false);
            y += step;
        }
        int own = 0;
        for (Cos c : all) if (owned(c)) own++;
        int cy = by + bh - 44;
        if (cy >= y + 2) {
        Fx.rr(g, bx + 6, cy, sw - 12, 38, 4, 0xFF1C2431);
        Fx.rrg(g, bx + 7, cy + 1, sw - 14, 36, 3, 0xFF121823, 0xFF0E131C);
        g.bold(true);
        g.text(own + " / " + all.size(), bx + 12, cy + 6, WHITE);
        g.bold(false);
        g.small(true);
        g.text("comprados", bx + 12, cy + 16, SUB);
        g.small(false);
        Fx.rr(g, bx + 12, cy + 28, sw - 24, 5, 2, 0xFF28313F);
        if (own > 0) {
            int fw = Math.max(3, (sw - 24) * own / Math.max(1, all.size()));
            Fx.rr(g, bx + 12, cy + 28, fw, 5, 2, Gfx.mix(0xFF4FACFE, acc(), 0.6f));
            Fx.glow(g, bx + 12, cy + 28, fw, 5, 2, acc() & 0xFFFFFF, 30, 2);
        }
        }

        int mxs = bx + sw + 10;
        int areaW = bw - sw - 20 - (pv > 0 ? pv + 6 : 0);
        String[][] cosChips = {{"all", "TODOS", "2F6FD6"}, {"own", "COMPRADOS", "2A9D4A"}, {"buy", "POR COMPRAR", "B57A1C"}};
        if (chipsWidth(g, cosChips, 0, 8) > areaW - 8) cosChips = new String[][]{{"all", "TODOS", "2F6FD6"}, {"own", "MÍOS", "2A9D4A"}, {"buy", "TIENDA", "B57A1C"}};
        chips(g, mxs, by + 6, cosChips, cosFilter, k -> {
            cosFilter = k;
            cosScroll = 0;
        }, areaW - 8);
        List<Cos> list = new ArrayList<>();
        for (Cos c : all) {
            boolean ok = (cosSlot.equals("all") || c.slot().equals(cosSlot)) && (cosFilter.equals("all") || (cosFilter.equals("own") == owned(c)));
            if (ok) list.add(c);
        }
        int cw = 104, ch = tileH(), gy = by + TOP, gh = bh - TOP - PADB, gw = areaW - 8;
        if (list.isEmpty()) {
            boolean none = !cosSlot.equals("all") && all.stream().noneMatch(c -> c.slot().equals(cosSlot));
            Icons.draw(g, none ? "lock" : "star", mxs + gw / 2, gy + 34, 2, accA(0x90));
            centered(g, none ? "Próximamente" : "Nada por aquí", mxs + gw / 2, gy + 54, WHITE);
            centered(g, none ? "Aún no hay de este tipo en Snow Client." : "Cambia el filtro para ver más.", mxs + gw / 2, gy + 66, SUB);
        }
        int cols = fitCols(gw, cw, 132);
        cw = curTW;
        int gx = gridX(mxs, gw, cols, cw);
        int rows = (list.size() + cols - 1) / cols, vis = Math.max(1, (gh + GAP) / (ch + GAP));
        cosScroll = Math.max(0, Math.min(cosScroll, Math.max(0, rows - vis)));
        for (int i = cosScroll * cols; i < Math.min(list.size(), (cosScroll + vis) * cols); i++) {
            int r = i / cols - cosScroll, c = i % cols;
            card(g, list.get(i), gx + c * (cw + GAP), gy + r * (ch + GAP), cw, ch, i - cosScroll * cols);
        }
        scrollbar(g, mxs + areaW - 4, gy, gh, cosScroll, vis, rows);
        hit(mxs + areaW - 6, gy, 8, gh / 2, () -> cosScroll = Math.max(0, cosScroll - 1));
        hit(mxs + areaW - 6, gy + gh / 2, 8, gh / 2, () -> cosScroll++);

        if (pv > 0) stage(g, bx + bw - pv - 6, by + 5, pv, bh - 10);
    }

    private void card(Gfx g, Cos c, int x, int y, int w, int h, int idx) {
        float te = ease((viewT - idx * 0.04f) / 0.24f);
        float hl = anim("c" + c.id(), hover(x, y, w, h) ? 1f : 0f);
        int yy = y - Math.round(hl * 3) + Math.round((1f - te) * 12);
        cardBody(g, c, x, yy, w, h, hl);
        if (te < 1f) Fx.rr(g, x, yy, w, h, 5, Gfx.alpha(0x0E131F, (int) ((1f - te) * 255)));
    }

    private void cardBody(Gfx g, Cos c, int x, int y, int w, int h, float hl) {
        boolean own = owned(c), eq = c.id().equals(savedEquipped(c.slot())), tryg = c.id().equals(this.trying.get(c.slot()));
        boolean hv = hl > 0.5f;
        int a = acc();
        boolean cmp = compact();
        if (hl > 0.05f) {
            Fx.shadow(g, x, y, w, h, 5, 3, (int) (120 * hl));
            Fx.glow(g, x, y, w, h, 5, GOLD & 0xFFFFFF, (int) (22 * hl), 3);
        }
        float pulse = own ? 0.12f * (float) Math.sin(time * 2f + x * 0.05f) : 0f;
        Fx.rr(g, x, y, w, h, 5, tryg ? a : Gfx.mix(0xFF2A3342, GOLD, 0.4f + hl * 0.3f + pulse));
        Fx.rrg(g, x + 1, y + 1, w - 2, h - 2, 4, Gfx.mix(0xFF1A1E26, GOLD, 0.1f), 0xFF11151C);
        if (hv) hint = c.desc();
        int vh = cmp ? 42 : 60, vy = y + 3;
        Fx.rr(g, x + 3, vy, w - 6, vh, 4, 0xFF0F141C);
        Fx.radial(g, x + w / 2, vy + vh - 6, w / 2 - 6, vh / 2 + 4, GOLD & 0xFFFFFF, 56, 5);
        if (c.custom() || !Art.thumb(g, c.id(), x + w / 2, vy + vh / 2, w - 10, vh - 4))
            Art.forItem(g, c.id(), c.slot(), c.custom(), x + w / 2, vy + vh / 2 + (c.slot().equals("cape") ? 3 : 0), cmp ? 1 : 2, own ? time : 0f);
        if (!own) Fx.rr(g, x + 3, vy, w - 6, vh, 4, 0x70000000);
        g.bold(true);
        g.small(true);
        int rw = g.width("LEGENDARIO") + 8;
        Fx.rrg(g, x + 6, vy + 3, rw, 11, 5, 0xFF3A2A0C, 0xFF2B1E08);
        float sh = (time * 0.5f) % 1.6f;
        int sxs = x + 6 + Math.round((sh - 0.3f) * rw);
        if (sxs > x + 7 && sxs < x + 5 + rw) g.fill(sxs, vy + 4, Math.min(sxs + 3, x + 4 + rw), vy + 13, 0x40FFFFFF);
        g.text("LEGENDARIO", x + 10, vy + 4, GOLD);
        String tag = eq ? "EQUIPADO" : own ? "COMPRADO" : "BLOQUEADO";
        int tc = eq ? a : own ? 0xFF58E08E : 0xFFB4BCC7;
        int tw = g.width(tag) + 10;
        Fx.rr(g, x + 6, vy + vh - 14, tw, 11, 5, 0xDD0A0F18);
        Icons.draw(g, eq ? "star" : own ? "check" : "lock", x + 12, vy + vh - 8, 1, tc);
        g.text(tag, x + 18, vy + vh - 13, tc);
        g.small(false);
        int ty = vy + vh + 3;
        g.text(fit(g, c.name(), w - 10), x + 6, ty, WHITE);
        g.bold(false);
        g.small(true);
        g.text(fit(g, c.desc(), w - 10), x + 6, ty + 9, SUB);
        g.small(false);
        int by = y + h - 17;
        if (own) {
            if (eq)
                buttonI(g, x + 5, by, w - 10, 14, "close", "QUITAR", 0xFF7A2D26, WHITE, () -> {
                    Config.set(c.slot(), null);
                    Config.save();
                });
            else
                buttonI(g, x + 5, by, w - 10, 14, "check", "EQUIPAR", Gfx.mix(0xFF18303C, a, 0.45f), WHITE, () -> {
                    this.trying.remove(c.slot());
                    tryOrig.remove(c.slot());
                    Config.set(c.slot(), c.id());
                    Config.save();
                    pitch = 1.5f;
                    toast(c.name() + " equipado");
                });
        } else {
            buttonI(g, x + 5, by, w - 10, 14, tryg ? "close" : "eye", tryg ? "DEJAR DE PROBAR" : "PROBAR", tryg ? 0xFF7A2D26 : 0xFF9A6514, WHITE, () -> tryOn(c));
        }
    }

    private void stage(Gfx g, int x, int y, int w, int h) {
        int a = acc();
        Fx.rr(g, x, y, w, h, 6, 0xFF222B3A);
        Fx.rrg(g, x + 1, y + 1, w - 2, h - 2, 5, 0xFF0E1520, 0xFF090D15);
        spacedTitle(g, "VISTA PREVIA", x + 8, y + 8);
        if (!trying.isEmpty()) {
            String p = "PROBANDO";
            g.bold(true);
            g.small(true);
            Fx.rr(g, x + w - 8 - g.width(p) - 8, y + 6, g.width(p) + 8, 11, 5, Gfx.alpha(GOLD & 0xFFFFFF, 0x30));
            g.text(p, x + w - 8 - g.width(p) - 4, y + 7, GOLD);
            g.bold(false);
            g.small(false);
        }
        int ph2 = y + h - 56;
        Fx.rr(g, x + 4, y + 20, w - 8, ph2 - y - 20, 4, 0xFF0B111A);
        Fx.radial(g, x + w / 2, ph2 - 24, w / 2 - 6, (ph2 - y - 20) / 2, a & 0xFFFFFF, 56, 6);
        Fx.ellipse(g, x + w / 2, ph2 - 12, 34, 5, accA(0x28));
        Fx.ellipse(g, x + w / 2, ph2 - 12, 24, 3, Gfx.alpha(0x000000, 0x50));
        boolean ok = Config.enabled && g.preview(x + 4, y + 20, x + w - 4, ph2, mx, my);
        if (!ok) {
            int cx = x + w / 2, cy = (y + 20 + ph2) / 2;
            if (!Config.enabled) {
                Icons.draw(g, "eye", cx, cy - 8, 2, 0xFF3A4556);
                centered(g, "Cosméticos ocultos", cx, cy + 6, SUB);
            } else {
                String cape = Config.get("cape"), wings = Config.get("wings"), hat = Config.get("hat"), pet = Config.get("pet");
                if (!Art.equipped(g, x + 8, y + 24, w - 16, ph2 - y - 40, cape, wings, hat, pet)) {
                    int sc = Math.max(2, Math.min(4, (ph2 - y - 40) / 40));
                    Art.figure(g, cx, cy + 4, sc, time, cape, wings, hat, pet);
                }
                g.small(true);
                centered(g, "Entra a un mundo para verlo en 3D", cx, ph2 - 8, SUB);
                g.small(false);
            }
        }
        int by = y + h - 50;
        if (Config.get("pet") != null) {
            int idx = 0;
            for (int i = 0; i < Config.PET_POSES.length; i++) if (Config.PET_POSES[i].equals(Config.petPose)) idx = i;
            final int cur = idx;
            buttonI(g, x + 6, by, w - 12, 14, "dragon", "Pose: " + cc.snow.cosmetics.Catalog.poseName(Config.get("pet"), cur), 0xFF2A3446, TXT, () -> {
                Config.petPose = Config.PET_POSES[(cur + 1) % Config.PET_POSES.length];
                Config.revision++;
                Config.save();
            });
        }
        buttonI(g, x + 6, by + 17, w - 12, 14, Config.enabled ? "eye" : "lock", "Mostrar: " + (Config.enabled ? "Sí" : "No"), 0xFF2A3446, TXT, () -> {
            Config.enabled = !Config.enabled;
            Config.revision++;
            Config.save();
        });
        g.small(true);
        centered(g, "F5 para verlo atrás", x + w / 2, by + 36, 0xFF8B949E);
        g.small(false);
    }

    private void settings(Gfx g, int bx, int by, int bw, int bh) {
        int sw = 104;
        sideBg(g, bx, by, sw, bh);
        spacedTitle(g, "AJUSTES", bx + 9, by + 8);
        int y = by + 21;
        for (int i = 0; i < MenuData.SETTING_GROUPS.length; i++) {
            final int gi = i;
            sideBtn(g, bx + 6, y, sw - 12, MenuData.SETTING_GROUPS[i], SET_ICONS[Math.min(i, SET_ICONS.length - 1)], setGroup == i, () -> {
                setGroup = gi;
                setScroll = 0;
            });
            y += 19;
        }
        final int dataIdx = MenuData.SETTING_GROUPS.length;
        sideBtn(g, bx + 6, y, sw - 12, "Datos", "server", setGroup == dataIdx, () -> {
            setGroup = dataIdx;
            setScroll = 0;
        });
        int x0 = bx + sw + 16, w = bw - sw - 32, ry = by + 10;
        if (setGroup == dataIdx) {
            g.bold(true);
            g.text("Datos del cliente", x0, ry, WHITE);
            g.bold(false);
            Fx.rr(g, x0, ry + 11, 22, 2, 1, acc());
            g.small(true);
            g.text("Se guardan en config/snow-client.json", x0, ry + 20, SUB);
            g.small(false);
            buttonI(g, x0, ry + 42, 170, 16, "gear", "RESTABLECER AJUSTES", 0xFF2A3446, TXT, () -> {
                ClientConfig.resetSettings();
                ClientConfig.save();
                toast("Ajustes restablecidos");
            });
            buttonI(g, x0, ry + 64, 170, 16, "rotate-left", "RESTABLECER TODO", 0xFF7A2D26, WHITE, () -> {
                ClientConfig.profiles.clear();
                ClientConfig.fav.clear();
                ClientConfig.resetEmotes();
                ClientConfig.resetSettings();
                for (String p : MenuData.PROFILE_PRESETS) ClientConfig.profiles.put(p, ClientConfig.presetProfile(p));
                ClientConfig.profile = "Default";
                ClientConfig.save();
                toast("Todo restablecido");
            });
            return;
        }
        String group = MenuData.SETTING_GROUPS[setGroup];
        g.bold(true);
        g.text(group, x0, ry, WHITE);
        g.bold(false);
        Fx.rr(g, x0, ry + 11, 22, 2, 1, acc());
        ry += 20;
        List<MenuData.Setting> rows = new ArrayList<>();
        for (MenuData.Setting s : MenuData.SETTINGS) if (s.group().equals(group)) rows.add(s);
        int rh = 32;
        int vis = Math.max(1, (bh - 30 - 8) / rh);
        setScroll = Math.max(0, Math.min(setScroll, Math.max(0, rows.size() - vis)));
        for (int i = setScroll; i < Math.min(rows.size(), setScroll + vis); i++) {
            MenuData.Setting s = rows.get(i);
            float te = ease((viewT - (i - setScroll) * 0.05f) / 0.25f);
            int yy = ry + Math.round((1f - te) * 8);
            boolean hv = hover(x0 - 6, ry, w + 6, rh - 2);
            float t = anim("sr" + s.id(), hv ? 1f : 0f);
            if (t > 0.02f) Fx.rr(g, x0 - 6, yy, w + 6, rh - 2, 4, Gfx.alpha(0xFFFFFF, (int) (10 * t)));
            g.fill(x0, yy + rh - 2, x0 + w - 4, yy + rh - 1, 0xFF1B2230);
            g.bold(true);
            g.text(fit(g, s.label(), w - 170), x0, yy + 5, WHITE);
            g.bold(false);
            g.small(true);
            g.text(fit(g, s.desc(), w - 170), x0, yy + 17, SUB);
            g.small(false);
            settingControl(g, s, x0 + w - 150, yy + 4, 142);
            ry += rh;
        }
        scrollbar(g, x0 + w, by + 30, bh - 40, setScroll, vis, rows.size());
    }

    private String settingValue(MenuData.Setting s) {
        return s.id().equals("showOwn") ? String.valueOf(Config.enabled) : ClientConfig.setting(s.id());
    }

    private void putSetting(MenuData.Setting s, String v) {
        ClientConfig.settings.put(s.id(), v);
        if (s.id().equals("showOwn")) {
            Config.enabled = "true".equals(v);
            Config.revision++;
            Config.save();
        }
        ClientConfig.save();
    }

    private void settingControl(Gfx g, MenuData.Setting s, int x, int y, int w) {
        String v = settingValue(s);
        switch (s.type()) {
            case "toggle" -> toggleSwitch(g, x + w - 28, y + 6, "true".equals(v), () -> putSetting(s, "true".equals(v) ? "false" : "true"));
            case "select" -> {
                if (s.id().equals("accent")) {
                    int dot = switch (v) {
                        case "Violeta" -> 0xFFA78BFA;
                        case "Rosa" -> 0xFFFF69B4;
                        case "Verde" -> 0xFF48FF8C;
                        case "Naranja" -> 0xFFFFA63C;
                        default -> 0xFF00F2FE;
                    };
                    Fx.glow(g, x - 14, y + 7, 8, 8, 4, dot & 0xFFFFFF, 40, 2);
                    Fx.rr(g, x - 14, y + 7, 8, 8, 4, dot);
                }
                selector(g, x + 6, y + 4, w - 6, v, () -> {
                    int idx = 0;
                    for (int i = 0; i < s.options().length; i++) if (s.options()[i].equals(v)) idx = i;
                    putSetting(s, s.options()[(idx + 1) % s.options().length]);
                });
            }
            default -> {
                int val = 0;
                try {
                    val = Integer.parseInt(v);
                } catch (NumberFormatException ignored) {
                }
                String vs = val + s.unit();
                g.text(vs, x + w - g.width(vs), y, acc());
                slider(g, x + 6, y + 17, w - 14, val, s.min(), s.max(), nv -> putSetting(s, String.valueOf(nv)));
            }
        }
    }
}
