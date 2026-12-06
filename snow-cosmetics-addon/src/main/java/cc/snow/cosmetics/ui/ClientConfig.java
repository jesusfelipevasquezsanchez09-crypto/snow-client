package cc.snow.cosmetics.ui;

import cc.snow.cosmetics.Config;
import cc.snow.cosmetics.SnowCosmetics;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ClientConfig {
    public static final class ModState {
        public boolean on;
        public final Map<String, String> o = new LinkedHashMap<>();

        ModState(boolean on) {
            this.on = on;
        }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static String profile = "Default";
    public static final Map<String, Map<String, ModState>> profiles = new LinkedHashMap<>();
    public static final Set<String> fav = new LinkedHashSet<>();
    public static final String[] emotes = new String[8];
    public static final Map<String, String> settings = new LinkedHashMap<>();
    public static final Map<String, float[]> hud = new LinkedHashMap<>();

    private ClientConfig() {
    }

    public static Path file() {
        return Config.dir().resolve("snow-client.json");
    }

    public static void resetEmotes() {
        String[] d = {"wave", "clap", "dance", "flex", "cheer", "sit", "bow", "dab"};
        System.arraycopy(d, 0, emotes, 0, 8);
    }

    public static void resetSettings() {
        settings.clear();
        for (MenuData.Setting s : MenuData.SETTINGS) settings.put(s.id(), s.def());
    }

    public static Map<String, ModState> presetProfile(String name) {
        Map<String, ModState> m = new LinkedHashMap<>();
        String[] list = null;
        for (int i = 0; i < MenuData.PROFILE_PRESETS.length; i++) if (MenuData.PROFILE_PRESETS[i].equals(name)) list = MenuData.PRESET_MODS[i];
        for (MenuData.Mod mod : MenuData.MODS) {
            boolean on = list != null && list.length > 0 ? java.util.Arrays.asList(list).contains(mod.id()) : mod.on();
            m.put(mod.id(), new ModState(on));
        }
        return m;
    }

    public static void load() {
        profiles.clear();
        fav.clear();
        hud.clear();
        resetEmotes();
        resetSettings();
        profile = "Default";
        try {
            if (Files.exists(file())) {
                JsonElement root = JsonParser.parseString(Files.readString(file(), StandardCharsets.UTF_8));
                if (root.isJsonObject()) {
                    JsonObject o = root.getAsJsonObject();
                    if (o.has("profile")) profile = o.get("profile").getAsString();
                    if (o.has("profiles") && o.get("profiles").isJsonObject())
                        for (Map.Entry<String, JsonElement> pe : o.getAsJsonObject("profiles").entrySet()) {
                            Map<String, ModState> pm = presetProfile(pe.getKey());
                            for (Map.Entry<String, JsonElement> me : pe.getValue().getAsJsonObject().entrySet()) {
                                JsonObject mo = me.getValue().getAsJsonObject();
                                ModState st = pm.computeIfAbsent(me.getKey(), k -> new ModState(false));
                                if (mo.has("on")) st.on = mo.get("on").getAsBoolean();
                                if (mo.has("o")) for (Map.Entry<String, JsonElement> oe : mo.getAsJsonObject("o").entrySet()) st.o.put(oe.getKey(), oe.getValue().getAsString());
                            }
                            profiles.put(pe.getKey(), pm);
                        }
                    if (o.has("fav")) for (JsonElement e : o.getAsJsonArray("fav")) fav.add(e.getAsString());
                    if (o.has("emotes")) {
                        JsonArray a = o.getAsJsonArray("emotes");
                        for (int i = 0; i < 8 && i < a.size(); i++) emotes[i] = a.get(i).isJsonNull() ? null : a.get(i).getAsString();
                    }
                    if (o.has("hud")) for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("hud").entrySet()) {
                        JsonArray a = e.getValue().getAsJsonArray();
                        hud.put(e.getKey(), new float[]{a.get(0).getAsFloat(), a.get(1).getAsFloat()});
                    }
                    if (o.has("settings")) for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("settings").entrySet()) settings.put(e.getKey(), e.getValue().getAsString());
                }
            }
        } catch (Exception e) {
            SnowCosmetics.LOG.warn("No se pudo leer snow-client.json: {}", e.toString());
        }
        for (String p : MenuData.PROFILE_PRESETS) profiles.computeIfAbsent(p, ClientConfig::presetProfile);
        if (!profiles.containsKey(profile)) profile = "Default";
    }

    public static void save() {
        try {
            JsonObject o = new JsonObject();
            o.addProperty("version", 1);
            o.addProperty("profile", profile);
            JsonObject ps = new JsonObject();
            for (Map.Entry<String, Map<String, ModState>> p : profiles.entrySet()) {
                JsonObject pm = new JsonObject();
                for (Map.Entry<String, ModState> m : p.getValue().entrySet()) {
                    JsonObject mo = new JsonObject();
                    mo.addProperty("on", m.getValue().on);
                    JsonObject oo = new JsonObject();
                    for (Map.Entry<String, String> e : m.getValue().o.entrySet()) oo.addProperty(e.getKey(), e.getValue());
                    mo.add("o", oo);
                    pm.add(m.getKey(), mo);
                }
                ps.add(p.getKey(), pm);
            }
            o.add("profiles", ps);
            o.add("fav", GSON.toJsonTree(new ArrayList<>(fav)));
            JsonArray em = new JsonArray();
            for (String e : emotes) em.add(e);
            o.add("emotes", em);
            JsonObject ho = new JsonObject();
            for (Map.Entry<String, float[]> e : hud.entrySet()) {
                JsonArray a = new JsonArray();
                a.add(e.getValue()[0]);
                a.add(e.getValue()[1]);
                ho.add(e.getKey(), a);
            }
            o.add("hud", ho);
            o.add("settings", GSON.toJsonTree(settings));
            Files.createDirectories(Config.dir());
            Files.writeString(file(), GSON.toJson(o), StandardCharsets.UTF_8);
        } catch (IOException e) {
            SnowCosmetics.LOG.warn("No se pudo guardar snow-client.json: {}", e.toString());
        }
    }

    public static List<String> profileNames() {
        return new ArrayList<>(profiles.keySet());
    }

    public static ModState mod(String id) {
        Map<String, ModState> p = profiles.get(profile);
        ModState st = p.get(id);
        if (st != null) return st;
        MenuData.Mod m = modDef(id);
        st = new ModState(m != null && m.on());
        p.put(id, st);
        return st;
    }

    private static Map<String, MenuData.Mod> MOD_IDX;
    private static Map<String, Map<String, MenuData.Opt>> OPT_IDX;

    private static void index() {
        Map<String, MenuData.Mod> mi = new java.util.HashMap<>();
        Map<String, Map<String, MenuData.Opt>> oi = new java.util.HashMap<>();
        for (MenuData.Mod m : MenuData.MODS) {
            mi.put(m.id(), m);
            Map<String, MenuData.Opt> os = new java.util.HashMap<>();
            for (MenuData.Opt o : m.opts()) os.put(o.label(), o);
            oi.put(m.id(), os);
        }
        OPT_IDX = oi;
        MOD_IDX = mi;
    }

    public static MenuData.Mod modDef(String id) {
        if (MOD_IDX == null) index();
        return MOD_IDX.get(id);
    }

    public static String opt(String id, String label) {
        if (OPT_IDX == null) index();
        Map<String, MenuData.Opt> os = OPT_IDX.get(id);
        MenuData.Opt o = os == null ? null : os.get(label);
        if (o == null) return null;
        String v = mod(id).o.get(label);
        return v == null ? o.def() : v;
    }

    public static String opt(MenuData.Mod m, MenuData.Opt o) {
        String v = mod(m.id()).o.get(o.label());
        return v == null ? o.def() : v;
    }

    public static String setting(String id) {
        String v = settings.get(id);
        if (v != null) return v;
        for (MenuData.Setting s : MenuData.SETTINGS) if (s.id().equals(id)) return s.def();
        return "";
    }

    public static int accent() {
        return switch (setting("accent")) {
            case "Violeta" -> 0xFFA78BFA;
            case "Rosa" -> 0xFFFF69B4;
            case "Verde" -> 0xFF48FF8C;
            case "Naranja" -> 0xFFFFA63C;
            default -> 0xFF00F2FE;
        };
    }

    public static boolean bool(String id) {
        return "true".equals(setting(id));
    }

    public static int num(String id) {
        try {
            return Integer.parseInt(setting(id));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
