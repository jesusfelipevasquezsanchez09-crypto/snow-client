package cc.snow.cosmetics.mods;

import cc.snow.cosmetics.Config;
import cc.snow.cosmetics.SnowCosmetics;
import cc.snow.cosmetics.ui.ClientConfig;
import cc.snow.cosmetics.ui.Gfx;
import cc.snow.cosmetics.ui.MenuData;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Jarvis {
    private Jarvis() {
    }

    private static final String ID = "jarvis";
    private static final boolean WIN = System.getProperty("os.name", "").toLowerCase().contains("win");
    private static final Gson GSON = new Gson();

    private static final ConcurrentLinkedQueue<Runnable> MAIN = new ConcurrentLinkedQueue<>();
    private static final Map<String, Long> last = new HashMap<>();
    private static final List<Notice> notices = new ArrayList<>();
    private static final List<long[]> timersDue = new ArrayList<>();
    private static final List<String> timersText = new ArrayList<>();
    private static final List<String[]> chat = new ArrayList<>();
    private static final Random RNG = new Random();
    private static final Voice VOICE = new Voice();
    private static final Ears EARS = new Ears();
    private static final ExecutorService NET = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "snow-jarvis-ia");
        t.setDaemon(true);
        return t;
    });

    private static int ticks;
    private static float prevHp = -1;
    private static String lastSaid = "";
    private static boolean keyWas;
    private static long listenUntil, lastPtt, ignoreUntil;
    private static boolean warnedNoEars;

    private record Notice(String text, long until) {
    }

    private record Issue(String key, String grp, int lvl, String text) {
    }

    public static void init() {
        cc.snow.cosmetics.Hooks.HUD.add(Jarvis::hudHook);
        ClientTickEvents.END_CLIENT_TICK.register(Jarvis::tick);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) -> dispatcher.register(
                ClientCommandManager.literal("jarvis")
                        .then(ClientCommandManager.argument("orden", StringArgumentType.greedyString()).executes(ctx -> {
                            String text = StringArgumentType.getString(ctx, "orden");
                            handle(text, false);
                            return 1;
                        }))
                        .executes(ctx -> {
                            handle("hola", false);
                            return 1;
                        })));
        try {
            Path f = aiFile();
            if (!Files.exists(f)) {
                Files.createDirectories(f.getParent());
                Files.writeString(f, "{\n  \"provider\": \"gemini\",\n  \"key\": \"\",\n  \"model\": \"\",\n  \"url\": \"\"\n}\n", StandardCharsets.UTF_8);
            }
        } catch (IOException ignored) {
        }
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            VOICE.stop();
            EARS.stop();
        }));
    }

    private static void tick(MinecraftClient c) {
        Runnable r;
        while ((r = MAIN.poll()) != null) r.run();
        if (c.player == null || c.world == null || !O.on(ID)) {
            prevHp = -1;
            if (EARS.running()) EARS.stop();
            return;
        }
        long now = System.currentTimeMillis();
        notices.removeIf(n -> n.until() < now);

        for (int i = timersDue.size() - 1; i >= 0; i--)
            if (timersDue.get(i)[0] <= now) {
                String t = timersText.remove(i);
                timersDue.remove(i);
                alert(t);
            }

        String key = O.s(ID, "Tecla para Hablar");
        int glfw = key.equals("J") ? GLFW.GLFW_KEY_J : key.equals("V") ? GLFW.GLFW_KEY_V : -1;
        boolean down = glfw > 0 && c.currentScreen == null && GLFW.glfwGetKey(c.getWindow().getHandle(), glfw) == GLFW.GLFW_PRESS;
        if (down && !keyWas) pushToTalk();
        keyWas = down;

        boolean cont = O.b(ID, "Escucha Continua (di «Jarvis»)");
        if (cont && !EARS.running() && EARS.canStart()) startEars();
        else if (!cont && EARS.running() && now - lastPtt > 120_000) EARS.stop();

        if (++ticks % 20 == 0) monitor(c.player);
    }

    private static void pushToTalk() {
        long now = System.currentTimeMillis();
        lastPtt = now;
        listenUntil = now + 8000;
        if (!EARS.running()) startEars();
        notice("Te escucho…");
    }

    private static void startEars() {
        if (!WIN) {
            if (!warnedNoEars) {
                warnedNoEars = true;
                say(tr() + "el micrófono solo funciona en Windows por ahora. Escríbeme con /jarvis seguido de tu orden.");
            }
            return;
        }
        EARS.start(lang());
    }

    private static String addr() {
        return switch (O.s(ID, "Tratamiento")) {
            case "Señor" -> "señor";
            case "Señora" -> "señora";
            case "Jefe" -> "jefe";
            case "Capitán" -> "capitán";
            default -> "";
        };
    }

    private static String tr() {
        String a = addr();
        return a.isEmpty() ? "" : cap(a) + ", ";
    }

    private static String lang() {
        return switch (O.s(ID, "Idioma de Voz")) {
            case "Español (España)" -> "es-ES";
            case "Español (EE. UU.)" -> "es-US";
            default -> "es-MX";
        };
    }

    private static String cap(String s) {
        return s == null || s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static String nz(String s) {
        String n = Normalizer.normalize(s.toLowerCase(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.replaceAll("[^a-z0-9+\\-*/., ]", " ").replaceAll("\\s+", " ").trim();
    }

    private static String hearts(float hp) {
        double h = hp / 2.0;
        int w = (int) Math.floor(h);
        boolean half = h - w >= 0.5;
        if (h <= 0) return "ningún corazón";
        if (w == 0) return "medio corazón";
        return w + (w == 1 && !half ? " corazón" : " corazones") + (half ? " y medio" : "");
    }

    private static final String[] PIECE = {"el casco", "la pechera", "los pantalones", "las botas"};
    private static final EquipmentSlot[] SLOT = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private static int dur(ItemStack s) {
        if (s == null || s.isEmpty() || s.getMaxDamage() <= 0) return -1;
        return Math.round(100f - 100f * s.getDamage() / s.getMaxDamage());
    }

    private static int count(PlayerEntity p, String what) {
        int n = 0;
        for (int i = 0; i < p.getInventory().size(); i++) {
            ItemStack s = p.getInventory().getStack(i);
            if (s.isEmpty()) continue;
            boolean m = switch (what) {
                case "perlas" -> s.isOf(Items.ENDER_PEARL);
                case "manzanas" -> s.isOf(Items.GOLDEN_APPLE) || s.isOf(Items.ENCHANTED_GOLDEN_APPLE);
                case "flechas" -> s.isOf(Items.ARROW) || s.isOf(Items.SPECTRAL_ARROW);
                case "bloques" -> s.getItem() instanceof BlockItem;
                case "pociones" -> (s.isOf(Items.POTION) || s.isOf(Items.SPLASH_POTION)) && isHealing(s);
                default -> false;
            };
            if (m) n += s.getCount();
        }
        return n;
    }

    private static boolean isHealing(ItemStack s) {
        String n = nz(s.getName().getString());
        return n.contains("curacion") || n.contains("healing");
    }

    private static String itemsText(PlayerEntity p) {
        return count(p, "perlas") + " perlas de ender, " + count(p, "manzanas") + " manzanas doradas, " + count(p, "pociones")
                + " pociones de curación, " + count(p, "flechas") + " flechas y " + count(p, "bloques") + " bloques";
    }

    private static List<Issue> issues(PlayerEntity p) {
        List<Issue> out = new ArrayList<>();
        float hp = p.getHealth();
        int food = p.getHungerManager().getFoodLevel();
        int th = O.n(ID, "Umbral de Durabilidad (%)", 20), lowN = O.n(ID, "Aviso de Items Escasos (≤)", 2);
        if (hp <= O.n(ID, "Umbral de Vida (corazones)", 5) * 2)
            out.add(new Issue("hp", "hp", hp <= 4 ? 2 : 1, (hp <= 4 ? "salud crítica, solo " : "salud baja, ") + hearts(hp)));
        if (food <= 6)
            out.add(new Issue("food", "food", food <= 3 ? 2 : 1, (food <= 3 ? "hambre severa" : "hambre alta") + ", " + food + " de 20"));
        for (int i = 0; i < 4; i++) {
            int d = dur(p.getEquippedStack(SLOT[i]));
            if (d >= 0 && d < th) out.add(new Issue("ar" + i, "armor", d < th / 2 ? 2 : 1, PIECE[i] + " al " + d + "%"));
        }
        ItemStack hand = p.getMainHandStack();
        int hd = dur(hand);
        if (hd >= 0 && hd < th)
            out.add(new Issue("hand", "armor", hd < th / 2 ? 2 : 1, hand.getName().getString().toLowerCase() + " al " + hd + "% de durabilidad"));
        scarce(out, "perlas", "it-perla", lowN, "perlas de ender", "perla de ender", p);
        scarce(out, "manzanas", "it-manzana", lowN, "manzanas doradas", "manzana dorada", p);
        scarce(out, "pociones", "it-pocion", lowN, "pociones de curación", "poción de curación", p);
        int fl = count(p, "flechas");
        if (hasBow(p) && fl < 10) out.add(new Issue("it-fl", "items", 1, "le quedan pocas flechas, " + fl));
        int bl = count(p, "bloques");
        if (bl < 16) out.add(new Issue("it-bl", "items", 1, "le quedan pocos bloques, " + bl));
        return out;
    }

    private static void scarce(List<Issue> out, String what, String key, int lowN, String plural, String sing, PlayerEntity p) {
        int c = count(p, what);
        if (c > lowN) return;
        out.add(new Issue(key, "items", c == 0 ? 2 : 1, c == 0 ? "no le quedan " + plural : c == 1 ? "le queda solo 1 " + sing : "le quedan solo " + c + " " + plural));
    }

    private static boolean hasBow(PlayerEntity p) {
        for (int i = 0; i < p.getInventory().size(); i++) {
            ItemStack s = p.getInventory().getStack(i);
            if (s.isOf(Items.BOW) || s.isOf(Items.CROSSBOW)) return true;
        }
        return false;
    }

    private static boolean groupOn(String grp) {
        return switch (grp) {
            case "hp" -> O.b(ID, "Alertar Vida Baja");
            case "food" -> O.b(ID, "Alertar Hambre");
            case "armor" -> O.b(ID, "Alertar Armadura Dañada");
            default -> O.b(ID, "Alertar Items Escasos");
        };
    }

    private static void monitor(PlayerEntity p) {
        long now = System.currentTimeMillis();
        long cd = O.n(ID, "Frecuencia de Avisos (s)", 20) * 1000L;
        List<String> due = new ArrayList<>();
        float hp = p.getHealth();
        if (prevHp >= 0 && prevHp - hp >= 3 && now - last.getOrDefault("dmg", 0L) > 3000 && O.b(ID, "Alertar Vida Baja")) {
            last.put("dmg", now);
            last.put("hp", now);
            due.add("impacto recibido, le quedan " + hearts(hp));
        }
        prevHp = hp;
        java.util.Set<String> cur = new java.util.HashSet<>();
        for (Issue i : issues(p)) {
            cur.add(i.key());
            if (!groupOn(i.grp())) continue;
            if (now - last.getOrDefault(i.key(), 0L) > (i.lvl() == 2 ? cd / 2 : cd)) {
                last.put(i.key(), now);
                due.add(i.text());
            }
        }
        last.keySet().removeIf(k -> !k.equals("dmg") && !cur.contains(k));
        if (due.isEmpty()) return;
        StringBuilder sb = new StringBuilder(tr());
        for (int i = 0; i < due.size(); i++) {
            if (i > 0) sb.append(". ");
            sb.append(i == 0 && !addr().isEmpty() ? due.get(i) : cap(due.get(i)));
        }
        alert(sb.append('.').toString());
    }

    private static void alert(String text) {
        say(text);
    }

    private static void notice(String text) {
        if (!O.b(ID, "Mostrar Aviso en Pantalla")) return;
        notices.add(new Notice(text, System.currentTimeMillis() + 6500));
        while (notices.size() > 3) notices.remove(0);
    }

    public static void say(String text) {
        if (!MinecraftClient.getInstance().isOnThread()) {
            MAIN.add(() -> say(text));
            return;
        }
        lastSaid = text;
        notice(text);
        if (!O.b(ID, "Voz Activada")) return;
        VOICE.say(text, lang(), O.n(ID, "Velocidad de Voz", 100), O.n(ID, "Tono de Voz", 85), O.n(ID, "Volumen de Voz", 90));
        ignoreUntil = System.currentTimeMillis() + 1500;
    }

    private static void handle(String raw, boolean voice) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null) return;
        if (!O.on(ID)) {
            c.player.sendMessage(Text.literal("§bJ.A.R.V.I.S. está desactivado. Actívalo en Snow Menu > Mods."), false);
            return;
        }
        String text = raw.trim();
        if (text.isEmpty()) return;
        if (!voice) c.player.sendMessage(Text.literal("§7[Tú] §f" + text), false);
        String a = answer(text, c.player);
        if (a != null) {
            reply(a);
            return;
        }
        if (aiReady()) {
            notice("Pensando…");
            ask(text, c.player);
            return;
        }
        reply(tr() + "no he comprendido la orden. Prueba con «¿cómo estoy?», «mis items» o «ayuda». Para que responda a cualquier cosa, pon tu clave en config/snow-jarvis.json.");
    }

    private static void reply(String a) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player != null) c.player.sendMessage(Text.literal("§b[J.A.R.V.I.S.] §f" + a), false);
        say(a);
    }

    private static final Map<String, String> ALIAS = Map.ofEntries(
            Map.entry("coordenadas", "coordinates"), Map.entry("minimapa", "minimap"), Map.entry("brujula", "direction-hud"),
            Map.entry("mira", "crosshair"), Map.entry("teclas", "keystrokes"), Map.entry("zoom", "zoom"), Map.entry("fps", "fps-display"),
            Map.entry("cps", "cps-counter"), Map.entry("pociones", "potion-effects"), Map.entry("grabadora", "screen-recorder"));

    private static MenuData.Mod findMod(String t) {
        String pad = " " + t + " ";
        MenuData.Mod best = null;
        int bl = 0;
        for (MenuData.Mod m : MenuData.MODS)
            for (String n : new String[]{nz(m.name()), m.id().replace('-', ' ')})
                if (n.length() > 2 && pad.contains(" " + n + " ") && n.length() > bl) {
                    best = m;
                    bl = n.length();
                }
        if (best == null)
            for (Map.Entry<String, String> e : ALIAS.entrySet())
                if (best == null && pad.contains(" " + e.getKey() + " "))
                    for (MenuData.Mod m : MenuData.MODS) if (m.id().equals(e.getValue())) best = m;
        return best;
    }

    private static final String[] JOKES = {
            "¿Por qué el creeper no va a fiestas? Porque siempre acaba explotando de los nervios.",
            "¿Sabes por qué el Enderman nunca miente? Porque no soporta que lo miren a los ojos.",
            "Un zombi entra a una panadería y pide cerebro. El panadero le dice: aquí solo hay pan, y el zombi: entonces, pan comido."};

    private static boolean has(String t, String re) {
        return Pattern.compile("\\b(" + re + ")\\b").matcher(t).find();
    }

    private static String timeOfDay(PlayerEntity p) {
        long t = MinecraftClient.getInstance().world.getTimeOfDay() % 24000;
        return t < 12000 ? "de día" : t < 13000 ? "al atardecer" : t < 23000 ? "de noche" : "al amanecer";
    }

    private static String answer(String raw, PlayerEntity p) {
        String t = nz(raw), A = tr();
        float hp = p.getHealth();
        int food = p.getHungerManager().getFoodLevel();
        if (has(t, "ayuda|que puedes hacer|que sabes hacer|comandos"))
            return A + "puedo informarte de tu salud, hambre, armadura e items, avisarte cuando algo vaya mal, activar o desactivar mods, cambiar de perfil, poner temporizadores y hacer cuentas. Pregúntame lo que quieras.";

        boolean on = has(t, "activa|activar|enciende|encender|prende|habilita"), off = has(t, "desactiva|desactivar|apaga|apagar|quita|deshabilita");
        if (on || off) {
            MenuData.Mod m = findMod(t);
            if (m == null) return A + "no encuentro ese mod. Dime su nombre tal como aparece en la lista.";
            ClientConfig.mod(m.id()).on = on && !off;
            ClientConfig.save();
            return "Hecho. " + m.name() + (on && !off ? " activado." : " desactivado.");
        }
        Matcher m2 = Pattern.compile("\\bperfil\\s+([a-z0-9]+)").matcher(t);
        if (m2.find()) {
            for (String nm : ClientConfig.profileNames())
                if (nz(nm).equals(m2.group(1))) {
                    ClientConfig.profile = nm;
                    ClientConfig.save();
                    return "Perfil " + nm + " activado.";
                }
            return A + "no tengo ningún perfil llamado " + m2.group(1) + ".";
        }
        m2 = Pattern.compile("(\\d+)\\s*(segundo|minuto|hora)").matcher(t);
        if (m2.find() && has(t, "temporizador|cronometro|avisame|recuerdame|alarma")) {
            int n = Integer.parseInt(m2.group(1));
            String u = m2.group(2);
            long ms = n * (u.equals("segundo") ? 1L : u.equals("minuto") ? 60L : 3600L) * 1000L;
            String name = n + " " + u + (n == 1 ? "" : "s");
            timersDue.add(new long[]{System.currentTimeMillis() + ms});
            timersText.add(A + "su temporizador de " + name + " ha terminado.");
            return "Temporizador de " + name + " en marcha.";
        }
        String t2 = t.replaceAll("\\bmas\\b", "+").replaceAll("\\bmenos\\b", "-").replaceAll("\\b(por|x)\\b", "*")
                .replaceAll("\\b(dividido entre|dividido|entre)\\b", "/").replaceAll("(\\d),(\\d)", "$1.$2");
        m2 = Pattern.compile("(-?\\d+(?:\\.\\d+)?)\\s*([+\\-*/])\\s*(-?\\d+(?:\\.\\d+)?)").matcher(t2);
        if (m2.find() && (has(t, "cuanto|calcula|resultado") || t2.matches("^[\\d\\s.+\\-*/]+$"))) {
            double a = Double.parseDouble(m2.group(1)), b = Double.parseDouble(m2.group(3));
            char op = m2.group(2).charAt(0);
            if (op == '/' && b == 0) return "No se puede dividir entre cero.";
            double r = op == '+' ? a + b : op == '-' ? a - b : op == '*' ? a * b : a / b;
            return "El resultado es " + (r == Math.rint(r) ? String.valueOf((long) r) : String.format(java.util.Locale.ROOT, "%.4f", r).replaceAll("0+$", "")) + ".";
        }
        if (has(t, "repite|repitelo|que dijiste")) return lastSaid.isEmpty() ? "Aún no he dicho nada." : lastSaid;
        if (has(t, "chiste|hazme reir")) return JOKES[RNG.nextInt(JOKES.length)];
        if (has(t, "gracias|muy bien|buen trabajo")) return "Es un placer" + (addr().isEmpty() ? "" : ", " + addr()) + ".";
        if (has(t, "quien eres|como te llamas|que eres"))
            return "Soy J.A.R.V.I.S., el asistente de Snow Client. Vigilo tu estado y obedezco tus órdenes.";
        if (has(t, "hola|buenas|buenos dias|buenas tardes|buenas noches|hey") || t.matches("^[jyh]arvis$"))
            return "A sus órdenes" + (addr().isEmpty() ? "" : ", " + addr()) + ". ¿En qué puedo ayudarle?";
        if (has(t, "en el juego|del juego|del mundo|es de dia|es de noche|dia o noche"))
            return "En el juego es " + timeOfDay(p) + ".";
        if (t.contains("que hora es") || t.contains("hora actual"))
            return "Son las " + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")) + ".";
        if (has(t, "como estoy|como voy|como estamos|estado|reporte|diagnostico|resumen|informe")) {
            List<Issue> iss = issues(p);
            StringBuilder sb = new StringBuilder(A + "salud " + hearts(hp) + ", hambre " + food + " de 20, armadura al " + armorAvg(p) + "% de media. ");
            if (iss.isEmpty()) sb.append("Todo en orden.");
            else {
                sb.append("Atención: ");
                for (int i = 0; i < iss.size(); i++) sb.append(i > 0 ? "; " : "").append(iss.get(i).text());
                sb.append('.');
            }
            return sb.toString();
        }
        if (has(t, "consejo|recomiendas|recomendacion|que hago|que deberia hacer|sugerencia")) {
            List<String> o = new ArrayList<>();
            if (hp <= 8) o.add(count(p, "pociones") > 0 ? "bebe una poción de curación" : count(p, "manzanas") > 0 ? "come una manzana dorada" : "busca refugio y come para regenerarte");
            if (food <= 8) o.add("come algo, tu hambre está baja");
            for (int i = 0; i < 4; i++) {
                int d = dur(p.getEquippedStack(SLOT[i]));
                if (d >= 0 && d < 25) o.add("repara " + PIECE[i]);
            }
            if (count(p, "perlas") <= 1) o.add("consigue más perlas de ender");
            if (timeOfDay(p).equals("de noche")) o.add("es de noche, cuidado con los mobs");
            return o.isEmpty() ? A + "todo en orden. No veo nada urgente." : A + String.join("; ", o) + ".";
        }
        if (has(t, "durabilidad|desgaste|reparar")) {
            StringBuilder sb = new StringBuilder(A);
            ItemStack h = p.getMainHandStack();
            if (dur(h) >= 0) sb.append(h.getName().getString().toLowerCase()).append(" al ").append(dur(h)).append("%. ");
            sb.append("Armadura: ").append(armorList(p)).append('.');
            return sb.toString();
        }
        if (has(t, "armadura|casco|pechera|peto|pantalon|pantalones|bota|botas")) {
            String[] w = {"casco", "pechera|peto", "pantalon|pantalones", "bota|botas"};
            for (int i = 0; i < 4; i++)
                if (has(t, w[i])) {
                    int d = dur(p.getEquippedStack(SLOT[i]));
                    return A + (d < 0 ? "no lleva " + PIECE[i] + " puesto." : PIECE[i] + " está al " + d + "%.");
                }
            return A + "su armadura: " + armorList(p) + ".";
        }
        if (has(t, "mano|llevo|empuno|herramienta|espada|pico|arco")) {
            ItemStack h = p.getMainHandStack();
            if (h.isEmpty()) return A + "no lleva nada en la mano.";
            int d = dur(h);
            return A + "lleva " + h.getName().getString().toLowerCase() + (d >= 0 ? " con " + d + "% de durabilidad." : ".");
        }
        String[][] its = {{"perla", "perlas", "perlas de ender"}, {"manzana", "manzanas", "manzanas doradas"}, {"pocion", "pociones", "pociones de curación"}, {"flecha", "flechas", "flechas"}, {"bloque", "bloques", "bloques"}};
        for (String[] it : its)
            if (t.contains(it[0]) && Pattern.compile("\\b(cuant|tengo|quedan|llevo|hay)\\w*").matcher(t).find()) {
                int c = count(p, it[1]);
                return A + (c == 0 ? "no le quedan " : "tiene " + c + " ") + it[2] + ".";
            }
        if (has(t, "items|item|inventario|objetos|que tengo|mochila")) return A + "tiene " + itemsText(p) + ".";
        if (has(t, "hambre|comida|saturacion|barra de comida")) return A + "su hambre está en " + food + " de 20" + (food <= 6 ? ". Le recomiendo comer." : ".");
        if (has(t, "vida|salud|corazon|corazones|hp")) return A + "su salud es de " + hearts(hp) + ", " + Math.round(hp) + " de 20" + (hp <= 8 ? ". Tenga cuidado." : ".");
        if (has(t, "donde estoy|coordenadas|posicion|bioma|ubicacion")) {
            String biome = MinecraftClient.getInstance().world.getBiome(p.getBlockPos()).getKey().map(k -> k.getValue().getPath().replace('_', ' ')).orElse("desconocido");
            return A + "está en las coordenadas " + p.getBlockX() + ", " + p.getBlockY() + ", " + p.getBlockZ() + ", bioma " + biome + ".";
        }
        if (has(t, "nivel|experiencia|xp")) return A + "está en el nivel " + p.experienceLevel + " de experiencia.";
        if (has(t, "cuantos mods|mods activados|mods activos")) {
            int n = 0;
            for (MenuData.Mod m : MenuData.MODS) if (ClientConfig.mod(m.id()).on) n++;
            return "Tiene " + n + " mods activados de " + MenuData.MODS.size() + ".";
        }
        return null;
    }

    private static int armorAvg(PlayerEntity p) {
        int sum = 0, n = 0;
        for (EquipmentSlot s : SLOT) {
            int d = dur(p.getEquippedStack(s));
            if (d >= 0) {
                sum += d;
                n++;
            }
        }
        return n == 0 ? 0 : sum / n;
    }

    private static String armorList(PlayerEntity p) {
        String[] nm = {"casco", "pechera", "pantalones", "botas"};
        List<String> o = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            int d = dur(p.getEquippedStack(SLOT[i]));
            if (d >= 0) o.add(nm[i] + " " + d + "%");
        }
        return o.isEmpty() ? "no lleva ninguna pieza puesta" : String.join(", ", o);
    }

    private static void heard(String text) {
        MinecraftClient c = MinecraftClient.getInstance();
        long now = System.currentTimeMillis();
        if (c.player == null || !O.on(ID)) return;
        if (VOICE.speaking() || now < ignoreUntil) return;
        boolean ptt = now < listenUntil;
        String n = nz(text);
        Matcher m = Pattern.compile("[jyh]arvis").matcher(n);
        String cmd;
        if (m.find()) {
            if (!wakeAllowed() && !ptt) return;
            cmd = n.substring(m.end()).trim();
            if (cmd.isEmpty()) cmd = "hola";
        } else if (ptt) cmd = n;
        else return;
        listenUntil = 0;
        c.player.sendMessage(Text.literal("§7[Voz] §f" + cmd), false);
        handle(cmd, true);
    }

    private static boolean wakeAllowed() {
        return O.b(ID, "Escucha Continua (di «Jarvis»)");
    }

    private static Path aiFile() {
        return Config.dir().resolve("snow-jarvis.json");
    }

    private static JsonObject aiCfg() {
        try {
            JsonElement e = JsonParser.parseString(Files.readString(aiFile(), StandardCharsets.UTF_8));
            return e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
        } catch (Exception e) {
            return new JsonObject();
        }
    }

    private static String cfg(JsonObject o, String k, String def) {
        return o.has(k) && !o.get(k).isJsonNull() && !o.get(k).getAsString().isBlank() ? o.get(k).getAsString().trim() : def;
    }

    private static boolean aiReady() {
        JsonObject o = aiCfg();
        String p = cfg(o, "provider", "gemini");
        return p.equals("ollama") || !cfg(o, "key", "").isEmpty();
    }

    private static void ask(String text, PlayerEntity p) {
        final String system = "Eres J.A.R.V.I.S., el asistente de voz de Snow Client, un cliente de Minecraft. Hablas en español, con tono educado, sereno y un punto ingenioso, "
                + "como el de Iron Man, y te diriges al jugador como «" + (addr().isEmpty() ? "jugador" : addr()) + "». Tus respuestas se leen en voz alta: máximo 2 o 3 frases cortas, "
                + "sin listas, sin markdown y sin emojis. Estado actual del jugador: salud " + hearts(p.getHealth()) + ", hambre " + p.getHungerManager().getFoodLevel()
                + " de 20, armadura " + armorList(p) + ", lleva " + p.getMainHandStack().getName().getString() + ", tiene " + itemsText(p) + ".";
        final List<String[]> hist;
        synchronized (chat) {
            hist = new ArrayList<>(chat);
        }
        hist.add(new String[]{"user", text});
        NET.submit(() -> {
            String out;
            try {
                out = callAi(hist, system);
                synchronized (chat) {
                    chat.add(new String[]{"user", text});
                    chat.add(new String[]{"assistant", out});
                    while (chat.size() > 12) chat.remove(0);
                }
            } catch (Exception e) {
                out = tr() + "no pude hablar con la IA. " + (e.getMessage() == null ? "" : e.getMessage());
                SnowCosmetics.LOG.warn("Jarvis IA: {}", e.toString());
            }
            final String fin = out;
            MAIN.add(() -> reply(fin));
        });
    }

    private static String callAi(List<String[]> hist, String system) throws Exception {
        JsonObject o = aiCfg();
        String prov = cfg(o, "provider", "gemini"), key = cfg(o, "key", "");
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        HttpRequest.Builder rb;
        String body, model;
        switch (prov) {
            case "claude" -> {
                model = cfg(o, "model", "claude-haiku-5-5");
                JsonObject b = new JsonObject();
                b.addProperty("model", model);
                b.addProperty("max_tokens", 300);
                b.addProperty("system", system);
                b.add("messages", msgs(hist));
                body = b.toString();
                rb = HttpRequest.newBuilder(URI.create("https://api.anthropic.com/v1/messages")).header("x-api-key", key).header("anthropic-version", "2023-06-01");
            }
            case "ollama" -> {
                model = cfg(o, "model", "llama3.2");
                JsonObject b = new JsonObject();
                b.addProperty("model", model);
                b.addProperty("stream", false);
                JsonArray ms = new JsonArray();
                ms.add(msg("system", system));
                ms.addAll(msgs(hist));
                b.add("messages", ms);
                body = b.toString();
                rb = HttpRequest.newBuilder(URI.create(cfg(o, "url", "http://localhost:11434").replaceAll("/+$", "") + "/api/chat"));
            }
            case "openai" -> {
                model = cfg(o, "model", "llama-3.3-70b-versatile");
                JsonObject b = new JsonObject();
                b.addProperty("model", model);
                b.addProperty("max_tokens", 300);
                JsonArray ms = new JsonArray();
                ms.add(msg("system", system));
                ms.addAll(msgs(hist));
                b.add("messages", ms);
                body = b.toString();
                rb = HttpRequest.newBuilder(URI.create(cfg(o, "url", "https://api.groq.com/openai/v1").replaceAll("/+$", "") + "/chat/completions")).header("Authorization", "Bearer " + key);
            }
            default -> {
                model = cfg(o, "model", "gemini-2.5-flash");
                JsonObject b = new JsonObject();
                JsonObject si = new JsonObject(), part = new JsonObject();
                part.addProperty("text", system);
                JsonArray ps = new JsonArray();
                ps.add(part);
                si.add("parts", ps);
                b.add("systemInstruction", si);
                JsonArray cs = new JsonArray();
                for (String[] m : hist) {
                    JsonObject c = new JsonObject(), pt = new JsonObject();
                    c.addProperty("role", m[0].equals("assistant") ? "model" : "user");
                    pt.addProperty("text", m[1]);
                    JsonArray pa = new JsonArray();
                    pa.add(pt);
                    c.add("parts", pa);
                    cs.add(c);
                }
                b.add("contents", cs);
                body = b.toString();
                rb = HttpRequest.newBuilder(URI.create("https://generativelanguage.googleapis.com/v1beta/models/" + model.replaceFirst("^models/", "") + ":generateContent")).header("x-goog-api-key", key);
            }
        }
        HttpResponse<String> r = http.send(rb.timeout(Duration.ofSeconds(45)).header("content-type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)).build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (r.statusCode() == 401 || r.statusCode() == 403) throw new IOException("La clave de la IA no es válida.");
        if (r.statusCode() == 429) throw new IOException("Se alcanzó el límite de uso de la IA. Inténtalo en un momento.");
        if (r.statusCode() == 404 && prov.equals("ollama")) throw new IOException("El modelo no está instalado en Ollama (ollama pull " + model + ").");
        if (r.statusCode() / 100 != 2) throw new IOException("La IA respondió con el error " + r.statusCode() + ".");
        JsonObject j = JsonParser.parseString(r.body()).getAsJsonObject();
        StringBuilder out = new StringBuilder();
        switch (prov) {
            case "claude" -> {
                for (JsonElement e : j.getAsJsonArray("content"))
                    if (e.getAsJsonObject().has("text")) out.append(e.getAsJsonObject().get("text").getAsString()).append(' ');
            }
            case "ollama" -> out.append(j.getAsJsonObject("message").get("content").getAsString());
            case "openai" -> out.append(j.getAsJsonArray("choices").get(0).getAsJsonObject().getAsJsonObject("message").get("content").getAsString());
            default -> {
                for (JsonElement e : j.getAsJsonArray("candidates").get(0).getAsJsonObject().getAsJsonObject("content").getAsJsonArray("parts"))
                    if (e.getAsJsonObject().has("text")) out.append(e.getAsJsonObject().get("text").getAsString()).append(' ');
            }
        }
        String s = out.toString().replaceAll("(?s)<think>.*?</think>", "").replace("*", "").trim();
        if (s.isEmpty()) throw new IOException("La IA no devolvió ninguna respuesta.");
        return s;
    }

    private static JsonObject msg(String role, String text) {
        JsonObject m = new JsonObject();
        m.addProperty("role", role);
        m.addProperty("content", text);
        return m;
    }

    private static JsonArray msgs(List<String[]> hist) {
        JsonArray a = new JsonArray();
        for (String[] m : hist) a.add(msg(m[0], m[1]));
        return a;
    }

    private static void hudHook(Object ctx) {
        MinecraftClient c = MinecraftClient.getInstance();
        hud(new Gfx((net.minecraft.client.gui.DrawContext) ctx, c.textRenderer), c.getWindow().getScaledWidth(), c.getWindow().getScaledHeight());
    }

    public static void hud(Gfx g, int W, int H) {
        if (!O.on(ID)) return;
        int bw = Math.min(W - 20, 250), y = 8;
        int accent = ClientConfig.accent();
        for (Notice n : new ArrayList<>(notices)) {
            List<String> lines = wrap(g, n.text(), bw - 16);
            int bh = 14 + lines.size() * 11;
            int x = (W - bw) / 2;
            long left = n.until() - System.currentTimeMillis();
            int a = left < 400 ? (int) Math.max(0, left * 255 / 400) : 255;
            if (a <= 4) continue;
            g.fill(x, y, x + bw, y + bh, ((a * 200 / 255) << 24) | 0x0B1220);
            g.fill(x, y, x + 2, y + bh, (a << 24) | (accent & 0xFFFFFF));
            g.bold(true);
            g.small(true);
            g.text("J.A.R.V.I.S.", x + 8, y + 3, (a << 24) | (accent & 0xFFFFFF));
            g.bold(false);
            g.small(false);
            int ty = y + 13;
            for (String l : lines) {
                g.text(l, x + 8, ty, (a << 24) | 0xFFFFFF);
                ty += 11;
            }
            y += bh + 3;
        }
        String st = VOICE.speaking() ? "● Hablando…" : EARS.running() && System.currentTimeMillis() < listenUntil ? "● Te escucho…" : null;
        if (st != null) g.text(st, (W - g.width(st)) / 2, y + 2, 0xFF000000 | (accent & 0xFFFFFF));
    }

    private static List<String> wrap(Gfx g, String text, int max) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String w : text.split(" ")) {
            String t = cur.length() == 0 ? w : cur + " " + w;
            if (cur.length() > 0 && g.width(t) > max) {
                out.add(cur.toString());
                cur = new StringBuilder(w);
            } else cur = new StringBuilder(t);
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }

    private static final class Voice {
        private Process proc;
        private BufferedWriter in;
        private final AtomicInteger pending = new AtomicInteger();
        private final ExecutorService other = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "snow-jarvis-voz");
            t.setDaemon(true);
            return t;
        });

        boolean speaking() {
            return pending.get() > 0;
        }

        private static final String SCRIPT = """
                Add-Type -AssemblyName System.Speech
                [Console]::InputEncoding = (New-Object System.Text.UTF8Encoding $false)
                $s = New-Object System.Speech.Synthesis.SpeechSynthesizer
                $tab = [char]9
                while ($true) {
                  $l = [Console]::In.ReadLine()
                  if ($l -eq $null) { break }
                  try {
                    $p = $l.Split($tab, 5)
                    $v = $s.GetInstalledVoices() | Where-Object { $_.Enabled -and $_.VoiceInfo.Culture.Name -eq $p[0] } | Select-Object -First 1
                    if (-not $v) { $v = $s.GetInstalledVoices() | Where-Object { $_.Enabled -and $_.VoiceInfo.Culture.Name -like 'es*' } | Select-Object -First 1 }
                    if ($v) { $s.SelectVoice($v.VoiceInfo.Name); $lang = $v.VoiceInfo.Culture.Name } else { $lang = $s.Voice.Culture.Name }
                    $s.Volume = [int]$p[3]
                    try {
                      $t = [System.Security.SecurityElement]::Escape($p[4])
                      $s.SpeakSsml("<speak version='1.0' xmlns='http://www.w3.org/2001/10/synthesis' xml:lang='$lang'><prosody rate='$($p[1])' pitch='$($p[2])'>$t</prosody></speak>")
                    } catch { $s.Speak($p[4]) }
                  } catch {}
                  [Console]::Out.WriteLine('DONE'); [Console]::Out.Flush()
                }
                """;

        private static String pct(int v) {
            return (v >= 0 ? "+" : "") + v + "%";
        }

        synchronized void say(String text, String lang, int rate, int pitch, int vol) {
            String clean = text.replaceAll("[\\t\\r\\n]+", " ").trim();
            if (clean.isEmpty()) return;
            if (WIN) {
                try {
                    ensure();
                    pending.incrementAndGet();
                    in.write(lang + "\t" + pct(rate - 100) + "\t" + pct(pitch - 100) + "\t" + Math.max(0, Math.min(100, vol)) + "\t" + clean + "\n");
                    in.flush();
                } catch (IOException e) {
                    pending.set(0);
                    proc = null;
                    SnowCosmetics.LOG.warn("Jarvis voz: {}", e.toString());
                }
                return;
            }
            pending.incrementAndGet();
            other.submit(() -> {
                try {
                    boolean mac = System.getProperty("os.name", "").toLowerCase().contains("mac");
                    List<String> cmd = mac ? List.of("say", "-r", String.valueOf(175 * rate / 100), clean)
                            : List.of("espeak-ng", "-v", "es", "-s", String.valueOf(175 * rate / 100), "-p", String.valueOf(Math.max(0, Math.min(99, pitch / 2))), "-a", String.valueOf(vol * 2), clean);
                    new ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start().waitFor();
                } catch (Exception e) {
                    SnowCosmetics.LOG.warn("Jarvis voz: {}", e.toString());
                } finally {
                    pending.decrementAndGet();
                }
            });
        }

        private void ensure() throws IOException {
            if (proc != null && proc.isAlive()) return;
            String enc = Base64.getEncoder().encodeToString(SCRIPT.getBytes(StandardCharsets.UTF_16LE));
            Process p = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-EncodedCommand", enc)
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            proc = p;
            in = new BufferedWriter(new OutputStreamWriter(p.getOutputStream(), StandardCharsets.UTF_8));
            Thread t = new Thread(() -> {
                try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                    String l;
                    while ((l = r.readLine()) != null) if (l.startsWith("DONE")) pending.updateAndGet(v -> Math.max(0, v - 1));
                } catch (IOException ignored) {
                }
                pending.set(0);
            }, "snow-jarvis-voz-lector");
            t.setDaemon(true);
            t.start();
        }

        synchronized void stop() {
            if (proc != null) proc.destroy();
            proc = null;
        }
    }

    private static final class Ears {
        private Process proc;
        private volatile boolean blocked;
        private long lastStart;

        private static final String SCRIPT = """
                Add-Type -AssemblyName System.Speech
                [Console]::OutputEncoding = (New-Object System.Text.UTF8Encoding $false)
                $ci = $null
                foreach ($r in [System.Speech.Recognition.SpeechRecognitionEngine]::InstalledRecognizers()) { if ($r.Culture.Name -eq '%LANG%') { $ci = $r.Culture; break } }
                if (-not $ci) { foreach ($r in [System.Speech.Recognition.SpeechRecognitionEngine]::InstalledRecognizers()) { if ($r.Culture.Name -like 'es*') { $ci = $r.Culture; break } } }
                if (-not $ci) { [Console]::Out.WriteLine('ERR:no-recognizer'); [Console]::Out.Flush(); exit }
                $e = New-Object System.Speech.Recognition.SpeechRecognitionEngine($ci)
                $e.LoadGrammar((New-Object System.Speech.Recognition.DictationGrammar))
                try { $e.SetInputToDefaultAudioDevice() } catch { [Console]::Out.WriteLine('ERR:no-mic'); [Console]::Out.Flush(); exit }
                [Console]::Out.WriteLine('READY'); [Console]::Out.Flush()
                while ($true) {
                  try { $r = $e.Recognize([TimeSpan]::FromSeconds(10)) } catch { Start-Sleep -Milliseconds 400; continue }
                  if ($r -ne $null -and $r.Confidence -ge 0.3 -and $r.Text) { [Console]::Out.WriteLine('TXT:' + $r.Text); [Console]::Out.Flush() }
                }
                """;

        boolean running() {
            return proc != null && proc.isAlive();
        }

        boolean canStart() {
            return WIN && proc == null && !blocked && System.currentTimeMillis() - lastStart > 30_000;
        }

        synchronized void start(String lang) {
            if (running() || !WIN) return;
            blocked = false;
            lastStart = System.currentTimeMillis();
            try {
                String enc = Base64.getEncoder().encodeToString(SCRIPT.replace("%LANG%", lang).getBytes(StandardCharsets.UTF_16LE));
                Process p = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-EncodedCommand", enc)
                        .redirectError(ProcessBuilder.Redirect.DISCARD).start();
                proc = p;
                Thread t = new Thread(() -> {
                    try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                        String l;
                        while ((l = r.readLine()) != null) {
                            if (l.startsWith("TXT:")) {
                                String text = l.substring(4);
                                MAIN.add(() -> heard(text));
                            } else if (l.equals("ERR:no-recognizer")) {
                                blocked = true;
                                MAIN.add(() -> say(tr() + "no encuentro un reconocedor de voz en español. En Windows: Configuración, Hora e idioma, Idioma y región, añade Español y su paquete de voz."));
                            } else if (l.equals("ERR:no-mic")) {
                                blocked = true;
                                MAIN.add(() -> say(tr() + "no puedo abrir el micrófono. Revisa que esté conectado y que Windows permita su uso."));
                            }
                        }
                    } catch (IOException ignored) {
                    }
                    synchronized (Ears.this) {
                        if (proc == p) proc = null;
                    }
                }, "snow-jarvis-oido");
                t.setDaemon(true);
                t.start();
            } catch (IOException e) {
                SnowCosmetics.LOG.warn("Jarvis micrófono: {}", e.toString());
            }
        }

        synchronized void stop() {
            if (proc != null) proc.destroy();
            proc = null;
        }
    }
}
