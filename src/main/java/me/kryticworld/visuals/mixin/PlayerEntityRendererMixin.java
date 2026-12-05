package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityRenderer.class)
public class PlayerEntityRendererMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V",
            at = @At("TAIL"))
    private void krytic$nametagsPro(PlayerLikeEntity entity, PlayerEntityRenderState state, float tickDelta, CallbackInfo ci) {
        if (!(entity instanceof AbstractClientPlayerEntity player) || state.displayName == null) return;
        MinecraftClient client = MinecraftClient.getInstance();

        if (VisualConfig.isEnabled(VisualConfig.ModuleId.STREAMER_MODE)) {
            state.displayName = Text.literal(me.kryticworld.visuals.VisualState.maskName(player.getName().getString(), client)).formatted(Formatting.GRAY);
        }

        if (VisualConfig.isEnabled(VisualConfig.ModuleId.TIER_TEAM_TAG)) {
            if (!VisualConfig.tierTagSelfOnly || (client.player != null && player == client.player)) {
                int tagRgb = VisualConfig.getExtraColorRgb(VisualConfig.tierTagColorIndex, 0f) & 0x00FFFFFF;
                state.displayName = Text.literal(VisualConfig.getTierTagText()).withColor(tagRgb).append(state.displayName);
            }
        }

        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.NAMETAGS)) return;

        int ping = 0;
        if (client.getNetworkHandler() != null) {
            PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(player.getUuid());
            if (entry != null) ping = entry.getLatency();
        }
        int hp = Math.round(player.getHealth() + player.getAbsorptionAmount());
        if (VisualConfig.nametagsShowPing || VisualConfig.nametagsShowHp) {
            var mutable = state.displayName.copy();
            if (VisualConfig.nametagsShowPing) {
                mutable.append(Text.literal(" [" + ping + "ms]").formatted(Formatting.GRAY));
            }
            if (VisualConfig.nametagsShowHp) {
                mutable.append(Text.literal(" " + hp + "HP").formatted(Formatting.GREEN));
            }
            state.displayName = mutable;
        }
    }
}
