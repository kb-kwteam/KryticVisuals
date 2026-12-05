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
        if (message != null && !me.kryticworld.visuals.VisualState.checkIncomingChatAllowed(message.getString())) {
            ci.cancel();
        }
    }

    @ModifyVariable(
            method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",
            at = @At("HEAD"),
            argsOnly = true
    )
    private Text krytic$compactDuplicate(Text message) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.CHAT_TWEAKS) || !VisualConfig.chatCompactDupes) {
            krytic$lastRaw = null;
            krytic$repeatCount = 1;
            return message;
        }
        String raw = message.getString();
        me.kryticworld.visuals.VisualState.checkAutoGg(raw);
        if (raw.isBlank()) return message;

        if (raw.equals(krytic$lastRaw) && !this.messages.isEmpty()) {
            krytic$repeatCount++;
            this.messages.remove(0);
            this.refresh();
            return message.copy().append(Text.literal(" [x" + krytic$repeatCount + "]").formatted(Formatting.GRAY));
        }

        krytic$lastRaw = raw;
        krytic$repeatCount = 1;
        return message;
    }
}
