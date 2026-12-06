package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.O;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class ViewBobbingMixin {
    @org.spongepowered.asm.mixin.Shadow
    @org.spongepowered.asm.mixin.Final
    private net.minecraft.client.MinecraftClient client;

    @org.spongepowered.asm.mixin.Unique
    private static boolean snow$inHand;

    @Inject(method = "renderHand", at = @At("HEAD"))
    private void snow$handStart(CallbackInfo ci) {
        snow$inHand = true;
    }

    @Inject(method = "renderHand", at = @At("RETURN"))
    private void snow$handEnd(CallbackInfo ci) {
        snow$inHand = false;
    }

    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    private void snow$bob(net.minecraft.client.util.math.MatrixStack matrices, float tickDelta, CallbackInfo ci) {
        if (!O.on("view-bobbing")) return;
        ci.cancel();
        if (!(client.getCameraEntity() instanceof net.minecraft.entity.player.PlayerEntity p)) return;
        if (snow$inHand && !O.b("view-bobbing", "Balanceo de Mano")) return;
        if (p.isSprinting() && !O.b("view-bobbing", "Balanceo al Correr")) return;
        float k = O.n("view-bobbing", "Intensidad", 50) / 50f;
        float f = p.horizontalSpeed - p.prevHorizontalSpeed;
        float g = -(p.horizontalSpeed + f * tickDelta);
        float h = net.minecraft.util.math.MathHelper.lerp(tickDelta, p.prevStrideDistance, p.strideDistance) * k;
        matrices.translate(net.minecraft.util.math.MathHelper.sin(g * (float) Math.PI) * h * 0.5f, -Math.abs(net.minecraft.util.math.MathHelper.cos(g * (float) Math.PI) * h), 0f);
        matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees(net.minecraft.util.math.MathHelper.sin(g * (float) Math.PI) * h * 3f));
        matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotationDegrees(Math.abs(net.minecraft.util.math.MathHelper.cos(g * (float) Math.PI - 0.2f) * h) * 5f));
    }

}
