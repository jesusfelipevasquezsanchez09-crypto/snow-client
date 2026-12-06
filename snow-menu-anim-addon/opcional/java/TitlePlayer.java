package cc.snow.menuanim;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

/**
 * Dibuja en el menu de titulo al jugador con SU PROPIA skin (la de la cuenta que esta usando el cliente).
 * Pose por defecto: saludando. Al hacer clic sobre el muneco (lo detecta SnowScreens) cambia de pose.
 * SnowScreens lo llama por reflexion: si este archivo no existe, el menu simplemente no dibuja el muneco.
 */
public final class TitlePlayer {
    private static PlayerEntityModel<AbstractClientPlayerEntity> wide, slim;
    private static int idx = 0;
    private static long t0 = System.currentTimeMillis();
    private static float yawBody;

    private TitlePlayer() {
    }

    /** Siguiente pose: hola, brazos abiertos, salto, baile, reposo. */
    public static void next() {
        idx = (idx + 1) % 5;
        t0 = System.currentTimeMillis();
    }

    /** cx = centro horizontal, feet = y de los pies, size = pixeles por bloque (el muneco mide 2 bloques). */
    public static void draw(DrawContext ctx, int cx, int feet, int size, int mx, int my) {
        try {
            TitleConfig.ensure();
            if (!TitleConfig.skin || TitleWorld.isScene()) return;
            render(ctx, cx, feet, size * TitleConfig.skinSize / 100, mx, my);
        } catch (Throwable ignored) {
        }
    }

