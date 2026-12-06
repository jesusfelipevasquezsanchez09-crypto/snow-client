package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.mods.O;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.particle.ParticleEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.ThreadLocalRandom;

@Mixin(ParticleManager.class)
public abstract class ParticleManagerMixin {
    private static final java.util.Set<String> SMOKE = java.util.Set.of("minecraft:smoke", "minecraft:large_smoke", "minecraft:campfire_cosy_smoke", "minecraft:campfire_signal_smoke", "minecraft:white_smoke");
    private static final java.util.Set<String> RAIN = java.util.Set.of("minecraft:rain", "minecraft:dripping_water", "minecraft:falling_water");
    private static final java.util.Set<String> FIRE = java.util.Set.of("minecraft:flame", "minecraft:small_flame", "minecraft:soul_fire_flame", "minecraft:lava");

    @Inject(method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;", at = @At("HEAD"), cancellable = true)
    private void snow$type(ParticleEffect p, double x, double y, double z, double vx, double vy, double vz, CallbackInfoReturnable<Particle> cir) {
        if (!O.on("particle-control")) return;
        String t = String.valueOf(net.minecraft.registry.Registries.PARTICLE_TYPE.getId(p.getType()));
        boolean smoke = SMOKE.contains(t), rain = RAIN.contains(t), fire = FIRE.contains(t);
        if ((smoke && O.b("particle-control", "Ocultar Humo")) || (rain && O.b("particle-control", "Ocultar Lluvia")) || (fire && O.b("particle-control", "Ocultar Fuego")))
            cir.setReturnValue(null);
    }

    @Inject(method = "addParticle(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"), cancellable = true)
    private void snow$amount(Particle particle, CallbackInfo ci) {
        if (!O.on("particle-control")) return;
        int keep = O.n("particle-control", "Cantidad (%)", 50);
        if (keep < 100 && ThreadLocalRandom.current().nextInt(100) >= keep) ci.cancel();
    }
}
