package cc.snow.cosmetics.mods;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;

public final class WorldHook {
    private WorldHook() {
    }

    public static void init() {
        net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
            if (ctx.consumers() == null) return;
            MatrixStack m = ctx.matrices() != null ? ctx.matrices() : new MatrixStack();
            Lyrics.render3d(m, ctx.consumers(), MinecraftClient.getInstance().gameRenderer.getCamera());
        });
        Lyrics.has3d = true;
    }
}
