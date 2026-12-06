package cc.snow.cosmetics.emote;

import cc.snow.cosmetics.Remote;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.option.Perspective;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class Emotes {
    private record Active(String id, long start, double x, double y, double z) {
    }

    private static final Set<String> LOOP = Set.of("dance", "floss", "sit", "sleep");
    private static final Map<String, Active> ACTIVE = new ConcurrentHashMap<>();
    private static Perspective before;

    private Emotes() {
    }

    static float dur(String id) {
        return switch (id) {
            case "dab" -> 1.8f;
            case "spin" -> 2.2f;
            case "salute", "point" -> 2.5f;
            case "bow" -> 2.6f;
            case "facepalm" -> 2.8f;
            default -> 3f;
        };
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    public static void play(String id) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || id == null) return;
        ACTIVE.put(key(mc.player.getName().getString()), new Active(id, System.currentTimeMillis(), mc.player.getX(), mc.player.getY(), mc.player.getZ()));
        if (mc.options.getPerspective() == Perspective.FIRST_PERSON) {
            before = Perspective.FIRST_PERSON;
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        }
        Remote.pushEmote(id);
    }

    public static void stopLocal() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        if (ACTIVE.remove(key(mc.player.getName().getString())) != null) Remote.pushEmote(null);
        if (before != null) {
            mc.options.setPerspective(before);
            before = null;
        }
    }

    public static void remote(String name, String id, long startMs) {
        String k = key(name);
        Active a = ACTIVE.get(k);
        if (id == null) {
            if (a != null) ACTIVE.remove(k);
            return;
        }
        if (a != null && a.id().equals(id) && Math.abs(a.start() - startMs) < 1500) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        double x = 0, y = 0, z = 0;
        if (mc.world != null) for (AbstractClientPlayerEntity p : mc.world.getPlayers())
            if (p.getName().getString().equalsIgnoreCase(name)) {
                x = p.getX();
                y = p.getY();
                z = p.getZ();
            }
        ACTIVE.put(k, new Active(id, startMs, x, y, z));
    }

    public static boolean anyRemote() {
        MinecraftClient mc = MinecraftClient.getInstance();
        String me = mc.player == null ? "" : key(mc.player.getName().getString());
        for (String k : ACTIVE.keySet()) if (!k.equals(me)) return true;
        return false;
    }

    public static void tick(MinecraftClient mc) {
        if (mc.world == null) {
            ACTIVE.clear();
            before = null;
            return;
        }
        long now = System.currentTimeMillis();
        String me = mc.player == null ? "" : key(mc.player.getName().getString());
        for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
            String k = key(p.getName().getString());
            Active a = ACTIVE.get(k);
            if (a == null) continue;
            boolean ended = !LOOP.contains(a.id()) && now - a.start() > dur(a.id()) * 1000;
            double dx = p.getX() - a.x(), dz = p.getZ() - a.z(), dy = p.getY() - a.y();
            boolean moved = a.x() != 0 && (dx * dx + dz * dz > .04 || Math.abs(dy) > .45);
            if (k.equals(me) && (p.handSwinging || p.hurtTime > 0)) moved = true;
            if (ended || moved) {
                if (k.equals(me)) stopLocal();
                else ACTIVE.remove(k);
            }
        }
        if (mc.player != null && !ACTIVE.containsKey(me) && before != null) {
            mc.options.setPerspective(before);
            before = null;
        }
        Remote.pollEmotes(mc);
    }

    public static boolean active(String name) {
        return name != null && ACTIVE.containsKey(key(name));
    }

    private static final float N = Float.NaN;

    public static boolean apply(String name, ModelPart head, ModelPart body, ModelPart rArm, ModelPart lArm, ModelPart rLeg, ModelPart lLeg) {
        head.pivotX = 0;
        head.pivotZ = 0;
        body.pivotX = 0;
        body.pivotZ = 0;
        rLeg.pivotX = -1.9f;
        lLeg.pivotX = 1.9f;
        if (name == null || ACTIVE.isEmpty()) return false;
        Active a = ACTIVE.get(cc.snow.cosmetics.Remote.lower(name));
        if (a == null) return false;
        float t = (System.currentTimeMillis() - a.start()) / 1000f;
        float w = Math.min(1f, t / .18f);
        if (!LOOP.contains(a.id())) w = Math.min(w, Math.max(0f, (dur(a.id()) - t) / .22f));
        if (w <= 0) return false;
        float[] p = pose(a.id(), t);
        ModelPart[] parts = {head, body, rArm, lArm, rLeg, lLeg};
        for (int i = 0; i < 6; i++) {
            ModelPart m = parts[i];
            if (!Float.isNaN(p[i * 3])) m.pitch += (p[i * 3] - m.pitch) * w;
            if (!Float.isNaN(p[i * 3 + 1])) m.yaw += (p[i * 3 + 1] - m.yaw) * w;
            if (!Float.isNaN(p[i * 3 + 2])) m.roll += (p[i * 3 + 2] - m.roll) * w;
        }
        float bend = p[20] * w;
        if (bend != 0) {
            for (ModelPart m : new ModelPart[]{head, body, rArm, lArm}) {
                float len = 12f - m.pivotY;
                m.pivotZ -= len * (float) Math.sin(bend);
                m.pivotY += len * (1f - (float) Math.cos(bend));
                m.pitch += bend;
            }
        }
        float drop = p[18] * w;
        if (drop != 0) for (ModelPart m : parts) m.pivotY += drop;
        float spin = p[19] * w;
        if (spin != 0) {
            float c = (float) Math.cos(spin), s = (float) Math.sin(spin);
            for (ModelPart m : parts) {
                float x = m.pivotX, z = m.pivotZ;
                m.pivotX = x * c + z * s;
                m.pivotZ = -x * s + z * c;
                m.yaw += spin;
            }
        }
        return true;
    }

    private static float[] pose(String id, float t) {
        float[] p = new float[21];
        java.util.Arrays.fill(p, 0, 18, N);
        float sin = (float) Math.sin(t * 6.5f);
        switch (id) {
            case "wave" -> arm(p, 2, -2.75f, 0, .25f + .4f * s(t * 9));
            case "salute" -> {
                arm(p, 2, -2.25f, -.55f, 0);
                arm(p, 0, -.1f, N, N);
            }
            case "bow" -> {
                p[20] = .75f * ease(Math.min(1f, t / .6f));
                arm(p, 2, -.6f, -.5f, N);
                arm(p, 3, .3f, N, N);
            }
            case "clap" -> {
                float k = .35f + .3f * Math.abs(s(t * 7));
                arm(p, 2, -1.35f, -k, 0);
                arm(p, 3, -1.35f, k, 0);
            }
            case "dance" -> {
                arm(p, 2, -1.4f + 1.2f * sin, N, .3f);
                arm(p, 3, -1.4f - 1.2f * sin, N, -.3f);
                arm(p, 1, N, .35f * s(t * 3.25f), N);
                arm(p, 0, N, N, .15f * s(t * 3.25f));
                arm(p, 4, .45f * sin, N, N);
                arm(p, 5, -.45f * sin, N, N);
                p[18] = -1.2f * Math.abs(sin);
            }
            case "floss" -> {
                float k = s(t * 8), c = (float) Math.cos(t * 8);
                arm(p, 2, .5f * c, N, -.6f * k);
                arm(p, 3, -.5f * c, N, -.6f * k);
                arm(p, 1, N, N, .12f * k);
                arm(p, 4, N, N, .1f * k);
                arm(p, 5, N, N, .1f * k);
            }
            case "dab" -> {
                arm(p, 0, .55f, .45f, N);
                arm(p, 2, -2.3f, N, .95f);
                arm(p, 3, -1.7f, .95f, N);
            }
            case "spin" -> p[19] = ease(Math.min(1f, t / 2f)) * (float) Math.PI * 4;
            case "flex" -> {
                float k = .08f * s(t * 10);
                arm(p, 2, -.3f, N, 1.6f + k);
                arm(p, 3, -.3f, N, -1.6f - k);
                arm(p, 0, -.15f, N, N);
            }
            case "cheer" -> {
                float j = Math.abs(s(t * 5));
                arm(p, 2, -2.9f, N, .35f + .15f * j);
                arm(p, 3, -2.9f, N, -.35f - .15f * j);
                p[18] = -2.2f * j;
            }
            case "sit", "sleep" -> {
                p[18] = 10f;
                arm(p, 4, -1.45f, .12f, N);
                arm(p, 5, -1.45f, -.12f, N);
                if (id.equals("sit")) {
                    arm(p, 2, -.5f, N, -.1f);
                    arm(p, 3, -.5f, N, .1f);
                } else {
                    arm(p, 2, -.9f, -.5f, N);
                    arm(p, 3, -.9f, .5f, N);
                    arm(p, 0, .6f, N, N);
                    arm(p, 1, .05f * s(t * 1.6f), N, N);
                }
            }
            case "point" -> arm(p, 2, -1.6f, -.1f, 0);
            case "facepalm" -> {
                arm(p, 2, -2.2f, -.6f, 0);
                arm(p, 0, .35f, .15f * s(t * 3), N);
            }
            case "love" -> {
                arm(p, 2, -2.7f, N, -.55f);
                arm(p, 3, -2.7f, N, .55f);
                arm(p, 1, N, N, .06f * s(t * 4));
            }
            case "rage" -> {
                float k = .18f * s(t * 28);
                arm(p, 2, -2.8f + k, N, .3f);
                arm(p, 3, -2.8f - k, N, -.3f);
                arm(p, 0, -.35f, N, N);
                arm(p, 1, N, N, .05f * s(t * 22));
            }
            default -> {
            }
        }
        return p;
    }

    private static void arm(float[] p, int part, float pitch, float yaw, float roll) {
        p[part * 3] = pitch;
        p[part * 3 + 1] = yaw;
        p[part * 3 + 2] = roll;
    }

    private static float s(float x) {
        return (float) Math.sin(x);
    }

    private static float ease(float x) {
        return x * x * (3 - 2 * x);
    }
}
