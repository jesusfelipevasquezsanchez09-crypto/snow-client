package cc.snow.cosmetics;

import cc.snow.cosmetics.model.Mesh;
import cc.snow.cosmetics.model.PetModel;
import cc.snow.cosmetics.model.Shade;
import cc.snow.cosmetics.model.WingsModel;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

final class Draw {
    private Draw() {
    }

    private static final float[] COL = new float[4];
    private static final float[] TMP = new float[16];
    private static final PetModel.Frame FRAME = new PetModel.Frame();
    private static float[] wingMats = new float[0];

    private static int glow(int light, float g) {
        if (g <= 0.01f) return light;
        int b = (light >> 4) & 15, s = (light >> 20) & 15;
        b += Math.round((15 - b) * g);
        s += Math.round((15 - s) * g);
        return (b << 4) | (s << 20);
    }

    private static final java.util.Map<String, Identifier> TEX = new java.util.HashMap<>();
    private static float tu = .5f, tv = .5f;
    private static final float WHITE_UV = 1.5f / 512f;

    static Identifier tex(WingsModel w, Identifier white) {
        return w.tex == null ? white : TEX.computeIfAbsent(w.tex, p -> Identifier.of("snow_cosmetics", p));
    }

    private static void lit(float k, float[] out) {
        out[0] = out[1] = out[2] = Math.min(1f, k);
        out[3] = 0;
    }

    private static float nl(float nx, float ny, float nz) {
        float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        return l < 1e-6f ? 0 : Math.abs((nx * .35f + ny * .78f + nz * .52f) / (l * 1.0059f));
    }

    private abstract static class Baked {
        final int frames;
        final float period;
        final float[][] pos, uv;
        final int[][] col;
        final byte[][] glow;
        final int[] sig;
        final float[][] nrm;
        boolean cull;

        Baked(int frames, float period) {
            this.frames = Math.max(1, frames);
            this.period = period;
            pos = new float[this.frames][];
            uv = new float[this.frames][];
            col = new int[this.frames][];
            glow = new byte[this.frames][];
            sig = new int[this.frames];
            nrm = new float[this.frames][];
        }

        Baked cull(boolean on) {
            cull = on;
            return this;
        }

        abstract void bake(int f);

        final void ready(int f) {
            if (pos[f] != null) return;
            bn = 0;
            bake(f);
            pos[f] = java.util.Arrays.copyOf(BP, bn * 3);
            uv[f] = java.util.Arrays.copyOf(BUV, bn * 2);
            col[f] = java.util.Arrays.copyOf(BC, bn);
            glow[f] = java.util.Arrays.copyOf(BG, bn);
            nrm[f] = java.util.Arrays.copyOf(BN, bn * 3);
        }
    }

    private static float[] BP = new float[3 << 12], BUV = new float[2 << 12];
    private static int[] BC = new int[1 << 12];
    private static byte[] BG = new byte[1 << 12];
    private static float[] BN = new float[3 << 12];
    private static int bn;
    private static float snx, sny, snz;

    private static final boolean IRIS = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("iris");

    private static void store(float x, float y, float z) {
        if (bn == BC.length) {
            int n = bn * 2;
            BP = java.util.Arrays.copyOf(BP, n * 3);
            BUV = java.util.Arrays.copyOf(BUV, n * 2);
            BC = java.util.Arrays.copyOf(BC, n);
            BG = java.util.Arrays.copyOf(BG, n);
            BN = java.util.Arrays.copyOf(BN, n * 3);
        }
        BP[bn * 3] = x;
        BP[bn * 3 + 1] = y;
        BP[bn * 3 + 2] = z;
        BN[bn * 3] = snx;
        BN[bn * 3 + 1] = sny;
        BN[bn * 3 + 2] = snz;
        BUV[bn * 2] = tu;
        BUV[bn * 2 + 1] = tv;
        BC[bn] = 0xFF000000 | (int) (COL[0] * 255f) << 16 | (int) (COL[1] * 255f) << 8 | (int) (COL[2] * 255f);
        BG[bn] = (byte) Math.round(Math.max(0f, Math.min(1f, COL[3])) * 255f);
        bn++;
    }

    private static final String CULL = System.getProperty("snow.cull");

