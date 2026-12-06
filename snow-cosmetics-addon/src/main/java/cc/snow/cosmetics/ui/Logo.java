package cc.snow.cosmetics.ui;

public final class Logo {
    public static final int COLS = 60, ROWS = 91;
    private static final String[] RUNS = {
        "59:1",
        "58:2",
        "57:3",
        "56:4",
        "55:5",
        "53:7",
        "33:1;52:8",
        "30:3;50:6;57:3",
        "28:4;48:8;57:3",
        "26:4;46:9;56:3",
        "24:5;44:10;56:3",
        "23:6;41:13;56:3",
        "21:7;38:15;56:3",
        "20:7;34:18;55:3",
        "19:7;31:20;55:3",
        "18:8;29:21;54:3",
        "17:8;27:22;54:3",
        "16:9;26:21;53:3",
        "15:31;53:3",
        "14:30;52:3",
        "13:28;52:3",
        "12:25;45:2;51:3",
        "12:21;43:4;50:3",
        "11:9;21:8;41:5;50:3",
        "11:8;20:6;39:7;49:3",
        "10:8;19:5;38:7;48:3",
        "10:7;19:4;37:8;47:3",
        "10:6;18:3;36:8;46:3",
        "3:1;9:6;17:3;35:8;44:3",
        "2:2;9:6;17:2;34:12",
        "2:2;9:5;17:1;33:11",
        "2:2;9:5;17:1;33:9",
        "2:3;9:4;32:8",
        "1:4;8:5;23:2;31:6",
        "1:5;9:4;21:3;30:3",
        "1:5;9:4;20:4",
        "1:6;9:4;20:4",
        "1:7;9:4;19:6",
        "1:12;19:6",
        "1:13;19:7",
        "1:3;5:9;19:8",
        "1:3;5:9;19:9",
        "2:2;6:9;19:11",
        "2:2;6:10;20:12",
        "2:3;7:10;21:12",
        "3:2;8:10;21:14",
        "3:3;8:11;22:16",
        "4:2;9:11;23:17",
        "4:3;10:12;24:18",
        "5:3;11:13;26:18",
        "6:3;12:33",
        "7:3;13:34",
        "8:3;14:35",
        "10:2;16:34",
        "12:2;17:18;38:13",
        "19:18;40:12",
        "21:17;42:11",
        "24:15;44:10",
        "27:13;45:10",
        "30:11;46:10",
        "33:8;47:9",
        "36:6;48:9",
        "38:4;49:8",
        "39:3;49:8",
        "40:3;50:7",
        "41:2;47:1;50:7",
        "42:1;47:1;51:7",
        "46:3;51:7",
        "23:4;46:3;51:6",
        "20:5;45:4;52:5",
        "18:6;44:5;52:5",
        "17:6;43:6;52:5",
        "16:7;42:7;52:4",
        "14:8;40:9;52:4",
        "13:3;18:4;38:10;52:4",
        "12:3;17:4;34:14;52:3",
        "12:2;16:31;51:3",
        "11:2;15:32;51:3",
        "10:2;14:32;51:2",
        "10:2;14:31;50:2",
        "9:2;13:30;50:1",
        "9:1;12:29;49:1",
        "8:2;11:26",
        "8:11",
        "7:9",
        "7:6",
        "7:4",
        "7:3",
        "7:2",
        "7:1",
        ""
    };
    private static final float[][] STARS = {{0.859f, 0.413f, 0.101f}, {0.714f, 0.469f, 0.035f}, {0.084f, 0.661f, 0.082f}, {0.210f, 0.717f, 0.032f}, {0.079f, 0.776f, 0.028f}};
    private static final int[][][] PARSED = new int[RUNS.length][][];

    static {
        for (int r = 0; r < RUNS.length; r++) {
            if (RUNS[r].isEmpty()) { PARSED[r] = new int[0][]; continue; }
            String[] parts = RUNS[r].split(";");
            PARSED[r] = new int[parts.length][];
            for (int i = 0; i < parts.length; i++) {
                String[] p = parts[i].split(":");
                PARSED[r][i] = new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1])};
            }
        }
    }

    private Logo() {
    }

    public static float aspect() {
        return COLS / (float) ROWS;
    }

    public static int widthFor(int h) {
        return Math.round(h * aspect());
    }

    public static void draw(Gfx g, int x, int y, int h, int accent, float time, boolean twinkle) {
        float f = h / (float) ROWS;
        for (int ty = 0; ty < h; ty++) {
            int r = Math.min(ROWS - 1, (int) (ty / f));
            int[][] runs = PARSED[r];
            if (runs.length == 0) continue;
            int col = Gfx.mix(0xFFFFFFFF, accent, (ty / (float) h) * 0.55f);
            for (int[] run : runs) g.fill(x + Math.round(run[0] * f), y + ty, x + Math.max(Math.round((run[0] + run[1]) * f), Math.round(run[0] * f) + 1), y + ty + 1, col);
        }
        int w = Math.round(COLS * f);
        for (int i = 0; i < STARS.length; i++) {
            float tw = twinkle ? 0.5f + 0.5f * (float) Math.sin(time * 2.2f + i * 1.7f) : 1f;
            int a = 130 + (int) (125 * tw);
            int sx = x + (int) (STARS[i][0] * w), sy = y + (int) (STARS[i][1] * h);
            int arm = Math.max(1, Math.round(STARS[i][2] * w * 0.5f * (0.75f + 0.25f * tw)));
            int c = (a << 24) | 0xFFFFFF;
            g.fill(sx - arm, sy, sx + arm + 1, sy + 1, c);
            g.fill(sx, sy - arm, sx + 1, sy + arm + 1, c);
            if (arm > 2) g.fill(sx - 1, sy - 1, sx + 2, sy + 2, c);
        }
    }
}
