package dev.stellarindustries.registry;

import dev.stellarindustries.StellarIndustries;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.ExtraCodecs;

/** What our things can remember. */
public final class SIComponents {
    /** Oxygen in a bottle, in thousandths of a bucket. One lasts a second. */
    public static final DataComponentType<Integer> OXYGEN = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, StellarIndustries.id("oxygen"),
            DataComponentType.<Integer>builder().persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    private SIComponents() {
    }

    public static void init() {
    }
}
