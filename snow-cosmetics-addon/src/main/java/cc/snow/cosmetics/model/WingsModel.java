package cc.snow.cosmetics.model;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;

public final class WingsModel {
    public static final class Part {
        public final Mesh mesh;
        public final boolean bone;
        public final float glowPhase;

        Part(Mesh mesh, boolean bone, float glowPhase) {
            this.mesh = mesh;
            this.bone = bone;
            this.glowPhase = glowPhase;
        }
    }

    public final Part[] parts;
    public final float period;
    public int style;
    public String tex;
    private final int frames;
    private final float[] mats;

    private WingsModel(Part[] parts, float period, int frames, float[] mats) {
        this.parts = parts;
        this.period = period;
        this.frames = frames;
        this.mats = mats;
    }

    public static WingsModel load(InputStream raw, int style) throws IOException {
        WingsModel w = load(raw);
        w.style = style;
        return w;
    }

    public static WingsModel load(InputStream raw) throws IOException {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(raw))) {
            if (in.readInt() != 0x534e5747) throw new IOException("wings.bin no válido");
            int n = in.readInt(), frames = in.readInt();
            float period = in.readFloat();
            Part[] parts = new Part[n];
            for (int i = 0; i < n; i++) {
                boolean bone = in.readUnsignedByte() == 0;
                float gph = in.readFloat();
                int nv = in.readInt();
                parts[i] = new Part(new Mesh(BinIO.floats(in, nv * 8), 8), bone, gph);
            }
            float[] m = BinIO.floats(in, frames * n * 16);
            return new WingsModel(parts, period, frames, m);
        }
    }

    public int frames() {
        return frames;
    }

    public void sample(float t, float[] out) {
        float f = (((t % period) + period) % period) / period * frames;
        int a = ((int) Math.floor(f)) % frames, b = (a + 1) % frames;
        float k = f - (float) Math.floor(f);
        int n = parts.length * 16, oa = a * n, ob = b * n;
        for (int i = 0; i < n; i++) out[i] = mats[oa + i] * (1 - k) + mats[ob + i] * k;
    }
}
