package cc.snow.cosmetics;

import cc.snow.cosmetics.model.PetModel;
import cc.snow.cosmetics.model.WingsModel;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

public final class CosmeticsFeature extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    private static final Identifier WHITE = Identifier.of("snow_cosmetics", "textures/white.png");

    public CosmeticsFeature(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, AbstractClientPlayerEntity player,
                       float limbAngle, float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {
        if (!Perf.TIME) {
            draw(matrices, vertexConsumers, light, player, tickDelta);
            return;
        }
        long t = System.nanoTime();
        draw(matrices, vertexConsumers, light, player, tickDelta);
        Perf.cosNs += System.nanoTime() - t;
    }

    private void draw(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, AbstractClientPlayerEntity player, float tickDelta) {
        Remote.Look look = Remote.look(player);
        if (look == null || !look.enabled || player.isInvisible()) return;
        float time = (player.age + tickDelta) / 20f;

        // Render capes independently; skip distance work and model setup if no other cosmetic is equipped.
        Identifier capeTex = ClothCape.on() ? CapeManager.capeFor(player) : null;
        if (capeTex != null && ClothCape.replaces(player) && ClothCape.visible(player)) {
            final ClothCape.Sim sim = ClothCape.sim(player);
            matrices.push();
            getContextModel().body.rotate(matrices);
            matrices.translate(0f, 6f / 16f, 0f);
            matrices.scale(1f / 16f, -1f / 16f, -1f / 16f);
            VertexConsumer vc = CosBatch.buffer(vertexConsumers, RenderLayer.getEntityCutoutNoCull(capeTex));
            Draw.cloth(vc, matrices.peek(), sim, light);
            matrices.pop();
        }
        String wingsId = look.equipped.get("wings");
        String hatId = look.equipped.get("hat");
        String petId = look.equipped.get("pet");
        boolean hasWings = Catalog.isWings(wingsId) && !player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA);
        boolean hasHat = hatId != null;
        boolean hasPet = petId != null;
        if (!hasWings && !hasHat && !hasPet) return;
        if (!Perf.near(player, Perf.cosmetics)) return;

        if (hasWings) {
            WingsModel w = Models.wingsFor(wingsId, Perf.far(player, look));
            if (w != null) {
                matrices.push();
                getContextModel().body.rotate(matrices);
                matrices.translate(0f, 6f / 16f, 0f);
                matrices.scale(1f / 16f, -1f / 16f, -1f / 16f);
                VertexConsumer vc = CosBatch.buffer(vertexConsumers, RenderLayer.getEntityCutoutNoCull(Draw.tex(w, WHITE)));
                if (look.equipped.get("cape") != null) matrices.translate(0f, 0f, -1.1f);
                Draw.wings(vc, matrices.peek(), w, time, light);
                matrices.pop();
            }
        }

        if (hasHat) {
            WingsModel w = Models.hatFor(hatId);
            if (w != null) {
                matrices.push();
                getContextModel().head.rotate(matrices);
                matrices.scale(1f / 16f, -1f / 16f, -1f / 16f);
                VertexConsumer vc = CosBatch.buffer(vertexConsumers, RenderLayer.getEntityCutoutNoCull(Draw.tex(w, WHITE)));
                Draw.single(vc, matrices.peek(), w, time, light);
                matrices.pop();
            }
        }

        {
            PetModel pm = Models.pet(petId);
            if (pm != null) {
                matrices.push();
                matrices.translate(0f, 24f / 16f, 0f);
                matrices.scale(1f / 16f, -1f / 16f, -1f / 16f);
                matrices.translate(18f, 0f, 3f);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotation(-0.9f));
                matrices.scale(0.85f, 0.85f, 0.85f);
                VertexConsumer vc = CosBatch.buffer(vertexConsumers, RenderLayer.getEntityCutoutNoCull(WHITE));
                Draw.pet(vc, matrices.peek(), pm, look.petPose, time, light);
                matrices.pop();
            }
        }
    }
}
