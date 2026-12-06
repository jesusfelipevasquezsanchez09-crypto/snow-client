package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.Visuals;
import net.minecraft.client.gl.Framebuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Framebuffer.class)
public abstract class FramebufferMixin {
    @ModifyVariable(method = "resize", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int snow$w(int w) {
        return Visuals.scaled(this, w);
    }

    @ModifyVariable(method = "resize", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int snow$h(int h) {
        return Visuals.scaled(this, h);
    }
}
