package dev.stellarindustries.test;

import dev.stellarindustries.StellarIndustries;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.gametest.framework.GameTestHelper;

public final class ServerTests {
    @GameTest
    public void modIsLoaded(GameTestHelper h) {
        h.assertTrue(FabricLoader.getInstance().isModLoaded(StellarIndustries.ID), "the mod is not loaded");
        h.succeed();
    }
}
