package cc.snow.cosmetics;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;

public final class RpcLog {
    private static Object last = RpcLog.class;

    private RpcLog() {
    }

    public static void tick(MinecraftClient client) {
        Object now = client.world == null ? null : client.isInSingleplayer() ? Boolean.TRUE : client.getCurrentServerEntry();
        if (now == last) return;
        last = now;
        if (now == null) SnowCosmetics.LOG.info("[SnowRPC] menu");
        else if (now == Boolean.TRUE) SnowCosmetics.LOG.info("[SnowRPC] mundo");
        else if (now instanceof ServerInfo s) SnowCosmetics.LOG.info("[SnowRPC] servidor {}", s.address.split(":")[0]);
        else SnowCosmetics.LOG.info("[SnowRPC] servidor ?");
    }
}
