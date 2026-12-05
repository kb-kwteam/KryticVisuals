package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public class HeldItemRendererMixin {
    @Inject(
            method = "renderFirstPersonItem",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;push()V", shift = At.Shift.AFTER)
    )
    private void krytic$customViewModelAndTilt(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand,
                                               float swingProgress, ItemStack item, float equipProgress,
                                               MatrixStack matrices, OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        if (item.isOf(Items.FILLED_MAP)) return;

        if (VisualConfig.isEnabled(VisualConfig.ModuleId.ITEM_SWAY)) {
            matrices.translate(me.kryticworld.visuals.VisualState.getItemSwayX(), me.kryticworld.visuals.VisualState.getItemSwayY(), 0.0f);
        }

        if (VisualConfig.isEnabled(VisualConfig.ModuleId.VIEWMODEL)) {
            float sign = (hand == Hand.MAIN_HAND) ? 1.0f : -1.0f;
            matrices.translate(
                    VisualConfig.handOffsetX * 0.05f * sign,
                    VisualConfig.handOffsetY * 0.05f,
                    VisualConfig.handOffsetZ * 0.05f
            );
            float sc = VisualConfig.getHandScale();
            if (sc != 1.0f) matrices.scale(sc, sc, sc);
        }

        if (VisualConfig.isEnabled(VisualConfig.ModuleId.LOW_SHIELD) && item.isOf(Items.SHIELD)) {
            float yOff = VisualConfig.lowShieldOffsetPreset == 0 ? -0.10f : (VisualConfig.lowShieldOffsetPreset == 2 ? -0.28f : -0.18f);
            float sc = VisualConfig.lowShieldOffsetPreset == 2 ? 0.68f : 0.78f;
            matrices.translate(0.0f, yOff, 0.0f);
            matrices.scale(sc, sc, sc);
        }

        if (VisualConfig.isEnabled(VisualConfig.ModuleId.SWING_ANIM) && hand == Hand.MAIN_HAND) {
            if (VisualConfig.swingTiltX != 0) matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(VisualConfig.swingTiltX * 10.0f));
            if (VisualConfig.swingTiltY != 0) matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(VisualConfig.swingTiltY * 10.0f));
            if (VisualConfig.swingTiltZ != 0) matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(VisualConfig.swingTiltZ * 10.0f));
        }
    }

    @Inject(method = "applySwingOffset", at = @At("HEAD"), cancellable = true)
    private void krytic$customSwing(MatrixStack matrices, Arm arm, float swingProgress, CallbackInfo ci) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.SWING_ANIM) || VisualConfig.swingStyle == 0) return;

        int dir = (arm == Arm.RIGHT) ? 1 : -1;
        float f = MathHelper.sin(swingProgress * swingProgress * (float) Math.PI);
        float g = MathHelper.sin(MathHelper.sqrt(swingProgress) * (float) Math.PI);

        switch (VisualConfig.swingStyle) {
            case 1 -> { // 1.7 fast punchy slash
                matrices.translate(0.0f, -0.05f * g, -0.06f * g);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(dir * (38.0f + f * -18.0f)));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(dir * g * -24.0f));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(g * -75.0f));
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(dir * -42.0f));
            }
            case 2 -> { // Smooth arc
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(dir * (32.0f + f * -10.0f)));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(dir * g * -14.0f));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(g * -52.0f));
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(dir * -32.0f));
            }
            case 3 -> { // Vertical chop
                matrices.translate(0.0f, -0.09f * g, 0.0f);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(dir * 20.0f));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(g * -95.0f));
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(dir * -20.0f));
            }
            case 4 -> { // Наклон (Горизонтальный удар!)
                matrices.translate(dir * -0.10f * g, -0.04f * g, -0.05f * g);
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(dir * 62.0f));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-38.0f - g * 46.0f));
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(dir * (18.0f + f * -26.0f)));
            }
            case 5 -> { // Круговая (Spin 360)
                matrices.translate(0.0f, -0.04f * g, -0.06f * g);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(swingProgress * -360.0f));
            }
            case 6 -> { // Блок-хит (Block-Hit)
                matrices.translate(dir * -0.14f * g, -0.06f * g, -0.04f * g);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(dir * 45.0f));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-62.0f * g));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(dir * 32.0f));
            }
        }
        ci.cancel();
    }
}
