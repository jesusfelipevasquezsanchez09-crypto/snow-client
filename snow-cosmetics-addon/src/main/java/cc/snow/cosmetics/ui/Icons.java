package cc.snow.cosmetics.ui;

import java.util.HashMap;
import java.util.Map;

final class Icons {
    private Icons() {
    }

    private static final Map<String, String> ALIAS = new HashMap<>();

    static {
        ALIAS.put("run", "person-running");
        ALIAS.put("close", "xmark");
        ALIAS.put("edit", "up-down-left-right");
        ALIAS.put("snow", "snowflake");
        ALIAS.put("down", "chevron-down");
        ALIAS.put("hat", "hat-wizard");
        ALIAS.put("starO", "star-regular");
        ALIAS.put("dot", "circle-check");
        ALIAS.put("search", "magnifying-glass");
    }

    static void draw(Gfx g, String name, int cx, int cy, int scale, int argb) {
        String key = ALIAS.getOrDefault(name, name);
        String glyph = Glyphs.of(key);
        if (glyph == null) glyph = Glyphs.of("cube");
        g.icon(glyph, scale >= 2, cx, cy, argb);
    }

    static String forMod(String id, String cat) {
        String n = Glyphs.mod(id);
        return n != null ? n : cat.equals("combat") ? "hand-fist" : cat.equals("hud") ? "gauge-high" : "gear";
    }

    static String forEmote(String id) {
        String n = Glyphs.emote(id);
        return n != null ? n : "star";
    }

    static String forSlot(String slot) {
        String n = Glyphs.slot(slot);
        return n != null ? n : "star";
    }
}
