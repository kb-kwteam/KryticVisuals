package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ChatHud.class)
public abstract class ChatHudMixin {
    @Shadow @Final private List<ChatHudLine> messages;
    @Shadow protected abstract void refresh();

    @Unique private String krytic$lastRaw = null;
    @Unique private int krytic$repeatCount = 1;

    @Inject(method = "clear", at = @At("HEAD"), cancellable = true)
    private void krytic$preserveHistory(boolean clearHistory, CallbackInfo ci) {
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.CHAT_TWEAKS)
                && VisualConfig.chatPreserveHistory
                && !clearHistory) {
            ci.cancel();
        }
    }

    @Inject(
            method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void krytic$antiSpamAndMention(Text message, net.minecraft.network.message.MessageSignatureData sig,
                                           net.minecraft.client.gui.hud.MessageIndicator indicator, CallbackInfo ci) {
        if (message == null) return;
        String raw = message.getString();
        if (!me.kryticworld.visuals.VisualState.checkIncomingChatAllowed(raw)) {
            ci.cancel();
            return;
        }
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.CHAT_TABS)) {
            int tab = me.kryticworld.visuals.ExtraModulesState.getActiveChatTab();
            boolean isPlayerMsg = raw.contains("<") && raw.contains(">");
            if (tab == 1 && isPlayerMsg) {
                ci.cancel();
            } else if (tab == 2 && !isPlayerMsg) {
                ci.cancel();
            }
        }
    }

    @ModifyVariable(
            method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",
            at = @At("HEAD"),
            argsOnly = true
    )
    private Text krytic$compactDuplicate(Text message) {
        Text out = message;
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.STREAMER_MODE)) {
            var mc = net.minecraft.client.MinecraftClient.getInstance();
            if (mc != null && mc.player != null) {
                String self = mc.player.getName().getString();
                String s = out.getString();
                if (!self.isEmpty() && s.contains(self)) {
                    String alias = me.kryticworld.visuals.VisualState.maskName(self, mc);
                    out = Text.literal(s.replace(self, alias));
                }
            }
        }
        String checkRaw = out.getString();
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.CHAT_HEADS) && checkRaw.contains("<")) {
            String sym = switch (VisualConfig.chatHeadsStylePreset) {
                case 1 -> "● ";
                case 2 -> "★ ";
                default -> "▪ ";
            };
            int rgb;
            if (VisualConfig.chatHeadsColorMode == 1) {
                rgb = VisualConfig.getAccentColor() & 0x00FFFFFF;
            } else if (VisualConfig.chatHeadsColorMode == 2) {
                rgb = 0x38BDF8;
            } else {
                int sIdx = checkRaw.indexOf('<');
                int eIdx = checkRaw.indexOf('>', sIdx);
                String sender = (eIdx > sIdx + 1) ? checkRaw.substring(sIdx + 1, eIdx) : checkRaw;
                rgb = java.awt.Color.HSBtoRGB((Math.abs(sender.hashCode()) % 360) / 360.0f, 0.72f, 0.96f) & 0x00FFFFFF;
            }
            out = Text.literal(sym).withColor(rgb).append(out);
        }
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.CHAT_TIMESTAMPS) && !checkRaw.isBlank()) {
            String pat = VisualConfig.chatTimestampFormat == 1 ? "HH:mm:ss" : "HH:mm";
            String ts = "[" + java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern(pat)) + "] ";
            int tsCol = VisualConfig.getExtraColorRgb(VisualConfig.chatTimestampColorIndex, 0f) & 0x00FFFFFF;
            out = Text.literal(ts).withColor(tsCol).append(out);
        }
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.CHAT_TWEAKS) || !VisualConfig.chatCompactDupes) {
            krytic$lastRaw = null;
            krytic$repeatCount = 1;
            return out;
        }
        String raw = out.getString();
        me.kryticworld.visuals.VisualState.checkAutoGg(raw);
        if (raw.isBlank()) return out;

        if (raw.equals(krytic$lastRaw) && !this.messages.isEmpty()) {
            krytic$repeatCount++;
            this.messages.remove(0);
            this.refresh();
            return out.copy().append(Text.literal(" [x" + krytic$repeatCount + "]").formatted(Formatting.GRAY));
        }

        krytic$lastRaw = raw;
        krytic$repeatCount = 1;
        return out;
    }
}
