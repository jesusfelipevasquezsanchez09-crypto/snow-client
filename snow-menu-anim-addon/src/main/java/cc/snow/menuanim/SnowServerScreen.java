package cc.snow.menuanim;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.AddServerScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.DirectConnectScreen;
import net.minecraft.client.network.MultiplayerServerListPinger;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.ServerList;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lista de servidores en TARJETAS RECTANGULARES: icono, nombre, MOTD, direccion, jugadores, version y ping de cada servidor.
 * Usa la misma lista (servers.dat) y los mismos pantallas de Minecraft para añadir / editar / borrar / conexion directa.
 * Todo se dibuja a mano (sin widgets) para tener el estilo del cliente.
 */
public final class SnowServerScreen extends Screen {
    private static final int BG1 = 0xFF0B1422, BG2 = 0xFF05080F, CARD = 0xD00E131F, CARD_H = 0xE0152033,
            LINE = 0x22FFFFFF, ACC_OLD = 0xFF00F2FE, TXT = 0xFFE6EDF5, SUB = 0xFF8B9BB0;
    private static final int CH = 66, GAP = 10, BH = 20;
    private static final Identifier UNKNOWN = Identifier.of("minecraft", "textures/misc/unknown_server.png");

    private static int acc() {
        return TitleConfig.accent();
    }

    private record Btn(String label, Runnable run, boolean needSel) {
    }

    private final Screen parent;
    private final List<Btn> btns = new ArrayList<>();
    private final Map<ServerInfo, Long> started = new IdentityHashMap<>();
    private final Map<ServerInfo, Identifier> icons = new IdentityHashMap<>();
    private final Map<ServerInfo, byte[]> favRef = new IdentityHashMap<>();
    private ServerList list;
    private MultiplayerServerListPinger pinger;
    private int sel = -1, lastIdx = -1, iconN, cols, cardW, gx, viewTop, viewBot, contentH, perRow;
    private long lastClick;
    private double scroll;

    public SnowServerScreen(Screen parent) {
        super(Text.literal("Servidores"));
        this.parent = parent;
    }

    // ---------------- ciclo de vida ----------------
    @Override
    protected void init() {
        if (list != null) return;
        MinecraftClient c = MinecraftClient.getInstance();
        list = new ServerList(c);
        list.loadFile();
        pinger = new MultiplayerServerListPinger();
        btns.add(new Btn("Entrar", this::join, true));
        btns.add(new Btn("Conexión directa", this::direct, false));
        btns.add(new Btn("Añadir", this::add, false));
        btns.add(new Btn("Editar", this::edit, true));
        btns.add(new Btn("Borrar", this::delete, true));
        btns.add(new Btn("Actualizar", this::refreshAll, false));
        btns.add(new Btn("Atrás", this::close, false));
        refreshAll();
    }

    @Override
    public void tick() {
        if (pinger != null) pinger.tick();
    }

    @Override
    public void removed() {
        if (pinger != null) pinger.cancel();
        MinecraftClient c = MinecraftClient.getInstance();
        for (Identifier id : icons.values()) c.getTextureManager().destroyTexture(id);
        icons.clear();
        favRef.clear();
    }

    @Override
    public void close() {
        MinecraftClient.getInstance().setScreen(parent);
    }

    private void ping(ServerInfo s) {
        started.put(s, System.currentTimeMillis());
        try {
            pinger.add(s, () -> list.saveFile(), () -> {
            });
        } catch (Exception ignored) {
        }
    }

    private void refreshAll() {
        for (int i = 0; i < list.size(); i++) ping(list.get(i));
    }

    private ServerInfo selected() {
        return list != null && sel >= 0 && sel < list.size() ? list.get(sel) : null;
    }

    // ---------------- acciones ----------------
    private void join() {
        ServerInfo s = selected();
        if (s == null) return;
        MinecraftClient c = MinecraftClient.getInstance();
        ConnectScreen.connect(this, c, ServerAddress.parse(s.address), s, false, null);
    }

    private void direct() {
        MinecraftClient c = MinecraftClient.getInstance();
        ServerInfo d = new ServerInfo("Conexión directa", "", ServerInfo.ServerType.OTHER);
        c.setScreen(new DirectConnectScreen(this, ok -> {
            if (ok) ConnectScreen.connect(this, c, ServerAddress.parse(d.address), d, false, null);
            else c.setScreen(this);
        }, d));
    }

    private void add() {
        MinecraftClient c = MinecraftClient.getInstance();
        ServerInfo n = new ServerInfo("Servidor de Minecraft", "", ServerInfo.ServerType.OTHER);
        c.setScreen(new AddServerScreen(this, ok -> {
            if (ok) {
                list.add(n, false);
                list.saveFile();
                sel = list.size() - 1;
                ping(n);
            }
            c.setScreen(this);
        }, n));
    }

    private void edit() {
        ServerInfo s = selected();
        if (s == null) return;
        MinecraftClient c = MinecraftClient.getInstance();
        c.setScreen(new AddServerScreen(this, ok -> {
            if (ok) {
                list.saveFile();
                ping(s);
            }
            c.setScreen(this);
        }, s));
    }

