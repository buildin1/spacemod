package dev.stellarindustries.client.mixin;

import dev.stellarindustries.client.anim.DeathScene;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The usual screen waits behind the scene. Its buttons cannot be pressed before one sees them. */
@Mixin(DeathScreen.class)
public abstract class DeathScreenMixin extends Screen {
    @Shadow
    private int delayTicker;

    protected DeathScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void stellar_industries$scene(GuiGraphicsExtractor g, CallbackInfo ci) {
        DeathScene.draw(g);
        if (DeathScene.playing()) {
            ci.cancel();
        }
    }

    @Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
    private void stellar_industries$noBackground(GuiGraphicsExtractor g, CallbackInfo ci) {
        if (DeathScene.playing()) {
            ci.cancel();
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void stellar_industries$click(MouseButtonEvent event, boolean twice, CallbackInfoReturnable<Boolean> cir) {
        if (DeathScene.skip()) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void stellar_industries$wait(CallbackInfo ci) {
        if (DeathScene.playing()) {
            delayTicker = 10; // they wake up half a second after the scene
            ci.cancel();
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return DeathScene.skip() || super.keyPressed(event);
    }
}