    private static void drawBaked(VertexConsumer vc, MatrixStack.Entry e, Baked b, float time, int light) {
        float f = (((time % b.period) + b.period) % b.period) / b.period * b.frames;
        int a = ((int) f) % b.frames, c = (a + 1) % b.frames;
        float k = f - (int) f;
        begin(e);
        if (k > 0 && farView()) {
            if (k >= .5f) a = c;
            k = 0;
        }
        b.ready(a);
        b.ready(c);
        float[] pa = b.pos[a], pc = b.pos[c], uv = b.uv[a];
        int[] col = b.col[a];
        byte[] gl = b.glow[a];
        if (pc.length != pa.length || b.sig[c] != b.sig[a]) k = 0;
        if (k == 0) pc = pa;
        boolean cull = b.cull && Perf.world && !IRIS && (col.length & 3) == 0 && !"off".equals(CULL);
        float[] nr = b.nrm[a];
        int lastG = 0, lastL = light;
        boolean bulk = bulkBegin(vc, col.length);
        for (int i = 0, n = col.length; i < n; i++) {
            int j = i * 3, g = gl[i] & 255;
            float x = pa[j], y = pa[j + 1], z = pa[j + 2];
            if (pc != pa) {
                x += (pc[j] - x) * k;
                y += (pc[j + 1] - y) * k;
                z += (pc[j + 2] - z) * k;
            }
            if (cull && (i & 3) == 0 && back(x, y, z, nr[j], nr[j + 1], nr[j + 2])) {
                i += 3;
                continue;
            }
            if (g != lastG) {
                lastG = g;
                lastL = g == 0 ? light : glow(light, g / 255f);
            }
            if (bulk) put(x, y, z, col[i], uv[i * 2], uv[i * 2 + 1], lastL);
            else emit(vc, e, x, y, z, col[i], uv[i * 2], uv[i * 2 + 1], lastL);
        }
        if (bulk) bulkEnd();
    }

    // rápido{
    private static float m00, m01, m02, m10, m11, m12, m20, m21, m22, m30, m31, m32, NX, NY, NZ, CX, CY, CZ;
    private static final float FAR_SQ = 20f * 20f;

    private static void begin(MatrixStack.Entry e) {
        Matrix4f pm = e.getPositionMatrix();
        m00 = pm.m00(); m01 = pm.m01(); m02 = pm.m02();
        m10 = pm.m10(); m11 = pm.m11(); m12 = pm.m12();
        m20 = pm.m20(); m21 = pm.m21(); m22 = pm.m22();
        m30 = pm.m30(); m31 = pm.m31(); m32 = pm.m32();
        org.joml.Matrix3f nm = e.getNormalMatrix();
        float nx = nm.m10(), ny = nm.m11(), nz = nm.m12(), l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (l < 1e-6f) l = 1f;
        NX = nx / l;
        NY = ny / l;
        NZ = nz / l;
        float d = m00 * (m11 * m22 - m21 * m12) - m10 * (m01 * m22 - m21 * m02) + m20 * (m01 * m12 - m11 * m02);
        if (Math.abs(d) < 1e-12f) {
            CX = CY = CZ = Float.NaN;
            return;
        }
        float i = 1f / d;
        CX = -((m11 * m22 - m21 * m12) * m30 + (m20 * m12 - m10 * m22) * m31 + (m10 * m21 - m20 * m11) * m32) * i;
        CY = -((m21 * m02 - m01 * m22) * m30 + (m00 * m22 - m20 * m02) * m31 + (m20 * m01 - m00 * m21) * m32) * i;
        CZ = -((m01 * m12 - m11 * m02) * m30 + (m10 * m02 - m00 * m12) * m31 + (m00 * m11 - m10 * m01) * m32) * i;
    }

    private static boolean farView() {
        return m30 * m30 + m31 * m31 + m32 * m32 > FAR_SQ;
    }

    private static void emit(VertexConsumer vc, MatrixStack.Entry e, float x, float y, float z, int c, float u, float v, int light) {
        vc.vertex(m00 * x + m10 * y + m20 * z + m30, m01 * x + m11 * y + m21 * z + m31, m02 * x + m12 * y + m22 * z + m32,
                c, u, v, OverlayTexture.DEFAULT_UV, light, NX, NY, NZ);
    }

    private static final java.lang.invoke.MethodHandle TRY_OF, PUSH;
    private static final Object FORMAT = net.minecraft.client.render.VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL;
    private static final int STRIDE = 36;
    private static boolean bulkOn;

