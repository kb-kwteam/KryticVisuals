package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import me.kryticworld.visuals.VisualState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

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

    @Inject(method = "interactBlock", at = @At("RETURN"))
    private void krytic$onInteractBlock(ClientPlayerEntity player, Hand hand, BlockHitResult hitResult,
                                        CallbackInfoReturnable<ActionResult> cir) {
        if (player == null || hitResult == null) return;
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.SIGN_COPY)
                && hand == Hand.MAIN_HAND
                && player.isSneaking()
                && client.world != null
                && client.world.getBlockEntity(hitResult.getBlockPos()) instanceof net.minecraft.block.entity.SignBlockEntity sign) {
            VisualState.copySignText(sign, hitResult.getBlockPos(), client);
        }
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.BLOCK_PLACE_ANIM)
                && cir.getReturnValue() != null
                && cir.getReturnValue().isAccepted()
                && player.getStackInHand(hand).getItem() instanceof BlockItem) {
            VisualState.onBlockPlaced(hitResult.getBlockPos().offset(hitResult.getSide()));
        }
    }
}
