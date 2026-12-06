package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import me.kryticworld.visuals.VisualState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Redirect(
            method = "update",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Camera;setRotation(FF)V")
    )
    private void krytic$freelookRotation(Camera instance, float yaw, float pitch) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (VisualState.isFreelookActive(client)) {
            this.setRotation(VisualState.getFreelookYaw(), VisualState.getFreelookPitch());
        } else {
            this.setRotation(yaw, pitch);
        }
    }

    @Inject(method = "clipToSpace", at = @At("HEAD"), cancellable = true)
    private void krytic$cameraNoClip(float desiredCameraDistance, CallbackInfoReturnable<Float> cir) {
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.CAMERA_NOCLIP)) {
            float mult = VisualConfig.cameraNoClipDistPreset == 0 ? 1.0f : (VisualConfig.cameraNoClipDistPreset == 2 ? 1.65f : 1.25f);
            cir.setReturnValue(desiredCameraDistance * mult);
        } else if (VisualConfig.isEnabled(VisualConfig.ModuleId.CAMERA_PRESETS)) {
            int p = VisualConfig.getExtraInt("cam_preset_mode", 0);
            float mult = p == 1 ? 1.45f : (p == 2 ? 2.05f : 1.15f);
            cir.setReturnValue(desiredCameraDistance * mult);
        }
    }
}
