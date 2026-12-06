package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.LoadingVideo;
import cc.snow.cosmetics.ui.Gfx;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SplashOverlay.class)
public abstract class SplashOverlayMixin {
    @Shadow
    private float progress;
    @Shadow
    private long reloadCompleteTime;

    @Inject(method = "render", at = @At("RETURN"))
    private void snow$video(MatrixStack ms, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!LoadingVideo.available()) return;
        float f = reloadCompleteTime > -1L ? (Util.getMeasuringTimeMs() - reloadCompleteTime) / 1000f : -1f;
        float fade = f >= 1f ? 1f - Math.max(0f, Math.min(1f, f - 1f)) : 1f;
        if (fade <= 0.01f) {
            LoadingVideo.done();
            return;
        }
        MinecraftClient c = MinecraftClient.getInstance();
        LoadingVideo.draw(new Gfx(ms, c.textRenderer), c.getWindow().getScaledWidth(), c.getWindow().getScaledHeight(), fade, progress);
    }
}
