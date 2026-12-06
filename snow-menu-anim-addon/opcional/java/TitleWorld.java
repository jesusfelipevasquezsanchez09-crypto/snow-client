package cc.snow.menuanim;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.SnowyBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.CubeMapRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.RotationAxis;
import org.joml.Vector3f;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fondo del menu de titulo, segun TitleConfig: aldeas de BLOQUES REALES de Minecraft (aldea nevada, Navidad, desierto) que giran,
 * el gif de estrellas, el panorama de Minecraft, una imagen propia (config/snow-menu/fondo.png) o un color liso.
 * SnowScreens lo llama por reflexion; si falta este archivo queda el gif de estrellas.
 */
public final class TitleWorld {
    private static final long T0 = System.currentTimeMillis();
    private static final int FRAMES = 30;
    private static final Identifier[] BG = new Identifier[FRAMES];

    static {
        for (int i = 0; i < FRAMES; i++)
            BG[i] = Identifier.of("snow_menu_anim", "textures/gui/title/bg/f" + (i < 10 ? "0" : "") + i + ".png");
    }

    private static final class Scene {
        final List<int[]> pos = new ArrayList<>();
        final List<BlockState> st = new ArrayList<>();
    }

    private static final Map<String, Scene> SCENES = new HashMap<>();
    private static final Map<Long, BlockState> MAP = new LinkedHashMap<>();
    private static CubeMapRenderer cube;
    private static Identifier customTex;
    private static long customMod = -1;
    private static int customW = 1, customH = 1, customN;

    // paleta del escenario en construccion
    private static Block pTop, pEdge, pEdge2, pWall, pCorner, pBase, pStairs, pDoor, pPath;
    private static boolean pSnowy;

    private TitleWorld() {
    }

    /** true si el fondo elegido es un escenario 3D (el personaje camina dentro de el). */
    public static boolean isScene() {
        String b = TitleConfig.background;
        return b.equals("aldea") || b.equals("navidad") || b.equals("desierto");
    }

    // ---------------- recorrido del personaje ----------------
    private static final float[][] WP = {{5.5f, 8.5f}, {5.5f, 10.5f}, {14.5f, 10.5f}, {18.5f, 10.5f}, {18.5f, 8.8f}, {18.5f, 10.5f},
            {14.5f, 10.5f}, {14.5f, 14.5f}, {9.5f, 14.5f}, {9.5f, 10.5f}, {5.5f, 10.5f}, {5.5f, 8.5f}};
    private static final float SPEED = 1.5f, PAUSE = 3.2f;
    private static final int WAVE_AT = 4;     // se detiene a saludar al llegar a este punto (la puerta de la casa B)
    private static float shownYaw;

    /** {x, z, yaw, caminando(1/0), saludando(1/0)} del personaje en el instante t (segundos). */
    private static float[] walker(float t) {
        int n = WP.length - 1;
        float[] dur = new float[n], pause = new float[n];
        float total = 0;
        for (int i = 0; i < n; i++) {
            dur[i] = (float) Math.hypot(WP[i + 1][0] - WP[i][0], WP[i + 1][1] - WP[i][1]) / SPEED;
            pause[i] = (i + 1 == WAVE_AT) ? PAUSE : 0f;
            total += dur[i] + pause[i];
        }
        float tau = t % total;
        for (int i = 0; i < n; i++) {
            float dx = WP[i + 1][0] - WP[i][0], dz = WP[i + 1][1] - WP[i][1];
            float target = (float) Math.toDegrees(Math.atan2(-dx, dz));
            float diff = ((target - shownYaw + 540f) % 360f) - 180f;
            if (tau < dur[i]) {
                shownYaw += diff * 0.12f;
                float f = tau / dur[i];
                return new float[]{WP[i][0] + dx * f, WP[i][1] + dz * f, shownYaw, 1f, 0f};
            }
            tau -= dur[i];
            if (tau < pause[i]) {
                shownYaw += diff * 0.12f;
                return new float[]{WP[i + 1][0], WP[i + 1][1], shownYaw, 0f, 1f};
            }
            tau -= pause[i];
        }
        return new float[]{WP[0][0], WP[0][1], shownYaw, 0f, 0f};
    }

