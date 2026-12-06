package cc.snow.menuanim;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.ingame.AbstractSignEditScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public final class SnowMenuAnim implements ClientModInitializer {

    private static State cur;
    private static final Identifier EMBLEM = Identifier.of("snow_menu_anim", "textures/gui/emblem.png");
    private static final boolean PARTICLES = false;
    private static final boolean FX = true;
    private static final boolean SOUNDS = true;
    private static boolean welcomed = false;

    private static void playSnd(String id, float pitch, float vol) {
        if (!SOUNDS) return;
        try {
            MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvent.of(Identifier.of("snow_menu_anim", id)), pitch, vol));
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onInitializeClient() {
        ServerListHook.init();
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!allowed(screen)) {
                cur = null;
                return;
            }
            State st;
            if (cur != null && cur.screen == screen) {
                st = cur;
                st.gen++;
            } else {
                st = new State(screen);
                cur = st;
            }
            st.reindex();
            final State fst = st;
            final int gen = st.gen;
            ScreenEvents.beforeRender(screen).register((s, ctx, mx, my, td) -> before(fst, gen, ctx));
            ScreenEvents.afterRender(screen).register((s, ctx, mx, my, td) -> after(fst, gen, ctx, mx, my));
        });
    }

    private static boolean allowed(Screen s) {
        if (snowUi() && (s instanceof TitleScreen || s instanceof net.minecraft.client.gui.screen.GameMenuScreen)) return false;
        return !(s instanceof ChatScreen) && !(s instanceof HandledScreen<?>) && !(s instanceof AbstractSignEditScreen);
    }

    private static boolean snowUi() {
        try {
            java.nio.file.Path f = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("snow-menu.json");
            return java.nio.file.Files.exists(f) && java.nio.file.Files.readString(f).replace(" ", "").contains("\"ui\":true");
        } catch (Exception e) {
            return false;
        }
    }

    private record Applied(ClickableWidget w, int dx, int dy) {}

    private static final class Hv {
        float p;
        long sweepStart = -1L;
        long rippleStart = -1L;
        int rippleX;
        boolean was;
    }

    private static final class Particle {
        float x, y, vy, sway, phase;
        int size;
    }

    private static final class Ring {
        final float x, y;
        final long t0;
        Ring(float x, float y, long t0) {
            this.x = x;
            this.y = y;
            this.t0 = t0;
        }
    }

    private static final class Spark {
        final float x, y;
        final long t0;
        Spark(float x, float y, long t0) {
            this.x = x;
            this.y = y;
            this.t0 = t0;
        }
    }

    private static final class State {
        final Screen screen;
        final boolean title;
        final long start = nowMs();
        long last = start;
        int gen = 0;
        boolean pushed = false;
        boolean prevDown = false;
        float listGlowY = -1f;
        float listGlowA = 0f;
        int lastMx = Integer.MIN_VALUE, lastMy = Integer.MIN_VALUE;
        final IdentityHashMap<ClickableWidget, Integer> index = new IdentityHashMap<>();
        final IdentityHashMap<ClickableWidget, Hv> hover = new IdentityHashMap<>();
        final List<Applied> applied = new ArrayList<>();
        final List<Particle> particles = new ArrayList<>();
        final List<Ring> rings = new ArrayList<>();
        final List<Spark> trail = new ArrayList<>();
        boolean particlesReady = false;
        final List<float[]> flakes = new ArrayList<>();
        boolean flakesReady = false;
        final Random rnd = new Random(1337L);

        State(Screen screen) {
            this.screen = screen;
            this.title = screen instanceof TitleScreen;
        }

        void reindex() {
            List<ClickableWidget> list = new ArrayList<>();
            for (ClickableWidget w : Screens.getButtons(screen)) if (!isBig(w)) list.add(w);
            list.sort(Comparator.<ClickableWidget>comparingInt(ClickableWidget::getY).thenComparingInt(ClickableWidget::getX));
            index.clear();
            for (int i = 0; i < list.size(); i++) index.put(list.get(i), i);
            particlesReady = false;
            particles.clear();
        }
    }

    private static boolean isBig(ClickableWidget w) {
        return w.getWidth() >= 200 && w.getHeight() >= 80 && !(w instanceof PressableWidget);
    }

    private static ClickableWidget findList(Screen screen) {
        ClickableWidget best = null;
        for (Element e : screen.children()) {
            if (e instanceof ClickableWidget cw && isBig(cw) && cw.visible) {
                if (best == null || cw.getHeight() > best.getHeight()) best = cw;
            }
        }
        return best;
    }

    private static void before(State st, int gen, DrawContext c) {
        if (st.gen != gen) return;
        st.applied.clear();
        st.pushed = false;
        if (cur != st) return;
        long now = nowMs();
        long el = now - st.start;

        float zt = clamp01(el / (st.title ? 900f : 380f));
        float zs = 1f + (st.title ? 0.05f : 0.03f) * (1f - easeOutCubic(zt));
        if (zs > 1.0005f) {
            float cx = st.screen.width / 2f, cy = st.screen.height / 2f;
            c.getMatrices().push();
            c.getMatrices().translate(cx, cy, 0f);
            c.getMatrices().scale(zs, zs, 1f);
            c.getMatrices().translate(-cx, -cy, 0f);
            st.pushed = true;
        }

        for (ClickableWidget w : Screens.getButtons(st.screen)) {
            Integer idx = st.index.get(w);
            if (idx == null) continue;
            int dx = 0, dy = 0;
            if (st.title) {
                long delay = 140L + 80L * idx;
                float t = clamp01((el - delay) / 560f);
                int side = (idx % 2 == 0) ? -1 : 1;
                dx = Math.round(side * 150f * (1f - easeOutBack(t)));
            } else {
                long delay = Math.min(260L, 28L * idx);
                float t = clamp01((el - delay) / 420f);
                int side = (idx % 2 == 0) ? -1 : 1;
                dx = Math.round(side * 34f * (1f - easeOutCubic(t)));
                dy = Math.round(8f * (1f - easeOutCubic(t)));
            }
            if (dx == 0 && dy == 0) continue;
            w.setX(w.getX() + dx);
            w.setY(w.getY() + dy);
            st.applied.add(new Applied(w, dx, dy));
        }
    }

    private static void after(State st, int gen, DrawContext c, int mx, int my) {
        if (st.gen != gen) return;
        boolean live = (cur == st);
        long now = nowMs();
        float dt = Math.min(0.1f, Math.max(0f, (now - st.last) / 1000f));
        st.last = now;
        int W = st.screen.width, H = st.screen.height;
        long el = now - st.start;

        boolean down = false;
        if (live) {
            MinecraftClient mc = MinecraftClient.getInstance();
            try {
                down = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
            } catch (Throwable ignored) {
            }
            boolean click = down && !st.prevDown;
            st.prevDown = down;

            float sec = el / 1000f;
            if (st.title) titleFx(st, c, W, H, now, sec, dt);
            else ambientFx(st, c, W, H, now, dt);

            ClickableWidget list = findList(st.screen);
            if (list != null) listFx(st, c, list, W, el, sec, dt, mx, my);
            if (!st.title) brandFx(st, c, list, W, el, sec);

            for (ClickableWidget w : Screens.getButtons(st.screen)) {
                Integer idx = st.index.get(w);
                if (idx != null) entryFade(st, c, w, idx, el);
                hoverFx(st, c, w, dt, now, down, click, mx);
            }

            if (click && PARTICLES) st.rings.add(new Ring(mx, my, now));
        }

        for (Applied a : st.applied) {
            a.w().setX(a.w().getX() - a.dx());
            a.w().setY(a.w().getY() - a.dy());
        }
        st.applied.clear();

        if (st.pushed) {
            c.getMatrices().pop();
            st.pushed = false;
        }

        if (live) {
            cursorFx(st, c, now, mx, my);

            float dur = st.title ? 650f : 260f;
            float base = st.title ? 0.85f : 0.5f;
            float t = clamp01(el / dur);
            int a = Math.round(255f * base * (1f - easeOutCubic(t)));
            if (a > 0) c.fill(0, 0, W, H, a << 24);
        }
    }

    private static void entryFade(State st, DrawContext c, ClickableWidget w, int idx, long el) {
        if (!w.visible) return;
        long delay = st.title ? 140L + 80L * idx : Math.min(260L, 28L * idx);
        float dur = st.title ? 560f : 420f;
        float t = clamp01((el - delay) / dur);
        if (t >= 1f) return;
        int a = Math.round(190f * (1f - easeOutCubic(t)));
        if (a > 2) c.fill(w.getX(), w.getY(), w.getX() + w.getWidth(), w.getY() + w.getHeight(), a << 24);
    }

    private static void hoverFx(State st, DrawContext c, ClickableWidget w, float dt, long now, boolean down, boolean click, int mx) {
        if (!w.visible) return;
        boolean button = w instanceof PressableWidget;
        boolean slider = w instanceof SliderWidget;
        boolean field = w instanceof TextFieldWidget;
        if (!button && !slider && !field) return;
        Hv s = st.hover.computeIfAbsent(w, k -> new Hv());
        int x = w.getX(), y = w.getY(), ww = w.getWidth(), hh = w.getHeight();

        if (field) {
            boolean foc = w.isFocused();
            s.p += ((foc ? 1f : 0f) - s.p) * Math.min(1f, dt * 12f);
            float f = s.p;
            if (f < 0.01f) return;
            int lw = Math.round(ww * f);
            int pulse = Math.round(25f * (float) Math.sin(now / 260.0));
            c.fill(x + (ww - lw) / 2, y + hh - 1, x + (ww + lw) / 2, y + hh, argb(Math.round(235f * f), 143, 211, 245));
            c.fillGradient(x, y + hh - 6, x + ww, y + hh - 1, 0x008FD3F5, argb(Math.round((34f + pulse) * f), 143, 211, 245));
            return;
        }

        if (FX && button && w.active && !w.isHovered()) {
            Integer ix = st.index.get(w);
            float ph = (((now / 1000f) + (ix == null ? 0 : ix) * 0.65f) % 7f) / 0.55f;
            if (ph < 1f && ww > 20) {
                int bx = x + Math.round((ww + 16) * ph) - 16;
                int al = Math.round(190f * (float) Math.sin(ph * Math.PI));
                int x0 = Math.max(x, bx), x1 = Math.min(x + ww, bx + 16);
                if (x1 > x0) {
                    c.fill(x0, y, x1, y + 1, argb(al, 235, 248, 255));
                    c.fill(x0, y + 1, x1, y + 2, argb(al / 4, 190, 230, 255));
                }
            }
        }
        boolean hov = w.isHovered() && w.active;
        s.p += ((hov ? 1f : 0f) - s.p) * Math.min(1f, dt * 16f);
        if (hov && !s.was) {
            s.sweepStart = now;
            if (!slider && now - st.start > 350L) playSnd("hover", 0.92f + 0.16f * (float) Math.random(), 0.6f);
        }
        s.was = hov;
        if (click && hov) {
            s.rippleStart = now;
            s.rippleX = mx;
        }
        float h = s.p;

        if (s.rippleStart >= 0L) {
            float p = (now - s.rippleStart) / 380f;
            if (p >= 1f) {
                s.rippleStart = -1L;
            } else {
                int cxr = Math.max(x, Math.min(x + ww, s.rippleX));
                int half = Math.round((ww + 20) * easeOutCubic(p));
                int al = Math.round(120f * (1f - p));
                c.enableScissor(x, y, x + ww, y + hh);
                c.fill(cxr - half, y, cxr + half, y + hh, argb(al, 143, 211, 245));
                c.disableScissor();
            }
        }

        if (h < 0.01f) return;

        c.fill(x, y, x + ww, y + hh, argb(Math.round(34f * h), 143, 211, 245));
        float pulse = 0.65f + 0.35f * (float) Math.sin(now / 240.0);
        int ha = Math.round(70f * h * pulse);
        c.fill(x - 1, y - 1, x + ww + 1, y, argb(ha, 143, 211, 245));
        c.fill(x - 1, y + hh, x + ww + 1, y + hh + 1, argb(ha, 143, 211, 245));
        c.fill(x - 1, y, x, y + hh, argb(ha, 143, 211, 245));
        c.fill(x + ww, y, x + ww + 1, y + hh, argb(ha, 143, 211, 245));
        int cl = Math.round(5f * h);
        int off = Math.round(3f * (1f - h));
        int ca = Math.round(235f * h);
        if (cl > 0) {
            int l = x - off, r = x + ww + off, t = y - off, b = y + hh + off;
            c.fill(l, t, l + cl, t + 1, argb(ca, 143, 211, 245));
            c.fill(l, t, l + 1, t + cl, argb(ca, 143, 211, 245));
            c.fill(r - cl, t, r, t + 1, argb(ca, 143, 211, 245));
            c.fill(r - 1, t, r, t + cl, argb(ca, 143, 211, 245));
            c.fill(l, b - 1, l + cl, b, argb(ca, 143, 211, 245));
            c.fill(l, b - cl, l + 1, b, argb(ca, 143, 211, 245));
            c.fill(r - cl, b - 1, r, b, argb(ca, 143, 211, 245));
            c.fill(r - 1, b - cl, r, b, argb(ca, 143, 211, 245));
        }
        int bar = Math.round(3f * h);
        if (bar > 0) c.fill(x, y, x + bar, y + hh, argb(Math.round(230f * h), 246, 247, 248));
        int lw = Math.round(ww * h);
        c.fill(x + (ww - lw) / 2, y + hh - 1, x + (ww + lw) / 2, y + hh, argb(Math.round(220f * h), 143, 211, 245));
        if (s.sweepStart >= 0L) {
            float p = (now - s.sweepStart) / 420f;
            if (p >= 1f) {
                s.sweepStart = -1L;
            } else {
                int bw = 12;
                float travel = ww + bw + hh;
                int bx = x - bw - hh + Math.round(travel * easeOutCubic(p));
                int al = Math.round(90f * (1f - p * 0.4f));
                c.enableScissor(x, y, x + ww, y + hh);
                for (int r = 0; r < hh; r++) {
                    int sx = bx + (hh - r) / 2;
                    c.fill(sx, y + r, sx + bw, y + r + 1, argb(al, 143, 211, 245));
                }
                c.disableScissor();
            }
        }
        if (down && hov && !slider) c.fill(x, y, x + ww, y + hh, 0x55000000);
    }

    private static void listFx(State st, DrawContext c, ClickableWidget list, int W, long el, float sec, float dt, int mx, int my) {
        int lx = list.getX(), ly = list.getY(), lw = list.getWidth(), lh = list.getHeight();
        int cx = W / 2;

        if (el < 900L) {
            int band = 30;
            int n = (lh + band - 1) / band;
            c.enableScissor(lx, ly, lx + lw, ly + lh);
            for (int i = 0; i < n; i++) {
                long delay = Math.min(420L, 45L * i);
                float t = clamp01((el - delay) / 340f);
                if (t >= 1f) continue;
                int a = Math.round(185f * (1f - easeOutCubic(t)));
                int top = ly + i * band;
                if (a > 2) c.fill(lx, top, lx + lw, Math.min(top + band, ly + lh), a << 24);
            }
            c.disableScissor();
        }

        boolean inside = mx >= lx && mx < lx + lw && my >= ly && my < ly + lh;
        st.listGlowA += ((inside ? 1f : 0f) - st.listGlowA) * Math.min(1f, dt * 9f);
        if (inside) {
            float target = my - 18f;
            if (st.listGlowY < 0f) st.listGlowY = target;
            st.listGlowY += (target - st.listGlowY) * Math.min(1f, dt * 14f);
        }
        if (st.listGlowA > 0.02f && st.listGlowY >= 0f) {
            int gy = Math.round(st.listGlowY);
            int a = Math.round(26f * st.listGlowA);
            c.enableScissor(lx, ly, lx + lw, ly + lh);
            c.fillGradient(lx, gy, lx + lw, gy + 18, 0x008FD3F5, argb(a, 143, 211, 245));
            c.fillGradient(lx, gy + 18, lx + lw, gy + 36, argb(a, 143, 211, 245), 0x008FD3F5);
            c.fill(lx, gy + 17, lx + Math.round(3f * st.listGlowA), gy + 19, argb(Math.round(150f * st.listGlowA), 143, 211, 245));
            c.disableScissor();
        }

        int ya = ly - 1, yb = ly + lh;
        float f1 = (sec * 0.45f) % 1f;
        float f2 = 1f - ((sec * 0.45f + 0.5f) % 1f);
        scanLine(c, W, ya, f1);
        scanLine(c, W, yb, f2);

        float ut = clamp01((el - 120f) / 520f);
        int uw = Math.round(46f * easeOutCubic(ut) + 4f * (float) Math.sin(sec * 1.6f) * ut);
        int ua = Math.round(210f * ut);
        if (uw > 0 && ly > 24) {
            int uy = Math.min(ly - 5, 27);
            c.fill(cx - uw, uy, cx + uw, uy + 1, argb(ua, 143, 211, 245));
            c.fillGradient(cx - uw, uy + 1, cx + uw, uy + 5, argb(ua / 5, 143, 211, 245), 0x008FD3F5);
        }
    }

    private static void scanLine(DrawContext c, int W, int y, float f) {
        int pos = Math.round(f * (W + 160)) - 80;
        for (int dx = -80; dx < 80; dx += 2) {
            float k = 1f - Math.abs(dx) / 80f;
            int a = Math.round(170f * k * k);
            if (a > 2) c.fill(pos + dx, y, pos + dx + 2, y + 1, argb(a, 143, 211, 245));
        }
    }

    private static void brandFx(State st, DrawContext c, ClickableWidget list, int W, long el, float sec) {
        MinecraftClient mc = MinecraftClient.getInstance();
        TextRenderer tr = mc.textRenderer;
        float in = easeOutCubic(clamp01((el - 80f) / 500f));
        if (in <= 0.02f) return;

        if (FX) {
            float br = 0.5f + 0.5f * (float) Math.sin(sec * 1.8f);
            drawEmblem(c, 3, 2, 24, (0.10f + 0.12f * br) * in);
        }
        drawEmblem(c, 6, 5, 18, 0.95f * in);
        if (tr != null && W >= 400 && in > 0.15f) {
            c.drawTextWithShadow(tr, "SNOW CLIENT", 27, 10, argb(Math.round(235f * in), 143, 211, 245));
            if (FX) {
                float sp = (sec % 4.5f) / 0.7f;
                if (sp < 1f) {
                    int tw = tr.getWidth("SNOW CLIENT");
                    int bx = 27 - 6 + Math.round((tw + 12) * easeOutCubic(sp));
                    int al = Math.round(110f * (float) Math.sin(sp * Math.PI) * in);
                    c.enableScissor(27, 9, 27 + tw, 19);
                    c.fillGradient(bx - 5, 9, bx + 5, 19, argb(0, 255, 255, 255), argb(al, 255, 255, 255));
                    c.fillGradient(bx + 5, 9, bx + 12, 19, argb(al, 255, 255, 255), argb(0, 255, 255, 255));
                    c.disableScissor();
                }
            }
        }

        if (list == null) return;
        if (FX && list.getY() >= 28 && list.getY() <= 46) {
            c.enableScissor(0, 0, W, list.getY() - 2);
            auroraFx(c, W, 66, sec);
            c.disableScissor();
        }
        int lx = list.getX(), ly = list.getY(), lw = list.getWidth(), lh = list.getHeight();
        int cx = lx + lw / 2, cy = ly + lh / 2;

        int sz = Math.min(lh - 16, 150);
        if (sz >= 48) {
            float a = (0.05f + 0.018f * (float) Math.sin(sec * 0.9f)) * in;
            if (FX) {
                c.getMatrices().push();
                c.getMatrices().translate((float) cx, (float) cy, 0f);
                c.getMatrices().multiply(RotationAxis.POSITIVE_Z.rotation((float) Math.sin(sec * 0.5f) * 0.09f));
                drawEmblem(c, -sz / 2, -sz / 2, sz, a);
                c.getMatrices().pop();
            } else {
                drawEmblem(c, cx - sz / 2, cy - sz / 2, sz, a);
            }
        }

        c.enableScissor(lx, ly, lx + lw, ly + lh);
        c.fillGradient(lx, ly, lx + lw, ly + 12, argb(Math.round(52f * in), 143, 211, 245), 0x008FD3F5);
        c.fillGradient(lx, ly + lh - 12, lx + lw, ly + lh, 0x008FD3F5, argb(Math.round(52f * in), 143, 211, 245));
        c.disableScissor();

        if (FX) {
            float c1 = (sec / 5.0f) % 1f;
            float c2 = 1f - (((sec + 2.5f) / 5.0f) % 1f);
            cometHead(c, Math.round(c1 * (W + 80)) - 40, ly - 1, in);
            cometHead(c, Math.round(c2 * (W + 80)) - 40, ly + lh, in);
            if (W >= 520) {
                int m = (W - 340) / 2;
                for (int i = 0; i < 10; i++) {
                    float per = 2.6f + (i * 0.43f) % 2.0f;
                    float u = sec / per + (i * 0.311f) % 1f;
                    int cyc = (int) Math.floor(u);
                    float b = (float) Math.pow(Math.max(0.0, Math.sin((u - cyc) * Math.PI)), 5.0);
                    if (b < 0.05f) continue;
                    double seed = i * 131.7 + cyc * 17.9;
                    int sx = (i % 2 == 0) ? 8 + Math.round(rnd(seed) * Math.max(1, m - 16)) : W - m + 8 + Math.round(rnd(seed) * Math.max(1, m - 16));
                    int sy = ly + 10 + Math.round(rnd(seed + 3.0) * Math.max(1, lh - 20));
                    sparkle(c, sx, sy, 1 + Math.round(3f * b), Math.round(230f * b * in));
                }
            }
        }

        int da = Math.round(235f * in);
        wingedDiamond(c, cx, ly - 1, da, sec);
        wingedDiamond(c, cx, ly + lh + 1, da, sec + 1.7f);

        if (ly >= 28 && ly <= 46 && tr != null) {
            int tw = tr.getWidth(st.screen.getTitle());
            if (tw > 0) {
                int ty = ly / 2;
                int mid = W / 2;
                int o1 = tw / 2 + 12, o2 = tw / 2 + 28;
                float k1 = 0.5f + 0.5f * (float) Math.sin(sec * 2.3f);
                float k2 = 0.5f + 0.5f * (float) Math.sin(sec * 1.7f + 2f);
                sparkle(c, mid - o1, ty, 2 + Math.round(2f * k1), Math.round((120f + 120f * k1) * in));
                sparkle(c, mid + o1, ty, 2 + Math.round(2f * k1), Math.round((120f + 120f * k1) * in));
                sparkle(c, mid - o2, ty - 4, 1 + Math.round(2f * k2), Math.round((90f + 120f * k2) * in));
                sparkle(c, mid + o2, ty + 4, 1 + Math.round(2f * k2), Math.round((90f + 120f * k2) * in));
            }
        }
    }

    private static void logoGlow(DrawContext c, int cx, float sec) {
        float pulse = 0.5f + 0.5f * (float) Math.sin(sec * 1.5f);
        int base = Math.round(2f + 3f * pulse);
        for (int k = 0; k < 9; k++) {
            c.fill(cx - 62 - k * 5, 30 - k * 2, cx + 62 + k * 5, 76 + k * 2, argb(base, 143, 211, 245));
        }
        int[][] pts = {{-66, 38}, {62, 35}, {-50, 70}, {68, 64}, {6, 27}, {-22, 77}, {40, 74}};
        for (int i = 0; i < pts.length; i++) {
            float per = 2.4f + i * 0.35f;
            float u = sec / per + i * 0.19f;
            float b = (float) Math.pow(Math.max(0.0, Math.sin((u - Math.floor(u)) * Math.PI)), 6.0);
            if (b < 0.05f) continue;
            sparkle(c, cx + pts[i][0], pts[i][1], 1 + Math.round(4f * b), Math.round(255f * b));
        }
    }

    private static void cometHead(DrawContext c, int x, int y, float in) {
        for (int k = 0; k < 36; k += 2) {
            float f = 1f - k / 36f;
            int a = Math.round(200f * f * f * in);
            if (a > 3) c.fill(x - k - 2, y, x - k, y + 1, argb(a, 190, 230, 255));
        }
        sparkle(c, x, y, 3, Math.round(240f * in));
    }

    private static void drawEmblem(DrawContext c, int x, int y, int size, float alpha) {
        if (alpha <= 0.004f || size <= 0) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1f, 1f, 1f, Math.min(1f, alpha));
        c.drawTexture(EMBLEM, x, y, size, size, 0f, 0f, 128, 128, 128, 128);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    private static void wingedDiamond(DrawContext c, int cx, int y, int a, float sec) {
        if (a < 3) return;
        int r = 3;
        int pulse = Math.round(25f * (float) Math.sin(sec * 2.0f));
        int aa = Math.max(0, Math.min(255, a + pulse));
        for (int i = -r; i <= r; i++) {
            int w = r - Math.abs(i);
            c.fill(cx - w, y + i, cx + w + 1, y + i + 1, argb(aa, 225, 245, 255));
        }
        c.fill(cx, y, cx + 1, y + 1, argb(aa, 255, 255, 255));
        for (int k = 0; k < 30; k += 2) {
            float f = 1f - k / 30f;
            int wa = Math.round(aa * f * f);
            if (wa < 3) continue;
            c.fill(cx + r + 3 + k, y, cx + r + 5 + k, y + 1, argb(wa, 143, 211, 245));
            c.fill(cx - r - 5 - k, y, cx - r - 3 - k, y + 1, argb(wa, 143, 211, 245));
        }
    }

    private static void sparkle(DrawContext c, int x, int y, int r, int a) {
        if (r < 1 || a < 4) return;
        a = Math.min(255, a);
        int col = argb(a, 225, 245, 255);
        c.fill(x - r, y, x + r + 1, y + 1, col);
        c.fill(x, y - r, x + 1, y + r + 1, col);
        int d = Math.max(1, r / 2);
        int col2 = argb(a / 3, 143, 211, 245);
        c.fill(x - d, y - d, x - d + 1, y - d + 1, col2);
        c.fill(x + d, y - d, x + d + 1, y - d + 1, col2);
        c.fill(x - d, y + d, x - d + 1, y + d + 1, col2);
        c.fill(x + d, y + d, x + d + 1, y + d + 1, col2);
        c.fill(x, y, x + 1, y + 1, argb(Math.min(255, a + 40), 255, 255, 255));
    }

    private static void ambientFx(State st, DrawContext c, int W, int H, long now, float dt) {
        if (PARTICLES) snowFx(st, c, W, H, now, dt);
        if (!PARTICLES) return;
        if (!st.particlesReady) {
            int n = Math.max(14, Math.min(44, (W * H) / 11000));
            for (int i = 0; i < n; i++) {
                Particle p = new Particle();
                p.x = st.rnd.nextFloat() * W;
                p.y = st.rnd.nextFloat() * H;
                p.vy = 4f + st.rnd.nextFloat() * 11f;
                p.sway = 0.4f + st.rnd.nextFloat() * 1.1f;
                p.phase = st.rnd.nextFloat() * 6.28f;
                p.size = st.rnd.nextInt(4) == 0 ? 2 : 1;
                st.particles.add(p);
            }
            st.particlesReady = true;
        }
        for (Particle p : st.particles) {
            p.y -= p.vy * dt;
            p.x += (float) Math.sin(now / 1000.0 * p.sway + p.phase) * 7f * dt;
            if (p.y < -4f) {
                p.y = H + 4f;
                p.x = st.rnd.nextFloat() * W;
            }
            float fade = clamp01(Math.min(p.y, H - p.y) / 40f);
            int a = Math.round((28f + 38f * (float) Math.sin(now / 650.0 + p.phase)) * fade);
            if (a > 2) c.fill((int) p.x, (int) p.y, (int) p.x + p.size, (int) p.y + p.size, argb(a, 235, 238, 242));
        }
    }

    private static void cursorFx(State st, DrawContext c, long now, int mx, int my) {
        if (st.lastMx == Integer.MIN_VALUE) {
            st.lastMx = mx;
            st.lastMy = my;
        }
        int ddx = mx - st.lastMx, ddy = my - st.lastMy;
        if (PARTICLES && ddx * ddx + ddy * ddy >= 4) {
            st.trail.add(new Spark(mx + st.rnd.nextFloat() * 2f - 1f, my + st.rnd.nextFloat() * 2f - 1f, now));
            st.lastMx = mx;
            st.lastMy = my;
            if (st.trail.size() > 28) st.trail.remove(0);
        }
        for (Iterator<Spark> it = st.trail.iterator(); it.hasNext(); ) {
            Spark sp = it.next();
            float p = (now - sp.t0) / 420f;
            if (p >= 1f) {
                it.remove();
                continue;
            }
            int a = Math.round(150f * (1f - p) * (1f - p));
            int sz = p < 0.4f ? 2 : 1;
            c.fill((int) sp.x, (int) (sp.y + p * 6f), (int) sp.x + sz, (int) (sp.y + p * 6f) + sz, argb(a, 143, 211, 245));
        }
        for (Iterator<Ring> it = st.rings.iterator(); it.hasNext(); ) {
            Ring r = it.next();
            float p = (now - r.t0) / 480f;
            if (p >= 1f) {
                it.remove();
                continue;
            }
            float rad = 4f + 26f * easeOutCubic(p);
            int a = Math.round(200f * (1f - p));
            for (int i = 0; i < 28; i++) {
                double ang = i * (Math.PI * 2.0 / 28.0);
                int px = Math.round(r.x + (float) Math.cos(ang) * rad);
                int py = Math.round(r.y + (float) Math.sin(ang) * rad);
                c.fill(px, py, px + 1, py + 1, argb(a, 143, 211, 245));
            }
            for (int j = 0; j < 6; j++) {
                double ang = j * (Math.PI / 3.0) + p * 0.9;
                for (float t = rad * 0.25f; t < rad * 1.15f; t += 2f) {
                    int px = Math.round(r.x + (float) Math.cos(ang) * t);
                    int py = Math.round(r.y + (float) Math.sin(ang) * t);
                    c.fill(px, py, px + 1, py + 1, argb(Math.round(a * 0.8f), 225, 245, 255));
                }
            }
        }
    }

    private static void snowFx(State st, DrawContext c, int W, int H, long now, float dt) {
        if (!st.flakesReady) {
            int n = Math.max(40, Math.min(130, (W * H) / 6500));
            for (int i = 0; i < n; i++) {
                int l = st.rnd.nextInt(3);
                st.flakes.add(new float[]{st.rnd.nextFloat() * W, st.rnd.nextFloat() * H,
                        7f + l * 8f + st.rnd.nextFloat() * 7f, 0.4f + st.rnd.nextFloat() * 1.2f,
                        st.rnd.nextFloat() * 6.28f, l});
            }
            st.flakesReady = true;
        }
        for (float[] f : st.flakes) {
            int l = (int) f[5];
            f[1] += f[2] * dt;
            f[0] += (float) Math.sin(now / 1000.0 * f[3] + f[4]) * (6f + l * 4f) * dt;
            if (f[1] > H + 4f) {
                f[1] = -4f;
                f[0] = st.rnd.nextFloat() * W;
            }
            int a = Math.round(60f + l * 45f + 35f * (float) Math.sin(now / 520.0 + f[4]));
            a = Math.max(0, Math.min(235, a));
            int x = (int) f[0], y = (int) f[1];
            if (l == 0) {
                c.fill(x, y, x + 1, y + 1, argb(a, 225, 243, 255));
            } else if (l == 1) {
                c.fill(x, y, x + 2, y + 2, argb(a, 225, 243, 255));
            } else {
                c.fill(x, y, x + 1, y + 1, argb(Math.min(255, a + 20), 255, 255, 255));
                c.fill(x - 1, y, x, y + 1, argb(a / 2, 190, 228, 250));
                c.fill(x + 1, y, x + 2, y + 1, argb(a / 2, 190, 228, 250));
                c.fill(x, y - 1, x + 1, y, argb(a / 2, 190, 228, 250));
                c.fill(x, y + 1, x + 1, y + 2, argb(a / 2, 190, 228, 250));
            }
        }
    }