    static {
        java.lang.invoke.MethodHandle t = null, p = null;
        if (!IRIS && !"off".equals(System.getProperty("snow.bulk")) && java.nio.ByteOrder.nativeOrder() == java.nio.ByteOrder.LITTLE_ENDIAN) {
            try {
                Class<?> w = Class.forName("net.caffeinemc.mods.sodium.api.vertex.buffer.VertexBufferWriter");
                java.lang.invoke.MethodHandles.Lookup l = java.lang.invoke.MethodHandles.publicLookup();
                java.lang.reflect.Method push = null;
                for (java.lang.reflect.Method m : w.getMethods()) {
                    Class<?>[] a = m.getParameterTypes();
                    if (m.getName().equals("push") && a.length == 4 && a[1] == long.class && a[2] == int.class && a[3].isInstance(FORMAT)) push = m;
                }
                if (push != null) {
                    t = l.findStatic(w, "tryOf", java.lang.invoke.MethodType.methodType(w, VertexConsumer.class))
                            .asType(java.lang.invoke.MethodType.methodType(Object.class, VertexConsumer.class));
                    p = l.unreflect(push).asType(java.lang.invoke.MethodType.methodType(void.class, Object.class,
                            org.lwjgl.system.MemoryStack.class, long.class, int.class, Object.class));
                }
            } catch (Throwable ignored) {
                t = p = null;
            }
        }
        TRY_OF = t;
        PUSH = p;
        bulkOn = p != null;
    }

    private static Object writer;
    private static long scratch, wp;
    private static int scratchCap, wn, NRM;

    private static boolean bulkBegin(VertexConsumer vc, int max) {
        if (!bulkOn) return false;
        try {
            writer = TRY_OF.invokeExact(vc);
        } catch (Throwable t) {
            bulkOn = false;
            return false;
        }
        if (writer == null) return false;
        if (scratchCap < max) {
            scratch = scratch == 0 ? org.lwjgl.system.MemoryUtil.nmemAlloc((long) max * STRIDE) : org.lwjgl.system.MemoryUtil.nmemRealloc(scratch, (long) max * STRIDE);
            if (scratch == 0) {
                scratchCap = 0;
                bulkOn = false;
                return false;
            }
            scratchCap = max;
        }
        wp = scratch;
        wn = 0;
        NRM = ((int) (Math.max(-1f, Math.min(1f, NX)) * 127) & 255) | ((int) (Math.max(-1f, Math.min(1f, NY)) * 127) & 255) << 8
                | ((int) (Math.max(-1f, Math.min(1f, NZ)) * 127) & 255) << 16;
        return true;
    }

    private static void put(float x, float y, float z, int c, float u, float v, int light) {
        long p = wp;
        org.lwjgl.system.MemoryUtil.memPutFloat(p, m00 * x + m10 * y + m20 * z + m30);
        org.lwjgl.system.MemoryUtil.memPutFloat(p + 4, m01 * x + m11 * y + m21 * z + m31);
        org.lwjgl.system.MemoryUtil.memPutFloat(p + 8, m02 * x + m12 * y + m22 * z + m32);
        org.lwjgl.system.MemoryUtil.memPutInt(p + 12, (c & 0xFF00FF00) | (c >> 16 & 0xFF) | (c & 0xFF) << 16);
        org.lwjgl.system.MemoryUtil.memPutFloat(p + 16, u);
        org.lwjgl.system.MemoryUtil.memPutFloat(p + 20, v);
        org.lwjgl.system.MemoryUtil.memPutInt(p + 24, OverlayTexture.DEFAULT_UV);
        org.lwjgl.system.MemoryUtil.memPutInt(p + 28, light);
        org.lwjgl.system.MemoryUtil.memPutInt(p + 32, NRM);
        wp = p + STRIDE;
        wn++;
    }

    private static void bulkEnd() {
        Object w = writer;
        writer = null;
        if (wn == 0) return;
        try (org.lwjgl.system.MemoryStack st = org.lwjgl.system.MemoryStack.stackPush()) {
            PUSH.invokeExact(w, st, scratch, wn, FORMAT);
        } catch (Throwable t) {
            bulkOn = false;
            SnowCosmetics.LOG.warn("Snow: escritura en bloque desactivada: {}", t.toString());
        }
    }

    private static boolean back(float x, float y, float z, float nx, float ny, float nz) {
        return (x - CX) * nx + (y - CY) * ny + (z - CZ) * nz > 0f;
    }
    // rápido}

    private static final java.util.Map<Object, Baked> BAKED = new java.util.IdentityHashMap<>();
    private static final java.util.Map<PetModel, java.util.Map<String, Baked>> PET_BAKED = new java.util.IdentityHashMap<>();

