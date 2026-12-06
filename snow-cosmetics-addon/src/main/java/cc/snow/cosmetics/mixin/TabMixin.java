package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.Perf;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerListHud.class)
public abstract class TabMixin {
    @Shadow
    private Text header;
    @Shadow
    private Text footer;
    private Text snow$header, snow$footer;

    @Inject(method = "render", at = @At("HEAD"))
    private void snow$move(DrawContext ctx, int width, Scoreboard sb, ScoreboardObjective obj, CallbackInfo ci) {
        if (!Perf.tabOn) return;
        if (Perf.tabNoHeader) {
            snow$header = header;
            snow$footer = footer;
            header = null;
            footer = null;
        }
        float s = Perf.tabScale, cx = width / 2f;
        cc.snow.cosmetics.V.push(ctx, cx * (1 - s), Perf.tabY, s);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void snow$back(DrawContext ctx, int width, Scoreboard sb, ScoreboardObjective obj, CallbackInfo ci) {
        if (!Perf.tabOn) return;
        cc.snow.cosmetics.V.pop(ctx);
        if (snow$header != null || snow$footer != null) {
            header = snow$header;
            footer = snow$footer;
            snow$header = null;
            snow$footer = null;
        }
    }

    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V"), index = 4)
    private int snow$alpha(int color) {
        if (!Perf.tabOn || Perf.tabAlpha >= 1f) return color;
        int a = Math.round((color >>> 24) * Perf.tabAlpha);
        return (a << 24) | (color & 0xFFFFFF);
    }
}
