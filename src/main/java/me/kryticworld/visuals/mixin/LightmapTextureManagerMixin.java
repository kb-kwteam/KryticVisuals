package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LightmapTextureManager.class)
public class LightmapTextureManagerMixin {
    @Redirect(
            method = "update",
            at = @At(value = "INVOKE", target = "Ljava/lang/Double;floatValue()F", ordinal = 1)
    )
    private float krytic$fullbrightGamma(Double instance) {
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.FULLBRIGHT)) {
            return 14.0f;
        }
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.GAMMA_NIGHT)) {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (!VisualConfig.gammaNightCavesOnly || (mc != null && mc.player != null && mc.player.getBlockY() < 56)) {
                return switch (VisualConfig.gammaNightLevelPreset) {
                    case 0 -> 3.0f;
                    case 2 -> 10.0f;
                    case 3 -> 14.0f;
                    default -> 6.0f;
                };
            }
        }
        return instance.floatValue();
    }
}
