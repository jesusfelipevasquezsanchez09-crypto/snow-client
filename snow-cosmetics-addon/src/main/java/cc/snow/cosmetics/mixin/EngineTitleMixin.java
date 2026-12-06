package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.Engine;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftClient.class)
public abstract class EngineTitleMixin {
    @Inject(method = "getWindowTitle", at = @At("RETURN"), cancellable = true)
    private void snow$title(CallbackInfoReturnable<String> cir) {
        String t = cir.getReturnValue();
        if (Engine.on && t != null) cir.setReturnValue(t.replaceFirst("^Minecraft\\*? ?", "Snow Client "));
    }
}
