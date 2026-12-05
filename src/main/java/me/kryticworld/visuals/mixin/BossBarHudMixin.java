package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.HudRenderer;
import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.BossBarHud;
import net.minecraft.client.gui.hud.ClientBossBar;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.UUID;

@Mixin(BossBarHud.class)
public class BossBarHudMixin {
    @Shadow @Final private MinecraftClient client;
    @Shadow @Final Map<UUID, ClientBossBar> bossBars;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void krytic$customBossbar(DrawContext context, CallbackInfo ci) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.BOSSBAR)) return;
        HudRenderer.renderCustomBossbar(context, this.client, this.bossBars);
        ci.cancel();
    }
}
