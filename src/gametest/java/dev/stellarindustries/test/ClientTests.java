package dev.stellarindustries.test;

import dev.stellarindustries.station.Stations;
import dev.stellarindustries.core.flight.Stop;
import dev.stellarindustries.air.Air;
import java.util.List;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.client.anim.Body;
import dev.stellarindustries.client.anim.DeathScene;
import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.client.render.RigDraw;
import dev.stellarindustries.client.render.SpaceSky;
import dev.stellarindustries.client.ui.RouteMap;
import dev.stellarindustries.core.flight.FlightPhase;
import dev.stellarindustries.flight.Flights;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.registry.SIBlocks;
import dev.stellarindustries.journal.Journal;
import dev.stellarindustries.life.Gear;
import dev.stellarindustries.registry.SIEntities;
import dev.stellarindustries.registry.SIItems;
import dev.stellarindustries.world.LaunchPadBlock;
import dev.stellarindustries.world.Places;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.function.Function;

/** Flies to the Moon and back like a player, and looks at every tick whether the change of worlds could be noticed. */
public final class ClientTests implements FabricClientGameTest {
    private ClientGameTestContext context;
    private long slowest;
    private long lastNanos;
    private int shot;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        if ("machines".equals(System.getenv("STELLAR_TESTS"))) {
            return;
        }
        StellarIndustries.LOGGER.info("BACKEND " + context.computeOnClient(c -> RenderSystem.getDevice().getDeviceInfo().toString()));
        TestWorldSave save;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            save = world.getWorldSave();
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(server -> {
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                ServerLevel level = p.level();
                BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, p.blockPosition().offset(6, 0, 6));
                BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 0, 1)).forEach(b -> level.setBlockAndUpdate(b, SIBlocks.LAUNCH_PAD.defaultBlockState()));
                RocketEntity rocket = SIEntities.ROCKET.create(level, EntitySpawnReason.COMMAND);
                rocket.standOn(at.getX() + 0.5, at.getY() + LaunchPadBlock.THICKNESS, at.getZ() + 0.5);
                rocket.refuel(RocketEntity.TANK);
                level.addFreshEntity(rocket);
                p.setYRot(-45);
                // like somebody who plays: nothing is for free, and it is cold and airless out there
                p.setGameMode(GameType.SURVIVAL);
                new Gear(new ItemStack(SIItems.ORBITAL_SUIT), SIItems.OXYGEN_TANK_SMALL.full(), SIItems.OXYGEN_TANK_SMALL.full()).on(p);
                p.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
                p.getInventory().setItem(1, new ItemStack(SIItems.RESCUE_BEACON));
            });
            context.getInput().lookAt(-45, -5);
            context.waitTicks(20);
            picture("pad");
            world.getServer().runOnServer(server -> {
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                RocketEntity rocket = p.level().getEntitiesOfClass(RocketEntity.class, p.getBoundingBox().inflate(30)).getFirst();
                p.teleportTo(rocket.getX() + 4.6, rocket.getY(), rocket.getZ() + 2.6);
            });
            context.getInput().lookAt(118, -8);
            context.waitTicks(45);
            picture("hatch");
            world.getServer().runOnServer(server -> board(server.getPlayerList().getPlayers().getFirst()));
            context.waitFor(c -> ClientFlight.get() != null && c.player.getVehicle() instanceof RocketEntity);
            context.waitTicks(20);
            picture("cabin");
            fly(FlightPhase.ORBIT, true);
            context.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
            context.getInput().lookAt(-45, 25);
            context.waitTicks(40);
            tell(world);
            picture("orbit_cabin");
        }
        // leaving in the middle of the flight and coming back
        context.waitTicks(20);
        try (TestSingleplayerContext world = save.open()) {
            context.waitFor(c -> ClientFlight.flying() != null && c.player != null && c.player.getVehicle() instanceof RocketEntity, 400);
            tell(world);
            check(context.computeOnClient(c -> c.level.dimension().equals(Places.SPACE)), "the flight did not go on where it stopped");
            lastNanos = 0;
            fly(FlightPhase.ARRIVAL, false);
            context.waitFor(c -> ClientFlight.get() == null || ClientFlight.get().phase() == FlightPhase.BOARDING, 200);
            check(context.computeOnClient(c -> c.level.dimension().equals(Places.MOON)), "not on the Moon");
            tell(world);
            picture("moon_landed");
            context.getInput().holdKeyFor(o -> o.keyShift, 5);
            context.waitFor(c -> !c.player.isPassenger(), 60);
            context.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
            context.waitTicks(30);
            context.getInput().lookAt(135, 5);
            context.waitTicks(5);
            picture("moon_walk");
            context.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
            context.getInput().holdKeyFor(o -> o.keyJump, 3);
            context.waitTicks(12);
            picture("moon_jump");
            context.waitFor(c -> c.player.onGround(), 200);
            context.waitTicks(2);
            picture("moon_touch");
            context.waitTicks(20);
            context.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
            tell(world);
            double y = context.computeOnClient(c -> c.player.getY());
            context.getInput().holdKeyFor(o -> o.keyJump, 3);
            double top = y;
            for (int i = 0; i < 40; i++) {
                context.waitTick();
                top = Math.max(top, context.computeOnClient(c -> c.player.getY()));
            }
            StellarIndustries.LOGGER.info("JUMP " + (top - y));
            check(top - y > 2.5, "gravity is not low");
            mine(world);
            // and home, in a hurry, watching the map
            world.getServer().runOnServer(server -> {
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                for (RocketEntity rocket : p.level().getEntitiesOfClass(RocketEntity.class, p.getBoundingBox().inflate(20))) {
                    rocket.setPace(2);
                }
                board(p);
            });
            context.waitFor(c -> ClientFlight.get() != null && c.player.getVehicle() instanceof RocketEntity);
            context.waitTicks(20);
            fly(FlightPhase.ARRIVAL, true);
            context.waitFor(c -> ClientFlight.get() == null || ClientFlight.get().phase() == FlightPhase.BOARDING, 200);
            check(context.computeOnClient(c -> c.level.dimension().equals(Level.OVERWORLD)), "not home");
            context.waitTicks(45);
            picture("home");
            world.getServer().runOnServer(server -> {
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                check(p.isAlive() && p.getHealth() >= 19 && p.gameMode() == GameType.SURVIVAL, "not well after the trip: " + p.getHealth());
                check(p.getInventory().contains(s -> BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().equals("ilmenite")), "came home with nothing from the Moon: " + p.getInventory());
                List<String> log = Journal.of(p).done();
                for (String step : List.of("leaving_home/suit", "leaving_home/launch", "quiet_place/landed", "quiet_place/ilmenite", "quiet_place/back")) {
                    check(log.contains("stellar_industries:" + step), "the log does not know of " + step + ": " + log);
                }
                StellarIndustries.LOGGER.info("SERVER home alive with {} seconds of oxygen left", Gear.of(p).oxygen());
            });
            check(world.getServer().computeOnServer(server -> Flights.of(server).hasFlown(server.getPlayerList().getPlayers().getFirst().getUUID(), dev.stellarindustries.core.flight.Stop.MOON)), "the trip was forgotten");
            station(world);
            context.getInput().holdKeyFor(o -> o.keyShift, 5);
            context.waitFor(c -> !c.player.isPassenger(), 60);
            context.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
            manyShips(world);
            die(world, "fall", DamageSources::fall);
            die(world, "freeze", DamageSources::freeze);
            die(world, "suffocate", DamageSources::inWall);
            die(world, "blast", s -> s.explosion(null, null));
            die(world, "plain", DamageSources::generic);
        }
    }

    /** Digs out a piece of ore with the pickaxe, by looking at it and holding the button. */
    private void mine(TestSingleplayerContext world) {
        context.waitFor(c -> c.player.onGround(), 200);
        context.waitTicks(3);
        BlockPos ore = world.getServer().computeOnServer(server -> {
            ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
            BlockPos at = p.blockPosition().relative(p.getDirection(), 2).below();
            p.level().setBlockAndUpdate(at, BuiltInRegistries.BLOCK.getValue(StellarIndustries.id("ilmenite_ore")).defaultBlockState());
            return at;
        });
        context.waitTicks(5);
        float[] to = context.computeOnClient(c -> {
            Vec3 d = Vec3.atCenterOf(ore).add(0, 0.5, 0).subtract(c.player.getEyePosition());
            return new float[]{(float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()))};
        });
        context.getInput().lookAt(to[0], to[1]);
        context.waitTicks(2);
        context.getInput().holdKey(o -> o.keyAttack);
        context.waitTicks(10);
        picture("moon_mining");
        context.waitFor(c -> c.level.getBlockState(ore).isAir(), 200);
        context.getInput().releaseKey(o -> o.keyAttack);
        context.getInput().holdKeyFor(o -> o.keyUp, 14); // and picks it up
        context.waitFor(c -> c.player.getInventory().contains(s -> BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().contains("ilmenite")), 200);
    }

    /** The scene must play, the buttons must come after it, and one must be able to go on. */
    private void die(TestSingleplayerContext world, String name, Function<DamageSources, DamageSource> how) {
        world.getServer().runOnServer(server -> {
            ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
            p.setGameMode(GameType.SURVIVAL);
            p.hurtServer(p.level(), how.apply(p.damageSources()), 10_000);
        });
        context.waitFor(c -> c.gui.screen() instanceof DeathScreen, 40);
        context.waitTicks(9);
        check(context.computeOnClient(c -> DeathScene.playing()), "no scene for " + name);
        String clip = context.computeOnClient(c -> Body.deathOf(c.player));
        check(clip.equals("death/" + name), "the wrong scene: " + clip + " for " + name);
        picture("death_" + name + "_1");
        context.waitTicks(16);
        picture("death_" + name + "_2");
        if (name.equals("plain")) {
            context.runOnClient(c -> check(DeathScene.skip() && !DeathScene.playing(), "cannot be skipped"));
        }
        context.waitFor(c -> !DeathScene.playing(), 120);
        context.waitTicks(3);
        picture("death_" + name + "_3");
        context.runOnClient(c -> c.player.respawn());
        context.waitFor(c -> c.player != null && !c.player.isDeadOrDying() && c.gui.screen() == null, 200);
        context.waitTicks(30);
        check(context.computeOnClient(c -> c.options.getCameraType() == CameraType.FIRST_PERSON), "the camera did not go back");
    }

    /** What thirty ships cost this side of the graphics card. */
    private void manyShips(TestSingleplayerContext world) {
        double micros = context.computeOnClient(c -> {
            long best = Long.MAX_VALUE;
            for (int i = 0; i < 60; i++) {
                long t = System.nanoTime();
                for (int k = 0; k < 30; k++) {
                    RigDraw.measure(StellarIndustries.id("rocket_t1"));
                }
                best = Math.min(best, System.nanoTime() - t);
            }
            return best / 1000.0;
        });
        StellarIndustries.LOGGER.info("RIGS thirty ships take " + Math.round(micros) + " microseconds a frame");
        check(micros < 4000, "thirty ships take too long");
    }

    private void tell(TestSingleplayerContext world) {
        StellarIndustries.LOGGER.info("CLIENT " + context.computeOnClient(c -> c.level.dimension().identifier() + " player " + c.player.position() + " on " + c.player.getVehicle() + ", chunk there "
                + c.level.getChunkSource().hasChunk(c.player.getBlockX() >> 4, c.player.getBlockZ() >> 4) + ", chunks " + c.level.getChunkSource().gatherStats() + ", camera " + c.gameRenderer.mainCamera().position()
                + ", screen " + c.gui.screen() + ", " + look(c) + ", " + SpaceSky.facts()));
        StellarIndustries.LOGGER.info("SERVER " + world.getServer().computeOnServer(server -> {
            ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
            ServerLevel l = p.level();
            return l.dimension().identifier() + " player " + p.position() + " on " + p.getVehicle() + ", chunk there " + l.getChunkSource().hasChunk(p.getBlockX() >> 4, p.getBlockZ() >> 4)
                    + ", chunks " + l.gatherChunkSourceStats() + ", flight " + (p.getVehicle() instanceof RocketEntity r ? r.phase() + " " + r.clock().ticks() : "none") + ", tick " + server.getAverageTickTimeNanos() / 1_000_000 + " ms, ground " + l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getBlockX(), p.getBlockZ())
                    + ", block below " + l.getBlockState(p.blockPosition().below());
        }));
    }

    private static void board(ServerPlayer p) {
        for (RocketEntity rocket : p.level().getEntitiesOfClass(RocketEntity.class, p.getBoundingBox().inflate(30))) {
            check(p.startRiding(rocket), "could not get in");
            return;
        }
        throw new AssertionError("no rocket");
    }

    /** Launches if the ship still stands, and follows it until the given phase has begun. */
    /** With a folded station on board to the orbit of Earth, out into the open, in through the airlock, and home again. */
    private void station(TestSingleplayerContext world) {
        world.getServer().runOnServer(server -> {
            ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
            ((RocketEntity) p.getVehicle()).refuel(RocketEntity.TANK);
        });
        while (!context.computeOnClient(c -> ClientFlight.get().path().to() == Stop.EARTH_STATION)) {
            context.getInput().holdKeyFor(o -> o.keyRight, 2);
            context.waitTicks(6);
        }
        context.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
        context.waitTicks(10);
        picture("station_needs_kit");
        check(context.computeOnClient(c -> ClientFlight.get().needsKit()), "no kit, and nobody says so");
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().getInventory().add(new ItemStack(SIItems.STATION_KIT)));
        context.waitTicks(25);
        shot = -1;
        kind = "station_";
        fly(FlightPhase.ARRIVAL, true);
        context.waitFor(c -> ClientFlight.get() == null || ClientFlight.get().phase() == FlightPhase.BOARDING, 200);
        context.waitTicks(20);
        picture("station_docked");
        world.getServer().runOnServer(server -> {
            ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
            check(p.getInventory().countItem(SIItems.STATION_KIT) == 0, "the kit is still there");
            check(Places.stop(p.level().dimension(), p.getZ()) == Stop.EARTH_STATION, "not at the station but at " + p.position());
        });
        context.getInput().holdKeyFor(o -> o.keyShift, 5);
        context.waitFor(c -> !c.player.isPassenger(), 60);
        context.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
        BlockPos dock = world.getServer().computeOnServer(server -> {
            ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
            int[] at = Stations.near(p.getX(), dev.stellarindustries.core.flight.Body.EARTH);
            BlockPos d = new BlockPos(at[0], 64, at[1]);
            p.teleportTo(d.getX() + 14.5, d.getY() + 7, d.getZ() + 9.5);
            return d;
        });
        context.getInput().lookAt(135, 22);
        context.waitTicks(30);
        picture("station_outside");
        double y = context.computeOnClient(c -> c.player.getY());
        context.waitTicks(30);
        check(Math.abs(context.computeOnClient(c -> c.player.getY()) - y) < 0.3, "somebody falls where nothing falls");
        context.getInput().holdKeyFor(o -> o.keyUp, 20);
        context.waitTicks(20);
        context.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(4);
        picture("station_floats");
        context.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().teleportTo(dock.getX() + 0.5, dock.getY() + 0.5, dock.getZ() - 2.5));
        context.getInput().lookAt(180, 0);
        context.waitTicks(30);
        picture("station_door");
        context.getInput().holdKeyFor(o -> o.keyUp, 40);
        context.waitTicks(60);
        picture("station_inside");
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().teleportTo(dock.getX() + 0.5, dock.getY() + 1, dock.getZ() - 9.5));
        context.waitTicks(100);
        context.getInput().lookAt(180, 60);
        context.waitTicks(5);
        picture("station_window");
        check(world.getServer().computeOnServer(server -> Air.of(server.getPlayerList().getPlayers().getFirst().level()).filled(dock.offset(0, 1, -10))), "no air in the new station");
        world.getServer().runOnServer(server -> {
            ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
            List<String> log = Journal.of(p).done();
            check(log.contains("stellar_industries:first_home/docked") && log.contains("stellar_industries:first_home/inside"), "the log does not know the station: " + log);
            RocketEntity rocket = p.level().getEntitiesOfClass(RocketEntity.class, p.getBoundingBox().inflate(40)).getFirst();
            rocket.setPace(2);
            board(p);
        });
        context.waitFor(c -> ClientFlight.get() != null && c.player.getVehicle() instanceof RocketEntity);
        context.waitTicks(20);
        shot = -1;
        kind = "from_station_";
        fly(FlightPhase.ARRIVAL, true);
        context.waitFor(c -> ClientFlight.get() == null || ClientFlight.get().phase() == FlightPhase.BOARDING, 200);
        check(context.computeOnClient(c -> c.level.dimension().equals(Level.OVERWORLD)), "not home from the station");
        kind = null;
    }

    private String kind;

    private void fly(FlightPhase until, boolean launch) {
        if (launch) {
            context.getInput().holdKeyFor(o -> o.keyJump, ClientFlight.HOLD + 4);
        }
        context.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.getInput().lookAt(-45, 12);
        FlightPhase phase = null;
        Object level = null;
        slowest = 0;
        for (int i = 0; i < 6000; i++) {
            context.waitTick();
            long now = System.nanoTime();
            Seen s = context.computeOnClient(ClientTests::look);
            check(s.phase != null, "the flight was lost");
            check(s.screen == null || !s.phase.flying(), "a screen came up: " + s.screen);
            if (lastNanos != 0) {
                if (now - lastNanos > 200_000_000) {
                    StellarIndustries.LOGGER.info("SLOW tick of " + (now - lastNanos) / 1_000_000 + " ms in " + s.phase + " at " + s.ticks);
                }
                slowest = Math.max(slowest, now - lastNanos);
            }
            if (level != null && s.level != level) {
                StellarIndustries.LOGGER.info("WORLD changed in " + s.phase + " at " + s.ticks + ", tick took " + (now - lastNanos) / 1_000_000 + " ms");
            }
            level = s.level;
            lastNanos = now;
            if (s.phase != phase) {
                StellarIndustries.LOGGER.info("PHASE " + s.phase + " after a slowest tick of " + slowest / 1_000_000 + " ms, " + context.computeOnClient(c -> SpaceSky.facts()));
                slowest = 0;
                phase = s.phase;
                if (phase.ordinal() >= until.ordinal()) {
                    return;
                }
                if (phase == FlightPhase.BOARDING && i > 40) {
                    throw new AssertionError("the launch did not happen");
                }
            }
            pictures(s);
            lastNanos = System.nanoTime() - (System.nanoTime() - now) / 1000; // the pictures do not count
        }
        throw new AssertionError("the flight never ended");
    }

    private void pictures(Seen s) {
        double t = s.ticks / (double) s.length;
        int part = (int) (t * 4);
        int id = s.phase.ordinal() * 10 + part + (s.brief ? 100 : 0);
        if (id != shot && (s.phase.flying() || s.phase == FlightPhase.IGNITION)) {
            shot = id;
            if (s.brief && s.phase == FlightPhase.CRUISE) {
                context.runOnClient(c -> RouteMap.show(part == 1 || part == 2));
            }
            if (s.brief && part % 2 == 1) {
                return;
            }
            boolean down = s.phase == FlightPhase.ASCENT || s.phase == FlightPhase.LANDING || s.phase == FlightPhase.APPROACH;
            context.getInput().lookAt(-45 + 20 * part, down ? 35 : s.phase == FlightPhase.CRUISE && part == 0 ? 40 : s.phase == FlightPhase.CRUISE ? 0 : 10);
            context.waitTicks(2);
            picture((kind != null ? kind : s.brief ? "back_" : "out_") + s.phase.id() + "_" + part);
        }
    }

    private record Seen(FlightPhase phase, int ticks, int length, boolean brief, Object level, String screen) {
    }

    private static Seen look(Minecraft c) {
        ClientFlight f = ClientFlight.get();
        if (f == null) {
            return new Seen(null, 0, 1, false, c.level, null);
        }
        int length = f.path().times().of(f.phase());
        return new Seen(f.phase(), (int) f.ticks(0), length, f.path().times().ascent() < 300, c.level, c.gui.screen() == null ? null : c.gui.screen().getClass().getSimpleName());
    }

    private void picture(String name) {
        context.takeScreenshot(name);
    }

    private static void check(boolean ok, String otherwise) {
        if (!ok) {
            throw new AssertionError(otherwise);
        }
    }
}
