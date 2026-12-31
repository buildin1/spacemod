package dev.stellarindustries.test;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.stellarindustries.StellarIndustries;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

public final class ClientTests implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        StellarIndustries.LOGGER.info("BACKEND " + context.computeOnClient(c -> RenderSystem.getDevice().getDeviceInfo().toString()));
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getClientLevel().waitForChunksRender();
            context.takeScreenshot("world");
        }
    }
}
