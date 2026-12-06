package cc.snow.cosmetics.mods;

import cc.snow.cosmetics.mixin.HandledScreenAccessor;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import org.lwjgl.glfw.GLFW;

public final class MouseTweaks {
    private MouseTweaks() {
    }

    private static Slot lastDrag;

    public static void init() {
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof HandledScreen<?> hs)) return;
            lastDrag = null;
            ScreenMouseEvents.allowMouseScroll(screen).register((sc, mx, my, hAmt, vAmt) -> !scroll(hs, vAmt));
            ScreenEvents.afterRender(screen).register((sc, ctx, mx, my, td) -> drag(hs));
        });
    }

    private static Slot focused(HandledScreen<?> hs) {
        return ((HandledScreenAccessor) hs).snow$focused();
    }

    private static void click(ScreenHandler h, int slot, int button, SlotActionType type) {
        MinecraftClient c = MinecraftClient.getInstance();
        c.interactionManager.clickSlot(h.syncId, slot, button, type, c.player);
    }

    private static boolean otherSide(Slot a, Slot b) {
        return (a.inventory instanceof PlayerInventory) != (b.inventory instanceof PlayerInventory);
    }

    private static boolean scroll(HandledScreen<?> hs, double dy) {
        if (!O.on("mouse-tweaks") || dy == 0) return false;
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || c.interactionManager == null) return false;
        Slot slot = focused(hs);
        if (slot == null) return false;
        ScreenHandler h = hs.getScreenHandler();
        if (!h.getCursorStack().isEmpty()) return false;
        ItemStack st = slot.getStack();
        if (st.isEmpty()) return false;

        if (dy < 0) {
            if (!slot.canTakeItems(c.player)) return false;
            if (O.b("mouse-tweaks", "Shift + Rueda de Ratón") && cc.snow.cosmetics.V.shift()) {
                click(h, slot.id, 0, SlotActionType.QUICK_MOVE);
                return true;
            }
            Slot target = null;
            for (int pass = 0; pass < 2 && target == null; pass++)
                for (Slot t : h.slots) {
                    if (t == slot || !otherSide(slot, t) || !t.canInsert(st)) continue;
                    ItemStack ts = t.getStack();
                    boolean ok = pass == 0 ? (!ts.isEmpty() && ItemStack.areItemsAndComponentsEqual(ts, st) && ts.getCount() < ts.getMaxCount()) : ts.isEmpty();
                    if (ok) {
                        target = t;
                        break;
                    }
                }
            if (target == null) return true;
            click(h, slot.id, 0, SlotActionType.PICKUP);
            click(h, target.id, 1, SlotActionType.PICKUP);
            click(h, slot.id, 0, SlotActionType.PICKUP);
            return true;
        }

        if (!slot.canInsert(st) || st.getCount() >= st.getMaxCount()) return true;
        for (Slot s : h.slots) {
            if (s == slot || !otherSide(slot, s) || !s.canTakeItems(c.player)) continue;
            ItemStack ss = s.getStack();
            if (ss.isEmpty() || !ItemStack.areItemsAndComponentsEqual(ss, st)) continue;
            click(h, s.id, 0, SlotActionType.PICKUP);
            click(h, slot.id, 1, SlotActionType.PICKUP);
            click(h, s.id, 0, SlotActionType.PICKUP);
            break;
        }
        return true;
    }

    private static void drag(HandledScreen<?> hs) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (!O.on("mouse-tweaks") || !O.b("mouse-tweaks", "Arrastrar con Clic") || c.player == null || c.interactionManager == null) {
            lastDrag = null;
            return;
        }
        boolean down = cc.snow.cosmetics.V.shift() && GLFW.glfwGetMouseButton(c.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        if (!down) {
            lastDrag = null;
            return;
        }
        Slot s = focused(hs);
        if (s == null || s == lastDrag) return;
        boolean first = lastDrag == null;
        lastDrag = s;
        if (first) return;
        ScreenHandler h = hs.getScreenHandler();
        if (!h.getCursorStack().isEmpty() || !s.hasStack() || !s.canTakeItems(c.player)) return;
        click(h, s.id, 0, SlotActionType.QUICK_MOVE);
    }
}
