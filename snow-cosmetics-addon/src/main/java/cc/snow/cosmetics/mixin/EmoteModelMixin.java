package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.emote.Emotes;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BipedEntityModel.class)
public abstract class EmoteModelMixin {
    @Inject(method = "setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void snow$emote(LivingEntity entity, float limbAngle, float limbDistance, float age, float headYaw, float headPitch, CallbackInfo ci) {
        if (!(entity instanceof PlayerEntity)) return;
        BipedEntityModel<?> m = (BipedEntityModel<?>) (Object) this;
        if (Emotes.apply(cc.snow.cosmetics.Remote.name((PlayerEntity) entity), m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg)) m.hat.copyTransform(m.head);
    }
}
