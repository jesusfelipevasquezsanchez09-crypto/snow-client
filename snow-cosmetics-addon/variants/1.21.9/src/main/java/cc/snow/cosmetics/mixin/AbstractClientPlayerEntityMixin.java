package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.CapeManager;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayerEntity.class)
public abstract class AbstractClientPlayerEntityMixin {
    @Unique
    private static final java.util.Map<SkinTextures, Object[]> SNOW_SKINS = new java.util.concurrent.ConcurrentHashMap<>();

    @Unique
    private static Object[] snow$cached(SkinTextures s) {
        Object[] c = SNOW_SKINS.get(s);
        if (c == null) {
            if (SNOW_SKINS.size() > 512) SNOW_SKINS.clear();
            SNOW_SKINS.put(s, c = new Object[4]);
        }
        return c;
    }

    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void snow$cosmeticCape(CallbackInfoReturnable<SkinTextures> cir) {
        Identifier cape = CapeManager.capeFor((AbstractClientPlayerEntity) (Object) this);
        if (cape == null) return;
        SkinTextures s = cir.getReturnValue();
        boolean cloth = cc.snow.cosmetics.ClothCape.replaces((AbstractClientPlayerEntity) (Object) this);
        Object[] c = snow$cached(s);
        int i = cloth ? 2 : 0;
        if (c[i] != cape) {
            AssetInfo.TextureAssetInfo asset = new AssetInfo.TextureAssetInfo(cape, cape);
            c[i + 1] = new SkinTextures(s.body(), cloth ? null : asset, asset, s.model(), s.secure());
            c[i] = cape;
        }
        cir.setReturnValue((SkinTextures) c[i + 1]);
    }
}
