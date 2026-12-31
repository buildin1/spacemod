package dev.stellarindustries.machine;

import dev.stellarindustries.StellarIndustries;
import net.fabricmc.fabric.api.lookup.v1.block.BlockApiLookup;
import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

/**
 * Something that gives, takes or keeps electric power. Other mods offer it for their blocks through {@link #SIDED}, and our wires
 * then connect to them.
 */
public interface Power {
    BlockApiLookup<Power, @Nullable Direction> SIDED = BlockApiLookup.get(StellarIndustries.id("power"), Power.class, Direction.class);

    long stored();

    long capacity();

    /** @return how much was taken in, or with {@code simulate} how much would be */
    long insert(long most, boolean simulate);

    /** @return how much was given out, or with {@code simulate} how much would be */
    long extract(long most, boolean simulate);

    boolean takes();

    boolean gives();

    /** A plain store with a limit for every tick. */
    final class Cell implements Power {
        private final long capacity, in, out;
        private final Runnable changed;
        private long stored;

        public Cell(long capacity, long in, long out, Runnable changed) {
            this.capacity = capacity;
            this.in = in;
            this.out = out;
            this.changed = changed;
        }

        @Override
        public long stored() {
            return stored;
        }

        @Override
        public long capacity() {
            return capacity;
        }

        public void set(long amount) {
            stored = Math.clamp(amount, 0, capacity);
        }

        @Override
        public long insert(long most, boolean simulate) {
            long n = Math.max(0, Math.min(Math.min(most, in), capacity - stored));
            if (!simulate && n > 0) {
                stored += n;
                changed.run();
            }
            return n;
        }

        @Override
        public long extract(long most, boolean simulate) {
            long n = Math.max(0, Math.min(Math.min(most, out), stored));
            if (!simulate && n > 0) {
                stored -= n;
                changed.run();
            }
            return n;
        }

        /** For the machine itself, without the limits of the plug. */
        public boolean use(long amount) {
            if (stored < amount) {
                return false;
            }
            stored -= amount;
            return true;
        }

        public void make(long amount) {
            stored = Math.min(capacity, stored + amount);
        }

        @Override
        public boolean takes() {
            return in > 0;
        }

        @Override
        public boolean gives() {
            return out > 0;
        }
    }
}
