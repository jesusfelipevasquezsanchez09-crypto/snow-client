package cc.snow.cosmetics.ui;

import net.minecraft.util.Identifier;

final class Art {
    private Art() {
    }

    private static final java.util.Map<String, int[]> PAL = new java.util.HashMap<>();

    static {
        PAL.put("galaxia", new int[]{0xFF8A6BFF, 0xFF1A1450});
        PAL.put("nebulosa", new int[]{0xFFE070F0, 0xFF3A1450});
        PAL.put("nieve", new int[]{0xFFF4FAFF, 0xFF9DBBD8});
        PAL.put("negro", new int[]{0xFF4A505C, 0xFF0C0E12});
        PAL.put("cosmos", new int[]{0xFFA77BFF, 0xFF1C1240});
        PAL.put("fuego", new int[]{0xFFFFB13A, 0xFF8A1A0A});
        PAL.put("aurora", new int[]{0xFF5CF2C0, 0xFF1A4A8A});
        PAL.put("oceano", new int[]{0xFF4FC3F7, 0xFF0B3A6E});
        PAL.put("oro", new int[]{0xFFFFE07A, 0xFF8A6210});
        PAL.put("snow", new int[]{0xFFBFE6FF, 0xFF2C6FB8});
        PAL.put("negras", new int[]{0xFF3A3F4A, 0xFF08090C});
        PAL.put("dragon_lunar", new int[]{0xFF6CC4FF, 0xFF0A1230});
        PAL.put("angel", new int[]{0xFFFFFFFF, 0xFFB9C6D6});
    }

    static int[] pal(String id) {
        if (id == null) return PAL.get("snow");
        for (String k : PAL.keySet()) if (id.endsWith("_" + k)) return PAL.get(k);
        return PAL.get("snow");
    }

    static Identifier capeTex(String id) {
        if (id == null) return null;
        if (id.equals(cc.snow.cosmetics.Catalog.CAPE_SNOW)) return Identifier.of("snow_cosmetics", "textures/cape/snow_client.png");
        if (id.equals(cc.snow.cosmetics.Catalog.CAPE_EMBLEM)) return Identifier.of("snow_cosmetics", "textures/cape/snow_emblem.png");
        String t = cc.snow.cosmetics.Catalog.theme(id, "cape_");
        return t == null ? null : Identifier.of("snow_cosmetics", "textures/cape/" + t + "_emblem.png");
    }

    static boolean capeReal(Gfx g, String id, int cx, int cy, int h) {
        Identifier tex = capeTex(id);
        if (tex == null) return false;
        int w = h * 10 / 16;
        g.fill(cx - w / 2 - 1, cy - h / 2 - 1, cx + w / 2 + 1, cy + h / 2 + 1, 0xFF05080D);
        g.region(tex, cx - w / 2, cy - h / 2, w, 8, 8, 80, 128, 512, 256);
        return true;
    }

    static void band(Gfx g, String id, int cx, int cy, int c) {
        int[] p = pal(id);
        int ox = cx - 4 * c, oy = cy - 4 * c;
        g.fill(ox, oy, ox + 8 * c, oy + 8 * c, 0xFF3B2A1E);
        g.fill(ox, oy + 4 * c, ox + 8 * c, oy + 8 * c, 0xFFB98A68);
        g.fill(ox - c / 2, oy + 2 * c, ox + 8 * c + c / 2, oy + 4 * c, p[0]);
        g.fill(ox - c / 2, oy + 3 * c, ox + 8 * c + c / 2, oy + 4 * c, p[1]);
        g.fill(ox + 8 * c, oy + 2 * c, ox + 9 * c + c / 2, oy + 3 * c, p[0]);
        g.fill(ox + 8 * c + c / 2, oy + 3 * c, ox + 10 * c, oy + 5 * c, p[1]);
        g.fill(ox + 3 * c, oy + 2 * c + c / 3, ox + 5 * c, oy + 4 * c - c / 3, 0xFFFFFFFF);
    }

    private static final java.util.Map<String, Boolean> HAS_THUMB = new java.util.HashMap<>();

