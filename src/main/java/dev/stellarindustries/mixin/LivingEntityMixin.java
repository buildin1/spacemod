package dev.stellarindustries.mixin;

import dev.stellarindustries.world.Places;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** A fall from ten blocks on the Moon hurts as little as one from two blocks on Earth. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @ModifyVariable(method = "calculateFallPower", at = @At("HEAD"), argsOnly = true)
    private double stellar_industries$fall(double distance) {
        return distance * Places.gravity(((LivingEntity) (Object) this).level().dimension());
    }
}
