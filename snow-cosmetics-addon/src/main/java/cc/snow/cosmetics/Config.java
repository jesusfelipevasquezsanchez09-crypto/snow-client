package cc.snow.cosmetics;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public final class Config {
    public static final String[] SLOTS = {"cape", "wings", "hat", "aura", "pet"};
    public static final String[] PET_POSES = {"fly", "stand", "sit", "sleep", "fire", "play"};
    public static final String[] PET_POSE_NAMES = {"Volando", "De pie", "Sentado", "Dormido", "Lanzando fuego", "Jugando"};

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static boolean enabled = true;
    public static final Map<String, String> equipped = new LinkedHashMap<>();
    public static String petPose = "fly";
    public static final Map<String, String> customCapes = new LinkedHashMap<>();
    public static final Map<String, String> customNames = new LinkedHashMap<>();

    public static final Set<String> owned = new LinkedHashSet<>();
    public static boolean ownedKnown = false;
    public static String api = "";
    public static String secret = "";
    public static String anon = "";

    public static boolean isOwned(String id) {
        return !ownedKnown || owned.contains(id);
    }

    public static int revision = 0;

    private static long lastModified = -1;
    private static long lastCheck = 0;

    private Config() {
    }

    public static Path dir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    public static Path file() {
        return dir().resolve("snow-cosmetics.json");
    }

    public static String get(String slot) {
        return equipped.get(slot);
    }

    public static void set(String slot, String id) {
        if (id == null) equipped.remove(slot);
        else equipped.put(slot, id);
        revision++;
    }

    public static void load() {
        enabled = true;
        equipped.clear();
        customCapes.clear();
        customNames.clear();
        owned.clear();
        ownedKnown = false;
        api = "";
        secret = "";
        anon = "";
        petPose = "fly";
        Path f = file();
        try {
            if (Files.exists(f)) {
                JsonElement root = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8));
                if (root.isJsonObject()) {
                    JsonObject o = root.getAsJsonObject();
                    if (o.has("enabled")) enabled = o.get("enabled").getAsBoolean();
                    if (o.has("petPose") && !o.get("petPose").isJsonNull()) petPose = o.get("petPose").getAsString();
                    if (o.has("equipped") && o.get("equipped").isJsonObject()) {
                        for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("equipped").entrySet())
                            if (!e.getValue().isJsonNull() && !e.getValue().getAsString().isEmpty()) equipped.put(e.getKey(), e.getValue().getAsString());
                    }
                    if (o.has("api") && !o.get("api").isJsonNull()) api = o.get("api").getAsString().replaceAll("/+$", "");
                    if (o.has("secret") && !o.get("secret").isJsonNull()) secret = o.get("secret").getAsString();
                    if (o.has("anon") && !o.get("anon").isJsonNull()) anon = o.get("anon").getAsString();
                    if (o.has("owned") && o.get("owned").isJsonArray()) {
                        ownedKnown = true;
                        for (JsonElement e : o.getAsJsonArray("owned")) if (!e.isJsonNull()) owned.add(e.getAsString());
                    }
                    if (o.has("customCapes") && o.get("customCapes").isJsonObject())
                        for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("customCapes").entrySet()) customCapes.put(e.getKey(), e.getValue().getAsString());
                    if (o.has("customNames") && o.get("customNames").isJsonObject())
                        for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("customNames").entrySet()) customNames.put(e.getKey(), e.getValue().getAsString());
                }
                lastModified = Files.getLastModifiedTime(f).toMillis();
            }
        } catch (Exception e) {
            SnowCosmetics.LOG.warn("No se pudo leer snow-cosmetics.json: {}", e.toString());
        }
        revision++;
    }

    public static void save() {
        try {
            JsonObject o = new JsonObject();
            o.addProperty("version", 1);
            o.addProperty("enabled", enabled);
            JsonObject eq = new JsonObject();
            for (String s : SLOTS) {
                String v = equipped.get(s);
                if (v == null) eq.add(s, com.google.gson.JsonNull.INSTANCE);
                else eq.addProperty(s, v);
            }
            o.add("equipped", eq);
            o.addProperty("petPose", petPose);
            if (ownedKnown) o.add("owned", GSON.toJsonTree(owned));
            if (!api.isEmpty()) o.addProperty("api", api);
            if (!secret.isEmpty()) o.addProperty("secret", secret);
            if (!anon.isEmpty()) o.addProperty("anon", anon);
            o.add("customCapes", GSON.toJsonTree(customCapes));
            o.add("customNames", GSON.toJsonTree(customNames));
            Files.createDirectories(dir());
            Files.writeString(file(), GSON.toJson(o), StandardCharsets.UTF_8);
            lastModified = Files.getLastModifiedTime(file()).toMillis();
            Remote.push();
        } catch (IOException e) {
            SnowCosmetics.LOG.warn("No se pudo guardar snow-cosmetics.json: {}", e.toString());
        }
    }

    public static void pollFile() {
        long now = System.currentTimeMillis();
        if (now - lastCheck < 1000) return;
        lastCheck = now;
        try {
            Path f = file();
            if (!Files.exists(f)) return;
            long m = Files.getLastModifiedTime(f).toMillis();
            if (m != lastModified) load();
        } catch (IOException ignored) {
        }
    }
}
