package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.world.ClientWorld;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FogRenderer.class)
public class FogRendererMixin {
    @Inject(
            method = "applyFog(Lnet/minecraft/client/render/Camera;ILnet/minecraft/client/render/RenderTickCounter;FLnet/minecraft/client/world/ClientWorld;)Lorg/joml/Vector4f;",
            at = @At("RETURN"),
            cancellable = true
    )
    private void krytic$customFogColor(Camera camera, int viewDistance, RenderTickCounter tickCounter,
                                       float skyDarkness, ClientWorld world, CallbackInfoReturnable<Vector4f> cir) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.ATMOSPHERE)) return;
        int rgb = VisualConfig.getFogColorRgb();
        if (rgb < 0) return;

        Vector4f orig = cir.getReturnValue();
        float r = ((rgb >> 16) & 0xFF) / 255.0f;
        float g = ((rgb >> 8) & 0xFF) / 255.0f;
        float b = (rgb & 0xFF) / 255.0f;
        cir.setReturnValue(new Vector4f(r, g, b, orig.w));
    }
}