    private static Identifier thumbTex(String id) {
        return Identifier.of("snow_cosmetics", "textures/thumb/" + id + ".png");
    }

    static boolean hasThumb(String id) {
        if (id == null || id.startsWith("cape")) return false;
        Boolean has = HAS_THUMB.get(id);
        if (has == null) {
            try {
                has = net.minecraft.client.MinecraftClient.getInstance().getResourceManager().getResource(thumbTex(id)).isPresent();
            } catch (Exception e) {
                has = false;
            }
            HAS_THUMB.put(id, has);
        }
        return has;
    }

    static boolean thumb(Gfx g, String id, int cx, int cy, int maxW, int maxH) {
        if (!hasThumb(id)) return false;
        Identifier tex = thumbTex(id);
        int w = Math.min(maxW, maxH * 384 / 240), h = w * 240 / 384;
        g.tex(tex, cx - w / 2, cy - h / 2, w, 384, 240);
        return true;
    }

    static boolean equipped(Gfx g, int x, int y, int w, int h, String cape, String wings, String hat, String pet) {
        boolean hw = hasThumb(wings), hh = hasThumb(hat), hp = hasThumb(pet), hc = cape != null && capeTex(cape) != null;
        if (!hw && !hh && !hp && !hc) return false;
        int cx = x + w / 2;
        if (hw) thumb(g, wings, cx, y + h * 36 / 100, w * 115 / 100, h * 70 / 100);
        if (hc) capeReal(g, cape, cx, y + h * 46 / 100, Math.min(h * 36 / 100, (w * 34 / 100) * 16 / 10));
        if (hh) thumb(g, hat, cx, y + h * 13 / 100, w * 70 / 100, h * 26 / 100);
        if (hp) thumb(g, pet, x + w * 74 / 100, y + h * 80 / 100, w * 50 / 100, h * 34 / 100);
        return true;
    }

    static void forItem(Gfx g, String id, String slot, boolean custom, int cx, int cy, int scale, float t) {
        switch (slot) {
            case "cape" -> {
                if (custom || !capeReal(g, id, cx, cy, 16 * (scale + 1))) cape(g, cx, cy, scale + 1, t, custom);
            }
            case "wings" -> wings(g, cx, cy, scale, t, pal(id));
            case "hat" -> band(g, id, cx, cy, scale + 1);
            case "pet" -> pet(g, id, cx, cy, scale, t);
            default -> {
            }
        }
    }

    static void figure(Gfx g, int cx, int cy, int c, float t, String cape, String wings, String hat, String pet) {
        int ox = cx - 4 * c, top = cy - 16 * c;
        if (wings != null) wings(g, cx, top + 13 * c, c, t, pal(wings));
        g.fill(ox, top, ox + 8 * c, top + 8 * c, 0xFF3B2A1E);
        g.fill(ox - 4 * c, top + 8 * c, ox, top + 20 * c, 0xFFB98A68);
        g.fill(ox + 8 * c, top + 8 * c, ox + 12 * c, top + 20 * c, 0xFFB98A68);
        g.fill(ox, top + 8 * c, ox + 8 * c, top + 20 * c, 0xFF2E8B8B);
        g.fill(ox, top + 20 * c, ox + 8 * c, top + 32 * c, 0xFF3A3F8C);
        g.fill(ox + 4 * c - c / 3, top + 20 * c, ox + 4 * c + c / 3, top + 32 * c, 0xFF2C3070);
        if (hat != null) {
            int[] p = pal(hat);
            g.fill(ox - c / 2, top + 2 * c, ox + 8 * c + c / 2, top + 4 * c, p[0]);
            g.fill(ox + 3 * c, top + 2 * c, ox + 5 * c, top + 6 * c, p[1]);
        }
        if (cape != null && !capeReal(g, cape, cx, top + 8 * c + 8 * c, 16 * c)) cape(g, cx, top + 16 * c, c, t, true);
        if (pet != null) pet(g, pet, cx + 14 * c, top + 4 * c, Math.max(1, c / 2), t);
    }

