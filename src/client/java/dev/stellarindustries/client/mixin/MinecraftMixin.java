package dev.stellarindustries.client.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.stellarindustries.client.flight.ClientFlight;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    /** The game silences everything when the world changes. During a flight nobody should notice that it does. */
    @WrapWithCondition(method = "updateLevelInEngines(Lnet/minecraft/client/multiplayer/ClientLevel;Z)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundManager;stop()V"))
    private boolean stellar_industries$keepSounds(SoundManager sounds) {
        return ClientFlight.flying() == null;
    }
}