    /**
     * Dibuja al jugador DENTRO del escenario 3D (misma matriz que los bloques): camina con su skin, y si wave=true se detiene a saludar.
     * ghost=true lo dibuja translucido y sin prueba de profundidad: se ve la silueta a traves de las casas si algo lo tapa.
     * (px,py,pz) = pies en coordenadas de bloques; yawDeg: 0 mira al sur (+z), 90 al oeste.
     */
    public static void drawWalker(MatrixStack ms, VertexConsumerProvider vcp, float px, float py, float pz, float yawDeg, boolean walking, boolean wave, float t, boolean ghost) {
        try {
            MinecraftClient c = MinecraftClient.getInstance();
            SkinTextures sk = c.getSkinProvider().getSkinTextures(c.getGameProfile());
            boolean thin = sk.model() == SkinTextures.Model.SLIM;
            if (wide == null) wide = new PlayerEntityModel<>(c.getEntityModelLoader().getModelPart(EntityModelLayers.PLAYER), false);
            if (slim == null) slim = new PlayerEntityModel<>(c.getEntityModelLoader().getModelPart(EntityModelLayers.PLAYER_SLIM), true);
            PlayerEntityModel<AbstractClientPlayerEntity> m = thin ? slim : wide;
            for (ModelPart p : new ModelPart[]{m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}) {
                p.pitch = 0f;
                p.yaw = 0f;
                p.roll = 0f;
            }
            if (walking) {
                float sw = (float) Math.sin(t * 7.5f) * .85f;
                m.rightArm.pitch = sw;
                m.leftArm.pitch = -sw;
                m.rightLeg.pitch = -sw;
                m.leftLeg.pitch = sw;
                m.head.pitch = (float) Math.sin(t * 15f) * .03f;
            } else if (wave) {
                m.leftArm.roll = -(2.6f + (float) Math.sin(t * 9) * .3f);
                m.rightArm.roll = .08f;
                m.head.yaw = (float) Math.sin(t * 2f) * .25f;
            } else {
                m.rightArm.roll = .06f;
                m.leftArm.roll = -.06f;
            }
            m.hat.copyTransform(m.head);
            m.jacket.copyTransform(m.body);
            m.leftSleeve.copyTransform(m.leftArm);
            m.rightSleeve.copyTransform(m.rightArm);
            m.leftPants.copyTransform(m.leftLeg);
            m.rightPants.copyTransform(m.rightLeg);
            float k = TitleConfig.skinSize / 100f;
            ms.push();
            try {
                ms.translate(px, py, pz);
                ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180f - yawDeg));
                ms.scale(-k, -k, k);
                ms.translate(0f, -1.501f, 0f);
                VertexConsumer vc = vcp.getBuffer(ghost ? RenderLayer.getEntityTranslucent(sk.texture()) : RenderLayer.getEntityCutoutNoCull(sk.texture()));
                m.render(ms, vc, LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV, ghost ? 0x70FFFFFF : 0xFFFFFFFF);
            } finally {
                ms.pop();
            }
        } catch (Throwable ignored) {
        }
    }

    private static float clamp(float v) {
        return Math.max(-1f, Math.min(1f, v));
    }

    private static void render(DrawContext ctx, int cx, int feet, int size, int mx, int my) {
        MinecraftClient c = MinecraftClient.getInstance();
        SkinTextures sk = c.getSkinProvider().getSkinTextures(c.getGameProfile());
        boolean thin = sk.model() == SkinTextures.Model.SLIM;
        if (wide == null) wide = new PlayerEntityModel<>(c.getEntityModelLoader().getModelPart(EntityModelLayers.PLAYER), false);
        if (slim == null) slim = new PlayerEntityModel<>(c.getEntityModelLoader().getModelPart(EntityModelLayers.PLAYER_SLIM), true);
        PlayerEntityModel<AbstractClientPlayerEntity> m = thin ? slim : wide;

        float t = (System.currentTimeMillis() - t0) / 1000f;
        float lx = clamp((mx - cx) / (size * 2f));
        float ly = clamp((my - (feet - size * 1.7f)) / (size * 2f));
        float jump = pose(m, t, lx, ly);

        MatrixStack ms = ctx.getMatrices();
        ms.push();
        try {
            ms.translate(cx, feet - jump * size, 150);
            ms.scale(size, size, -size);
            ms.multiply(RotationAxis.POSITIVE_Y.rotation(yawBody));
            ms.translate(0f, -1.501f, 0f);
            VertexConsumer vc = ctx.getVertexConsumers().getBuffer(RenderLayer.getEntityTranslucentEmissive(sk.texture()));
            m.render(ms, vc, LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV, 0xFFFFFFFF);
            ctx.draw();
        } finally {
            ms.pop();
        }
    }

    /** Devuelve el salto en bloques. roll negativo en brazo izquierdo = brazo hacia la derecha de la pantalla. */
    private static float pose(PlayerEntityModel<AbstractClientPlayerEntity> m, float t, float lx, float ly) {
        for (ModelPart p : new ModelPart[]{m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}) {
            p.pitch = 0f;
            p.yaw = 0f;
            p.roll = 0f;
        }
        yawBody = 0f;
        float jump = 0f, hy = 0f, hp = 0f;
        switch (idx) {
            case 0 -> { // hola
                m.leftArm.roll = -(2.6f + (float) Math.sin(t * 9) * .3f);
                m.rightArm.roll = .08f;
                hy = .15f;
                hp = -.05f;
            }
            case 1 -> { // brazos abiertos
                m.rightArm.roll = 1.45f;
                m.leftArm.roll = -1.45f;
                hy = (float) Math.sin(t * 2) * .35f;
            }
            case 2 -> { // salto
                float s = (float) Math.sin(t * 8) * .1f;
                m.rightArm.roll = 2.7f - s;
                m.leftArm.roll = -(2.7f - s);
                jump = Math.abs((float) Math.sin(t * 5)) * .19f;
                hp = -.15f;
            }
            case 3 -> { // baile
                float s = (float) Math.sin(t * 7);
                m.leftArm.roll = -(1.2f + s * 1.2f);
                m.rightArm.roll = 1.2f - s * 1.2f;
                m.rightLeg.pitch = s * .5f;
                m.leftLeg.pitch = -s * .5f;
                yawBody = (float) Math.sin(t * 3.5) * .4f;
                jump = Math.abs(s) * .075f;
            }
            default -> { // reposo
                m.rightArm.roll = .06f;
                m.leftArm.roll = -.06f;
                hp = (float) Math.sin(t * 1.5) * .05f;
            }
        }
        m.head.yaw = hy + lx * .5f;
        m.head.pitch = hp + ly * .25f;
        m.hat.copyTransform(m.head);
        m.jacket.copyTransform(m.body);
        m.leftSleeve.copyTransform(m.leftArm);
        m.rightSleeve.copyTransform(m.rightArm);
        m.leftPants.copyTransform(m.leftLeg);
        m.rightPants.copyTransform(m.rightLeg);
        return jump;
    }
}
