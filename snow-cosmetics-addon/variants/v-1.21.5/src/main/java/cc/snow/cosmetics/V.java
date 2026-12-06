package cc.snow.cosmetics;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.Camera;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public final class V {
    private V() {
    }

    public static void push(DrawContext ctx) {
        ctx.getMatrices().push();
    }

    public static void pop(DrawContext ctx) {
        ctx.getMatrices().pop();
    }

    public static void translate(DrawContext ctx, float x, float y) {
        ctx.getMatrices().translate(x, y, 0);
    }

    public static void scale(DrawContext ctx, float s) {
        ctx.getMatrices().scale(s, s, 1f);
    }

    public static void rotate(DrawContext ctx, float degrees) {
        ctx.getMatrices().multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees(degrees));
    }

    public static void push(DrawContext ctx, float x, float y, float s) {
        push(ctx);
        translate(ctx, x, y);
        scale(ctx, s);
    }

    public static void effectIcon(DrawContext ctx, StatusEffectInstance e, int x, int y) {
        ctx.drawSpriteStretched(net.minecraft.client.render.RenderLayer::getGuiTextured, MinecraftClient.getInstance().getStatusEffectSpriteManager().getSprite(e.getEffectType()), x, y, 9, 9);
    }

    public static void stackOverlay(DrawContext ctx, TextRenderer tr, ItemStack s, int x, int y) {
        ctx.drawStackOverlay(tr, s, x, y);
    }

    public static void tex(DrawContext ctx, Identifier id, int x, int y, float u, float v, int w, int h, int tw, int th) {
        ctx.drawTexture(net.minecraft.client.render.RenderLayer::getGuiTextured, id, x, y, u, v, w, h, tw, th);
    }

    public static NativeImageBackedTexture texture(NativeImage img) {
        return new NativeImageBackedTexture(() -> "snow_cosmetics", img);
    }

    public static NativeImageBackedTexture texture(int w, int h) {
        return new NativeImageBackedTexture("snow_cosmetics", w, h, true);
    }

    public static boolean shift() {
        return net.minecraft.client.gui.screen.Screen.hasShiftDown();
    }

    public interface ClickHandler {
        boolean allow(double x, double y, int button);
    }

    public static void onMouseClick(net.minecraft.client.gui.screen.Screen s, ClickHandler h) {
        net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.allowMouseClick(s).register((sc, mx, my, b) -> h.allow(mx, my, b));
    }

    public static KeyBinding key(String id, int key) {
        return new KeyBinding(id, InputUtil.Type.KEYSYM, key, "key.categories.snow_cosmetics");
    }

    public static void uiSound(SoundEvent e, float pitch, float volume) {
        MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.master(e, pitch, volume));
    }

    public static void sound(Object s, float pitch, float volume) {
        if (s instanceof SoundEvent e) uiSound(e, pitch, volume);
        else if (s instanceof RegistryEntry<?> r && r.value() instanceof SoundEvent e) uiSound(e, pitch, volume);
    }

    public static void particle(World w, ParticleEffect p, double x, double y, double z, double vx, double vy, double vz) {
        w.addParticleClient(p, x, y, z, vx, vy, vz);
    }

    public static ParticleEffect dust(float r, float g, float b) {
        return new DustParticleEffect(((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255), 1f);
    }

    public static float tickDelta() {
        return MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(true);
    }

    public static Vec3d camPos(Camera c) {
        return c.getPos();
    }

    public static Vec3d pos(Entity e) {
        return e.getPos();
    }

    public static void setTimeOfDay(net.minecraft.client.world.ClientWorld w, long t) {
        w.setTime(w.getTime(), t, false);
    }

    public static void hitboxes(boolean on) {
        MinecraftClient.getInstance().getEntityRenderDispatcher().setRenderHitboxes(on);
    }

    public static float cooldown(PlayerEntity p, Item item) {
        return p.getItemCooldownManager().getCooldownProgress(new ItemStack(item), 0f);
    }

    public static void mapPixel(NativeImage img, int x, int y, int mapColor) {
        img.setColorArgb(x, y, mapColor);
    }

    public static int fps() {
        return MinecraftClient.getInstance().getCurrentFps();
    }

    public static void onGameMessage(java.util.function.Consumer<net.minecraft.text.Text> h) {
        net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
            if (!overlay) h.accept(msg);
        });
    }

    public static net.minecraft.client.option.SimpleOption<Double> soundOption(net.minecraft.sound.SoundCategory cat) {
        return MinecraftClient.getInstance().options.getSoundVolumeOption(cat);
    }

    public static void chat(String msg) {
        var h = MinecraftClient.getInstance().getNetworkHandler();
        if (h != null) h.sendChatMessage(msg);
    }

    public static void place(net.minecraft.client.gui.widget.ClickableWidget w, int x, int y, int width) {
        w.setX(x);
        w.setY(y);
        w.setWidth(width);
    }

    public static int wx(net.minecraft.client.gui.widget.ClickableWidget w) {
        return w.getX();
    }

    public static int wy(net.minecraft.client.gui.widget.ClickableWidget w) {
        return w.getY();
    }

    public static void text3d(net.minecraft.client.util.math.MatrixStack m, net.minecraft.text.Text t, float x, float y, int color, net.minecraft.client.render.VertexConsumerProvider vc, int light) {
        net.minecraft.client.MinecraftClient.getInstance().textRenderer.draw(t, x, y, color, false, m.peek().getPositionMatrix(), vc, net.minecraft.client.font.TextRenderer.TextLayerType.NORMAL, 0, light);
    }

    public static void pixelArgb(NativeImage img, int x, int y, int argb) {
        img.setColorArgb(x, y, argb);
    }
}
