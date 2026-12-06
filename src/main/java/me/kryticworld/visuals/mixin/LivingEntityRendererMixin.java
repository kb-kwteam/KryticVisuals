package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import me.kryticworld.visuals.VisualConfig.ModuleId;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Kinetic mob & player walk tilt + subtle squash/stretch physics.
 */
@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin<S extends LivingEntityRenderState> {
    @Inject(method = "setupTransforms", at = @At("TAIL"))
    private void krytic$mobPhysicsTransforms(S state, MatrixStack matrices, float animationProgress, float bodyYaw, CallbackInfo ci) {
        if (state == null || !VisualConfig.isEnabled(ModuleId.MOB_PHYSICS)) return;
        float mult = 3.0f + VisualConfig.getExtraInt("mob_phys_power", 1) * 2.2f;
        float tilt = MathHelper.sin(state.limbSwingAnimationProgress * 0.6662f) * Math.min(1.2f, state.limbSwingAmplitude) * mult;
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(tilt));
    }
}
