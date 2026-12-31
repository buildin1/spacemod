package dev.stellarindustries.test;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.air.Airlock;
import dev.stellarindustries.air.BottleItem;
import dev.stellarindustries.core.life.Vitals;
import dev.stellarindustries.core.world.MoonTerrain;
import dev.stellarindustries.flight.CarrierEntity;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.life.Gear;
import dev.stellarindustries.life.Life;
import dev.stellarindustries.registry.SIBlocks;
import dev.stellarindustries.registry.SIEntities;
import dev.stellarindustries.registry.SIItems;
import dev.stellarindustries.world.MoonGenerator;
import dev.stellarindustries.world.Places;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.phys.AABB;

import java.util.Map;
import java.util.TreeMap;

/** Suits, doors, the ground of the Moon, and the two ships that fly by themselves. */
public final class LifeTests {
    @GameTest
    public void bottles(GameTestHelper h) {
        Gear g = new Gear(new ItemStack(SIItems.ORBITAL_SUIT), SIItems.OXYGEN_TANK_SMALL.full(), SIItems.OXYGEN_TANK_MEDIUM.full());
        h.assertTrue(g.closed() && g.oxygen() == 1800, "1800 seconds, but " + g.oxygen());
        Gear used = g.breathe(700);
        h.assertTrue(BottleItem.level(used.left()) == 0 && BottleItem.level(used.right()) == 1100, "the smaller one goes first: " + used);
        h.assertTrue(used.breathe(5000).oxygen() == 0 && used.refill(100000).oxygen() == 1800 && used.room() == 700, "empty and full again");
        h.assertTrue(BottleItem.level(g.left()) == 600, "the old one is as it was");
        h.succeed();
    }

    /** A ring of frame with a controller gets a door, which goes when the ring is broken. */
    @GameTest(maxTicks = 100)
    public void airlock(GameTestHelper h) {
        for (int x = 1; x <= 4; x++) {
            for (int y = 1; y <= 5; y++) {
                if (x == 1 || x == 4 || y == 1 || y == 5) {
                    h.setBlock(x, y, 3, x == 4 && y == 3 ? SIBlocks.AIRLOCK_CONTROLLER : SIBlocks.AIRLOCK_FRAME);
                }
            }
        }
        h.startSequence().thenWaitUntil(() -> {
            for (int y = 2; y <= 4; y++) {
                BlockState s = h.getBlockState(new BlockPos(2, y, 3));
                h.assertTrue(s.is(SIBlocks.AIRLOCK_DOOR) && !s.getValue(Airlock.OPEN), "a closed door, but " + s);
            }
        }).thenExecute(() -> h.setBlock(1, 3, 3, Blocks.AIR)).thenWaitUntil(() -> h.assertTrue(h.getBlockState(new BlockPos(2, 2, 3)).isAir(), "no door without a ring")).thenSucceed();
    }

    /** Whether the ores, the pits and the tunnels are there, and how long the ground takes. */
    @GameTest
    public void moonGround(GameTestHelper h) {
        ServerLevel moon = h.getLevel().getServer().getLevel(Places.MOON);
        h.assertTrue(moon != null && moon.getChunkSource().getGenerator() instanceof MoonGenerator, "no Moon");
        MoonTerrain t = ((MoonGenerator) moon.getChunkSource().getGenerator()).terrain();
        Map<String, Integer> found = new TreeMap<>();
        int pits = 0, tubes = 0, plains = 0;
        for (int x = -3000; x < 3000; x += 20) {
            for (int z = -3000; z < 3000; z += 20) {
                pits += t.pit(x, z) != null ? 1 : 0;
                tubes += t.tube(x, z) != null ? 1 : 0;
                plains += t.sea(x, z) > 0.5 ? 1 : 0;
            }
        }
        int[] pit = null, sea = null;
        for (int r = 0; r < 4000 && (pit == null || sea == null); r += 6) {
            for (int k = 0; k < 24; k++) {
                int x = (int) (r * Math.cos(k * Math.PI / 12)), z = (int) (r * Math.sin(k * Math.PI / 12));
                pit = pit == null && t.pit(x, z) != null ? new int[]{x, z} : pit;
                sea = sea == null && t.tube(x, z) != null ? new int[]{x, z} : sea;
            }
        }
        h.assertTrue(pit != null && sea != null, "no pit or no tunnel");
        for (int[] at : new int[][]{pit, sea}) {
            for (int i = -1; i <= 1; i++) {
                for (int k = -1; k <= 1; k++) {
                    ChunkAccess c = moon.getChunk((at[0] >> 4) + i, (at[1] >> 4) + k);
                    for (BlockPos p : BlockPos.betweenClosed(c.getPos().getMinBlockX(), 1, c.getPos().getMinBlockZ(), c.getPos().getMaxBlockX(), 130, c.getPos().getMaxBlockZ())) {
                        Block b = c.getBlockState(p).getBlock();
                        if (b != Blocks.AIR) {
                            found.merge(BuiltInRegistries.BLOCK.getKey(b).getPath(), 1, Integer::sum);
                        }
                    }
                }
            }
        }
        StellarIndustries.LOGGER.info("MOON eighteen chunks hold {}; of 90000 places {} are pits, {} tunnels, {} plains; pit at {} {}, tunnel at {} {}", found, pits, tubes, plains, pit[0], pit[1], sea[0], sea[1]);
        for (String ore : new String[]{"lunar_ice_ore", "ilmenite_ore"}) {
            h.assertTrue(found.getOrDefault(ore, 0) > 20, "too little " + ore);
        }
        h.succeed();
    }

    /** The small rocket goes up and what it has learned comes down. */
    @GameTest(maxTicks = 1200, skyAccess = true)
    public void carrier(GameTestHelper h) {
        CarrierEntity c = h.spawn(SIEntities.CARRIER, 2, 1, 2);
        h.succeedWhen(() -> {
            AABB box = new AABB(h.absolutePos(new BlockPos(2, 1, 2))).inflate(6, 80, 6);
            h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class, box, i -> i.getItem().is(BuiltInRegistries.ITEM.getValue(StellarIndustries.id("flight_data")))).size() == 1, "no flight data yet, age " + c.age() + " at " + c.getY());
        });
    }

    /** Somebody without a suit on the Moon, somebody with one, and the ship that comes for them. */
    @GameTest(maxTicks = 60)
    public void danger(GameTestHelper h) {
        Vitals.Around bare = new Vitals.Around(false, false, 0, Life.IN_THE_SUN, 5);
        h.assertTrue(Vitals.FULL.left(bare) == Vitals.BARE, "twelve seconds");
        ServerLevel moon = h.getLevel().getServer().getLevel(Places.MOON);
        moon.getChunk(40, 40);
        RocketEntity ship = SIEntities.ROCKET.create(moon, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        ship.fetch(648.5, 648.5);
        h.assertTrue(ship.flying() && ship.isRescue() && ship.getY() > 150 && ship.check().canGo() && ship.fuel() < 0.6, "it comes down with fuel for one way, at " + ship.getY() + " with " + ship.fuel());
        ship.discard();
        h.succeed();
    }
}
