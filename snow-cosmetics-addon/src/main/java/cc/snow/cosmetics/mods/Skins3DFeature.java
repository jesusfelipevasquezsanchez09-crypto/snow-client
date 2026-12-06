package cc.snow.cosmetics.mods;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;

public final class Skins3DFeature extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    public static void init() {
        net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof net.minecraft.client.render.entity.PlayerEntityRenderer pr) helper.register(new Skins3DFeature(pr));
        });
    }

    public Skins3DFeature(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, AbstractClientPlayerEntity player,
                       float limbAngle, float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {
        Skins3D.Mesh mesh = Skins3D.get(player);
        if (mesh == null) return;
        PlayerEntityModel<AbstractClientPlayerEntity> m = getContextModel();
        VertexConsumer vc = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(player.getSkinTextures().texture()));
        int overlay = LivingEntityRenderer.getOverlay(player, 0f);
        for (int i = 0; i < 6; i++) {
            float[] v = mesh.v[i];
            if (v.length == 0 || !Skins3D.draws(player, i)) continue;
            ModelPart part = switch (i) {
                case 0 -> m.head;
                case 1 -> m.body;
                case 2 -> m.rightArm;
                case 3 -> m.leftArm;
                case 4 -> m.rightLeg;
                default -> m.leftLeg;
            };
            matrices.push();
            part.rotate(matrices);
            MatrixStack.Entry e = matrices.peek();
            Matrix4f pm = e.getPositionMatrix();
            for (int k = 0; k + 7 < v.length; k += 8)
                vc.vertex(pm, v[k] / 16f, v[k + 1] / 16f, v[k + 2] / 16f)
                        .color(255, 255, 255, 255)
                        .texture(v[k + 6], v[k + 7])
                        .overlay(overlay)
                        .light(light)
                        .normal(e, v[k + 3], v[k + 4], v[k + 5]);
            matrices.pop();
        }
    }
}
