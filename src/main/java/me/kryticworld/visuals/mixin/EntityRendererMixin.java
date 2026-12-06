package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public class EntityRendererMixin<T extends Entity> {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void krytic$entityCulling(T entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
        if (entity == null) return;
        double dx = entity.getX() - x;
        double dy = entity.getY() - y;
        double dz = entity.getZ() - z;
        double distSq = dx * dx + dy * dy + dz * dz;

        if (VisualConfig.isEnabled(VisualConfig.ModuleId.FPS_BOOST) && VisualConfig.fpsBoostHideFrames
                && (entity instanceof ItemFrameEntity || entity instanceof ArmorStandEntity || entity instanceof net.minecraft.entity.ExperienceOrbEntity)) {
            double fpsLimit = VisualConfig.fpsBoostModePreset == 1 ? 100.0 : 256.0; // 10 or 16 blocks
            if (distSq > fpsLimit) {
                cir.setReturnValue(false);
                return;
            }
        }
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.ASYNC_CULLING)
                && !(entity instanceof net.minecraft.entity.player.PlayerEntity)) {
            double cullDistSq = switch (VisualConfig.getExtraInt("async_cull_dist", 1)) {
                case 0 -> 576.0;
                case 2 -> 2304.0;
                default -> 1296.0;
            };
            if (distSq > cullDistSq || (distSq > 256.0 && frustum != null && !frustum.isVisible(entity.getBoundingBox()))) {
                cir.setReturnValue(false);
                return;
            }
        }
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.ENTITY_CULLING)) return;
        if (entity instanceof ItemFrameEntity || entity instanceof ArmorStandEntity || entity instanceof ItemEntity) {
            double maxSq = VisualConfig.entityCullingDistPreset == 0 ? 400.0 : (VisualConfig.entityCullingDistPreset == 2 ? 1600.0 : 784.0);
            if (distSq > maxSq) {
                cir.setReturnValue(false);
            }
        }
    }
}
