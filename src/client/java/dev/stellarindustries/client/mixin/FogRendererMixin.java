package dev.stellarindustries.client.mixin;

import dev.stellarindustries.client.render.SpaceSky;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void stellar_industries$fog(Camera camera, int chunks, DeltaTracker delta, float darken, ClientLevel level, boolean boss, CallbackInfoReturnable<FogData> cir) {
        SpaceSky.fog(cir.getReturnValue(), level, camera.position(), chunks);
    }
}