    static void wings(VertexConsumer vc, MatrixStack.Entry e, WingsModel w, float time, int light) {
        Baked b = BAKED.get(w);
        if (b == null) BAKED.put(w, b = new Baked(w.frames(), w.period) {
            void bake(int f) {
                bakeWings(w, (f + 1e-3f) / frames * period);
            }
        }.cull(w.style == 3 || w.style == 4 || w.style == 6));
        drawBaked(vc, e, b, time, light);
    }

    static void single(VertexConsumer vc, MatrixStack.Entry e, WingsModel w, float time, int light) {
        Baked b = BAKED.get(w);
        if (b == null) BAKED.put(w, b = new Baked(w.frames(), w.period) {
            void bake(int f) {
                bakeSingle(w, (f + 1e-3f) / frames * period);
            }
        });
        drawBaked(vc, e, b, time, light);
    }

    private static void bakeWings(WingsModel w, float time) {
        tu = tv = .5f;
        int n = w.parts.length * 16;
        if (wingMats.length < n) wingMats = new float[n];
        float[] M = wingMats;
        w.sample(time, M);
        for (int side = 0; side < 2; side++) {
            float sx = side == 0 ? 1f : -1f;
            for (int i = 0; i < w.parts.length; i++) {
                WingsModel.Part p = w.parts[i];
                Mesh m = p.mesh;
                int o = i * 16;
                for (int q = 0; q < m.verts; q++) {
                    int k = q * 8;
                    float x = m.v[k], y = m.v[k + 1], z = m.v[k + 2], nx = m.v[k + 3], ny = m.v[k + 4], nz = m.v[k + 5];
                    float px = (M[o] * x + M[o + 4] * y + M[o + 8] * z + M[o + 12]) * sx;
                    float py = M[o + 1] * x + M[o + 5] * y + M[o + 9] * z + M[o + 13];
                    float pz = M[o + 2] * x + M[o + 6] * y + M[o + 10] * z + M[o + 14];
                    if (w.style >= 3 && side == 1) pz -= .06f;
                    float ax = (M[o] * nx + M[o + 4] * ny + M[o + 8] * nz) * sx;
                    float ay = M[o + 1] * nx + M[o + 5] * ny + M[o + 9] * nz;
                    float az = M[o + 2] * nx + M[o + 6] * ny + M[o + 10] * nz;
                    if (w.style == 6) {
                        tu = (x + 5f) / 19f;
                        tv = (.8f - y) / 13f;
                        lit(((int) (m.v[k + 6] * 8) == 1 ? 1f + .45f * nl(ax, ay, az) : .7f + .3f * nl(ax, ay, az)) * .78f, COL);
                    } else if (w.style == 4) Shade.snowWings(m.v[k + 6], ax, ay, az, COL);
                    else if (w.style == 3) Shade.black(m.v[k + 6], ax, ay, az, COL);
                    else if (w.style == 2) Shade.angel(m.v[k + 6], ax, ay, az, COL);
                    else if (w.style == 1) Shade.dragon(m.v[k + 6], m.v[k + 7], ax, ay, az, p.bone, time, p.glowPhase, COL);
                    else Shade.wing(m.v[k + 6], m.v[k + 7], ax, ay, az, p.bone, time, p.glowPhase, COL);
                    snx = ax;
                    sny = ay;
                    snz = az;
                    store(px, py, pz);
                }
            }
        }
    }

