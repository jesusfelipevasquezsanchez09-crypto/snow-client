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
    public boolean mouseClicked(net.minecraft.client.gui.Click click, boolean doubled) {
        return menu.click((int) (click.x() / menu.zoom()), (int) (click.y() / menu.zoom()), click.button()) || super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        menu.scroll(vertical);
        return true;
    }

    @Override
    public boolean charTyped(net.minecraft.client.input.CharInput input) {
        return menu.typed(input.asString()) || super.charTyped(input);
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyInput input) {
        return menu.key(input.key()) || super.keyPressed(input);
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
