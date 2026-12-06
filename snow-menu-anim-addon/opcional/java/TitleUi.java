package cc.snow.menuanim;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.network.MultiplayerServerListPinger;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.ServerList;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.io.ByteArrayInputStream;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Paneles del menu de titulo (SnowScreens los llama por reflexion). Todo es configurable en "Personalizar" (TitleConfig):
 *  - abajo a la derecha: panel Jugar (Un jugador / Multijugador, servidor actual, Jugar, recientes, "Todos")
 *  - abajo a la izquierda: musica (disco), FPS, atajo del Snow Menu y tu nombre con la cabeza de tu skin
 *  - abajo al centro: boton "Personalizar"
 */
public final class TitleUi {
    private static final int DARK = 0xFF0B1A2A, PANEL = 0xC0141824, LINE = 0x30FFFFFF, TXT = 0xFFE6EDF5, SUB = 0xFF8B9BB0, SLOT = 0xA0202838;
    private static final int PW = 192, PH = 128, SW = 160;
    private static final Identifier UNKNOWN = Identifier.of("minecraft", "textures/misc/unknown_server.png");
    private static final Identifier GRASS = Identifier.of("minecraft", "textures/block/grass_block_side.png");

    private static ServerList list;
    private static MultiplayerServerListPinger pinger;
    private static Screen lastScr;
    private static int cur, mode = 1, iconN;
    private static final Map<ServerInfo, Long> started = new IdentityHashMap<>();
    private static final Map<ServerInfo, Identifier> icons = new IdentityHashMap<>();
    private static final Map<ServerInfo, byte[]> favRef = new IdentityHashMap<>();

    private TitleUi() {
    }

    private static int acc() {
        return TitleConfig.accent();
    }

    private static int lighten(int argb) {
        int r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
        return 0xFF000000 | ((r + (255 - r) * 35 / 100) << 16) | ((g + (255 - g) * 35 / 100) << 8) | (b + (255 - b) * 35 / 100);
    }

    // ---------------- datos ----------------
    private static void reload(MinecraftClient c) {
        try {
            if (pinger != null) pinger.cancel();
            for (Identifier id : icons.values()) c.getTextureManager().destroyTexture(id);
            icons.clear();
            favRef.clear();
            started.clear();
            list = new ServerList(c);
            list.loadFile();
            pinger = new MultiplayerServerListPinger();
            for (int i = 0; i < Math.min(list.size(), 12); i++) {
                ServerInfo s = list.get(i);
                started.put(s, System.currentTimeMillis());
                try {
                    pinger.add(s, () -> {
                    }, () -> {
                    });
                } catch (Exception ignored) {
                }
            }
            if (cur >= list.size()) cur = 0;
        } catch (Throwable t) {
            list = null;
        }
    }

    private static Identifier icon(ServerInfo s) {
        byte[] fav = null;
        try {
            fav = s.getFavicon();
        } catch (Throwable ignored) {
        }
        if (fav == null) return UNKNOWN;
        Identifier id = icons.get(s);
        if (id != null && favRef.get(s) == fav) return id;
        try {
            MinecraftClient c = MinecraftClient.getInstance();
            NativeImage img = NativeImage.read(new ByteArrayInputStream(fav));
            Identifier nid = Identifier.of("snow_menu_anim", "title/srv/" + (++iconN));
            c.getTextureManager().registerTexture(nid, new NativeImageBackedTexture(img));
            if (id != null) c.getTextureManager().destroyTexture(id);
            icons.put(s, nid);
            favRef.put(s, fav);
            return nid;
        } catch (Throwable t) {
            return UNKNOWN;
        }
    }

    private static ServerInfo current() {
        return mode == 1 && list != null && cur >= 0 && cur < list.size() ? list.get(cur) : null;
    }

    // ---------------- geometria ----------------
    private static int px(int w) {
        return w - PW - 10;
    }

    private static int py(int h) {
        return h - PH - 22;
    }

