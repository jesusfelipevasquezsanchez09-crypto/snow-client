package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.Badge;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerListHud.class)
public abstract class PlayerListBadgeMixin {
    @Inject(method = "getPlayerName", at = @At("RETURN"), cancellable = true)
    private void snow$badge(PlayerListEntry entry, CallbackInfoReturnable<Text> cir) {
        Text t = Badge.badged(Badge.nameOf(entry), cir.getReturnValue());
        if (t != null) cir.setReturnValue(t);
    }
}
