package dev.stellarindustries.client;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.client.render.RigFile;
import dev.stellarindustries.client.render.RocketRenderer;
import dev.stellarindustries.client.ui.FlightHud;
import dev.stellarindustries.client.ui.RouteMap;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.network.FlightPayloads;
import dev.stellarindustries.registry.SIEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderers;

public final class StellarIndustriesClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, SIEntities.ROCKET, RocketRenderer::new);
        LevelRenderEvents.COLLECT_SUBMITS.register(RocketRenderer::submitOwn);
        HudElementRegistry.addLast(StellarIndustries.id("flight"), new FlightHud());
        KeyMappingHelper.registerKeyMapping(RouteMap.KEY);
        RocketEntity.clientClock = ClientFlight::clockOf;
        ClientPlayNetworking.registerGlobalReceiver(FlightPayloads.State.TYPE, (state, context) -> ClientFlight.receive(state));
        ClientTickEvents.START_CLIENT_TICK.register(game -> {
            RouteMap.tick();
            ClientFlight.tick(game);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((listener, game) -> {
            ClientFlight.forget();
            RigFile.forgetAll();
        });
    }
}
