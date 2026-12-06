package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.O;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.block.enums.CameraSubmersionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BackgroundRenderer.class)
public abstract class BackgroundRendererMixin {
    @Inject(method = "applyFog", at = @At("TAIL"))
    private static void snow$fog(Camera camera, BackgroundRenderer.FogType type, float viewDistance, boolean thickFog, float tickDelta, CallbackInfo ci) {
        CameraSubmersionType sub = camera.getSubmersionType();
        float far = Math.max(viewDistance, 64f) * 4f;
        if (sub == CameraSubmersionType.WATER) {
            boolean clear = O.on("clear-water") && O.b("clear-water", "Quitar Niebla Submarina");
            boolean remove = O.on("fog-remover") && O.b("fog-remover", "Quitar Niebla del Agua");
            if (clear || remove) {
                RenderSystem.setShaderFogStart(far);
                RenderSystem.setShaderFogEnd(far * 1.25f);
            } else if (O.on("clear-water")) {
                float k = 1f + O.n("clear-water", "Transparencia", 60) / 100f * 2f;
                RenderSystem.setShaderFogEnd(RenderSystem.getShaderFogEnd() * k);
            }
            return;
        }
        if (sub != CameraSubmersionType.NONE || !O.on("fog-remover")) return;
        boolean off = thickFog ? O.b("fog-remover", "Quitar Niebla del Nether") : type == BackgroundRenderer.FogType.FOG_TERRAIN && O.b("fog-remover", "Quitar Niebla Normal");
        if (off) {
            RenderSystem.setShaderFogStart(far);
            RenderSystem.setShaderFogEnd(far * 1.25f);
        }
    }
}
