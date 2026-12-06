package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.Engine;
import net.minecraft.block.entity.BeaconBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderDispatcher;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockEntityRenderDispatcher.class)
public abstract class EngineBlockEntityMixin {
    @Inject(method = "render(Lnet/minecraft/block/entity/BlockEntity;FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;)V", at = @At("HEAD"), cancellable = true)
    private void snow$engineCull(BlockEntity be, float tickDelta, MatrixStack matrices, VertexConsumerProvider vcp, CallbackInfo ci) {
        if (!Engine.on) return;
        BlockPos p = be.getPos();
        if (Engine.skipBlockEntity(p.getX(), p.getY(), p.getZ(), be instanceof BeaconBlockEntity)) ci.cancel();
    }
}
