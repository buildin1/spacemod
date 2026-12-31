package dev.stellarindustries.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.stellarindustries.relic.Relics;
import dev.stellarindustries.world.Places;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** A fall from ten blocks on the Moon hurts as little as one from two blocks on Earth. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Unique
    private static final int DEATH_SCENE = 100;

    @ModifyVariable(method = "calculateFallPower", at = @At("HEAD"), argsOnly = true)
    private double stellar_industries$fall(double distance) {
        return distance * Places.gravity(((LivingEntity) (Object) this).level().dimension());
    }

    @ModifyReturnValue(method = "onClimbable", at = @At("RETURN"))
    private boolean stellar_industries$metal(boolean can) {
        return can || Relics.climbs((LivingEntity) (Object) this);
    }

    /** A person who has died stays to be seen until the scene is over, instead of one second. Everything else happens as ever. */
    @ModifyExpressionValue(method = "tickDeath", at = @At(value = "CONSTANT", args = "intValue=20"))
    private int stellar_industries$stay(int ticks) {
        return (Object) this instanceof Player ? DEATH_SCENE : ticks;
    }
}
