package cc.snow.cosmetics.mods;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;

public final class WorldHook {
    private WorldHook() {
    }

    public static void init() {
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.BEFORE_ENTITIES.register(ctx -> {
            cc.snow.cosmetics.Perf.world = true;
            cc.snow.cosmetics.CosBatch.begin();
        });
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
            cc.snow.cosmetics.CosBatch.end();
            cc.snow.cosmetics.Perf.world = false;
            if (ctx.consumers() == null) return;
            MatrixStack m = ctx.matrixStack() != null ? ctx.matrixStack() : new MatrixStack();
            Lyrics.render3d(m, ctx.consumers(), ctx.camera());
        });
        Lyrics.has3d = true;
    }
}
