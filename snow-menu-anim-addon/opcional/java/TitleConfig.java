package cc.snow.menuanim;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Preferencias del menu de titulo de cada jugador (config/snow-menu-title.json). Se cambian en el boton "Personalizar" del menu.
 * Fondo propio: pon un PNG en config/snow-menu/fondo.png y elige "Imagen propia".
 */
public final class TitleConfig {
    public static final String[] BG_IDS = {"aldea", "navidad", "desierto", "estrellas", "panorama", "imagen", "color"};
    public static final String[] BG_NAMES = {"Aldea nevada", "Navidad", "Desierto", "Estrellas", "Panorama de Minecraft", "Imagen propia", "Color liso"};
    public static final int[] BG_THUMB = {0xFF2A4A6B, 0xFF7A2A35, 0xFFC98A4B, 0xFF16213E, 0xFF3E6B3A, 0xFF555A6B, 0xFF1F2A3A};
    public static final int[] ACCENTS = {0xFF7AD6FA, 0xFFC49CE8, 0xFFFF8FB8, 0xFF7DE3A0, 0xFFFFB067, 0xFFFF7A7A};

    public static String background = "aldea";
    public static int dim = 45, spin = 40, zoom = 100, skinSize = 100, accentIdx = 0;
    public static boolean panel = true, media = true, fps = true, hint = true, name = true, skin = true, follow = true;
    private static boolean loaded;

    private TitleConfig() {
    }

    public static void ensure() {
        if (loaded) return;
        loaded = true;
        load();
    }

    public static int accent() {
        ensure();
        return ACCENTS[Math.max(0, Math.min(ACCENTS.length - 1, accentIdx))];
    }

    /** Interruptores de elementos del menu: skin, panel, media, fps, hint, name. */
    public static boolean flag(String key) {
        ensure();
        return switch (key) {
            case "skin" -> skin;
            case "panel" -> panel;
            case "media" -> media;
            case "fps" -> fps;
            case "hint" -> hint;
            case "name" -> name;
            case "follow" -> follow;
            case "skin2d" -> skin && !TitleWorld.isScene();
            default -> true;
        };
    }

    public static void setFlag(String key, boolean v) {
        switch (key) {
            case "skin" -> skin = v;
            case "follow" -> follow = v;
            case "panel" -> panel = v;
            case "media" -> media = v;
            case "fps" -> fps = v;
            case "hint" -> hint = v;
            case "name" -> name = v;
            default -> {
            }
        }
    }

    public static Path imageFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("snow-menu").resolve("fondo.png");
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("snow-menu-title.json");
    }

    public static void reset() {
        background = "aldea";
        dim = 45;
        spin = 40;
        zoom = 100;
        skinSize = 100;
        accentIdx = 0;
        panel = media = fps = hint = name = skin = follow = true;
        save();
    }

    private static int num(JsonObject o, String k, int def, int min, int max) {
        try {
            return o.has(k) ? Math.max(min, Math.min(max, o.get(k).getAsInt())) : def;
        } catch (Throwable t) {
            return def;
        }
    }

    private static boolean bool(JsonObject o, String k, boolean def) {
        try {
            return o.has(k) ? o.get(k).getAsBoolean() : def;
        } catch (Throwable t) {
            return def;
        }
    }

    private static void load() {
        try {
            Path f = file();
            if (!Files.exists(f)) return;
            JsonObject o = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
            String b = o.has("background") ? o.get("background").getAsString() : background;
            for (String id : BG_IDS) if (id.equals(b)) background = b;
            dim = num(o, "dim", dim, 0, 100);
            spin = num(o, "spin", spin, 0, 100);
            zoom = num(o, "zoom", zoom, 60, 150);
            skinSize = num(o, "skinSize", skinSize, 60, 140);
            accentIdx = num(o, "accent", accentIdx, 0, ACCENTS.length - 1);
            panel = bool(o, "panel", panel);
            media = bool(o, "media", media);
            fps = bool(o, "fps", fps);
            hint = bool(o, "hint", hint);
            name = bool(o, "name", name);
            skin = bool(o, "skin", skin);
            follow = bool(o, "follow", follow);
        } catch (Throwable ignored) {
        }
    }

    public static void save() {
        try {
            JsonObject o = new JsonObject();
            o.addProperty("background", background);
            o.addProperty("dim", dim);
            o.addProperty("spin", spin);
            o.addProperty("zoom", zoom);
            o.addProperty("skinSize", skinSize);
            o.addProperty("accent", accentIdx);
            o.addProperty("panel", panel);
            o.addProperty("media", media);
            o.addProperty("fps", fps);
            o.addProperty("hint", hint);
            o.addProperty("name", name);
            o.addProperty("skin", skin);
            o.addProperty("follow", follow);
            Files.createDirectories(file().getParent());
            Files.writeString(file(), o.toString(), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
        }
    }
}
