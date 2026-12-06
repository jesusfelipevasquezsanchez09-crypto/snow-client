package cc.snow.cosmetics;

import cc.snow.cosmetics.mods.O;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public final class Perf {
    private Perf() {
    }

    public static volatile int cosmetics = 48, cloth = 24, skins3d = 20;
    public static volatile boolean noShade;
    public static volatile boolean tabOn, tabNoHeader;
    public static volatile float tabAlpha = 1f, tabScale = 1f, tabY;

    private static long lastCheck, lastMod = -1;
    private static long lastSettingsRefresh, lastPlayersRefresh;
    private static net.minecraft.client.world.ClientWorld cachedWorld;
    private static int cachedPlayerCount = -1;
    private static volatile Map<String, AbstractClientPlayerEntity> byName = Map.of();


    public static void tick(MinecraftClient c) {
        long n = System.currentTimeMillis();
        // Mod configuration is disk-backed; refresh at 10 Hz instead of querying it every game tick.
        if (n - lastSettingsRefresh >= 100) {
            lastSettingsRefresh = n;
            noShade = O.on("no-shading") && O.b("no-shading", "Brillo Total de Bloques");
            tabOn = O.on("tab");
            if (tabOn) {
                tabAlpha = Math.max(0, Math.min(100, O.n("tab", "Opacidad del Fondo", 100))) / 100f;
                tabNoHeader = O.b("tab", "Ocultar Encabezado y Pie");
                tabScale = Math.max(50, Math.min(150, O.n("tab", "Tamaño", 100))) / 100f;
                tabY = c.getWindow() == null ? 0 : c.getWindow().getScaledHeight() * Math.max(0, Math.min(70, O.n("tab", "Altura (%)", 0))) / 100f;
            }
        }
        // Player-name lookup is used by cosmetics/emotes. Rebuild only on world/count change or every 250 ms.
        if (c.world == null) {
            if (cachedWorld != null || !byName.isEmpty()) byName = Map.of();
            cachedWorld = null; cachedPlayerCount = -1; lastPlayersRefresh = n;
        } else {
            int count = c.world.getPlayers().size();
            if (c.world != cachedWorld || count != cachedPlayerCount || n - lastPlayersRefresh >= 250) {
                Map<String, AbstractClientPlayerEntity> m = new HashMap<>(Math.max(16, count * 2));
                for (AbstractClientPlayerEntity p : c.world.getPlayers()) m.put(p.getName().getString(), p);
                byName = Map.copyOf(m);
                cachedWorld = c.world; cachedPlayerCount = count; lastPlayersRefresh = n;
            }
        }
        if (n - lastCheck < 3000) return;
        lastCheck = n;
        Path f = Config.dir().resolve("snow-perf.json");
        try {
            long mod = Files.exists(f) ? Files.getLastModifiedTime(f).toMillis() : 0;
            if (mod == lastMod) return;
            lastMod = mod;
            if (mod == 0) return;
            JsonObject o = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
            cosmetics = num(o, "cosmetics", 48);
            cloth = num(o, "cloth", 24);
            skins3d = num(o, "skins3d", 20);
            if (o.has("engine") && o.get("engine").isJsonObject()) Engine.load(o.getAsJsonObject("engine"));
            SnowCosmetics.LOG.info("Optimización: cosméticos {} · capa {} · skins 3D {} bloques", cosmetics, cloth, skins3d);
        } catch (Exception e) {
            SnowCosmetics.LOG.warn("No se pudo leer snow-perf.json: {}", e.toString());
        }
    }

    private static int num(JsonObject o, String k, int def) {
        try {
            return o.has(k) ? Math.max(0, Math.min(512, o.get(k).getAsInt())) : def;
        } catch (Exception e) {
            return def;
        }
    }

    public static boolean near(Entity e, int blocks) {
        if (blocks <= 0) return true;
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || e == c.player) return true;
        return e.squaredDistanceTo(c.player) <= (double) blocks * blocks;
    }

    public static int lod = Integer.getInteger("snow.lod", 12);

    public static final boolean TIME = System.getProperty("snow.bench") != null;
    public static long cosNs;

    public static long t0() {
        return TIME ? System.nanoTime() : 0L;
    }

    public static void t1(long t) {
        if (TIME) cosNs += System.nanoTime() - t;
    }

    public static boolean world;

    public static boolean far(Entity e, Remote.Look l) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || e == c.player) return false;
        return farSq(l, e.squaredDistanceTo(c.player));
    }

    public static boolean farSq(Remote.Look l, double sq) {
        if (lod <= 0) return l.far = false;
        double edge = l.far ? lod - 1 : lod + 1;
        return l.far = sq > edge * edge;
    }

    public static boolean nearSq(double sq, int blocks) {
        return blocks <= 0 || sq <= (double) blocks * blocks;
    }

    public static AbstractClientPlayerEntity player(String name) {
        return name == null ? null : byName.get(name);
    }
}
