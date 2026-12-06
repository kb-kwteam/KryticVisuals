package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.random.Random;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntityRenderer.class)
public class ItemEntityRendererMixin {
    private static final Random KRYTIC_RANDOM = Random.create();

    @Inject(
            method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void krytic$itemPhysics(ItemEntityRenderState state, MatrixStack matrices,
                                    OrderedRenderCommandQueue queue, CameraRenderState cameraState, CallbackInfo ci) {
        if (state.itemRenderState.isEmpty()) return;
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.ITEM_PHYSICS)) {
            matrices.push();
            matrices.translate(0.0f, 0.04f, 0.0f);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90.0f));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((state.uniqueOffset * 57.29578f) % 360.0f));
            KRYTIC_RANDOM.setSeed(187L);
            ItemEntityRenderer.render(matrices, queue, state.light, state, KRYTIC_RANDOM);
            matrices.pop();
            ci.cancel();
            return;
        }
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.OLD_ANIMATIONS_17)) {
            matrices.push();
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(state.age * 3.2f));
            KRYTIC_RANDOM.setSeed(187L);
            ItemEntityRenderer.render(matrices, queue, state.light, state, KRYTIC_RANDOM);
            matrices.pop();
            ci.cancel();
        }
    }
}
