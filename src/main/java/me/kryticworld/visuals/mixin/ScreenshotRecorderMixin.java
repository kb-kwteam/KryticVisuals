package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import me.kryticworld.visuals.VisualState;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;
import java.util.function.Consumer;

@Mixin(ScreenshotRecorder.class)
public class ScreenshotRecorderMixin {
    @Inject(
            method = "saveScreenshot(Ljava/io/File;Ljava/lang/String;Lnet/minecraft/client/gl/Framebuffer;ILjava/util/function/Consumer;)V",
            at = @At("HEAD")
    )
    private static void krytic$screenshotToast(File gameDirectory, String fileName, Framebuffer framebuffer,
                                               int downscaleFactor, Consumer<Text> messageReceiver, CallbackInfo ci) {
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.SCREENSHOT_PREVIEW)) {
            VisualState.showToast("Скриншот сохранён!");
        }
        VisualState.copyLatestScreenshotAsync(gameDirectory);
    }
}
