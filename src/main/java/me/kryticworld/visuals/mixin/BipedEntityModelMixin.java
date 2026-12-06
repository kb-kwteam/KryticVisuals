package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import me.kryticworld.visuals.VisualConfig.ModuleId;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Built-in PunchMoves / Fresh-Moves style 3rd-person player animations & 3rd-person item action poses.
 */
@Mixin(BipedEntityModel.class)
public abstract class BipedEntityModelMixin<T extends BipedEntityRenderState> {
    @Shadow @Final public ModelPart head;
    @Shadow @Final public ModelPart body;
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightLeg;
    @Shadow @Final public ModelPart leftLeg;

    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/BipedEntityRenderState;)V", at = @At("TAIL"))
    private void krytic$punchPlayerAnimations(T state, CallbackInfo ci) {
        if (state == null) return;

        if (VisualConfig.isEnabled(ModuleId.PLAYER_ANIMATIONS)) {
            int style = VisualConfig.getExtraInt("player_anim_style", 0);
            float walk = state.limbSwingAnimationProgress;
            float amp = Math.min(1.35f, state.limbSwingAmplitude);
            float idle = state.age * 0.075f;

            // Dynamic forward lean while running/sprinting + counter-head stabilization
            float lean = amp * (style == 1 ? 0.20f : (style == 2 ? 0.16f : 0.13f));
            if (!state.isSwimming && !state.isGliding && !state.hasVehicle) {
                this.body.pitch += lean;
                this.head.pitch -= lean * 0.55f;
            }

            // Punch-style rhythmic torso roll & subtle head bob
            float swayAmp = amp * (style == 2 ? 0.085f : 0.055f);
            this.body.roll += MathHelper.sin(walk * 0.6662f) * swayAmp;
            this.head.roll += MathHelper.cos(walk * 0.6662f) * (swayAmp * 0.7f);

            // Natural idle breathing & relaxed arm posture
            float breath = MathHelper.sin(idle) * 0.028f;
            if (!state.isUsingItem && state.handSwingProgress <= 0.01f) {
                float armBoost = style == 2 ? 1.28f : 1.14f;
                this.rightArm.pitch *= armBoost;
                this.leftArm.pitch *= armBoost;
                this.rightArm.roll += 0.055f + breath;
                this.leftArm.roll -= 0.055f + breath;
                this.rightArm.yaw -= MathHelper.sin(walk * 0.6662f) * amp * 0.09f;
                this.leftArm.yaw -= MathHelper.sin(walk * 0.6662f) * amp * 0.09f;
            }

            // Expressive leg stride & sneak stance
            float legBoost = style == 1 ? 1.16f : 1.08f;
            this.rightLeg.pitch *= legBoost;
            this.leftLeg.pitch *= legBoost;
            if (state.isInSneakingPose) {
                this.body.pitch += 0.08f;
                this.rightArm.pitch -= 0.14f;
                this.leftArm.pitch -= 0.14f;
            }
        }

        if (VisualConfig.isEnabled(ModuleId.THIRD_PERSON_ACTIONS) && state.isUsingItem) {
            boolean mainRight = state.preferredArm == Arm.RIGHT;
            boolean usingRight = (state.activeHand == Hand.MAIN_HAND) == mainRight;
            ModelPart useArm = usingRight ? this.rightArm : this.leftArm;
            ModelPart offArm = usingRight ? this.leftArm : this.rightArm;
            float sign = usingRight ? 1.0f : -1.0f;

            // Smoothly bring active hand slightly inward and brace offhand
            useArm.yaw -= 0.14f * sign;
            useArm.pitch -= 0.12f;
            offArm.pitch = MathHelper.lerp(0.35f, offArm.pitch, -0.35f);
            offArm.yaw = MathHelper.lerp(0.35f, offArm.yaw, 0.25f * sign);
        }
    }
}
