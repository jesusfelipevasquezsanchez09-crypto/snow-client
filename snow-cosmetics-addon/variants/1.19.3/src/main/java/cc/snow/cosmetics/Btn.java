package cc.snow.cosmetics;

import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

final class Btn {
    private Btn() {
    }

    static Builder builder(Text text, ButtonWidget.PressAction action) {
        return new Builder(text, action);
    }

    static final class Builder {
        private final Text text;
        private final ButtonWidget.PressAction action;
        private int x, y, w, h;

        Builder(Text text, ButtonWidget.PressAction action) {
            this.text = text;
            this.action = action;
        }

        Builder dimensions(int x, int y, int w, int h) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            return this;
        }

        ButtonWidget build() {
            return ButtonWidget.builder(text, action).dimensions(x, y, w, h).build();
        }
    }
}
