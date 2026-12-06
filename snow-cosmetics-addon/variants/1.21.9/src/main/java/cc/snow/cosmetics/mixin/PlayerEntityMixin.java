package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.O;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.util.Arm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerLikeEntity.class)
public abstract class PlayerEntityMixin {
    @Inject(method = "getMainArm", at = @At("HEAD"), cancellable = true)
    private void snow$leftHand(CallbackInfoReturnable<Arm> cir) {
        if ((Object) this == MinecraftClient.getInstance().player && O.on("viewmodel") && O.b("viewmodel", "Zurdos / Left Hand"))
            cir.setReturnValue(Arm.LEFT);
    }
}