    // ---------------- entrada ----------------
    /** Dibuja TODO el fondo. Devuelve true si lo dibujo (si no, SnowScreens usa el gif). */
    public static boolean draw(DrawContext ctx, int w, int h) {
        try {
            TitleConfig.ensure();
            background(ctx, w, h);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    static void background(DrawContext ctx, int w, int h) {
        String bg = TitleConfig.background;
        boolean scene = bg.equals("aldea") || bg.equals("navidad") || bg.equals("desierto");
        if (scene) {
            if (bg.equals("desierto")) ctx.fillGradient(0, 0, w, h, 0xFF1D2B53, 0xFFF4A261);
            else frames(ctx, w, h);
            try {
                scene(ctx, w, h, bg);
            } catch (Throwable ignored) {
            }
        } else if (bg.equals("panorama")) {
            if (!panorama(ctx, w, h)) frames(ctx, w, h);
        } else if (bg.equals("imagen")) {
            if (!image(ctx, w, h)) frames(ctx, w, h);
        } else if (bg.equals("color")) {
            int a = TitleConfig.accent();
            ctx.fillGradient(0, 0, w, h, shade(a, 0.38f), shade(a, 0.08f));
        } else {
            frames(ctx, w, h);
        }
        int d = TitleConfig.dim;
        int a1 = Math.min(255, (int) (d * 2.55f * 0.30f)), a2 = Math.min(255, (int) (d * 2.55f * 0.85f));
        ctx.fillGradient(0, 0, w, h, (a1 << 24) | 0x050811, (a2 << 24) | 0x050811);
    }

    private static int shade(int argb, float f) {
        int r = (int) (((argb >> 16) & 255) * f), g = (int) (((argb >> 8) & 255) * f), b = (int) ((argb & 255) * f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    // ---------------- fondos 2D ----------------
    private static void frames(DrawContext ctx, int w, int h) {
        int fi = (int) ((System.currentTimeMillis() / 100) % FRAMES);
        int bw = Math.max(w, (int) Math.ceil(h * 480.0 / 242.0)), bh = bw * 242 / 480;
        ctx.drawTexture(BG[fi], (w - bw) / 2, (h - bh) / 2, bw, bh, 0f, 0f, 480, 242, 480, 242);
    }

    private static boolean panorama(DrawContext ctx, int w, int h) {
        try {
            if (cube == null) cube = new CubeMapRenderer(Identifier.of("minecraft", "textures/gui/title/background/panorama"));
            float t = (System.currentTimeMillis() - T0) / 1000f;
            cube.draw(MinecraftClient.getInstance(), (float) Math.sin(t * 0.02f) * 5f + 25f, -t * 2f, 1.0f);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    private static boolean image(DrawContext ctx, int w, int h) {
        try {
            Path p = TitleConfig.imageFile();
            if (!Files.exists(p)) return false;
            long m = Files.getLastModifiedTime(p).toMillis();
            MinecraftClient c = MinecraftClient.getInstance();
            if (m != customMod) {
                customMod = m;
                try (InputStream in = Files.newInputStream(p)) {
                    NativeImage img = NativeImage.read(in);
                    Identifier id = Identifier.of("snow_menu_anim", "title/custom/" + (++customN));
                    c.getTextureManager().registerTexture(id, new NativeImageBackedTexture(img));
                    if (customTex != null) c.getTextureManager().destroyTexture(customTex);
                    customTex = id;
                    customW = img.getWidth();
                    customH = img.getHeight();
                }
            }
            if (customTex == null) return false;
            double k = Math.max(w / (double) customW, h / (double) customH);
            int bw = (int) Math.ceil(customW * k), bh = (int) Math.ceil(customH * k);
            ctx.drawTexture(customTex, (w - bw) / 2, (h - bh) / 2, bw, bh, 0f, 0f, customW, customH, customW, customH);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    // ---------------- escenarios 3D ----------------
    private static void scene(DrawContext ctx, int w, int h, String id) {
        Scene sc = SCENES.get(id);
        if (sc == null) {
            sc = build(id);
            SCENES.put(id, sc);
        }
        MinecraftClient c = MinecraftClient.getInstance();
        float t = (System.currentTimeMillis() - T0) / 1000f;
        float ang = 215f + t * (TitleConfig.spin * 0.10f);
        boolean walk = TitleConfig.skin;
        float[] ws = walk ? walker(t) : null;
        boolean follow = walk && TitleConfig.follow;
        float s = Math.max(6f, follow ? h / 7.5f : h / 25f) * TitleConfig.zoom / 100f;
        RenderSystem.setShaderLights(new Vector3f(0.2f, -1.0f, 1.0f).normalize(), new Vector3f(-0.2f, -1.0f, 0.0f).normalize());
        RenderSystem.clear(256, MinecraftClient.IS_SYSTEM_MAC);
        MatrixStack ms = ctx.getMatrices();
        ms.push();
        try {
            ms.translate(w / 2f, follow ? h * 0.66f : h * 0.60f, 200f);
            ms.scale(s, -s, s);
            ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(follow ? 34f : 28f));
            ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(ang));
            if (follow) ms.translate(-ws[0], -2f, -ws[1]);
            else ms.translate(-12.5f, -3f, -12.5f);
            BlockRenderManager brm = c.getBlockRenderManager();
            VertexConsumerProvider.Immediate vcp = ctx.getVertexConsumers();
            for (int i = 0; i < sc.pos.size(); i++) {
                int[] p = sc.pos.get(i);
                ms.push();
                ms.translate(p[0], p[1], p[2]);
                brm.renderBlockAsEntity(sc.st.get(i), ms, vcp, LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV);
                ms.pop();
            }
            if (walk) TitlePlayer.drawWalker(ms, vcp, ws[0], 1.0f, ws[1], ws[2], ws[3] > 0f, ws[4] > 0f, t, false);
            ctx.draw();
            if (walk) {
                RenderSystem.disableDepthTest();
                TitlePlayer.drawWalker(ms, vcp, ws[0], 1.0f, ws[1], ws[2], ws[3] > 0f, ws[4] > 0f, t, true);
                ctx.draw();
                RenderSystem.enableDepthTest();
            }
        } finally {
            ms.pop();
        }
        RenderSystem.clear(256, MinecraftClient.IS_SYSTEM_MAC);
    }

    // ---------------- construccion ----------------
    private static void set(int x, int y, int z, BlockState s) {
        MAP.put(((long) (x + 64) << 20) | ((long) (y + 64) << 10) | (z + 64), s);
    }

    private static void set(int x, int y, int z, Block b) {
        set(x, y, z, b.getDefaultState());
    }

    private static void fill(int x1, int y1, int z1, int x2, int y2, int z2, Block b) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) set(x, y, z, b);
    }

    private static BlockState stairs(Direction face) {
        return pStairs.getDefaultState().with(StairsBlock.FACING, face);
    }

    /** Casa con techo a dos aguas (cumbrera a lo largo de X), fondo fijo de 5. */
    private static void house(int x0, int z0, int w, boolean doorSouth) {
        int d = 5, x1 = x0 + w - 1, z1 = z0 + d - 1;
        fill(x0, 1, z0, x1, 1, z1, pBase);
        fill(x0 + 1, 1, z0 + 1, x1 - 1, 1, z1 - 1, Blocks.AIR);
        fill(x0, 2, z0, x1, 3, z1, pWall);
        fill(x0 + 1, 2, z0 + 1, x1 - 1, 3, z1 - 1, Blocks.AIR);
        for (int[] c : new int[][]{{x0, z0}, {x1, z0}, {x0, z1}, {x1, z1}}) fill(c[0], 1, c[1], c[0], 3, c[1], pCorner);
        int mx = x0 + w / 2;
        set(x0, 2, z0 + 2, Blocks.GLASS);
        set(x1, 2, z0 + 2, Blocks.GLASS);
        set(Math.max(x0 + 1, mx - 2), 2, doorSouth ? z0 : z1, Blocks.GLASS);
        set(Math.min(x1 - 1, mx + 2), 2, doorSouth ? z0 : z1, Blocks.GLASS);
        int dz = doorSouth ? z1 : z0;
        Direction df = doorSouth ? Direction.SOUTH : Direction.NORTH;
        set(mx, 1, dz, pDoor.getDefaultState().with(DoorBlock.FACING, df).with(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(mx, 2, dz, pDoor.getDefaultState().with(DoorBlock.FACING, df).with(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        fill(x0, 4, z0, x0, 4, z1, pWall);
        fill(x1, 4, z0, x1, 4, z1, pWall);
        fill(x0, 5, z0 + 1, x0, 5, z1 - 1, pWall);
        fill(x1, 5, z0 + 1, x1, 5, z1 - 1, pWall);
        fill(x0, 6, z0 + 2, x1, 6, z0 + 2, pWall);
        for (int k = 0; k < 3; k++) {
            for (int x = x0 - 1; x <= x1 + 1; x++) {
                set(x, 4 + k, z0 - 1 + k, stairs(Direction.SOUTH));
                set(x, 4 + k, z1 + 1 - k, stairs(Direction.NORTH));
            }
        }
        if (pSnowy) fill(x0, 7, z0 + 2, x1, 7, z0 + 2, Blocks.SNOW);
    }

    private static void spruce(int x, int z, int h) {
        fill(x, 1, z, x, h, z, Blocks.SPRUCE_LOG);
        int[] rad = {2, 2, 1, 1};
        for (int i = 0; i < rad.length; i++) {
            int y = h - 2 + i, r = rad[i];
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++) {
                    if (dx == 0 && dz == 0 && y <= h) continue;
                    if (Math.abs(dx) == r && Math.abs(dz) == r && r == 2) continue;
                    set(x + dx, y, z + dz, Blocks.SPRUCE_LEAVES);
                }
        }
        set(x, h + 2, z, Blocks.SPRUCE_LEAVES);
        set(x, h + 3, z, Blocks.SNOW);
    }

    private static void cactus(int x, int z, int h) {
        fill(x, 1, z, x, h, z, Blocks.CACTUS);
    }

    private static void lamp(int x, int z) {
        fill(x, 1, z, x, 2, z, Blocks.SPRUCE_FENCE);
        set(x, 3, z, Blocks.LANTERN);
    }

    private static void path(int x1, int z1, int x2, int z2) {
        fill(x1, 0, z1, x2, 0, z2, pPath);
    }

    private static void terrain() {
        BlockState edgeState = pSnowy ? Blocks.GRASS_BLOCK.getDefaultState().with(SnowyBlock.SNOWY, true) : pEdge.getDefaultState();
        for (int x = 0; x < 25; x++) {
            for (int z = 0; z < 25; z++) {
                boolean edge = x == 0 || z == 0 || x == 24 || z == 24;
                set(x, 0, z, edge ? edgeState : pTop.getDefaultState());
                if (edge) {
                    set(x, -1, z, pSnowy ? Blocks.DIRT : pEdge2);
                    set(x, -2, z, ((x + z) % 3 == 0) ? Blocks.COBBLESTONE : Blocks.STONE);
                }
            }
        }
        path(5, 8, 5, 12);
        path(5, 12, 11, 12);
        path(18, 9, 18, 12);
        path(13, 12, 18, 12);
        path(17, 13, 17, 14);
        path(12, 9, 12, 15);
        path(9, 12, 15, 12);
    }

    private static void village() {
        house(3, 3, 5, true);
        house(15, 4, 7, true);
        house(14, 15, 7, false);
        fill(11, 1, 11, 13, 1, 13, pBase);
        set(12, 1, 12, pSnowy ? Blocks.PACKED_ICE : Blocks.LIGHT_BLUE_CONCRETE);
        for (int[] c : new int[][]{{11, 11}, {13, 11}, {11, 13}, {13, 13}}) fill(c[0], 2, c[1], c[0], 3, c[1], Blocks.SPRUCE_FENCE);
        fill(11, 4, 11, 13, 4, 13, pWall);
        if (pSnowy) set(12, 5, 12, Blocks.SNOW);
        lamp(7, 8);
        lamp(16, 9);
        lamp(10, 13);
        lamp(15, 13);
        lamp(12, 8);
        set(9, 1, 6, Blocks.HAY_BLOCK);
        set(9, 1, 7, Blocks.HAY_BLOCK);
        set(10, 1, 6, Blocks.PUMPKIN);
        set(2, 1, 8, Blocks.BARREL);
        set(2, 1, 9, Blocks.CRAFTING_TABLE);
        set(22, 1, 9, Blocks.HAY_BLOCK);
        set(22, 1, 10, Blocks.BARREL);
        set(20, 1, 13, Blocks.CARVED_PUMPKIN);
    }

    private static void xmasTree(int x, int z) {
        fill(x, 1, z, x, 2, z, Blocks.SPRUCE_LOG);
        Block[] orn = {Blocks.RED_WOOL, Blocks.GOLD_BLOCK, Blocks.LIGHT_BLUE_WOOL};
        int top = 8;
        for (int y = 3; y <= top; y++) {
            int r = y <= 4 ? 3 : y <= 6 ? 2 : 1;
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) == r && Math.abs(dz) == r && r > 1) continue;
                    boolean o = (Math.abs(dx) == r || Math.abs(dz) == r) && ((x + dx + z + dz + y) % 4 == 0);
                    set(x + dx, y, z + dz, o ? orn[Math.abs(x * 7 + dx * 3 + dz + y) % 3].getDefaultState() : Blocks.SPRUCE_LEAVES.getDefaultState());
                }
        }
        set(x, top + 1, z, Blocks.SPRUCE_LEAVES);
        set(x, top + 2, z, Blocks.GLOWSTONE);
        Block[] gifts = {Blocks.RED_CONCRETE, Blocks.GREEN_CONCRETE, Blocks.BLUE_CONCRETE, Blocks.PURPLE_CONCRETE, Blocks.YELLOW_CONCRETE};
        int[][] gp = {{-3, 3}, {-2, 4}, {3, 3}, {4, 2}, {-4, 1}, {2, 4}};
        for (int i = 0; i < gp.length; i++) {
            set(x + gp[i][0], 1, z + gp[i][1], gifts[i % gifts.length]);
            if (i % 2 == 0) set(x + gp[i][0], 2, z + gp[i][1], Blocks.WHITE_CARPET);
        }
    }

    private static Scene build(String id) {
        MAP.clear();
        if (id.equals("desierto")) {
            pSnowy = false;
            pTop = Blocks.SAND;
            pEdge = Blocks.SANDSTONE;
            pEdge2 = Blocks.SANDSTONE;
            pWall = Blocks.SANDSTONE;
            pCorner = Blocks.CUT_SANDSTONE;
            pBase = Blocks.SMOOTH_SANDSTONE;
            pStairs = Blocks.SANDSTONE_STAIRS;
            pDoor = Blocks.ACACIA_DOOR;
            pPath = Blocks.COARSE_DIRT;
            terrain();
            village();
            for (int[] c : new int[][]{{1, 1, 3}, {22, 2, 4}, {2, 21, 3}, {21, 22, 2}, {9, 2, 2}, {3, 12, 3}, {22, 14, 2}, {10, 21, 3}})
                cactus(c[0], c[1], c[2]);
            for (int[] c : new int[][]{{6, 10}, {20, 11}, {8, 18}, {14, 22}, {4, 6}}) set(c[0], 1, c[1], Blocks.DEAD_BUSH);
            fill(18, 0, 20, 21, 0, 22, Blocks.LIGHT_BLUE_CONCRETE);
        } else {
            pSnowy = true;
            pTop = Blocks.SNOW_BLOCK;
            pEdge = Blocks.GRASS_BLOCK;
            pEdge2 = Blocks.DIRT;
            pWall = Blocks.SPRUCE_PLANKS;
            pCorner = Blocks.SPRUCE_LOG;
            pBase = Blocks.COBBLESTONE;
            pStairs = Blocks.SPRUCE_STAIRS;
            pDoor = Blocks.SPRUCE_DOOR;
            pPath = Blocks.DIRT_PATH;
            terrain();
            village();
            for (int[] c : new int[][]{{1, 1, 4}, {22, 2, 5}, {2, 21, 5}, {21, 22, 4}, {9, 2, 4}, {3, 12, 4}, {22, 14, 4}, {10, 21, 5}})
                spruce(c[0], c[1], c[2]);
            fill(18, 0, 20, 21, 0, 22, Blocks.ICE);
            if (id.equals("navidad")) xmasTree(9, 18);
        }
        Scene sc = new Scene();
        for (Map.Entry<Long, BlockState> e : MAP.entrySet()) {
            if (e.getValue().isAir()) continue;
            long k = e.getKey();
            sc.pos.add(new int[]{(int) ((k >> 20) & 1023) - 64, (int) ((k >> 10) & 1023) - 64, (int) (k & 1023) - 64});
            sc.st.add(e.getValue());
        }
        MAP.clear();
        return sc;
    }
}
