package cc.snow.menuanim;

import net.minecraft.util.Identifier;

import java.util.Random;

/** Fondos animados (gifs convertidos a cuadros PNG en assets/snow_menu_anim/textures/gui/title/gifs/<id>/fNN.png). */
public final class TitleGifs {
    public static final String[] IDS = {"cerezo", "casa", "montanas", "luna", "espada", "lago"};
    public static final String[] NAMES = {"Cerezo al atardecer", "Casa al atardecer", "Montañas al anochecer", "Luna sobre la niebla", "Espada en el bosque", "Lago rosado"};
    public static final int[] COUNT = {40, 24, 24, 24, 40, 20};
    public static final int[] MS = {125, 250, 166, 100, 192, 100};
    public static final int[] W = {640, 688, 640, 640, 540, 640};
    public static final int[] H = {640, 340, 400, 400, 304, 400};
    /** El gif "aleatorio" se sortea una vez cada vez que se inicia Minecraft. */
    public static final int SESSION = new Random().nextInt(IDS.length);
    private static final Identifier[][] FRAMES = new Identifier[IDS.length][];

    private TitleGifs() {
    }

    public static int index(String id) {
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return i;
        return -1;
    }

    public static Identifier frame(int gif, int f) {
        if (FRAMES[gif] == null) {
            Identifier[] a = new Identifier[COUNT[gif]];
            for (int i = 0; i < a.length; i++)
                a[i] = Identifier.of("snow_menu_anim", "textures/gui/title/gifs/" + IDS[gif] + "/f" + (i < 10 ? "0" : "") + i + ".png");
            FRAMES[gif] = a;
        }
        return FRAMES[gif][Math.floorMod(f, COUNT[gif])];
    }
}
