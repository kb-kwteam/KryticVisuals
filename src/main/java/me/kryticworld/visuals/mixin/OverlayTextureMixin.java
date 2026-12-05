package me.kryticworld.visuals.mixin;

import com.mojang.blaze3d.textures.GpuTextureView;
import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(OverlayTexture.class)
public class OverlayTextureMixin {
    @Shadow @Final private NativeImageBackedTexture texture;
    @Unique private int krytic$lastAppliedColor = Integer.MIN_VALUE;

    @Inject(method = "getTextureView", at = @At("HEAD"))
    private void krytic$updateHitColor(CallbackInfoReturnable<GpuTextureView> cir) {
        int desired = VisualConfig.isEnabled(VisualConfig.ModuleId.HIT_COLOR)
                ? ((0xB2 << 24) | VisualConfig.getHitColorRgb())
                : -1291911168; // vanilla 0xB2FF0000
        if (desired == krytic$lastAppliedColor) return;
        krytic$lastAppliedColor = desired;

        NativeImage img = this.texture.getImage();
        if (img == null) return;
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 16; x++) {
                img.setColorArgb(x, y, desired);
            }
        }
        this.texture.upload();
    }
}
