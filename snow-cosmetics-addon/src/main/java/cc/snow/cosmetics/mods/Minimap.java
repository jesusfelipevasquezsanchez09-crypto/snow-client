package cc.snow.cosmetics.mods;

import cc.snow.cosmetics.ui.ClientConfig;
import net.minecraft.block.MapColor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;

public final class Minimap {
    private Minimap() {
    }

    private static final int R = 64;
    private static final Identifier ID = Identifier.of("snow_cosmetics", "minimap");
    private static NativeImageBackedTexture tex;
    private static long last;
    private static double cx, cz, step = 1;

    private static void update(MinecraftClient c) {
        var w = c.world;
        double zoom = Math.max(1, Math.min(8, O.n("minimap", "Zoom", 3)));
        step = 256.0 / zoom / R;
        cx = c.player.getX();
        cz = c.player.getZ();
        var img = tex.getImage();
        BlockPos.Mutable p = new BlockPos.Mutable();
        for (int j = 0; j < R; j++) {
            for (int i = 0; i < R; i++) {
                int x = (int) Math.floor(cx + (i - R / 2) * step), z = (int) Math.floor(cz + (j - R / 2) * step);
                if (!w.getChunkManager().isChunkLoaded(x >> 4, z >> 4)) {
                    cc.snow.cosmetics.V.mapPixel(img, i, j, 0xFF101010);
                    continue;
                }
                int h = w.getTopY(Heightmap.Type.WORLD_SURFACE, x, z) - 1;
                p.set(x, h, z);
                MapColor mc = w.getBlockState(p).getMapColor(w, p);
                int nh = w.getTopY(Heightmap.Type.WORLD_SURFACE, x, z - (int) Math.max(1, step)) - 1;
                MapColor.Brightness b = h > nh ? MapColor.Brightness.HIGH : h < nh ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
                cc.snow.cosmetics.V.mapPixel(img, i, j, mc == MapColor.CLEAR ? 0xFF000000 : mc.getRenderColor(b));
            }
        }
        tex.upload();
    }

    public static void draw(DrawContext ctx, int x, int y, int size) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.world == null || c.player == null) return;
        if (tex == null) {
            tex = cc.snow.cosmetics.V.texture(R, R);
            c.getTextureManager().registerTexture(ID, tex);
        }
        long now = System.currentTimeMillis();
        if (now - last > 250) {
            last = now;
            update(c);
        }
        int a = ClientConfig.accent();
        ctx.fill(x - 1, y - 1, x + size + 1, y + size + 1, a);
        boolean rot = O.b("minimap", "Rotar con la Cámara");
        float ang = rot ? -(c.player.getYaw() + 180f) : 0f;
        ctx.enableScissor(x, y, x + size, y + size);
        cc.snow.cosmetics.V.push(ctx);
        cc.snow.cosmetics.V.translate(ctx, x + size / 2f, y + size / 2f);
        if (rot) cc.snow.cosmetics.V.rotate(ctx, ang);
        int big = rot ? (int) Math.ceil(size * 1.42f) : size;
        cc.snow.cosmetics.V.tex(ctx, ID, -big / 2, -big / 2, 0f, 0f, big, big, big, big);
        boolean players = O.b("minimap", "Mostrar Jugadores"), mobs = O.b("minimap", "Mostrar Mobs");
        if (players || mobs) {
            double scale = big / (R * step), range = R / 2.0 * step;
            for (Entity e : c.world.getEntities()) {
                if (e == c.player) continue;
                boolean isP = e instanceof PlayerEntity, isM = e instanceof Monster;
                if (!(isP && players) && !(isM && mobs)) continue;
                double dx = e.getX() - c.player.getX(), dz = e.getZ() - c.player.getZ();
                if (Math.abs(dx) > range || Math.abs(dz) > range) continue;
                int ex = (int) Math.round(dx * scale), ez = (int) Math.round(dz * scale);
                ctx.fill(ex - 1, ez - 1, ex + 2, ez + 2, isP ? 0xFFFFFFFF : 0xFFFF4050);
            }
        }
        cc.snow.cosmetics.V.pop(ctx);
        ctx.disableScissor();
        int mx = x + size / 2, my = y + size / 2;
        ctx.fill(mx - 1, my - 1, mx + 2, my + 2, a);
        if (!rot) {
            double r = Math.toRadians(c.player.getYaw());
            int tx = mx + (int) Math.round(-Math.sin(r) * 5), ty = my + (int) Math.round(Math.cos(r) * 5);
            ctx.fill(tx, ty, tx + 1, ty + 1, 0xFFFFFFFF);
        } else ctx.fill(mx, my - 5, mx + 1, my - 2, 0xFFFFFFFF);
        String n = "N";
        if (!rot) ctx.drawText(c.textRenderer, n, x + size / 2 - c.textRenderer.getWidth(n) / 2, y + 2, 0xFFFFFFFF, true);
    }
}
