package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.CapeManager;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayerEntity.class)
public abstract class AbstractClientPlayerEntityMixin {
    @Inject(method = "getCapeTexture", at = @At("RETURN"), cancellable = true)
    private void snow$cosmeticCape(CallbackInfoReturnable<Identifier> cir) {
        Identifier cape = CapeManager.capeFor((AbstractClientPlayerEntity) (Object) this);
        if (cape != null) cir.setReturnValue(cc.snow.cosmetics.ClothCape.replaces((AbstractClientPlayerEntity) (Object) this) ? null : cape);
    }

    @Inject(method = "getElytraTexture", at = @At("RETURN"), cancellable = true)
    private void snow$cosmeticElytra(CallbackInfoReturnable<Identifier> cir) {
        Identifier cape = CapeManager.capeFor((AbstractClientPlayerEntity) (Object) this);
        if (cape != null) cir.setReturnValue(cape);
    }
}
