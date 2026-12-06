package cc.snow.cosmetics.mixin;

import net.minecraft.client.gui.widget.ClickableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClickableWidget.class)
public interface WidgetSizeAccessor {
    @Accessor("height")
    void snow$setHeight(int height);
}
