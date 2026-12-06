package cc.snow.menuanim;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Identifier;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Preferencias de "Temas" de cada jugador (config/snow-menu-title.json): fondo, fuente de las letras y color de los botones.
 * Fondo propio: pon un PNG en config/snow-menu/fondo.png y elige "Imagen propia".
 */
public final class TitleConfig {
    public static final String[] FONT_IDS = {"outfit", "inter", "montserrat", "nunito", "grotesk", "exo", "rajdhani", "lilita"};
    public static final String[] FONT_NAMES = {"Outfit", "Inter", "Montserrat", "Nunito (redondeada)", "Space Grotesk", "Exo 2 (futurista suave)", "Rajdhani (técnica)", "Lilita One (gruesa)"};
    public static final int[] ACCENTS = {0xFF7AD6FA, 0xFFC49CE8, 0xFFFF8FB8, 0xFF7DE3A0, 0xFFFFB067, 0xFFFF7A7A, 0xFFFFE066, 0xFFE8EEF5, 0xFF5EEAD4, 0xFF7C9CFF};

    /** "aleatorio" (un gif distinto cada vez que inicias Minecraft), el id de un gif, "estrellas", "imagen" o "color". */
    public static String background = "aleatorio";
    public static int dim = 35, speed = 100, accentIdx = 0, hue = 200, fontIdx = -1, parallax = 40, particles = 2;
    /** Animaciones: entrada del panel, suavizado entre cuadros del gif, vaiven y brillo del logo. */
    public static boolean introAnim = true, smooth = true, logoFx = true;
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
        if (accentIdx >= 0 && accentIdx < ACCENTS.length) return ACCENTS[accentIdx];
        return hsv(hue / 360f, 0.55f, 1f);
    }

    private static int hsv(float h, float s, float v) {
        float r = 0, g = 0, b = 0;
        int i = (int) Math.floor(h * 6f);
        float f = h * 6f - i, p = v * (1 - s), q = v * (1 - f * s), t = v * (1 - (1 - f) * s);
        switch (((i % 6) + 6) % 6) {
            case 0 -> { r = v; g = t; b = p; }
            case 1 -> { r = q; g = v; b = p; }
            case 2 -> { r = p; g = v; b = t; }
            case 3 -> { r = p; g = q; b = v; }
            case 4 -> { r = t; g = p; b = v; }
            default -> { r = v; g = p; b = q; }
        }
        return 0xFF000000 | ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255);
    }

    public static int hueColor(int h) {
        return hsv(Math.max(0, Math.min(359, h)) / 360f, 0.55f, 1f);
    }

    /** Id de la fuente elegida, o null para la de Minecraft. */
    public static Identifier fontId() {
        ensure();
        return fontId(fontIdx);
    }

    public static Identifier fontId(int idx) {
        return idx >= 0 && idx < FONT_IDS.length ? Identifier.of("snow_menu_anim", "f_" + FONT_IDS[idx]) : null;
    }

    public static boolean flag(String key) {
        ensure();
        return switch (key) {
            case "intro" -> introAnim;
            case "smooth" -> smooth;
            default -> logoFx;
        };
    }

    public static void setFlag(String key, boolean v) {
        switch (key) {
            case "intro" -> introAnim = v;
            case "smooth" -> smooth = v;
            default -> logoFx = v;
        }
    }

    public static Path imageFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("snow-menu").resolve("fondo.png");
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("snow-menu-title.json");
    }

    public static void reset() {
        background = "aleatorio";
        dim = 35;
        speed = 100;
        accentIdx = 0;
        hue = 200;
        fontIdx = -1;
        parallax = 40;
        particles = 2;
        introAnim = smooth = logoFx = true;
        save();
    }

    private static int num(JsonObject o, String k, int def, int min, int max) {
        try {
            return o.has(k) ? Math.max(min, Math.min(max, o.get(k).getAsInt())) : def;
        } catch (Throwable t) {
            return def;
        }
    }

    private static void load() {
        try {
            Path f = file();
            if (!Files.exists(f)) return;
            JsonObject o = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
            if (o.has("background")) background = o.get("background").getAsString();
            dim = num(o, "dim", dim, 0, 100);
            speed = num(o, "speed", speed, 50, 200);
            accentIdx = num(o, "accent", accentIdx, -1, ACCENTS.length - 1);
            hue = num(o, "hue", hue, 0, 359);
            fontIdx = num(o, "font", fontIdx, -1, FONT_IDS.length - 1);
            parallax = num(o, "parallax", parallax, 0, 100);
            particles = num(o, "particles", particles, 0, 4);
            introAnim = !o.has("intro") || o.get("intro").getAsBoolean();
            smooth = !o.has("smooth") || o.get("smooth").getAsBoolean();
            logoFx = !o.has("logo") || o.get("logo").getAsBoolean();
        } catch (Throwable ignored) {
        }
    }

    public static void save() {
        try {
            JsonObject o = new JsonObject();
            o.addProperty("background", background);
            o.addProperty("dim", dim);
            o.addProperty("speed", speed);
            o.addProperty("accent", accentIdx);
            o.addProperty("hue", hue);
            o.addProperty("font", fontIdx);
            o.addProperty("parallax", parallax);
            o.addProperty("particles", particles);
            o.addProperty("intro", introAnim);
            o.addProperty("smooth", smooth);
            o.addProperty("logo", logoFx);
            Files.createDirectories(file().getParent());
            Files.writeString(file(), o.toString(), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
        }
    }
}
