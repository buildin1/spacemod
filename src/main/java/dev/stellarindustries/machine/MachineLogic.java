package dev.stellarindustries.machine;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/** What a machine does in a tick. It keeps nothing itself, since one stands for all machines of its kind. */
@FunctionalInterface
public interface MachineLogic {
    /** How a machine is doing. Everything it shows and every sound it makes follows from this. */
    enum State {
        /** Nothing to do. */
        IDLE,
        RUNNING,
        /** It would like to, but there is no power. */
        NO_POWER,
        /** What it made has nowhere to go. */
        FULL,
        /** Something is wrong that a person has to put right. The note says what. */
        TROUBLE
    }

    State tick(MachineEntity m, ServerLevel level);

    /** Whether a thing belongs in a slot for things to work on. */
    default boolean wants(MachineEntity m, ItemStack stack) {
        return true;
    }

    /** The machine is taken away. */
    default void gone(MachineEntity m, ServerLevel level) {
    }
}
