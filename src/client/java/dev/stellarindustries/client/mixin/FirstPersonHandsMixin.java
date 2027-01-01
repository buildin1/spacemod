package dev.stellarindustries.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.stellarindustries.client.render.Hoist;
import dev.stellarindustries.flight.RocketItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsMixin {
    @Shadow
    private void submitPlayerHand(PoseStack stack, SubmitNodeCollector out, int light, HumanoidArm arm, PlayerRenderState player) {
    }

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void stellar_industries$lift(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, float partial, float pitch, InteractionHand hand, float attack, ItemStack item, float down,
                                         PoseStack stack, SubmitNodeCollector out, int light, CallbackInfo ci) {
        boolean main = hand == InteractionHand.MAIN_HAND, inMain = state.mainHandItem.getItem() instanceof RocketItem, here = item.getItem() instanceof RocketItem;
        if (player.avatarRenderState == null || state.isScoping || !inMain && !(state.offHandItem.getItem() instanceof RocketItem) || Minecraft.getInstance().player == null || !Hoist.lifts(Minecraft.getInstance().player)) {
            return;
        }
        if (here && main == inMain) {
            Hoist.firstPerson(stack, out, light, pitch, down, player.avatarRenderState, right -> {
                if (!player.avatarRenderState.isInvisible) {
                    submitPlayerHand(stack, out, light, right ? HumanoidArm.RIGHT : HumanoidArm.LEFT, player);
                }
            });
        }
        if (here || item.isEmpty()) {
            ci.cancel();
        }
    }
}
