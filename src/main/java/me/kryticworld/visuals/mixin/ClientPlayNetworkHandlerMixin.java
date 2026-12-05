package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.EntityStatuses;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public class ClientPlayNetworkHandlerMixin {
    @Inject(method = "onWorldTimeUpdate", at = @At("HEAD"))
    private void krytic$trackServerTps(WorldTimeUpdateS2CPacket packet, CallbackInfo ci) {
        VisualState.onWorldTimePacket(packet.time());
    }

    @Inject(method = "onEntityStatus", at = @At("HEAD"))
    private void krytic$trackTotemPop(EntityStatusS2CPacket packet, CallbackInfo ci) {
        if (packet.getStatus() == EntityStatuses.USE_TOTEM_OF_UNDYING) {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc != null && mc.world != null) {
                VisualState.onEntityTotemPop(packet.getEntity(mc.world));
            }
        }
    }
}
