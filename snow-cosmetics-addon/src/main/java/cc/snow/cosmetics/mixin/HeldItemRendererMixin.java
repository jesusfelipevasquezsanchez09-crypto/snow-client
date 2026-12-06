package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.O;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.UseAction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @Shadow
    protected abstract void applyEquipOffset(MatrixStack matrices, Arm arm, float equipProgress);

    @Shadow
    protected abstract void applySwingOffset(MatrixStack matrices, Arm arm, float swingProgress);

    @Unique
    private static AbstractClientPlayerEntity snow$player;
    @Unique
    private static Hand snow$hand;
    @Unique
    private static ItemStack snow$item = ItemStack.EMPTY;
    @Unique
    private static float snow$swing;

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void snow$view(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand, float swing, ItemStack item,
                           float equip, MatrixStack m, VertexConsumerProvider vc, int light, CallbackInfo ci) {
        snow$player = player;
        snow$hand = hand;
        snow$item = item;
        snow$swing = swing;
        if (O.on("shield-tweaks") && O.b("shield-tweaks", "Escudo más Bajo") && item.isOf(net.minecraft.item.Items.SHIELD)) m.translate(0, -0.18, 0);
        if (!O.on("viewmodel")) return;
        m.translate(O.n("viewmodel", "Posición X", 0) / 100.0, O.n("viewmodel", "Posición Y", 0) / 100.0, O.n("viewmodel", "Posición Z", 0) / 100.0);
    }

    @Unique
    private static boolean snow$swingWhileUsing() {
        AbstractClientPlayerEntity p = snow$player;
        if (p == null || snow$swing <= 0f || !O.on("animations")) return false;
        if (!p.isUsingItem() || p.getActiveHand() != snow$hand) return false;
        UseAction ua = snow$item.getUseAction();
        if (ua == UseAction.EAT || ua == UseAction.DRINK) return O.b("animations", "Animación de Comer 1.7");
        String style = O.s("animations", "Estilo de Golpear");
        if (style.startsWith("Limpio")) return false;
        if (ua == UseAction.BLOCK) return true;
        return style.startsWith("1.7") && ua == UseAction.NONE;
    }

    @Redirect(method = "renderFirstPersonItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/HeldItemRenderer;applyEquipOffset(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/util/Arm;F)V"))
    private void snow$equip(HeldItemRenderer self, MatrixStack m, Arm arm, float equip) {
        applyEquipOffset(m, arm, equip);
        if (snow$swingWhileUsing()) applySwingOffset(m, arm, snow$swing);
    }

    @Redirect(method = "updateHeldItems", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerEntity;getAttackCooldownProgress(F)F"))
    private float snow$cooldownDip(ClientPlayerEntity p, float tickDelta) {
        if (O.on("animations") && !O.s("animations", "Estilo de Golpear").startsWith("Limpio")) return 1.0f;
        return p.getAttackCooldownProgress(tickDelta);
    }

    @ModifyVariable(method = "renderItem", at = @At("HEAD"), argsOnly = true)
    private int snow$handLight(int light) {
        return O.on("no-shading") && O.b("no-shading", "Afectar Ítems en Mano") ? 15728880 : light;
    }
}
