package dev.stellarindustries.world;

import dev.stellarindustries.StellarIndustries;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.GenerationStep;

/** What the ground of the usual world holds for us. */
public final class EarthGround {
    private EarthGround() {
    }

    public static void init() {
        for (String ore : new String[]{"bauxite_ore", "cassiterite_ore", "galena_ore"}) {
            add(ore, GenerationStep.Decoration.UNDERGROUND_ORES);
        }
        add("silica_sand", GenerationStep.Decoration.UNDERGROUND_ORES);
        add("oil_lake", GenerationStep.Decoration.LAKES);
    }

    private static void add(String name, GenerationStep.Decoration step) {
        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), step, ResourceKey.create(Registries.PLACED_FEATURE, StellarIndustries.id(name)));
    }
}
