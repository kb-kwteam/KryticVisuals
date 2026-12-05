package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientWorld.Properties.class)
public class ClientWorldPropertiesMixin {
    @Inject(method = "getTimeOfDay", at = @At("HEAD"), cancellable = true)
    private void krytic$customTimeOfDay(CallbackInfoReturnable<Long> cir) {
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.ATMOSPHERE) && VisualConfig.atmosphereTimeMode > 0) {
            cir.setReturnValue(VisualConfig.getCustomTimeTicks());
        }
    }
}
