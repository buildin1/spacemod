package dev.stellarindustries.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.stellarindustries.client.render.Hoist;
import dev.stellarindustries.flight.RocketItem;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
    /** A rocket is held up by both arms, so neither hand has one. */
    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void stellar_industries$lifted(ArmedEntityRenderState state, ItemStackRenderState item, ItemStack stack, HumanoidArm arm, PoseStack pose, SubmitNodeCollector out, int light, CallbackInfo ci) {
        if (stack.getItem() instanceof RocketItem && Hoist.lifted(state)) {
            ci.cancel();
        }
    }
}