    /** Filas de la columna izquierda segun lo que el jugador quiere ver: {nombre, atajo, fps, musica}; -1 = oculta. */
    private static int[] rows(int h) {
        int y = h - 22;
        int[] r = {-1, -1, -1, -1};
        if (TitleConfig.name) {
            y -= 26;
            r[0] = y;
            y -= 4;
        }
        if (TitleConfig.hint) {
            y -= 18;
            r[1] = y;
            y -= 4;
        }
        if (TitleConfig.fps) {
            y -= 20;
            r[2] = y;
            y -= 4;
        }
        if (TitleConfig.media && MediaWidget.available()) {
            y -= 84;
            r[3] = y;
        }
        return r;
    }

    private static int[] pill(int w, int h) {
        return new int[]{(w - 72) / 2, h - 24, 72, 16};
    }

    // ---------------- dibujo ----------------
    public static void draw(DrawContext ctx, Screen scr, int w, int h, int mx, int my) {
        try {
            TitleConfig.ensure();
            MinecraftClient c = MinecraftClient.getInstance();
            if (scr != lastScr) {
                lastScr = scr;
                reload(c);
            }
            if (pinger != null) pinger.tick();
            TextRenderer tr = c.textRenderer;
            if (TitleConfig.panel) panel(ctx, tr, c, w, h, mx, my);
            stack(ctx, tr, c, w, h, mx, my);
            int[] pl = pill(w, h);
            boolean hp = Ui.in(mx, my, pl[0], pl[1], pl[2], pl[3]);
            Ui.rbox(ctx, pl[0], pl[1], pl[0] + pl[2], pl[1] + pl[3], hp ? 0xC02A3A55 : PANEL, hp ? acc() : LINE);
            String pt = "Personalizar";
            ctx.drawText(tr, pt, pl[0] + (pl[2] - tr.getWidth(pt)) / 2, pl[1] + 4, hp ? TXT : SUB, false);
            String l = "SNOW CLIENT  Fabric " + c.getGameVersion();
            ctx.drawText(tr, l, 10, h - 12, SUB, false);
            String r = "Copyright Mojang AB. No distribuir.";
            ctx.drawText(tr, r, w - 10 - tr.getWidth(r), h - 12, 0xFF5E6E85, false);
        } catch (Throwable ignored) {
        }
    }

