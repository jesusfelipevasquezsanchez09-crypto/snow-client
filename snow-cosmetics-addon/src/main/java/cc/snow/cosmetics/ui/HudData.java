package cc.snow.cosmetics.ui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import org.lwjgl.glfw.GLFW;

public final class HudData {
    private HudData() {
    }

    private static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }

    public static int fps() {
        return cc.snow.cosmetics.V.fps();
    }

    public static int ping() {
        MinecraftClient c = mc();
        if (c.player == null || c.getNetworkHandler() == null) return -1;
        var e = c.getNetworkHandler().getPlayerListEntry(c.player.getUuid());
        return e == null ? -1 : e.getLatency();
    }

    public static String server() {
        var s = mc().getCurrentServerEntry();
        return s == null ? null : s.address;
    }

    public static float saturation() {
        MinecraftClient c = mc();
        return c.player == null ? 0f : c.player.getHungerManager().getSaturationLevel();
    }

    public static float yaw() {
        MinecraftClient c = mc();
        return c.player == null ? 0f : c.player.getYaw();
    }

    public static int armor(int slot) {
        MinecraftClient c = mc();
        if (c.player == null) return -1;
        ItemStack s = c.player.getInventory().getStack(39 - slot);
        if (s.isEmpty()) return -1;
        int max = s.getMaxDamage();
        return max <= 0 ? 100 : Math.max(0, 100 - s.getDamage() * 100 / max);
    }

    public static boolean key(int k) {
        var o = mc().options;
        return switch (k) {
            case 0 -> o.forwardKey.isPressed();
            case 1 -> o.leftKey.isPressed();
            case 2 -> o.backKey.isPressed();
            case 3 -> o.rightKey.isPressed();
            default -> o.jumpKey.isPressed();
        };
    }

    public static boolean mouse(int b) {
        MinecraftClient c = mc();
        if (c.currentScreen != null || c.getWindow() == null) return false;
        return GLFW.glfwGetMouseButton(c.getWindow().getHandle(), b) == GLFW.GLFW_PRESS;
    }

    public static java.util.List<String> effects() {
        MinecraftClient c = mc();
        java.util.List<String> out = new java.util.ArrayList<>();
        if (c.player == null) return out;
        for (var e : c.player.getStatusEffects()) {
            String n = e.getEffectType().value().getName().getString();
            int lvl = e.getAmplifier() + 1;
            String t = e.isInfinite() ? "∞" : (e.getDuration() / 20 / 60) + ":" + String.format("%02d", e.getDuration() / 20 % 60);
            out.add(n + (lvl > 1 ? " " + lvl : "") + "  " + t);
        }
        return out;
    }

    public static java.util.List<String[]> effectRows() {
        MinecraftClient c = mc();
        java.util.List<String[]> out = new java.util.ArrayList<>();
        if (c.player == null) return out;
        for (var e : c.player.getStatusEffects()) {
            int lvl = e.getAmplifier() + 1;
            String t = e.isInfinite() ? "∞" : (e.getDuration() / 20 / 60) + ":" + String.format("%02d", e.getDuration() / 20 % 60);
            out.add(new String[]{e.getEffectType().value().getName().getString() + (lvl > 1 ? " " + lvl : ""), t});
        }
        return out;
    }

    public static void drawEffectIcon(net.minecraft.client.gui.DrawContext ctx, int idx, int x, int y) {
        MinecraftClient c = mc();
        if (c.player == null) return;
        int i = 0;
        for (var e : c.player.getStatusEffects()) {
            if (i++ != idx) continue;
            cc.snow.cosmetics.V.effectIcon(ctx, e, x, y);
            return;
        }
    }

    public static int combo() {
        return cc.snow.cosmetics.mods.Stats.combo;
    }

    public static double reach() {
        return cc.snow.cosmetics.mods.Stats.lastReach;
    }

    public static float health() {
        MinecraftClient c = mc();
        return c.player == null ? 0f : c.player.getHealth();
    }

    public static float maxHealth() {
        MinecraftClient c = mc();
        return c.player == null ? 20f : c.player.getMaxHealth();
    }

    public static boolean sprinting() {
        MinecraftClient c = mc();
        return ClientConfig.mod("toggle-sprint").on && c.player != null && c.player.isSprinting();
    }

    public static boolean sneaking() {
        MinecraftClient c = mc();
        return c.player != null && c.player.isSneaking();
    }

    public static double[] pos() {
        MinecraftClient c = mc();
        return c.player == null ? new double[3] : new double[]{c.player.getX(), c.player.getY(), c.player.getZ()};
    }

    public static String biome() {
        MinecraftClient c = mc();
        if (c.player == null || c.world == null) return "";
        var key = c.world.getBiome(c.player.getBlockPos()).getKey();
        if (key.isEmpty()) return "?";
        var id = key.get().getValue();
        return net.minecraft.text.Text.translatable("biome." + id.getNamespace() + "." + id.getPath()).getString();
    }

    public static int biomeColor() {
        MinecraftClient c = mc();
        if (c.player == null || c.world == null) return 0xFFFFFFFF;
        return 0xFF000000 | c.world.getBiome(c.player.getBlockPos()).value().getGrassColorAt(c.player.getX(), c.player.getZ());
    }

    public static long timeOfDay() {
        MinecraftClient c = mc();
        return c.world == null ? 0 : c.world.getTimeOfDay();
    }

    public static int[] light() {
        MinecraftClient c = mc();
        if (c.player == null || c.world == null) return new int[]{0, 0};
        var p = c.player.getBlockPos();
        return new int[]{c.world.getLightLevel(net.minecraft.world.LightType.BLOCK, p), c.world.getLightLevel(net.minecraft.world.LightType.SKY, p)};
    }

    public static int[] players() {
        MinecraftClient c = mc();
        if (c.getNetworkHandler() == null) return new int[]{0, -1};
        int on = c.getNetworkHandler().getPlayerList().size();
        var s = c.getCurrentServerEntry();
        return new int[]{on, s != null && s.players != null ? s.players.max() : -1};
    }

    public static float[] xp() {
        MinecraftClient c = mc();
        if (c.player == null) return new float[3];
        return new float[]{c.player.experienceLevel, c.player.experienceProgress, c.player.totalExperience};
    }

    public static int count(String kind) {
        MinecraftClient c = mc();
        if (c.player == null) return 0;
        int n = 0;
        var inv = c.player.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack s = inv.getStack(i);
            if (s.isEmpty()) continue;
            var it = s.getItem();
            boolean m = switch (kind) {
                case "Perlas" -> it == net.minecraft.item.Items.ENDER_PEARL;
                case "Manzanas Doradas" -> it == net.minecraft.item.Items.GOLDEN_APPLE || it == net.minecraft.item.Items.ENCHANTED_GOLDEN_APPLE;
                case "Pociones" -> it instanceof net.minecraft.item.PotionItem;
                case "Flechas" -> it instanceof net.minecraft.item.ArrowItem;
                case "Bloques" -> it instanceof net.minecraft.item.BlockItem;
                default -> false;
            };
            if (m) n += s.getCount();
        }
        return n;
    }

    public static ItemStack held() {
        MinecraftClient c = mc();
        return c.player == null ? ItemStack.EMPTY : c.player.getMainHandStack();
    }

    public static Object[] heldInfo() {
        ItemStack s = held();
        if (s.isEmpty()) return null;
        int dur = s.getMaxDamage() > 0 ? Math.max(0, 100 - s.getDamage() * 100 / s.getMaxDamage()) : -1;
        int total = 0;
        var inv = mc().player.getInventory();
        for (int i = 0; i < inv.size(); i++) if (inv.getStack(i).isOf(s.getItem())) total += inv.getStack(i).getCount();
        return new Object[]{s.getName().getString(), dur, total};
    }

    public static int[] air() {
        MinecraftClient c = mc();
        return c.player == null ? new int[]{300, 300} : new int[]{c.player.getAir(), c.player.getMaxAir()};
    }

    public static Object[] target() {
        var t = cc.snow.cosmetics.mods.Stats.target();
        MinecraftClient c = mc();
        if (t == null || c.player == null) return null;
        return new Object[]{t.getName().getString(), t.getHealth(), t.getMaxHealth(), t.getArmor(), c.player.distanceTo(t)};
    }
}
