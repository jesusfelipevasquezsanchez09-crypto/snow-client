package cc.snow.cosmetics.model;

public final class Mesh {
    public final float[] v;
    public final int stride;
    public final int verts;

    public Mesh(float[] v, int stride) {
        this.v = v;
        this.stride = stride;
        this.verts = v.length / stride;
    }

    public int quads() {
        return verts / 4;
    }
}
