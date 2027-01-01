package dev.stellarindustries.registry;

import dev.stellarindustries.StellarIndustries;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

/** Sounds of our own, all made by tools/art/sounds.py. */
public final class SISounds {
    public static final SoundEvent BREATH = sound("breath"), WARNING = sound("warning"), HISS = sound("hiss");
    /** The layers of the rocket. They have no end, and two of different length make one that never repeats. */
    public static final SoundEvent[] RUMBLE = {sound("rocket.rumble_a"), sound("rocket.rumble_b")}, ROAR = {sound("rocket.roar_a"), sound("rocket.roar_b")},
            CRACKLE = {sound("rocket.crackle_a"), sound("rocket.crackle_b")}, WIND = {sound("rocket.wind_a"), sound("rocket.wind_b")},
            JET = {sound("rocket.jet_a")}, RATTLE = {sound("rocket.rattle_a")}, CABIN = {sound("rocket.cabin_a")};
    public static final SoundEvent VALVES = sound("rocket.valves"), LIGHT = sound("rocket.light"), PUFF = sound("rocket.puff"), PUFF_HULL = sound("rocket.puff_hull"),
            LEG = sound("rocket.leg"), THUD = sound("rocket.thud"), TICK = sound("rocket.tick"), CREAK = sound("rocket.creak");

    /** A parachute that fills with one blow, and its cloth in the wind. */
    public static final SoundEvent CANOPY = sound("fall.canopy"), CLOTH = sound("fall.cloth");

    private SISounds() {
    }

    public static void init() {
    }

    private static SoundEvent sound(String name) {
        return Registry.register(BuiltInRegistries.SOUND_EVENT, StellarIndustries.id(name), SoundEvent.createVariableRangeEvent(StellarIndustries.id(name)));
    }
}
