package dev.stellarindustries.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.stellarindustries.core.flight.FlightPhase;
import dev.stellarindustries.fall.Falls;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.station.Drift;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nobody steps out of a rocket in the middle of a flight. */
@Mixin(Player.class)
public abstract class PlayerMixin {
    /** Where nothing falls one drifts on until something is in the way. */
    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void stellar_industries$drift(Vec3 input, CallbackInfo ci) {
        if (Falls.travel((Player) (Object) this, input) || Drift.travel((Player) (Object) this, input)) {
            ci.cancel();
        }
    }

    @ModifyReturnValue(method = "wantsToStopRiding", at = @At("RETURN"))
    private boolean stellar_industries$stayIn(boolean wants) {
        return wants && !(((Player) (Object) this).getVehicle() instanceof RocketEntity rocket && (rocket.flying() || rocket.phase() == FlightPhase.IGNITION));
    }
}
