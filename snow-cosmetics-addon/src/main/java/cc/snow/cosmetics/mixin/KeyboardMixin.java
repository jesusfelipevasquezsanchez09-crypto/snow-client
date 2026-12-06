package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.Features;
import net.minecraft.client.Keyboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Keyboard.class)
public abstract class KeyboardMixin {
    @Inject(method = "onKey", at = @At("HEAD"), cancellable = true)
    private void snow$key(long window, int key, int scancode, int action, int modifiers, CallbackInfo ci) {
        if (action != 1) return;
        Features.keyPressed(key);
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_F2 && window == net.minecraft.client.MinecraftClient.getInstance().getWindow().getHandle()
                && cc.snow.cosmetics.mods.Tweaks.onScreenshotKey()) ci.cancel();
    }
}
