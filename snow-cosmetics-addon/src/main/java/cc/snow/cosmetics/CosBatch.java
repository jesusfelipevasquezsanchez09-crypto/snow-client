package cc.snow.cosmetics;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;

import java.util.LinkedHashMap;

public final class CosBatch {
    private CosBatch() {
    }

    private static final boolean IRIS = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("iris");
    private static final LinkedHashMap<RenderLayer, BufferAllocator> LAYERS = new LinkedHashMap<>();
    private static BufferAllocator fallback;
    private static VertexConsumerProvider.Immediate imm;
    private static boolean active;

    public static void begin() {
        active = !IRIS && !"off".equals(System.getProperty("snow.batch"));
    }

    public static void end() {
        if (active && imm != null) imm.draw();
        active = false;
    }

    static VertexConsumer buffer(VertexConsumerProvider vcp, RenderLayer layer) {
        if (!active) return vcp.getBuffer(layer);
        if (!LAYERS.containsKey(layer)) {
            if (LAYERS.size() >= 48) return vcp.getBuffer(layer);
            if (imm != null) imm.draw();
            if (fallback == null) fallback = new BufferAllocator(1 << 12);
            LAYERS.put(layer, new BufferAllocator(Math.max(layer.getExpectedBufferSize(), 1 << 18)));
            imm = VertexConsumerProvider.immediate(LAYERS, fallback);
        }
        return imm.getBuffer(layer);
    }
}
