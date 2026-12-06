package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.O;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntityRenderer.class)
public abstract class ItemEntityRendererMixin {
    @Unique
    private static ItemEntity snow$e;
    @Unique
    private static float snow$td;

    @Unique
    private static final String RENDER = "method_3936(Lnet/minecraft/class_1542;FFLnet/minecraft/class_4587;Lnet/minecraft/class_4597;I)V";

    @Inject(method = RENDER, at = @At("HEAD"))
    private void snow$head(ItemEntity e, float yaw, float td, MatrixStack m, VertexConsumerProvider vc, int light, CallbackInfo ci) {
        snow$e = e;
        snow$td = td;
    }

    @Redirect(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;translate(FFF)V"))
    private void snow$translate(MatrixStack m, float x, float y, float z) {
        ItemEntity e = snow$e;
        if (e == null || !O.on("item-physics")) {
            m.translate(x, y, z);
            return;
        }
        boolean floating = e.isTouchingWater() && O.b("item-physics", "Flotación en Agua");
        if (floating) {
            m.translate(x, y, z);
            return;
        }
        if (e.getStack().getItem() instanceof BlockItem) {
            float k = MathHelper.sin(((float) e.getItemAge() + snow$td) / 10.0F + e.uniqueOffset) * 0.1F + 0.1F;
            m.translate(x, y - k, z);
        } else {
            m.translate(x, 0.035f, z);
        }
    }

    @Redirect(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/ItemEntity;getRotation(F)F"))
    private float snow$rotation(ItemEntity e, float td) {
        if (!O.on("item-physics")) return e.getRotation(td);
        boolean floating = e.isTouchingWater() && O.b("item-physics", "Flotación en Agua");
        if (e.isOnGround() && !floating) return e.uniqueOffset;
        float speed = O.n("item-physics", "Velocidad de Rotación", 2);
        return ((float) e.getItemAge() + td) / 20.0F * speed * 2.0F + e.uniqueOffset;
    }

    @Inject(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;multiply(Lorg/joml/Quaternionf;)V", shift = At.Shift.AFTER))
    private void snow$flat(ItemEntity e, float yaw, float td, MatrixStack m, VertexConsumerProvider vc, int light, CallbackInfo ci) {
        if (!O.on("item-physics") || e.getStack().getItem() instanceof BlockItem) return;
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90f));
    }
}
