package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.render.entity.TntEntityRenderer;
import net.minecraft.client.render.entity.state.TntEntityRenderState;
import net.minecraft.entity.TntEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TntEntityRenderer.class)
public class TntEntityRendererMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/TntEntity;Lnet/minecraft/client/render/entity/state/TntEntityRenderState;F)V", at = @At("TAIL"))
    private void krytic$tntTimer(TntEntity entity, TntEntityRenderState state, float tickProgress, CallbackInfo ci) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.TNT_TIMER)) return;
        float sec = Math.max(0.0f, state.fuse / 20.0f);
        Formatting color = sec > 2.0f ? Formatting.GREEN : (sec > 1.0f ? Formatting.YELLOW : Formatting.RED);
        if (VisualConfig.tntTimerBar) {
            int filled = Math.max(0, Math.min(6, Math.round((sec / 4.0f) * 6)));
            String bar = " [" + "|".repeat(filled) + ".".repeat(6 - filled) + "]";
            state.displayName = Text.literal(String.format("%.1fs", sec)).formatted(color, Formatting.BOLD)
                    .append(Text.literal(bar).formatted(Formatting.GRAY));
        } else {
            state.displayName = Text.literal(String.format("%.1fs", sec)).formatted(color, Formatting.BOLD);
        }
    }
}
