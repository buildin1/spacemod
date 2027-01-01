package dev.stellarindustries.test;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.boss.CrabKing;
import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.client.render.SpaceSky;
import dev.stellarindustries.core.world.MoonTerrain;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.registry.SIBlocks;
import dev.stellarindustries.registry.SIEntities;
import dev.stellarindustries.world.LaunchPadBlock;
import dev.stellarindustries.world.MoonGenerator;
import dev.stellarindustries.world.Places;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/** What one sees below and around from every height, in a world with real land, and that a boss does not follow anybody home. */
public final class SkyTests implements FabricClientGameTest {
    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (Set.of("flight", "base", "machines", "items", "orbit").contains(String.valueOf(System.getenv("STELLAR_TESTS")))) {
            return;
        }
        this.context = context;
        try (TestSingleplayerContext w = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> s.setSeed("stellar")).create()) {
            world = w;
            w.getConnection().waitForChunksRender();
            climb();
            context.waitTicks(5);
        }
        try (TestSingleplayerContext w = context.worldBuilder().create()) {
            world = w;
            w.getConnection().waitForChunksRender();
            moon();
            bar();
        }
    }

    private ServerPlayer me(net.minecraft.server.MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    private void climb() {
        world.getServer().runOnServer(server -> {
            ServerPlayer p = me(server);
            ServerLevel level = p.level();
            p.setGameMode(GameType.CREATIVE);
            BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, p.blockPosition().offset(6, 0, 6));
            BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 0, 1)).forEach(b -> level.setBlockAndUpdate(b, SIBlocks.LAUNCH_PAD.defaultBlockState()));
            RocketEntity rocket = SIEntities.ROCKET.create(level, EntitySpawnReason.COMMAND);
            rocket.standOn(at.getX() + 0.5, at.getY() + LaunchPadBlock.THICKNESS, at.getZ() + 0.5);
            rocket.refuel(RocketEntity.TANK);
            level.addFreshEntity(rocket);
            p.startRiding(rocket);
        });
        context.waitFor(c -> ClientFlight.get() != null && c.player.getVehicle() instanceof RocketEntity);
        context.waitTicks(20);
        context.getInput().holdKeyFor(o -> o.keyJump, ClientFlight.HOLD + 4);
        context.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        int[] heights = {60, 160, 300, 400, 520, 900, 2000, 5000, 12000, 22000, 40000, 90000};
        int next = 0;
        for (int i = 0; i < 2000 && next < heights.length; i++) {
            context.waitTick();
            double h = context.computeOnClient(c -> ClientFlight.get() == null ? -1.0 : ClientFlight.get().now(1).moment().height);
            if (h >= heights[next]) {
                context.takeScreenshot("climb_" + heights[next]);
                if (next % 4 == 0) {
                    StellarIndustries.LOGGER.info("CLIENT sky at " + (int) h + ": " + context.computeOnClient(c -> SpaceSky.facts()));
                }
                next++;
            }
        }
        check(next == heights.length, "the climb ended at " + next);
        context.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
    }

    private void go(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> where, double x, double y, double z) {
        world.getServer().runOnServer(s -> me(s).teleport(new TeleportTransition(s.getLevel(where), new Vec3(x, y, z), Vec3.ZERO, 0, 0, Set.of(), TeleportTransition.DO_NOTHING)));
        context.waitFor(c -> c.level != null && c.level.dimension().equals(where) && c.player != null && c.player.distanceToSqr(x, y, z) < 900, 400);
        world.getConnection().waitForChunksRender();
        context.waitTicks(5);
    }

    /** From the ground, from a hill, and from where nobody gets without a ship. */
    private void moon() {
        world.getServer().runOnServer(s -> me(s).setGameMode(GameType.SPECTATOR));
        int ground = world.getServer().computeOnServer(s -> ((MoonGenerator) s.getLevel(Places.MOON).getChunkSource().getGenerator()).terrain().height(0, 0));
        int[] heights = {ground + 1, MoonTerrain.LEVEL + 58, MoonTerrain.LEVEL + 180, MoonTerrain.LEVEL + 340, MoonTerrain.LEVEL + 620, MoonTerrain.LEVEL + 900};
        for (int h : heights) {
            go(Places.MOON, 0.5, h, 0.5);
            context.waitTicks(h > 200 ? 90 : 5); // the picture of the land is on its way
            context.getInput().lookAt(-166, h < 100 ? 2 : 21);
            context.waitTicks(3);
            context.takeScreenshot("moon_from_" + (h - MoonTerrain.LEVEL));
        }
        StellarIndustries.LOGGER.info("CLIENT sky over the Moon: " + context.computeOnClient(c -> SpaceSky.facts()));
    }

    /** A boss wakes, and one leaves for Earth. */
    private void bar() {
        int ground = world.getServer().computeOnServer(s -> ((MoonGenerator) s.getLevel(Places.MOON).getChunkSource().getGenerator()).terrain().surface(300, 300));
        go(Places.MOON, 300.5, ground + 2, 300.5);
        world.getServer().runOnServer(s -> {
            ServerLevel moon = s.getLevel(Places.MOON);
            CrabKing k = SIEntities.CRAB_KING.create(moon, EntitySpawnReason.COMMAND);
            k.snapTo(300.5, ground + 1, 290.5, 0, 0);
            k.home(new BlockPos(300, ground + 1, 290));
            moon.addFreshEntity(k);
            k.start(CrabKing.WAKE);
        });
        context.waitTicks(10);
        CrabKing king = world.getServer().computeOnServer(s -> s.getLevel(Places.MOON).getEntitiesOfClass(CrabKing.class, me(s).getBoundingBox().inflate(60)).getFirst());
        check(world.getServer().computeOnServer(s -> king.watchedBy(me(s))), "no bar at the boss");
        context.takeScreenshot("bar_moon");
        go(net.minecraft.world.level.Level.OVERWORLD, 0.5, 100, 0.5);
        check(!world.getServer().computeOnServer(s -> king.watchedBy(me(s))), "the bar came along to Earth");
        context.getInput().lookAt(0, 10);
        context.waitTicks(3);
        context.takeScreenshot("bar_earth");
    }

    private static void check(boolean ok, String otherwise) {
        if (!ok) {
            throw new AssertionError(otherwise);
        }
    }
}
