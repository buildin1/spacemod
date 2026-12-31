package dev.stellarindustries.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    /** Long enough for the scene. The usual game takes the body away after one second. */
    @ModifyExpressionValue(method = "tickDeath", at = @At(value = "CONSTANT", args = "intValue=20"))
    private int stellar_industries$stay(int ticks) {
        return 100;
    }
}
