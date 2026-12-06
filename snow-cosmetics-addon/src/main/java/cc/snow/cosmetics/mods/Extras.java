package cc.snow.cosmetics.mods;

import cc.snow.cosmetics.ui.Hud;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.option.KeyBinding;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

public final class Extras {
    private Extras() {
    }

    private static final String[] MKEY = {"prev", "play", "next", "voldown", "volup"};
    private static final KeyBinding[] MEDIA = new KeyBinding[5];

    private static int[] mediaPos(int W, int H) {
        Hud.Widget w = null;
        for (Hud.Widget x : Hud.WIDGETS) if (x.id().equals("media-player")) w = x;
        return Hud.place(w, Media.W, Media.H, W, H);
    }

    public static void init() {
        cc.snow.cosmetics.Hooks.HUD.add(ctx -> hud((DrawContext) ctx));
        MouseTweaks.init();
        for (int i = 0; i < 5; i++)
            MEDIA[i] = KeyBindingHelper.registerKeyBinding(cc.snow.cosmetics.V.key("key.snow_cosmetics.media_" + MKEY[i], GLFW.GLFW_KEY_UNKNOWN));
        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            for (int i = 0; i < 5; i++) while (MEDIA[i].wasPressed()) if (O.on("media-player")) Media.press(i);
        });
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof ChatScreen || screen instanceof GameMenuScreen)) return;
            cc.snow.cosmetics.V.onMouseClick(screen, (mx, my, button) -> {
                if (!O.on("media-player") || button != 0) return true;
                int[] p = mediaPos(screen.width, screen.height);
                return !Media.click(p[0], p[1], mx, my);
            });
        });
    }

    private static int color(String c) {
        return c.startsWith("Verde") ? 0x48FF8C : c.startsWith("Blanco") ? 0xFFFFFF : 0x00F2FE;
    }

    public static void crosshair(DrawContext ctx) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || !c.options.getPerspective().isFirstPerson()) return;
        int cx = ctx.getScaledWindowWidth() / 2, cy = ctx.getScaledWindowHeight() / 2;
        if (O.on("crosshair")) {
            int col = 0xFF000000 | color(O.s("crosshair", "Color de Mira"));
            String st = O.s("crosshair", "Estilo");
            if (!st.startsWith("Punto")) {
                ctx.fill(cx - 6, cy, cx - 2, cy + 1, col);
                ctx.fill(cx + 3, cy, cx + 7, cy + 1, col);
                ctx.fill(cx, cy - 6, cx + 1, cy - 2, col);
                ctx.fill(cx, cy + 3, cx + 1, cy + 7, col);
            }
            if (!st.equals("Cruz")) ctx.fill(cx - 1, cy - 1, cx + 1, cy + 1, col);
        }
        if (O.on("attack-indicators")) {
            float p = c.player.getAttackCooldownProgress(0f);
            if (p < 1f) {
                int a = Math.max(20, O.n("attack-indicators", "Opacidad de Icono", 100)) * 255 / 100;
                boolean hotbar = O.s("attack-indicators", "Modo de Vista").startsWith("En Hotbar");
                int y = hotbar ? ctx.getScaledWindowHeight() - 30 : cy + 12;
                ctx.fill(cx - 10, y, cx + 10, y + 2, (a / 2 << 24) | 0x000000);
                ctx.fill(cx - 10, y, cx - 10 + Math.round(20 * p), y + 2, (a << 24) | 0xFFFFFF);
            }
        }
    }

    public static void hud(DrawContext ctx) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null) return;
        int W = ctx.getScaledWindowWidth(), H = ctx.getScaledWindowHeight();
        if (O.on("hurt-cam") && O.b("hurt-cam", "Efecto Rojo en Pantalla") && c.player.hurtTime > 0) {
            int a = Math.min(110, c.player.hurtTime * 14);
            ctx.fill(0, 0, W, H, (a << 24) | 0xFF0000);
        }
        OpticalAim.draw(ctx);
        Tweaks.vignette(ctx, W, H);
        if (Tweaks.snowInHud()) Tweaks.snow(ctx, W, H);
        if (O.on("potion-effects")) {
            Hud.Widget pw = null;
            for (Hud.Widget x : Hud.WIDGETS) if (x.id().equals("potion-effects")) pw = x;
            cc.snow.cosmetics.ui.Gfx g = new cc.snow.cosmetics.ui.Gfx(ctx, c.textRenderer);
            int[] ps = Hud.size(g, pw, false);
            int[] pp = Hud.place(pw, ps[0], ps[1], W, H);
            Hud.ICONS = (ix, iy, idx) -> cc.snow.cosmetics.ui.HudData.drawEffectIcon(ctx, idx, ix, iy);
            Hud.draw(g, pw, pp[0], pp[1], false);
            Hud.ICONS = null;
        }
        if (O.on("media-player")) {
            int[] p = mediaPos(W, H);
            Media.draw(ctx, p[0], p[1], c.currentScreen instanceof ChatScreen || c.currentScreen instanceof GameMenuScreen);
        }
        if (O.on("minimap")) {
            Hud.Box b = Hud.LIVE.get("minimap");
            if (b != null) Minimap.draw(ctx, b.x(), b.y(), b.w());
        }
        if (O.on("inventory-hud")) {
            Hud.Widget w = null;
            for (Hud.Widget x : Hud.WIDGETS) if (x.id().equals("inventory-hud")) w = x;
            int[] p = Hud.place(w, 148, 52, W, H);
            int a = O.n("inventory-hud", "Opacidad Fondo", 50) * 255 / 100;
            ctx.fill(p[0], p[1], p[0] + 148, p[1] + 52, a << 24);
            for (int i = 0; i < 27; i++) {
                ItemStack s = c.player.getInventory().getStack(9 + i);
                if (s.isEmpty()) continue;
                int x = p[0] + 2 + (i % 9) * 16, y = p[1] + 2 + (i / 9) * 16;
                ctx.drawItem(s, x, y);
                cc.snow.cosmetics.V.stackOverlay(ctx, c.textRenderer, s, x, y);
            }
        }
    }
}
