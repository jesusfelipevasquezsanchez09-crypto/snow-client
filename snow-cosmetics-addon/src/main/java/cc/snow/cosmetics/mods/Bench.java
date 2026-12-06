package cc.snow.cosmetics.mods;

import cc.snow.cosmetics.Config;
import cc.snow.cosmetics.Catalog;
import cc.snow.cosmetics.Engine;
import cc.snow.cosmetics.Remote;
import cc.snow.cosmetics.SnowCosmetics;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.server.integrated.IntegratedServer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

public final class Bench {
    private Bench() {
    }

    private static int phase, ticks;
    private static final List<Integer> FPS = new ArrayList<>();
    private static final String WORLD = System.getProperty("snow.bench.world", "New World");
    private static final boolean ENGINE = !"off".equals(System.getProperty("snow.bench.engine", "on"));
    private static final boolean HUD = !"off".equals(System.getProperty("snow.bench.hud", "on"));
    private static final boolean UI = System.getProperty("snow.bench.ui") != null;
    private static final int LOBBY = Integer.getInteger("snow.bench.lobby", 0);
    private static final int YAW = Integer.getInteger("snow.bench.yaw", 180);
    private static final boolean MIX = System.getProperty("snow.bench.mix") != null;
    private static final boolean COS = !"off".equals(System.getProperty("snow.bench.cos", "on"));

    public static void init() {
        Engine.on = ENGINE;
        SnowCosmetics.LOG.info("[SnowBench] preparado (mundo «{}», Snow Engine {})", WORLD, ENGINE ? "on" : "off");
        ClientTickEvents.END_CLIENT_TICK.register(Bench::tick);
    }

    private static void run(IntegratedServer s, String cmd) {
        s.getCommandManager().executeWithPrefix(s.getCommandSource(), cmd);
    }

    private static void setup(MinecraftClient c) {
        IntegratedServer s = c.getServer();
        if (s == null) return;
        s.execute(() -> {
            for (String r : new String[]{"doDaylightCycle false", "doWeatherCycle false", "doMobSpawning false", "randomTickSpeed 0", "sendCommandFeedback false",
                    "advance_time false", "advance_weather false", "spawn_mobs false", "random_tick_speed 0", "send_command_feedback false"})
                run(s, "gamerule " + r);
            run(s, "time set 6000");
            run(s, "weather clear");
            run(s, "gamemode creative @a");
            run(s, "kill @e[type=!minecraft:player]");
            run(s, "effect clear @a");
            run(s, "fill -64 150 -12 64 150 135 minecraft:glass");
            run(s, "fill -64 151 -12 64 160 135 minecraft:air");
            if (LOBBY > 0) {
                run(s, "tp @a 0 151 0 0 10");
                return;
            }
            for (int z = 8; z <= 124; z += 4)
                for (int x = -44; x <= 44; x += 4) {
                    run(s, "setblock " + x + " 151 " + z + " minecraft:oak_sign{front_text:{messages:['\"Snow\"','\"Client\"','\"Lobby\"','\"" + (x * 31 + z) + "\"']}}");
                    run(s, "setblock " + (x + 2) + " 151 " + z + " minecraft:chest");
                }
            for (int z = 10; z <= 120; z += 6)
                for (int x = -36; x <= 36; x += 6)
                    run(s, "summon minecraft:armor_stand " + x + " 152.5 " + z + " {CustomName:'\"Holograma\"',CustomNameVisible:1b,NoGravity:1b,Invisible:1b,Marker:1b}");
            for (int i = 0; i < 80; i++)
                run(s, "summon minecraft:cow " + (-40 + (i % 20) * 4) + " 151 " + (80 + (i / 20) * 10) + " {NoAI:1b,Silent:1b}");
            run(s, "tp @a 0 151 0 0 10");
        });
    }

