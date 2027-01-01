package dev.stellarindustries.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.stellarindustries.client.fall.FallBody;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    /** The heat of falling through the air shows on the skin. */
    @ModifyReturnValue(method = "getModelTint", at = @At("RETURN"))
    private int stellar_industries$hot(int tint, LivingEntityRenderState state) {
        return FallBody.tint(state, tint);
    }
}
