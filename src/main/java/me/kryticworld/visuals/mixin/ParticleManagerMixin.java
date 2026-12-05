package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ParticleManager.class)
public class ParticleManagerMixin {
    @Inject(
            method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void krytic$limitParticles(ParticleEffect parameters, double x, double y, double z,
                                       double velocityX, double velocityY, double velocityZ,
                                       CallbackInfoReturnable<Particle> cir) {
        if (parameters == null) return;
        var type = parameters.getType();
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.PARTICLE_LIMITER)) {
            boolean exp = VisualConfig.particleLimiterExplosions
                    && (type == ParticleTypes.EXPLOSION || type == ParticleTypes.EXPLOSION_EMITTER);
            boolean smoke = type == ParticleTypes.LARGE_SMOKE || type == ParticleTypes.CAMPFIRE_COSY_SMOKE
                    || type == ParticleTypes.CAMPFIRE_SIGNAL_SMOKE || type == ParticleTypes.SMOKE;
            if (exp || smoke) {
                cir.setReturnValue(null);
                return;
            }
        }
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.FPS_BOOST)) {
            if (type == ParticleTypes.RAIN || type == ParticleTypes.ASH || type == ParticleTypes.WHITE_ASH || type == ParticleTypes.MYCELIUM) {
                if (VisualConfig.fpsBoostModePreset == 1 || (Math.random() < 0.65)) {
                    cir.setReturnValue(null);
                }
            }
        }
    }
}
