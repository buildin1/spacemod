package dev.stellarindustries.machine;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleVariantStorage;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import java.util.function.Predicate;

/** One tank of a machine. A tank for what goes in does not give it back to pipes, and one for what comes out takes nothing from them. */
public final class Tank extends SingleVariantStorage<FluidVariant> {
    /** Droplets in a thousandth of a bucket. */
    public static final long MB = FluidConstants.BUCKET / 1000;

    public enum Way {
        IN, OUT, BOTH
    }

    /** What a machine wants for a tank. */
    public record Spec(Way way, int buckets, Predicate<Fluid> takes) {
        public static Spec in(int buckets, Predicate<Fluid> takes) {
            return new Spec(Way.IN, buckets, takes);
        }

        public static Spec out(int buckets) {
            return new Spec(Way.OUT, buckets, f -> true);
        }
    }

    private final Spec spec;
    private final Runnable changed;

    Tank(Spec spec, Runnable changed) {
        this.spec = spec;
        this.changed = changed;
    }

    public Spec spec() {
        return spec;
    }

    public Fluid fluid() {
        return amount == 0 ? Fluids.EMPTY : variant.getFluid();
    }

    /** In thousandths of a bucket. */
    public int level() {
        return (int) (amount / MB);
    }

    public int size() {
        return spec.buckets * 1000;
    }

    /** For the machine itself: no rules but the size and that fluids do not mix. */
    public boolean fits(Fluid fluid, int mb) {
        return (amount == 0 || variant.isOf(fluid)) && amount + mb * MB <= getCapacity(variant);
    }

    public void put(Fluid fluid, int mb) {
        variant = FluidVariant.of(fluid);
        amount = Math.min(getCapacity(variant), amount + mb * MB);
        changed.run();
    }

    public void take(int mb) {
        amount = Math.max(0, amount - mb * MB);
        if (amount == 0) {
            variant = FluidVariant.blank();
        }
        changed.run();
    }

    @Override
    protected FluidVariant getBlankVariant() {
        return FluidVariant.blank();
    }

    @Override
    protected long getCapacity(FluidVariant variant) {
        return spec.buckets * FluidConstants.BUCKET;
    }

    @Override
    protected boolean canInsert(FluidVariant variant) {
        return spec.takes.test(variant.getFluid());
    }

    @Override
    protected void onFinalCommit() {
        changed.run();
    }
}
