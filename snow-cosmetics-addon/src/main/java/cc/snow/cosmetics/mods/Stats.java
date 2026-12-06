package cc.snow.cosmetics.mods;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Item;
import net.minecraft.item.Items;

public final class Stats {
    private Stats() {
    }

    private static double px, py, pz, speedH, speed3;
    private static boolean havePos;
    private static long lastTimePacket;
    private static final float[] TPS = new float[5];
    private static int tpsN;
    public static int kills, streak, bestStreak;
    public static int combo;
    public static long lastCritAt;
    public static double lastReach = -1;
    public static net.minecraft.entity.LivingEntity target;
    public static long targetAt;

    public static net.minecraft.entity.LivingEntity target() {
        if (target == null || System.currentTimeMillis() - targetAt > 5000 || target.isRemoved()) return null;
        return target;
    }
    public static final int[] FPS = new int[120];
    public static int fpsHead, fpsCount;
    private static long lastFpsSample;
    private static final Item[] CD_ITEMS = {Items.ENDER_PEARL, Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE};
    private static final float[] cdP0 = new float[3];
    private static final long[] cdT0 = new long[3];

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(Stats::tick);
        ClientPlayConnectionEvents.JOIN.register((h, s, c) -> {
            havePos = false;
            tpsN = 0;
            lastTimePacket = 0;
            if (O.b("kill-counter", "Reiniciar al Cambiar de Servidor")) kills = streak = 0;
        });
    }

    private static void tick(MinecraftClient c) {
        long now = System.currentTimeMillis();
        if (now - lastFpsSample >= 1000) {
            lastFpsSample = now;
            FPS[fpsHead] = cc.snow.cosmetics.V.fps();
            fpsHead = (fpsHead + 1) % FPS.length;
            fpsCount = Math.min(FPS.length, fpsCount + 1);
        }
        if (c.player == null) {
            havePos = false;
            return;
        }
        double x = c.player.getX(), y = c.player.getY(), z = c.player.getZ();
        if (havePos) {
            double dx = x - px, dy = y - py, dz = z - pz;
            speedH += (Math.sqrt(dx * dx + dz * dz) * 20 - speedH) * 0.35;
            speed3 += (Math.sqrt(dx * dx + dy * dy + dz * dz) * 20 - speed3) * 0.35;
        }
        px = x;
        py = y;
        pz = z;
        havePos = true;
        if (c.player.isDead()) streak = 0;
    }

    public static double speed(boolean horizontal) {
        return horizontal ? speedH : speed3;
    }

    public static void onTimePacket() {
        long now = System.currentTimeMillis();
        if (lastTimePacket > 0) {
            long dt = now - lastTimePacket;
            if (dt > 50) {
                TPS[tpsN % TPS.length] = Math.min(20f, 20000f / dt);
                tpsN++;
            }
        }
        lastTimePacket = now;
    }

    public static float tps() {
        int n = Math.min(tpsN, TPS.length);
        if (n == 0) return -1;
        float s = 0;
        for (int i = 0; i < n; i++) s += TPS[i];
        return s / n;
    }

    public static void onKill() {
        kills++;
        streak++;
        bestStreak = Math.max(bestStreak, streak);
    }

    public static float[] cooldown(int i) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null) return new float[]{0, -1};
        float p = cc.snow.cosmetics.V.cooldown(c.player, CD_ITEMS[i]);
        long now = System.currentTimeMillis();
        if (p <= 0f) {
            cdP0[i] = 0;
            return new float[]{0, -1};
        }
        if (cdP0[i] <= 0f || p > cdP0[i]) {
            cdP0[i] = p;
            cdT0[i] = now;
        }
        float done = cdP0[i] - p;
        float secs = done > 0.01f ? (now - cdT0[i]) / 1000f * p / done : -1;
        return new float[]{p, secs};
    }
}
