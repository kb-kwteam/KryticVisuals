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

    @Inject(method = "setOverlayMessage", at = @At("HEAD"), cancellable = true)
    private void krytic$captureActionBar(net.minecraft.text.Text message, boolean tinted, CallbackInfo ci) {
        me.kryticworld.visuals.ExtraModulesState.setActionBar(message);
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.ACTIONBAR_HUD)
                && VisualConfig.getExtraBool("actionbar_hide_vanilla", true)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderHotbar", at = @At("TAIL"))
    private void krytic$smoothHotbarIndicator(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (this.client.player != null && VisualConfig.isEnabled(VisualConfig.ModuleId.SLOT_LOCK)) {
            int sw = context.getScaledWindowWidth();
            int sh = context.getScaledWindowHeight();
            int startX = sw / 2 - 91;
            int y = sh - 22;
            for (int s = 0; s < 9; s++) {
                if (me.kryticworld.visuals.ExtraModulesState.isSlotLocked(s)) {
                    int sx = startX + s * 20 + 2;
                    context.fill(sx, y + 2, sx + 4, y + 6, 0xFFF59E0B);
                }
            }
        }
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.HOTBAR_ANIMATOR) || this.client.player == null) return;
        HudRenderer.renderAnimatedHotbarHighlight(context, this.client);
    }
}
