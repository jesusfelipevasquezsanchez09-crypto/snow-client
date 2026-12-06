package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.Skins3D;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerEntityRendererMixin {
    @Inject(method = "setModelPose", at = @At("TAIL"))
    private void snow$hideLayers(AbstractClientPlayerEntity player, CallbackInfo ci) {
        Skins3D.hideVanilla(((PlayerEntityRenderer) (Object) this).getModel(), player);
    }
}
