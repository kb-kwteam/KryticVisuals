package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundSystem.class)
public class SoundSystemMixin {
    @Inject(method = "play(Lnet/minecraft/client/sound/SoundInstance;)Lnet/minecraft/client/sound/SoundSystem$PlayResult;",
            at = @At("HEAD"), cancellable = true)
    private void krytic$muffleSounds(SoundInstance sound, CallbackInfoReturnable<SoundSystem.PlayResult> cir) {
        if (sound == null || sound.getId() == null) return;
        String idStr = sound.getId().toString();
        String path = sound.getId().getPath();

        if (VisualConfig.isEnabled(VisualConfig.ModuleId.SOUND_RADAR) || VisualConfig.isEnabled(VisualConfig.ModuleId.SOUND_SUBTITLES)) {
            me.kryticworld.visuals.ExtraModulesState.recordSoundPing(
                    idStr, sound.getCategory(), sound.getX(), sound.getY(), sound.getZ(), 1.0f);
        }

        if (VisualConfig.isEnabled(VisualConfig.ModuleId.SOUND_MUFFLER)) {
            boolean mute = (VisualConfig.muffleWeather && (path.contains("weather.rain") || path.contains("thunder")))
                    || (VisualConfig.mufflePortal && path.contains("portal"))
                    || (VisualConfig.muffleMinecart && path.contains("minecart"));
            if (mute) {
                cir.setReturnValue(SoundSystem.PlayResult.NOT_STARTED);
                return;
            }
        }

        float scale = me.kryticworld.visuals.ExtraModulesState.computeSoundMixerScale(sound.getCategory(), idStr);
        float occ = me.kryticworld.visuals.ExtraModulesState.computeSoundOcclusionFactor(
                net.minecraft.client.MinecraftClient.getInstance(), sound.getX(), sound.getY(), sound.getZ());
        if (scale * occ < 0.28f) {
            cir.setReturnValue(SoundSystem.PlayResult.NOT_STARTED);
        }
    }
}
