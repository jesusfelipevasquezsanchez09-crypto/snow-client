package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.O;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientWorld.class)
public abstract class ClientWorldMixin {

    @Inject(method = "getBrightness", at = @At("HEAD"), cancellable = true)
    private void snow$noShade(Direction dir, boolean shaded, CallbackInfoReturnable<Float> cir) {
        if (cc.snow.cosmetics.Perf.noShade) cir.setReturnValue(1.0f);
    }
}
