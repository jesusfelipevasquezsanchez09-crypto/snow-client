package cc.snow.cosmetics;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.hud.debug.DebugHudEntries;
import net.minecraft.client.gui.hud.debug.DebugHudEntryVisibility;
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

    private static final KeyBinding.Category CAT = KeyBinding.Category.create(Identifier.of("snow_cosmetics", "main"));

    public static void push(DrawContext ctx) {
        ctx.getMatrices().pushMatrix();
    }

    public static void pop(DrawContext ctx) {
        ctx.getMatrices().popMatrix();
    }

    public static void translate(DrawContext ctx, float x, float y) {
        ctx.getMatrices().translate(x, y);
    }

    public static void scale(DrawContext ctx, float s) {
        ctx.getMatrices().scale(s, s);
    }

    public static void rotate(DrawContext ctx, float degrees) {
        ctx.getMatrices().rotate((float) Math.toRadians(degrees));
    }

    public static void push(DrawContext ctx, float x, float y, float s) {
        push(ctx);
        translate(ctx, x, y);
        scale(ctx, s);
    }

    public static void effectIcon(DrawContext ctx, StatusEffectInstance e, int x, int y) {
        ctx.drawGuiTexture(RenderPipelines.GUI_TEXTURED, InGameHud.getEffectTexture(e.getEffectType()), x, y, 9, 9);
    }

    public static void stackOverlay(DrawContext ctx, TextRenderer tr, ItemStack s, int x, int y) {
        ctx.drawStackOverlay(tr, s, x, y);
    }

    public static void tex(DrawContext ctx, Identifier id, int x, int y, float u, float v, int w, int h, int tw, int th) {
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y, u, v, w, h, tw, th);
    }

    public static NativeImageBackedTexture texture(NativeImage img) {
        return new NativeImageBackedTexture(() -> "snow_cosmetics", img);
    }

    public static NativeImageBackedTexture texture(int w, int h) {
        return new NativeImageBackedTexture("snow_cosmetics", w, h, true);
    }

    public static boolean shift() {
        return MinecraftClient.getInstance().isShiftPressed();
    }

    public interface ClickHandler {
        boolean allow(double x, double y, int button);
    }

    public static void onMouseClick(net.minecraft.client.gui.screen.Screen s, ClickHandler h) {
        net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.allowMouseClick(s).register((sc, click) -> h.allow(click.x(), click.y(), click.button()));
    }

    public static KeyBinding key(String id, int key) {
        return new KeyBinding(id, InputUtil.Type.KEYSYM, key, CAT);
    }

    public static void uiSound(SoundEvent e, float pitch, float volume) {
        MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(e, pitch, volume));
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
        return c.getCameraPos();
    }

    public static Vec3d pos(Entity e) {
        return e.getEntityPos();
    }

    public static void setTimeOfDay(net.minecraft.client.world.ClientWorld w, long t) {
        w.setTime(w.getTime(), t, false);
    }

    public static void hitboxes(boolean on) {
        MinecraftClient c = MinecraftClient.getInstance();
        boolean now = c.debugHudEntryList.isEntryVisible(DebugHudEntries.ENTITY_HITBOXES);
        if (now != on) c.debugHudEntryList.setEntryVisibility(DebugHudEntries.ENTITY_HITBOXES, on ? DebugHudEntryVisibility.ALWAYS_ON : DebugHudEntryVisibility.NEVER);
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
