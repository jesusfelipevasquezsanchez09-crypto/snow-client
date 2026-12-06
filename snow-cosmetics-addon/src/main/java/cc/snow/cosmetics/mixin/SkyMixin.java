package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.O;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientWorld.class)
public abstract class SkyMixin {
    @Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true)
    private void snow$sky(net.minecraft.util.math.Vec3d cam, float delta, CallbackInfoReturnable<net.minecraft.util.math.Vec3d> cir) {
        if (!O.on("custom-sky")) return;
        String c = O.s("custom-sky", "Cielo");
        double[] k = c.startsWith("Atardecer") ? new double[]{1.0, 0.55, 0.3} : c.startsWith("Violeta") ? new double[]{0.55, 0.35, 0.95}
                : c.startsWith("Rosa") ? new double[]{1.0, 0.55, 0.78} : c.startsWith("Oscuro") ? new double[]{0.06, 0.07, 0.12} : null;
        if (k == null) return;
        var v = cir.getReturnValue();
        double lum = Math.min(1.0, (v.x * 0.3 + v.y * 0.59 + v.z * 0.11) / 0.6);
        cir.setReturnValue(new net.minecraft.util.math.Vec3d(k[0] * lum, k[1] * lum, k[2] * lum));
    }

    @Inject(method = {"getStarBrightness", "method_23787"}, at = @At("RETURN"), cancellable = true)
    private void snow$stars(float delta, CallbackInfoReturnable<Float> cir) {
        if (O.on("custom-sky") && O.b("custom-sky", "Mostrar Estrellas")) cir.setReturnValue(Math.max(cir.getReturnValueF(), 0.6f));
    }
}
