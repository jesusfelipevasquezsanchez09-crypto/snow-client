package cc.snow.cosmetics.mods;

import cc.snow.cosmetics.ui.ClientConfig;

public final class O {
    private O() {
    }

    public static boolean on(String id) {
        return ClientConfig.mod(id).on;
    }

    public static String s(String id, String label) {
        String v = ClientConfig.opt(id, label);
        return v == null ? "" : v;
    }

    public static boolean b(String id, String label) {
        return "true".equals(s(id, label));
    }

    public static int n(String id, String label, int def) {
        try {
            return Integer.parseInt(s(id, label).trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