    private static void bakeSingle(WingsModel w, float time) {
        tu = tv = .5f;
        int n = w.parts.length * 16;
        if (wingMats.length < n) wingMats = new float[n];
        float[] M = wingMats;
        w.sample(time, M);
        for (int i = 0; i < w.parts.length; i++) {
            Mesh m = w.parts[i].mesh;
            int o = i * 16;
            for (int q = 0; q < m.verts; q++) {
                int k = q * 8;
                float x = m.v[k], y = m.v[k + 1], z = m.v[k + 2], nx = m.v[k + 3], ny = m.v[k + 4], nz = m.v[k + 5];
                float px = M[o] * x + M[o + 4] * y + M[o + 8] * z + M[o + 12];
                float py = M[o + 1] * x + M[o + 5] * y + M[o + 9] * z + M[o + 13];
                float pz = M[o + 2] * x + M[o + 6] * y + M[o + 10] * z + M[o + 14];
                float ax = M[o] * nx + M[o + 4] * ny + M[o + 8] * nz;
                float ay = M[o + 1] * nx + M[o + 5] * ny + M[o + 9] * nz;
                float az = M[o + 2] * nx + M[o + 6] * ny + M[o + 10] * nz;
                float dec = m.v[k + 7];
                if (dec > .5f) {
                    int c = (int) (dec - 1f);
                    float l = .85f + .3f * nl(ax, ay, az);
                    COL[0] = Math.min(1f, (c >> 16 & 255) / 255f * l);
                    COL[1] = Math.min(1f, (c >> 8 & 255) / 255f * l);
                    COL[2] = Math.min(1f, (c & 255) / 255f * l);
                    COL[3] = 0;
                    tu = tv = WHITE_UV;
                } else if (w.style == 7) {
                    tu = (x + z) / 20f + .5f;
                    tv = (y + 6f) / 12.5f;
                    lit(((int) (m.v[k + 6] * 8) == 1 ? .7f + .3f * nl(ax, ay, az) : 1f + .45f * nl(ax, ay, az)) * .78f, COL);
                } else Shade.bandana(m.v[k + 6], ax, ay, az, COL);
                store(px, py, pz);
            }
        }
    }

    private static final float[] OU = new float[ClothCape.N + 1], OV = new float[ClothCape.N + 1], IU = new float[ClothCape.N + 1], IV = new float[ClothCape.N + 1];

    static void cloth(VertexConsumer vc, MatrixStack.Entry e, ClothCape.Sim s, int light) {
        ClothCape.step(s);
        Matrix4f pm = e.getPositionMatrix();
        begin(e);
        int n = ClothCape.N;
        float[] ou = OU, ov = OV, iu = IU, iv = IV;
        for (int i = 0; i <= n; i++) {
            int a = Math.max(0, i - 1), b = Math.min(n, i + 1);
            float du = s.u[b] - s.u[a], dv = s.v[b] - s.v[a], l = (float) Math.sqrt(du * du + dv * dv);
            if (l < 1e-5f) { du = 0; dv = 1; l = 1; }
            float nu = dv / l * .5f, nv = -du / l * .5f;
            ou[i] = s.u[i] + nu; ov[i] = s.v[i] + nv;
            iu[i] = s.u[i] - nu; iv[i] = s.v[i] - nv;
        }
        tu = tv = .5f;
        clothBulk = bulkBegin(vc, (n * 4 + 2) * 4);
        for (int i = 0; i < n; i++) {
            float y0 = (1 + i) / 32f, y1 = (2 + i) / 32f;
            capeQuad(vc, e, pm, light, .95f, 5, ou[i], ov[i], -5, ou[i + 1], ov[i + 1], 1 / 64f, 11 / 64f, y0, y1);
            capeQuad(vc, e, pm, light, .72f, -5, iu[i], iv[i], 5, iu[i + 1], iv[i + 1], 12 / 64f, 22 / 64f, y0, y1);
            capeSide(vc, e, pm, light, 5, iu[i], iv[i], ou[i], ov[i], iu[i + 1], iv[i + 1], ou[i + 1], ov[i + 1], 0 / 64f, 1 / 64f, y0, y1);
            capeSide(vc, e, pm, light, -5, iu[i], iv[i], ou[i], ov[i], iu[i + 1], iv[i + 1], ou[i + 1], ov[i + 1], 12 / 64f, 11 / 64f, y0, y1);
        }
        capeQuad(vc, e, pm, light, .8f, 5, iu[0], iv[0], -5, ou[0], ov[0], 1 / 64f, 11 / 64f, 0, 1 / 32f);
        capeQuad(vc, e, pm, light, .65f, 5, iu[n], iv[n], -5, ou[n], ov[n], 11 / 64f, 21 / 64f, 0, 1 / 32f);
        if (clothBulk) bulkEnd();
        clothBulk = false;
    }

    private static boolean clothBulk;

    private static void capeQuad(VertexConsumer vc, MatrixStack.Entry e, Matrix4f pm, int light, float k, float xa, float ua, float va, float xb, float ub, float vb,
                                 float tx0, float tx1, float ty0, float ty1) {
        COL[0] = COL[1] = COL[2] = k;
        COL[3] = 0;
        vert(vc, e, pm, light, xa, ua, va, tx0, ty0);
        vert(vc, e, pm, light, xb, ua, va, tx1, ty0);
        vert(vc, e, pm, light, xb, ub, vb, tx1, ty1);
        vert(vc, e, pm, light, xa, ub, vb, tx0, ty1);
    }

