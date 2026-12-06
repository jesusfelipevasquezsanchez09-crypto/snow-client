package cc.snow.cosmetics;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class Remote {
    public static final class Look {
        public boolean enabled = true;
        public final Map<String, String> equipped = new HashMap<>();
        public String petPose = "fly";
        public byte[] customCape;
        public String capeKey;
        public boolean far;
    }

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private static final Map<String, Look> looks = new ConcurrentHashMap<>();
    private static final Look LOCAL = new Look();
    private static final Set<String> BENCH = ConcurrentHashMap.newKeySet();

    public static void benchLook(String name, Look l) {
        String k = name.toLowerCase(java.util.Locale.ROOT);
        BENCH.add(k);
        looks.put(k, l);
    }
    private static int localRev = -1;

    private static Look local() {
        LOCAL.enabled = Config.enabled;
        LOCAL.petPose = Config.petPose;
        if (localRev != Config.revision) {
            localRev = Config.revision;
            LOCAL.equipped.clear();
            LOCAL.equipped.putAll(Config.equipped);
        }
        return LOCAL;
    }
    private static volatile boolean busy;
    private static long lastPoll;

    private Remote() {
    }

    private static HttpRequest rpc(String fn, JsonObject args, int timeout) {
        return HttpRequest.newBuilder(URI.create(Config.api + "/rest/v1/rpc/" + fn))
                .timeout(Duration.ofSeconds(timeout))
                .header("Content-Type", "application/json")
                .header("apikey", Config.anon)
                .header("Authorization", "Bearer " + Config.anon)
                .POST(HttpRequest.BodyPublishers.ofString(args.toString(), StandardCharsets.UTF_8)).build();
    }

    private static JsonObject names(List<String> ids) {
        JsonObject o = new JsonObject();
        com.google.gson.JsonArray a = new com.google.gson.JsonArray();
        for (String n : ids) a.add(n);
        o.add("names", a);
        return o;
    }

    private static final java.util.Map<String, String> LOWER = new ConcurrentHashMap<>();

    public static String lower(String n) {
        String k = LOWER.get(n);
        if (k == null) {
            if (LOWER.size() > 1024) LOWER.clear();
            LOWER.put(n, k = n.toLowerCase(java.util.Locale.ROOT));
        }
        return k;
    }

    public static String name(net.minecraft.entity.player.PlayerEntity p) {
        return p.getGameProfile().getName();
    }

    private static String key(AbstractClientPlayerEntity p) {
        return lower(name(p));
    }

    public static Look look(AbstractClientPlayerEntity p) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (p == mc.player) return local();
        if (Config.api.isEmpty() || !cc.snow.cosmetics.ui.ClientConfig.bool("showOthers")) return null;
        return looks.get(key(p));
    }

    public static Look lookByName(String name) {
        if (name == null) return null;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getSession() != null && name.equalsIgnoreCase(mc.getSession().getUsername())) return local();
        if (Config.api.isEmpty() || !cc.snow.cosmetics.ui.ClientConfig.bool("showOthers")) return null;
        return looks.get(name.toLowerCase(java.util.Locale.ROOT));
    }

    public static boolean usesClient(String name) {
        if (name == null) return false;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getSession() != null && name.equalsIgnoreCase(mc.getSession().getUsername())) return true;
        return !Config.api.isEmpty() && looks.containsKey(lower(name));
    }

    public static void poll(MinecraftClient client) {
        if (Config.api.isEmpty() || client.world == null || client.player == null || busy) return;
        long now = System.currentTimeMillis();
        if (now - lastPoll < 30000) return;
        lastPoll = now;
        List<String> ids = new ArrayList<>();
        String me = client.getSession() != null ? client.getSession().getUsername().toLowerCase(java.util.Locale.ROOT) : "";
        for (String n : Badge.tabNames(client)) {
            if (n.equals(me) || ids.contains(n) || BENCH.contains(n)) continue;
            ids.add(n);
            if (ids.size() >= 60) break;
        }
        for (AbstractClientPlayerEntity p : client.world.getPlayers()) {
            if (p == client.player || ids.size() >= 60) continue;
            String k = key(p);
            if (!ids.contains(k) && !BENCH.contains(k)) ids.add(k);
        }
        if (ids.isEmpty()) return;
        busy = true;
        try {
            HttpRequest req = rpc("snow_players", names(ids), 8);
            HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).whenComplete((r, err) -> {
                try {
                    if (err == null && r.statusCode() == 200) apply(ids, r.body());
                } catch (Exception e) {
                    SnowCosmetics.LOG.warn("Respuesta del servidor de cosméticos no válida: {}", e.toString());
                } finally {
                    busy = false;
                }
            });
        } catch (Exception e) {
            busy = false;
        }
    }

    private static void apply(List<String> asked, String body) {
        JsonObject root = JsonParser.parseString(body).getAsJsonObject();
        Set<String> seen = new HashSet<>();
        for (Map.Entry<String, JsonElement> e : root.entrySet()) {
            if (!e.getValue().isJsonObject()) continue;
            JsonObject o = e.getValue().getAsJsonObject();
            Look l = new Look();
            if (o.has("enabled")) l.enabled = o.get("enabled").getAsBoolean();
            if (o.has("petPose") && !o.get("petPose").isJsonNull()) l.petPose = o.get("petPose").getAsString();
            if (o.has("equipped") && o.get("equipped").isJsonObject())
                for (Map.Entry<String, JsonElement> q : o.getAsJsonObject("equipped").entrySet())
                    if (!q.getValue().isJsonNull()) l.equipped.put(q.getKey(), q.getValue().getAsString());
            if (o.has("customCape") && !o.get("customCape").isJsonNull()) {
                l.customCape = Base64.getDecoder().decode(o.get("customCape").getAsString());
                l.capeKey = e.getKey() + "_" + Arrays.hashCode(l.customCape);
            }
            looks.put(e.getKey(), l);
            seen.add(e.getKey());
        }
        for (String id : asked) if (!seen.contains(id)) looks.remove(id);
    }

    private static volatile boolean emoBusy;
    private static long lastEmotePoll;

    public static void pushEmote(String id) {
        if (Config.api.isEmpty() || Config.secret.isEmpty()) return;
        try {
            JsonObject o = new JsonObject();
            o.addProperty("p_key", Config.secret);
            if (id == null) o.add("p_id", com.google.gson.JsonNull.INSTANCE);
            else o.addProperty("p_id", id);
            HttpRequest req = rpc("snow_emote", o, 6);
            HTTP.sendAsync(req, HttpResponse.BodyHandlers.discarding());
        } catch (Exception e) {
            SnowCosmetics.LOG.warn("No se pudo enviar el emote: {}", e.toString());
        }
    }

    public static void pollEmotes(MinecraftClient client) {
        if (Config.api.isEmpty() || client.world == null || client.player == null || emoBusy) return;
        if (!cc.snow.cosmetics.ui.ClientConfig.bool("showOthers")) return;
        long now = System.currentTimeMillis();
        if (now - lastEmotePoll < 2000) return;
        List<String> ids = new ArrayList<>();
        for (AbstractClientPlayerEntity p : client.world.getPlayers()) {
            if (p == client.player || p.squaredDistanceTo(client.player) > 64 * 64) continue;
            String k = key(p);
            if (looks.containsKey(k) && !ids.contains(k)) ids.add(k);
            if (ids.size() >= 40) break;
        }
        if (ids.isEmpty()) return;
        lastEmotePoll = now;
        emoBusy = true;
        try {
            HttpRequest req = rpc("snow_emotes", names(ids), 5);
            HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).whenComplete((r, err) -> {
                try {
                    if (err != null || r.statusCode() != 200) return;
                    JsonObject root = JsonParser.parseString(r.body()).getAsJsonObject();
                    long at = System.currentTimeMillis();
                    for (String n : ids) {
                        JsonElement e = root.get(n);
                        if (e == null || !e.isJsonObject()) cc.snow.cosmetics.emote.Emotes.remote(n, null, 0);
                        else {
                            JsonObject o = e.getAsJsonObject();
                            cc.snow.cosmetics.emote.Emotes.remote(n, o.get("id").getAsString(), at - o.get("age").getAsLong());
                        }
                    }
                } catch (Exception e) {
                    SnowCosmetics.LOG.warn("Respuesta de emotes no válida: {}", e.toString());
                } finally {
                    emoBusy = false;
                }
            });
        } catch (Exception e) {
            emoBusy = false;
        }
    }

    public static void push() {
        if (Config.api.isEmpty() || Config.secret.isEmpty()) return;
        try {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", Config.enabled);
            JsonObject eq = new JsonObject();
            for (String s : Config.SLOTS) {
                String v = Config.equipped.get(s);
                if (v == null) eq.add(s, com.google.gson.JsonNull.INSTANCE);
                else eq.addProperty(s, v);
            }
            o.add("equipped", eq);
            o.addProperty("petPose", Config.petPose);
            String cape = Config.equipped.get("cape");
            String rel = cape == null ? null : Config.customCapes.get(cape);
            if (rel != null) {
                Path base = Config.dir().toAbsolutePath().normalize();
                Path f = base.resolve(rel).normalize();
                if (f.startsWith(base) && Files.isRegularFile(f)) o.addProperty("customCape", Base64.getEncoder().encodeToString(Files.readAllBytes(f)));
            }
            JsonObject args = new JsonObject();
            args.addProperty("p_key", Config.secret);
            args.add("p_look", o);
            HttpRequest req = rpc("snow_equip", args, 10);
            HTTP.sendAsync(req, HttpResponse.BodyHandlers.discarding());
        } catch (Exception e) {
            SnowCosmetics.LOG.warn("No se pudo enviar tus cosméticos al servidor: {}", e.toString());
        }
    }
}
