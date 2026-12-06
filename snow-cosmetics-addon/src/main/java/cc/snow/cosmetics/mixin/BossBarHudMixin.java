package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.O;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.BossBarHud;
import net.minecraft.entity.boss.BossBar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BossBarHud.class)
public abstract class BossBarHudMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void snow$push(DrawContext ctx, CallbackInfo ci) {
        cc.snow.cosmetics.V.push(ctx);
        if (!O.on("boss-bar")) return;
        int W = ctx.getScaledWindowWidth();
        float s = Math.max(50, Math.min(200, O.n("boss-bar", "Escala", 100))) / 100f;
        String pos = O.s("boss-bar", "Posición");
        float cx = pos.endsWith("Izquierda") ? 91 * s + 4 : pos.endsWith("Derecha") ? W - 91 * s - 4 : W / 2f;
        cc.snow.cosmetics.V.translate(ctx, cx, 0);
        cc.snow.cosmetics.V.scale(ctx, s);
        cc.snow.cosmetics.V.translate(ctx, -W / 2f, 0);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void snow$pop(DrawContext ctx, CallbackInfo ci) {
        cc.snow.cosmetics.V.pop(ctx);
    }

    @Inject(method = "renderBossBar(Lnet/minecraft/client/gui/DrawContext;IILnet/minecraft/entity/boss/BossBar;)V", at = @At("HEAD"), cancellable = true)
    private void snow$bar(DrawContext ctx, int x, int y, BossBar bar, CallbackInfo ci) {
        if (O.on("boss-bar") && !O.b("boss-bar", "Mostrar Barra")) ci.cancel();
    }

    @org.spongepowered.asm.mixin.injection.ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;III)I"), index = 4)
    private int snow$name(int color) {
        return O.on("boss-bar") && !O.b("boss-bar", "Mostrar Nombre") ? 0x04000000 | (color & 0xFFFFFF) : color;
    }
}
