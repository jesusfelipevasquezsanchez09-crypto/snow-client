package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.O;
import cc.snow.cosmetics.mods.OutlineFx;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(net.minecraft.client.render.WorldRenderer.class)
public abstract class WorldRendererMixin {
    @ModifyArgs(method = "drawBlockOutline", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/WorldRenderer;drawCuboidShapeOutline(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;Lnet/minecraft/util/shape/VoxelShape;DDDFFFF)V"))
    private void snow$outline(Args args) {
        if (!O.on("block-outline")) return;
        String c = O.s("block-outline", "Color de Borde");
        float[] rgb = c.startsWith("Rojo") ? new float[]{1f, 0.1f, 0.15f} : c.startsWith("Blanco") ? new float[]{1f, 1f, 1f} : new float[]{0f, 0.95f, 1f};
        args.set(6, rgb[0]);
        args.set(7, rgb[1]);
        args.set(8, rgb[2]);
        args.set(9, 1f);
    }

    @Inject(method = "drawBlockOutline", at = @At("TAIL"))
    private void snow$outlineFx(MatrixStack matrices, VertexConsumer vertexConsumer, Entity entity, double cameraX, double cameraY, double cameraZ,
                                BlockPos pos, BlockState state, CallbackInfo ci) {
        OutlineFx.draw(matrices, entity, cameraX, cameraY, cameraZ, pos, state);
    }
}
