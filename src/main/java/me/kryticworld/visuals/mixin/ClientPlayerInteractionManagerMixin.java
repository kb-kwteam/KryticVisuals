package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import me.kryticworld.visuals.VisualState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayerInteractionManager.class)
public class ClientPlayerInteractionManagerMixin {
    @Shadow @Final private MinecraftClient client;

    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void krytic$onAttackEntity(PlayerEntity player, Entity target, CallbackInfo ci) {
        VisualState.setLastTarget(target);
        VisualState.recordComboHit(target);
        VisualState.recordSessionHit(target);
        VisualState.recordHitFeedback(player, target);

        if (VisualConfig.isEnabled(VisualConfig.ModuleId.HIT_SOUND) && target instanceof net.minecraft.entity.LivingEntity) {
            net.minecraft.sound.SoundEvent snd = switch (VisualConfig.hitSoundPreset) {
                case 1 -> net.minecraft.sound.SoundEvents.BLOCK_NOTE_BLOCK_BELL.value();
                case 2 -> net.minecraft.sound.SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;
                default -> net.minecraft.sound.SoundEvents.UI_BUTTON_CLICK.value();
            };
            player.playSound(snd, 0.7f, 1.35f);
        }

        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.PARTICLES) || client.world == null) return;
        ParticleEffect particle = switch (VisualConfig.particleTypePreset) {
            case 1 -> ParticleTypes.ENCHANTED_HIT;
            case 2 -> ParticleTypes.HEART;
            case 3 -> ParticleTypes.FLAME;
            default -> ParticleTypes.CRIT;
        };
        int count = VisualConfig.getParticleCount();
        for (int i = 0; i < count; i++) {
            double px = target.getX() + (Math.random() - 0.5) * target.getWidth() * 1.4;
            double py = target.getY() + Math.random() * target.getHeight();
            double pz = target.getZ() + (Math.random() - 0.5) * target.getWidth() * 1.4;
            double vx = (Math.random() - 0.5) * 0.25;
            double vy = Math.random() * 0.25;
            double vz = (Math.random() - 0.5) * 0.25;
            client.world.addParticleClient(particle, px, py, pz, vx, vy, vz);
        }
    }
}
