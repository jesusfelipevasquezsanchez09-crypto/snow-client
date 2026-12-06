package cc.snow.cosmetics.ui;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class Hud {
    public record Widget(String id, String name, float fx, float fy) {
    }

    public static final List<Widget> WIDGETS = List.of(
            new Widget("fps-display", "FPS", 0.012f, 0.02f),
            new Widget("cps-counter", "CPS", 0.012f, 0.09f),
            new Widget("ping", "Ping", 0.012f, 0.16f),
            new Widget("keystrokes", "Teclas", 0.012f, 0.62f),
            new Widget("armor-status", "Armadura", 0.86f, 0.38f),
            new Widget("server-address", "Servidor", 0.40f, 0.012f),
            new Widget("direction-hud", "Dirección", 0.46f, 0.075f),
            new Widget("saturation", "Saturación", 0.78f, 0.02f),
            new Widget("potion-effects", "Efectos de poción", 0.012f, 0.30f),
            new Widget("combo-counter", "Combo", 0.46f, 0.55f),
            new Widget("reach-display", "Reach", 0.46f, 0.61f),
            new Widget("health-indicator", "Salud", 0.78f, 0.075f),
            new Widget("toggle-sprint", "Sprint", 0.012f, 0.55f),
            new Widget("inventory-hud", "Inventario", 0.80f, 0.80f),
            new Widget("media-player", "Media Player", 0.40f, 0.90f),
            new Widget("coordinates", "Coordenadas", 0.012f, 0.23f),
            new Widget("biome-display", "Bioma", 0.012f, 0.30f),
            new Widget("day-counter", "Día", 0.46f, 0.02f),
            new Widget("light-level", "Luz", 0.012f, 0.37f),
            new Widget("memory-usage", "Memoria", 0.86f, 0.90f),
            new Widget("player-count", "Jugadores", 0.86f, 0.02f),
            new Widget("real-clock", "Reloj", 0.86f, 0.09f),
            new Widget("speedometer", "Velocidad", 0.012f, 0.90f),
            new Widget("tps-display", "TPS", 0.012f, 0.44f),
            new Widget("xp-display", "Experiencia", 0.86f, 0.83f),
            new Widget("item-counter", "Contador de ítems", 0.86f, 0.76f),
            new Widget("item-info", "Ítem en mano", 0.46f, 0.80f),
            new Widget("breath-indicator", "Aire", 0.46f, 0.74f),
            new Widget("kill-counter", "Eliminaciones", 0.86f, 0.16f),
            new Widget("pearl-cooldown", "Recarga de perla", 0.46f, 0.68f),
            new Widget("gapple-cooldown", "Recarga de manzana", 0.46f, 0.62f),
            new Widget("target-hud", "Rival", 0.62f, 0.45f),
            new Widget("fps-graph", "Gráfica de FPS", 0.012f, 0.80f),
            new Widget("toggle-sneak", "Agachado", 0.012f, 0.86f),
            new Widget("minimap", "Minimapa", 0.84f, 0.02f),
            new Widget("lyrics", "Letras", 0.5f, 0.78f));

    public record Box(int x, int y, int w, int h) {
    }

    public static Map<String, Box> LIVE = new HashMap<>();
    private static final Widget LYRICS = new Widget("lyrics", "Letras", 0.5f, 0.78f);

    public interface IconDrawer {
        void draw(int x, int y, int index);
    }

    public static IconDrawer ICONS;

    private static final String[] HEART = {"..XX.XX..", ".XXXXXXX.", "XXXXXXXXX", "XXXXXXXXX", ".XXXXXXX.", "..XXXXX..", "...XXX...", "....X...."};

    private static final int[][] HEART_RUNS = runs(HEART);

    private static int[][] runs(String[] rows) {
        int[][] out = new int[rows.length][];
        for (int r = 0; r < rows.length; r++) {
            int[] t = new int[rows[r].length() + 1];
            int n = 0;
            for (int c = 0; c < rows[r].length(); c++) {
                if (rows[r].charAt(c) != 'X') continue;
                int e = c;
                while (e < rows[r].length() && rows[r].charAt(e) == 'X') e++;
                t[n++] = c;
                t[n++] = e;
                c = e;
            }
            out[r] = java.util.Arrays.copyOf(t, n);
        }
        return out;
    }

    private static void heart(Gfx g, int x, int y, int fillCols, int on, int off) {
        for (int r = 0; r < HEART_RUNS.length; r++)
            for (int i = 0; i < HEART_RUNS[r].length; i += 2) {
                int a = HEART_RUNS[r][i], b = HEART_RUNS[r][i + 1], m = Math.max(a, Math.min(b, fillCols));
                if (m > a) g.fill(x + a, y + r, x + m, y + r + 1, on);
                if (b > m) g.fill(x + m, y + r, x + b, y + r + 1, off);
            }
    }

    private static boolean hearts() {
        return optB("saturation", "Renderizar en Corazones", true);
    }

    private static String satText(boolean sample) {
        return String.format(Locale.ROOT, "%.1f", sample ? 5.0f : HudData.saturation());
    }

    private static List<String[]> potionRows(boolean sample) {
        return sample ? List.of(new String[]{"Velocidad II", "0:42"}, new String[]{"Fuerza I", "1:10"}) : HudData.effectRows();
    }

    private static int timeColor() {
        String c = optS("potion-effects", "Color de Tiempo", "Blanco");
        return c.startsWith("Cian") ? 0xFF00F2FE : c.startsWith("Amarillo") ? 0xFFFFE066 : 0xFFFFFFFF;
    }

    private static final ArrayDeque<Long> LEFT = new ArrayDeque<>(), RIGHT = new ArrayDeque<>();
    private static boolean lastL, lastR;
    private static final String[] COMPASS = {"N", "NE", "E", "SE", "S", "SO", "O", "NO"};
    private static final String[] PIECES = {"Casco", "Peto", "Pantalón", "Botas"};

    private Hud() {
    }

    public static boolean enabled(Widget w) {
        return ClientConfig.mod(w.id()).on && cc.snow.cosmetics.Hooks.supported(w.id());
    }

    public static float[] pos(Widget w) {
        float[] p = ClientConfig.hud.get(w.id());
        return p != null ? p : new float[]{w.fx(), w.fy()};
    }

    public static void setPos(Widget w, int x, int y, int ww, int hh, int W, int H) {
        float fx = W - ww <= 0 ? 0 : Math.max(0f, Math.min(1f, x / (float) (W - ww)));
        float fy = H - hh <= 0 ? 0 : Math.max(0f, Math.min(1f, y / (float) (H - hh)));
        ClientConfig.hud.put(w.id(), new float[]{fx, fy});
    }

    public static int[] place(Widget w, int ww, int hh, int W, int H) {
        float[] p = pos(w);
        return new int[]{Math.round(p[0] * Math.max(0, W - ww)), Math.round(p[1] * Math.max(0, H - hh))};
    }

    private static String optS(String mod, String label, String def) {
        String v = ClientConfig.opt(mod, label);
        return v == null ? def : v;
    }

    private static boolean optB(String mod, String label, boolean def) {
        return "true".equals(optS(mod, label, String.valueOf(def)));
    }

    public static void sample() {
        long now = System.currentTimeMillis();
        boolean l = HudData.mouse(0), r = HudData.mouse(1);
        if (l && !lastL) LEFT.add(now);
        if (r && !lastR) RIGHT.add(now);
        lastL = l;
        lastR = r;
        while (!LEFT.isEmpty() && now - LEFT.peekFirst() > 1000) LEFT.pollFirst();
        while (!RIGHT.isEmpty() && now - RIGHT.peekFirst() > 1000) RIGHT.pollFirst();
    }

    private static final Map<String, String[]> LINES = new HashMap<>();
    private static final Map<String, String[]> SPLIT = new HashMap<>();
    private static final String[] NO_SPLIT = new String[0];
    private static long builtAt;
    private static int builtW = -1, builtH = -1;

    private static String[] lines(Widget w, boolean sample) {
        if (sample) return buildLines(w, true);
        String[] l = LINES.get(w.id());
        if (l == null) {
            l = buildLines(w, false);
            LINES.put(w.id(), l);
        }
        return l;
    }

    private static String[] buildLines(Widget w, boolean sample) {
        switch (w.id()) {
            case "fps-display":
                return new String[]{"FPS: " + (sample ? 144 : HudData.fps())};
            case "cps-counter": {
                int l = sample ? 7 : LEFT.size(), r = sample ? 3 : RIGHT.size();
                return new String[]{optB("cps-counter", "Mostrar Clic Izquierdo y Derecho", true) ? "CPS: " + l + " | " + r : "CPS: " + l};
            }
            case "ping": {
                int p = sample ? 45 : HudData.ping();
                String t = optS("ping", "Formato de Texto", "Ping: 45ms");
                return new String[]{p < 0 ? "Ping: --" : t.startsWith("Ping") ? "Ping: " + p + "ms" : p + "ms"};
            }
            case "server-address": {
                String ip = sample ? "play.snowclient.net" : HudData.server();
                if (optB("server-address", "Ocultar IP (Streamer Mode)", false)) ip = ip == null ? null : "***";
                return new String[]{ip == null ? "Un jugador" : ip};
            }
            case "saturation":
                return new String[]{String.format(Locale.ROOT, "Saturación: %.1f", sample ? 5.0f : HudData.saturation())};
            case "direction-hud": {
                float yaw = sample ? 32f : HudData.yaw();
                float h = (((yaw + 180f) % 360f) + 360f) % 360f;
                String d = COMPASS[Math.round(h / 45f) % 8];
                return new String[]{optB("direction-hud", "Mostrar Grados", true) ? d + " (" + Math.round(h) + "°)" : d};
            }
            case "armor-status": {
                boolean pct = optB("armor-status", "Mostrar Porcentaje", true), horiz = "Horizontal".equals(optS("armor-status", "Orientación", "Vertical"));
                List<String> l = new ArrayList<>();
                for (int i = 0; i < 4; i++) {
                    int v = sample ? new int[]{92, 64, 78, 100}[i] : HudData.armor(i);
                    if (v < 0) continue;
                    l.add(pct ? PIECES[i] + " " + v + "%" : PIECES[i]);
                }
                if (l.isEmpty()) l.add("Sin armadura");
                return horiz ? new String[]{String.join("  ", l)} : l.toArray(new String[0]);
            }
            case "combo-counter": {
                int c = sample ? 4 : HudData.combo();
                if (c <= 0) return new String[0];
                String t = optS("combo-counter", "Texto Personalizado", "Hits");
                return new String[]{t.equals("x") ? c + "x" : t + ": " + c};
            }
            case "reach-display": {
                double r = sample ? 2.84 : HudData.reach();
                if (r < 0) return new String[0];
                return new String[]{optS("reach-display", "Unidad", "").startsWith("Bloques") ? String.format(Locale.ROOT, "Reach: %.2fm", r) : String.format(Locale.ROOT, "Reach: %.1f", r)};
            }
            case "health-indicator": {
                float hp = sample ? 17f : HudData.health(), max = sample ? 20f : HudData.maxHealth();
                String f = optS("health-indicator", "Formato", "");
                if (f.startsWith("Porcentaje")) return new String[]{Math.round(hp * 100f / Math.max(1f, max)) + "%"};
                if (f.startsWith("Número")) return new String[]{Math.round(hp) + " HP"};
                return new String[]{String.format(Locale.ROOT, "\u2665 %.1f", hp / 2f)};
            }
            case "toggle-sprint": {
                if (!sample && !HudData.sprinting()) return new String[0];
                return optB("toggle-sprint", "Texto en Pantalla", true) ? new String[]{optS("toggle-sprint", "Texto Personalizado", "[Sprinting (Toggled)]")} : new String[0];
            }
            case "coordinates": {
                double[] p = sample ? new double[]{128.4, 64, -302.7} : HudData.pos();
                String f = optB("coordinates", "Decimales", false) ? "%.1f" : "%.0f";
                List<String> l = new ArrayList<>(List.of(String.format(Locale.ROOT, "X: " + f, Math.floor(p[0] * 10) / 10),
                        String.format(Locale.ROOT, "Y: " + f, Math.floor(p[1] * 10) / 10), String.format(Locale.ROOT, "Z: " + f, Math.floor(p[2] * 10) / 10)));
                if (optB("coordinates", "Mostrar Dirección", true)) {
                    float h = (((sample ? 32f : HudData.yaw()) + 180f) % 360f + 360f) % 360f;
                    l.add("Mirando: " + COMPASS[Math.round(h / 45f) % 8]);
                }
                return l.toArray(new String[0]);
            }
            case "biome-display":
                return new String[]{"Bioma: " + (sample ? "Llanuras" : HudData.biome())};
            case "day-counter": {
                long t = sample ? 290000 : HudData.timeOfDay();
                String d = "Día " + (t / 24000 + 1);
                if (optB("day-counter", "Mostrar Hora del Mundo", false)) {
                    long m = ((t + 6000) % 24000) * 60 / 1000;
                    d += String.format(Locale.ROOT, "  %02d:%02d", m / 60, m % 60);
                }
                return new String[]{d};
            }
            case "light-level": {
                int[] li = sample ? new int[]{7, 15} : HudData.light();
                return new String[]{"Luz: " + li[0] + (li[0] == 0 && optB("light-level", "Avisar si Aparecen Mobs", true) ? " (aparecen mobs)" : "")};
            }
            case "memory-usage": {
                Runtime r = Runtime.getRuntime();
                long used = sample ? 1843 : (r.totalMemory() - r.freeMemory()) >> 20, max = sample ? 4096 : r.maxMemory() >> 20;
                return new String[]{optS("memory-usage", "Estilo", "Porcentaje").startsWith("MB") ? "RAM: " + used + "/" + max + " MB" : "RAM: " + used * 100 / Math.max(1, max) + "%"};
            }
            case "player-count": {
                int[] pc = sample ? new int[]{23, 100} : HudData.players();
                return new String[]{"Jugadores: " + pc[0] + (pc[1] > 0 && optB("player-count", "Mostrar Máximo", true) ? "/" + pc[1] : "")};
            }
            case "real-clock": {
                boolean h12 = optS("real-clock", "Formato", "24 horas").startsWith("12"), secs = optB("real-clock", "Mostrar Segundos", false);
                String pat = (h12 ? "h:mm" : "HH:mm") + (secs ? ":ss" : "") + (h12 ? " a" : "");
                return new String[]{java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern(pat, Locale.ROOT))};
            }
            case "speedometer": {
                double v = sample ? 5.61 : cc.snow.cosmetics.mods.Stats.speed(optB("speedometer", "Solo Velocidad Horizontal", true));
                return new String[]{optS("speedometer", "Unidad", "Bloques/s").startsWith("km") ? String.format(Locale.ROOT, "%.1f km/h", v * 3.6) : String.format(Locale.ROOT, "%.2f b/s", v)};
            }
            case "tps-display": {
                float t = sample ? 19.8f : cc.snow.cosmetics.mods.Stats.tps();
                return new String[]{t < 0 ? "TPS: --" : String.format(Locale.ROOT, "TPS: %.1f", t)};
            }
            case "xp-display": {
                float[] x = sample ? new float[]{23, 0.45f, 1395} : HudData.xp();
                List<String> l = new ArrayList<>();
                l.add("Nivel " + (int) x[0] + (optB("xp-display", "Mostrar Porcentaje", false) ? " (" + Math.round(x[1] * 100) + "%)" : ""));
                if (optB("xp-display", "Mostrar Puntos Totales", true)) l.add("Puntos: " + (int) x[2]);
                return l.toArray(new String[0]);
            }
            case "item-counter": {
                String k = optS("item-counter", "Item", "Perlas");
                return new String[]{k + ": " + (sample ? 12 : HudData.count(k))};
            }
            case "item-info": {
                Object[] h = sample ? new Object[]{"Espada de diamante", 87, 1} : HudData.heldInfo();
                if (h == null) return new String[0];
                List<String> l = new ArrayList<>(List.of((String) h[0]));
                if ((int) h[1] >= 0 && optB("item-info", "Mostrar Durabilidad", true)) l.add("Durabilidad: " + h[1] + "%");
                if ((int) h[1] < 0 && optB("item-info", "Mostrar Cantidad Total", true)) l.add("Total: " + h[2]);
                return l.toArray(new String[0]);
            }
            case "kill-counter": {
                List<String> l = new ArrayList<>(List.of("Kills: " + (sample ? 5 : cc.snow.cosmetics.mods.Stats.kills)));
                if (optB("kill-counter", "Mostrar Racha", true)) l.add("Racha: " + (sample ? 3 : cc.snow.cosmetics.mods.Stats.streak));
                return l.toArray(new String[0]);
            }
            case "toggle-sneak":
                if (!optB("toggle-sneak", "Mostrar Estado en HUD", true) || (!sample && !HudData.sneaking())) return new String[0];
                return new String[]{"[Agachado (Toggled)]"};
            default:
                return null;
        }
    }

    private static int textColor(Widget w, boolean sample) {
        switch (w.id()) {
            case "biome-display":
                return optB("biome-display", "Colorear según Bioma", true) ? (sample ? 0xFF91BD59 : Gfx.mix(HudData.biomeColor(), 0xFFFFFFFF, 0.25f)) : 0xFFFFFFFF;
            case "tps-display": {
                if (!optB("tps-display", "Colorear según Lag", true)) return 0xFFFFFFFF;
                float t = sample ? 19.8f : cc.snow.cosmetics.mods.Stats.tps();
                return t < 0 ? 0xFFFFFFFF : t >= 18 ? 0xFF48FF8C : t >= 14 ? 0xFFFFE066 : 0xFFFF5560;
            }
            case "light-level":
                return !sample && HudData.light()[0] == 0 && optB("light-level", "Avisar si Aparecen Mobs", true) ? 0xFFFF5560 : 0xFFFFFFFF;
            default:
                return 0xFFFFFFFF;
        }
    }

    private static final int PAD = 4, LINE = 11;
    private static final int BG = 0xB80C121A, GLOSS = 0x16FFFFFF;

    public static void panel(Gfx g, int x, int y, int w, int h) {
        panel(g, x, y, w, h, BG);
    }

    static void panel(Gfx g, int x, int y, int w, int h, int bg) {
        if (w <= 2 || h <= 2) return;
        g.fill(x + 1, y, x + w - 1, y + h, bg);
        g.fill(x, y + 1, x + 1, y + h - 1, bg);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, bg);
        g.fill(x + 1, y, x + w - 1, y + 1, GLOSS);
    }

    private static int labelColor() {
        return Gfx.mix(ClientConfig.accent() | 0xFF000000, 0xFFFFFFFF, 0.55f) & 0x00FFFFFF | 0xB0000000;
    }

    private static String[] split(String line) {
        String[] p = SPLIT.get(line);
        if (p == null) {
            int i = line.indexOf(": ");
            p = i > 0 && i < 18 ? new String[]{line.substring(0, i), line.substring(i + 2)} : NO_SPLIT;
            if (SPLIT.size() > 512) SPLIT.clear();
            SPLIT.put(line, p);
        }
        return p == NO_SPLIT ? null : p;
    }

    private static int lineWidth(Gfx g, String line) {
        String[] p = split(line);
        return p == null ? g.width(line) : g.width(p[0]) + 4 + g.width(p[1]);
    }

    private static final Map<String, int[]> SIZES = new HashMap<>();
    private static final boolean[] KEYS = new boolean[5];

    public static int[] size(Gfx g, Widget w, boolean sample) {
        if (sample) return computeSize(g, w, true);
        int[] s = SIZES.get(w.id());
        if (s == null) {
            s = computeSize(g, w, false);
            SIZES.put(w.id(), s);
        }
        return s;
    }

    private static int[] computeSize(Gfx g, Widget w, boolean sample) {
        if (w.id().equals("keystrokes")) return new int[]{46, 30 + 14 + (optB("keystrokes", "Mostrar Barra de Espacio", true) ? 10 : 0)};
        if (w.id().equals("lyrics")) return cc.snow.cosmetics.mods.Lyrics.size(g, sample);
        if (w.id().equals("inventory-hud")) return new int[]{148, 52};
        if (w.id().equals("media-player")) return new int[]{168, 38};
        if (w.id().equals("minimap")) {
            int m = minimapSize();
            return new int[]{m, m};
        }
        if (w.id().equals("target-hud")) {
            if (!sample && HudData.target() == null) return new int[]{0, 0};
            return new int[]{124, 26 + (optB("target-hud", "Mostrar Armadura", true) ? 10 : 0) + (optB("target-hud", "Mostrar Distancia", false) ? 10 : 0)};
        }
        if (w.id().equals("fps-graph")) return new int[]{graphW() + PAD * 2, 38};
        if (w.id().equals("pearl-cooldown") || w.id().equals("gapple-cooldown")) {
            if (!sample && cooldownOf(w.id())[0] <= 0f) return new int[]{0, 0};
            return new int[]{86, 10 + (optB(w.id(), "Mostrar Barra", true) ? 6 : 0) + PAD * 2};
        }
        if (w.id().equals("breath-indicator")) {
            int[] a = HudData.air();
            if (!sample && a[0] >= a[1]) return new int[]{0, 0};
            return new int[]{86, 16 + PAD * 2};
        }
        if (w.id().equals("saturation") && hearts()) {
            int tw = optB("saturation", "Mostrar Valor Numérico", false) ? 4 + g.width(satText(sample)) : 0;
            return new int[]{81 + PAD * 2 + 1 + tw, 8 + PAD * 2};
        }
        if (w.id().equals("potion-effects")) {
            List<String[]> rows = potionRows(sample);
            if (rows.isEmpty()) return new int[]{0, 0};
            int mw = 0;
            for (String[] r : rows) mw = Math.max(mw, g.width(r[0]) + 6 + g.width(r[1]));
            return new int[]{mw + (optB("potion-effects", "Mostrar Ícono de Poción", true) ? 11 : 0) + PAD * 2 + 1, rows.size() * 11 + PAD * 2 - 1};
        }
        String[] l = lines(w, sample);
        if (l.length == 0) return new int[]{0, 0};
        int mw = 0;
        for (String s : l) mw = Math.max(mw, lineWidth(g, s));
        return new int[]{mw + PAD * 2 + 2, l.length * LINE + PAD * 2 - 3};
    }

    private static void keyBox(Gfx g, int x, int y, int w, int h, String label, boolean down) {
        panel(g, x, y, w, h, down ? Gfx.alpha(ClientConfig.accent() & 0xFFFFFF, 0xE6) : BG);
        g.text(label, x + (w - g.width(label)) / 2, y + (h - 8) / 2 + 1, down ? 0xFF0B1118 : 0xFFE6EDF5);
    }

    public static void draw(Gfx g, Widget w, int x, int y, boolean sample) {
        if (w.id().equals("lyrics")) {
            cc.snow.cosmetics.mods.Lyrics.draw(g, x, y, sample);
            return;
        }
        if (w.id().equals("keystrokes")) {
            boolean[] k = KEYS;
            for (int i = 0; i < 5; i++) k[i] = sample ? i == 0 : HudData.key(i);
            keyBox(g, x + 16, y, 14, 14, "W", k[0]);
            keyBox(g, x, y + 16, 14, 14, "A", k[1]);
            keyBox(g, x + 16, y + 16, 14, 14, "S", k[2]);
            keyBox(g, x + 32, y + 16, 14, 14, "D", k[3]);
            int yy = y + 32;
            keyBox(g, x, yy, 22, 12, "LMB", sample ? false : HudData.mouse(0));
            keyBox(g, x + 24, yy, 22, 12, "RMB", sample ? false : HudData.mouse(1));
            if (optB("keystrokes", "Mostrar Barra de Espacio", true)) keyBox(g, x, yy + 14, 46, 8, "", k[4]);
            return;
        }
        if (w.id().equals("media-player")) {
            if (!sample) return;
            panel(g, x, y, 168, 38);
            g.fill(x + 4, y + 3, x + 36, y + 35, 0x55FFFFFF);
            g.text("Canción de ejemplo", x + 41, y + 6, 0xFFFFFFFF);
            g.text("Artista", x + 41, y + 18, 0xFF9AA0A6);
            return;
        }
        if (w.id().equals("minimap")) {
            if (!sample) return;
            int m = minimapSize();
            g.fill(x, y, x + m, y + m, 0xFF3D6B35);
            g.fill(x + m / 3, y, x + m / 3 + m / 8, y + m, 0xFF3A5FCD);
            g.fill(x + m / 2 - 2, y + m / 2 - 2, x + m / 2 + 2, y + m / 2 + 2, 0xFFFFFFFF);
            frame(g, x, y, m, m);
            return;
        }
        if (w.id().equals("target-hud")) {
            Object[] t = sample ? new Object[]{"Rival_123", 14f, 20f, 12, 3.2f} : HudData.target();
            if (t == null) return;
            int[] sz = size(g, w, sample);
            int a = ClientConfig.accent();
            panel(g, x, y, sz[0], sz[1]);
            g.bold(true);
            g.text((String) t[0], x + PAD + 2, y + PAD, 0xFFFFFFFF);
            g.bold(false);
            float hp = (float) t[1], max = Math.max(1f, (float) t[2]);
            int bw = sz[0] - PAD * 2 - 4, by = y + PAD + 11;
            g.fill(x + PAD + 2, by, x + PAD + 2 + bw, by + 5, 0xFF2A1416);
            g.fill(x + PAD + 2, by, x + PAD + 2 + Math.round(bw * Math.min(1f, hp / max)), by + 5, hp / max > 0.5f ? 0xFF48FF8C : hp / max > 0.25f ? 0xFFFFE066 : 0xFFFF5560);
            String hs = String.format(Locale.ROOT, "\u2665 %.1f", hp / 2f);
            g.text(hs, x + sz[0] - PAD - g.width(hs) - 2, y + PAD, 0xFFFF7A85);
            int ly = by + 8;
            if (optB("target-hud", "Mostrar Armadura", true)) {
                g.text("Armadura: " + t[3], x + PAD + 2, ly, 0xFFB8C0CC);
                ly += 10;
            }
            if (optB("target-hud", "Mostrar Distancia", false)) g.text(String.format(Locale.ROOT, "Distancia: %.1fm", (float) t[4]), x + PAD + 2, ly, 0xFFB8C0CC);
            return;
        }
        if (w.id().equals("fps-graph")) {
            int gw = graphW(), gh = 24;
            panel(g, x, y, gw + PAD * 2, 38);
            int n = sample ? gw : Math.min(gw, cc.snow.cosmetics.mods.Stats.fpsCount), top = 1;
            int[] v = new int[n];
            int len = cc.snow.cosmetics.mods.Stats.FPS.length;
            for (int i = 0; i < n; i++) {
                v[i] = sample ? 120 + (int) (Math.sin(i * 0.4) * 30 + Math.sin(i * 1.7) * 12) : cc.snow.cosmetics.mods.Stats.FPS[(cc.snow.cosmetics.mods.Stats.fpsHead - n + i + len) % len];
                top = Math.max(top, v[i]);
            }
            int bx = x + PAD + gw - n, by = y + PAD + 9 + gh;
            for (int i = 0; i < n; i++) {
                int h = Math.max(1, v[i] * gh / top);
                g.fill(bx + i, by - h, bx + i + 1, by, Gfx.alpha(ClientConfig.accent() & 0xFFFFFF, 0xC0));
            }
            g.text("FPS " + (n > 0 ? v[n - 1] : 0) + "  máx " + top, x + PAD + 1, y + PAD - 1, 0xFFFFFFFF);
            return;
        }
        if (w.id().equals("pearl-cooldown") || w.id().equals("gapple-cooldown")) {
            float[] cd = sample ? new float[]{0.6f, 9.4f} : cooldownOf(w.id());
            if (cd[0] <= 0f) return;
            int[] sz = size(g, w, sample);
            panel(g, x, y, sz[0], sz[1]);
            g.text(w.id().equals("pearl-cooldown") ? "Perla" : "Manzana", x + PAD + 1, y + PAD, 0xFFFFFFFF);
            if (optB(w.id(), "Mostrar Segundos", true) && cd[1] >= 0) {
                String sx = String.format(Locale.ROOT, "%.1fs", cd[1]);
                g.text(sx, x + sz[0] - PAD - g.width(sx), y + PAD, 0xFFB8C0CC);
            }
            if (optB(w.id(), "Mostrar Barra", true)) {
                int bw = sz[0] - PAD * 2 - 1, by = y + PAD + 11;
                g.fill(x + PAD + 1, by, x + PAD + 1 + bw, by + 3, 0x55FFFFFF);
                g.fill(x + PAD + 1, by, x + PAD + 1 + Math.round(bw * cd[0]), by + 3, ClientConfig.accent());
            }
            return;
        }
        if (w.id().equals("breath-indicator")) {
            int[] a = sample ? new int[]{140, 300} : HudData.air();
            if (a[0] >= a[1]) return;
            int[] sz = size(g, w, sample);
            int secs = Math.max(0, a[0]) / 20;
            boolean blink = optB("breath-indicator", "Parpadear con Poco Aire", true) && secs < 3 && (System.currentTimeMillis() / 250) % 2 == 0;
            panel(g, x, y, sz[0], sz[1], blink ? 0xC0600010 : BG);
            g.text(optB("breath-indicator", "Mostrar Segundos", true) ? "Aire: " + secs + "s" : "Aire", x + PAD + 1, y + PAD, 0xFFFFFFFF);
            int bw = sz[0] - PAD * 2 - 1, by = y + PAD + 11;
            g.fill(x + PAD + 1, by, x + PAD + 1 + bw, by + 3, 0x55FFFFFF);
            g.fill(x + PAD + 1, by, x + PAD + 1 + Math.round(bw * Math.max(0, a[0]) / (float) a[1]), by + 3, 0xFF5AD0FF);
            return;
        }
        if (w.id().equals("inventory-hud")) {
            if (!sample) return;
            panel(g, x, y, 148, 52);
            for (int i = 0; i < 27; i++) g.fill(x + 2 + (i % 9) * 16, y + 2 + (i / 9) * 16, x + 16 + (i % 9) * 16, y + 16 + (i / 9) * 16, 0x33FFFFFF);
            return;
        }
        if (w.id().equals("saturation") && hearts()) {
            int[] sz = size(g, w, sample);
            panel(g, x, y, sz[0], sz[1]);
            float sat = sample ? 5.0f : HudData.saturation();
            int full = (int) (sat / 2f);
            boolean half = sat - full * 2f >= 1f;
            for (int k = 0; k < 10; k++) {
                int cols = k < full ? 9 : (k == full && half ? 5 : 0);
                heart(g, x + PAD + 1 + k * 8, y + PAD, cols, 0xFFFFD23F, 0xFF3B2F2F);
            }
            if (optB("saturation", "Mostrar Valor Numérico", false)) g.text(satText(sample), x + PAD + 1 + 81 + 4, y + PAD, 0xFFFFFFFF);
            return;
        }
        if (w.id().equals("potion-effects")) {
            List<String[]> rows = potionRows(sample);
            if (rows.isEmpty()) return;
            int[] sz = size(g, w, sample);
            boolean icon = optB("potion-effects", "Mostrar Ícono de Poción", true);
            int tc = timeColor();
            panel(g, x, y, sz[0], sz[1]);
            for (int i = 0; i < rows.size(); i++) {
                int ry = y + PAD + i * 11, tx = x + PAD + 1 + (icon ? 11 : 0);
                if (icon) {
                    if (sample || ICONS == null) g.fill(x + PAD + 1, ry, x + PAD + 10, ry + 9, i == 0 ? 0xFF5AD0FF : 0xFFE86A5A);
                    else ICONS.draw(x + PAD + 1, ry, i);
                }
                g.text(rows.get(i)[0], tx, ry + 1, 0xFFFFFFFF);
                g.text(rows.get(i)[1], tx + g.width(rows.get(i)[0]) + 6, ry + 1, tc);
            }
            return;
        }
        String[] l = lines(w, sample);
        if (l.length == 0) return;
        int[] s = size(g, w, sample);
        panel(g, x, y, s[0], s[1]);
        int tc = textColor(w, sample), lc = labelColor();
        for (int i = 0; i < l.length; i++) {
            int ty = y + PAD + i * LINE, vc = i == 0 ? tc : 0xFFFFFFFF;
            String[] p = split(l[i]);
            if (p == null) {
                g.text(l[i], x + PAD + 1, ty, vc);
                continue;
            }
            g.text(p[0], x + PAD + 1, ty, lc);
            g.text(p[1], x + PAD + 1 + g.width(p[0]) + 4, ty, vc);
        }
    }

    private static void frame(Gfx g, int x, int y, int w, int h) {
        int a = ClientConfig.accent();
        g.fill(x - 1, y - 1, x + w + 1, y, a);
        g.fill(x - 1, y + h, x + w + 1, y + h + 1, a);
        g.fill(x - 1, y, x, y + h, a);
        g.fill(x + w, y, x + w + 1, y + h, a);
    }

    public static int minimapSize() {
        return Math.round(64 * Math.max(60, Math.min(200, optN("minimap", "Tamaño", 100))) / 100f);
    }

    private static int graphW() {
        return Math.max(10, Math.min(120, optN("fps-graph", "Historial (segundos)", 30))) + 40;
    }

    private static float[] cooldownOf(String id) {
        if (id.equals("pearl-cooldown")) return cc.snow.cosmetics.mods.Stats.cooldown(0);
        float[] a = cc.snow.cosmetics.mods.Stats.cooldown(1), b = cc.snow.cosmetics.mods.Stats.cooldown(2);
        return a[0] >= b[0] ? a : b;
    }

    private static int optN(String mod, String label, int def) {
        try {
            return Integer.parseInt(optS(mod, label, String.valueOf(def)).trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public static float scale(Widget w) {
        String v = optS(w.id(), "Escala", "");
        if (v.isEmpty()) return 1f;
        try {
            return Math.max(50, Math.min(200, Integer.parseInt(v.trim()))) / 100f;
        } catch (NumberFormatException e) {
            return 1f;
        }
    }

    public static int[] screenSize(Gfx g, Widget w, boolean sample) {
        int[] s = size(g, w, sample);
        float sc = scale(w);
        return sc == 1f ? s : new int[]{Math.round(s[0] * sc), Math.round(s[1] * sc)};
    }

    public static void drawAt(Gfx g, Widget w, int x, int y, boolean sample) {
        float sc = scale(w);
        if (sc == 1f) {
            draw(g, w, x, y, sample);
            return;
        }
        g.push(x, y, sc);
        draw(g, w, 0, 0, sample);
        g.pop();
    }

    public static Map<String, Box> layout(Gfx g, int W, int H, boolean sample) {
        Map<String, Box> out = new LinkedHashMap<>();
        Map<String, Integer> stack = new HashMap<>();
        final int M = 4;
        for (Widget w : WIDGETS) {
            if (!enabled(w)) continue;
            int[] s = screenSize(g, w, sample);
            String a = ClientConfig.hud.containsKey(w.id()) ? "" : optS(w.id(), "Posición", "");
            int off = stack.getOrDefault(a, 0), x, y;
            switch (a) {
                case "Arriba Izquierda" -> { x = M; y = M + off; }
                case "Arriba Centro" -> { x = (W - s[0]) / 2; y = M + off; }
                case "Arriba Derecha", "Derecha Arriba" -> { x = W - s[0] - M; y = M + off; }
                case "Izquierda Centro" -> { x = M; y = (H - s[1]) / 2 + off; }
                case "Abajo Izquierda" -> { x = M; y = H - s[1] - M - off; }
                case "Abajo Derecha" -> { x = W - s[0] - M; y = H - s[1] - M - off; }
                case "Abajo Centro" -> { x = (W - s[0]) / 2; y = H - 62 - s[1] - off; }
                case "Centro" -> { x = (W - s[0]) / 2; y = H / 2 + 16 + off; }
                case "Centro Derecha" -> { x = W / 2 + 26; y = H / 2 - 18 + off; }
                case "Centro Izquierda" -> { x = W / 2 - 26 - s[0]; y = H / 2 - 18 + off; }
                default -> {
                    int[] p = place(w, s[0], s[1], W, H);
                    x = p[0];
                    y = p[1];
                    a = "";
                }
            }
            if (!a.isEmpty() && s[1] > 0) stack.put(a, off + s[1] + 2);
            out.put(w.id(), new Box(x, y, s[0], s[1]));
        }
        return out;
    }

    public static volatile long hudNs, hudFrames, hudFills;

    public static void drawLive(Gfx g, int W, int H) {
        long t0 = System.nanoTime();
        long f0 = Gfx.fills;
        sample();
        if (enabled(LYRICS)) {
            cc.snow.cosmetics.mods.Lyrics.drawWorld(g, W, H);
        }
        long now = System.nanoTime();
        if (now - builtAt >= 50_000_000L || W != builtW || H != builtH) {
            LINES.clear();
            SIZES.clear();
            builtAt = now;
            builtW = W;
            builtH = H;
            LIVE = layout(g, W, H, false);
        }
        for (Widget w : WIDGETS) {
            Box b = LIVE.get(w.id());
            if (b == null || b.w() <= 0 || w.id().equals("inventory-hud") || w.id().equals("media-player") || w.id().equals("potion-effects") || w.id().equals("minimap")) continue;
            drawAt(g, w, b.x(), b.y(), false);
        }
        hudNs += System.nanoTime() - t0;
        hudFills += Gfx.fills - f0;
        hudFrames++;
    }
}
