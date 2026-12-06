package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.Features;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Redirect(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;getYaw(F)F"))
    private float snow$yaw(Entity e, float tickDelta) {
        return Features.freelookActive() ? Features.flYaw : e.getYaw(tickDelta);
    }

    @Redirect(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;getPitch(F)F"))
    private float snow$pitch(Entity e, float tickDelta) {
        return Features.freelookActive() ? Features.flPitch : e.getPitch(tickDelta);
    }
}
