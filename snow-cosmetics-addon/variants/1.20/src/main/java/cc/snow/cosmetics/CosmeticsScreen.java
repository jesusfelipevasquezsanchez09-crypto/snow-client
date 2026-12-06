package cc.snow.cosmetics;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.List;

public final class CosmeticsScreen extends Screen {
    private static final String[][] CATS = {{"cape", "Capas"}, {"wings", "Alas"}, {"hat", "Sombreros"}, {"aura", "Auras"}, {"pet", "Mascotas"}};
    private static String cat = "cape";

    private final Screen parent;

    public CosmeticsScreen() {
        this(null);
    }

    public CosmeticsScreen(Screen parent) {
        super(Text.literal("Cosméticos Snow"));
        this.parent = parent;
    }

    @Override
    public void close() {
        if (client != null) client.setScreen(parent);
    }

    @Override
    protected void init() {
        int left = Math.max(10, width / 2 - 250), top = 40;
        int y = top;
        for (String[] c : CATS) {
            final String id = c[0];
            String label = (id.equals(cat) ? "> " : "") + c[1];
            addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> {
                cat = id;
                this.clearChildren(); this.init();
            }).dimensions(left, y, 90, 20).build());
            y += 24;
        }

        int ix = left + 100;
        int iy = top;
        List<Catalog.Item> items = Catalog.bySlot(cat);
        for (Catalog.Item it : items) {
            boolean on = it.id().equals(Config.get(cat));
            Text label = Text.literal((on ? "[X] " : "[ ] ") + it.name()).styled(s -> s.withColor(it.rarityColor()));
            addDrawableChild(ButtonWidget.builder(label, b -> {
                Config.set(cat, on ? null : it.id());
                Config.save();
                this.clearChildren(); this.init();
            }).dimensions(ix, iy, 150, 20).build());
            iy += 24;
        }
        if (cat.equals("pet") && Config.get("pet") != null) {
            int idx = 0;
            for (int i = 0; i < Config.PET_POSES.length; i++) if (Config.PET_POSES[i].equals(Config.petPose)) idx = i;
            final int cur = idx;
            addDrawableChild(ButtonWidget.builder(Text.literal("Pose: " + Config.PET_POSE_NAMES[cur]), b -> {
                Config.petPose = Config.PET_POSES[(cur + 1) % Config.PET_POSES.length];
                Config.save();
                this.clearChildren(); this.init();
            }).dimensions(ix, iy + 6, 150, 20).build());
        }

        addDrawableChild(ButtonWidget.builder(Text.literal("Mostrar mis cosméticos: " + (Config.enabled ? "Sí" : "No")), b -> {
            Config.enabled = !Config.enabled;
            Config.revision++;
            Config.save();
            this.clearChildren(); this.init();
        }).dimensions(left, height - 52, 250, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Cerrar"), b -> close()).dimensions(left, height - 28, 250, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        renderBackground(ctx);
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 14, 0xFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Para ver la capa y las alas por detrás: F5"), width / 2, 26, 0x9AA0A6);
        if (Catalog.bySlot(cat).isEmpty())
            ctx.drawTextWithShadow(textRenderer, Text.literal("No tienes cosméticos de esta categoría. Compra en la Tienda de Snow Client."), Math.max(10, width / 2 - 250) + 100, 46, 0x9AA0A6);
        if (client != null && client.player != null) {
            int left = Math.max(10, width / 2 - 250);
            int x1 = left + 270, x2 = Math.min(width - 10, x1 + 230), y1 = 40, y2 = height - 60;
            if (x2 - x1 > 80 && y2 - y1 > 80) {
                int px = (x1 + x2) / 2, py = y2 - 10;
                InventoryScreen.drawEntity(ctx, px, py, Math.min(60, (y2 - y1) / 3), (float) (px - mouseX), (float) (py - 50 - mouseY), client.player);
            }
        }
    }
}
