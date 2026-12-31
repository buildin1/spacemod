package dev.stellarindustries.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.stellarindustries.core.flight.FlightPhase;
import dev.stellarindustries.flight.RocketEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Nobody steps out of a rocket in the middle of a flight. */
@Mixin(Player.class)
public abstract class PlayerMixin {
    @ModifyReturnValue(method = "wantsToStopRiding", at = @At("RETURN"))
    private boolean stellar_industries$stayIn(boolean wants) {
        return wants && !(((Player) (Object) this).getVehicle() instanceof RocketEntity rocket && (rocket.flying() || rocket.phase() == FlightPhase.IGNITION));
    }
}
