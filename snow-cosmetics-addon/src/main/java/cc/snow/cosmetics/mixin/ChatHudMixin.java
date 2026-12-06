package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.O;
import net.minecraft.client.gui.hud.ChatHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChatHud.class)
public abstract class ChatHudMixin {
    @ModifyVariable(method = "getMessageOpacityMultiplier", at = @At("HEAD"), argsOnly = true)
    private static int snow$age(int age) {
        if (!O.on("chat-tweaks")) return age;
        return age * 10 / Math.max(5, Math.min(60, O.n("chat-tweaks", "Duración (segundos)", 10)));
    }

    @ModifyConstant(method = {"addVisibleMessage", "addMessage(Lnet/minecraft/client/gui/hud/ChatHudLine;)V",
            "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;ILnet/minecraft/client/gui/hud/MessageIndicator;Z)V"},
            constant = @Constant(intValue = 100))
    private int snow$history(int max) {
        return O.on("chat-tweaks") && O.b("chat-tweaks", "Historial Largo") ? 1000 : max;
    }
}
