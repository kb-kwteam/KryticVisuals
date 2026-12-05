package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.AtmosphericFogModifier;
import net.minecraft.client.render.fog.FogData;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AtmosphericFogModifier.class)
public class AtmosphericFogModifierMixin {
    @Inject(method = "applyStartEndModifier", at = @At("TAIL"))
    private void krytic$scaleFogDistance(FogData data, Camera camera, ClientWorld world,
                                         float viewDistance, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.ATMOSPHERE) || VisualConfig.fogDistancePreset == 1) return;
        float mult = VisualConfig.getFogDistanceMultiplier();
        data.environmentalStart *= mult;
        data.environmentalEnd *= mult;
        data.renderDistanceStart *= mult;
        data.renderDistanceEnd *= mult;
    }
}
