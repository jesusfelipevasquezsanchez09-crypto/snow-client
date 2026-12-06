package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.O;
import cc.snow.cosmetics.mods.ShulkerTip;
import net.minecraft.block.Block;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    @Inject(method = "getTooltipData", at = @At("RETURN"), cancellable = true)
    private void snow$shulker(CallbackInfoReturnable<Optional<TooltipData>> cir) {
        if (!O.on("shulker") || !O.b("shulker", "Vista en Rejilla 3D")) return;
        ItemStack self = (ItemStack) (Object) this;
        if (!(Block.getBlockFromItem(self.getItem()) instanceof ShulkerBoxBlock)) return;
        ContainerComponent c = self.get(DataComponentTypes.CONTAINER);
        if (c == null) return;
        List<ItemStack> list = new ArrayList<>();
        for (ItemStack s : c.iterateNonEmpty()) list.add(s);
        if (list.isEmpty()) return;
        cir.setReturnValue(Optional.of(new ShulkerTip.Data(list)));
    }
}
