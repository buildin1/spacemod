package dev.stellarindustries.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.stellarindustries.client.anim.Body;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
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
        }
    }

    @Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V", at = @At("TAIL"))
    private void stellar_industries$turn(AvatarRenderState state, PoseStack stack, float bodyRot, float scale, CallbackInfo ci) {
        Body.turnWhole(state, stack);
    }
}
