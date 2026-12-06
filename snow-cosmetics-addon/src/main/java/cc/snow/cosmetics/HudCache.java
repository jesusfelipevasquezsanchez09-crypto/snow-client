package cc.snow.cosmetics;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

public final class HudCache {
    private HudCache() {
    }

    private static SimpleFramebuffer fb;
    private static long next;
    private static int slot = -1;
    private static boolean valid;

    private static boolean active(MinecraftClient c) {
        return Engine.on && Engine.hudHz > 0 && c.player != null && !c.options.hudHidden;
    }

    public static boolean begin(DrawContext ctx, MinecraftClient c) {
        if (!active(c)) {
            valid = false;
            return false;
        }
        int w = c.getFramebuffer().textureWidth, h = c.getFramebuffer().textureHeight;
        int sel = c.player.getInventory().selectedSlot;
        long now = System.nanoTime();
        boolean resized = fb == null || fb.textureWidth != w || fb.textureHeight != h;
        if (valid && !resized && now < next && sel == slot) return true;
        ctx.draw();
        if (fb == null) fb = new SimpleFramebuffer(w, h, true, MinecraftClient.IS_SYSTEM_MAC);
        else if (resized) fb.resize(w, h, MinecraftClient.IS_SYSTEM_MAC);
        fb.setClearColor(0f, 0f, 0f, 0f);
        fb.clear(MinecraftClient.IS_SYSTEM_MAC);
        fb.beginWrite(false);
        Engine.hudCapturing = true;
        slot = sel;
        next = now + 1_000_000_000L / Engine.hudHz;
        return false;
    }

    public static void end(DrawContext ctx, MinecraftClient c) {
        if (!Engine.hudCapturing) return;
        ctx.draw();
        Engine.hudCapturing = false;
        c.getFramebuffer().beginWrite(false);
        valid = true;
    }

    public static void blit(DrawContext ctx) {
        if (!valid || fb == null) return;
        ctx.draw();
        float w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        Matrix4f m = ctx.getMatrices().peek().getPositionMatrix();
        RenderSystem.setShader(GameRenderer::getPositionTexProgram);
        RenderSystem.setShaderTexture(0, fb.getColorAttachment());
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        RenderSystem.depthMask(false);
        BufferBuilder b = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE);
        b.vertex(m, 0, h, 0).texture(0, 0);
        b.vertex(m, w, h, 0).texture(1, 0);
        b.vertex(m, w, 0, 0).texture(1, 1);
        b.vertex(m, 0, 0, 0).texture(0, 1);
        BufferRenderer.drawWithGlobalProgram(b.end());
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
    }
}
