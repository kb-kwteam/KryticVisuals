package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class EntityMixin {
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
    private void krytic$freelookLook(double cursorDeltaX, double cursorDeltaY, CallbackInfo ci) {
        if ((Object) this instanceof ClientPlayerEntity) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (VisualState.isFreelookActive(client)) {
                VisualState.updateFreelook(cursorDeltaX, cursorDeltaY);
                ci.cancel();
            }
        }
    }
}
