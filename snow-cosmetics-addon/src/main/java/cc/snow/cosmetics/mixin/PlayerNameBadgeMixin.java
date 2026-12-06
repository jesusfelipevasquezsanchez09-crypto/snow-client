package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.Badge;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntity.class)
public abstract class PlayerNameBadgeMixin {
    @Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true)
    private void snow$badge(CallbackInfoReturnable<Text> cir) {
        if (!((Object) this instanceof AbstractClientPlayerEntity p)) return;
        Text t = Badge.badged(cc.snow.cosmetics.Remote.name(p), cir.getReturnValue());
        if (t != null) cir.setReturnValue(t);
    }
}
