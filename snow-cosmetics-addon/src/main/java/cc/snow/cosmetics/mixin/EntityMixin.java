package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.Features;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
    private void snow$look(double dx, double dy, CallbackInfo ci) {
        if (Features.freelookActive() && (Object) this == MinecraftClient.getInstance().player) {
            Features.freelookLook(dx, dy);
            ci.cancel();
        }
    }
}
