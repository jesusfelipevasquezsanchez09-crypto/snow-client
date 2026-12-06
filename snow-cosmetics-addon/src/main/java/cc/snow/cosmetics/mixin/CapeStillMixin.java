package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.O;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntity.class)
public abstract class CapeStillMixin {
    @Inject(method = "updateCapeAngles", at = @At("HEAD"), cancellable = true)
    private void snow$capeStill(CallbackInfo ci) {
        PlayerEntity p = (PlayerEntity) (Object) this;
        if (p != MinecraftClient.getInstance().player || !O.on("animations") || O.b("animations", "Movimiento de Capa")) return;
        p.prevCapeX = p.capeX = p.getX();
        p.prevCapeY = p.capeY = p.getY();
        p.prevCapeZ = p.capeZ = p.getZ();
        ci.cancel();
    }
}
