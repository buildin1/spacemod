package dev.stellarindustries.client;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.client.anim.Body;
import dev.stellarindustries.client.anim.ClipFile;
import dev.stellarindustries.client.anim.DeathScene;
import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.client.flight.ShipMotion;
import dev.stellarindustries.client.machine.MachineMotion;
import dev.stellarindustries.client.machine.MachineRenderer;
import dev.stellarindustries.client.machine.MachineScreen;
import dev.stellarindustries.client.render.RigFile;
import dev.stellarindustries.client.render.RocketRenderer;
import dev.stellarindustries.client.ui.FlightHud;
import dev.stellarindustries.client.ui.RouteMap;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.machine.MachineEntity;
import dev.stellarindustries.network.FlightPayloads;
import dev.stellarindustries.registry.SIEntities;
import dev.stellarindustries.registry.SIMachines;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderingRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;

import java.util.List;

public final class StellarIndustriesClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, SIEntities.ROCKET, RocketRenderer::new);
        BlockEntityRenderers.register((WritableRegistry<BlockEntityRendererProvider<?, ?>>) BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, SIMachines.ENTITY, MachineRenderer::new);
        MenuScreens.register((WritableRegistry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN, SIMachines.MENU, MachineScreen::new);
        MachineEntity.clientTick = MachineMotion::tick;
        for (String liquid : List.of("crude_oil", "rocket_fuel", "liquid_oxygen")) {
            FluidRenderingRegistry.register(BuiltInRegistries.FLUID.getValue(StellarIndustries.id(liquid)), new FluidModel.Unbaked(
                    new Material(StellarIndustries.id("block/" + liquid + "_still")), new Material(StellarIndustries.id("block/" + liquid + "_flow")), null, null));
        }
        LevelRenderEvents.COLLECT_SUBMITS.register(RocketRenderer::submitOwn);
        HudElementRegistry.addLast(StellarIndustries.id("flight"), new FlightHud());
        for (Identifier part : List.of(VanillaHudElements.HOTBAR, VanillaHudElements.CROSSHAIR, VanillaHudElements.ARMOR_BAR, VanillaHudElements.HEALTH_BAR, VanillaHudElements.FOOD_BAR,
                VanillaHudElements.AIR_BAR, VanillaHudElements.INFO_BAR, VanillaHudElements.INFO_BAR_FOREGROUND, VanillaHudElements.EXPERIENCE_LEVEL, VanillaHudElements.HELD_ITEM_TOOLTIP)) {
            HudElementRegistry.replaceElement(part, usual -> g -> { // nothing between the eyes and space
                if (ClientFlight.flying() == null && !DeathScene.playing()) {
                    usual.extractRenderState(g);
                }
            });
        }
        KeyMappingHelper.registerKeyMapping(RouteMap.KEY);
        RocketEntity.clientClock = ClientFlight::clockOf;
        ClientPlayNetworking.registerGlobalReceiver(FlightPayloads.State.TYPE, (state, context) -> ClientFlight.receive(state));
        ClientTickEvents.START_CLIENT_TICK.register(game -> {
            RouteMap.tick();
            ClientFlight.tick(game);
            if (game.level != null && !game.isPaused()) {
                for (Entity e : game.level.entitiesForRendering()) {
                    if (e instanceof RocketEntity ship) {
                        ShipMotion.tick(ship);
                    }
                }
                ShipMotion.cleanUp();
            }
            Body.tickAll(game);
            DeathScene.tick(game);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((listener, game) -> {
            ClientFlight.forget();
            RigFile.forgetAll();
            ClipFile.forgetAll();
            ShipMotion.forgetAll();
        });
    }
}