    private static void r(Gfx g, int ox, int oy, int c, int x, int y, int w, int h, int col) {
        g.fill(ox + x * c, oy + y * c, ox + (x + w) * c, oy + (y + h) * c, col);
    }

    static void cape(Gfx g, int cx, int cy, int c, float t, boolean custom) {
        int w = 10, h = 16, ox = cx - w * c / 2, oy = cy - h * c / 2;
        int sway = Math.round((float) Math.sin(t * 1.6f) * 0.9f);
        for (int y = 0; y < h; y++) {
            int xo = ox + Math.round(sway * y / (float) h * c);
            int body = custom ? Gfx.mix(0xFF4A5A6A, 0xFF1E2630, y / (float) h) : Gfx.mix(0xFF16457F, 0xFF071326, y / (float) h);
            g.fill(xo, oy + y * c, xo + w * c, oy + (y + 1) * c, body);
            if (!custom) {
                g.fill(xo, oy + y * c, xo + c, oy + (y + 1) * c, 0xFF82CDFF);
                g.fill(xo + (w - 1) * c, oy + y * c, xo + w * c, oy + (y + 1) * c, 0xFF82CDFF);
            }
        }
        g.fill(ox, oy, ox + w * c, oy + c, custom ? 0xFF8A98A8 : 0xFF82CDFF);
        if (custom) return;
        String[] s = {".####", "#....", "#....", ".###.", "....#", "....#", "####."};
        int sx = ox + 2 * c + c / 2, sy = oy + 4 * c;
        for (int y = 0; y < s.length; y++)
            for (int x = 0; x < 5; x++)
                if (s[y].charAt(x) == '#') g.fill(sx + x * c + Math.round(sway * (y + 4) / 16f * c), sy + y * c, sx + (x + 1) * c + Math.round(sway * (y + 4) / 16f * c), sy + (y + 1) * c, 0xFFFFFFFF);
    }

    static void wings(Gfx g, int cx, int cy, int c, float t) {
        wings(g, cx, cy, c, t, PAL.get("dragon_lunar"));
    }

    static void wings(Gfx g, int cx, int cy, int c, float t, int[] p) {
        int[] len = {2, 5, 8, 10, 12, 13, 13, 12, 10, 9, 7, 5, 3, 2};
        float flap = 0.88f + 0.12f * (float) Math.sin(t * 4f);
        int oy = cy - len.length * c / 2;
        g.fill(cx - c / 2, oy, cx + c / 2 + 1, oy + len.length * c, Gfx.mix(p[1], 0xFF000000, 0.3f));
        for (int side = -1; side <= 1; side += 2)
            for (int row = 0; row < len.length; row++) {
                int l = Math.max(1, Math.round(len[row] * flap));
                for (int i = 0; i < l; i++) {
                    float k = i / (float) Math.max(1, l - 1);
                    int col = i == l - 1 ? p[0] : Gfx.mix(p[1], p[0], k * 0.85f);
                    int x = cx + side * (c + i * c) - (side < 0 ? c : 0);
                    g.fill(x, oy + row * c, x + c, oy + (row + 1) * c, col);
                }
            }
    }

    static void dragon(Gfx g, int cx, int cy, int c, float t) {
        int ox = cx - 12 * c, oy = cy - 6 * c;
        int B = 0xFF1F63D6, D = 0xFF143F98, L = 0xFFA5DCFF, H = 0xFFEAF6FF, E = 0xFF8FFCFF, W = 0xFF3C8CFF;
        int wob = Math.round((float) Math.sin(t * 3f));
        int fl = Math.round((float) Math.sin(t * 5f) * 1.5f);
        r(g, ox, oy, c, 0, 7 + wob, 3, 2, D);
        r(g, ox, oy, c, 3, 6, 3, 3, B);
        r(g, ox, oy, c, 6, 4, 9, 6, B);
        r(g, ox, oy, c, 7, 8, 7, 2, L);
        for (int i = 7; i < 14; i += 2) r(g, ox, oy, c, i, 3, 1, 1, H);
        r(g, ox, oy, c, 9, 2 + fl, 5, 2, W);
        r(g, ox, oy, c, 10, 0 + fl, 3, 2, W);
        r(g, ox, oy, c, 15, 2, 3, 4, B);
        r(g, ox, oy, c, 17, 1, 5, 4, B);
        r(g, ox, oy, c, 21, 3, 3, 2, B);
        r(g, ox, oy, c, 17, 0, 1, 1, H);
        r(g, ox, oy, c, 19, 0, 1, 1, H);
        r(g, ox, oy, c, 19, 2, 1, 1, E);
        r(g, ox, oy, c, 8, 10, 2, 2, D);
        r(g, ox, oy, c, 13, 10, 2, 2, D);
    }

