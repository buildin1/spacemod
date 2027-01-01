package dev.stellarindustries.test;

import dev.stellarindustries.StellarIndustries;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.Map;
import java.util.TreeMap;

import java.util.Set;

/** An ordinary world, as a player would make it: is there enough in the ground to get going? */
public final class WildTests implements FabricClientGameTest {
    private static final int SIDE = 18;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (Set.of("flight", "base", "sky", "items", "orbit").contains(String.valueOf(System.getenv("STELLAR_TESTS")))) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> s.setSeed("stellar")).create()) {
            Map<String, Integer> found = new TreeMap<>();
            for (int i = 0; i < SIDE * SIDE; i++) {
                int n = i;
                world.getServer().runOnServer(server -> {
                    LevelChunk c = server.overworld().getChunk(n % SIDE - SIDE / 2, n / SIDE - SIDE / 2);
                    for (LevelChunkSection s : c.getSections()) {
                        if (!s.hasOnlyAir()) {
                            s.getStates().count((state, count) -> {
                                Block b = state.getBlock();
                                Identifier id = BuiltInRegistries.BLOCK.getKey(b);
                                if (id.getNamespace().equals(StellarIndustries.ID) || id.getPath().equals("iron_ore")) {
                                    found.merge(id.getPath().replace("deepslate_", ""), count, Integer::sum);
                                }
                            });
                        }
                    }
                });
            }
            StellarIndustries.LOGGER.info("MACHINE ground of {} chunks: {}", SIDE * SIDE, found);
            for (String ore : new String[]{"bauxite_ore", "cassiterite_ore", "galena_ore"}) {
                if (found.getOrDefault(ore, 0) < SIDE * SIDE * 8) {
                    throw new AssertionError("too little " + ore + ": " + found);
                }
            }
            if (!found.containsKey("crude_oil") || !found.containsKey("silica_sand")) {
                throw new AssertionError("no oil or no silica: " + found);
            }
            context.waitTicks(20);
            context.takeScreenshot("wild");
        }
    }
}