    private static void panel(DrawContext ctx, TextRenderer tr, MinecraftClient c, int w, int h, int mx, int my) {
        int acc = acc();
        int x = px(w), y = py(h);
        Ui.rbox(ctx, x, y, x + PW, y + PH, PANEL, LINE);

        int tw = (PW - 16) / 2, ty = y + 8;
        Ui.rbox(ctx, x + 8, ty, x + 8 + tw * 2, ty + 16, SLOT, 0x20FFFFFF);
        String[] tl = {"Un jugador", "Multijugador"};
        for (int i = 0; i < 2; i++) {
            int tx = x + 8 + i * tw;
            boolean on = mode == i, hov = Ui.in(mx, my, tx, ty, tw, 16);
            if (on) Ui.rbox(ctx, tx, ty, tx + tw, ty + 16, acc, acc);
            ctx.drawText(tr, tl[i], tx + (tw - tr.getWidth(tl[i])) / 2, ty + 4, on ? DARK : hov ? TXT : SUB, false);
        }

        ServerInfo s = current();
        int iy = y + 30;
        Ui.rbox(ctx, x + 8, iy, x + 40, iy + 32, SLOT, LINE);
        if (mode == 0) ctx.drawTexture(GRASS, x + 10, iy + 2, 28, 28, 0f, 0f, 16, 16, 16, 16);
        else ctx.drawTexture(s != null ? icon(s) : UNKNOWN, x + 10, iy + 2, 28, 28, 0f, 0f, 64, 64, 64, 64);
        String n1, n2;
        int dot = 0;
        if (mode == 0) {
            n1 = "Un jugador";
            n2 = "Elige un mundo para jugar";
        } else if (s != null) {
            n1 = s.name;
            long age = System.currentTimeMillis() - started.getOrDefault(s, System.currentTimeMillis());
            String pc = s.playerCountLabel == null ? "" : s.playerCountLabel.getString();
            if (s.ping >= 0) {
                dot = 0xFF55FF77;
                n2 = pc + "  " + s.ping + " ms";
            } else if (age < 8000) {
                dot = 0xFF8B9BB0;
                n2 = "Conectando...";
            } else {
                dot = 0xFFFF6B6B;
                n2 = "Sin conexión";
            }
        } else {
            n1 = "Sin servidores";
            n2 = "Añade uno en «Todos»";
        }
        ctx.drawText(tr, Text.literal(tr.trimToWidth(n1, PW - 56)).formatted(Formatting.BOLD), x + 46, iy + 6, 0xFFFFFFFF, true);
        int tx2 = x + 46;
        if (dot != 0) {
            ctx.fill(tx2, iy + 20, tx2 + 4, iy + 24, dot);
            tx2 += 8;
        }
        ctx.drawText(tr, tr.trimToWidth(n2, PW - 56 - (tx2 - x - 46)), tx2, iy + 18, SUB, false);

        int by = y + 70;
        boolean hp = Ui.in(mx, my, x + 8, by, PW - 16, 22);
        int pc2 = hp ? lighten(acc) : acc;
        Ui.rbox(ctx, x + 8, by, x + PW - 8, by + 22, pc2, pc2);
        Text pt = Text.literal("Jugar").formatted(Formatting.BOLD);
        ctx.drawText(tr, pt, x + (PW - tr.getWidth(pt)) / 2, by + 7, DARK, false);

        ctx.fill(x + 8, y + 98, x + PW - 8, y + 99, LINE);
        ctx.drawText(tr, "Recientes", x + 8, y + 108, SUB, false);
        int rx = x + 8 + tr.getWidth("Recientes") + 6, ry = y + 104;
        int n = list == null ? 0 : Math.min(3, list.size());
        for (int i = 0; i < n; i++) {
            int ix = rx + i * 19;
            ctx.drawTexture(icon(list.get(i)), ix, ry, 16, 16, 0f, 0f, 64, 64, 64, 64);
            if (mode == 1 && cur == i) {
                ctx.fill(ix - 1, ry - 1, ix + 17, ry, acc);
                ctx.fill(ix - 1, ry + 16, ix + 17, ry + 17, acc);
                ctx.fill(ix - 1, ry, ix, ry + 16, acc);
                ctx.fill(ix + 16, ry, ix + 17, ry + 16, acc);
            }
        }
        String all = "Todos " + (list == null ? 0 : list.size()) + " >";
        int aw = tr.getWidth(all) + 12, ax = x + PW - 8 - aw;
        boolean ha = Ui.in(mx, my, ax, ry, aw, 16);
        Ui.rbox(ctx, ax, ry, ax + aw, ry + 16, ha ? 0xC02A3A55 : SLOT, ha ? acc : LINE);
        ctx.drawText(tr, all, ax + 6, ry + 4, ha ? TXT : SUB, false);
    }

