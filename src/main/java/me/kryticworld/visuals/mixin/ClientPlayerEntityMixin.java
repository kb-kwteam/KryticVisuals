package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientPlayerEntity.class)
public class ClientPlayerEntityMixin {
    @Inject(method = "dropSelectedItem", at = @At("HEAD"), cancellable = true)
    private void krytic$dropConfirm(boolean entireStack, CallbackInfoReturnable<Boolean> cir) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.player != null
                && me.kryticworld.visuals.ExtraModulesState.isSlotLocked(mc.player.getInventory().getSelectedSlot())) {
            cir.setReturnValue(false);
            return;
        }
        if (!VisualState.allowDropSelectedItem(mc)) {
            cir.setReturnValue(false);
        }
    }
}
