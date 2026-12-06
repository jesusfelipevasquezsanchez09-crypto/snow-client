package cc.snow.cosmetics.mods;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

public final class Features {
    private Features() {
    }

    private static KeyBinding zoomKey, freelookKey;

    private static boolean zooming;
    private static float zoomMul = 1f;
    private static double savedSens = -1;
    public static float flYaw, flPitch;
    private static boolean freelook;
    private static Perspective savedPerspective;
    private static double savedGamma = -1;
    public static int bestCombo;
    private static long lastHitAt;
    private static LivingEntity lastTarget;
    private static long lastTargetAt;

    public static void init() {
        zoomKey = KeyBindingHelper.registerKeyBinding(cc.snow.cosmetics.V.key("key.snow_cosmetics.zoom", GLFW.GLFW_KEY_C));
        freelookKey = KeyBindingHelper.registerKeyBinding(cc.snow.cosmetics.V.key("key.snow_cosmetics.freelook", GLFW.GLFW_KEY_LEFT_ALT));
        ClientTickEvents.END_CLIENT_TICK.register(Features::tick);
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient()) {
                onAttack(player, entity);
                Tweaks.onAttack(player, entity);
            }
            return net.minecraft.util.ActionResult.PASS;
        });
    }

    private static void tick(MinecraftClient c) {
        if (c.player == null || c.world == null) {
            restore(c);
            return;
        }
        sprint(c);
        zoom(c);
        syncKey(freelookKey, "freelook", GLFW.GLFW_KEY_LEFT_ALT);
        syncKey(zoomKey, "zoom", GLFW.GLFW_KEY_C);
        freelook(c);
        fullbright(c);
        timeChanger(c);
        hitbox(c);
        comboTimeout(c);
        killEffects(c);
    }

    private static void restore(MinecraftClient c) {
        zooming = false;
        zoomMul = 1f;
        freelook = false;
    }

    private static void sprint(MinecraftClient c) {
        if (!O.on("toggle-sprint")) return;
        var p = c.player;
        if (c.options.forwardKey.isPressed() && !p.isSneaking() && !p.isUsingItem() && !p.horizontalCollision
                && p.getHungerManager().getFoodLevel() > 6) p.setSprinting(true);
    }

    public static boolean sprinting() {
        MinecraftClient c = MinecraftClient.getInstance();
        return O.on("toggle-sprint") && c.player != null && c.player.isSprinting();
    }

    private static void zoom(MinecraftClient c) {
        boolean want = O.on("zoom") && zoomKey.isPressed() && c.currentScreen == null;
        float target = want ? 1f / Math.max(1, O.n("zoom", "Nivel de Zoom", 4)) : 1f;
        zoomMul = O.b("zoom", "Transición Cinemática") ? zoomMul + (target - zoomMul) * 0.35f : target;
        if (Math.abs(zoomMul - target) < 0.002f) zoomMul = target;
        var sens = c.options.getMouseSensitivity();
        if (want) {
            if (savedSens < 0) savedSens = sens.getValue();
            if (O.b("zoom", "Sensibilidad Suave")) sens.setValue(savedSens * target);
        } else if (savedSens >= 0) {
            sens.setValue(savedSens);
            savedSens = -1;
        }
        zooming = want;
    }

    public static float zoomMul() {
        return O.on("zoom") ? zoomMul : 1f;
    }

    private static void syncKey(KeyBinding kb, String mod, int def) {
        int want;
        try {
            want = Integer.parseInt(O.s(mod, "Tecla").trim());
        } catch (Exception e) {
            want = def;
        }
        if (want <= 0 || KeyBindingHelper.getBoundKeyOf(kb).getCode() == want) return;
        kb.setBoundKey(net.minecraft.client.util.InputUtil.Type.KEYSYM.createFromCode(want));
        KeyBinding.updateKeysByCode();
    }

    private static void freelook(MinecraftClient c) {
        boolean want = O.on("freelook") && freelookKey.isPressed() && c.currentScreen == null;
        if (want && !freelook) {
            flYaw = c.player.getYaw();
            flPitch = c.player.getPitch();
            savedPerspective = c.options.getPerspective();
            if (savedPerspective == Perspective.FIRST_PERSON) c.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        } else if (!want && freelook) {
            if (O.b("freelook", "Volver a 1ra Persona al Soltar") && savedPerspective != null) c.options.setPerspective(savedPerspective);
        }
        freelook = want;
    }

    public static boolean freelookActive() {
        return freelook;
    }

    public static void freelookLook(double dx, double dy) {
        flYaw += (float) dx * 0.15f * (O.b("freelook", "Invertir Eje X") ? -1f : 1f);
        flPitch = MathHelper.clamp(flPitch + (float) dy * 0.15f, -90f, 90f);
    }

    private static void fullbright(MinecraftClient c) {
        var g = c.options.getGamma();
        if (O.on("fullbright")) {
            if (savedGamma < 0) savedGamma = g.getValue();
            ((cc.snow.cosmetics.mixin.SimpleOptionAccessor) (Object) g).snow$setValue(O.n("fullbright", "Nivel de Gamma", 500) / 100.0);
        } else if (savedGamma >= 0) {
            g.setValue(savedGamma);
            savedGamma = -1;
        }
    }

    private static void timeChanger(MinecraftClient c) {
        if (!O.on("time-changer")) return;
        String t = O.s("time-changer", "Hora Fija");
        cc.snow.cosmetics.V.setTimeOfDay(c.world, t.startsWith("Atardecer") ? 12500L : t.startsWith("Noche") ? 18000L : 6000L);
    }

    private static boolean hitboxSet;

    private static void hitbox(MinecraftClient c) {
        boolean on = O.on("hitbox");
        if (on != hitboxSet) {
            cc.snow.cosmetics.V.hitboxes(on);
            hitboxSet = on;
        }
    }

    public static float[] hitboxColor() {
        String s = O.s("hitbox", "Color de Hitbox");
        return s.startsWith("Cian") ? new float[]{0f, 0.95f, 1f} : s.startsWith("Verde") ? new float[]{0.2f, 1f, 0.4f} : new float[]{1f, 0.1f, 0.2f};
    }

    private static void onAttack(net.minecraft.entity.player.PlayerEntity p, Entity e) {
        long now = System.currentTimeMillis();
        if (now - lastHitAt > 3000) Stats.combo = 0;
        Stats.combo++;
        bestCombo = Math.max(bestCombo, Stats.combo);
        lastHitAt = now;
        Vec3d eye = p.getEyePos(), end = eye.add(p.getRotationVec(1f).multiply(8));
        var hit = e.getBoundingBox().raycast(eye, end);
        Stats.lastReach = hit.isPresent() ? eye.distanceTo(hit.get()) : eye.distanceTo(cc.snow.cosmetics.V.pos(e));
        if (e instanceof LivingEntity le) {
            lastTarget = le;
            lastTargetAt = now;
            Stats.target = le;
            Stats.targetAt = now;
        }
    }

    private static void comboTimeout(MinecraftClient c) {
        long now = System.currentTimeMillis();
        if (Stats.combo > 0 && (now - lastHitAt > 3000 || c.player.hurtTime > 0)) Stats.combo = 0;
        if (Stats.lastReach >= 0 && now - lastHitAt > 5000) Stats.lastReach = -1;
    }

    private static void killEffects(MinecraftClient c) {
        if (lastTarget == null) return;
        if (System.currentTimeMillis() - lastTargetAt > 2500) {
            lastTarget = null;
            return;
        }
        if (!lastTarget.isAlive() || lastTarget.getHealth() <= 0f) {
            Stats.onKill();
            if (O.on("kill-effects")) {
                String e = O.s("kill-effects", "Efecto Principal");
                ParticleEffect pt = e.startsWith("Explosi") ? ParticleTypes.FLAME : e.startsWith("Nube") ? ParticleTypes.SNOWFLAKE : ParticleTypes.ELECTRIC_SPARK;
                var r = c.world.getRandom();
                for (int i = 0; i < 40; i++)
                    cc.snow.cosmetics.V.particle(c.world, pt, lastTarget.getX() + (r.nextDouble() - 0.5) * 0.8, lastTarget.getY() + r.nextDouble() * lastTarget.getHeight(),
                            lastTarget.getZ() + (r.nextDouble() - 0.5) * 0.8, (r.nextDouble() - 0.5) * 0.2, r.nextDouble() * 0.2, (r.nextDouble() - 0.5) * 0.2);
                if (O.b("kill-effects", "Sonido de Eliminación")) play(e.startsWith("Rayo") ? SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER : SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.2f, 0.6f);
            }
            lastTarget = null;
        }
    }

    public static void keyPressed(int key) {
        if (!O.on("key-sounds") || MinecraftClient.getInstance().currentScreen != null) return;
        String p = O.s("key-sounds", "Perfil de Teclas");
        float vol = O.n("key-sounds", "Volumen", 80) / 100f * 0.6f;
        if (p.startsWith("Clicky")) play(SoundEvents.UI_BUTTON_CLICK, 1.9f, vol);
        else if (p.startsWith("Thocky")) play(SoundEvents.BLOCK_NOTE_BLOCK_BASEDRUM, 1.5f, vol);
        else play(SoundEvents.BLOCK_NOTE_BLOCK_HAT, 1.7f, vol);
    }

    @SuppressWarnings("unchecked")
    static void play(Object s, float pitch, float vol) {
        cc.snow.cosmetics.V.sound(s, pitch, vol);
    }
}
