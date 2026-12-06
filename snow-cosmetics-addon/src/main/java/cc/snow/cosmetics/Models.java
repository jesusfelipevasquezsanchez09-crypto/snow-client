package cc.snow.cosmetics;

import cc.snow.cosmetics.model.PetModel;
import cc.snow.cosmetics.model.WingsModel;

import java.io.InputStream;

public final class Models {
    private static WingsModel wingsDragon, wingsAngel, wingsBlack;
    private static boolean wingsDragonTried, wingsAngelTried, wingsBlackTried;

    private Models() {
    }

    public static WingsModel wingsDragon() {
        if (!wingsDragonTried) {
            wingsDragonTried = true;
            try (InputStream in = Models.class.getResourceAsStream("/assets/snow_cosmetics/models/wings_dragon.bin")) {
                if (in != null) wingsDragon = WingsModel.load(in, 1);
                else SnowCosmetics.LOG.warn("Falta models/wings_dragon.bin en el jar (ejecuta tools/bake-cosmetics.js)");
            } catch (Exception e) {
                SnowCosmetics.LOG.warn("No se pudieron cargar las alas de dragón: {}", e.toString());
            }
        }
        return wingsDragon;
    }

    public static WingsModel wingsAngel() {
        if (!wingsAngelTried) {
            wingsAngelTried = true;
            try (InputStream in = Models.class.getResourceAsStream("/assets/snow_cosmetics/models/wings_angel.bin")) {
                if (in != null) wingsAngel = WingsModel.load(in, 2);
                else SnowCosmetics.LOG.warn("Falta models/wings_angel.bin en el jar (ejecuta tools/bake-cosmetics.js)");
            } catch (Exception e) {
                SnowCosmetics.LOG.warn("No se pudieron cargar las alas de ángel: {}", e.toString());
            }
        }
        return wingsAngel;
    }

    public static WingsModel wingsBlack() {
        if (!wingsBlackTried) {
            wingsBlackTried = true;
            try (InputStream in = Models.class.getResourceAsStream("/assets/snow_cosmetics/models/wings_black.bin")) {
                if (in != null) wingsBlack = WingsModel.load(in, 3);
                else SnowCosmetics.LOG.warn("Falta models/wings_black.bin en el jar (ejecuta tools/bake-cosmetics.js)");
            } catch (Exception e) {
                SnowCosmetics.LOG.warn("No se pudieron cargar las alas negras: {}", e.toString());
            }
        }
        return wingsBlack;
    }

    private static final java.util.Map<String, WingsModel> extra = new java.util.HashMap<>();

    private static WingsModel lazy(String file, int style) {
        return lazy(file, style, null);
    }

    private static WingsModel lazy(String file, int style, String tex) {
        String key = file + "|" + tex;
        if (extra.containsKey(key)) return extra.get(key);
        WingsModel w = null;
        try (InputStream in = Models.class.getResourceAsStream("/assets/snow_cosmetics/models/" + file)) {
            if (in != null) {
                w = WingsModel.load(in, style);
                w.tex = tex;
            } else SnowCosmetics.LOG.warn("Falta models/{} en el jar (ejecuta tools/bake-cosmetics.js)", file);
        } catch (Exception e) {
            SnowCosmetics.LOG.warn("No se pudo cargar {}: {}", file, e.toString());
        }
        extra.put(key, w);
        return w;
    }

    public static WingsModel hatFor(String id) {
        if (Catalog.HAT_CINTA.equals(id)) return lazy("bandana.bin", 5);
        String t = Catalog.theme(id, "hat_cinta_");
        if (t != null) return lazy("bandana_" + t + ".bin", 7, "textures/" + t + ".png");
        return null;
    }

    public static WingsModel wingsFor(String id) {
        if (Catalog.WINGS_DRAGON.equals(id)) return wingsDragon();
        if (Catalog.WINGS_ANGEL.equals(id)) return wingsAngel();
        if (Catalog.WINGS_NEGRAS.equals(id) || Catalog.WINGS_NOCHE_AZUL.equals(id)) return wingsBlack();
        if (Catalog.WINGS_SNOW.equals(id)) return lazy("wings_snow.bin", 4);
        String t = Catalog.theme(id, "wings_");
        if (t != null) return lazy("wings_tex.bin", 6, "textures/" + t + ".png");
        return null;
    }

    public static WingsModel wingsFor(String id, boolean far) {
        if (far) {
            WingsModel l = null;
            if (Catalog.WINGS_NEGRAS.equals(id) || Catalog.WINGS_NOCHE_AZUL.equals(id)) l = lazy("wings_black_lod.bin", 3);
            else if (Catalog.WINGS_SNOW.equals(id)) l = lazy("wings_snow_lod.bin", 4);
            else {
                String t = Catalog.theme(id, "wings_");
                if (t != null) l = lazy("wings_tex_lod.bin", 6, "textures/" + t + ".png");
            }
            if (l != null) return l;
        }
        return wingsFor(id);
    }

    private static final java.util.Map<String, PetModel> PETS = new java.util.HashMap<>();
    private static final java.util.Set<String> PET_FAIL = new java.util.HashSet<>();

    public static PetModel pet() {
        return pet(cc.snow.cosmetics.Catalog.PET_DRAGON_AZUL);
    }

    public static PetModel pet(String id) {
        if (id == null || cc.snow.cosmetics.Catalog.pet(id) == null || PET_FAIL.contains(id)) return null;
        PetModel cached = PETS.get(id);
        if (cached != null) return cached;
        String file = id.equals(cc.snow.cosmetics.Catalog.PET_DRAGON_AZUL) ? "dragon.bin" : id + ".bin";
        try (InputStream in = Models.class.getResourceAsStream("/assets/snow_cosmetics/models/" + file)) {
            if (in == null) throw new java.io.IOException("falta models/" + file);
            PetModel pm = PetModel.load(in);
            PETS.put(id, pm);
            return pm;
        } catch (Exception e) {
            PET_FAIL.add(id);
            SnowCosmetics.LOG.warn("No se pudo cargar la mascota {}: {}", id, e.toString());
            return null;
        }
    }
}
