package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.O;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.entity.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
    @ModifyArgs(method = "renderLabelIfPresent", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;scale(FFF)V"))
    private void snow$scale(Args a) {
        if (!O.on("nametags")) return;
        float f = Math.max(50, Math.min(200, O.n("nametags", "Escala", 100))) / 100f;
        a.set(0, (float) a.get(0) * f);
        a.set(1, (float) a.get(1) * f);
        a.set(2, (float) a.get(2) * f);
    }

    @ModifyArgs(method = "renderLabelIfPresent", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/font/TextRenderer;draw(Lnet/minecraft/text/Text;FFIZLorg/joml/Matrix4f;Lnet/minecraft/client/render/VertexConsumerProvider;Lnet/minecraft/client/font/TextRenderer$TextLayerType;II)I"))
    private void snow$text(Args a) {
        if (!O.on("nametags")) return;
        TextRenderer.TextLayerType layer = a.get(7);
        if (layer == TextRenderer.TextLayerType.SEE_THROUGH && O.b("nametags", "Ver a Través de Bloques")) a.set(3, 0xFFFFFFFF);
        if (layer == TextRenderer.TextLayerType.NORMAL && O.b("nametags", "Sombra en el Texto")) a.set(4, true);
    }
}
