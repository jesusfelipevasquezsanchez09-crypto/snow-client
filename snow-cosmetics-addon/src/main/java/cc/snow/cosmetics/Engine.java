package cc.snow.cosmetics;

import com.google.gson.JsonObject;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

public final class Engine {
    private Engine() {
    }

    public static volatile boolean on = "1".equals(System.getProperty("snow.engine"));

    public static volatile double decorSq = sq(40), mobsSq = sq(64), blocksSq = sq(32), particlesSq = sq(40), signsSq = sq(24), labelsSq = sq(32);

    public static volatile int hudHz = 60;

    public static boolean hudCapturing;

    private static double sq(int b) {
        return b <= 0 ? 0 : (double) b * b;
    }

    static void load(JsonObject o) {
        if (o == null) return;
        boolean launcher = "1".equals(System.getProperty("snow.engine"));
        on = launcher && (!o.has("on") || o.get("on").getAsBoolean());
        if (System.getProperty("snow.bench") != null) on = !"off".equals(System.getProperty("snow.bench.engine", "on"));
        decorSq = sq(num(o, "decor", 40));
        mobsSq = sq(num(o, "mobs", 64));
        blocksSq = sq(num(o, "blocks", 32));
        particlesSq = sq(num(o, "particles", 40));
        signsSq = sq(num(o, "signs", 24));
        labelsSq = sq(num(o, "labels", 32));
        hudHz = num(o, "hud", 60);
        if (System.getProperty("snow.bench.hudhz") != null) hudHz = Integer.getInteger("snow.bench.hudhz", 60);
        if (System.getProperty("snow.bench.lod") != null) {
            int lod = Integer.getInteger("snow.bench.lod", 0);
            signsSq = sq(lod);
            labelsSq = sq(lod);
        }
        SnowCosmetics.LOG.info("Snow Engine {}: decoración {} · mobs {} · bloques {} · partículas {} · texto de carteles {} · nombres {} bloques",
                on ? "activo" : "apagado", num(o, "decor", 40), num(o, "mobs", 64), num(o, "blocks", 32), num(o, "particles", 40), num(o, "signs", 24), num(o, "labels", 32));
    }

    private static int num(JsonObject o, String k, int def) {
        try {
            return o.has(k) ? Math.max(0, Math.min(512, o.get(k).getAsInt())) : def;
        } catch (Exception e) {
            return def;
        }
    }

    private static final byte KEEP = 0, DECOR = 1, MOB = 2;
    private static final Set<String> DECOR_IDS = Set.of("armor_stand", "item_frame", "glow_item_frame", "painting", "item",
            "experience_orb", "text_display", "item_display", "block_display", "marker", "leash_knot", "falling_block");
    private static final Map<EntityType<?>, Byte> KIND = new IdentityHashMap<>();

    private static byte kind(Entity e) {
        EntityType<?> t = e.getType();
        Byte k = KIND.get(t);
        if (k == null) {
            String id = String.valueOf(net.minecraft.registry.Registries.ENTITY_TYPE.getId(t));
            String path = id.substring(id.indexOf(':') + 1);
            k = e instanceof PlayerEntity ? KEEP : DECOR_IDS.contains(path) ? DECOR : MOB;
            KIND.put(t, k);
        }
        return k;
    }

    public static boolean skipEntity(Entity e, double x, double y, double z) {
        if (e instanceof PlayerEntity || e.isGlowing() || e.hasPassengers()) return false;
        byte k = kind(e);
        double lim = k == DECOR ? decorSq : k == MOB ? mobsSq : 0;
        if (lim <= 0) return false;
        return e.squaredDistanceTo(x, y, z) > lim;
    }

    public static Vec3d cam() {
        MinecraftClient mc = MinecraftClient.getInstance();
        Camera c = mc.gameRenderer == null ? null : mc.gameRenderer.getCamera();
        return c == null ? null : V.camPos(c);
    }

    public static boolean skipBlockEntity(double bx, double by, double bz, boolean beacon) {
        if (!on || beacon || blocksSq <= 0) return false;
        Vec3d c = cam();
        if (c == null) return false;
        double dx = bx + 0.5 - c.x, dy = by + 0.5 - c.y, dz = bz + 0.5 - c.z;
        return dx * dx + dy * dy + dz * dz > blocksSq;
    }

    private static boolean far(double x, double y, double z, double lim) {
        if (!on || lim <= 0) return false;
        Vec3d c = cam();
        if (c == null) return false;
        double dx = x - c.x, dy = y - c.y, dz = z - c.z;
        return dx * dx + dy * dy + dz * dz > lim;
    }

    public static boolean skipSignText(BlockPos p) {
        return far(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, signsSq);
    }

    public static boolean skipLabel(Entity e) {
        return !(e instanceof PlayerEntity) && far(e.getX(), e.getY(), e.getZ(), labelsSq);
    }

    public static boolean skipLabel(double distSq, boolean player) {
        return on && !player && labelsSq > 0 && distSq > labelsSq;
    }

    public static boolean skipParticle(double x, double y, double z) {
        if (!on || particlesSq <= 0) return false;
        Vec3d c = cam();
        if (c == null) return false;
        double dx = x - c.x, dy = y - c.y, dz = z - c.z;
        return dx * dx + dy * dy + dz * dz > particlesSq;
    }
}
