package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.FogData;
import net.minecraft.client.render.fog.LavaFogModifier;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LavaFogModifier.class)
public class LavaFogModifierMixin {
    @Inject(method = "applyStartEndModifier", at = @At("TAIL"))
    private void krytic$clearLava(FogData data, Camera camera, ClientWorld world,
                                  float viewDistance, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.CLEAR_WATER) || !VisualConfig.clearLavaFog) return;
        data.environmentalStart = 4.0f;
        data.environmentalEnd = Math.max(data.environmentalEnd, 36.0f);
        data.skyEnd = data.environmentalEnd;
        data.cloudEnd = data.environmentalEnd;
    }
}