    private void delete() {
        ServerInfo s = selected();
        if (s == null) return;
        MinecraftClient c = MinecraftClient.getInstance();
        c.setScreen(new ConfirmScreen(ok -> {
            if (ok) {
                list.remove(s);
                list.saveFile();
                sel = -1;
            }
            c.setScreen(this);
        }, Text.translatable("selectServer.deleteQuestion"), Text.translatable("selectServer.deleteWarning", s.name),
                Text.translatable("selectServer.deleteButton"), Text.translatable("gui.cancel")));
    }

    // ---------------- geometria ----------------
    private void layout() {
        int areaW = Math.min(width - 40, 900);
        cols = areaW >= 640 ? 2 : 1;
        cardW = (areaW - (cols - 1) * GAP) / cols;
        gx = (width - (cols * cardW + (cols - 1) * GAP)) / 2;
        perRow = width >= 780 ? 7 : 4;
        int bRows = (btns.size() + perRow - 1) / perRow;
        viewTop = 52;
        viewBot = height - 16 - bRows * (BH + 6);
        int rows = (list.size() + cols - 1) / cols;
        contentH = rows * (CH + GAP);
        double max = Math.max(0, contentH - (viewBot - viewTop));
        scroll = Math.max(0, Math.min(max, scroll));
    }

    private int[] btnRect(int i) {
        int row = i / perRow, inRow = Math.min(perRow, btns.size() - row * perRow);
        int bw = Math.min(130, (Math.min(width - 40, 920) - (inRow - 1) * 6) / inRow);
        int startX = (width - (inRow * bw + (inRow - 1) * 6)) / 2;
        return new int[]{startX + (i % perRow) * (bw + 6), viewBot + 10 + row * (BH + 6), bw, BH};
    }

