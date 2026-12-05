package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(WorldRenderer.class)
public class WorldRendererMixin {
    @ModifyVariable(method = "drawBlockOutline", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int krytic$blockOutlineColor(int original) {
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.BLOCK_OVERLAY)) {
            return VisualConfig.getBlockOverlayArgb();
        }
        return original;
    }

    @ModifyVariable(method = "drawBlockOutline", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float krytic$blockOutlineWidth(float original) {
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.BLOCK_OVERLAY)) {
            return VisualConfig.getBlockOverlayWidth();
        }
        return original;
    }
}
