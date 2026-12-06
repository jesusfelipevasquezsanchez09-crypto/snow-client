package cc.snow.cosmetics.model;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

public final class PetModel {
    public static final int MAX_PARTS = 64;

    public static final class Frame {
        public int n;
        public final int[] mesh = new int[MAX_PARTS];
        public final float[] m = new float[MAX_PARTS * 16];
    }

    private static final class Pose {
        float period;
        int frames;
        int[][] ids;
        float[][] mats;
    }

    public float[] pal;
    public final String[] meshNames;
    public final Mesh[] meshes;
    private final Map<String, Pose> poses = new HashMap<>();

    private PetModel(String[] names, Mesh[] meshes) {
        this.meshNames = names;
        this.meshes = meshes;
    }

    public int meshIndex(String name) {
        for (int i = 0; i < meshNames.length; i++) if (meshNames[i].equals(name)) return i;
        return -1;
    }

    public boolean hasPose(String id) {
        return poses.containsKey(id);
    }

    public static PetModel load(InputStream raw) throws IOException {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(raw))) {
            int magic = in.readInt();
            float[] pal = null;
            if (magic == 0x534e5032) pal = BinIO.floats(in, in.readInt() * 4);
            else if (magic != 0x534e4452) throw new IOException("mascota .bin no válida");
            int nm = in.readInt();
            String[] names = new String[nm];
            Mesh[] meshes = new Mesh[nm];
            for (int i = 0; i < nm; i++) {
                names[i] = BinIO.utf(in);
                int nv = in.readInt();
                meshes[i] = new Mesh(BinIO.floats(in, nv * 7), 7);
            }
            PetModel pm = new PetModel(names, meshes);
            pm.pal = pal;
            int np = in.readInt();
            for (int p = 0; p < np; p++) {
                String id = BinIO.utf(in);
                Pose ps = new Pose();
                ps.period = in.readFloat();
                ps.frames = in.readInt();
                ps.ids = new int[ps.frames][];
                ps.mats = new float[ps.frames][];
                for (int f = 0; f < ps.frames; f++) {
                    int ne = in.readUnsignedShort();
                    int[] ids = new int[ne];
                    float[] mm = new float[ne * 16];
                    for (int e = 0; e < ne; e++) {
                        ids[e] = in.readUnsignedShort();
                        System.arraycopy(BinIO.floats(in, 16), 0, mm, e * 16, 16);
                    }
                    ps.ids[f] = ids;
                    ps.mats[f] = mm;
                }
                pm.poses.put(id, ps);
            }
            return pm;
        }
    }

    public String pose(String id) {
        return poses.containsKey(id) ? id : poses.containsKey("fly") ? "fly" : null;
    }

    public float period(String pose) {
        return poses.get(pose).period;
    }

    public int frames(String pose) {
        return poses.get(pose).frames;
    }

    public int frame(String pose, int f, Frame out) {
        Pose ps = poses.get(pose);
        int[] ids = ps.ids[f];
        float[] mm = ps.mats[f];
        int n = Math.min(ids.length, MAX_PARTS), sig = n;
        out.n = n;
        for (int i = 0; i < n; i++) {
            out.mesh[i] = ids[i];
            sig = sig * 31 + ids[i];
        }
        System.arraycopy(mm, 0, out.m, 0, n * 16);
        return sig;
    }

    public void sample(String pose, float t, Frame out) {
        Pose ps = poses.get(pose);
        if (ps == null) ps = poses.get("fly");
        if (ps == null) {
            out.n = 0;
            return;
        }
        float f = (((t % ps.period) + ps.period) % ps.period) / ps.period * ps.frames;
        int a = ((int) Math.floor(f)) % ps.frames, b = (a + 1) % ps.frames;
        float k = f - (float) Math.floor(f);
        int[] ia = ps.ids[a], ib = ps.ids[b];
        float[] ma = ps.mats[a], mb = ps.mats[b];
        int n = Math.min(ia.length, MAX_PARTS);
        boolean same = ia.length == ib.length;
        for (int i = 0; same && i < n; i++) if (ia[i] != ib[i]) same = false;
        out.n = n;
        for (int i = 0; i < n; i++) {
            out.mesh[i] = ia[i];
            for (int j = 0; j < 16; j++)
                out.m[i * 16 + j] = same ? ma[i * 16 + j] * (1 - k) + mb[i * 16 + j] * k : ma[i * 16 + j];
        }
    }
}
