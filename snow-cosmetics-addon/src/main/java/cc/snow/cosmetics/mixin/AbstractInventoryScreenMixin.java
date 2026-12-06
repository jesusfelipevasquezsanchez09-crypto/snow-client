package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.O;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.AbstractInventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractInventoryScreen.class)
public abstract class AbstractInventoryScreenMixin {
    @Inject(method = "drawStatusEffects", at = @At("HEAD"), cancellable = true)
    private void snow$hideEffects(DrawContext context, int mouseX, int mouseY, CallbackInfo ci) {
        if (O.on("potion-effects") && O.b("potion-effects", "Ocultar Efectos de Inventario")) ci.cancel();
    }
}
