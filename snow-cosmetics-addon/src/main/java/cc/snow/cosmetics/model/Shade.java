package cc.snow.cosmetics.model;

public final class Shade {
    private Shade() {
    }

    private static final float LX = .35f, LY = .78f, LZ = .52f;
    private static final float TAU = (float) (Math.PI * 2);

    private static float clamp(float v) {
        return v < 0 ? 0 : v > 1 ? 1 : v;
    }

    private static float smooth(float a, float b, float x) {
        float t = clamp((x - a) / (b - a));
        return t * t * (3 - 2 * t);
    }

    private static float nl(float nx, float ny, float nz) {
        float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (l < 1e-6f) return .5f;
        return Math.abs((nx * LX + ny * LY + nz * LZ) / l);
    }

    public static void wing(float s, float t, float nx, float ny, float nz, boolean bone, float time, float gph, float[] out) {
        float m = s * .7f;
        float br = .89f * (.55f + 1.5f * nl(nx, ny, nz));
        float r = (.010f + (.018f - .010f) * m) * br, g = (.013f + (.040f - .013f) * m) * br, b = (.030f + (.130f - .030f) * m) * br;
        float rim = .07f + .08f * (1 - nl(nx, ny, nz));
        r += .06f * rim;
        g += .34f * rim;
        b += 1f * rim;
        float wave = .5f + .5f * (float) Math.sin(TAU * (time / 3f - s * .35f - gph));
        float ra = 1 - smooth(0, .16f, Math.abs(t));
        float ed = smooth(.78f, 1, Math.abs(t));
        float tp = smooth(.8f, 1, s);
        float em = (ra * 1.05f + ed * .5f + tp * .8f) * (bone ? 0 : 1) * (.5f + .65f * wave);
        r += .12f * em + .4f * em * em * .35f;
        g += .55f * em + .8f * em * em * .35f;
        b += 1f * em + 1f * em * em * .35f;
        out[0] = clamp(r);
        out[1] = clamp(g);
        out[2] = clamp(b);
        out[3] = clamp(em * .9f);
    }

    public static void dragon(float s, float t, float nx, float ny, float nz, boolean bone, float time, float gph, float[] out) {
        float l = nl(nx, ny, nz), rim = .1f + .25f * (1 - l);
        if (bone) {
            out[0] = clamp(.055f * (.6f + 1.3f * l) + .55f * rim * .55f);
            out[1] = clamp(.045f * (.6f + 1.3f * l) + .2f * rim * .55f);
            out[2] = clamp(.075f * (.6f + 1.3f * l) + 1f * rim * .55f);
            out[3] = 0;
            return;
        }
        float r = (.05f + (.20f - .05f) * s) * (.55f + 1.1f * l) + .30f * (1 - l) * .35f;
        float g = (.012f + (.045f - .012f) * s) * (.55f + 1.1f * l) + .06f * (1 - l) * .35f;
        float b = (.09f + (.34f - .09f) * s) * (.55f + 1.1f * l) + .45f * (1 - l) * .35f;
        float vein = (1 - smooth(0, .05f, t)) + (1 - smooth(0, .05f, 1 - t));
        float veins = (1 - smooth(0, .022f, Math.abs(t - .5f))) * smooth(.15f, .9f, s) * .6f;
        float edge = smooth(.86f, 1, s);
        float wave = .5f + .5f * (float) Math.sin(TAU * (time / 2.6f - s * .5f - gph));
        float em = (vein * .55f + veins + edge * .9f) * (.45f + .75f * wave);
        r += .62f * em + .9f * em * em * .3f + .45f * rim * .35f;
        g += .22f * em + .7f * em * em * .3f + .12f * rim * .35f;
        b += 1f * em + 1f * em * em * .3f + .85f * rim * .35f;
        out[0] = clamp(r);
        out[1] = clamp(g);
        out[2] = clamp(b);
        out[3] = clamp(em * .9f);
    }

    private static final float[][] ANGEL = {{.55f, .58f, .66f}, {.97f, .97f, .98f}, {.88f, .89f, .92f}, {.76f, .78f, .83f}, {.60f, .63f, .70f}, {.42f, .47f, .60f}};

    public static void angel(float u, float nx, float ny, float nz, float[] out) {
        int i = Math.max(0, Math.min(ANGEL.length - 1, (int) (u * 8)));
        float k = .72f + .36f * nl(nx, ny, nz);
        out[0] = clamp(ANGEL[i][0] * k);
        out[1] = clamp(ANGEL[i][1] * k);
        out[2] = clamp(ANGEL[i][2] * k);
        out[3] = 0;
    }

