package dev.stellarindustries.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.stellarindustries.relic.Relics;
import dev.stellarindustries.world.Places;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Everything falls as slowly as its world pulls. */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @Shadow
    public abstract Level level();

    @ModifyReturnValue(method = "getGravity", at = @At("RETURN"))
    private double stellar_industries$gravity(double gravity) {
        if ((Object) this instanceof LivingEntity e && Relics.hangs(e)) {
            return -0.03;
        }
        return gravity * Places.gravity(level().dimension());
    }
}
