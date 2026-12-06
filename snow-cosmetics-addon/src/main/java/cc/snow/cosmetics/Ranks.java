package cc.snow.cosmetics;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class Ranks {
    public static final String[] IDS = {"owner", "manager", "admin", "srmod", "mod", "srstaff", "staff", "partner", "famoso", "mediaplus", "media", "snowplus", "comprador"};

    private static final Map<String, String> names = new ConcurrentHashMap<>();
    private static long lastModified = -1;
    private static long lastCheck = 0;

    private Ranks() {
    }

    private static Path file() {
        return Config.dir().resolve("snow-ranks.json");
    }

    public static String of(String name) {
        return name == null ? null : names.get(Remote.lower(name));
    }

    private static final String[] GLYPHS = new String[IDS.length];

    static {
        for (int i = 0; i < IDS.length; i++) GLYPHS[i] = String.valueOf((char) (0xE001 + i));
    }

    public static String glyph(String rankId) {
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(rankId)) return GLYPHS[i];
        return null;
    }

    public static void poll() {
        long now = System.currentTimeMillis();
        if (now - lastCheck < 1000) return;
        lastCheck = now;
        try {
            Path f = file();
            if (!Files.exists(f)) {
                if (lastModified != -1) { names.clear(); lastModified = -1; }
                return;
            }
            long m = Files.getLastModifiedTime(f).toMillis();
            if (m == lastModified) return;
            lastModified = m;
            JsonElement root = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8));
            names.clear();
            if (root.isJsonObject() && root.getAsJsonObject().has("names") && root.getAsJsonObject().get("names").isJsonObject()) {
                JsonObject o = root.getAsJsonObject().getAsJsonObject("names");
                for (Map.Entry<String, JsonElement> e : o.entrySet())
                    if (!e.getValue().isJsonNull() && glyph(e.getValue().getAsString()) != null) names.put(e.getKey().toLowerCase(Locale.ROOT), e.getValue().getAsString());
            }
        } catch (Exception e) {
            SnowCosmetics.LOG.warn("No se pudo leer snow-ranks.json: {}", e.toString());
        }
    }
}
