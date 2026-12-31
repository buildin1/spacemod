package dev.stellarindustries.client.mixin;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.stellarindustries.client.flight.ClientFlight;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Both hands are on the controls. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void stellar_industries$noHand(CameraRenderState camera, PlayerRenderState player, GpuTextureView depth, CallbackInfo ci) {
        if (ClientFlight.get() != null) {
            ci.cancel();
        }
    }
}
