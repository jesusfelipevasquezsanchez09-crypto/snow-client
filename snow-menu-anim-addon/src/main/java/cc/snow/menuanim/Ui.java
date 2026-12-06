package cc.snow.menuanim;

import net.minecraft.client.gui.DrawContext;

/** Dibujo basico compartido por TitleUi y MediaWidget (cajas redondeadas de cristal, triangulos, hit-test). */
final class Ui {
    private Ui() {
    }

    static void round(DrawContext ctx, int x1, int y1, int x2, int y2, int col) {
        ctx.fill(x1 + 1, y1, x2 - 1, y2, col);
        ctx.fill(x1, y1 + 1, x1 + 1, y2 - 1, col);
        ctx.fill(x2 - 1, y1 + 1, x2, y2 - 1, col);
    }

    static void rbox(DrawContext ctx, int x1, int y1, int x2, int y2, int bg, int line) {
        round(ctx, x1, y1, x2, y2, line);
        round(ctx, x1 + 1, y1 + 1, x2 - 1, y2 - 1, bg);
    }

    static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** Triangulo de 5x10: left=true apunta a la izquierda (base a la derecha en bx); false apunta a la derecha (base en bx). */
    static void tri(DrawContext ctx, int bx, int cy, boolean left, int col) {
        for (int r = 0; r < 10; r++) {
            int wd = 5 - (int) Math.abs(r - 4.5);
            int yy = cy - 5 + r;
            if (left) ctx.fill(bx - wd, yy, bx, yy + 1, col);
            else ctx.fill(bx, yy, bx + wd, yy + 1, col);
        }
    }
}