private static void auroraFx(DrawContext c, int W, int H, float sec) {
        int h = Math.min(H / 2, 170);
        for (int x = 0; x < W; x += 6) {
            double w1 = Math.sin(x * 0.011 + sec * 0.5);
            double w2 = Math.sin(x * 0.027 - sec * 0.8 + 1.3);
            double w3 = Math.sin(x * 0.005 + sec * 0.2);
            float k = (float) (0.5 + 0.5 * (w1 * 0.6 + w2 * 0.4));
            float amp = (float) (0.5 + 0.5 * w3);
            int a = Math.round(40f * amp * k);
            if (a < 2) continue;
            int top = Math.round(h * (0.3f + 0.5f * k));
            float m = (float) (0.5 + 0.5 * w2);
            int r = Math.round(143 + (110 - 143) * m), g = Math.round(211 + (240 - 211) * m), b = Math.round(245 + (215 - 245) * m);
            c.fillGradient(x, 0, x + 6, top, argb(0, r, g, b), argb(a, r, g, b));
            c.fillGradient(x, top, x + 6, top + h / 3, argb(a, r, g, b), argb(0, r, g, b));
        }
    }

    private static void titleFx(State st, DrawContext c, int W, int H, long now, float sec, float dt) {
        int cx = W / 2;
        if (!welcomed && now - st.start > 450L) {
            welcomed = true;
            playSnd("welcome", 1f, 0.7f);
        }

        c.fillGradient(0, 0, W, Math.min(70, H / 3), 0x66000000, 0x00000000);
        c.fillGradient(0, Math.max(0, H - 70), W, H, 0x00000000, 0x80000000);
        int ga = Math.round(9f + 7f * (float) Math.sin(sec * 0.9f));
        c.fillGradient(0, H / 2, W, H, 0x008FD3F5, (Math.max(0, ga) << 24) | 0x8FD3F5);
        auroraFx(c, W, H, sec);
        if (PARTICLES) snowFx(st, c, W, H, now, dt);

        if (PARTICLES && cx - 125 >= 40) {
            if (!st.particlesReady) {
                for (int i = 0; i < 36; i++) {
                    Particle p = new Particle();
                    spawn(p, st.rnd, W, H, true);
                    st.particles.add(p);
                }
                st.particlesReady = true;
            }
            for (Particle p : st.particles) {
                p.y -= p.vy * dt;
                p.x += (float) Math.sin(now / 1000.0 * p.sway + p.phase) * 8f * dt;
                if (p.y < -4f) spawn(p, st.rnd, W, H, false);
                float fade = clamp01(Math.min(p.y, H - p.y) / 40f);
                int a = Math.round((45f + 55f * (float) Math.sin(now / 700.0 + p.phase)) * fade);
                if (a > 2) c.fill((int) p.x, (int) p.y, (int) p.x + p.size, (int) p.y + p.size, argb(a, 235, 238, 242));
            }
        }

        float period = 4.6f;
        int cyc = (int) Math.floor(sec / period);
        float f = (sec - cyc * period) / 0.85f;
        if (PARTICLES && f >= 0f && f < 1f) {
            float sx = rnd(cyc * 31.7 + 1.0) * W * 0.65f;
            float sy = 6f + rnd(cyc * 17.3 + 2.0) * H * 0.3f;
            float hx = sx + f * 300f, hy = sy + f * 150f;
            for (int i = 0; i < 14; i++) {
                float k = 1f - i / 14f;
                int a = Math.round(230f * k * k * (1f - f * 0.5f));
                int px = Math.round(hx - i * 4.5f), py = Math.round(hy - i * 2.25f);
                c.fill(px, py, px + 2, py + 1, argb(a, 143, 211, 245));
            }
        }

        if (FX) logoGlow(c, cx, sec);

        int half = Math.round(70f + 40f * (float) Math.sin(sec * 1.4f));
        float baseA = 140f + 70f * (float) Math.sin(sec * 2.1f);
        for (int dx = -half; dx < half; dx += 2) {
            float ff = 1f - Math.abs(dx) / (float) half;
            int a = Math.round(baseA * ff * ff);
            if (a > 2) {
                c.fill(cx + dx, 77, cx + dx + 2, 78, argb(a, 246, 247, 248));
                c.fill(cx + dx, 78, cx + dx + 2, 79, argb(a / 3, 200, 205, 210));
            }
        }

        for (int o = 0; o < (PARTICLES ? 2 : 0); o++) {
            for (int i = 0; i < 9; i++) {
                double ang = sec * 1.3 - i * 0.09 + o * Math.PI;
                int px = cx + (int) Math.round(Math.cos(ang) * 150.0);
                int py = 53 + (int) Math.round(Math.sin(ang) * 30.0);
                float k = 1f - i / 9f;
                int a = Math.round(210f * k * k);
                int sz = i == 0 ? 2 : 1;
                c.fill(px, py, px + sz, py + sz, argb(a, 143, 211, 245));
            }
        }

        float sp = (sec % 5.5f) / 0.9f;
        if (sp < 1f) {
            int bx = cx - 150 + Math.round(300f * easeOutCubic(sp));
            int al = Math.round(70f * (float) Math.sin(sp * Math.PI));
            c.enableScissor(cx - 137, 28, cx + 137, 76);
            for (int r = 0; r < 48; r++) {
                int sx = bx + (48 - r) / 2;
                c.fill(sx, 28 + r, sx + 14, 29 + r, argb(al, 143, 211, 245));
            }
            c.disableScissor();
        }

        for (int i = 0; i < (PARTICLES ? 7 : 0); i++) {
            float per = 2.2f + (i * 0.37f) % 1.6f;
            float ph = (i * 0.173f) % 1f;
            float u = sec / per + ph;
            int cycle = (int) Math.floor(u);
            float ff = u - cycle;
            float b = (float) Math.pow(Math.max(0.0, Math.sin(ff * Math.PI)), 6.0);
            if (b < 0.03f) continue;
            double seed = i * 7919.0 + cycle * 104.729;
            int sx = cx - 118 + Math.round(rnd(seed) * 236f);
            int sy = 34 + Math.round(rnd(seed + 1.0) * 36f);
            int size = 1 + Math.round(3f * b);
            int a = Math.round(255f * b);
            c.fill(sx - size, sy, sx + size + 1, sy + 1, argb(a, 143, 211, 245));
            c.fill(sx, sy - size, sx + 1, sy + size + 1, argb(a, 143, 211, 245));
            c.fill(sx, sy, sx + 1, sy + 1, argb(Math.min(255, a + 40), 143, 211, 245));
        }
    }

    private static void spawn(Particle p, Random r, int W, int H, boolean anywhere) {
        int cx = W / 2;
        float zone = Math.max(1f, cx - 137f);
        p.x = r.nextBoolean() ? 6f + r.nextFloat() * zone : cx + 131f + r.nextFloat() * zone;
        p.y = anywhere ? r.nextFloat() * H : H + 4f;
        p.vy = 6f + r.nextFloat() * 14f;
        p.sway = 0.5f + r.nextFloat() * 1.2f;
        p.phase = r.nextFloat() * 6.28f;
        p.size = r.nextInt(3) == 0 ? 2 : 1;
    }

    private static long nowMs() {
        return System.nanoTime() / 1_000_000L;
    }

    private static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    private static float easeOutCubic(float t) {
        float u = 1f - t;
        return 1f - u * u * u;
    }

    private static float easeOutBack(float t) {
        float c1 = 1.70158f, c3 = c1 + 1f;
        float u = t - 1f;
        return 1f + c3 * u * u * u + c1 * u * u;
    }

    private static float rnd(double s) {
        double v = Math.sin(s * 12.9898) * 43758.5453;
        return (float) (v - Math.floor(v));
    }

    private static int argb(int a, int r, int g, int b) {
        a = Math.max(0, Math.min(255, a));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
