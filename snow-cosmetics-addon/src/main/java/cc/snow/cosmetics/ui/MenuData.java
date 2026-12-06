package cc.snow.cosmetics.ui;

import java.util.ArrayList;
import java.util.List;

public final class MenuData {
    public record Opt(String type, String label, int min, int max, String def, String[] options) {
    }

    public record Mod(String id, String name, String cat, String desc, boolean isNew, boolean on, List<Opt> opts) {
    }

    public record Emote(String id, String name, String cat, String desc, boolean isNew) {
    }

    public record Setting(String id, String group, String label, String desc, String type, int min, int max, String def, String[] options, String unit) {
    }

    public static final List<Mod> MODS = new ArrayList<>();
    public static final List<Emote> EMOTES = new ArrayList<>();
    public static final List<Setting> SETTINGS = new ArrayList<>();
    public static final String[] SETTING_GROUPS = {"General", "Interfaz", "Cosméticos"};
    public static final String[] PROFILE_PRESETS = {"Default", "PvP", "Survival"};
    public static final String[][] PRESET_MODS = {{}, {"cps-counter", "keystrokes", "ping", "fps-display", "armor-status", "combo-counter", "reach-display", "toggle-sprint", "fov-changer", "pearl-cooldown", "gapple-cooldown"}, {"fps-display", "saturation", "armor-status", "direction-hud", "zoom", "toggle-sprint", "coordinates"}};

    private MenuData() {
    }

    private static Opt r(String label, int min, int max, int def) {
        return new Opt("range", label, min, max, String.valueOf(def), null);
    }

    private static Opt t(String label, boolean def) {
        return new Opt("toggle", label, 0, 0, String.valueOf(def), null);
    }

    private static Opt s(String label, String def, String... options) {
        return new Opt("select", label, 0, 0, def, options);
    }

    private static Opt k(String label, int def) {
        return new Opt("key", label, 0, 0, String.valueOf(def), null);
    }

    private static void mod(String id, String name, String cat, String desc, boolean isNew, boolean on, Opt... opts) {
        MODS.add(new Mod(id, name, cat, desc, isNew, on, List.of(opts)));
    }

    private static void emote(String id, String name, String cat, String desc, boolean isNew) {
        EMOTES.add(new Emote(id, name, cat, desc, isNew));
    }

    private static void set(String id, String group, String label, String desc, String type, int min, int max, String def, String unit, String... options) {
        SETTINGS.add(new Setting(id, group, label, desc, type, min, max, def, options, unit));
    }

