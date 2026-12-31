package dev.stellarindustries.world;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.core.flight.Body;
import dev.stellarindustries.core.world.MoonTerrain;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Which world belongs to which body. */
public final class Places {
    public static final ResourceKey<Level> SPACE = ResourceKey.create(Registries.DIMENSION, StellarIndustries.id("space"));
    public static final ResourceKey<Level> MOON = ResourceKey.create(Registries.DIMENSION, StellarIndustries.id("moon"));

    private Places() {
    }

    public static ResourceKey<Level> level(Body body) {
        return body == Body.MOON ? MOON : Level.OVERWORLD;
    }

    /** The body one stands on in this world, or null in space and in worlds that have nothing to do with us. */
    public static Body body(ResourceKey<Level> level) {
        return level.equals(MOON) ? Body.MOON : level.equals(Level.OVERWORLD) ? Body.EARTH : null;
    }

    /** Gravity as a share of the usual one. */
    public static double gravity(ResourceKey<Level> level) {
        return level.equals(MOON) ? 0.17 : level.equals(SPACE) ? 0 : 1;
    }

    /** No air at all, so nobody breathes there without help. */
    public static boolean airless(ResourceKey<Level> level) {
        return level.equals(MOON) || level.equals(SPACE);
    }

    /** The height at which the ground lies on average, for drawing it beyond the last chunk. */
    public static int groundLevel(ResourceKey<Level> level) {
        return level.equals(MOON) ? MoonTerrain.LEVEL : 63;
    }
}
