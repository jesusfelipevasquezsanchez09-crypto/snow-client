package cc.snow.cosmetics.ui;

import cc.snow.cosmetics.Config;
import cc.snow.cosmetics.EmoteWheelScreen;
import cc.snow.cosmetics.SnowMenuScreen;
import cc.snow.cosmetics.V;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class SnowScreens {
    private static final Identifier LOGO = Identifier.of("snow_cosmetics", "textures/gui/snow_logo.png");

    // ---- Tema de Snow Client (mod snow_menu_anim): panel a la izquierda, fondo gif y boton "Temas" ----
    private static int panelW;
    private static Boolean newTitle;
    private static boolean tsTried;
    private static java.lang.reflect.Method tsBg, tsPanelM, tsRowM, tsOpenM, tsBeginM;

    private static boolean newTitleOk() {
        if (newTitle == null) {
            try {
                newTitle = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("snow_menu_anim");
            } catch (Throwable t) {
                newTitle = false;
            }
        }
        return newTitle;
    }

    private static void tsInit() {
        if (tsTried) return;
        tsTried = true;
        try {
            Class<?> k = Class.forName("cc.snow.menuanim.TitleStyle");
            tsBg = k.getMethod("background", net.minecraft.client.gui.DrawContext.class, int.class, int.class, int.class, int.class);
            tsBeginM = k.getMethod("begin");
            tsPanelM = k.getMethod("panel", net.minecraft.client.gui.DrawContext.class, int.class, int.class, int.class, int.class, int.class, int.class);
            tsRowM = k.getMethod("row", net.minecraft.client.gui.DrawContext.class, int.class, int.class, int.class, int.class, String.class, int.class, boolean.class);
            tsOpenM = k.getMethod("openThemes", Screen.class);
        } catch (Throwable ignored) {
        }
    }

    private static void tsBegin() {
        try {
            tsInit();
            if (tsBeginM != null) tsBeginM.invoke(null);
        } catch (Throwable ignored) {
        }
    }

    private static boolean tsBackground(Gfx g, int w, int h, int mx, int my) {
        try {
            tsInit();
            return tsBg != null && Boolean.TRUE.equals(tsBg.invoke(null, g.ctx(), w, h, mx, my));
        } catch (Throwable t) {
            return false;
        }
    }

    private static void tsPanel(Gfx g, int w, int h, int logoX, int logoY, int logoW) {
        try {
            tsInit();
            if (tsPanelM != null) tsPanelM.invoke(null, g.ctx(), w, h, panelW, logoX, logoY, logoW);
        } catch (Throwable ignored) {
        }
    }

    private static boolean tsRow(Gfx g, int x1, int y1, int x2, int y2, String label, int kind, boolean hov) {
        try {
            tsInit();
            if (tsRowM == null) return false;
            tsRowM.invoke(null, g.ctx(), x1, y1, x2, y2, label, kind, hov);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static void tsOpen(Screen parent) {
        try {
            tsInit();
            if (tsOpenM != null) tsOpenM.invoke(null, parent);
        } catch (Throwable ignored) {
        }
    }
    private static final int TXT = 0xFFE6EDF5, SUB = 0xFF8B9BB0, BG = 0xFF0F1722, BG_H = 0xFF182536, LINE = 0xFF243246,
            LINE_H = 0xFF5FB8E6, ACC1 = 0xFF55C8F5, ACC2 = 0xFF1C5F96, ACC_LINE = 0xFF9BE0FF, QUIT = 0xFF7FD3FF;

    private enum Kind { MAIN, ACCENT, SMALL, TOOL, QUIT, EXTRA }

    private record Item(ClickableWidget w, Kind kind, String icon, String label) {
    }

    private static final Map<Screen, List<Item>> LAYOUT = new java.util.WeakHashMap<>();
    private static float F = 1f;
    private static Boolean on;
    private static long checked;

    private SnowScreens() {
    }

    public static boolean enabled() {
        long now = System.currentTimeMillis();
        if (on == null || now - checked > 5000) {
            checked = now;
            try {
                Path f = Config.dir().resolve("snow-menu.json");
                on = Files.exists(f) && Files.readString(f).replace(" ", "").contains("\"ui\":true");
            } catch (Exception e) {
                on = false;
            }
        }
        return on;
    }

    public static boolean handles(Screen s) {
        return enabled() && (s instanceof TitleScreen || s instanceof GameMenuScreen);
    }

    private static String key(ClickableWidget w) {
        Text m = w.getMessage();
        if (m.getContent() instanceof TranslatableTextContent t) return t.getKey();
        return m.getString();
    }

    private static ButtonWidget button(String label, ButtonWidget.PressAction a) {
        return cc.snow.cosmetics.Buttons.make(label, a);
    }

    private static void open(File f) {
        try {
            f.mkdirs();
            Util.getOperatingSystem().open(f.toURI());
        } catch (Exception ignored) {
        }
    }

    public static void init(MinecraftClient c, Screen s, int w, int h) {
        if (!handles(s)) return;
        boolean title = s instanceof TitleScreen;
        final boolean fancy = title && newTitleOk();
        if (!fancy) panelW = 0;
        else tsBegin();
        List<ClickableWidget> btns = Screens.getButtons(s);
        Map<String, ClickableWidget> by = new HashMap<>();
        List<ClickableWidget> unknown = new ArrayList<>();
        for (ClickableWidget b : btns) {
            if (!b.visible) continue;
            String k = key(b);
            if (k.equals("title.credits") || k.equals("menu.game") || b.getMessage().getString().contains("Mojang")) {
                b.visible = false;
                continue;
            }
            if (by.containsKey(k)) unknown.add(b);
            else by.put(k, b);
        }
        if (!title && !by.containsKey("menu.returnToGame")) return;
        List<Item> items = new ArrayList<>();
        List<ClickableWidget> used = new ArrayList<>();
        java.util.function.BiFunction<String, ButtonWidget, ButtonWidget> add = (k, b) -> {
            btns.add(b);
            return b;
        };
        java.util.function.Function<String[], ClickableWidget> pick = keys -> {
            for (String k : keys) {
                ClickableWidget b = by.get(k);
                if (b != null) {
                    used.add(b);
                    return b;
                }
            }
            return null;
        };

        List<Item> column = new ArrayList<>(), small = new ArrayList<>(), tools = new ArrayList<>();
        Item quit = null;
        if (title) {
            ClickableWidget sp = pick.apply(new String[]{"menu.singleplayer"}), mp = pick.apply(new String[]{"menu.multiplayer"});
            if (sp != null) column.add(new Item(sp, Kind.MAIN, "user", "Un jugador"));
            if (mp != null) column.add(new Item(mp, Kind.MAIN, "users", "Multijugador"));
            column.add(new Item(add.apply("partners", button("Servidores Asociados", b -> c.setScreen(new MultiplayerScreen(s)))), Kind.MAIN, "star", "Servidores Asociados"));
            column.add(new Item(add.apply("cos", button("Cosméticos", b -> c.setScreen(new SnowMenuScreen(s, "cosmetics")))), Kind.MAIN, "shirt", "Cosméticos"));
            column.add(new Item(add.apply("shop", button("TIENDA", b -> c.setScreen(new SnowMenuScreen(s, "cosmetics")))), Kind.ACCENT, "store", "TIENDA"));
            if (newTitleOk()) column.add(new Item(add.apply("themes", button("Temas", b -> tsOpen(s))), Kind.MAIN, "snowflake", "Temas"));
            ClickableWidget q = pick.apply(new String[]{"menu.quit"});
            if (q != null) quit = new Item(q, Kind.QUIT, "power-off", "SALIR DEL JUEGO");
            tools.add(new Item(add.apply("menu", button("Snow Menu", b -> c.setScreen(new SnowMenuScreen(s)))), Kind.TOOL, "snowflake", "Snow Menu"));
            ClickableWidget o = pick.apply(new String[]{"menu.options"});
            if (o != null) tools.add(new Item(o, Kind.TOOL, "gear", "Opciones"));
            ClickableWidget mods = pick.apply(new String[]{"modmenu.title"});
            if (mods != null) tools.add(new Item(mods, Kind.TOOL, "list", "Mods"));
            ClickableWidget lang = pick.apply(new String[]{"narrator.button.language", "options.language", "options.language.title"});
            if (lang != null) tools.add(new Item(lang, Kind.TOOL, "language", "Idioma"));
            ClickableWidget acc = pick.apply(new String[]{"narrator.button.accessibility", "options.accessibility", "options.accessibility.title"});
            if (acc != null) tools.add(new Item(acc, Kind.TOOL, "universal-access", "Accesibilidad"));
            tools.add(new Item(add.apply("folder", button("Carpeta", b -> open(c.runDirectory))), Kind.TOOL, "folder-open", "Carpeta de Minecraft"));
            ClickableWidget realms = pick.apply(new String[]{"menu.online"});
            if (realms != null) realms.visible = false;
        } else {
            ClickableWidget back = pick.apply(new String[]{"menu.returnToGame"});
            if (back != null) column.add(new Item(back, Kind.MAIN, "chevron-left", "Volver al juego"));
            column.add(new Item(add.apply("cfg", button("Configuración de Snow", b -> c.setScreen(new SnowMenuScreen(s)))), Kind.MAIN, "snowflake", "Configuración de Snow"));
            column.add(new Item(add.apply("shop", button("TIENDA", b -> c.setScreen(new SnowMenuScreen(s, "cosmetics")))), Kind.ACCENT, "store", "TIENDA"));
            column.add(new Item(add.apply("mods", button("Mod Menu", b -> c.setScreen(new SnowMenuScreen(s, "mods")))), Kind.MAIN, "list", "Mod Menu"));
            ClickableWidget o = pick.apply(new String[]{"menu.options"});
            if (o != null) column.add(new Item(o, Kind.MAIN, "gear", "Opciones"));
            ClickableWidget dc = pick.apply(new String[]{"menu.disconnect", "menu.returnToMenu"});
            if (dc != null) column.add(new Item(dc, Kind.MAIN, "right-from-bracket", "Desconectarse"));
            ClickableWidget adv = pick.apply(new String[]{"gui.advancements"}), st = pick.apply(new String[]{"gui.stats"}),
                    lan = pick.apply(new String[]{"menu.shareToLan"}), rep = pick.apply(new String[]{"menu.playerReporting"});
            if (adv != null) small.add(new Item(adv, Kind.SMALL, "trophy", "Progresos"));
            if (st != null) small.add(new Item(st, Kind.SMALL, "chart-simple", "Estadísticas"));
            if (lan != null) small.add(new Item(lan, Kind.SMALL, "network-wired", "Abrir en LAN"));
            if (rep != null) small.add(new Item(rep, Kind.SMALL, "triangle-exclamation", "Denunciar jugador"));
            small.add(new Item(add.apply("folder", button("Carpeta de Minecraft", b -> open(c.runDirectory))), Kind.SMALL, "folder-open", "Carpeta de Minecraft"));
            tools.add(new Item(add.apply("cos", button("Cosméticos", b -> c.setScreen(new SnowMenuScreen(s, "cosmetics")))), Kind.TOOL, "shirt", "Cosméticos"));
            tools.add(new Item(add.apply("emo", button("Emotes", b -> c.setScreen(new EmoteWheelScreen(-1)))), Kind.TOOL, "face-smile", "Emotes"));
            tools.add(new Item(add.apply("shots", button("Capturas", b -> open(new File(c.runDirectory, "screenshots")))), Kind.TOOL, "images", "Capturas"));
            tools.add(new Item(add.apply("snow", button("Snow Menu", b -> c.setScreen(new SnowMenuScreen(s, "settings")))), Kind.TOOL, "snowflake", "Ajustes de Snow"));
            for (String k : new String[]{"menu.sendFeedback", "menu.reportBugs", "menu.feedback", "menu.server_links"}) {
                ClickableWidget b = by.get(k);
                if (b != null) {
                    b.visible = false;
                    used.add(b);
                }
            }
        }
        for (ClickableWidget b : by.values()) if (!used.contains(b) && b.visible) unknown.add(b);

        double gs = c.getWindow().getScaleFactor();
        float f = 1f;
        int colW = 0, bh = 0, gap = 0, logoW = 0, logoH = 0, colH = 0;
        for (float cand : new float[]{(float) ((gs + 1) / gs), 1f}) {
            f = cand;
            colW = Math.min(Math.round(150 * f), w - 40);
            bh = Math.round(20 * f);
            gap = Math.round(5 * f);
            logoW = Math.min(Math.round((title ? 170 : 140) * f), w - 60);
            logoH = logoW * 191 / 512;
            colH = column.size() * bh + (column.size() - 1) * gap;
            if (logoH + 10 + colH + 34 + Math.round((title ? 50 : 34) * f) <= h) break;
        }
        F = f;
        int tb = Math.round(22 * f), sbh = Math.round(20 * f);
        int top = Math.max(34, (h - (logoH + 10 + colH)) / 2 - (title ? 14 : 4));
        int y = top + logoH + 10, x = (w - colW) / 2;
        for (Item it : column) {
            place(it.w, x, y, colW, bh);
            y += bh + gap;
        }
        if (quit != null) place(quit.w, (w - Math.round(120 * f)) / 2, h - 24 - bh, Math.round(120 * f), bh);
        int tx = w - 8;
        for (int i = tools.size() - 1; i >= 0; i--) {
            tx -= tb;
            place(tools.get(i).w, tx, 8, tb, tb - 2);
        }
        int sx = w - 8, sy = h - 6 - sbh;
        for (int i = small.size() - 1; i >= 0; i--) {
            Item it = small.get(i);
            int bw = Math.round(Math.max(52, c.textRenderer.getWidth(it.label) + 14) * f);
            sx -= bw;
            place(it.w, sx, sy, bw, sbh);
            sx -= 4;
        }
        int ey = h - 6 - sbh;
        for (ClickableWidget b : unknown) {
            String lbl = b.getMessage().getString();
            if (lbl.isEmpty()) continue;
            place(b, 8, ey, Math.round(Math.max(60, c.textRenderer.getWidth(lbl) + 14) * f), sbh);
            items.add(new Item(b, Kind.EXTRA, null, lbl));
            ey -= sbh + 4;
        }
        int tLogoX = 0, tLogoY = 0, tLogoW = 0;
        if (fancy) {
            panelW = Math.min(Math.round(210 * f), w / 2);
            tLogoW = panelW - Math.round(36 * f);
            int tLogoH = tLogoW * 192 / 512;
            tLogoX = (panelW - tLogoW) / 2;
            tLogoY = Math.round(20 * f);
            int rowTop = tLogoY + tLogoH + Math.round(34 * f);
            int rowH = Math.max(18, Math.min(Math.round(30 * f), (h - rowTop - 12 - Math.round(16 * f)) / Math.max(1, column.size() + 1)));
            int ry = rowTop;
            for (Item it : column) {
                place(it.w, 0, ry, panelW, rowH);
                ry += rowH;
            }
            if (quit != null) place(quit.w, 0, h - rowH - Math.round(16 * f), panelW, rowH);
        }
        items.addAll(column);
        items.addAll(small);
        items.addAll(tools);
        if (quit != null) items.add(quit);
        for (Item it : items) it.w.setMessage(Text.empty());
        LAYOUT.put(s, items);
        final int logoX = fancy ? tLogoX : (w - logoW) / 2, logoY = fancy ? tLogoY : top - logoH * 32 / 191, logoWf = fancy ? tLogoW : logoW, toolsX = tx;
        ScreenEvents.afterRender(s).register((sc, ctx, mx, my, d) -> render(sc, new Gfx(ctx, c.textRenderer), c, mx, my, title, logoX, logoY, logoWf, toolsX));
    }

    private static void place(ClickableWidget b, int x, int y, int width, int height) {
        V.place(b, x, y, width);
        try {
            ((cc.snow.cosmetics.mixin.WidgetSizeAccessor) b).snow$setHeight(height);
        } catch (Throwable ignored) {
        }
    }

    private static void round(Gfx g, int x1, int y1, int x2, int y2, int col) {
        g.fill(x1 + 1, y1, x2 - 1, y2, col);
        g.fill(x1, y1 + 1, x1 + 1, y2 - 1, col);
        g.fill(x2 - 1, y1 + 1, x2, y2 - 1, col);
    }

    private static void box(Gfx g, int x1, int y1, int x2, int y2, int bg, int line) {
        round(g, x1, y1, x2, y2, line);
        round(g, x1 + 1, y1 + 1, x2 - 1, y2 - 1, bg);
    }

    private static void render(Screen s, Gfx g, MinecraftClient c, int mx, int my, boolean title, int logoX, int logoY, int logoW, int toolsX) {
        List<Item> items = LAYOUT.get(s);
        if (items == null) return;
        int w = s.width, h = s.height;
        boolean fancy = title && panelW > 0;
        if (fancy) {
            if (!tsBackground(g, w, h, mx, my)) g.fill(0, 0, w, h, 0xD007101A);
            tsPanel(g, w, h, logoX, logoY, logoW);
        } else {
            g.fill(0, 0, w, h, title ? 0xD007101A : 0xB807101A);
            g.tex(LOGO, logoX, logoY, logoW, 512, 256);
        }

        for (Item it : items) {
            ClickableWidget b = it.w;
            if (!b.visible) continue;
            int x1 = V.wx(b), y1 = V.wy(b), x2 = x1 + b.getWidth(), y2 = y1 + b.getHeight();
            boolean hov = mx >= x1 && mx < x2 && my >= y1 && my < y2 && b.active;
            if (fancy && (it.kind == Kind.MAIN || it.kind == Kind.ACCENT || it.kind == Kind.QUIT)
                    && tsRow(g, x1, y1, x2, y2, it.label, it.kind == Kind.ACCENT ? 1 : it.kind == Kind.QUIT ? 2 : 0, hov)) continue;
            switch (it.kind) {
                case ACCENT -> {
                    round(g, x1, y1, x2, y2, hov ? 0xFFC9F0FF : ACC_LINE);
                    for (int x = x1 + 1; x < x2 - 1; x += 2)
                        g.fill(x, y1 + 1, Math.min(x + 2, x2 - 1), y2 - 1, Gfx.mix(hov ? 0xFF7AD6FA : ACC1, ACC2, (x - x1) / (float) (x2 - x1)));
                    label(g, it, x1, y1, x2, y2, 0xFFFFFFFF, true);
                }
                case MAIN -> {
                    box(g, x1, y1, x2, y2, hov ? BG_H : BG, hov ? LINE_H : LINE);
                    label(g, it, x1, y1, x2, y2, b.active ? TXT : SUB, true);
                }
                case QUIT -> {
                    box(g, x1, y1, x2, y2, hov ? 0xFF173E5E : 0xFF102A42, hov ? QUIT : 0xFF2B5A80);
                    label(g, it, x1, y1, x2, y2, QUIT, true);
                }
                case SMALL, EXTRA -> {
                    box(g, x1, y1, x2, y2, hov ? BG_H : BG, hov ? LINE_H : LINE);
                    g.small(true);
                    String t = it.label;
                    zoomed(g, (x1 + x2) / 2, (y1 + y2) / 2, () -> g.text(t, -g.width(t) / 2, -3, hov ? TXT : SUB));
                    g.small(false);
                }
                case TOOL -> {
                    box(g, x1, y1, x2 - 2, y2, hov ? BG_H : BG, hov ? LINE_H : LINE);
                    zoomed(g, (x1 + x2 - 2) / 2, (y1 + y2) / 2, () -> Icons.draw(g, it.icon, 0, 0, 1, hov ? 0xFFFFFFFF : 0xFFC9D6E3));
                    if (hov) {
                        int tw = g.width(it.label) + 10, tx1 = Math.min(w - 4 - tw, Math.max(4, (x1 + x2) / 2 - tw / 2));
                        box(g, tx1, y2 + 6, tx1 + tw, y2 + 20, 0xF00B111A, LINE);
                        g.text(it.label, tx1 + 5, y2 + 9, TXT);
                    }
                }
            }
        }
        String name = c.getSession() != null ? c.getSession().getUsername() : "";
        if (!name.isEmpty()) {
            g.bold(true);
            int nw = Math.round((g.width(name) + 30) * F), nh = Math.round(22 * F) - 2, nx2 = toolsX - 4, nx1 = nx2 - nw;
            box(g, nx1, 8, nx2, 8 + nh, BG, LINE);
            zoomed(g, nx1, 8 + nh / 2, () -> {
                Icons.draw(g, "user", 12, 0, 1, ACC1);
                g.text(name, 22, -4, TXT);
            });
            g.bold(false);
        }
        if (title && !fancy) {
            String v = "Snow Client · Minecraft " + c.getGameVersion();
            g.small(true);
            g.text(v, (w - g.width(v)) / 2, h - 14, SUB);
            g.small(false);
        }
    }

    private static void zoomed(Gfx g, int x, int y, Runnable draw) {
        g.push(x, y, F);
        Gfx.zoom = F;
        draw.run();
        Gfx.zoom = 1f;
        g.pop();
    }

    private static void label(Gfx g, Item it, int x1, int y1, int x2, int y2, int col, boolean bold) {
        g.bold(bold);
        String t = it.label;
        int tw = g.width(t), iw = it.icon != null ? 14 : 0, tx = -(tw + iw) / 2;
        zoomed(g, (x1 + x2) / 2, (y1 + y2) / 2, () -> {
            if (it.icon != null) Icons.draw(g, it.icon, tx + 5, 0, 1, col);
            g.text(t, tx + iw, -4, col);
        });
        g.bold(false);
    }
}
