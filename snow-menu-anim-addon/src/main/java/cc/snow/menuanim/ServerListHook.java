package cc.snow.menuanim;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;

/**
 * Cambia la lista de servidores de Minecraft por SnowServerScreen (tarjetas rectangulares con toda la info).
 * Carga SnowServerScreen por reflexion: si ese archivo se borra o falla, queda la lista normal de Minecraft.
 */
public final class ServerListHook {
    private static boolean failed;

    private ServerListHook() {
    }

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            if (failed) return;
            Screen s = c.currentScreen;
            if (s == null || s.getClass() != MultiplayerScreen.class) return;
            try {
                Screen parent = c.world != null ? new GameMenuScreen(true) : new TitleScreen();
                Object o = Class.forName("cc.snow.menuanim.SnowServerScreen").getConstructor(Screen.class).newInstance(parent);
                c.setScreen((Screen) o);
            } catch (Throwable t) {
                failed = true;
            }
        });
    }
}
