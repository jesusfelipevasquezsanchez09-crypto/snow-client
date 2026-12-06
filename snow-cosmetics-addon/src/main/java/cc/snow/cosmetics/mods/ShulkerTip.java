package cc.snow.cosmetics.mods;

import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.text.Text;

import net.fabricmc.fabric.api.client.rendering.v1.TooltipComponentCallback;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.tooltip.TooltipComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipData;

import java.util.List;

public final class ShulkerTip {
    private ShulkerTip() {
    }

    public record Data(List<ItemStack> stacks) implements TooltipData {
    }

    public static final class Comp implements TooltipComponent {
        private final List<ItemStack> stacks;

        Comp(Data d) {
            this.stacks = d.stacks();
        }

        private int cols() {
            return Math.min(9, stacks.size());
        }

        private int rows() {
            return (stacks.size() + 8) / 9;
        }

        public int getHeight() {
            return rows() * 18 + 4;
        }

        public int getHeight(TextRenderer textRenderer) {
            return getHeight();
        }

        @Override
        public int getWidth(TextRenderer textRenderer) {
            return cols() * 18 + 2;
        }

        public void drawItems(TextRenderer tr, int x, int y, int width, int height, DrawContext ctx) {
            drawItems(tr, x, y, ctx);
        }

        public void drawItems(TextRenderer tr, int x, int y, DrawContext ctx) {
            for (int i = 0; i < stacks.size(); i++) {
                int cx = x + 1 + (i % 9) * 18, cy = y + 2 + (i / 9) * 18;
                ctx.fill(cx, cy, cx + 18, cy + 18, 0xCC1B1B1B);
                ctx.fill(cx + 1, cy + 1, cx + 17, cy + 17, 0xCC4A4A4A);
                ItemStack s = stacks.get(i);
                ctx.drawItem(s, cx + 1, cy + 1);
                cc.snow.cosmetics.V.stackOverlay(ctx, tr, s, cx + 1, cy + 1);
            }
        }
    }

    public static void init() {
        TooltipComponentCallback.EVENT.register(data -> data instanceof Data d ? new Comp(d) : null);
        ItemTooltipCallback.EVENT.register((stack, ctx, type, lines) -> {
            if (!O.on("shulker") || !O.b("shulker", "Mostrar Nombres de Ítems")) return;
            var c = stack.get(DataComponentTypes.CONTAINER);
            if (c == null) return;
            lines.add(Text.literal("§7Contenido:"));
            for (ItemStack s : c.iterateNonEmpty()) lines.add(Text.literal("§8 - §f" + s.getName().getString() + " §7x" + s.getCount()));
        });
    }
}
