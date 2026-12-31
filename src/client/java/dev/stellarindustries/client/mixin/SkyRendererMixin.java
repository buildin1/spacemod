package dev.stellarindustries.client.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import dev.stellarindustries.client.render.SpaceSky;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderer.class)
public abstract class SkyRendererMixin {
    @Inject(method = "prepare", at = @At("HEAD"))
    private void stellar_industries$prepare(SkyRenderState state, CallbackInfo ci) {
        SpaceSky.prepare(state);
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void stellar_industries$instead(SkyRenderState state, RenderPass pass, Vector4f fogColor, CallbackInfo ci) {
        if (SpaceSky.covers()) {
            SpaceSky.draw(pass);
            ci.cancel();
        }
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void stellar_industries$over(SkyRenderState state, RenderPass pass, Vector4f fogColor, CallbackInfo ci) {
        SpaceSky.draw(pass);
    }
}
