package cc.snow.cosmetics;

import cc.snow.cosmetics.mods.O;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Items;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;

public final class ClothCape {
    public static final int N = 16;
    private static final float DT = 1f / 60f;

    public static final class Sim {
        public final float[] u = new float[N + 1], v = new float[N + 1];
        private final float[] pu = new float[N + 1], pv = new float[N + 1];
        private double x, y, z;
        private boolean seen;
        private float fwd, vy, sneak;
        private long last;
        private float time;
        private long touched;

        Sim() {
            for (int i = 0; i <= N; i++) {
                u[i] = pu[i] = .5f;
                v[i] = pv[i] = i;
            }
        }
    }

    private static final Map<String, Sim> SIMS = new HashMap<>();
    private static long lastClean;

    private ClothCape() {
    }

    private static final boolean WAVEY = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("waveycapes");

    public static boolean on() {
        return !WAVEY && O.on("cape-physics");
    }

    public static boolean replaces(AbstractClientPlayerEntity p) {
        return on() && Perf.near(p, Perf.cloth) && !p.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA);
    }

    public static boolean visible(AbstractClientPlayerEntity p) {
        return !p.isInvisible() && p.isPartVisible(net.minecraft.entity.player.PlayerModelPart.CAPE);
    }

    private static String key(AbstractClientPlayerEntity p) {
        return p.getName().getString().toLowerCase(Locale.ROOT);
    }

    public static Sim sim(AbstractClientPlayerEntity p) {
        Sim s = SIMS.computeIfAbsent(key(p), k -> new Sim());
        s.touched = System.currentTimeMillis();
        return s;
    }

    public static void tick(MinecraftClient mc) {
        if (mc.world == null) {
            SIMS.clear();
            return;
        }
        if (!on() || SIMS.isEmpty()) return;
        for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
            Sim s = SIMS.get(key(p));
            if (s == null) continue;
            if (s.seen) {
                double dx = p.getX() - s.x, dz = p.getZ() - s.z;
                double yaw = Math.toRadians(p.bodyYaw);
                float f = (float) (dx * -Math.sin(yaw) + dz * Math.cos(yaw));
                s.fwd += (f - s.fwd) * .5f;
                s.vy += ((float) (p.getY() - s.y) - s.vy) * .5f;
            }
            s.x = p.getX();
            s.y = p.getY();
            s.z = p.getZ();
            s.seen = true;
            s.sneak += ((p.isInSneakingPose() ? 1f : 0f) - s.sneak) * .5f;
        }
        long now = System.currentTimeMillis();
        if (now - lastClean > 5000) {
            lastClean = now;
            for (Iterator<Sim> it = SIMS.values().iterator(); it.hasNext(); ) if (now - it.next().touched > 10000) it.remove();
        }
    }

    public static void step(Sim s) {
        long now = System.nanoTime();
        if (s.last == 0) s.last = now;
        int steps = (int) Math.min(8, (now - s.last) / (long) (DT * 1e9));
        if (steps <= 0) return;
        s.last += (long) (steps * DT * 1e9);
        if (now - s.last > 2e8) s.last = now;
        float wind = Math.max(0, Math.min(200, O.n("cape-physics", "Fuerza del Viento", 100))) / 100f;
        boolean flutter = O.b("cape-physics", "Ondeo al Correr");
        boolean soft = O.s("cape-physics", "Estilo").startsWith("Curva");
        float speed = s.fwd * 20 * 16;
        float fall = s.vy * 20 * 16;
        float tilt = .5f * s.sneak, gu = (float) Math.sin(tilt) * 40f, gv = (float) Math.cos(tilt) * 40f;
        float push = (Math.max(0, .42f * speed + .002f * speed * Math.abs(speed)) + Math.max(0, -fall) * .12f) * wind;
        float lift = Math.max(-34f, Math.min(20f, .45f * fall * wind));
        float move = Math.min(1f, Math.abs(speed) / 60f);
        for (int k = 0; k < steps; k++) {
            s.time += DT;
            for (int i = 1; i <= N; i++) {
                float au = gu + push * i / N, av = gv + lift;
                if (flutter && !soft) au += 7f * move * wind * (float) Math.sin(s.time * 9f + i * .45f) * i / N;
                float nu = s.u[i] + (s.u[i] - s.pu[i]) * .965f + au * DT * DT;
                float nv = s.v[i] + (s.v[i] - s.pv[i]) * .965f + av * DT * DT;
                s.pu[i] = s.u[i];
                s.pv[i] = s.v[i];
                s.u[i] = nu;
                s.v[i] = nv;
            }
            for (int it = 0; it < 6; it++) {
                s.u[0] = .5f;
                s.v[0] = 0;
                for (int i = 0; i < N; i++) {
                    float du = s.u[i + 1] - s.u[i], dv = s.v[i + 1] - s.v[i];
                    float d = (float) Math.sqrt(du * du + dv * dv);
                    if (d < 1e-5f) continue;
                    float c = (d - 1f) / d;
                    if (i == 0) {
                        s.u[1] -= du * c;
                        s.v[1] -= dv * c;
                    } else {
                        s.u[i] += du * c * .5f;
                        s.v[i] += dv * c * .5f;
                        s.u[i + 1] -= du * c * .5f;
                        s.v[i + 1] -= dv * c * .5f;
                    }
                }
                for (int i = 1; i <= N; i++) if (s.u[i] < .5f) s.u[i] = .5f;
            }
            if (soft) for (int i = 2; i < N; i++) {
                s.u[i] += ((s.u[i - 1] + s.u[i + 1]) * .5f - s.u[i]) * .3f;
                s.v[i] += ((s.v[i - 1] + s.v[i + 1]) * .5f - s.v[i]) * .3f;
            }
        }
    }
}
