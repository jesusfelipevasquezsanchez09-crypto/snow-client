package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.Features;
import cc.snow.cosmetics.mods.O;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraFovMixin {
    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void snow$fov(float tickDelta, CallbackInfoReturnable<Float> cir) {
        float v = cir.getReturnValueF();
        if (O.on("fov-changer")) v = Math.min(v, O.n("fov-changer", "FOV Máximo", 90));
        float z = Features.zoomMul();
        if (z != 1f) v *= z;
        cir.setReturnValue(v);
    }

    @Inject(method = "calculateHudFov", at = @At("RETURN"), cancellable = true)
    private void snow$handFov(float tickDelta, CallbackInfoReturnable<Float> cir) {
        if (O.on("viewmodel")) cir.setReturnValue((float) O.n("viewmodel", "Hand FOV", 70));
    }
}
