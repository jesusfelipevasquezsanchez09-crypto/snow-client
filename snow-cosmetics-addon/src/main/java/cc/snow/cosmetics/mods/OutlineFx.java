package cc.snow.cosmetics.mods;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import org.joml.Matrix4f;

public final class OutlineFx {
    private OutlineFx() {
    }

    public static void draw(MatrixStack m, Entity entity, double cx, double cy, double cz, BlockPos pos, BlockState state) {
        if (!O.on("block-outline")) return;
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.world == null) return;
        VoxelShape shape = state.getOutlineShape(c.world, pos, ShapeContext.of(entity));
        if (shape.isEmpty()) return;

        String col = O.s("block-outline", "Color de Borde");
        int r = 0, g = 242, b = 255;
        if (col.startsWith("Rojo")) {
            r = 255;
            g = 26;
            b = 38;
        } else if (col.startsWith("Blanco")) {
            r = 255;
            g = 255;
            b = 255;
        }
        final int fr = r, fg = g, fb = b;
        final boolean fill = O.b("block-outline", "Relleno Transparente");
        final float t = 0.0025f * Math.max(1, Math.min(10, O.n("block-outline", "Grosor de Línea", 3)));
        final double ox = pos.getX() - cx, oy = pos.getY() - cy, oz = pos.getZ() - cz;
        final Matrix4f mat = m.peek().getPositionMatrix();
        final BufferBuilder bb = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);

        shape.forEachBox((x1, y1, z1, x2, y2, z2) -> {
            float ax = (float) (x1 + ox), ay = (float) (y1 + oy), az = (float) (z1 + oz);
            float bx = (float) (x2 + ox), by = (float) (y2 + oy), bz = (float) (z2 + oz);
            if (fill) {
                float e = 0.002f;
                box(bb, mat, ax - e, ay - e, az - e, bx + e, by + e, bz + e, fr, fg, fb, 46);
            }
            for (int yy = 0; yy < 2; yy++)
                for (int zz = 0; zz < 2; zz++) {
                    float y = yy == 0 ? ay : by, z = zz == 0 ? az : bz;
                    box(bb, mat, ax - t, y - t, z - t, bx + t, y + t, z + t, fr, fg, fb, 255);
                }
            for (int xx = 0; xx < 2; xx++)
                for (int zz = 0; zz < 2; zz++) {
                    float x = xx == 0 ? ax : bx, z = zz == 0 ? az : bz;
                    box(bb, mat, x - t, ay - t, z - t, x + t, by + t, z + t, fr, fg, fb, 255);
                }
            for (int xx = 0; xx < 2; xx++)
                for (int yy = 0; yy < 2; yy++) {
                    float x = xx == 0 ? ax : bx, y = yy == 0 ? ay : by;
                    box(bb, mat, x - t, y - t, az - t, x + t, y + t, bz + t, fr, fg, fb, 255);
                }
        });

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        BufferRenderer.drawWithGlobalProgram(bb.end());
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void v(BufferBuilder bb, Matrix4f m, float x, float y, float z, int r, int g, int b, int a) {
        bb.vertex(m, x, y, z).color(r, g, b, a);
    }

    private static void quad(BufferBuilder bb, Matrix4f m, float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz, int r, int g, int b, int a) {
        v(bb, m, ax, ay, az, r, g, b, a);
        v(bb, m, bx, by, bz, r, g, b, a);
        v(bb, m, cx, cy, cz, r, g, b, a);
        v(bb, m, dx, dy, dz, r, g, b, a);
    }

    private static void box(BufferBuilder bb, Matrix4f m, float x1, float y1, float z1, float x2, float y2, float z2, int r, int g, int b, int a) {
        quad(bb, m, x1, y1, z1, x2, y1, z1, x2, y2, z1, x1, y2, z1, r, g, b, a);
        quad(bb, m, x1, y1, z2, x1, y2, z2, x2, y2, z2, x2, y1, z2, r, g, b, a);
        quad(bb, m, x1, y1, z1, x1, y2, z1, x1, y2, z2, x1, y1, z2, r, g, b, a);
        quad(bb, m, x2, y1, z1, x2, y1, z2, x2, y2, z2, x2, y2, z1, r, g, b, a);
        quad(bb, m, x1, y1, z1, x1, y1, z2, x2, y1, z2, x2, y1, z1, r, g, b, a);
        quad(bb, m, x1, y2, z1, x2, y2, z1, x2, y2, z2, x1, y2, z2, r, g, b, a);
    }
}
