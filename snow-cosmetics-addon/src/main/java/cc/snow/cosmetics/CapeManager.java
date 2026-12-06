package cc.snow.cosmetics;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class CapeManager {
    private static final Identifier STATIC_SNOW = Identifier.of("snow_cosmetics", "textures/cape/snow_client.png");
    private static final Identifier EMBLEM = Identifier.of("snow_cosmetics", "textures/cape/snow_emblem.png");
    private static final Map<String, Identifier> THEME_CAPES = new HashMap<>();
    private static final class Anim {
        final String dir;
        final double fps;
        final Identifier id, still;
        NativeImageBackedTexture tex;
        List<NativeImage> frames;
        int frame = -1;
        boolean tried, used;

        Anim(String dir, double fps, Identifier id, Identifier still) {
            this.dir = dir;
            this.fps = fps;
            this.id = id;
            this.still = still;
        }
    }

    private static final Anim SNOW_ANIM = new Anim("anim", 8.0, Identifier.of("snow_cosmetics", "cape_anim/snow_client"), STATIC_SNOW);
    private static final Map<String, Anim> THEME_ANIMS = new HashMap<>();
    private static final Anim EMBLEM_ANIM = new Anim("anim_emblema", 12.0, Identifier.of("snow_cosmetics", "cape_anim/emblema"), EMBLEM);

    private static final Map<String, Identifier> custom = new HashMap<>();
    private static int seenRevision = -1;

    private CapeManager() {
    }

    public static Identifier capeFor(AbstractClientPlayerEntity p) {
        Remote.Look look = Remote.look(p);
        if (look == null || !look.enabled) return null;
        String id = look.equipped.get("cape");
        if (id == null) return null;
        boolean local = p == MinecraftClient.getInstance().player;
        if (local && seenRevision != Config.revision) {
            seenRevision = Config.revision;
            releaseCustom();
        }
        if (Catalog.CAPE_SNOW.equals(id)) return anim(SNOW_ANIM);
        if (Catalog.CAPE_EMBLEM.equals(id)) return anim(EMBLEM_ANIM);
        String theme = Catalog.theme(id, "cape_");
        if (theme != null) {
            Identifier still = THEME_CAPES.computeIfAbsent(theme, t -> Identifier.of("snow_cosmetics", "textures/cape/" + t + "_emblem.png"));
            Anim a = THEME_ANIMS.computeIfAbsent(theme, t -> new Anim("anim_" + t, 12.0, Identifier.of("snow_cosmetics", "cape_anim/" + t), still));
            return anim(a);
        }
        if (look.customCape != null) return remoteCape(look);
        return local ? customCape(id) : null;
    }

    private static Identifier anim(Anim a) {
        if (!a.tried) {
            a.tried = true;
            loadAnim(a);
        }
        a.used = true;
        return a.tex != null ? a.id : a.still;
    }

    public static void tick() {
        tick(SNOW_ANIM);
        tick(EMBLEM_ANIM);
        for (Anim a : THEME_ANIMS.values()) tick(a);
    }

    private static void tick(Anim a) {
        if (a.tex == null || a.frames == null || a.frames.isEmpty() || a.tex.getImage() == null) return;
        if (!a.used) return;
        a.used = false;
        int f = (int) ((System.nanoTime() / 1.0e9 * a.fps) % a.frames.size());
        if (f != a.frame) {
            a.frame = f;
            a.tex.getImage().copyFrom(a.frames.get(f));
            a.tex.upload();
        }
    }

    private static void loadAnim(Anim a) {
        try {
            List<NativeImage> fr = new ArrayList<>();
            for (int i = 0; i < 512; i++) {
                try (InputStream in = CapeManager.class.getResourceAsStream(String.format("/assets/snow_cosmetics/textures/cape/%s/%02d.png", a.dir, i))) {
                    if (in == null) break;
                    fr.add(NativeImage.read(in));
                }
            }
            if (fr.isEmpty()) return;
            NativeImage first = fr.get(0);
            NativeImage img = new NativeImage(first.getWidth(), first.getHeight(), true);
            img.copyFrom(first);
            NativeImageBackedTexture t = new NativeImageBackedTexture(img);
            MinecraftClient.getInstance().getTextureManager().registerTexture(a.id, t);
            a.tex = t;
            a.frames = fr;
            a.frame = 0;
        } catch (Exception e) {
            SnowCosmetics.LOG.warn("No se pudo cargar la capa animada {} (se usa la estática): {}", a.dir, e.toString());
            a.tex = null;
        }
    }

    private static Identifier customCape(String id) {
        Identifier cached = custom.get(id);
        if (cached != null) return cached;
        String rel = Config.customCapes.get(id);
        if (rel == null) return null;
        try {
            Path base = Config.dir().toAbsolutePath().normalize();
            Path f = base.resolve(rel).normalize();
            if (!f.startsWith(base) || !Files.isRegularFile(f)) return null;
            NativeImage src;
            try (InputStream in = Files.newInputStream(f)) {
                src = NativeImage.read(in);
            }
            NativeImage img = toSheet(src);
            Identifier tid = Identifier.of("snow_cosmetics", "cape_custom/" + id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_"));
            MinecraftClient.getInstance().getTextureManager().registerTexture(tid, new NativeImageBackedTexture(img));
            custom.put(id, tid);
            return tid;
        } catch (Exception e) {
            SnowCosmetics.LOG.warn("No se pudo cargar la capa propia {}: {}", id, e.toString());
            return null;
        }
    }

    private static NativeImage toSheet(NativeImage src) {
        if (src.getWidth() == 22 && src.getHeight() == 17) {
            NativeImage img = new NativeImage(64, 32, true);
            src.copyRect(img, 0, 0, 0, 0, 22, 17, false, false);
            src.close();
            return img;
        }
        return src;
    }

    private static final Map<String, Identifier> remoteCustom = new HashMap<>();

    private static Identifier remoteCape(Remote.Look look) {
        Identifier cached = remoteCustom.get(look.capeKey);
        if (cached != null) return cached;
        try {
            NativeImage img = toSheet(NativeImage.read(new java.io.ByteArrayInputStream(look.customCape)));
            Identifier tid = Identifier.of("snow_cosmetics", "cape_remote/" + look.capeKey.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_"));
            MinecraftClient.getInstance().getTextureManager().registerTexture(tid, new NativeImageBackedTexture(img));
            remoteCustom.put(look.capeKey, tid);
            return tid;
        } catch (Exception e) {
            remoteCustom.put(look.capeKey, null);
            SnowCosmetics.LOG.warn("No se pudo cargar una capa propia de otro jugador: {}", e.toString());
            return null;
        }
    }

    private static void releaseCustom() {
        for (Identifier tid : custom.values()) {
            try {
                MinecraftClient.getInstance().getTextureManager().destroyTexture(tid);
            } catch (Exception ignored) {
            }
        }
        custom.clear();
    }
}
