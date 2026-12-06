package cc.snow.cosmetics.mods;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public final class OpticalAim {
    private OpticalAim() {
    }

    public static void draw(DrawContext ctx) {
        if (!O.on("optical-aim")) return;
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || c.world == null || c.currentScreen != null || !c.options.getPerspective().isFirstPerson()) return;
        Camera cam = c.gameRenderer.getCamera();
        if (cam == null) return;
        float td = cc.snow.cosmetics.V.tickDelta();
        Vec3d eye = cc.snow.cosmetics.V.camPos(cam);
        double yaw = Math.toRadians(cam.getYaw()), pitch = Math.toRadians(cam.getPitch()), cp = Math.cos(pitch);
        Vec3d fwd = new Vec3d(-Math.sin(yaw) * cp, -Math.sin(pitch), Math.cos(yaw) * cp);
        Vec3d left = new Vec3d(Math.cos(yaw), 0, Math.sin(yaw));
        Vec3d up = fwd.crossProduct(left);

        double maxAngle = Math.toRadians(4 + 6 * Math.max(1, Math.min(5, O.n("optical-aim", "Sensibilidad de Guía", 3))));
        double minCos = Math.cos(maxAngle);
        LivingEntity best = null;
        double bestCos = minCos;
        for (Entity e : c.world.getEntities()) {
            if (!(e instanceof LivingEntity le) || le == c.player || !le.isAlive() || le.isInvisible() || le.isSpectator()) continue;
            Box bx = le.getBoundingBox();
            Vec3d to = bx.getCenter().subtract(eye);
            double d = to.length();
            if (d < 0.5 || d > 12) continue;
            double cs = to.multiply(1.0 / d).dotProduct(fwd);
            if (cs > bestCos) {
                bestCos = cs;
                best = le;
            }
        }
        if (best == null) return;

        Box b = best.getBoundingBox();
        Vec3d p = new Vec3d(clamp(eye.x, b.minX, b.maxX), clamp(eye.y, b.minY, b.maxY), clamp(eye.z, b.minZ, b.maxZ));
        if (b.contains(eye)) p = b.getCenter();
        Vec3d d = p.subtract(eye);
        double z = d.dotProduct(fwd);
        if (z < 0.05) return;
        double fov = Math.toRadians(c.options.getFov().getValue());
        double th = Math.tan(fov / 2.0);
        int W = ctx.getScaledWindowWidth(), H = ctx.getScaledWindowHeight();
        double rx = -d.dotProduct(left) / z, ry = d.dotProduct(up) / z;
        int sx = (int) Math.round(W / 2.0 + rx / (th * ((double) W / H)) * (W / 2.0));
        int sy = (int) Math.round(H / 2.0 - ry / th * (H / 2.0));
        if (sx < 2 || sy < 2 || sx > W - 2 || sy > H - 2) return;

        int col = 0xFF000000 | (O.s("optical-aim", "Color del Punto Óptimo").startsWith("Amarillo") ? 0xFFE066 : 0x48FF8C);
        int cx = W / 2, cy = H / 2;
        double len = Math.hypot(sx - cx, sy - cy);
        int steps = (int) (len / 4);
        for (int i = 1; i < steps; i++) {
            int px = cx + (int) ((sx - cx) * (double) i / steps), py = cy + (int) ((sy - cy) * (double) i / steps);
            ctx.fill(px, py, px + 1, py + 1, (0x88 << 24) | (col & 0xFFFFFF));
        }
        ctx.fill(sx - 4, sy - 4, sx + 5, sy - 3, col);
        ctx.fill(sx - 4, sy + 4, sx + 5, sy + 5, col);
        ctx.fill(sx - 4, sy - 3, sx - 3, sy + 4, col);
        ctx.fill(sx + 4, sy - 3, sx + 5, sy + 4, col);
        ctx.fill(sx - 1, sy - 1, sx + 2, sy + 2, col);
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
