package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.Features;
import cc.snow.cosmetics.mods.O;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(net.minecraft.client.render.entity.EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
    @ModifyVariable(method = "renderHitbox", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private static float snow$r(float v) {
        return O.on("hitbox") ? Features.hitboxColor()[0] : v;
    }

    @ModifyVariable(method = "renderHitbox", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private static float snow$g(float v) {
        return O.on("hitbox") ? Features.hitboxColor()[1] : v;
    }

    @ModifyVariable(method = "renderHitbox", at = @At("HEAD"), argsOnly = true, ordinal = 3)
    private static float snow$b(float v) {
        return O.on("hitbox") ? Features.hitboxColor()[2] : v;
    }
}
