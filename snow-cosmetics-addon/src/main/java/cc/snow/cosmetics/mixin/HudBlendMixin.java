package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.Engine;
import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GlStateManager.class, remap = false)
public abstract class HudBlendMixin {
    @ModifyVariable(method = "_blendFuncSeparate", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private static int snow$srcAlpha(int v) {
        return Engine.hudCapturing ? GL11.GL_ONE : v;
    }

    @ModifyVariable(method = "_blendFuncSeparate", at = @At("HEAD"), argsOnly = true, ordinal = 3)
    private static int snow$dstAlpha(int v) {
        return Engine.hudCapturing ? GL11.GL_ONE_MINUS_SRC_ALPHA : v;
    }

    @Inject(method = "_blendFunc", at = @At("HEAD"), cancellable = true)
    private static void snow$blend(int src, int dst, CallbackInfo ci) {
        if (!Engine.hudCapturing) return;
        GlStateManager._blendFuncSeparate(src, dst, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        ci.cancel();
    }
}
