package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.Engine;
import cc.snow.cosmetics.HudCache;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = InGameHud.class, priority = 2000)
public abstract class HudCacheMixin {
    @Shadow
    @Final
    private MinecraftClient client;

    @Shadow
    protected abstract void renderVignetteOverlay(DrawContext ctx, Entity e);

    @Shadow
    protected abstract void renderCrosshair(DrawContext ctx, RenderTickCounter t);

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void snow$hudHead(DrawContext ctx, RenderTickCounter t, CallbackInfo ci) {
        if (HudCache.begin(ctx, client)) {
            snow$live(ctx, t);
            ci.cancel();
        }
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void snow$hudReturn(DrawContext ctx, RenderTickCounter t, CallbackInfo ci) {
        if (!Engine.hudCapturing) return;
        HudCache.end(ctx, client);
        snow$live(ctx, t);
    }

    private void snow$live(DrawContext ctx, RenderTickCounter t) {
        if (MinecraftClient.isFancyGraphicsOrBetter() && client.getCameraEntity() != null) renderVignetteOverlay(ctx, client.getCameraEntity());
        renderCrosshair(ctx, t);
        HudCache.blit(ctx);
    }

    @Inject(method = "renderVignetteOverlay", at = @At("HEAD"), cancellable = true)
    private void snow$vignetteSkip(DrawContext ctx, Entity e, CallbackInfo ci) {
        if (Engine.hudCapturing) ci.cancel();
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void snow$crossSkip(DrawContext ctx, RenderTickCounter t, CallbackInfo ci) {
        if (Engine.hudCapturing) ci.cancel();
    }
}
