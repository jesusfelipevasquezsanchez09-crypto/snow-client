package cc.snow.cosmetics.mods;

import cc.snow.cosmetics.SnowCosmetics;
import cc.snow.cosmetics.ui.Gfx;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Lyrics {
    private Lyrics() {
    }

    private record Line(long ms, String text) {
    }

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).followRedirects(HttpClient.Redirect.NORMAL).build();
    private static final Map<String, List<Line>> CACHE = new HashMap<>();
    private static volatile String key = "";
    private static volatile List<Line> lines = List.of();
    private static volatile String state = "";
    private static String clockKey = "";
    private static long clockStart, pausedAt;

    private static final Pattern TAG = Pattern.compile("\\[(\\d+):(\\d+)(?:[.:](\\d+))?]");
    private static final Pattern JUNK = Pattern.compile("(?i)\\s*[\\(\\[](official|video|audio|lyric|letra|music|visualizer|hd|4k|remaster|live|en vivo|prod)[^\\)\\]]*[\\)\\]]");

    private static final class Opts {
        long at;
        String mode, anim, style;
        boolean glow, notes, next, title, bg, screen;
        int offset, accent;
        float worldSize;
        Identifier font;
    }

    private static Opts OP;

    private static Opts op() {
        long n = System.currentTimeMillis();
        Opts o = OP;
        if (o != null && n - o.at < 250) return o;
        o = new Opts();
        o.at = n;
        o.mode = O.s("lyrics", "Modo");
        o.anim = O.s("lyrics", "Animación");
        o.style = O.s("lyrics", "Color");
        o.glow = O.b("lyrics", "Brillo");
        o.notes = O.b("lyrics", "Notas Musicales");
        o.next = O.b("lyrics", "Mostrar Línea Siguiente");
        o.title = O.b("lyrics", "Mostrar Título");
        o.bg = O.b("lyrics", "Fondo");
        o.offset = O.n("lyrics", "Ajuste de Tiempo (ms)", 0);
        o.worldSize = Math.max(50, Math.min(200, O.n("lyrics", "Tamaño en el Mundo", 100))) / 100f;
        o.font = fontOf(O.s("lyrics", "Fuente"));
        o.accent = cc.snow.cosmetics.ui.ClientConfig.accent() | 0xFF000000;
        o.screen = o.mode.startsWith("Pantalla");
        OP = o;
        return o;
    }

    private static String songT, songA;
    private static String[] songV;

    private static String[] song() {
        String rt = Media.title, ra = Media.artist;
        if (java.util.Objects.equals(rt, songT) && java.util.Objects.equals(ra, songA)) return songV;
        songT = rt;
        songA = ra;
        return songV = clean(rt, ra);
    }

    private static final Pattern P_SITE = Pattern.compile("(?i)\\s*-\\s*(youtube|youtube music|spotify)$");
    private static final Pattern P_TOPIC = Pattern.compile("(?i)\\s*-\\s*topic$");
    private static final Pattern P_VEVO = Pattern.compile("(?i)vevo$");
    private static final Pattern P_FEAT = Pattern.compile("(?i)\\s*\\(?(ft\\.|feat\\.?)\\s.*$");

    private static String[] clean(String rt, String ra) {
        String t = rt == null ? "" : rt.trim(), a = ra == null ? "" : ra.trim();
        if (t.isEmpty()) return null;
        t = P_SITE.matcher(t).replaceAll("");
        a = P_VEVO.matcher(P_TOPIC.matcher(a).replaceAll("")).replaceAll("").trim();
        int dash = t.indexOf(" - ");
        if (dash > 0 && (a.isEmpty() || t.toLowerCase().startsWith(a.toLowerCase()) || a.toLowerCase().contains("records"))) {
            a = t.substring(0, dash).trim();
            t = t.substring(dash + 3).trim();
        }
        t = P_FEAT.matcher(JUNK.matcher(t).replaceAll("")).replaceAll("").trim();
        return new String[]{t, a};
    }

    private static long now() {
        boolean playing = "Playing".equals(Media.status);
        long ms;
        if (Media.durMs > 0 && Media.posAt > 0) {
            ms = Media.posMs + (playing ? Math.max(0, System.currentTimeMillis() - Media.posAt) : 0);
        } else {
            long n = System.currentTimeMillis();
            if (!playing && pausedAt == 0) pausedAt = n;
            if (playing && pausedAt != 0) {
                clockStart += n - pausedAt;
                pausedAt = 0;
            }
            ms = (pausedAt != 0 ? pausedAt : n) - clockStart;
        }
        return ms + op().offset;
    }

    private static void tickImpl() {
        Media.start();
        String[] s = song();
        String k = s == null ? "" : (s[0] + "\u0001" + s[1]).toLowerCase();
        if (!k.equals(clockKey)) {
            clockKey = k;
            clockStart = System.currentTimeMillis();
            pausedAt = 0;
        }
        if (k.equals(key)) return;
        key = k;
        lines = List.of();
        if (s == null || s[0].isEmpty()) {
            state = "";
            return;
        }
        List<Line> c = CACHE.get(k);
        if (c != null) {
            lines = c;
            state = c.isEmpty() ? "sin letra" : "";
            return;
        }
        state = "buscando";
        final String want = k;
        Thread t = new Thread(() -> {
            List<Line> got = fetch(s[0], s[1], Media.durMs / 1000);
            synchronized (CACHE) {
                CACHE.put(want, got);
                if (CACHE.size() > 80) CACHE.clear();
            }
            SnowCosmetics.LOG.info("Letras: «{}» de «{}» -> {} líneas", s[0], s[1], got.size());
            if (want.equals(key)) {
                lines = got;
                state = got.isEmpty() ? "sin letra" : "";
            }
        }, "snow-lyrics");
        t.setDaemon(true);
        t.start();
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static String get(String url) throws Exception {
        HttpRequest r = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8))
                .header("User-Agent", "SnowClient (https://snowmc.us)").GET().build();
        HttpResponse<String> res = HTTP.send(r, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return res.statusCode() == 200 ? res.body() : null;
    }

    private static List<Line> fetch(String title, String artist, long durS) {
        try {
            String body = null;
            if (!artist.isEmpty()) body = get("https://lrclib.net/api/get?track_name=" + enc(title) + "&artist_name=" + enc(artist) + (durS > 0 ? "&duration=" + durS : ""));
            if (body != null) {
                List<Line> l = parse(JsonParser.parseString(body).getAsJsonObject());
                if (!l.isEmpty()) return l;
            }
            String s = get("https://lrclib.net/api/search?q=" + enc((artist + " " + title).trim()));
            if (s == null) return List.of();
            JsonArray a = JsonParser.parseString(s).getAsJsonArray();
            JsonObject best = null;
            String nt = norm(title), na = norm(artist);
            for (JsonElement e : a) {
                JsonObject o = e.getAsJsonObject();
                if (!o.has("syncedLyrics") || o.get("syncedLyrics").isJsonNull()) continue;
                String rt = norm(str(o, "trackName")), ra = norm(str(o, "artistName"));
                if (rt.isEmpty() || !(rt.contains(nt) || nt.contains(rt))) continue;
                if (!na.isEmpty() && !(ra.contains(na) || na.contains(ra) || rt.contains(na))) continue;
                double d = o.has("duration") && !o.get("duration").isJsonNull() ? o.get("duration").getAsDouble() : 0;
                if (durS > 0 && d > 0 && Math.abs(d - durS) > 4) continue;
                best = o;
                break;
            }
            return best == null ? List.of() : parse(best);
        } catch (Exception e) {
            SnowCosmetics.LOG.debug("Letras: {}", e.toString());
            return List.of();
        }
    }

    private static String str(JsonObject o, String k) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : "";
    }

    private static String norm(String s) {
        return java.text.Normalizer.normalize(s.toLowerCase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").trim();
    }

    private static List<Line> parse(JsonObject o) {
        List<Line> out = new ArrayList<>();
        if (!o.has("syncedLyrics") || o.get("syncedLyrics").isJsonNull()) return out;
        for (String raw : o.get("syncedLyrics").getAsString().split("\n")) {
            Matcher m = TAG.matcher(raw);
            List<Long> times = new ArrayList<>();
            int end = 0;
            while (m.find() && m.start() == end) {
                String frac = m.group(3) == null ? "0" : m.group(3);
                long fm = frac.length() == 1 ? Long.parseLong(frac) * 100 : frac.length() == 2 ? Long.parseLong(frac) * 10 : Long.parseLong(frac.substring(0, 3));
                times.add(Long.parseLong(m.group(1)) * 60000 + Long.parseLong(m.group(2)) * 1000 + fm);
                end = m.end();
            }
            String text = raw.substring(end).trim();
            for (long t : times) out.add(new Line(t, text));
        }
        out.sort((a, b) -> Long.compare(a.ms, b.ms));
        return out;
    }

    private interface Canvas {
        void text(String s, float x, float y, int argb);

        int width(String s);

        void push(float x, float y, float scale);

        void pop();

        void font(Identifier f);

        void textT(net.minecraft.text.Text t, float x, float y, int argb);

        int widthT(net.minecraft.text.Text t);
    }

    private static final class GfxCanvas implements Canvas {
        final Gfx g;

        GfxCanvas(Gfx g) {
            this.g = g;
        }

        public void text(String s, float x, float y, int argb) {
            g.text(s, Math.round(x), Math.round(y), argb);
        }

        public int width(String s) {
            return g.width(s);
        }

        public void push(float x, float y, float scale) {
            g.push(Math.round(x), Math.round(y), scale);
        }

        public void pop() {
            g.pop();
        }

        public void font(Identifier f) {
            g.font(f);
        }

        public void textT(net.minecraft.text.Text t, float x, float y, int argb) {
            g.textT(t, Math.round(x), Math.round(y), argb);
        }

        public int widthT(net.minecraft.text.Text t) {
            return g.widthT(t);
        }
    }

    private static final class WorldCanvas implements Canvas {
        final net.minecraft.client.util.math.MatrixStack m;
        final net.minecraft.client.render.VertexConsumerProvider vc;
        Identifier font;

        WorldCanvas(net.minecraft.client.util.math.MatrixStack m, net.minecraft.client.render.VertexConsumerProvider vc, Identifier font) {
            this.m = m;
            this.vc = vc;
            this.font = font;
        }

        public void text(String s, float x, float y, int argb) {
            cc.snow.cosmetics.V.text3d(m, Gfx.fontText(s, font), x, y, argb, vc, 0xF000F0);
        }

        public int width(String s) {
            return net.minecraft.client.MinecraftClient.getInstance().textRenderer.getWidth(Gfx.fontText(s, font));
        }

        public void push(float x, float y, float scale) {
            m.push();
            m.translate(x, y, 0);
            m.scale(scale, scale, 1);
        }

        public void pop() {
            m.pop();
        }

        public void font(Identifier f) {
            font = f;
        }

        public void textT(net.minecraft.text.Text t, float x, float y, int argb) {
            cc.snow.cosmetics.V.text3d(m, t, x, y, argb, vc, 0xF000F0);
        }

        public int widthT(net.minecraft.text.Text t) {
            return net.minecraft.client.MinecraftClient.getInstance().textRenderer.getWidth(t);
        }
    }

    private static final String[] SAMPLE = {"Así se ven las letras de tu canción", "línea a línea, al ritmo de la música ♪"};

    private static int current(long t) {
        List<Line> l = lines;
        int lo = 0, hi = l.size() - 1, i = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (l.get(mid).ms <= t) {
                i = mid;
                lo = mid + 1;
            } else hi = mid - 1;
        }
        return i;
    }

    private static String[] texts(boolean sample) {
        if (sample) return new String[]{SAMPLE[0], SAMPLE[1], ""};
        List<Line> l = lines;
        if (l.isEmpty()) {
            String[] s = song();
            if (!op().title || s == null) return null;
            return new String[]{"buscando".equals(state) ? "♪ Buscando letra…" : "♪ " + s[0], s[1], ""};
        }
        int i = current(now());
        String cur = i >= 0 ? l.get(i).text : "♪";
        String next = i + 1 < l.size() ? l.get(i + 1).text : "";
        if (cur.isEmpty()) cur = "♪";
        return new String[]{cur, next, ""};
    }

    private static Identifier fontOf() {
        return op().font;
    }

    private static Identifier fontOf(String f) {
        String id = switch (f) {
            case "Snow Negrita" -> "ui_b";
            case "Bebas Neue" -> "lyr_bebas";
            case "Pacifico" -> "lyr_pacifico";
            case "Retro Píxel" -> "lyr_pixel";
            case "Rotulador" -> "lyr_marker";
            case "Deportiva" -> "lyr_russo";
            case "Minecraft" -> null;
            default -> "ui";
        };
        return id == null ? Identifier.of("minecraft", "default") : Identifier.of("snow_cosmetics", id);
    }

    private static int color(String style, int i, int n, long t) {
        int a = op().accent;
        float k = n <= 1 ? 0f : i / (float) (n - 1);
        return switch (style) {
            case "Acento" -> a;
            case "Degradado" -> Gfx.mix(0xFFFFFFFF, a, k);
            case "Hielo" -> Gfx.mix(0xFFE8F8FF, 0xFF5AC8FF, (float) (.5 + .5 * Math.sin(t / 700.0 + i * .35)));
            case "Fuego" -> Gfx.mix(0xFFFFE066, 0xFFFF4A2A, (float) (.5 + .5 * Math.sin(t / 500.0 + i * .5)));
            case "Oscuro" -> 0xFF2E333B;
            case "Arcoíris" -> java.awt.Color.HSBtoRGB(((i * .045f) + t / 2400f) % 1f, .55f, 1f) | 0xFF000000;
            default -> 0xFFFFFFFF;
        };
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private static final java.util.LinkedHashMap<String, net.minecraft.text.Text> ROWS = new java.util.LinkedHashMap<>(64, .75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, net.minecraft.text.Text> e) {
            return size() > 64;
        }
    };

    private static boolean animated(String style) {
        return style.equals("Hielo") || style.equals("Fuego") || style.equals("Arcoíris");
    }

    private static boolean uniform(String style) {
        return style.equals("Acento") || style.equals("Oscuro") || style.equals("Blanco") || style.isEmpty();
    }

    private static net.minecraft.text.Text rowText(String row, int count, Identifier f, String style, int i0, int n, int lit, long t) {
        boolean cache = !animated(style);
        String k = null;
        if (cache) {
            k = f + "|" + style + "|" + op().accent + "|" + i0 + "|" + n + "|" + count + "|" + lit + "|" + row;
            net.minecraft.text.Text c = ROWS.get(k);
            if (c != null) return c;
        }
        String vis = row.substring(0, Math.max(0, Math.min(row.length(), count)));
        net.minecraft.text.Text out;
        if (uniform(style) && lit < 0 && vis.indexOf('♪') < 0 && vis.indexOf('♫') < 0) out = Gfx.colored(vis, f, color(style, i0, n, t));
        else {
            net.minecraft.text.MutableText m = net.minecraft.text.Text.empty();
            for (int j = 0; j < vis.length(); j++) {
                int i = i0 + j;
                int col = color(style, i, n, t);
                if (lit >= 0 && i > lit) col = 0xFF8C97A6;
                char ch = vis.charAt(j);
                m.append(Gfx.colored(String.valueOf(ch), ch == '♪' || ch == '♫' ? MC_FONT : f, col));
            }
            out = m;
        }
        if (cache) ROWS.put(k, out);
        return out;
    }

    private static void line(Canvas g, String text, int cx, int y, long since, long dur, float a, long t) {
        Opts o = op();
        String anim = o.anim, style = o.style;
        boolean glow = o.glow;
        float k = clamp01(since / 260f), ease = 1f - (1f - k) * (1f - k);
        float sc = 1f;
        int dy = 0, show = text.length();
        float fade = a;
        switch (anim) {
            case "Deslizar" -> { dy = Math.round((1f - ease) * 7); fade *= .3f + .7f * ease; }
            case "Desvanecer" -> fade *= ease;
            case "Rebote" -> sc = 1f + .28f * (float) Math.sin(Math.PI * clamp01(since / 340f)) * (1f - clamp01(since / 340f));
            case "Zoom" -> { sc = .55f + .45f * ease; fade *= ease; }
            case "Máquina de escribir" -> show = Math.max(1, Math.round(text.length() * clamp01(since / (float) Math.max(300, Math.min(1400, dur * .55f)))));
            default -> {
            }
        }
        float karaoke = anim.equals("Karaoke") ? clamp01(since / (float) Math.max(400, dur * .9f)) : -1f;
        int lit = karaoke < 0 ? -1 : (int) (karaoke * text.length());
        int al = Math.round(255 * clamp01(fade));
        if (al < 6) return;
        boolean wave = anim.equals("Ola");
        Identifier f = text.trim().equals("♪") ? MC_FONT : o.font;
        String[] rs = rows(g, text, f);
        int n = text.length(), gc = Gfx.alpha(0xFFFFFF, al * 60 / 255), main = Gfx.alpha(0xFFFFFF, al);
        g.push(cx, y + dy - (rs.length - 1) * 6, sc);
        int base = 0;
        for (int r = 0; r < rs.length; r++) {
            String row = rs[r];
            int oy = r * 12, count = show - base;
            if (count <= 0) break;
            int px = -g.widthT(Gfx.fontText(row, f)) / 2;
            if (!wave) {
                net.minecraft.text.Text tx = rowText(row, count, f, style, base, n, lit, t);
                if (glow) {
                    g.textT(tx, px - 1, oy, gc);
                    g.textT(tx, px + 1, oy, gc);
                    g.textT(tx, px, oy - 1, gc);
                    g.textT(tx, px, oy + 1, gc);
                }
                g.textT(tx, px, oy, main);
            } else {
                for (int j = 0; j < row.length() && j < count; j++) {
                    int i = base + j;
                    int col = color(style, i, n, t);
                    if (lit >= 0 && i > lit) col = 0xFF8C97A6;
                    char c0 = row.charAt(j);
                    net.minecraft.text.Text ch = Gfx.colored(String.valueOf(c0), c0 == '♪' || c0 == '♫' ? MC_FONT : f, col);
                    int wy = oy + Math.round((float) Math.sin(t / 160.0 + i * .55) * 2f);
                    if (glow) {
                        g.textT(ch, px - 1, wy, gc);
                        g.textT(ch, px + 1, wy, gc);
                    }
                    g.textT(ch, px, wy, main);
                    px += g.widthT(ch);
                }
            }
            base += row.length() + 1;
        }
        g.pop();
    }

    private static void notes(Canvas g, int cx, int cy, int w, long t, float a) {
        if (!op().notes) return;
        String[] n = {"♪", "♫", "♪"};
        g.font(MC_FONT);
        for (int i = 0; i < 3; i++) {
            float ph = (t / 1600f + i / 3f) % 1f;
            int x = cx + (i == 1 ? 1 : -1) * (w / 2 + 6 + i * 3) + Math.round((float) Math.sin(ph * 6.28f + i) * 3);
            int y = cy + 4 - Math.round(ph * 14);
            g.text(n[i], x, y, Gfx.alpha(op().accent & 0xFFFFFF, Math.round(200 * a * (1f - ph))));
        }
        g.font(fontOf());
    }

    private static final Identifier MC_FONT = Identifier.of("minecraft", "default");
    private static final int WRAP = 230;

    private static String[] rows(Canvas g, String text, Identifier f) {
        if (g.widthT(Gfx.fontText(text, f)) <= WRAP) return new String[]{text};
        int mid = text.length() / 2, best = -1;
        for (int d = 0; d < mid; d++) {
            if (mid + d < text.length() && text.charAt(mid + d) == ' ') { best = mid + d; break; }
            if (mid - d > 0 && text.charAt(mid - d) == ' ') { best = mid - d; break; }
        }
        return best < 0 ? new String[]{text} : new String[]{text.substring(0, best), text.substring(best + 1)};
    }

    private static boolean onScreen() {
        return op().screen;
    }

    public static int[] size(Gfx g, boolean sample) {
        if (!sample && (!Media.supported() || !onScreen())) return new int[]{0, 0};
        String[] t = texts(sample);
        if (t == null) return new int[]{0, 0};
        g.font(fontOf());
        int w = Math.max(160, Math.min(g.width(t[0]), WRAP) + 20);
        boolean next = op().next && !t[1].isEmpty();
        if (next) w = Math.max(w, g.width(t[1]) + 20);
        g.font(null);
        return new int[]{Math.min(w, 460), next ? 32 : 19};
    }

    private static long[] timing(long ms) {
        List<Line> l = lines;
        int i = current(ms);
        if (l.isEmpty() || i < 0) return new long[]{1000, 4000, i};
        long since = ms - l.get(i).ms, dur = i + 1 < l.size() ? l.get(i + 1).ms - l.get(i).ms : 4000;
        return new long[]{since, dur, i};
    }

    public static final boolean PERF = Boolean.getBoolean("snow.perflog");
    public static long perfNs, perfFrames;

    public static void draw(Gfx g, int x, int y, boolean sample) {
        long t0 = PERF ? System.nanoTime() : 0;
        drawImpl(g, x, y, sample);
        if (PERF) perfNs += System.nanoTime() - t0;
    }

    private static volatile long seen;

    public static void drawWorld(Gfx g, int W, int H) {
        seen = System.currentTimeMillis();
        long t0 = PERF ? System.nanoTime() : 0;
        tickImpl();
        drawWorldImpl(g, W, H);
        if (PERF) {
            perfNs += System.nanoTime() - t0;
            perfFrames++;
        }
    }

    public static void render3d(net.minecraft.client.util.math.MatrixStack m, net.minecraft.client.render.VertexConsumerProvider vc, net.minecraft.client.render.Camera cam) {
        long t0 = PERF ? System.nanoTime() : 0;
        render3dImpl(m, vc, cam);
        if (PERF) perfNs += System.nanoTime() - t0;
    }

    private static void drawImpl(Gfx g, int x, int y, boolean sample) {
        String[] t = texts(sample);
        if (t == null) return;
        int[] sz = size(g, sample);
        if (sz[0] == 0) return;
        long ms = sample ? (System.currentTimeMillis() % 3000) : now(), real = System.currentTimeMillis();
        long[] tm = sample ? new long[]{ms, 3000} : timing(ms);
        if (op().bg) cc.snow.cosmetics.ui.Hud.panel(g, x, y, sz[0], sz[1]);
        g.font(fontOf());
        Canvas cv = new GfxCanvas(g);
        line(cv, t[0], x + sz[0] / 2, y + 5, tm[0], tm[1], 1f, real);
        if (op().next && !t[1].isEmpty()) {
            int nw = g.width(t[1]);
            g.text(t[1], x + (sz[0] - nw) / 2, y + 19, 0x88C9D4E3);
        }
        notes(cv, x + sz[0] / 2, y + 5, Math.min(sz[0] - 20, g.width(t[0])), real, 1f);
        g.font(null);
    }

    private static final class Holo {
        String text;
        double x, y, z;
        long born, end = -1;
        int idx;
        float size;
    }

    private static final List<Holo> HOLOS = new ArrayList<>();
    private static int lastIdx = Integer.MIN_VALUE;
    private static String lastKey = "";

    private static final double[][] SLOTS = {{0, 0}, {0, 2.6}, {3.6, 1.4}, {-3.6, 1.4}, {4, -.3}, {-4, -.3}};
    private static final java.util.Random RND = new java.util.Random();
    private static int lastSlot = -1;

    private static double[] anchor(net.minecraft.client.MinecraftClient c, String mode) {
        var p = c.player;
        var eye = p.getEyePos();
        double yaw = Math.toRadians(p.getYaw());
        double fx = -Math.sin(yaw), fz = Math.cos(yaw), rx = -Math.cos(yaw), rz = -Math.sin(yaw);
        if (mode.startsWith("En el cielo")) return new double[]{eye.x + fx * 22, eye.y + 13, eye.z + fz * 22, 3.2};
        if (mode.startsWith("En paredes")) {
            double[][] dirs = {{rx, rz}, {-rx, -rz}, {fx, fz}, {fx + rx, fz + rz}, {fx - rx, fz - rz}};
            double best = 99;
            double[] hit = null;
            for (double[] d : dirs) {
                double l = Math.hypot(d[0], d[1]);
                var end = eye.add(d[0] / l * 8, 0, d[1] / l * 8);
                var r = c.world.raycast(new net.minecraft.world.RaycastContext(eye, end, net.minecraft.world.RaycastContext.ShapeType.COLLIDER, net.minecraft.world.RaycastContext.FluidHandling.NONE, p));
                if (r.getType() != net.minecraft.util.hit.HitResult.Type.BLOCK) continue;
                double dist = r.getPos().distanceTo(eye);
                if (dist < best && dist > 1.2) {
                    var n = ((net.minecraft.util.hit.BlockHitResult) r).getSide();
                    best = dist;
                    hit = new double[]{r.getPos().x + n.getOffsetX() * .2, eye.y + .3, r.getPos().z + n.getOffsetZ() * .2, 1.1};
                }
            }
            if (hit != null) return hit;
        }
        if (mode.isEmpty() || mode.startsWith("Adelante")) {
            double pitch = Math.toRadians(p.getPitch()), d = 10;
            int k;
            do k = RND.nextInt(SLOTS.length); while (k == lastSlot);
            lastSlot = k;
            double sr = SLOTS[k][0], su = SLOTS[k][1];
            double up = Math.max(-1.5, Math.min(4, -Math.sin(pitch) * d)) + su;
            return new double[]{eye.x + fx * d * Math.cos(pitch) + rx * sr, eye.y + up, eye.z + fz * d * Math.cos(pitch) + rz * sr, 1.9};
        }
        double s = mode.contains("izquierda") ? -1 : 1;
        return new double[]{eye.x + fx * 4 + rx * 1.4 * s, eye.y + .15, eye.z + fz * 4 + rz * 1.4 * s, 1};
    }

    private static void drawWorldImpl(Gfx g, int W, int H) {
        if (onScreen()) {
            HOLOS.clear();
            return;
        }
        var c = net.minecraft.client.MinecraftClient.getInstance();
        if (c.player == null || c.world == null) return;
        String mode = op().mode;
        long ms = now(), real = System.currentTimeMillis();
        List<Line> l = lines;
        String txt;
        int idx;
        if (l.isEmpty()) {
            String[] t = texts(false);
            txt = t == null ? null : t[0];
            idx = -2;
        } else {
            idx = current(ms);
            txt = idx >= 0 ? l.get(idx).text : null;
            if (txt != null && txt.isEmpty()) txt = "♪";
        }
        if (!key.equals(lastKey)) {
            lastKey = key;
            HOLOS.clear();
            lastIdx = Integer.MIN_VALUE;
        }
        if (idx != lastIdx) {
            lastIdx = idx;
            for (Holo h : HOLOS) if (h.end < 0) h.end = real;
            if (txt != null) {
                double[] a = anchor(c, mode);
                Holo h = new Holo();
                h.text = txt;
                h.x = a[0];
                h.y = a[1];
                h.z = a[2];
                h.size = (float) a[3];
                h.born = real;
                h.idx = idx;
                HOLOS.add(0, h);
            }
            while (HOLOS.size() > 4) HOLOS.remove(HOLOS.size() - 1);
        }
        if (has3d) {
            long nowR = System.currentTimeMillis();
            HOLOS.removeIf(h -> h.end >= 0 && nowR - h.end >= 1600);
            return;
        }
        var cam = c.gameRenderer.getCamera();
        var cp = cc.snow.cosmetics.V.camPos(cam);
        double yaw = Math.toRadians(cam.getYaw()), pitch = Math.toRadians(cam.getPitch());
        double fx = -Math.sin(yaw) * Math.cos(pitch), fy = -Math.sin(pitch), fz = Math.cos(yaw) * Math.cos(pitch);
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
        double ux = -rz * fy, uy = rz * fx - rx * fz, uz = rx * fy;
        double fov = Math.toRadians(c.options.getFov().getValue());
        double proj = (H / 2.0) / Math.tan(fov / 2);
        float userSize = op().worldSize;
        long[] tm = timing(ms);
        g.font(fontOf());
        for (int i = HOLOS.size() - 1; i >= 0; i--) {
            Holo h = HOLOS.get(i);
            float a = 1f;
            double lift = 0;
            if (h.end >= 0) {
                float age = (real - h.end) / 1600f;
                if (age >= 1f) {
                    HOLOS.remove(i);
                    continue;
                }
                a = (1f - age) * .75f;
                lift = age * .5;
            }
            double dx = h.x - cp.x, dy = h.y + lift - cp.y, dz = h.z - cp.z;
            double zc = dx * fx + dy * fy + dz * fz;
            if (zc < .3) continue;
            double xc = dx * rx + dz * rz, yc = dx * ux + dy * uy + dz * uz;
            int sx = (int) Math.round(W / 2.0 + xc / zc * proj), sy = (int) Math.round(H / 2.0 - yc / zc * proj);
            float scale = (float) Math.max(.25, Math.min(6, proj * .032 * h.size * userSize / zc));
            g.push(sx, sy, scale);
            long since = h.end >= 0 ? 99999 : (l.isEmpty() ? real - h.born : tm[0]);
            Canvas cv = new GfxCanvas(g);
            line(cv, h.text, 0, -4, since, l.isEmpty() ? 4000 : tm[1], a, real);
            if (h.end < 0) notes(cv, 0, -4, g.width(h.text), real, a);
            g.pop();
        }
        g.font(null);
    }

    public static volatile boolean has3d;

    private static void render3dImpl(net.minecraft.client.util.math.MatrixStack m, net.minecraft.client.render.VertexConsumerProvider vc, net.minecraft.client.render.Camera cam) {
        if (HOLOS.isEmpty()) return;
        if (!O.on("lyrics") || onScreen() || System.currentTimeMillis() - seen > 500) {
            HOLOS.clear();
            lastIdx = Integer.MIN_VALUE;
            return;
        }
        var cp = cc.snow.cosmetics.V.camPos(cam);
        long real = System.currentTimeMillis(), ms = now();
        long[] tm = timing(ms);
        boolean none = lines.isEmpty();
        float userSize = op().worldSize;
        boolean sky = op().mode.startsWith("En el cielo");
        WorldCanvas c = new WorldCanvas(m, vc, fontOf());
        for (int i = HOLOS.size() - 1; i >= 0; i--) {
            Holo h = HOLOS.get(i);
            float a = 1f;
            double lift = 0;
            if (h.end >= 0) {
                float age = (real - h.end) / 1600f;
                if (age >= 1f) continue;
                a = (1f - age) * .75f;
                lift = age * .5;
            }
            m.push();
            m.translate((float) (h.x - cp.x), (float) (h.y + lift - cp.y), (float) (h.z - cp.z));
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) Math.toDegrees(Math.atan2(cp.x - h.x, cp.z - h.z))));
            float sc = .025f * h.size * userSize * (sky ? 3f : 1.4f);
            m.scale(sc, -sc, sc);
            long since = h.end >= 0 ? 99999 : (none ? real - h.born : tm[0]);
            line(c, h.text, 0, -4, since, none ? 4000 : tm[1], a, real);
            if (h.end < 0) notes(c, 0, -4, c.width(h.text), real, a);
            m.pop();
        }
    }
}