    private static void stack(DrawContext ctx, TextRenderer tr, MinecraftClient c, int w, int h, int mx, int my) {
        int lx = 10;
        int[] r = rows(h);
        if (r[0] >= 0) {
            int cy = r[0];
            Ui.rbox(ctx, lx, cy, lx + SW, cy + 26, PANEL, LINE);
            try {
                Identifier sk = c.getSkinProvider().getSkinTextures(c.getGameProfile()).texture();
                ctx.drawTexture(sk, lx + 6, cy + 5, 16, 16, 8f, 8f, 8, 8, 64, 64);
                ctx.drawTexture(sk, lx + 6, cy + 5, 16, 16, 40f, 8f, 8, 8, 64, 64);
            } catch (Throwable ignored) {
            }
            String nm = c.getSession() != null ? c.getSession().getUsername() : "";
            ctx.drawText(tr, Text.literal(tr.trimToWidth(nm, SW - 36)).formatted(Formatting.BOLD), lx + 28, cy + 5, 0xFFFFFFFF, true);
            ctx.drawText(tr, "Tú", lx + 28, cy + 15, SUB, false);
        }
        if (r[1] >= 0) {
            Ui.rbox(ctx, lx, r[1], lx + SW, r[1] + 18, PANEL, LINE);
            ctx.drawText(tr, "Shift derecho: Snow Menu", lx + 8, r[1] + 5, SUB, false);
        }
        if (r[2] >= 0) {
            Ui.rbox(ctx, lx, r[2], lx + SW, r[2] + 20, PANEL, LINE);
            int fps = Math.max(1, c.getCurrentFps());
            ctx.drawText(tr, Text.literal(fps + " FPS").formatted(Formatting.BOLD), lx + 8, r[2] + 6, TXT, false);
            String ms = String.format("%.1f ms", 1000f / fps);
            ctx.drawText(tr, ms, lx + SW - 8 - tr.getWidth(ms), r[2] + 6, SUB, false);
        }
        if (r[3] >= 0) MediaWidget.drawCard(ctx, lx, r[3], SW, 84, mx, my);
    }

    // ---------------- clics ----------------
    private static void play(Screen scr, MinecraftClient c) {
        if (mode == 0) {
            c.setScreen(new SelectWorldScreen(scr));
            return;
        }
        ServerInfo s = current();
        if (s == null) c.setScreen(new MultiplayerScreen(scr));
        else ConnectScreen.connect(scr, c, ServerAddress.parse(s.address), s, false, null);
    }

    /** Devuelve true si el clic cayo en algun panel (para que no pase al resto del menu). */
    public static boolean click(Screen scr, int w, int h, double mx, double my) {
        try {
            TitleConfig.ensure();
            MinecraftClient c = MinecraftClient.getInstance();
            TextRenderer tr = c.textRenderer;
            int[] pl = pill(w, h);
            if (Ui.in(mx, my, pl[0], pl[1], pl[2], pl[3])) {
                c.setScreen(new TitleSettingsScreen(scr));
                return true;
            }
            int x = px(w), y = py(h);
            if (TitleConfig.panel && Ui.in(mx, my, x, y, PW, PH)) {
                int tw = (PW - 16) / 2, ty = y + 8;
                for (int i = 0; i < 2; i++) {
                    if (Ui.in(mx, my, x + 8 + i * tw, ty, tw, 16)) {
                        mode = i;
                        return true;
                    }
                }
                if (Ui.in(mx, my, x + 8, y + 70, PW - 16, 22)) {
                    play(scr, c);
                    return true;
                }
                int rx = x + 8 + tr.getWidth("Recientes") + 6, ry = y + 104;
                int n = list == null ? 0 : Math.min(3, list.size());
                for (int i = 0; i < n; i++) {
                    if (Ui.in(mx, my, rx + i * 19, ry, 16, 16)) {
                        cur = i;
                        mode = 1;
                        return true;
                    }
                }
                String all = "Todos " + (list == null ? 0 : list.size()) + " >";
                int aw = tr.getWidth(all) + 12;
                if (Ui.in(mx, my, x + PW - 8 - aw, ry, aw, 16)) {
                    c.setScreen(new MultiplayerScreen(scr));
                    return true;
                }
                return true;
            }
            int[] r = rows(h);
            if (r[3] >= 0 && MediaWidget.clickCard(10, r[3], SW, 84, mx, my)) return true;
            int[] hs = {26, 18, 20};
            for (int i = 0; i < 3; i++) if (r[i] >= 0 && Ui.in(mx, my, 10, r[i], SW, hs[i])) return true;
            return false;
        } catch (Throwable t) {
            return false;
        }
    }
}
