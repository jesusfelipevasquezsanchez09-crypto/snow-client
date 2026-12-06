package cc.snow.cosmetics;

import cc.snow.cosmetics.model.PetModel;
import cc.snow.cosmetics.model.WingsModel;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

public final class CosmeticsFeature extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    private static final Identifier WHITE = Identifier.of("snow_cosmetics", "textures/white.png");

    public CosmeticsFeature(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state,
                       float limbAngle, float limbDistance) {
        long t = Perf.t0();
        draw(matrices, queue, light, state);
        Perf.t1(t);
    }

    private void draw(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state) {
        if (state.invisible) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        Entity e = mc.world.getEntityById(state.id);
        if (!(e instanceof AbstractClientPlayerEntity player)) return;
        Remote.Look look = Remote.look(player);
        if (look == null || !look.enabled) return;
        final float time = state.age / 20f;
        final int lightF = light;

        Identifier capeTex = ClothCape.on() ? CapeManager.capeFor(player) : null;
        if (capeTex != null && ClothCape.replaces(player) && ClothCape.visible(player)) {
            final ClothCape.Sim sim = ClothCape.sim(player);
            matrices.push();
            PlayerEntityModel capeModel = getContextModel();
            capeModel.setAngles(state);
            capeModel.body.applyTransform(matrices);
            matrices.translate(0f, 6f / 16f, 0f);
            matrices.scale(1f / 16f, -1f / 16f, -1f / 16f);
            queue.submitCustom(matrices, RenderLayer.getEntityCutoutNoCull(capeTex), (entry, vc) -> { long t = Perf.t0(); Draw.cloth(vc, entry, sim, lightF); Perf.t1(t); });
            matrices.pop();
        }

        if (!Perf.nearSq(state.squaredDistanceToCamera, Perf.cosmetics)) return;

        if (Catalog.isWings(look.equipped.get("wings")) && !player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) {
            final WingsModel w = Models.wingsFor(look.equipped.get("wings"), Perf.farSq(look, state.squaredDistanceToCamera));
            if (w != null) {
                matrices.push();
                PlayerEntityModel model = getContextModel();
                model.setAngles(state);
                model.body.applyTransform(matrices);
                matrices.translate(0f, 6f / 16f, 0f);
                matrices.scale(1f / 16f, -1f / 16f, -1f / 16f);
                if (look.equipped.get("cape") != null) matrices.translate(0f, 0f, -1.1f);
                queue.submitCustom(matrices, RenderLayer.getEntityCutoutNoCull(Draw.tex(w, WHITE)), (entry, vc) -> { long t = Perf.t0(); Draw.wings(vc, entry, w, time, lightF); Perf.t1(t); });
                matrices.pop();
            }
        }

        if (look.equipped.get("hat") != null) {
            final WingsModel w = Models.hatFor(look.equipped.get("hat"));
            if (w != null) {
                matrices.push();
                PlayerEntityModel model = getContextModel();
                model.setAngles(state);
                model.head.applyTransform(matrices);
                matrices.scale(1f / 16f, -1f / 16f, -1f / 16f);
                queue.submitCustom(matrices, RenderLayer.getEntityCutoutNoCull(Draw.tex(w, WHITE)), (entry, vc) -> { long t = Perf.t0(); Draw.single(vc, entry, w, time, lightF); Perf.t1(t); });
                matrices.pop();
            }
        }

        {
            final PetModel pm = Models.pet(look.equipped.get("pet"));
            final String pose = look.petPose;
            if (pm != null) {
                matrices.push();
                matrices.translate(0f, 24f / 16f, 0f);
                matrices.scale(1f / 16f, -1f / 16f, -1f / 16f);
                matrices.translate(18f, 0f, 3f);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotation(-0.9f));
                matrices.scale(0.85f, 0.85f, 0.85f);
                queue.submitCustom(matrices, RenderLayer.getEntityCutoutNoCull(WHITE), (entry, vc) -> { long t = Perf.t0(); Draw.pet(vc, entry, pm, pose, time, lightF); Perf.t1(t); });
                matrices.pop();
            }
        }
    }
}
