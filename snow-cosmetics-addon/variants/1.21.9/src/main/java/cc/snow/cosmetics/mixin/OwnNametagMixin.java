package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.O;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
public abstract class OwnNametagMixin {
    @Inject(method = "hasLabel(Lnet/minecraft/entity/LivingEntity;D)Z", at = @At("HEAD"), cancellable = true)
    private void snow$own(LivingEntity e, double dist, CallbackInfoReturnable<Boolean> cir) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || e != c.player || !O.on("own-nametag")) return;
        if (c.options.getPerspective().isFirstPerson() || !MinecraftClient.isHudEnabled() || e.isInvisible()) return;
        cir.setReturnValue(true);
    }
}
