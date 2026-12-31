package dev.stellarindustries.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.stellarindustries.world.Places;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** No air, no weather. */
@Mixin(Level.class)
public abstract class LevelMixin {
    @ModifyReturnValue(method = "canHaveWeather", at = @At("RETURN"))
    private boolean stellar_industries$weather(boolean can) {
        var here = ((Level) (Object) this).dimension();
        return can && !here.equals(Places.MOON) && !here.equals(Places.SPACE);
    }
}
