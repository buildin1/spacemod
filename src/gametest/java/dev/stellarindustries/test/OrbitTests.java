package dev.stellarindustries.test;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.core.flight.Body;
import dev.stellarindustries.core.flight.FlightPhase;
import dev.stellarindustries.core.flight.FlightScript;
import dev.stellarindustries.core.flight.Plunge;
import dev.stellarindustries.core.flight.Stop;
import dev.stellarindustries.client.fall.Falling;
import dev.stellarindustries.fall.Pads;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.life.Gear;
import dev.stellarindustries.life.Life;
import dev.stellarindustries.network.FlightPayloads;
import dev.stellarindustries.registry.SIBlocks;
import dev.stellarindustries.registry.SIEntities;
import dev.stellarindustries.registry.SIItems;
import dev.stellarindustries.station.Stations;
import dev.stellarindustries.world.LaunchPadBlock;
import dev.stellarindustries.world.MoonGenerator;
import dev.stellarindustries.world.Places;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

/** To a station around each body and down again with the ship. */
public final class OrbitTests implements FabricClientGameTest {
    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private static volatile String diedOf = "nothing";

    @Override
    public void runTest(ClientGameTestContext context) {
        if (Set.of("flight", "base", "sky", "machines", "items").contains(String.valueOf(System.getenv("STELLAR_TESTS")))) {
            return;
        }
        this.context = context;
        TestWorldSave save;
        ServerLivingEntityEvents.AFTER_DEATH.register((who, source) -> {
            if (who instanceof ServerPlayer) {
                diedOf = source.getMsgId();
            }
        });
        try (TestSingleplayerContext w = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> s.setSeed("stellar")).create()) {
            world = w;
            w.getConnection().waitForChunksRender();
            stations();
            save = w.getWorldSave();
        }
        // leaving the game on the way down, above the clouds and under the canopy
        context.waitTicks(20);
        try (TestSingleplayerContext w = save.open()) {
            world = w;
            w.getConnection().waitForChunksRender();
            push(Body.EARTH, p -> {
                dress(p);
                Gear.of(p).with(Gear.PACK, new ItemStack(SIItems.REENTRY_PACK)).on(p);
            });
            context.waitFor(c -> stage(Plunge.Stage.SPACE, 150), 400);
        }
        context.waitTicks(20);
        try (TestSingleplayerContext w = save.open()) {
            world = w;
            context.waitFor(c -> stage(Plunge.Stage.SPACE, 150), 400);
            context.waitTicks(20);
            context.takeScreenshot("fall_back_space");
            context.waitFor(c -> stage(Plunge.Stage.OPEN, 90), 1200);
        }
        context.waitTicks(20);
        try (TestSingleplayerContext w = save.open()) {
            world = w;
            context.waitFor(c -> stage(Plunge.Stage.OPEN, 90), 400);
            context.waitTicks(20);
            context.takeScreenshot("fall_back_canopy");
            context.waitFor(c -> c.player != null && Falling.own() == null, 1200);
            server((p, level) -> check(level.dimension().equals(Level.OVERWORLD) && p.isAlive() && p.getHealth() >= 19, "not well after leaving in the middle of a fall: " + p.getHealth()));
        }
    }

    private static boolean stage(Plunge.Stage stage, int from) {
        Falling f = Falling.own();
        return f != null && f.fall().stage() == stage && f.ticks(0) >= from;
    }

    private static ServerPlayer me(MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    private interface Doing {
        void with(ServerPlayer p, ServerLevel level);
    }

    private void server(Doing what) {
        world.getServer().runOnServer(s -> what.with(me(s), me(s).level()));
    }

    // ---- with the ship ------------------------------------------------------------------------------------------

    private void stations() {
        server((p, level) -> {
            p.setGameMode(GameType.SURVIVAL);
            dress(p);
            p.getInventory().setItem(0, new ItemStack(SIItems.STATION_KIT));
            p.getInventory().setItem(1, new ItemStack(SIItems.STATION_KIT));
            ship(p, level, p.blockPosition().offset(6, 0, 6));
        });
        context.waitTicks(30);
        hop(Stop.EARTH_STATION, 0, "up_");
        server((p, level) -> {
            check(level.dimension().equals(Places.SPACE) && p.getInventory().countItem(SIItems.STATION_KIT) == 1, "the kit was not used");
            check(Stations.of(level.getServer()).dock(p.getUUID(), Body.EARTH) != null, "nobody has founded a station");
        });
        out();
        look("station_deck", 180, 12);
        server((p, level) -> p.teleportTo(p.getX() + 14, p.getY() + 9, p.getZ() + 15));
        context.waitTicks(10);
        look("station_whole", 140, 24);
        look("station_below", 140, 88);
        server((p, level) -> {
            RocketEntity ship = level.getEntitiesOfClass(RocketEntity.class, p.getBoundingBox().inflate(60)).getFirst();
            check(Math.abs(ship.getY() - 64 - LaunchPadBlock.THICKNESS) < 0.01, "the ship does not stand on the deck: " + ship.position());
            p.teleportTo(ship.getX() + 4, ship.getY(), ship.getZ());
        });
        context.waitTicks(10);
        hop(Stop.EARTH, 0, "down_");
        server((p, level) -> check(level.dimension().equals(Level.OVERWORLD) && p.getHealth() >= 19, "not home from the station: " + p.getHealth()));
        out();
        look("station_home", 135, 5);

        // the same around the Moon, twice as fast
        server((p, level) -> {
            ServerLevel moon = level.getServer().getLevel(Places.MOON);
            int[] flat = ((MoonGenerator) moon.getChunkSource().getGenerator()).terrain().landingSite(0, 0);
            moon.getChunk(flat[0] >> 4, flat[1] >> 4);
            int y = moon.getHeight(Heightmap.Types.MOTION_BLOCKING, flat[0], flat[1]);
            p.teleport(new TeleportTransition(moon, new Vec3(flat[0] + 0.5, y, flat[1] + 0.5), Vec3.ZERO, 0, 0, TeleportTransition.DO_NOTHING));
            p.setHealth(20); // it may have been a long way down from the pad
        });
        context.waitFor(c -> c.level != null && c.level.dimension().equals(Places.MOON), 400);
        world.getConnection().waitForChunksRender();
        server((p, level) -> ship(p, level, p.blockPosition().offset(6, 0, 6)));
        context.waitTicks(20);
        hop(Stop.MOON_STATION, 2, "moon_up_");
        out();
        server((p, level) -> p.teleportTo(p.getX() + 14, p.getY() + 9, p.getZ() + 15));
        context.waitTicks(10);
        look("moon_station_whole", 140, 24);
        server((p, level) -> {
            RocketEntity ship = level.getEntitiesOfClass(RocketEntity.class, p.getBoundingBox().inflate(60)).getFirst();
            p.teleportTo(ship.getX() + 4, ship.getY(), ship.getZ());
        });
        context.waitTicks(10);
        hop(Stop.MOON, 2, "moon_down_");
        server((p, level) -> check(level.dimension().equals(Places.MOON) && p.getHealth() >= 19, "not back on the Moon: " + p.getHealth()));
        out();
        falls();
    }

    // ---- without it ---------------------------------------------------------------------------------------------

    /** Off both stations, in every way in which that can end. */
    private void falls() {
        fall(Body.EARTH, "chute", p -> {
            dress(p);
            Gear.of(p).with(Gear.PACK, new ItemStack(SIItems.REENTRY_PACK)).on(p);
        });
        server((p, level) -> {
            check(level.dimension().equals(Level.OVERWORLD) && p.isAlive() && p.getHealth() >= 19, "the parachute did not help: " + p.getHealth());
            check(Gear.of(p).pack().isEmpty() && Gear.of(p).closed(), "the pack is still there");
            BlockPos pad = Pads.of(p, Body.EARTH);
            check(pad != null && Math.hypot(p.getX() - pad.getX(), p.getZ() - pad.getZ()) < 120, "far from home: " + p.position() + ", home is " + pad);
        });
        context.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
        fall(Body.EARTH, "meteor", p -> {
            dress(p);
            Gear.of(p).with(Gear.SHELL, new ItemStack(SIItems.LAVA_SHELL)).on(p);
        });
        died("orbital_fall", Level.OVERWORLD);
        fall(Body.EARTH, "ash", p -> {
            p.getInventory().clearContent();
            p.getInventory().setItem(3, new ItemStack(Items.DIAMOND, 7));
        });
        died("reentry", Places.SPACE);
        server((p, level) -> {
            ServerLevel home = level.getServer().overworld();
            int found = 0;
            for (var e : home.getAllEntities()) {
                found += e instanceof ItemEntity i && i.getItem().is(Items.DIAMOND) ? i.getItem().getCount() : 0;
            }
            check(found == 7, "of seven diamonds there are " + found + " left");
        });
        fall(Body.MOON, "jets", OrbitTests::dress);
        server((p, level) -> check(level.dimension().equals(Places.MOON) && p.isAlive() && p.getHealth() >= 19, "the jets did not help: " + p.getHealth()));
        fall(Body.MOON, "stone", p -> Gear.NONE.on(p));
        died("moon_fall", Places.MOON);
    }

    /** Drops them beside the station and watches until they lie or stand on the ground, or are no more. */
    private void fall(Body body, String name, Consumer<ServerPlayer> wear) {
        push(body, wear);
        Set<String> seen = new HashSet<>();
        int[] space = {60, 150, 215, 262, 300, 340, 372, 392, 412, 430, 470, 505}, drop = {4, 60, 110, 190, 250}, open = {6, 16, 34, 48, 62, 90, 180, 300}, brake = {12, 90, 170};
        int dead = 0;
        for (int i = 0; i < 3000; i++) {
            context.waitTick();
            check(context.computeOnClient(c -> !(c.gui.screen() instanceof LevelLoadingScreen)), "a loading screen came up");
            Falling f = context.computeOnClient(c -> Falling.own());
            if (f == null) {
                break;
            }
            int t = context.computeOnClient(c -> (int) f.ticks(0));
            String stage = f.fall().stage().name().toLowerCase();
            int[] when = switch (f.fall().stage()) {
                case SPACE -> space;
                case DROP -> drop;
                case OPEN -> open;
                case BRAKE -> brake;
            };
            for (int k = when.length - 1; k >= 0; k--) {
                if (t >= when[k] && t < when[k] + 12 && seen.add(stage + when[k])) {
                    context.takeScreenshot("fall_" + name + "_" + (char) ('a' + f.fall().stage().ordinal()) + "_" + stage + "_" + String.format("%03d", when[k]));
                }
            }
            if (context.computeOnClient(c -> c.player.isDeadOrDying()) && ++dead > 90) {
                break;
            }
            check(i < 2990, "the fall never ended, in " + f.fall());
        }
        context.takeScreenshot("fall_" + name + "_z_end");
        context.waitTicks(20);
        context.takeScreenshot("fall_" + name + "_z_then");
        StellarIndustries.LOGGER.info("ORBIT {} fell and was seen {} times", name, seen.size());
    }

    private void push(Body body, Consumer<ServerPlayer> wear) {
        server((p, level) -> {
            p.setHealth(20);
            p.setAttached(Life.TYPE, Life.FINE);
            wear.accept(p);
            BlockPos dock = Stations.of(level.getServer()).dock(p.getUUID(), body);
            p.teleport(new TeleportTransition(level.getServer().getLevel(Places.SPACE), new Vec3(dock.getX() + 16.5, dock.getY() - 13, dock.getZ() + 16.5), Vec3.ZERO, 30, 20, TeleportTransition.DO_NOTHING));
        });
        context.waitFor(c -> c.level != null && c.level.dimension().equals(Places.SPACE), 400);
        world.getConnection().waitForChunksRender();
        context.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
        context.waitFor(c -> Falling.own() != null, 400);
    }

    private void died(String how, ResourceKey<Level> where) {
        context.waitTicks(40);
        context.takeScreenshot("fall_" + how + "_zz_dead");
        context.waitTicks(50);
        context.takeScreenshot("fall_" + how + "_zzz_dead");
        server((p, level) -> {
            check(p.isDeadOrDying() && level.dimension().equals(where), "alive after " + how + " in " + level.dimension().identifier());
            check(how(how).equals(diedOf), "died of " + diedOf + " and not of " + how);
        });
        context.runOnClient(c -> {
            c.player.respawn();
            c.gui.setScreen(null);
        });
        context.waitFor(c -> c.player != null && c.player.isAlive() && c.level.dimension().equals(Level.OVERWORLD), 400);
        world.getConnection().waitForChunksRender();
        context.waitTicks(20);
        check(context.computeOnClient(c -> Falling.own() == null), "still falling after coming back");
    }

    private static String how(String name) {
        return "stellar_industries." + name;
    }

    private static void dress(ServerPlayer p) {
        new Gear(new ItemStack(SIItems.ORBITAL_SUIT), SIItems.OXYGEN_TANK_LARGE.full(), SIItems.OXYGEN_TANK_LARGE.full()).on(p);
    }

    private static void ship(ServerPlayer p, ServerLevel level, BlockPos near) {
        BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, near);
        BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 0, 1)).forEach(b -> level.setBlockAndUpdate(b, SIBlocks.LAUNCH_PAD.defaultBlockState()));
        RocketEntity rocket = SIEntities.ROCKET.create(level, EntitySpawnReason.COMMAND);
        rocket.standOn(at.getX() + 0.5, at.getY() + LaunchPadBlock.THICKNESS, at.getZ() + 0.5);
        rocket.refuel(RocketEntity.TANK);
        level.addFreshEntity(rocket);
    }

    private void out() {
        context.getInput().holdKeyFor(o -> o.keyShift, 5);
        context.waitFor(c -> !c.player.isPassenger(), 60);
        context.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
        context.waitTicks(25);
    }

    private void look(String name, float yaw, float pitch) {
        context.getInput().lookAt(yaw, pitch);
        context.waitTicks(6);
        context.takeScreenshot(name);
    }

    /** Gets in, chooses the place as the star map does, launches and stays until the ship stands still again. */
    private void hop(Stop to, int pace, String name) {
        server((p, level) -> {
            RocketEntity ship = level.getEntitiesOfClass(RocketEntity.class, p.getBoundingBox().inflate(40)).getFirst();
            ship.refuel(RocketEntity.TANK);
            ship.setPace(pace);
            check(p.startRiding(ship), "could not get in");
            ship.act(p, FlightPayloads.Act.CHOOSE + to.number());
            check(ship.to() == to, "the ship does not want to go to " + to.id() + " but to " + ship.to().id());
        });
        context.waitFor(c -> ClientFlight.get() != null && ClientFlight.get().path().to() == to && c.player.getVehicle() instanceof RocketEntity, 100);
        context.waitTicks(25);
        context.takeScreenshot(name + "cabin");
        context.getInput().holdKeyFor(o -> o.keyJump, ClientFlight.HOLD + 4);
        context.waitTicks(4);
        if (!ClientFlight.underway()) { // told that something is missing, and still wants to go
            context.getInput().holdKeyFor(o -> o.keyJump, ClientFlight.HOLD + 4);
        }
        context.waitFor(c -> ClientFlight.underway(), 60);
        context.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        int shot = -1;
        for (int i = 0; i < 4000; i++) {
            context.waitTick();
            double t = context.computeOnClient(c -> ClientFlight.underway() ? ClientFlight.get().now(0).t() : -1);
            if (t < 0) {
                StellarIndustries.LOGGER.info("ORBIT arrived at " + to.id() + " after " + i + " ticks");
                return;
            }
            FlightScript script = context.computeOnClient(c -> ClientFlight.get().path().script());
            FlightScript.Scene scene = script.scene(t);
            double q = (t - scene.start()) / (scene.end() - scene.start());
            int n = script.scenes().indexOf(scene), part = q < 0.25 ? 0 : q < 0.7 ? 1 : 2, id = n * 10 + part;
            if (part > 0 && id != shot) {
                shot = id;
                context.takeScreenshot(name + (n < 10 ? "0" : "") + n + "_" + scene.id() + (part == 2 ? "_b" : ""));
                check(context.computeOnClient(c -> c.gui.screen() == null), "a screen came up in " + scene.id());
            }
        }
        throw new AssertionError("the flight to " + to.id() + " never ended, in " + context.computeOnClient(c -> ClientFlight.get() == null ? null : ClientFlight.get().phase()));
    }

    private static void check(boolean ok, String otherwise) {
        if (!ok) {
            throw new AssertionError(otherwise);
        }
    }
}