    private int[] cardRect(int i) {
        return new int[]{gx + (i % cols) * (cardW + GAP), viewTop + (i / cols) * (CH + GAP) - (int) scroll};
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ---------------- entrada ----------------
    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (list == null || button != 0) return super.mouseClicked(mx, my, button);
        layout();
        for (int i = 0; i < btns.size(); i++) {
            int[] r = btnRect(i);
            if (in(mx, my, r[0], r[1], r[2], r[3])) {
                if (!btns.get(i).needSel() || selected() != null) btns.get(i).run().run();
                return true;
            }
        }
        if (my >= viewTop && my < viewBot) {
            for (int i = 0; i < list.size(); i++) {
                int[] r = cardRect(i);
                if (in(mx, my, r[0], r[1], cardW, CH)) {
                    long now = System.currentTimeMillis();
                    if (i == lastIdx && now - lastClick < 400) {
                        sel = i;
                        join();
                    }
                    sel = i;
                    lastIdx = i;
                    lastClick = now;
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double ha, double va) {
        scroll -= va * 24;
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (list != null) {
            if (key == 257 || key == 335) {
                join();
                return true;
            }
            if (key == 264 && sel < list.size() - 1) {
                sel++;
                return true;
            }
            if (key == 265 && sel > 0) {
                sel--;
                return true;
            }
        }
        return super.keyPressed(key, scan, mods);
    }

    // ---------------- dibujo ----------------
    private Identifier icon(ServerInfo s) {
        byte[] fav = null;
        try {
            fav = s.getFavicon();
        } catch (Throwable ignored) {
        }
        if (fav == null) return UNKNOWN;
        Identifier id = icons.get(s);
        if (id != null && favRef.get(s) == fav) return id;
        try {
            MinecraftClient c = MinecraftClient.getInstance();
            NativeImage img = NativeImage.read(new ByteArrayInputStream(fav));
            Identifier nid = Identifier.of("snow_menu_anim", "srv/" + (++iconN));
            c.getTextureManager().registerTexture(nid, new NativeImageBackedTexture(img));
            if (id != null) c.getTextureManager().destroyTexture(id);
            icons.put(s, nid);
            favRef.put(s, fav);
            return nid;
        } catch (Throwable t) {
            return UNKNOWN;
        }
    }

    private static void box(DrawContext ctx, int x, int y, int w, int h, int bg, int line) {
        ctx.fill(x, y, x + w, y + h, bg);
        ctx.fill(x, y, x + w, y + 1, line);
        ctx.fill(x, y + h - 1, x + w, y + h, line);
        ctx.fill(x, y, x + 1, y + h, line);
        ctx.fill(x + w - 1, y, x + w, y + h, line);
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        if (list == null) return;
        layout();
        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        ctx.fillGradient(0, 0, width, height, BG1, BG2);

        ctx.drawText(tr, Text.literal("SERVIDORES").formatted(Formatting.BOLD), 20, 16, acc(), true);
        String sub = list.size() == 1 ? "1 servidor guardado" : list.size() + " servidores guardados";
        ctx.drawText(tr, sub, 20, 30, SUB, false);
        ctx.fill(20, 44, width - 20, 45, LINE);

        ctx.enableScissor(0, viewTop, width, viewBot);
        if (list.size() == 0) {
            String t = "No hay servidores. Pulsa «Añadir» para agregar uno.";
            ctx.drawText(tr, t, (width - tr.getWidth(t)) / 2, viewTop + 40, SUB, false);
        }
        for (int i = 0; i < list.size(); i++) {
            int[] r = cardRect(i);
            if (r[1] + CH < viewTop || r[1] > viewBot) continue;
            card(ctx, tr, list.get(i), r[0], r[1], i == sel, in(mx, my, r[0], r[1], cardW, CH) && my >= viewTop && my < viewBot);
        }
        ctx.disableScissor();

        int view = viewBot - viewTop;
        if (contentH > view) {
            int bh = Math.max(20, view * view / contentH);
            int by = viewTop + (int) ((view - bh) * (scroll / (contentH - view)));
            ctx.fill(width - 10, by, width - 7, by + bh, 0x66FFFFFF);
        }

        for (int i = 0; i < btns.size(); i++) {
            int[] r = btnRect(i);
            Btn b = btns.get(i);
            boolean on = !b.needSel() || selected() != null;
            boolean hov = on && in(mx, my, r[0], r[1], r[2], r[3]);
            box(ctx, r[0], r[1], r[2], r[3], hov ? 0xE0152033 : CARD, hov ? acc() : LINE);
            int col = !on ? 0xFF4A586B : hov ? acc() : TXT;
            ctx.drawText(tr, b.label(), r[0] + (r[2] - tr.getWidth(b.label())) / 2, r[1] + 6, col, false);
        }
    }

    private void card(DrawContext ctx, TextRenderer tr, ServerInfo s, int x, int y, boolean selected, boolean hov) {
        box(ctx, x, y, cardW, CH, selected || hov ? CARD_H : CARD, selected ? acc() : hov ? 0x66FFFFFF : LINE);
        if (selected) ctx.fill(x, y, x + 3, y + CH, acc());

        ctx.drawTexture(icon(s), x + 9, y + 9, 48, 48, 0f, 0f, 64, 64, 64, 64);

        String players = s.playerCountLabel == null ? "" : s.playerCountLabel.getString();
        int pw = tr.getWidth(players);
        ctx.drawText(tr, players, x + cardW - 8 - pw, y + 8, SUB, false);
        ctx.drawText(tr, Text.literal(tr.trimToWidth(s.name, cardW - 64 - pw - 20)).formatted(Formatting.BOLD), x + 64, y + 8, 0xFFFFFFFF, true);

        if (s.label != null) {
            List<OrderedText> ls = tr.wrapLines(s.label, cardW - 64 - 52);
            for (int k = 0; k < Math.min(2, ls.size()); k++) ctx.drawText(tr, ls.get(k), x + 64, y + 21 + k * 10, 0xFFAAAAAA, false);
        }
        ctx.drawText(tr, tr.trimToWidth(s.address, cardW - 64 - 120), x + 64, y + CH - 13, 0xFF5E6E85, false);
        String ver = s.version == null ? "" : tr.trimToWidth(s.version.getString(), 110);
        ctx.drawText(tr, ver, x + cardW - 8 - tr.getWidth(ver), y + CH - 13, 0xFF5E6E85, false);

        // ping
        long p = s.ping, age = System.currentTimeMillis() - started.getOrDefault(s, System.currentTimeMillis());
        int bx = x + cardW - 34, by = y + 20;
        if (p >= 0) {
            int n = p < 150 ? 5 : p < 300 ? 4 : p < 600 ? 3 : p < 1000 ? 2 : 1;
            int col = n >= 4 ? 0xFF55FF77 : n >= 3 ? 0xFFFFD84A : 0xFFFF6B6B;
            for (int k = 0; k < 5; k++) ctx.fill(bx + k * 5, by + 10 - (k * 2 + 2), bx + k * 5 + 4, by + 10, k < n ? col : 0xFF2A3547);
            String ms = p + " ms";
            ctx.drawText(tr, ms, x + cardW - 8 - tr.getWidth(ms), by + 13, SUB, false);
        } else if (age < 8000) {
            int hi = (int) ((System.currentTimeMillis() / 150) % 5);
            for (int k = 0; k < 5; k++) ctx.fill(bx + k * 5, by + 10 - (k * 2 + 2), bx + k * 5 + 4, by + 10, k == hi ? 0xFF8B9BB0 : 0xFF2A3547);
            ctx.drawText(tr, "...", x + cardW - 8 - tr.getWidth("..."), by + 13, SUB, false);
        } else {
            for (int k = 0; k < 5; k++) ctx.fill(bx + k * 5, by + 10 - (k * 2 + 2), bx + k * 5 + 4, by + 10, 0xFF5A2A2A);
            String off = "Sin conexión";
            ctx.drawText(tr, off, x + cardW - 8 - tr.getWidth(off), y + 8, 0xFFFF6B6B, false);
        }
    }
}
