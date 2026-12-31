package dev.stellarindustries.creature;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;
import java.util.function.BooleanSupplier;

/** Does nothing, and keeps everything of less weight from being done. */
final class Frozen extends Goal {
    private final Mob mob;
    private final BooleanSupplier when;

    Frozen(Mob mob, BooleanSupplier when) {
        this.mob = mob;
        this.when = when;
        setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return when.getAsBoolean();
    }

    @Override
    public void start() {
        mob.getNavigation().stop();
    }
}
