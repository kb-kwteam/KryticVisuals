package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.render.SkyRendering;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(SkyRendering.class)
public class SkyRenderingMixin {
    @ModifyVariable(method = "renderTopSky(I)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int krytic$customSkyColor(int original) {
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.CUSTOM_SKY)) {
            return (0xFF << 24) | (VisualConfig.getCustomSkyRgb() & 0x00FFFFFF);
        }
        return original;
    }
}