    private static void lobby(MinecraftClient c) {
        if (c.world == null) return;
        String[] themes = new String[Catalog.THEMES.length];
        for (int i = 0; i < themes.length; i++) themes[i] = Catalog.THEMES[i][0];
        for (int i = 0; i < LOBBY; i++) {
            String name = "SnowBench" + i;
            com.mojang.authlib.GameProfile gp = new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)), name);
            net.minecraft.client.network.OtherClientPlayerEntity p = new net.minecraft.client.network.OtherClientPlayerEntity(c.world, gp);
            int row = i / 10, col = i % 10;
            p.refreshPositionAndAngles(-13.5 + col * 3, 151, 5 + row * 3.5, YAW, 0);
            p.setHeadYaw(YAW);
            p.setBodyYaw(YAW);
            p.setId(-1000 - i);
            c.world.addEntity(p);
            if (!COS) continue;
            String t = themes[i % themes.length];
            Remote.Look l = new Remote.Look();
            l.equipped.put("cape", "cape_" + t);
            l.equipped.put("wings", MIX && i % 3 == 1 ? Catalog.WINGS_NEGRAS : MIX && i % 3 == 2 ? Catalog.WINGS_SNOW : "wings_" + t);
            l.equipped.put("hat", "hat_cinta_" + t);
            if (i % 2 == 0) l.equipped.put("pet", Catalog.PETS[(i / 2) % Catalog.PETS.length][0]);
            Remote.benchLook(name, l);
        }
        SnowCosmetics.LOG.info("[SnowBench] lobby: {} jugadores, cosméticos {}", LOBBY, COS ? "on" : "off");
    }

    private static void tick(MinecraftClient c) {
        switch (phase) {
            case 0 -> {
                if (c.currentScreen instanceof TitleScreen && c.getOverlay() == null) {
                    if (UI && ++ticks < 60) {
                        if (ticks == 40) shot(c, "ui-0-titulo");
                        return;
                    }
                    ticks = 0;
                    phase = 1;
                    c.options.getMaxFps().setValue(260);
                    c.options.getEnableVsync().setValue(false);
                    c.options.getViewDistance().setValue(12);
                    if (c.getLevelStorage().levelExists(WORLD)) c.createIntegratedServerLoader().start(WORLD, () -> {
                    });
                    // crear{
                    else c.createIntegratedServerLoader().createAndStart(WORLD,
                            new net.minecraft.world.level.LevelInfo(WORLD, net.minecraft.world.GameMode.CREATIVE, false, net.minecraft.world.Difficulty.PEACEFUL, true,
                                    new net.minecraft.world.GameRules(), net.minecraft.resource.DataConfiguration.SAFE_MODE),
                            new net.minecraft.world.gen.GeneratorOptions(20261124L, false, false),
                            net.minecraft.world.gen.WorldPresets::createDemoOptions, c.currentScreen);
                    // crear}
                }
            }
            case 1 -> {
                if (c.player != null && c.world != null && c.getServer() != null && ++ticks > 60) {
                    setup(c);
                    phase = 2;
                    ticks = 0;
                }
            }
            case 2 -> {
                if (UI) {
                    ui(c, ++ticks);
                    return;
                }
                if (LOBBY > 0 && ticks == 20) lobby(c);
                if (++ticks >= 200) {
                    phase = 3;
                    ticks = 0;
                    FPS.clear();
                    cc.snow.cosmetics.Perf.cosNs = 0;
                }
            }
            case 3 -> {
                IntegratedServer s = c.getServer();
                if (s != null && ticks % 2 == 0) s.execute(() -> {
                    run(s, "particle minecraft:flame 0 154 90 6 2 6 0 60 force");
                    run(s, "particle minecraft:crit 0 153 60 6 2 6 0 40 force");
                    run(s, "particle minecraft:end_rod 0 152 8 2 1 2 0 10 force");
                });
                c.options.hudHidden = !HUD;
                if (c.player != null) {
                    c.player.setYaw(0);
                    c.player.setPitch(10);
                }
                if (++ticks % 20 == 0) FPS.add(c.getCurrentFps());
                if (ticks == 20 * 29) shot(c);
                if (ticks >= 20 * 30) {
                    report();
                    phase = 4;
                    c.scheduleStop();
                }
            }
            default -> {
            }
        }
    }

    private static void mods(boolean on) {
        for (String id : new String[]{"scoreboard", "hide-effects", "chat-tweaks", "tab"}) cc.snow.cosmetics.ui.ClientConfig.mod(id).on = on;
        cc.snow.cosmetics.ui.ClientConfig.mod("tab").o.put("Opacidad del Fondo", "0");
        cc.snow.cosmetics.ui.ClientConfig.mod("tab").o.put("Ocultar Encabezado y Pie", "true");
        cc.snow.cosmetics.ui.ClientConfig.mod("scoreboard").o.put("Opacidad del Fondo", "0");
        cc.snow.cosmetics.ui.ClientConfig.mod("chat-tweaks").o.put("Opacidad del Fondo", "0");
    }

    private static void chat(MinecraftClient c) {
        for (String m : new String[]{"<Tencito> bienvenidos a SnowMC", "<SantiivlogDev> probando el chat sin fondo", "[SnowMC] Evento en 5 minutos"})
            c.inGameHud.getChatHud().addMessage(net.minecraft.text.Text.literal(m));
    }

    private static void ui(MinecraftClient c, int t) {
        IntegratedServer s = c.getServer();
        if (t == 100 && s != null) s.execute(() -> {
            run(s, "scoreboard objectives add snow dummy \"SnowMC\"");
            run(s, "scoreboard objectives setdisplay sidebar snow");
            run(s, "scoreboard objectives setdisplay list snow");
            String[] names = {"Jugadores", "Monedas", "Rango", "Kills", "Muertes"};
            for (int i = 0; i < names.length; i++) run(s, "scoreboard players set " + names[i] + " snow " + (50 - i * 7));
            for (String e : new String[]{"speed", "night_vision", "strength", "jump_boost"}) run(s, "effect give @a minecraft:" + e + " 9999 0 false");
        });
        if (t == 110) mods(false);
        if (t == 130) {
            chat(c);
            c.inGameHud.getPlayerListHud().setHeader(net.minecraft.text.Text.literal("SnowMC Network - encabezado"));
            c.inGameHud.getPlayerListHud().setFooter(net.minecraft.text.Text.literal("tienda.snowmc.us - pie"));
        }
        if (t >= 130 && t < 205) c.options.playerListKey.setPressed(true);
        if (t == 205) c.options.playerListKey.setPressed(false);
        if (t == 160) shot(c, "ui-1-normal");
        if (t == 170) {
            mods(true);
            chat(c);
        }
        if (t == 200) shot(c, "ui-2-mods");
        if (t == 210) c.setScreen(new net.minecraft.client.gui.screen.GameMenuScreen(true));
        if (t == 240) shot(c, "ui-3-pausa");
        if (t == 250) c.setScreen(new cc.snow.cosmetics.SnowMenuScreen(null, "mods"));
        if (t == 290) shot(c, "ui-4-menu");
        if (t == 300) c.setScreen(new cc.snow.cosmetics.SnowMenuScreen(null, "settings"));
        if (t == 330) shot(c, "ui-5-ajustes");
        if (t == 340) {
            mods(false);
            phase = 4;
            c.scheduleStop();
        }
    }

    private static void shot(MinecraftClient c, String name) {
        try {
            net.minecraft.client.util.ScreenshotRecorder.saveScreenshot(c.runDirectory, name + ".png", c.getFramebuffer(), m -> {
            });
        } catch (Throwable ignored) {
        }
    }

    private static void shot(MinecraftClient c) {
        try {
            net.minecraft.client.util.ScreenshotRecorder.saveScreenshot(c.runDirectory, "snow-bench-" + (ENGINE ? "on" : "off") + "-hud" + (HUD ? Engine.hudHz : "off") + ".png", c.getFramebuffer(), t -> {
            });
        } catch (Throwable ignored) {
        }
    }

    private static void report() {
        double avg = FPS.stream().mapToInt(Integer::intValue).average().orElse(0);
        int min = FPS.stream().mapToInt(Integer::intValue).min().orElse(0);
        int max = FPS.stream().mapToInt(Integer::intValue).max().orElse(0);
        List<Integer> sorted = new ArrayList<>(FPS);
        sorted.sort(null);
        int low = sorted.isEmpty() ? 0 : sorted.get(Math.max(0, sorted.size() / 10));
        long frames = Math.max(1, FPS.stream().mapToLong(Integer::longValue).sum());
        String line = String.format("[SnowBench] " + (LOBBY > 0 ? "lobby=" + LOBBY + " cos=" + (COS ? "on" : "off") + " " : "") + "engine=%s hud=%s fps_media=%.1f min=%d p10=%d max=%d cos_us=%.1f muestras=%d %s",
                ENGINE ? "on" : "off", HUD ? "on" : "off", avg, min, low, max, cc.snow.cosmetics.Perf.cosNs / 1000.0 / frames, FPS.size(), FPS);
        SnowCosmetics.LOG.info(line);
        try {
            Files.writeString(Config.dir().resolve("snow-bench.txt"), line + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception ignored) {
        }
    }
}
