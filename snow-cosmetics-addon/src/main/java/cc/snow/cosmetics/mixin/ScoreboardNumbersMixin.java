package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.O;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(InGameHud.class)
public abstract class ScoreboardNumbersMixin {
    @org.spongepowered.asm.mixin.injection.ModifyArg(method = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/scoreboard/ScoreboardObjective;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/scoreboard/ScoreboardObjective;getNumberFormatOr(Lnet/minecraft/scoreboard/number/NumberFormat;)Lnet/minecraft/scoreboard/number/NumberFormat;"))
    private net.minecraft.scoreboard.number.NumberFormat snow$sbNumbers(net.minecraft.scoreboard.number.NumberFormat def) {
        return O.on("scoreboard") && !O.b("scoreboard", "Mostrar Números Rojos") ? net.minecraft.scoreboard.number.BlankNumberFormat.INSTANCE : def;
    }
}
