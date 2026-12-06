package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.SnowStateAccess;
import cc.snow.cosmetics.emote.Emotes;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BipedEntityModel.class)
public abstract class EmoteModelMixin {
    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/BipedEntityRenderState;)V", at = @At("TAIL"))
    private void snow$emote(BipedEntityRenderState state, CallbackInfo ci) {
        if (!(state instanceof SnowStateAccess s)) return;
        BipedEntityModel<?> m = (BipedEntityModel<?>) (Object) this;
        Emotes.apply(s.snow$getName(), m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg);
    }
}
