package cc.snow.cosmetics;

import java.util.ArrayList;
import java.util.List;

public final class Catalog {
    public record Item(String id, String slot, String name, int rarityColor, boolean custom) {
    }

    public static final String CAPE_SNOW = "cape_snow_client";
    public static final String WINGS_NOCHE_AZUL = "wings_noche_azul";
    public static final String WINGS_DRAGON = "wings_dragon_lunar";
    public static final String WINGS_ANGEL = "wings_angel";
    public static final String WINGS_NEGRAS = "wings_negras";
    public static final String WINGS_SNOW = "wings_snow";
    public static final String HAT_CINTA = "hat_cinta_snow";
    public static final String CAPE_EMBLEM = "cape_emblema_snow";
    public static final String[][] THEMES = {{"galaxia", "Galaxia"}, {"nebulosa", "Nebulosa"}, {"nieve", "Nieve"}, {"negro", "Negro"}, {"cosmos", "Cosmos"}, {"fuego", "Fuego"}, {"aurora", "Aurora"}, {"oceano", "Océano"}, {"oro", "Oro"}};

    private static final java.util.Map<String, java.util.Map<String, String>> THEME_OF = new java.util.concurrent.ConcurrentHashMap<>();

    public static String theme(String id, String prefix) {
        if (id == null || !id.startsWith(prefix)) return null;
        String t = THEME_OF.computeIfAbsent(prefix, k -> new java.util.concurrent.ConcurrentHashMap<>()).computeIfAbsent(id, k -> {
            String s = k.substring(prefix.length());
            for (String[] th : THEMES) if (th[0].equals(s)) return s;
            return "";
        });
        return t.isEmpty() ? null : t;
    }
    public static final String PET_DRAGON_AZUL = "pet_dragon_azul";
    public static final String[][] PETS = {
            {PET_DRAGON_AZUL, "Dragón Azul", "Mascota 3D con 6 poses.", "Volando", "De pie", "Sentado", "Dormido", "Lanzando fuego", "Jugando"},
            {"pet_pinguino", "Pingüino Emperador", "Con bufanda: se desliza, baila y salta.", "Deslizándose", "Caminando", "Sentado", "Dormido", "Bailando", "Saltando"},
            {"pet_zorro", "Zorro Ártico", "Cola esponjosa: corre, aúlla y caza.", "Corriendo", "De pie", "Sentado", "Enroscado", "Aullando", "Cazando"},
            {"pet_buho", "Búho Nival", "Ojos dorados: vuela, ulula y gira la cabeza.", "Volando", "Vigilando", "Esponjado", "Dormido", "Ululando", "Saltando"}};

    public static String[] pet(String id) {
        for (String[] p : PETS) if (p[0].equals(id)) return p;
        return null;
    }

    public static String poseName(String petId, int i) {
        String[] p = pet(petId);
        return p != null && i >= 0 && i + 3 < p.length ? p[i + 3] : Config.PET_POSE_NAMES[Math.max(0, Math.min(i, Config.PET_POSE_NAMES.length - 1))];
    }

    private static final int LEGENDARY = 0xFFB23D, CUSTOM = 0x58D68D;

    private Catalog() {
    }

    public static List<Item> items() {
        List<Item> l = new ArrayList<>();
        if (Config.isOwned(CAPE_SNOW)) l.add(new Item(CAPE_SNOW, "cape", "Snow Client", LEGENDARY, false));
        if (Config.isOwned(CAPE_EMBLEM)) l.add(new Item(CAPE_EMBLEM, "cape", "Capa Emblema Snow", LEGENDARY, false));
        if (Config.isOwned(WINGS_DRAGON)) l.add(new Item(WINGS_DRAGON, "wings", "Alas de Dragón", LEGENDARY, false));
        if (Config.isOwned(WINGS_ANGEL)) l.add(new Item(WINGS_ANGEL, "wings", "Alas de Ángel", LEGENDARY, false));
        if (Config.isOwned(WINGS_NEGRAS)) l.add(new Item(WINGS_NEGRAS, "wings", "Alas Negras", LEGENDARY, false));
        if (Config.isOwned(WINGS_SNOW)) l.add(new Item(WINGS_SNOW, "wings", "Alas Snow", LEGENDARY, false));
        if (Config.isOwned(HAT_CINTA)) l.add(new Item(HAT_CINTA, "hat", "Cinta Snow", LEGENDARY, false));
        for (String[] t : THEMES) {
            if (Config.isOwned("cape_" + t[0])) l.add(new Item("cape_" + t[0], "cape", "Capa " + t[1], LEGENDARY, false));
            if (Config.isOwned("wings_" + t[0])) l.add(new Item("wings_" + t[0], "wings", "Alas " + t[1], LEGENDARY, false));
            if (Config.isOwned("hat_cinta_" + t[0])) l.add(new Item("hat_cinta_" + t[0], "hat", "Cinta " + t[1], LEGENDARY, false));
        }
        for (String[] p : PETS) if (Config.isOwned(p[0])) l.add(new Item(p[0], "pet", p[1], LEGENDARY, false));
        for (var e : Config.customCapes.entrySet())
            l.add(new Item(e.getKey(), "cape", Config.customNames.getOrDefault(e.getKey(), "Capa propia"), CUSTOM, true));
        return l;
    }

    public static boolean isWings(String id) {
        return WINGS_NOCHE_AZUL.equals(id) || WINGS_DRAGON.equals(id) || WINGS_ANGEL.equals(id) || WINGS_NEGRAS.equals(id) || WINGS_SNOW.equals(id) || theme(id, "wings_") != null;
    }

    public static List<Item> bySlot(String slot) {
        List<Item> l = new ArrayList<>();
        for (Item i : items()) if (i.slot().equals(slot)) l.add(i);
        return l;
    }
}
