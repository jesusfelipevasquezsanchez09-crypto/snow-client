package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.O;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameOverlayRenderer.class)
public abstract class InGameOverlayRendererMixin {
    @ModifyConstant(method = "renderFireOverlay", constant = @Constant(floatValue = -0.3f))
    private static float snow$fireHeight(float y) {
        if (!O.on("low-fire")) return y;
        return y - (1f - O.n("low-fire", "Altura del Fuego", 40) / 100f) * 0.7f;
    }

    @ModifyConstant(method = "renderFireOverlay", constant = @Constant(floatValue = 0.9f))
    private static float snow$fireAlpha(float a) {
        return O.on("low-fire") ? Math.max(0f, Math.min(1f, O.n("low-fire", "Opacidad", 70) / 100f)) : a;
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

    @Inject(method = "renderUnderwaterOverlay", at = @At("HEAD"), cancellable = true)
    private static void snow$water(CallbackInfo ci) {
        if (O.on("clear-water") && O.b("clear-water", "Quitar Filtro Azul")) ci.cancel();
    }
}
