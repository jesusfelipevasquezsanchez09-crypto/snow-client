package cc.snow.cosmetics.mixin;

import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GameRenderer.class)
public interface GameRendererAccessor {
    @Accessor("postProcessor")
    PostEffectProcessor snow$post();

    @Invoker("loadPostProcessor")
    void snow$loadPost(Identifier id);

    @Invoker("getFov")
    double snow$getFov(Camera camera, float tickDelta, boolean changingFov);
}
