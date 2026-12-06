package cc.snow.cosmetics;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import cc.snow.cosmetics.ui.ClientConfig;
import cc.snow.cosmetics.ui.Gfx;
import cc.snow.cosmetics.ui.Hud;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SnowCosmetics implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("snow_cosmetics");

    @Override
    public void onInitializeClient() {
        if (System.getProperty("snow.bench") != null) {
            try {
                Class.forName("cc.snow.cosmetics.mods.Bench").getMethod("init").invoke(null);
            } catch (Throwable t) {
                LOG.warn("[SnowBench] no disponible en esta versión: {}", t.toString());
            }
        }
        Config.load();
        cc.snow.cosmetics.ui.MenuData.MODS.removeIf(m -> !Hooks.supported(m.id()));
        ClientConfig.load();

        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, registrationHelper, context) -> {
            if (entityRenderer instanceof PlayerEntityRenderer playerRenderer) {
                registrationHelper.register(new CosmeticsFeature(playerRenderer));
            }
        });

        HudRenderCallback.EVENT.register((ctx, tick) -> {
            MinecraftClient c = MinecraftClient.getInstance();
            if (c.player == null || c.options.hudHidden || c.currentScreen instanceof SnowMenuScreen) return;
            Hud.drawLive(new Gfx(ctx, c.textRenderer), c.getWindow().getScaledWidth(), c.getWindow().getScaledHeight());
            Hooks.drawHud(ctx);
        });
        cc.snow.cosmetics.mods.Stats.init();
        Hooks.boot("cc.snow.cosmetics.mods.Features", "cc.snow.cosmetics.mods.Tweaks", "cc.snow.cosmetics.mods.WorldFx",
                "cc.snow.cosmetics.mods.Jarvis", "cc.snow.cosmetics.mods.Extras", "cc.snow.cosmetics.mods.Visuals",
                "cc.snow.cosmetics.mods.Skins3DFeature", "cc.snow.cosmetics.mods.ShulkerTip", "cc.snow.cosmetics.mods.WorldHook");

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (cc.snow.cosmetics.ui.SnowScreens.handles(screen)) {
                cc.snow.cosmetics.ui.SnowScreens.init(client, screen, scaledWidth, scaledHeight);
                return;
            }
            if (screen instanceof TitleScreen || screen instanceof SelectWorldScreen
                    || screen instanceof MultiplayerScreen || screen instanceof GameMenuScreen) {
                Screens.getButtons(screen).add(ButtonWidget.builder(Text.literal("Snow Menu"),
                        b -> client.setScreen(new SnowMenuScreen(screen))).dimensions(6, 6, 100, 20).build());
            }
        });

        KeyBinding open = KeyBindingHelper.registerKeyBinding(V.key("key.snow_cosmetics.open", GLFW.GLFW_KEY_RIGHT_SHIFT));
        KeyBinding emotes = KeyBindingHelper.registerKeyBinding(V.key("key.snow_cosmetics.emotes", GLFW.GLFW_KEY_B));

        if (Boolean.getBoolean("snow.perflog")) {
            final long[] pl = {0, 0};
            ClientTickEvents.END_CLIENT_TICK.register(client -> {
                if (client.world == null) return;
                pl[0] += V.fps();
                if (++pl[1] >= 100) {
                    long hf = cc.snow.cosmetics.ui.Hud.hudFrames;
                    LOG.info("[SnowPerf] fps={} hud={}us fills={} letras={}us",
                            pl[0] / pl[1],
                            hf == 0 ? 0 : cc.snow.cosmetics.ui.Hud.hudNs / 1000 / hf,
                            hf == 0 ? 0 : cc.snow.cosmetics.ui.Hud.hudFills / hf,
                            cc.snow.cosmetics.mods.Lyrics.perfFrames == 0 ? 0 : cc.snow.cosmetics.mods.Lyrics.perfNs / 1000 / cc.snow.cosmetics.mods.Lyrics.perfFrames);
                    cc.snow.cosmetics.mods.Lyrics.perfNs = cc.snow.cosmetics.mods.Lyrics.perfFrames = 0;
                    cc.snow.cosmetics.ui.Hud.hudNs = cc.snow.cosmetics.ui.Hud.hudFrames = cc.snow.cosmetics.ui.Hud.hudFills = 0;
                    pl[0] = pl[1] = 0;
                }
            });
        }
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            Config.pollFile();
            Perf.tick(client);
            RpcLog.tick(client);
            Ranks.poll();
            CapeManager.tick();
            Remote.poll(client);
            while (open.wasPressed()) {
                if (client.currentScreen == null && client.player != null) client.setScreen(new SnowMenuScreen());
            }
            while (emotes.wasPressed()) {
                if (client.currentScreen != null || client.player == null || !cc.snow.cosmetics.ui.SnowMenu.EMOTES_ON) continue;
                InputUtil.Key k = KeyBindingHelper.getBoundKeyOf(emotes);
                client.setScreen(new EmoteWheelScreen(k.getCategory() == InputUtil.Type.KEYSYM ? k.getCode() : -1));
            }
            cc.snow.cosmetics.emote.Emotes.tick(client);
            ClothCape.tick(client);
        });
        LOG.info("Snow Cosmetics listo (Shift derecho: menú, B: emotes).");
    }
}