    static {
        mod("cape-physics", "Capa Realista", "tweaks", "La capa ondea como tela al correr, saltar y caer, igual que en los demás clientes (Wavey Capes).", true, true,
            s("Estilo", "Tela (física)", "Tela (física)", "Curva suave"),
            r("Fuerza del Viento", 0, 200, 100),
            t("Ondeo al Correr", true));
        mod("lyrics", "Letras de Canciones", "hud", "La letra sincronizada de la canción que suena en tu PC (Spotify, YouTube, Apple Music…): en pantalla o como hologramas en el mundo.", true, false,
            s("Modo", "Adelante (donde miras)", "Adelante (donde miras)", "Pantalla", "Al lado (derecha)", "Al lado (izquierda)", "En paredes", "En el cielo"),
            s("Fuente", "Snow Negrita", "Snow", "Snow Negrita", "Bebas Neue", "Pacifico", "Retro Píxel", "Rotulador", "Deportiva", "Minecraft"),
            s("Animación", "Deslizar", "Deslizar", "Desvanecer", "Máquina de escribir", "Karaoke", "Rebote", "Zoom", "Ola", "Ninguna"),
            s("Color", "Degradado", "Degradado", "Blanco", "Acento", "Hielo", "Fuego", "Arcoíris", "Oscuro"),
            t("Brillo", true),
            t("Notas Musicales", true),
            s("Posición", "Abajo Centro", "Abajo Centro", "Arriba Centro", "Centro"),
            r("Escala", 50, 200, 120),
            r("Tamaño en el Mundo", 50, 200, 100),
            t("Mostrar Línea Siguiente", true),
            t("Mostrar Título", true),
            t("Fondo", false),
            r("Ajuste de Tiempo (ms)", -3000, 3000, 0));
        mod("toggle-sprint", "Toggle Sprint", "tweaks", "Mantiene el esprint activo automáticamente.", false, true,
            t("Texto en Pantalla", true),
            s("Texto Personalizado", "[Sprinting (Toggled)]", "[Sprinting (Toggled)]", "[Sprint]", "Sprint ON"),
            s("Color de Texto", "Blanco", "Blanco", "Cian", "Verde Neón"));
        mod("zoom", "Zoom", "tweaks", "Acerca la cámara suavemente con una tecla.", false, true,
            k("Tecla", 67),
            t("Sensibilidad Suave", true),
            r("Nivel de Zoom", 2, 10, 4),
            t("Transición Cinemática", true));
        mod("ping", "Ping Display", "hud", "Muestra la latencia en ms con el servidor.", false, true,
            s("Formato de Texto", "Ping: 45ms", "Ping: 45ms", "45ms"),
            t("Color Dinámico según Ping", true));
        mod("saturation", "Saturation", "hud", "Muestra el nivel exacto de saturación de comida.", false, true,
            t("Renderizar en Corazones", true),
            t("Mostrar Valor Numérico", false));
        mod("fov-changer", "FOV Changer", "tweaks", "Fija el campo de visión bloqueando el estiramiento.", false, true,
            t("Efecto de Velocidad (Speed FOV)", false),
            r("FOV Máximo", 70, 120, 90));
        mod("freelook", "Freelook", "tweaks", "Inspección 360° alrededor del personaje.", false, false,
            k("Tecla", 342),
            t("Invertir Eje X", false),
            t("Volver a 1ra Persona al Soltar", true));
        mod("hurt-cam", "Hurt Cam", "tweaks", "Modifica o quita la sacudida de daño.", false, false,
            r("Intensidad de Sacudida", 0, 100, 0),
            t("Efecto Rojo en Pantalla", false));
        mod("cps-counter", "CPS Counter", "hud", "Muestra clicks por segundo en vivo.", false, true,
            t("Mostrar Clic Izquierdo y Derecho", true),
            s("Color de Texto", "Cian", "Cian", "Blanco"));
        mod("keystrokes", "Keystrokes", "hud", "Renderiza teclas WASD y clicks en pantalla.", false, true,
            t("Mostrar Barra de Espacio", true),
            s("Color de Tecla al Presionar", "Cian Neón", "Cian Neón", "Blanco"));
        mod("fullbright", "Fullbright", "tweaks", "Visión nocturna permanente al máximo gamma.", false, false,
            r("Nivel de Gamma", 100, 1000, 500));
        mod("armor-status", "Armor Status", "hud", "Durabilidad de piezas de armadura e ítems.", false, true,
            t("Mostrar Porcentaje", true),
            s("Orientación", "Vertical", "Vertical", "Horizontal"));
        mod("fps-display", "FPS Display", "hud", "Contador de cuadros por segundo.", false, true,
            t("Sombra de Texto", true));
        mod("combo-counter", "Combo Counter", "combat", "Cuenta golpes consecutivos conectados.", false, false,
            s("Texto Personalizado", "Hits", "Hits", "Combo", "x"));
        mod("direction-hud", "Direction HUD", "hud", "Brújula superior en pantalla.", false, true,
            t("Mostrar Grados", true));
        mod("reach-display", "Reach Display", "combat", "Distancia en bloques de cada golpe.", false, false,
            s("Unidad", "Bloques (3.00m)", "Bloques (3.00m)", "Sencillo (3.0)"));
        mod("coordinates", "Coordinates", "hud", "Muestra tus coordenadas X, Y, Z en pantalla.", false, false,
            s("Posición", "Arriba Izquierda", "Arriba Izquierda", "Arriba Centro", "Arriba Derecha", "Abajo Izquierda", "Abajo Derecha"),
            t("Mostrar Dirección", true),
            t("Decimales", false),
            r("Escala", 50, 200, 100));
        mod("tab", "Tab (Lista de Jugadores)", "hud", "Fondo, encabezado, altura y tamaño de la lista de jugadores (tecla Tab).", true, false,
            r("Opacidad del Fondo", 0, 100, 50),
            t("Ocultar Encabezado y Pie", false),
            r("Altura (%)", 0, 70, 0),
            r("Tamaño", 50, 150, 100));
        mod("scoreboard", "Scoreboard", "hud", "Configura la tabla lateral del servidor: fondo, números, tamaño y posición, u ocúltala.", true, false,
            t("Ocultar Scoreboard", false),
            r("Opacidad del Fondo", 0, 100, 0),
            t("Mostrar Números Rojos", false),
            r("Escala", 50, 200, 100),
            r("Posición Vertical", -50, 50, 0));
        mod("hide-effects", "Ocultar Iconos de Efectos", "hud", "Quita los iconos de pociones y efectos de arriba a la derecha de la pantalla.", true, false);
        mod("low-fire", "Low Fire", "tweaks", "Baja el fuego de la pantalla para ver mejor.", false, false,
            r("Altura del Fuego", 0, 100, 40),
            r("Opacidad", 0, 100, 70));
        mod("toggle-sneak", "Toggle Sneak", "tweaks", "Agacharse sin mantener pulsada la tecla.", false, false,
            t("Mostrar Estado en HUD", true),
            s("Posición", "Abajo Izquierda", "Arriba Izquierda", "Arriba Centro", "Arriba Derecha", "Abajo Izquierda", "Abajo Derecha"));
        mod("chat-tweaks", "Chat Tweaks", "tweaks", "Configura el chat: fondo, texto, tamaño, ancho y duración.", true, false,
            r("Opacidad del Fondo", 0, 100, 0),
            r("Opacidad del Texto", 10, 100, 100),
            r("Tamaño", 50, 150, 100),
            r("Ancho (%)", 30, 100, 100),
            r("Duración (segundos)", 5, 60, 10),
            t("Historial Largo", true));
        mod("own-nametag", "Own Nametag", "tweaks", "Muestra tu propio nombre sobre la cabeza en tercera persona (F5).", true, true);
        mod("pearl-cooldown", "Pearl Cooldown", "combat", "Tiempo de espera de la perla de ender.", false, false,
            s("Posición", "Abajo Centro", "Abajo Centro", "Centro", "Abajo Derecha"),
            t("Mostrar Barra", true),
            t("Mostrar Segundos", true));
        mod("gapple-cooldown", "Gapple Cooldown", "combat", "Recarga de manzanas doradas y encantadas.", false, false,
            s("Posición", "Abajo Centro", "Abajo Centro", "Centro", "Abajo Derecha"),
            t("Mostrar Barra", true),
            t("Mostrar Segundos", true));
        mod("particle-control", "Particle Control", "tweaks", "Reduce o quita partículas para ganar FPS.", false, false,
            r("Cantidad (%)", 0, 100, 50),
            t("Ocultar Humo", true),
            t("Ocultar Lluvia", false),
            t("Ocultar Fuego", false));
        emote("wave", "Saludo", "saludo", "Saluda moviendo la mano.", false);
        emote("salute", "Saludo militar", "saludo", "Llévate la mano a la frente.", false);
        emote("bow", "Reverencia", "saludo", "Una inclinación elegante.", false);
        emote("clap", "Aplaudir", "saludo", "Aplausos para el rival.", false);
        emote("dance", "Baile Snow", "baile", "El baile oficial del cliente.", true);
        emote("floss", "Floss", "baile", "Balancea los brazos al ritmo.", false);
        emote("dab", "Dab", "baile", "Clásico entre los clásicos.", false);
        emote("spin", "Giro", "baile", "Gira sobre ti mismo.", false);
        emote("flex", "Fuerza", "accion", "Presume bíceps.", false);
        emote("cheer", "Celebrar", "accion", "Brazos arriba tras ganar.", false);
        emote("sit", "Sentarse", "accion", "Siéntate en el suelo.", false);
        emote("sleep", "Dormir", "accion", "Zzz... con partículas de sueño.", false);
        emote("point", "Señalar", "accion", "Señala hacia donde miras.", false);
        emote("facepalm", "Facepalm", "accion", "Cuando algo sale mal.", false);
        emote("love", "Corazón", "saludo", "Lanza un corazón de nieve.", true);
        emote("rage", "Furia", "accion", "Puños al aire, humo azul.", true);
        set("tutorial", "General", "Mostrar consejos", "Pista corta en la parte baja del inicio.", "toggle", 0, 0, "true", "");
        set("sounds", "General", "Sonidos del menú", "Clics con tono distinto al activar o desactivar.", "toggle", 0, 0, "true", "");
        set("reduceAnim", "General", "Reducir animaciones", "Sin nieve ni parpadeos: ideal para PCs lentos.", "toggle", 0, 0, "false", "");
        set("accent", "Interfaz", "Color del menú", "Color de acento de todo el menú.", "select", 0, 0, "Cian", "", "Cian", "Violeta", "Rosa", "Verde", "Naranja");
        set("snow", "Interfaz", "Nieve animada", "Copos cayendo detrás del menú.", "toggle", 0, 0, "true", "");
        set("bgop", "Interfaz", "Opacidad del fondo", "Qué tan oscuro es el fondo.", "range", 30, 100, "80", "%");
        set("showOwn", "Cosméticos", "Mostrar mis cosméticos", "Dibuja tu capa, alas y mascota.", "toggle", 0, 0, "true", "");
        set("showOthers", "Cosméticos", "Ver cosméticos de otros", "Los de quienes usan Snow Client.", "toggle", 0, 0, "true", "");
        set("badge", "Cosméticos", "Logo Snow junto al nombre", "En el nametag y la lista de jugadores.", "toggle", 0, 0, "true", "");
    }
}
