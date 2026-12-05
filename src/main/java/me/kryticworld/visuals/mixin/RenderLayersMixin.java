package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.GlintManager;
import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderLayers.class)
public class RenderLayersMixin {
    @Inject(method = "glint", at = @At("HEAD"), cancellable = true)
    private static void krytic$glint(CallbackInfoReturnable<RenderLayer> cir) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.CUSTOM_GLINT)) return;
        RenderLayer custom = GlintManager.getGlint();
        if (custom != null) cir.setReturnValue(custom);
    }

    @Inject(method = "glintTranslucent", at = @At("HEAD"), cancellable = true)
    private static void krytic$glintTranslucent(CallbackInfoReturnable<RenderLayer> cir) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.CUSTOM_GLINT)) return;
        RenderLayer custom = GlintManager.getGlintTranslucent();
        if (custom != null) cir.setReturnValue(custom);
    }

    @Inject(method = "entityGlint", at = @At("HEAD"), cancellable = true)
    private static void krytic$entityGlint(CallbackInfoReturnable<RenderLayer> cir) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.CUSTOM_GLINT)) return;
        RenderLayer custom = GlintManager.getEntityGlint();
        if (custom != null) cir.setReturnValue(custom);
    }

    @Inject(method = "armorEntityGlint", at = @At("HEAD"), cancellable = true)
    private static void krytic$armorGlint(CallbackInfoReturnable<RenderLayer> cir) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.CUSTOM_GLINT)) return;
        RenderLayer custom = GlintManager.getArmorEntityGlint();
        if (custom != null) cir.setReturnValue(custom);
    }
}
