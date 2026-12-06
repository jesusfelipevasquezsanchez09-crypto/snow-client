package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.Engine;
import net.minecraft.block.entity.BeaconBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.block.entity.BlockEntityRenderManager;
import net.minecraft.client.render.block.entity.state.BlockEntityRenderState;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockEntityRenderManager.class)
public abstract class EngineBlockEntityMixin {
    @Inject(method = "getRenderState", at = @At("HEAD"), cancellable = true)
    private void snow$engineCull(BlockEntity be, float tickDelta, ModelCommandRenderer.CrumblingOverlayCommand crumbling, CallbackInfoReturnable<BlockEntityRenderState> cir) {
        if (!Engine.on) return;
        BlockPos p = be.getPos();
        if (Engine.skipBlockEntity(p.getX(), p.getY(), p.getZ(), be instanceof BeaconBlockEntity)) cir.setReturnValue(null);
    }
}