    private static void capeSide(VertexConsumer vc, MatrixStack.Entry e, Matrix4f pm, int light, float x, float iu0, float iv0, float ou0, float ov0,
                                 float iu1, float iv1, float ou1, float ov1, float tx0, float tx1, float ty0, float ty1) {
        COL[0] = COL[1] = COL[2] = .7f;
        COL[3] = 0;
        vert(vc, e, pm, light, x, iu0, iv0, tx0, ty0);
        vert(vc, e, pm, light, x, ou0, ov0, tx1, ty0);
        vert(vc, e, pm, light, x, ou1, ov1, tx1, ty1);
        vert(vc, e, pm, light, x, iu1, iv1, tx0, ty1);
    }

    private static void vert(VertexConsumer vc, MatrixStack.Entry e, Matrix4f pm, int light, float x, float u, float v, float texU, float texV) {
        int c = 0xFF000000 | (int) (COL[0] * 255f) << 16 | (int) (COL[1] * 255f) << 8 | (int) (COL[2] * 255f);
        if (clothBulk) put(x, 6f - v, -2f - u, c, texU, texV, light);
        else emit(vc, e, x, 6f - v, -2f - u, c, texU, texV, light);
    }

    static void pet(VertexConsumer vc, MatrixStack.Entry e, PetModel pm, String pose, float time, int light) {
        String ps = pm.pose(pose);
        if (ps == null) return;
        java.util.Map<String, Baked> m = PET_BAKED.computeIfAbsent(pm, k -> new java.util.HashMap<>());
        Baked b = m.get(ps);
        if (b == null) m.put(ps, b = new Baked(pm.frames(ps), pm.period(ps)) {
            void bake(int f) {
                sig[f] = pm.frame(ps, f, FRAME);
                bakePet(pm, (f + 1e-3f) / frames * period);
            }
        }.cull(true));
        drawBaked(vc, e, b, time, light);
    }

    private static void bakePet(PetModel pm, float time) {
        tu = tv = .5f;
        pal = pm.pal;
        int zeta = pm.meshIndex("zeta");
        for (int i = 0; i < FRAME.n; i++) {
            Mesh m = pm.meshes[FRAME.mesh[i]];
            petMesh(m, FRAME.m, i * 16, time, i);
            if (FRAME.mesh[i] == zeta) {
                float[] a = FRAME.m;
                int o = i * 16;
                TMP[0] = -a[o + 8]; TMP[1] = -a[o + 9]; TMP[2] = -a[o + 10]; TMP[3] = 0;
                TMP[4] = a[o + 4]; TMP[5] = a[o + 5]; TMP[6] = a[o + 6]; TMP[7] = 0;
                TMP[8] = a[o]; TMP[9] = a[o + 1]; TMP[10] = a[o + 2]; TMP[11] = 0;
                TMP[12] = a[o + 12]; TMP[13] = a[o + 13]; TMP[14] = a[o + 14]; TMP[15] = 1;
                petMesh(m, TMP, 0, time, i + 40);
            }
        }
    }

    private static float[] pal;

    private static void petMesh(Mesh m, float[] M, int o, float time, int part) {
        for (int q = 0; q < m.verts; q++) {
            int k = q * 7;
            float x = m.v[k], y = m.v[k + 1], z = m.v[k + 2], nx = m.v[k + 3], ny = m.v[k + 4], nz = m.v[k + 5];
            float px = M[o] * x + M[o + 4] * y + M[o + 8] * z + M[o + 12];
            float py = M[o + 1] * x + M[o + 5] * y + M[o + 9] * z + M[o + 13];
            float pz = M[o + 2] * x + M[o + 6] * y + M[o + 10] * z + M[o + 14];
            float ax = M[o] * nx + M[o + 4] * ny + M[o + 8] * nz;
            float ay = M[o + 1] * nx + M[o + 5] * ny + M[o + 9] * nz;
            float az = M[o + 2] * nx + M[o + 6] * ny + M[o + 10] * nz;
            if (pal != null) Shade.petPal(pal, m.v[k + 6], ax, ay, az, time, part * 131 + (q >> 2) * 17, COL);
            else Shade.pet(m.v[k + 6], ax, ay, az, time, part * 131 + (q >> 2) * 17, COL);
            snx = ax;
            sny = ay;
            snz = az;
            store(px, py, pz);
        }
    }
}
