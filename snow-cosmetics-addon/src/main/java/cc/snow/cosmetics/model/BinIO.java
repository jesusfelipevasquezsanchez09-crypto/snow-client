package cc.snow.cosmetics.model;

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

final class BinIO {
    private BinIO() {
    }

    static float[] floats(DataInputStream in, int n) throws IOException {
        byte[] b = new byte[n * 4];
        in.readFully(b);
        float[] out = new float[n];
        ByteBuffer.wrap(b).order(ByteOrder.BIG_ENDIAN).asFloatBuffer().get(out);
        return out;
    }

    static String utf(DataInputStream in) throws IOException {
        byte[] b = new byte[in.readUnsignedShort()];
        in.readFully(b);
        return new String(b, java.nio.charset.StandardCharsets.UTF_8);
    }
}
