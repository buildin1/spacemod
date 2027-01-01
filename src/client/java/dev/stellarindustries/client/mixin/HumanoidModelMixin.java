package dev.stellarindustries.client.mixin;

import dev.stellarindustries.client.anim.Body;
import dev.stellarindustries.client.render.Hoist;
import dev.stellarindustries.core.anim.RigPose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Also reaches armour, which has a model of its own but the same state. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void stellar_industries$pose(HumanoidRenderState state, CallbackInfo ci) {
        RigPose pose = state.getData(Body.POSE);
        if (pose != null) {
            Body.pose(pose, (HumanoidModel<?>) (Object) this);
        }
        Hoist.pose(state, (HumanoidModel<?>) (Object) this);
    }
}