    private static final float[][] BLACK = {{.07f, .07f, .076f}, {.012f, .012f, .014f}, {.075f, .075f, .082f}, {.085f, .085f, .092f}, {.06f, .06f, .066f}};

    public static void black(float u, float nx, float ny, float nz, float[] out) {
        int i = Math.max(0, Math.min(BLACK.length - 1, (int) (u * 8)));
        float k = .7f + .8f * nl(nx, ny, nz);
        out[0] = clamp(BLACK[i][0] * k);
        out[1] = clamp(BLACK[i][1] * k);
        out[2] = clamp(BLACK[i][2] * k);
        out[3] = 0;
    }

    private static final float[][] SNOW_WINGS = {{.06f, .23f, .55f}, {.08f, .3f, .66f}, {.08f, .3f, .66f}, {.07f, .26f, .6f}, {.05f, .2f, .5f}};
    private static final float[][] BANDANA = {{.09f, .36f, .77f}, {.06f, .25f, .58f}, {.95f, .97f, 1f}, {.06f, .17f, .44f}, {.08f, .32f, .7f}};

    public static void snowWings(float u, float nx, float ny, float nz, float[] out) {
        pal(SNOW_WINGS, u, .7f, .8f, nx, ny, nz, out);
    }

    public static void bandana(float u, float nx, float ny, float nz, float[] out) {
        pal(BANDANA, u, .72f, .4f, nx, ny, nz, out);
    }

    private static void pal(float[][] p, float u, float base, float lit, float nx, float ny, float nz, float[] out) {
        int i = Math.max(0, Math.min(p.length - 1, (int) (u * 8)));
        float k = base + lit * nl(nx, ny, nz);
        out[0] = clamp(p[i][0] * k);
        out[1] = clamp(p[i][1] * k);
        out[2] = clamp(p[i][2] * k);
        out[3] = 0;
    }

    public static void petPal(float[] pal, float g, float nx, float ny, float nz, float time, int salt, float[] out) {
        int i = Math.max(0, Math.min(pal.length / 4 - 1, Math.round(g))) * 4;
        float pn = .92f + .16f * (((salt * 2654435761L) >>> 8 & 0xff) / 255f);
        float k = (.5f + .62f * nl(nx, ny, nz)) * pn, gl = pal[i + 3];
        float pulse = 1.05f + .1f * (float) Math.sin(time * 6f + salt * .1f);
        out[0] = clamp(pal[i] * (k * (1 - gl) + pulse * gl));
        out[1] = clamp(pal[i + 1] * (k * (1 - gl) + pulse * gl));
        out[2] = clamp(pal[i + 2] * (k * (1 - gl) + pulse * gl));
        out[3] = gl;
    }

    public static void pet(float g, float nx, float ny, float nz, float time, int salt, float[] out) {
        float r = .10f, gg = .36f, b = .90f;
        if (g >= .1f) { r = .62f; gg = .83f; b = 1f; }
        if (g >= .2f) { r = .20f; gg = .52f; b = .96f; }
        if (g >= .35f) { r = .97f; gg = .94f; b = .82f; }
        if (g >= .5f) { r = .55f; gg = 1f; b = 1f; }
        if (g >= .65f) { r = .03f; gg = .13f; b = .52f; }
        if (g >= .85f) { r = .55f; gg = .92f; b = 1f; }
        if (g >= .93f) { r = .82f; gg = .95f; b = 1f; }
        float pn = .9f + .2f * (((salt * 2654435761L) >>> 8 & 0xff) / 255f);
        float k = (.5f + .62f * nl(nx, ny, nz)) * pn;
        float glow = 0;
        float cr = r * k, cg = gg * k, cb = b * k;
        if (g >= .5f && g < .65f) { cr = .75f; cg = 1f; cb = 1f; glow = 1f; }
        else if (g >= .85f && g < .93f) {
            float f = .5f + .5f * (float) Math.sin(time * 30f + salt);
            cr = r * 1.15f + .1f * f;
            cg = gg * 1.15f + .25f * f;
            cb = b * 1.15f + .35f * f;
            glow = 1f;
        } else if (g >= .93f) {
            cr = cr * .25f + .85f * .75f;
            cg = cg * .25f + .97f * .75f;
            cb = cb * .25f + 1f * .75f;
            glow = .8f;
        }
        out[0] = clamp(cr);
        out[1] = clamp(cg);
        out[2] = clamp(cb);
        out[3] = glow;
    }
}
