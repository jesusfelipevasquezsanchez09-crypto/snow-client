package cc.snow.cosmetics;

import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public final class Buttons {
    private Buttons() {
    }

    public static ButtonWidget make(String label, ButtonWidget.PressAction action) {
        return ButtonWidget.builder(Text.literal(label), action).dimensions(0, 0, 20, 20).build();
    }
}
