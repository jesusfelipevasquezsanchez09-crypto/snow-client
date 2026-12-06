package cc.snow.cosmetics.ui;

import cc.snow.cosmetics.emote.Emotes;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

public final class EmoteWheel {
    private static final int ACCENT = 0xFF7FD3FF;
    private final int key;
    private final long opened = System.currentTimeMillis();
    private int hover = -1;
    private boolean done;

    public EmoteWheel(int key) {
        this.key = key;
    }

    public boolean done() {
        return done;
    }

    public void render(Gfx g, int w, int h, int mx, int my) {
        int cx = w / 2, cy = h / 2, r = Math.min(78, Math.min(w, h) / 3);
        g.fill(0, 0, w, h, 0x66000000);
        int dx = mx - cx, dy = my - cy;
        hover = -1;
        if (dx * dx + dy * dy > 18 * 18) {
            double a = Math.atan2(dy, dx) + Math.PI / 2 + Math.PI / 8;
            hover = (int) Math.floor(((a % (Math.PI * 2)) + Math.PI * 2) % (Math.PI * 2) / (Math.PI / 4)) % 8;
        }
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4 - Math.PI / 2;
            int x = cx + (int) Math.round(Math.cos(a) * r), y = cy + (int) Math.round(Math.sin(a) * r);
            String id = ClientConfig.emotes[i];
            boolean on = i == hover;
            int s = on ? 17 : 15;
            g.fill(x - s, y - s, x + s, y + s, on ? 0xE0123A5C : 0xC0101722);
            int edge = on ? ACCENT : 0x804D6680;
            g.fill(x - s, y - s, x + s, y - s + 1, edge);
            g.fill(x - s, y + s - 1, x + s, y + s, edge);
            g.fill(x - s, y - s, x - s + 1, y + s, edge);
            g.fill(x + s - 1, y - s, x + s, y + s, edge);
            Icons.draw(g, id != null ? Icons.forEmote(id) : "plus", x, y, 1, id != null ? (on ? 0xFFFFFFFF : 0xFFE1E8F0) : 0xFF4D5766);
        }
        String label = "Emotes";
        if (hover >= 0 && ClientConfig.emotes[hover] != null) {
            for (MenuData.Emote e : MenuData.EMOTES) if (e.id().equals(ClientConfig.emotes[hover])) label = e.name();
        } else if (hover >= 0) label = "Vacío";
        g.fill(cx - 34, cy - 10, cx + 34, cy + 10, 0xD00B111A);
        g.bold(true);
        g.text(label, cx - g.width(label) / 2, cy - 4, hover >= 0 ? ACCENT : 0xFFB8C4D2);
        g.bold(false);
        String tip = "Suelta o haz clic · Esc para salir";
        g.text(tip, cx - g.width(tip) / 2, cy + r + 26, 0xFF8A99AA);

        MinecraftClient mc = MinecraftClient.getInstance();
        long win = mc.getWindow().getHandle();
        boolean held = key >= 0 && GLFW.glfwGetKey(win, key) == GLFW.GLFW_PRESS;
        boolean click = GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        if (System.currentTimeMillis() - opened > 120 && ((key >= 0 && !held) || click)) {
            if (hover >= 0 && ClientConfig.emotes[hover] != null) Emotes.play(ClientConfig.emotes[hover]);
            done = true;
        }
    }
}
