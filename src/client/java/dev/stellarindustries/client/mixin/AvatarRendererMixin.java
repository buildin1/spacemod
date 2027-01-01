package dev.stellarindustries.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.stellarindustries.client.anim.Body;
import dev.stellarindustries.client.fall.FallBody;
import dev.stellarindustries.client.life.Suits;
import dev.stellarindustries.client.render.Hoist;
import dev.stellarindustries.relic.Relics;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
    private void stellar_industries$extract(Avatar who, AvatarRenderState state, float partial, CallbackInfo ci) {
        if (who instanceof Player player) {
            Body.extract(player, state, partial);
            Suits.extract(player, state, partial);
            Hoist.extract(player, state);
            FallBody.extract(player, state, partial);
            if (Relics.hangs(player) && !state.isUpsideDown) { // its boots hold on to the ceiling, so that is where its feet are
                state.isUpsideDown = true;
                state.xRot *= -1;
                state.yRot *= -1;
            }
        }
    }

    @Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V", at = @At("TAIL"))
    private void stellar_industries$turn(AvatarRenderState state, PoseStack stack, float bodyRot, float scale, CallbackInfo ci) {
        FallBody.turnWhole(state, stack, bodyRot);
        Body.turnWhole(state, stack);
    }

    @Inject(method = "submitHand", at = @At("TAIL"))
    private void stellar_industries$sleeve(PoseStack stack, SubmitNodeCollector out, int light, Identifier skin, ModelPart arm, boolean sleeve, CallbackInfo ci) {
        Suits.hand(stack, out, light, arm, arm == ((AvatarRenderer<?>) (Object) this).getModel().rightArm);
    }
}
