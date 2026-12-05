package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.HudRenderer;
import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.Entity;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public class InGameHudMixin {
    @Shadow @Final private MinecraftClient client;

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void krytic$customCrosshair(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.CROSSHAIR)) return;
        HudRenderer.renderCustomCrosshair(context, this.client);
        ci.cancel();
    }

    @Inject(
            method = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/scoreboard/ScoreboardObjective;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void krytic$customScoreboard(DrawContext context, ScoreboardObjective objective, CallbackInfo ci) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.SCOREBOARD)) return;
        HudRenderer.renderCustomScoreboard(context, this.client, objective);
        ci.cancel();
    }

    @Inject(method = "renderVignetteOverlay", at = @At("HEAD"), cancellable = true)
    private void krytic$noVignette(DrawContext context, Entity entity, CallbackInfo ci) {
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.NO_RENDER) && VisualConfig.noRenderVignette) ci.cancel();
    }

    @Inject(method = "renderPortalOverlay", at = @At("HEAD"), cancellable = true)
    private void krytic$noPortal(DrawContext context, float nauseaStrength, CallbackInfo ci) {
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.NO_RENDER) && VisualConfig.noRenderPortal) ci.cancel();
    }

    @Inject(method = "renderNauseaOverlay", at = @At("HEAD"), cancellable = true)
    private void krytic$noNausea(DrawContext context, float nauseaStrength, CallbackInfo ci) {
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.NO_RENDER) && VisualConfig.noRenderNausea) ci.cancel();
    }

    @Inject(method = "renderOverlay", at = @At("HEAD"), cancellable = true)
    private void krytic$noPumpkinOverlay(DrawContext context, Identifier texture, float opacity, CallbackInfo ci) {
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.NO_RENDER) && VisualConfig.noRenderPumpkin
                && texture != null && texture.getPath().contains("pumpkinblur")) {
            ci.cancel();
        }
    }

    @Inject(method = "renderHotbar", at = @At("TAIL"))
    private void krytic$smoothHotbarIndicator(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.HOTBAR_ANIMATOR) || this.client.player == null) return;
        HudRenderer.renderAnimatedHotbarHighlight(context, this.client);
    }
}
