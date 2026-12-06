package cc.snow.cosmetics;

import cc.snow.cosmetics.ui.EmoteWheel;
import cc.snow.cosmetics.ui.Gfx;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public final class EmoteWheelScreen extends Screen {
    private final EmoteWheel wheel;

    public EmoteWheelScreen(int key) {
        super(Text.literal("Emotes"));
        wheel = new EmoteWheel(key);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        wheel.render(new Gfx(ctx, textRenderer), width, height, mouseX, mouseY);
        if (wheel.done() && client != null) client.setScreen(null);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
