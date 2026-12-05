package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(World.class)
public class WorldWeatherMixin {
    @Inject(method = "getRainGradient", at = @At("HEAD"), cancellable = true)
    private void krytic$customRain(float delta, CallbackInfoReturnable<Float> cir) {
        if (!((Object) this instanceof ClientWorld)) return;
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.ATMOSPHERE) || VisualConfig.atmosphereWeatherMode == 0) return;
        cir.setReturnValue(VisualConfig.atmosphereWeatherMode == 2 ? 1.0f : 0.0f);
    }

    @Inject(method = "getThunderGradient", at = @At("HEAD"), cancellable = true)
    private void krytic$customThunder(float delta, CallbackInfoReturnable<Float> cir) {
        if (!((Object) this instanceof ClientWorld)) return;
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.ATMOSPHERE) || VisualConfig.atmosphereWeatherMode == 0) return;
        cir.setReturnValue(0.0f);
    }
}
