package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class LivingEntityMixin {
    @Inject(method = "getHandSwingDuration", at = @At("RETURN"), cancellable = true)
    private void krytic$swingSpeed(CallbackInfoReturnable<Integer> cir) {
        if (!((Object) this instanceof ClientPlayerEntity)) return;
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.SWING_ANIM)) return;
        int dur = Math.max(2, Math.round(cir.getReturnValue() * VisualConfig.getSwingDurationMultiplier()));
        cir.setReturnValue(dur);
    }
}
