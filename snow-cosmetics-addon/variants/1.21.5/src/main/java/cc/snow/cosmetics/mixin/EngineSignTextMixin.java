package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.Engine;
import net.minecraft.block.entity.SignText;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.AbstractSignBlockEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractSignBlockEntityRenderer.class)
public abstract class EngineSignTextMixin {
    @Inject(method = "renderText", at = @At("HEAD"), cancellable = true)
    private void snow$farText(BlockPos pos, SignText text, MatrixStack matrices, VertexConsumerProvider vcp, int light, int lineHeight, int lineWidth, boolean front, CallbackInfo ci) {
        if (Engine.on && Engine.skipSignText(pos)) ci.cancel();
    }
}
