package cc.snow.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

public final class Hooks {
    private Hooks() {
    }

    public static final List<Consumer<Object>> HUD = new ArrayList<>();
    private static Set<String> unsupported;

    public static boolean supported(String modId) {
        if (unsupported == null) {
            Set<String> s = new HashSet<>();
            try (InputStream in = Hooks.class.getResourceAsStream("/assets/snow_cosmetics/unsupported.json")) {
                if (in != null) {
                    JsonArray a = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonArray();
                    for (var e : a) s.add(e.getAsString());
                }
            } catch (Exception e) {
                SnowCosmetics.LOG.warn("unsupported.json: {}", e.toString());
            }
            unsupported = s;
        }
        return !unsupported.contains(modId);
    }

    public static void boot(String... classes) {
        for (String c : classes) {
            try {
                Class.forName(c).getMethod("init").invoke(null);
            } catch (ClassNotFoundException e) {
            } catch (Throwable t) {
                SnowCosmetics.LOG.warn("No se pudo iniciar {}: {}", c, t.toString());
            }
        }
    }

    public static void drawHud(Object ctx) {
        for (Consumer<Object> h : HUD) {
            try {
                h.accept(ctx);
            } catch (Throwable t) {
                SnowCosmetics.LOG.warn("HUD: {}", t.toString());
            }
        }
    }
}
