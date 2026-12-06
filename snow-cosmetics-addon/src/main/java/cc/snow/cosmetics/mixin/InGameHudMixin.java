package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.Extras;
import cc.snow.cosmetics.mods.O;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
    @Inject(method = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/scoreboard/ScoreboardObjective;)V", at = @At("HEAD"), cancellable = true)
    private void snow$sbPush(DrawContext ctx, net.minecraft.scoreboard.ScoreboardObjective obj, CallbackInfo ci) {
        if (O.on("scoreboard") && O.b("scoreboard", "Ocultar Scoreboard")) {
            ci.cancel();
            return;
        }
        cc.snow.cosmetics.V.push(ctx);
        if (!O.on("scoreboard")) return;
        int W = ctx.getScaledWindowWidth(), H = ctx.getScaledWindowHeight();
        float s = Math.max(50, Math.min(200, O.n("scoreboard", "Escala", 100))) / 100f;
        float off = O.n("scoreboard", "Posición Vertical", 0) * H / 200f;
        cc.snow.cosmetics.V.translate(ctx, W, H / 2f + off);
        cc.snow.cosmetics.V.scale(ctx, s);
        cc.snow.cosmetics.V.translate(ctx, -W, -H / 2f);
    }

    @Inject(method = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/scoreboard/ScoreboardObjective;)V", at = @At("RETURN"))
    private void snow$sbPop(DrawContext ctx, net.minecraft.scoreboard.ScoreboardObjective obj, CallbackInfo ci) {
        cc.snow.cosmetics.V.pop(ctx);
    }

    @org.spongepowered.asm.mixin.injection.Redirect(method = "method_55440",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/GameOptions;getTextBackgroundColor(F)I"))
    private int snow$sbBg(net.minecraft.client.option.GameOptions o, float fallback) {
        int c = o.getTextBackgroundColor(fallback);
        if (!O.on("scoreboard")) return c;
        int a = Math.round((c >>> 24) * Math.max(0, Math.min(100, O.n("scoreboard", "Opacidad del Fondo", 0))) / 100f);
        return (a << 24) | (c & 0xFFFFFF);
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void snow$cross(DrawContext ctx, RenderTickCounter tick, CallbackInfo ci) {
        if (cc.snow.cosmetics.Engine.hudCapturing) {
            ci.cancel();
            return;
        }
        if (O.on("crosshair") || O.on("attack-indicators")) {
            Extras.crosshair(ctx);
            if (O.on("crosshair")) ci.cancel();
        }
    }
}
