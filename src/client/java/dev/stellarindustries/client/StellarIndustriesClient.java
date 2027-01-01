package dev.stellarindustries.client;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.air.Airlock;
import dev.stellarindustries.client.anim.Body;
import dev.stellarindustries.client.anim.ClipFile;
import dev.stellarindustries.client.anim.DeathScene;
import dev.stellarindustries.client.anim.FirstStep;
import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.client.flight.ShipMotion;
import dev.stellarindustries.relic.RelicMenu;
import dev.stellarindustries.client.life.RelicScreen;
import dev.stellarindustries.client.journal.JournalHud;
import dev.stellarindustries.client.journal.JournalScreen;
import dev.stellarindustries.client.life.LifeHud;
import dev.stellarindustries.client.life.Quiet;
import dev.stellarindustries.client.life.Lamp;
import dev.stellarindustries.client.life.Suits;
import dev.stellarindustries.client.machine.MachineMotion;
import dev.stellarindustries.client.machine.MachineRenderer;
import dev.stellarindustries.client.machine.MachineScreen;
import dev.stellarindustries.client.render.AirlockRenderer;
import dev.stellarindustries.client.render.CarrierRenderer;
import dev.stellarindustries.client.render.GroundMarks;
import dev.stellarindustries.client.render.HeldRig;
import dev.stellarindustries.client.render.Hoist;
import dev.stellarindustries.client.render.Motes;
import dev.stellarindustries.client.render.PadGhost;
import dev.stellarindustries.client.render.RigFile;
import dev.stellarindustries.client.render.RocketRenderer;
import dev.stellarindustries.client.render.SpaceSky;
import dev.stellarindustries.client.ui.FlightHud;
import dev.stellarindustries.client.ui.RouteMap;
import dev.stellarindustries.flight.CarrierEntity;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.machine.MachineEntity;
import dev.stellarindustries.network.FlightPayloads;
import dev.stellarindustries.registry.SIEntities;
import dev.stellarindustries.registry.SIMachines;
import dev.stellarindustries.world.GroundChart;
import dev.stellarindustries.client.fall.FallBody;
import dev.stellarindustries.client.fall.FallHud;
import dev.stellarindustries.client.fall.Falling;
import dev.stellarindustries.client.flight.Voyage;
import dev.stellarindustries.client.render.FallDraw;
import dev.stellarindustries.fall.Falls;
import dev.stellarindustries.world.Prints;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderingRegistry;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;

import java.util.List;

