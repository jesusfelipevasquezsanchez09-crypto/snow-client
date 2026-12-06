package cc.snow.cosmetics.ui;

final class Fx {
    private Fx() {
    }

    private static int inset(int r, int row) {
        double dy = r - row - 0.5;
        return (int) Math.round(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
    }

    private static int rad(int w, int h, int r) {
        return Math.max(0, Math.min(r, Math.min(w, h) / 2));
    }

    static void rr(Gfx g, int x, int y, int w, int h, int r, int c) {
        if (w <= 0 || h <= 0) return;
        r = rad(w, h, r);
        for (int i = 0; i < r; i++) {
            int in = inset(r, i);
            g.fill(x + in, y + i, x + w - in, y + i + 1, c);
            g.fill(x + in, y + h - 1 - i, x + w - in, y + h - i, c);
        }
        g.fill(x, y + r, x + w, y + h - r, c);
    }

    static void rrb(Gfx g, int x, int y, int w, int h, int r, int fill, int border) {
        rr(g, x, y, w, h, r, border);
        rr(g, x + 1, y + 1, w - 2, h - 2, Math.max(0, r - 1), fill);
    }

    private static int step(int h) {
        return h > 120 ? 4 : h > 60 ? 3 : h > 28 ? 2 : 1;
    }

    static void vgrad(Gfx g, int x, int y, int w, int h, int c1, int c2) {
        if (h <= 0) return;
        int st = step(h);
        for (int i = 0; i < h; i += st) g.fill(x, y + i, x + w, y + Math.min(h, i + st), Gfx.mix(c1, c2, h == 1 ? 0 : Math.min(h - 1, i + st / 2) / (float) (h - 1)));
    }

    static void rrg(Gfx g, int x, int y, int w, int h, int r, int c1, int c2) {
        rrg(g, x, y, w, h, r, c1, c2, true, true);
    }

    static void rrg(Gfx g, int x, int y, int w, int h, int r, int c1, int c2, boolean top, boolean bottom) {
        if (w <= 0 || h <= 0) return;
        r = rad(w, h, r);
        int st = step(h);
        int i = 0;
        while (i < h) {
            int in = top && i < r ? inset(r, i) : bottom && (h - 1 - i) < r ? inset(r, h - 1 - i) : 0;
            int n = 1;
            if (in == 0) {
                int lim = bottom ? h - r : h;
                while (n < st && i + n < lim && !(top && i + n < r)) n++;
            }
            g.fill(x + in, y + i, x + w - in, y + i + n, Gfx.mix(c1, c2, h == 1 ? 0 : Math.min(h - 1, i + n / 2) / (float) (h - 1)));
            i += n;
        }
    }

    static void hgrad(Gfx g, int x, int y, int w, int h, int c1, int c2) {
        if (w <= 0) return;
        int step = Math.max(1, w / 48);
        for (int i = 0; i < w; i += step) g.fill(x + i, y, x + Math.min(w, i + step), y + h, Gfx.mix(c1, c2, w == 1 ? 0 : i / (float) (w - 1)));
    }

    static void glow(Gfx g, int x, int y, int w, int h, int r, int rgb, int alpha, int layers) {
        for (int i = layers; i >= 1; i--) rr(g, x - i, y - i, w + i * 2, h + i * 2, r + i, Gfx.alpha(rgb, alpha * (layers - i + 1) / layers));
    }

    static void shadow(Gfx g, int x, int y, int w, int h, int r, int layers, int alpha) {
        for (int i = layers; i >= 1; i--) rr(g, x - i + 1, y - i + 4, w + i * 2 - 2, h + i * 2 - 2, r + i, Gfx.alpha(0x000000, alpha / layers));
    }

    static void ellipse(Gfx g, int cx, int cy, int rx, int ry, int c) {
        if (rx <= 0 || ry <= 0) return;
        int step = ry <= 14 ? 1 : ry <= 40 ? 2 : Math.max(3, ry / 24);
        for (int dy = -ry; dy < ry; dy += step) {
            double t = (dy + step * 0.5) / ry;
            int hw = (int) Math.round(rx * Math.sqrt(Math.max(0, 1 - t * t)));
            if (hw > 0) g.fill(cx - hw, cy + dy, cx + hw, cy + Math.min(ry, dy + step), c);
        }
    }

    static void radial(Gfx g, int cx, int cy, int rx, int ry, int rgb, int alpha, int steps) {
        steps = Math.max(steps, Math.min(14, Math.max(rx, ry) / 6));
        int each = Math.max(1, Math.round(alpha / (float) steps));
        for (int i = steps; i >= 1; i--) {
            float k = i / (float) steps;
            ellipse(g, cx, cy, Math.round(rx * k), Math.round(ry * k), Gfx.alpha(rgb, each));
        }
    }

    static void spaced(Gfx g, String s, int x, int y, int c, int gap) {
        spaced(g, s, x, y, c, gap, true);
    }

    static void spaced(Gfx g, String s, int x, int y, int c, int gap, boolean bold) {
        boolean ob = g.isBold();
        g.bold(bold);
        for (int i = 0; i < s.length(); i++) {
            String ch = String.valueOf(s.charAt(i));
            g.text(ch, x, y, c);
            x += g.width(ch) + gap;
        }
        g.bold(ob);
    }

    static int spacedWidth(Gfx g, String s, int gap) {
        return spacedWidth(g, s, gap, true);
    }

    static int spacedWidth(Gfx g, String s, int gap, boolean bold) {
        boolean ob = g.isBold();
        g.bold(bold);
        int w = 0;
        for (int i = 0; i < s.length(); i++) w += g.width(String.valueOf(s.charAt(i))) + gap;
        g.bold(ob);
        return Math.max(0, w - gap);
    }

    static void spacedCentered(Gfx g, String s, int cx, int y, int c, int gap) {
        spaced(g, s, cx - spacedWidth(g, s, gap) / 2, y, c, gap);
    }

    static void spacedCentered(Gfx g, String s, int cx, int y, int c, int gap, boolean bold) {
        spaced(g, s, cx - spacedWidth(g, s, gap, bold) / 2, y, c, gap, bold);
    }

    static String fit(Gfx g, String s, int maxW) {
        if (g.width(s) <= maxW) return s;
        while (s.length() > 1 && g.width(s + "..") > maxW) s = s.substring(0, s.length() - 1);
        return s + "..";
    }

    static java.util.List<String> wrap(Gfx g, String s, int maxW, int lines) {
        java.util.List<String> all = new java.util.ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String w : s.split(" ")) {
            String t = cur.length() == 0 ? w : cur + " " + w;
            if (g.width(t) <= maxW || cur.length() == 0) cur = new StringBuilder(t);
            else {
                all.add(cur.toString());
                cur = new StringBuilder(w);
            }
        }
        if (cur.length() > 0) all.add(cur.toString());
        java.util.List<String> out = new java.util.ArrayList<>();
        for (int i = 0; i < all.size() && i < lines; i++) out.add(all.get(i));
        if (all.size() > lines) {
            StringBuilder rest = new StringBuilder();
            for (int i = lines - 1; i < all.size(); i++) rest.append(i > lines - 1 ? " " : "").append(all.get(i));
            out.set(lines - 1, rest.toString());
        }
        for (int k = 0; k < out.size(); k++) out.set(k, fit(g, out.get(k), maxW));
        return out;
    }
}
