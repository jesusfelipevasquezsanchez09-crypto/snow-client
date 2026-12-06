package cc.snow.cosmetics.compat;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class DrawContext {
    private final MatrixStack ms;

    public DrawContext(MatrixStack ms) {
        this.ms = ms;
    }

    private static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }

    public MatrixStack getMatrices() {
        return ms;
    }

    public int getScaledWindowWidth() {
        return mc().getWindow().getScaledWidth();
    }

    public int getScaledWindowHeight() {
        return mc().getWindow().getScaledHeight();
    }

    public void fill(int x1, int y1, int x2, int y2, int color) {
        DrawableHelper.fill(ms, x1, y1, x2, y2, color);
    }

    public int drawText(TextRenderer tr, Text t, int x, int y, int color, boolean shadow) {
        return shadow ? tr.drawWithShadow(ms, t, x, y, color) : tr.draw(ms, t, x, y, color);
    }

    public int drawText(TextRenderer tr, String s, int x, int y, int color, boolean shadow) {
        return drawText(tr, Text.literal(s), x, y, color, shadow);
    }

    public int drawTextWithShadow(TextRenderer tr, Text t, int x, int y, int color) {
        return tr.drawWithShadow(ms, t, x, y, color);
    }

    public int drawTextWithShadow(TextRenderer tr, String s, int x, int y, int color) {
        return drawTextWithShadow(tr, Text.literal(s), x, y, color);
    }

    public void drawCenteredTextWithShadow(TextRenderer tr, Text t, int cx, int y, int color) {
        tr.drawWithShadow(ms, t, cx - tr.getWidth(t) / 2f, y, color);
    }

    public void drawCenteredTextWithShadow(TextRenderer tr, String s, int cx, int y, int color) {
        drawCenteredTextWithShadow(tr, Text.literal(s), cx, y, color);
    }

    public void drawItem(ItemStack s, int x, int y) {
        mc().getItemRenderer().renderInGui(ms, s, x, y);
    }

    public void drawItemInSlot(TextRenderer tr, ItemStack s, int x, int y) {
        mc().getItemRenderer().renderGuiItemOverlay(ms, tr, s, x, y);
    }

    public void enableScissor(int x1, int y1, int x2, int y2) {
        DrawableHelper.enableScissor(x1, y1, x2, y2);
    }

    public void disableScissor() {
        DrawableHelper.disableScissor();
    }

    public void drawTexture(Identifier id, int x, int y, float u, float v, int w, int h, int tw, int th) {
        RenderSystem.setShaderTexture(0, id);
        RenderSystem.enableBlend();
        DrawableHelper.drawTexture(ms, x, y, u, v, w, h, tw, th);
    }

    public void drawSprite(int x, int y, int z, int w, int h, Sprite s) {
        RenderSystem.setShaderTexture(0, s.getAtlasId());
        DrawableHelper.drawSprite(ms, x, y, z, w, h, s);
    }
}
