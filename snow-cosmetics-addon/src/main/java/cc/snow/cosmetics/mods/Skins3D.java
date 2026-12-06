package cc.snow.cosmetics.mods;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public final class Skins3D {
    private Skins3D() {
    }

    public static final class Mesh {
        public final float[][] v = new float[6][];
    }

    private static final Mesh NONE = new Mesh();
    private record Key(Identifier tex, boolean slim, int level) {
    }

    private static final Map<Key, Mesh> CACHE = new java.util.LinkedHashMap<>(256, .75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, Mesh> e) {
            return size() > 160;
        }
    };
    private static long lastBuild;
    private static final int[][] UV = {{32, 0}, {16, 32}, {40, 32}, {48, 48}, {0, 32}, {0, 48}};

    public static Mesh get(AbstractClientPlayerEntity p) {
        if (!O.on("3d-skins") || p.isInvisible()) return null;
        MinecraftClient c = MinecraftClient.getInstance();
        if (!cc.snow.cosmetics.Perf.near(p, Math.max(4, cc.snow.cosmetics.Perf.skins3d))) return null;
        SkinTextures st = p.getSkinTextures();
        boolean slim = st.model() == SkinTextures.Model.SLIM;
        int level = Math.max(1, Math.min(4, O.n("3d-skins", "Grosor de Capa", 2)));
        Key key = new Key(st.texture(), slim, level);
        Mesh m = CACHE.get(key);
        if (m == null) {
            long now = System.currentTimeMillis();
            if (now - lastBuild < 50) return null;
            lastBuild = now;
            m = build(st.texture(), slim, level * 0.5f);
            CACHE.put(key, m);
        }
        return m == NONE ? null : m;
    }

    public static boolean draws(AbstractClientPlayerEntity p, int part) {
        return switch (part) {
            case 0 -> O.b("3d-skins", "Renderizar Capas en Gorros") && p.isPartVisible(PlayerModelPart.HAT) && p.getEquippedStack(EquipmentSlot.HEAD).isEmpty();
            case 1 -> p.isPartVisible(PlayerModelPart.JACKET) && p.getEquippedStack(EquipmentSlot.CHEST).isEmpty();
            case 2 -> p.isPartVisible(PlayerModelPart.RIGHT_SLEEVE) && p.getEquippedStack(EquipmentSlot.CHEST).isEmpty();
            case 3 -> p.isPartVisible(PlayerModelPart.LEFT_SLEEVE) && p.getEquippedStack(EquipmentSlot.CHEST).isEmpty();
            case 4 -> p.isPartVisible(PlayerModelPart.RIGHT_PANTS_LEG) && p.getEquippedStack(EquipmentSlot.LEGS).isEmpty();
            default -> p.isPartVisible(PlayerModelPart.LEFT_PANTS_LEG) && p.getEquippedStack(EquipmentSlot.LEGS).isEmpty();
        };
    }

    public static void hideVanilla(PlayerEntityModel<?> m, AbstractClientPlayerEntity p) {
        Mesh mesh = get(p);
        if (mesh == null) return;
        if (draws(p, 0) && mesh.v[0].length > 0) m.hat.visible = false;
        if (draws(p, 1) && mesh.v[1].length > 0) m.jacket.visible = false;
        if (draws(p, 2) && mesh.v[2].length > 0) m.rightSleeve.visible = false;
        if (draws(p, 3) && mesh.v[3].length > 0) m.leftSleeve.visible = false;
        if (draws(p, 4) && mesh.v[4].length > 0) m.rightPants.visible = false;
        if (draws(p, 5) && mesh.v[5].length > 0) m.leftPants.visible = false;
    }

    private static Mesh build(Identifier tex, boolean slim, float depth) {
        ByteBuffer px = null;
        try {
            AbstractTexture t = MinecraftClient.getInstance().getTextureManager().getTexture(tex);
            if (t == null) return NONE;
            GlStateManager._bindTexture(t.getGlId());
            int w = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
            int h = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
            if (w < 64 || w != h || w > 2048 || (w & 63) != 0) return NONE;
            px = MemoryUtil.memAlloc(w * h * 4);
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, px);
            Mesh m = new Mesh();
            for (int part = 0; part < 6; part++) m.v[part] = box(px, w, part, slim, depth);
            return m;
        } catch (Throwable e) {
            return NONE;
        } finally {
            if (px != null) MemoryUtil.memFree(px);
        }
    }

    private static final class Buf {
        float[] a = new float[4096];
        int n;

        void add(float... f) {
            if (n + f.length > a.length) a = Arrays.copyOf(a, Math.max(a.length * 2, n + f.length));
            System.arraycopy(f, 0, a, n, f.length);
            n += f.length;
        }

        float[] done() {
            return Arrays.copyOf(a, n);
        }
    }

    private static float[] box(ByteBuffer px, int tw, int part, boolean slim, float depth) {
        float ox, oy, oz;
        int w, h, d = 4;
        switch (part) {
            case 0 -> { ox = -4; oy = -8; oz = -4; w = 8; h = 8; d = 8; }
            case 1 -> { ox = -4; oy = 0; oz = -2; w = 8; h = 12; }
            case 2 -> { ox = slim ? -2 : -3; oy = -2; oz = -2; w = slim ? 3 : 4; h = 12; }
            case 3 -> { ox = -1; oy = -2; oz = -2; w = slim ? 3 : 4; h = 12; }
            default -> { ox = -2; oy = 0; oz = -2; w = 4; h = 12; }
        }
        int u0 = UV[part][0], v0 = UV[part][1];
        Buf out = new Buf();
        face(out, px, tw, u0 + d, v0 + d, w, h, ox, oy, oz, 1, 0, 0, 0, 1, 0, 0, 0, -1, depth);
        face(out, px, tw, u0 + d + w + d, v0 + d, w, h, ox + w, oy, oz + d, -1, 0, 0, 0, 1, 0, 0, 0, 1, depth);
        face(out, px, tw, u0, v0 + d, d, h, ox, oy, oz + d, 0, 0, -1, 0, 1, 0, -1, 0, 0, depth);
        face(out, px, tw, u0 + d + w, v0 + d, d, h, ox + w, oy, oz, 0, 0, 1, 0, 1, 0, 1, 0, 0, depth);
        face(out, px, tw, u0 + d, v0, w, d, ox, oy, oz + d, 1, 0, 0, 0, 0, -1, 0, -1, 0, depth);
        face(out, px, tw, u0 + d + w, v0, w, d, ox, oy + h, oz, 1, 0, 0, 0, 0, 1, 0, 1, 0, depth);
        return out.done();
    }

    private static boolean solid(ByteBuffer px, int tw, int x, int y) {
        int sc = tw / 64;
        int X = x * sc + sc / 2, Y = y * sc + sc / 2;
        return (px.get((Y * tw + X) * 4 + 3) & 0xFF) >= 8;
    }

    private static void face(Buf out, ByteBuffer px, int tw, int tu, int tv, int nu, int nv, float x0, float y0, float z0,
                             float ax, float ay, float az, float bx, float by, float bz, float nx, float ny, float nz, float depth) {
        boolean[][] s = new boolean[nu][nv];
        for (int i = 0; i < nu; i++) for (int j = 0; j < nv; j++) s[i][j] = solid(px, tw, tu + i, tv + j);
        for (int i = 0; i < nu; i++)
            for (int j = 0; j < nv; j++) {
                if (!s[i][j]) continue;
                float u = (tu + i + 0.5f) / 64f, v = (tv + j + 0.5f) / 64f;
                float[][] base = new float[4][3], top = new float[4][3];
                int[][] c = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
                for (int k = 0; k < 4; k++) {
                    float fi = i + c[k][0], fj = j + c[k][1];
                    base[k][0] = x0 + ax * fi + bx * fj;
                    base[k][1] = y0 + ay * fi + by * fj;
                    base[k][2] = z0 + az * fi + bz * fj;
                    top[k][0] = base[k][0] + nx * depth;
                    top[k][1] = base[k][1] + ny * depth;
                    top[k][2] = base[k][2] + nz * depth;
                }
                quad(out, top[0], top[1], top[2], top[3], nx, ny, nz, u, v);
                if (i == 0 || !s[i - 1][j]) quad(out, base[0], top[0], top[3], base[3], -ax, -ay, -az, u, v);
                if (i == nu - 1 || !s[i + 1][j]) quad(out, base[1], base[2], top[2], top[1], ax, ay, az, u, v);
                if (j == 0 || !s[i][j - 1]) quad(out, base[0], base[1], top[1], top[0], -bx, -by, -bz, u, v);
                if (j == nv - 1 || !s[i][j + 1]) quad(out, base[3], top[3], top[2], base[2], bx, by, bz, u, v);
            }
    }

    private static void quad(Buf out, float[] p0, float[] p1, float[] p2, float[] p3, float nx, float ny, float nz, float u, float v) {
        for (float[] p : new float[][]{p0, p1, p2, p3}) out.add(p[0], p[1], p[2], nx, ny, nz, u, v);
    }
}
