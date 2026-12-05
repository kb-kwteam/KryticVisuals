package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.FogData;
import net.minecraft.client.render.fog.WaterFogModifier;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WaterFogModifier.class)
public class WaterFogModifierMixin {
    @Inject(method = "applyStartEndModifier", at = @At("TAIL"))
    private void krytic$clearWater(FogData data, Camera camera, ClientWorld world,
                                   float viewDistance, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.CLEAR_WATER)) return;
        data.environmentalStart = 24.0f;
        data.environmentalEnd = Math.max(data.environmentalEnd, 180.0f);
        data.skyEnd = data.environmentalEnd;
        data.cloudEnd = data.environmentalEnd;
    }
}
