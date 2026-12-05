package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
public class MouseMixin {
    @Shadow @Final private MinecraftClient client;

    @Inject(method = "onMouseButton", at = @At("HEAD"))
    private void krytic$trackCps(long window, MouseInput input, int action, CallbackInfo ci) {
        if (window == this.client.getWindow().getHandle()
                && action == GLFW.GLFW_PRESS
                && this.client.currentScreen == null) {
            VisualState.recordClick(input.button());
        }
    }

    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    private void krytic$zoomScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (window == this.client.getWindow().getHandle() && VisualState.isZoomActive(this.client)) {
            VisualState.onZoomScroll(vertical);
            ci.cancel();
        }
    }
}