    private static final String[] PENGUIN = {
            "...KKKK...", "..KKKKKK..", ".KKWWWWKK.", ".KWEWWEWK.", ".KWWOOWWK.", "BBBBBBBBBB", ".KKWWWWKK.", "KKKWWWWKKK",
            "KK.WWWWW.KK", ".K.WWWWW.K.", "..KWWWWWK..", "...OO.OO..."};
    private static final String[] FOX = {
            "W.....W.........", "WP...WP.........", "WWWWWWW.....WWW.", "WEWWWEW....WWWWW", "WWWNWWW...WWWWWW", ".WWWWWWWWWWWWWW.",
            "..WWWWWWWWWWW...", "..WWWWWWWWWWW...", "..W.W.....W.W...", "..W.W.....W.W..."};
    private static final String[] OWL = {
            ".W......W.", ".WWWWWWWW.", "WWYYWWYYWW", "WWYDWWDYWW", "WWWWBBWWWW", "WWWWWWWWWW", "WWSWWWSWWW", "WWWWSWWWWW",
            "WSWWWWWSWW", ".WWWWWWWW.", "..G....G.."};

    private static int petCol(char ch) {
        return switch (ch) {
            case 'K' -> 0xFF141A28; case 'W' -> 0xFFF2F6FF; case 'O' -> 0xFFFF9424; case 'B' -> 0xFF3F9EFF; case 'E' -> 0xFF0A0C12;
            case 'P' -> 0xFFFFB8CC; case 'N' -> 0xFF101218; case 'Y' -> 0xFFFFD233; case 'D' -> 0xFF07080C; case 'S' -> 0xFF3A4050;
            case 'G' -> 0xFF8E95A6; default -> 0;
        };
    }

    private static void pix(Gfx g, String[] rows, int cx, int cy, int c, float t, int bob) {
        int h = rows.length, w = 0;
        for (String r : rows) w = Math.max(w, r.length());
        int ox = cx - w * c / 2, oy = cy - h * c / 2 + Math.round((float) Math.sin(t * 3f) * bob);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < rows[y].length(); x++) {
                int col = petCol(rows[y].charAt(x));
                if (col != 0) g.fill(ox + x * c, oy + y * c, ox + (x + 1) * c, oy + (y + 1) * c, col);
            }
    }

    static void pet(Gfx g, String id, int cx, int cy, int c, float t) {
        if (id == null || id.equals(cc.snow.cosmetics.Catalog.PET_DRAGON_AZUL)) dragon(g, cx, cy, c, t);
        else if (id.equals("pet_pinguino")) pix(g, PENGUIN, cx, cy, c, t, 1);
        else if (id.equals("pet_zorro")) pix(g, FOX, cx, cy, c, t, 0);
        else if (id.equals("pet_buho")) pix(g, OWL, cx, cy, c, t, 2);
        else dragon(g, cx, cy, c, t);
    }

    static void forSlot(Gfx g, String slot, boolean custom, int cx, int cy, int scale, float t) {
        switch (slot) {
            case "cape" -> cape(g, cx, cy, scale + 1, t, custom);
            case "wings" -> wings(g, cx, cy, scale, t);
            case "pet" -> dragon(g, cx, cy, scale, t);
            default -> {
            }
        }
    }
}
