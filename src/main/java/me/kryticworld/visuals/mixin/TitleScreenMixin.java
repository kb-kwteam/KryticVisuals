package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.KryticTitleScreen;
import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public class TitleScreenMixin {
    @Inject(method = "init", at = @At("HEAD"), cancellable = true)
    private void krytic$replaceTitleScreen(CallbackInfo ci) {
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.CUSTOM_MENU)) {
            MinecraftClient.getInstance().setScreen(new KryticTitleScreen());
            ci.cancel();
        }
    }
}
