package dev.stellarindustries.test;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.client.render.SpaceSky;
import dev.stellarindustries.client.ui.RouteMap;
import dev.stellarindustries.core.flight.FlightPhase;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.registry.SIBlocks;
import dev.stellarindustries.registry.SIEntities;
import dev.stellarindustries.world.LaunchPadBlock;
import dev.stellarindustries.world.Places;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/** Flies to the Moon and back like a player, and looks at every tick whether the change of worlds could be noticed. */
public final class ClientTests implements FabricClientGameTest {
    private ClientGameTestContext context;
    private long slowest;
    private long lastNanos;
    private int shot;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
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
                level.addFreshEntity(rocket);
                p.setYRot(-45);
            });
            context.getInput().lookAt(-45, -5);
            context.waitTicks(20);
            picture("pad");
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
            // and home, in a hurry, watching the map
            world.getServer().runOnServer(server -> {
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                for (RocketEntity rocket : p.level().getEntitiesOfClass(RocketEntity.class, p.getBoundingBox().inflate(20))) {
                    rocket.setBrief(true);
                }
                board(p);
            });
            context.waitFor(c -> ClientFlight.get() != null && c.player.getVehicle() instanceof RocketEntity);
            context.waitTicks(20);
            fly(FlightPhase.ARRIVAL, true);
            context.waitFor(c -> ClientFlight.get() == null || ClientFlight.get().phase() == FlightPhase.BOARDING, 200);
            check(context.computeOnClient(c -> c.level.dimension().equals(Level.OVERWORLD)), "not home");
            context.waitTicks(20);
            picture("home");
        }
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
            picture((s.brief ? "back_" : "out_") + s.phase.id() + "_" + part);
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
