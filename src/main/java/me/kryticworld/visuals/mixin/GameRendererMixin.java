package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import me.kryticworld.visuals.VisualState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Shadow @Final private MinecraftClient client;

    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
    private void krytic$noHurtCam(MatrixStack matrices, float tickProgress, CallbackInfo ci) {
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.NO_HURT_CAM)) {
            ci.cancel();
        }
    }

    @Inject(method = "bobView", at = @At("TAIL"))
    private void krytic$cameraOverhaulRoll(MatrixStack matrices, float tickProgress, CallbackInfo ci) {
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.CAMERA_OVERHAUL)) {
            matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees(VisualState.getCameraRollDeg()));
        }
        float shake = me.kryticworld.visuals.ExtraModulesState.getCameraShakeStrength();
        if (shake > 0.001f) {
            long t = System.currentTimeMillis();
            matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees((float) Math.sin(t * 0.09) * shake * 2.4f));
            matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotationDegrees((float) Math.cos(t * 0.11) * shake * 1.6f));
        }
    }

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void krytic$zoomFov(Camera camera, float tickProgress, boolean changingFov, CallbackInfoReturnable<Float> cir) {
        float base = cir.getReturnValue();
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.CUSTOM_FOV)) {
            base = Math.max(30.0f, Math.min(130.0f, base + VisualConfig.getCustomFovDelta()));
        }
        float factor = VisualState.getZoomFovFactor(this.client);
        if (factor < 0.999f) {
            cir.setReturnValue(Math.max(5.0f, base * factor));
        } else if (VisualConfig.isEnabled(VisualConfig.ModuleId.CUSTOM_FOV)) {
            cir.setReturnValue(base);
        }
    }
}