public final class StellarIndustriesClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        HeldRig.init();
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, SIEntities.ROCKET, RocketRenderer::new);
        BlockEntityRenderers.register((WritableRegistry<BlockEntityRendererProvider<?, ?>>) BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, SIMachines.ENTITY, MachineRenderer::new);
        MenuScreens.register((WritableRegistry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN, SIMachines.MENU, MachineScreen::new);
        BlockEntityRenderers.register((WritableRegistry<BlockEntityRendererProvider<?, ?>>) BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, Airlock.ENTITY, AirlockRenderer::new);
        MenuScreens.register((WritableRegistry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN, RelicMenu.TYPE, RelicScreen::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, SIEntities.CARRIER, CarrierRenderer::new);
        dev.stellarindustries.client.creature.Creatures.init();
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) {
                helper.register(new Suits.Layer(avatar));
                helper.register(new Hoist.Layer(avatar));
                helper.register(new FallBody.Ashes(avatar));
            }
        });
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            String hint = "hint." + id.getNamespace() + "." + id.getPath();
            if (id.getNamespace().equals(StellarIndustries.ID) && Language.getInstance().has(hint)) {
                lines.add(Component.translatable(hint).withStyle(ChatFormatting.DARK_AQUA));
            }
        });
        MachineEntity.clientTick = MachineMotion::tick;
        for (String liquid : List.of("crude_oil", "rocket_fuel", "liquid_oxygen")) {
            FluidRenderingRegistry.register(BuiltInRegistries.FLUID.getValue(StellarIndustries.id(liquid)), new FluidModel.Unbaked(
                    new Material(StellarIndustries.id("block/" + liquid + "_still")), new Material(StellarIndustries.id("block/" + liquid + "_flow")), null, null));
        }
        LevelRenderEvents.COLLECT_SUBMITS.register(RocketRenderer::submitOwn);
        LevelRenderEvents.COLLECT_SUBMITS.register(FallDraw::submit);
        LevelRenderEvents.COLLECT_SUBMITS.register(PadGhost::submit);
        LevelRenderEvents.COLLECT_SUBMITS.register(GroundMarks::submit);
        LevelRenderEvents.COLLECT_SUBMITS.register(Motes::submit);
        ClientPlayNetworking.registerGlobalReceiver(Prints.Fresh.TYPE, (fresh, context) -> GroundMarks.receive(fresh));
        HudElementRegistry.addFirst(StellarIndustries.id("life"), new LifeHud());
        HudElementRegistry.addLast(StellarIndustries.id("flight"), new FlightHud());
        HudElementRegistry.addLast(StellarIndustries.id("fall"), new FallHud());
        HudElementRegistry.addLast(StellarIndustries.id("first_step"), FirstStep::draw);
        for (Identifier part : List.of(VanillaHudElements.HOTBAR, VanillaHudElements.CROSSHAIR, VanillaHudElements.ARMOR_BAR, VanillaHudElements.HEALTH_BAR, VanillaHudElements.FOOD_BAR,
                VanillaHudElements.AIR_BAR, VanillaHudElements.INFO_BAR, VanillaHudElements.INFO_BAR_FOREGROUND, VanillaHudElements.EXPERIENCE_LEVEL, VanillaHudElements.HELD_ITEM_TOOLTIP)) {
            HudElementRegistry.replaceElement(part, usual -> g -> { // nothing between the eyes and space
                if (!Voyage.covers() && !DeathScene.playing() && !FirstStep.playing() && !(part.equals(VanillaHudElements.INFO_BAR) && LifeHud.guides(net.minecraft.client.Minecraft.getInstance().player))) {
                    usual.extractRenderState(g);
                }
            });
        }
        KeyMappingHelper.registerKeyMapping(RouteMap.KEY);
        KeyMappingHelper.registerKeyMapping(JournalScreen.KEY);
        HudElementRegistry.addLast(StellarIndustries.id("journal"), new JournalHud());
        RocketEntity.clientClock = ClientFlight::clockOf;
        Falls.clock = Falling::ticksOf;
        Falls.drawn = Falling::drawn;
        ClientPlayNetworking.registerGlobalReceiver(GroundChart.TYPE, (chart, context) -> SpaceSky.land(chart));
        ClientPlayNetworking.registerGlobalReceiver(FlightPayloads.State.TYPE, (state, context) -> ClientFlight.receive(state));
        ClientTickEvents.START_CLIENT_TICK.register(game -> {
            RouteMap.tick();
            PadGhost.tick(game);
            Motes.tick(game);
            Suits.tick(game);
            Lamp.tick(game);
            Quiet.tick(game);
            JournalHud.tick(game);
            ClientFlight.tick(game);
            Falling.tick(game);
            if (game.level != null && !game.isPaused()) {
                for (Entity e : game.level.entitiesForRendering()) {
                    if (e instanceof RocketEntity ship) {
                        ShipMotion.tick(ship);
                    } else if (e instanceof CarrierEntity carrier) {
                        CarrierRenderer.smoke(carrier);
                    }
                }
                ShipMotion.cleanUp();
            }
            Body.tickAll(game);
            DeathScene.tick(game);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((listener, game) -> {
            ClientFlight.forget();
            Falling.forget();
            SpaceSky.forget();
            RigFile.forgetAll();
            ClipFile.forgetAll();
            ShipMotion.forgetAll();
        });
    }
}
