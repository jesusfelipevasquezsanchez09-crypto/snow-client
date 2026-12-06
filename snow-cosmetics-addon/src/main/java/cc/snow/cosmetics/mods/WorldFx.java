package cc.snow.cosmetics.mods;

import cc.snow.cosmetics.Config;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class WorldFx {
    private WorldFx() {
    }

    private record Popup(Vec3d pos, float amount, boolean crit, int[] age) {
    }

    private static final List<Popup> POPUPS = new ArrayList<>();
    private static final Map<Integer, Float> HP = new HashMap<>();

    public static final class Waypoint {
        public String name, server, dim;
        public int x, y, z;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static List<Waypoint> waypoints;
    private static KeyBinding wpKey;

    public static void init() {
        wpKey = KeyBindingHelper.registerKeyBinding(cc.snow.cosmetics.V.key("key.snow_cosmetics.waypoint", GLFW.GLFW_KEY_B));
        ClientTickEvents.END_CLIENT_TICK.register(WorldFx::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(WorldFx::labels);
        WorldRenderEvents.LAST.register(WorldFx::lines);
    }

    private static void tick(MinecraftClient c) {
        if (c.world == null || c.player == null) {
            HP.clear();
            POPUPS.clear();
            return;
        }
        while (wpKey.wasPressed()) if (O.on("waypoints")) toggleWaypoint(c);
        if (O.on("damage-indicator")) {
            Map<Integer, Float> seen = new HashMap<>();
            for (Entity e : c.world.getEntities()) {
                if (!(e instanceof LivingEntity le) || e == c.player || e.squaredDistanceTo(c.player) > 32 * 32) continue;
                float hp = le.getHealth();
                Float before = HP.get(e.getId());
                if (before != null && hp < before - 0.01f) {
                    boolean crit = System.currentTimeMillis() - Stats.lastCritAt < 400;
                    POPUPS.add(new Popup(new Vec3d(e.getX() + (Math.random() - 0.5) * 0.5, e.getY() + e.getHeight() + 0.2, e.getZ() + (Math.random() - 0.5) * 0.5), before - hp, crit, new int[]{0}));
                }
                seen.put(e.getId(), hp);
            }
            HP.clear();
            HP.putAll(seen);
            int life = Math.max(10, O.n("damage-indicator", "Duración (ticks)", 25));
            for (Iterator<Popup> it = POPUPS.iterator(); it.hasNext(); ) if (++it.next().age()[0] > life) it.remove();
        } else if (!POPUPS.isEmpty() || !HP.isEmpty()) {
            POPUPS.clear();
            HP.clear();
        }
    }

private static void billboard(MatrixStack m, Camera cam, VertexConsumerProvider vc, Vec3d at, String s, int color, float scale, boolean seeThrough) {
        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        Vec3d cp = cam.getPos();
        m.push();
        m.translate(at.x - cp.x, at.y - cp.y, at.z - cp.z);
        m.multiply(cam.getRotation());
        m.scale(0.025f * scale, -0.025f * scale, 0.025f * scale);
        Matrix4f mat = m.peek().getPositionMatrix();
        float x = -tr.getWidth(s) / 2f;
        tr.draw(s, x, 0, color, false, mat, vc, seeThrough ? TextRenderer.TextLayerType.SEE_THROUGH : TextRenderer.TextLayerType.NORMAL, 0x40000000, 0xF000F0);
        m.pop();
    }

    private static void labels(WorldRenderContext ctx) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.world == null || c.player == null || ctx.consumers() == null) return;
        MatrixStack m = new MatrixStack();
        m.multiplyPositionMatrix(ctx.positionMatrix());
        Camera cam = ctx.camera();
        VertexConsumerProvider vc = ctx.consumers();
        float delta = ctx.tickCounter().getTickDelta(true);
        if (O.on("damage-indicator") && !POPUPS.isEmpty()) {
            String col = O.s("damage-indicator", "Color");
            int base = col.startsWith("Blanco") ? 0xFFFFFF : col.startsWith("Amarillo") ? 0xFFE066 : 0xFF5560;
            int life = Math.max(10, O.n("damage-indicator", "Duración (ticks)", 25));
            boolean critDiff = O.b("damage-indicator", "Mostrar Críticos Distintos");
            for (Popup p : POPUPS) {
                float t = (p.age()[0] + delta) / life;
                int a = (int) (255 * Math.max(0f, Math.min(1f, (1f - t) * 2f)));
                if (a < 8) continue;
                boolean crit = critDiff && p.crit();
                String s = (crit ? "✦ " : "") + String.format(Locale.ROOT, p.amount() >= 10 ? "%.0f" : "%.1f", p.amount() / 2f) + "❤";
                billboard(m, cam, vc, p.pos().add(0, t * 0.6, 0), s, (a << 24) | (crit ? 0xFFB020 : base), crit ? 1.3f : 1f, false);
            }
        }
        if (O.on("tnt-timer")) {
            float sc = O.n("tnt-timer", "Escala", 100) / 100f;
            boolean color = O.b("tnt-timer", "Colorear al Explotar");
            for (Entity e : c.world.getEntities()) {
                if (!(e instanceof TntEntity tnt) || e.squaredDistanceTo(c.player) > 48 * 48) continue;
                float secs = Math.max(0, tnt.getFuse() - delta) / 20f;
                int col = color ? (secs > 2f ? 0xFFFFFFFF : secs > 1f ? 0xFFFFE066 : 0xFFFF4050) : 0xFFFFFFFF;
                billboard(m, cam, vc, e.getLerpedPos(delta).add(0, e.getHeight() + 0.5, 0), String.format(Locale.ROOT, "%.1fs", secs), col, sc, false);
            }
        }
        if (O.on("waypoints")) {
            float size = O.n("waypoints", "Tamaño", 100) / 100f;
            boolean dist = O.b("waypoints", "Mostrar Distancia"), name = O.b("waypoints", "Mostrar Nombre");
            Vec3d cp = cam.getPos();
            for (Waypoint w : here(c)) {
                Vec3d at = new Vec3d(w.x + 0.5, w.y + 1.5, w.z + 0.5);
                double d = at.distanceTo(cp);
                Vec3d shown = d > 64 ? cp.add(at.subtract(cp).normalize().multiply(64)) : at;
                float sc = size * (float) Math.max(1, Math.min(d, 64) / 8);
                String s = (name ? w.name : "") + (dist ? (name ? "  " : "") + Math.round(d) + "m" : "");
                if (!s.isEmpty()) billboard(m, cam, vc, shown, s, 0xFF000000 | (cc.snow.cosmetics.ui.ClientConfig.accent() & 0xFFFFFF), sc, true);
            }
        }
    }

private static BufferBuilder buf;

    private static void line(Matrix4f mat, Vec3d cp, double x1, double y1, double z1, double x2, double y2, double z2, int argb) {
        float nx = (float) (x2 - x1), ny = (float) (y2 - y1), nz = (float) (z2 - z1);
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-5f) return;
        nx /= len;
        ny /= len;
        nz /= len;
        buf.vertex(mat, (float) (x1 - cp.x), (float) (y1 - cp.y), (float) (z1 - cp.z)).color(argb).normal(nx, ny, nz);
        buf.vertex(mat, (float) (x2 - cp.x), (float) (y2 - cp.y), (float) (z2 - cp.z)).color(argb).normal(nx, ny, nz);
    }

    private static void begin() {
        buf = Tessellator.getInstance().begin(VertexFormat.DrawMode.LINES, VertexFormats.LINES);
    }

    private static void flush(float width, boolean depth) {
        BuiltBuffer b = buf.endNullable();
        buf = null;
        if (b == null) return;
        RenderSystem.setShader(GameRenderer::getRenderTypeLinesProgram);
        RenderSystem.lineWidth(width);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (!depth) RenderSystem.disableDepthTest();
        BufferRenderer.drawWithGlobalProgram(b);
        RenderSystem.enableDepthTest();
        RenderSystem.lineWidth(1f);
    }

    private static int named(String c, int def) {
        return c.startsWith("Cian") ? 0xFF00F2FE : c.startsWith("Blanco") ? 0xFFFFFFFF : c.startsWith("Verde") ? 0xFF48FF8C
                : c.startsWith("Amarillo") ? 0xFFFFE066 : c.startsWith("Rojo") ? 0xFFFF4050 : def;
    }

    private static void lines(WorldRenderContext ctx) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.world == null || c.player == null) return;
        Matrix4f mat = new Matrix4f(ctx.positionMatrix());
        Vec3d cp = ctx.camera().getPos();
        float delta = ctx.tickCounter().getTickDelta(true);
        if (O.on("chunk-borders")) {
            begin();
            int col = named(O.s("chunk-borders", "Color"), 0xFFFFE066), r = Math.max(1, Math.min(8, O.n("chunk-borders", "Distancia (chunks)", 2)));
            int pcx = c.player.getBlockX() >> 4, pcz = c.player.getBlockZ() >> 4, bot = c.world.getBottomY(), top = c.world.getTopY();
            for (int cx = pcx - r; cx <= pcx + r + 1; cx++)
                for (int cz = pcz - r; cz <= pcz + r + 1; cz++) line(mat, cp, cx * 16, bot, cz * 16, cx * 16, top, cz * 16, Gfx2.alpha(col, 0x90));
            if (O.b("chunk-borders", "Marcar Alturas")) {
                int x0 = pcx * 16, z0 = pcz * 16, y0 = (c.player.getBlockY() >> 4) * 16;
                for (int y = y0 - 32; y <= y0 + 48; y += 16) {
                    line(mat, cp, x0, y, z0, x0 + 16, y, z0, col);
                    line(mat, cp, x0 + 16, y, z0, x0 + 16, y, z0 + 16, col);
                    line(mat, cp, x0 + 16, y, z0 + 16, x0, y, z0 + 16, col);
                    line(mat, cp, x0, y, z0 + 16, x0, y, z0, col);
                }
            }
            flush(2f, true);
        }
        if (O.on("waypoints")) {
            List<Waypoint> wl = here(c);
            if (!wl.isEmpty()) {
                begin();
                int a = 0xFF000000 | (cc.snow.cosmetics.ui.ClientConfig.accent() & 0xFFFFFF);
                for (Waypoint w : wl) {
                    if (cp.squaredDistanceTo(w.x + 0.5, cp.y, w.z + 0.5) > 192 * 192) continue;
                    line(mat, cp, w.x + 0.5, w.y, w.z + 0.5, w.x + 0.5, w.y + 256, w.z + 0.5, a);
                }
                flush(3f, true);
            }
        }
        if (O.on("arrow-trajectory")) trajectory(c, mat, cp, delta);
    }

    private static void trajectory(MinecraftClient c, Matrix4f mat, Vec3d cp, float delta) {
        var p = c.player;
        ItemStack st = p.isUsingItem() ? p.getActiveItem() : p.getMainHandStack();
        double speed, grav, drag = 0.99;
        if (st.getItem() instanceof BowItem) {
            if (!p.isUsingItem()) return;
            speed = BowItem.getPullProgress(p.getItemUseTime()) * 3.0;
            grav = 0.05;
            if (speed < 0.1) return;
        } else if (st.getItem() instanceof CrossbowItem) {
            if (!CrossbowItem.isCharged(st)) return;
            speed = 3.15;
            grav = 0.05;
        } else if (st.isOf(Items.TRIDENT)) {
            if (!p.isUsingItem()) return;
            speed = 2.5;
            grav = 0.05;
        } else if (st.isOf(Items.SNOWBALL) || st.isOf(Items.EGG) || st.isOf(Items.ENDER_PEARL)) {
            speed = 1.5;
            grav = 0.03;
        } else if (st.isOf(Items.SPLASH_POTION) || st.isOf(Items.LINGERING_POTION)) {
            speed = 0.5;
            grav = 0.05;
        } else return;
        float yaw = (float) Math.toRadians(p.getYaw(delta)), pitch = (float) Math.toRadians(p.getPitch(delta));
        Vec3d v = new Vec3d(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch)).multiply(speed);
        Vec3d pv = p.getVelocity();
        v = v.add(pv.x, p.isOnGround() ? 0 : pv.y, pv.z);
        Vec3d pos = p.getLerpedPos(delta).add(0, p.getStandingEyeHeight() - 0.1, 0);
        int col = named(O.s("arrow-trajectory", "Color"), 0xFF00F2FE);
        begin();
        Vec3d hitAt = null;
        for (int i = 0; i < 200; i++) {
            Vec3d next = pos.add(v);
            var hit = c.world.raycast(new RaycastContext(pos, next, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
            if (i > 0 || pos.squaredDistanceTo(cp) > 0.3) line(mat, cp, pos.x, pos.y, pos.z, (hit.getType() != HitResult.Type.MISS ? hit.getPos() : next).x,
                    (hit.getType() != HitResult.Type.MISS ? hit.getPos() : next).y, (hit.getType() != HitResult.Type.MISS ? hit.getPos() : next).z, col);
            if (hit.getType() != HitResult.Type.MISS) {
                hitAt = hit.getPos();
                break;
            }
            pos = next;
            v = v.multiply(drag).subtract(0, grav, 0);
            if (pos.y < c.world.getBottomY() - 16) break;
        }
        if (hitAt != null) {
            double s = 0.25;
            line(mat, cp, hitAt.x - s, hitAt.y + 0.02, hitAt.z, hitAt.x + s, hitAt.y + 0.02, hitAt.z, 0xFFFFFFFF);
            line(mat, cp, hitAt.x, hitAt.y + 0.02, hitAt.z - s, hitAt.x, hitAt.y + 0.02, hitAt.z + s, 0xFFFFFFFF);
        }
        flush(Math.max(1, Math.min(6, O.n("arrow-trajectory", "Grosor de Línea", 2))), true);
    }

private static Path wpFile() {
        return Config.dir().resolve("snow-waypoints.json");
    }

    private static List<Waypoint> all() {
        if (waypoints == null) {
            try {
                waypoints = Files.exists(wpFile()) ? GSON.fromJson(Files.readString(wpFile(), StandardCharsets.UTF_8), new TypeToken<List<Waypoint>>() {
                }.getType()) : new ArrayList<>();
            } catch (Exception e) {
                waypoints = new ArrayList<>();
            }
            if (waypoints == null) waypoints = new ArrayList<>();
        }
        return waypoints;
    }

    private static String serverKey(MinecraftClient c) {
        var s = c.getCurrentServerEntry();
        return s != null ? s.address : c.getServer() != null ? "sp:" + c.getServer().getSaveProperties().getLevelName() : "?";
    }

    private static List<Waypoint> here(MinecraftClient c) {
        String sk = serverKey(c), dim = c.world.getRegistryKey().getValue().toString();
        List<Waypoint> out = new ArrayList<>();
        for (Waypoint w : all()) if (sk.equals(w.server) && dim.equals(w.dim)) out.add(w);
        return out;
    }

    private static void toggleWaypoint(MinecraftClient c) {
        var p = c.player;
        for (Waypoint w : here(c))
            if (p.squaredDistanceTo(w.x + 0.5, w.y, w.z + 0.5) < 9) {
                all().remove(w);
                save();
                p.sendMessage(Text.literal("§b[Snow] §fWaypoint «" + w.name + "» borrado."), true);
                return;
            }
        Waypoint w = new Waypoint();
        w.server = serverKey(c);
        w.dim = c.world.getRegistryKey().getValue().toString();
        w.x = p.getBlockX();
        w.y = p.getBlockY();
        w.z = p.getBlockZ();
        w.name = "Punto " + (here(c).size() + 1);
        all().add(w);
        save();
        p.sendMessage(Text.literal("§b[Snow] §fWaypoint «" + w.name + "» guardado en " + w.x + " " + w.y + " " + w.z + " (pulsa B a su lado para borrarlo)."), true);
    }

    private static void save() {
        try {
            Files.createDirectories(wpFile().getParent());
            Files.writeString(wpFile(), GSON.toJson(all()), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    private static final class Gfx2 {
        static int alpha(int argb, int a) {
            return (a << 24) | (argb & 0xFFFFFF);
        }
    }
}
