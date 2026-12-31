package dev.stellarindustries.registry;

import dev.stellarindustries.StellarIndustries;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

/** Sounds of our own, all made by tools/art/sounds.py. */
public final class SISounds {
    public static final SoundEvent BREATH = sound("breath"), WARNING = sound("warning"), HISS = sound("hiss");

    private SISounds() {
    }

    public static void init() {
    }

    private static SoundEvent sound(String name) {
        return Registry.register(BuiltInRegistries.SOUND_EVENT, StellarIndustries.id(name), SoundEvent.createVariableRangeEvent(StellarIndustries.id(name)));
    }
}
