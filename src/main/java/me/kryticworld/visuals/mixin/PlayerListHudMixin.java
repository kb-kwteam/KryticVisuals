package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import me.kryticworld.visuals.VisualState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerListHud.class)
public class PlayerListHudMixin {
    @Inject(method = "getPlayerName", at = @At("RETURN"), cancellable = true)
    private void krytic$streamerTabName(PlayerListEntry entry, CallbackInfoReturnable<Text> cir) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.STREAMER_MODE) || entry == null) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        String orig = cir.getReturnValue().getString();
        cir.setReturnValue(Text.literal(VisualState.maskName(orig, mc)));
    }

    @Inject(method = "renderLatencyIcon", at = @At("HEAD"), cancellable = true)
    private void krytic$renderNumericPing(DrawContext context, int width, int x, int y, PlayerListEntry entry, CallbackInfo ci) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.TAB_PING) || entry == null) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.textRenderer == null) return;
        int ping = Math.max(0, entry.getLatency());
        String txt = ping + "ms";
        int col = !VisualConfig.tabPingColorCoded ? 0xFFF8FAFC : (ping < 80 ? 0xFF22C55E : (ping < 150 ? 0xFFF59E0B : 0xFFEF4444));
        int tw = mc.textRenderer.getWidth(txt);
        context.drawTextWithShadow(mc.textRenderer, txt, x + width - tw - 1, y, col);
        ci.cancel();
    }
}
