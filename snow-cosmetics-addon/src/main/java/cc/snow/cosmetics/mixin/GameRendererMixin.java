package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.Features;
import cc.snow.cosmetics.mods.O;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void snow$fov(Camera camera, float tickDelta, boolean changingFov, CallbackInfoReturnable<Object> cir) {
        Object r = cir.getReturnValue();
        boolean isFloat = r instanceof Float;
        double v = ((Number) r).doubleValue();
        if (!changingFov) {
            if (O.on("viewmodel")) set(cir, isFloat, O.n("viewmodel", "Hand FOV", 70));
            return;
        }
        if (O.on("fov-changer")) v = Math.min(v, O.n("fov-changer", "FOV Máximo", 90));
        float z = Features.zoomMul();
        if (z != 1f) v *= z;
        set(cir, isFloat, v);
    }

    private static void set(CallbackInfoReturnable<Object> cir, boolean isFloat, double v) {
        cir.setReturnValue(isFloat ? (Object) (float) v : (Object) v);
    }

    @ModifyConstant(method = "tiltViewWhenHurt", constant = @Constant(doubleValue = 14.0))
    private double snow$hurt(double original) {
        return O.on("hurt-cam") ? original * O.n("hurt-cam", "Intensidad de Sacudida", 0) / 100.0 : original;
    }

    @Inject(method = "showFloatingItem", at = @At("HEAD"), cancellable = true)
    private void snow$totem(ItemStack stack, CallbackInfo ci) {
        if (O.on("totem") && O.b("totem", "Ocultar en Mano Principal") && stack.isOf(Items.TOTEM_OF_UNDYING)) ci.cancel();
    }

    @ModifyArgs(method = "renderFloatingItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;scale(FFF)V"))
    private void snow$totemScale(Args args) {
        if (!O.on("totem")) return;
        float f = Math.max(20, Math.min(100, O.n("totem", "Escala del Tótem", 40))) / 100f;
        float x = args.get(0), y = args.get(1), z = args.get(2);
        args.set(0, x * f);
        args.set(1, y * f);
        args.set(2, z * f);
    }
}
