package cc.snow.cosmetics;

import cc.snow.cosmetics.ui.Gfx;
import cc.snow.cosmetics.ui.SnowMenu;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public final class SnowMenuScreen extends Screen {
    private final Screen parent;
    private final SnowMenu menu = new SnowMenu();

    public SnowMenuScreen() {
        this(null, null);
    }

    public SnowMenuScreen(Screen parent) {
        this(parent, null);
    }

    public SnowMenuScreen(Screen parent, String tab) {
        super(Text.literal("Snow Client"));
        this.parent = parent;
        menu.open(tab);
    }

    @Override
    protected void init() {
        menu.frame(width, height);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        menu.frame(width, height);
        float z = menu.zoom();
        Gfx g = new Gfx(ctx, textRenderer);
        Gfx.zoom = z;
        g.push(0, 0, z);
        menu.render(g, (int) (mouseX / z), (int) (mouseY / z));
        g.pop();
        Gfx.zoom = 1f;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        return menu.click((int) (x / menu.zoom()), (int) (y / menu.zoom()), button) || super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        menu.scroll(vertical);
        return true;
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        return menu.typed(String.valueOf(chr)) || super.charTyped(chr, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return menu.key(keyCode) || super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void close() {
        if (menu.back()) return;
        menu.onClose();
        if (client != null) client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
