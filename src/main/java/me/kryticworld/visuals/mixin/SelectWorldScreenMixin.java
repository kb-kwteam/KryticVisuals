package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.KryticTitleScreen;
import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public class SelectWorldScreenMixin {
    @Shadow public int width;
    @Shadow public int height;

    @Inject(method = "renderBackground(Lnet/minecraft/client/gui/DrawContext;IIF)V", at = @At("HEAD"), cancellable = true)
    private void krytic$gta6WorldBg(DrawContext context, int mouseX, int mouseY, float deltaTicks, CallbackInfo ci) {
        if ((Object) this instanceof SelectWorldScreen && VisualConfig.isEnabled(VisualConfig.ModuleId.CUSTOM_MENU)) {
            KryticTitleScreen.drawGta6Background(context, this.width, this.height);
            ci.cancel();
        }
    }
}
