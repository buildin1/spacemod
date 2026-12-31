package dev.stellarindustries.test;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.air.Air;
import dev.stellarindustries.client.life.GearScreen;
import dev.stellarindustries.core.world.MoonTerrain;
import dev.stellarindustries.creature.GlassCrab;
import dev.stellarindustries.creature.HollowSuit;
import dev.stellarindustries.creature.MoonHare;
import dev.stellarindustries.flight.CarrierEntity;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.life.Gear;
import dev.stellarindustries.life.GearMenu;
import dev.stellarindustries.life.Life;
import dev.stellarindustries.machine.MachineEntity;
import dev.stellarindustries.registry.SIBlocks;
import dev.stellarindustries.registry.SIEntities;
import dev.stellarindustries.registry.SIFluids;
import dev.stellarindustries.registry.SIItems;
import dev.stellarindustries.registry.SIMachines;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

import java.util.Set;
import java.util.function.Consumer;

/** Everything a person sees and needs outside of the ship: the suit, the number, the ground, a house with a door, and help. */
public final class MoonClientTests implements FabricClientGameTest {
    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        try (TestSingleplayerContext w = context.worldBuilder().create()) {
            world = w;
            w.getConnection().waitForChunksRender();
            w.getServer().runOnServer(LifeTests::moonGround);
            w.getServer().runOnServer(LifeTests::danger);
            carrier();
            suit();
            creatures();
            ground();
            house();
            help();
        }
    }

    private interface Job {
        void on(ServerPlayer p, ServerLevel level);
    }

    private void server(Job job) {
        world.getServer().runOnServer(s -> job.on(s.getPlayerList().getPlayers().getFirst(), s.getPlayerList().getPlayers().getFirst().level()));
    }

    private void shot(String name) {
        context.takeScreenshot(name);
    }

    private void camera(CameraType type) {
        context.runOnClient(c -> c.options.setCameraType(type));
    }

    private Life life() {
        return context.computeOnClient(c -> Life.of(c.player));
    }

    /** The small rocket with Number Seven on board, and the plates that are still to be laid. */
    private void carrier() {
        BlockPos pad = world.getServer().computeOnServer(s -> {
            ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
            return p.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, p.blockPosition().offset(0, 0, -7));
        });
        server((p, level) -> {
            p.setGameMode(GameType.SURVIVAL);
            p.teleportTo(pad.getX() + 0.5, pad.getY(), pad.getZ() + 6.5);
            for (int[] d : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}}) {
                level.setBlockAndUpdate(pad.offset(d[0], 0, d[1]), SIBlocks.LAUNCH_PAD.defaultBlockState());
            }
            p.getInventory().setItem(0, new ItemStack(SIBlocks.LAUNCH_PAD, 5));
        });
        context.getInput().lookAt(180, 22);
        context.waitTicks(10);
        shot("pad_ghost");
        server((p, level) -> {
            BlockPos.betweenClosed(pad.offset(-1, 0, -1), pad.offset(1, 0, 1)).forEach(b -> level.setBlockAndUpdate(b, SIBlocks.LAUNCH_PAD.defaultBlockState()));
            p.getInventory().clearContent();
            CarrierEntity c = SIEntities.CARRIER.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
            c.setPos(pad.getX() + 0.5, pad.getY() + LaunchPadBlock.THICKNESS, pad.getZ() + 0.5);
            level.addFreshEntity(c);
        });
        context.getInput().lookAt(180, 5);
        context.waitTicks(40);
        shot("carrier_1");
        context.waitTicks(48);
        shot("carrier_2");
        context.getInput().lookAt(180, -45);
        context.waitTicks(45);
        shot("carrier_3");
        context.waitTicks(270);
        context.getInput().lookAt(180, -30);
        context.waitTicks(20);
        shot("carrier_4");
    }

    private void go(double x, double y, double z) {
        server((p, level) -> {
            ServerLevel moon = level.getServer().getLevel(Places.MOON);
            p.teleport(new TeleportTransition(moon, new Vec3(x, y, z), Vec3.ZERO, 0, 0, Set.of(), TeleportTransition.DO_NOTHING));
        });
        context.waitFor(c -> c.level != null && c.level.dimension().equals(Places.MOON) && c.player != null && c.player.distanceToSqr(x, y, z) < 400, 400);
        world.getConnection().waitForChunksRender();
        context.waitTicks(5);
    }

    private MoonTerrain terrain() {
        return world.getServer().computeOnServer(s -> ((MoonGenerator) s.getLevel(Places.MOON).getChunkSource().getGenerator()).terrain());
    }

    private void suit() {
        MoonTerrain t = terrain();
        int[] flat = t.landingSite(0, 0);
        server((p, level) -> {
            new Gear(new ItemStack(SIItems.ORBITAL_SUIT), SIItems.OXYGEN_TANK_SMALL.full(), SIItems.OXYGEN_TANK_LARGE.full()).on(p);
            level.getServer().getLevel(Places.MOON).getChunk(flat[0] >> 4, flat[1] >> 4);
        });
        go(flat[0] + 0.5, t.height(flat[0], flat[1]) + 1, flat[1] + 0.5);
        context.getInput().lookAt(-60, 5);
        context.waitTicks(60);
        Life first = life();
        check(first.outside() && first.seconds() > 1000 && first.seconds() < 3100, "a suit and three thousand seconds, but " + first);
        shot("moon_helmet");
        camera(CameraType.THIRD_PERSON_FRONT);
        context.waitTicks(5);
        shot("moon_suit_front");
        camera(CameraType.THIRD_PERSON_BACK);
        context.getInput().holdKeyFor(o -> o.keyUp, 12);
        shot("moon_suit_back");
        camera(CameraType.FIRST_PERSON);
        context.waitTicks(80);
        Life later = life();
        check(later.seconds() < first.seconds(), "the oxygen does not go down: " + first + ", " + later);
        server((p, level) -> GearMenu.open(p));
        context.waitFor(c -> c.gui.screen() instanceof GearScreen, 60);
        context.waitTicks(20);
        shot("window_gear");
        context.runOnClient(c -> c.player.closeContainer());
        context.waitFor(c -> c.gui.screen() == null, 40);
        server((p, level) -> { // the cold comes close
            p.setAttached(Life.TYPE, new Life(1, 0.12f, 60, dev.stellarindustries.core.life.Vitals.Threat.COLD, -170, true, false));
        });
        context.waitTicks(16);
        shot("moon_cold");
        server((p, level) -> Gear.NONE.on(p));
        context.waitTicks(130);
        shot("moon_no_air");
        Life bare = life();
        check(bare.breath() < 0.7, "nothing on and still well: " + bare);
        server((p, level) -> {
            p.setHealth(20);
            p.setAttached(Life.TYPE, Life.FINE);
            new Gear(new ItemStack(SIItems.ORBITAL_SUIT), SIItems.OXYGEN_TANK_LARGE.full(), SIItems.OXYGEN_TANK_LARGE.full()).on(p);
        });
    }

    private <T extends Mob> void put(EntityType<T> type, double x, double z, Consumer<T> then) {
        server((p, level) -> {
            T e = type.create(level, EntitySpawnReason.COMMAND);
            double px = p.getX() + x, pz = p.getZ() + z;
            e.snapTo(px, level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(px), (int) Math.floor(pz)), pz, 0, 0);
            e.setPersistenceRequired();
            then.accept(e);
            level.addFreshEntity(e);
        });
    }

    private void clear() {
        server((p, level) -> level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(60)).forEach(Entity::discard));
    }

    /** Hares in the dust, a crab that comes from the side, and a suit with a hole. */
    private void creatures() {
        int[] flat = terrain().landingSite(60, 200);
        go(flat[0] + 0.5, terrain().height(flat[0], flat[1]) + 1, flat[1] + 0.5);
        clear();
        context.getInput().lookAt(0, 14);
        for (int i = 0; i < 3; i++) {
            int k = i;
            put(SIEntities.MOON_HARE, (i - 1) * 1.7, 5.2 + i % 2, h -> h.hide(k > 0));
        }
        context.waitTicks(30);
        shot("hare_hidden");
        server((p, level) -> level.getEntitiesOfClass(MoonHare.class, p.getBoundingBox().inflate(20)).forEach(h -> {
            if (h.hidden()) {
                h.hurtServer(level, level.damageSources().generic(), 0.5f);
            }
        }));
        context.waitTicks(7);
        shot("hare_leap");
        server((p, level) -> level.getEntitiesOfClass(MoonHare.class, p.getBoundingBox().inflate(40)).forEach(h -> {
            h.tame(p);
            h.setOrderedToSit(true);
            h.setDeltaMovement(Vec3.ZERO);
            h.teleportTo(p.getX() + (h.getId() % 3 - 1) * 1.1, p.getY() + 0.1, p.getZ() + 2.6);
        }));
        context.waitTicks(45);
        shot("hare_tame");
        clear();
        put(SIEntities.GLASS_CRAB, 0.5, 6, c -> {
        });
        context.waitTicks(26);
        shot("crab_1");
        context.waitTicks(22);
        shot("crab_2");
        server((p, level) -> level.getEntitiesOfClass(GlassCrab.class, p.getBoundingBox().inflate(40)).forEach(c -> {
            c.teleportTo(p.getX(), p.getY(), p.getZ() + 2);
            c.hurtServer(level, level.damageSources().playerAttack(p), 100);
        }));
        context.waitTicks(12);
        shot("crab_dead");
        clear();
        put(SIEntities.HOLLOW_SUIT, -1, 7, c -> {
        });
        put(SIEntities.HOLLOW_SUIT, 1.5, 5, c -> c.setNoAi(true));
        context.waitTicks(24);
        shot("suit_walks");
        server((p, level) -> level.getEntitiesOfClass(HollowSuit.class, p.getBoundingBox().inflate(40)).forEach(c -> {
            c.setNoAi(false);
            c.hurtServer(level, level.damageSources().playerAttack(p), 17);
        }));
        context.waitTicks(16);
        shot("suit_loose_1");
        context.waitTicks(20);
        shot("suit_loose_2");
        check(world.getServer().computeOnServer(s -> s.getLevel(Places.MOON).getEntitiesOfClass(HollowSuit.class, s.getPlayerList().getPlayers().getFirst().getBoundingBox().inflate(60)).stream().anyMatch(c -> c.loose() > 0)), "no suit flies about");
        clear();
        server((p, level) -> {
            p.setHealth(20);
            p.setAttached(Life.TYPE, Life.FINE);
        });
    }

    private void ground() {
        MoonTerrain t = terrain();
        int[] pit = null, tube = null;
        for (int r = 0; r < 4000 && (pit == null || tube == null); r += 5) {
            for (int k = 0; k < 24; k++) {
                int x = (int) (r * Math.cos(k * Math.PI / 12)), z = (int) (r * Math.sin(k * Math.PI / 12));
                pit = pit == null && t.pit(x, z) != null && t.pit(x, z)[1] < 0.5 ? new int[]{x, z} : pit;
                tube = tube == null && t.skylight(x, z) ? new int[]{x, z} : tube;
            }
        }
        check(pit != null && tube != null, "no pit or no open tunnel");
        go(pit[0] + 0.5, t.surface(pit[0], pit[1]) + 14, pit[1] + 0.5);
        server((p, level) -> {
            p.setGameMode(GameType.CREATIVE);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
        });
        int[] at = pit;
        server((p, level) -> p.teleportTo(at[0] + 18.5, t.surface(at[0], at[1]) + 14, at[1] + 0.5));
        context.getInput().lookAt(90, 48);
        context.waitTicks(20);
        shot("moon_pit");
        double floor = t.pit(pit[0], pit[1])[0] + 1;
        server((p, level) -> {
            p.teleportTo(at[0] + 0.5, floor + 0.2, at[1] + 0.5);
            for (int i = -9; i <= 9; i += 6) {
                level.setBlockAndUpdate(BlockPos.containing(at[0] + i, floor, at[1] - 6), Blocks.LANTERN.defaultBlockState());
                level.setBlockAndUpdate(BlockPos.containing(at[0] + i, floor, at[1] + 6), Blocks.LANTERN.defaultBlockState());
            }
        });
        context.getInput().lookAt(150, 8);
        context.waitTicks(40);
        shot("moon_pit_floor");
        int[] in = t.tube(tube[0], tube[1]), there = tube;
        go(tube[0] + 0.5, in[0] + 0.2, tube[1] + 0.5);
        context.getInput().lookAt(30, 5);
        context.waitTicks(40);
        shot("moon_tube");
        server((p, level) -> p.setAttached(Life.TYPE, Life.FINE));
        StellarIndustries.LOGGER.info("MACHINE pit {} {}, tunnel {} {}, life {}", at[0], at[1], there[0], there[1], life());
    }

    /** A room with a sealer and an airlock: air inside, visor up, and the door opens for whoever comes. */
    private void house() {
        MoonTerrain t = terrain();
        int[] flat = t.landingSite(120, 40);
        int y = t.height(flat[0], flat[1]) + 1;
        go(flat[0] + 0.5, y + 6, flat[1] + 0.5);
        BlockPos o = new BlockPos(flat[0], y, flat[1]);
        server((p, level) -> {
            for (BlockPos b : BlockPos.betweenClosed(o.offset(-4, -1, -4), o.offset(4, 5, 14))) {
                int x = b.getX() - o.getX(), h = b.getY() - o.getY(), z = b.getZ() - o.getZ();
                boolean shell = z <= 4 && (Math.abs(x) == 4 || Math.abs(z) == 4 || h == -1 || h == 5);
                boolean ring = z == 4 && Math.abs(x) <= 2 && h >= -1 && h <= 3;
                level.setBlockAndUpdate(b, ring ? Math.abs(x) == 2 || h == -1 || h == 3 ? (x == 2 && h == 1 ? SIBlocks.AIRLOCK_CONTROLLER : SIBlocks.AIRLOCK_FRAME).defaultBlockState() : Blocks.AIR.defaultBlockState()
                        : shell ? (h == 5 ? Blocks.GLASS : SIBlocks.ALUMINUM_BLOCK).defaultBlockState() : h == -1 ? SIBlocks.MOON_DUST.defaultBlockState() : Blocks.AIR.defaultBlockState());
            }
            level.setBlockAndUpdate(o.offset(-2, 0, -2), SIMachines.OXYGEN_SEALER.defaultBlockState());
            level.setBlockAndUpdate(o.offset(2, 0, -2), Blocks.LANTERN.defaultBlockState());
            MachineEntity m = (MachineEntity) level.getBlockEntity(o.offset(-2, 0, -2));
            m.power.set(m.power.capacity());
            m.tanks.getFirst().put(SIFluids.LIQUID_OXYGEN, 8000);
            p.setAttached(Life.TYPE, Life.FINE);
            p.teleportTo(o.getX() + 0.5, o.getY(), o.getZ() + 11.5);
            p.setGameMode(GameType.SURVIVAL);
        });
        context.getInput().lookAt(180, 5);
        context.waitTicks(50);
        shot("airlock_closed");
        server((p, level) -> p.teleportTo(o.getX() + 0.5, o.getY(), o.getZ() + 6.6));
        context.waitTicks(9);
        shot("airlock_opening");
        context.waitTicks(12);
        shot("airlock_open");
        server((p, level) -> p.teleportTo(o.getX() + 0.5, o.getY(), o.getZ() - 1.5));
        for (int i = 0; i < 40 && life().outside(); i++) {
            server((p, level) -> {
                MachineEntity m = (MachineEntity) level.getBlockEntity(o.offset(-2, 0, -2));
                m.power.set(m.power.capacity());
            });
            context.waitTicks(10);
        }
        check(!life().outside(), "no air in the house: " + life() + ", " + world.getServer().computeOnServer(s -> {
            ServerLevel moon = s.getLevel(Places.MOON);
            MachineEntity m = (MachineEntity) moon.getBlockEntity(o.offset(-2, 0, -2));
            return m.state() + " note " + m.note + " " + m.a + " " + m.b + " " + m.c + " filled " + Air.of(moon).filled(o);
        }));
        context.getInput().lookAt(0, 5);
        context.waitTicks(30);
        shot("house_inside");
        camera(CameraType.THIRD_PERSON_FRONT);
        context.waitTicks(6);
        shot("house_visor_up");
        camera(CameraType.FIRST_PERSON);
    }

    /** Stuck without a ship: one is sent. */
    private void help() {
        int[] flat = terrain().landingSite(-150, -60);
        go(flat[0] + 0.5, terrain().height(flat[0], flat[1]) + 1, flat[1] + 0.5);
        server((p, level) -> {
            ItemStack beacon = new ItemStack(SIItems.RESCUE_BEACON);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, beacon);
            beacon.use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
        });
        Vec3 where = world.getServer().computeOnServer(s -> {
            ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
            return p.level().getEntitiesOfClass(RocketEntity.class, p.getBoundingBox().inflate(100, 1200, 100)).getFirst().base().subtract(p.position());
        });
        context.getInput().lookAt((float) Math.toDegrees(Math.atan2(-where.x, where.z)), -25);
        context.waitTicks(150);
        shot("rescue_1");
        context.waitFor(c -> c.level.getEntitiesOfClass(RocketEntity.class, c.player.getBoundingBox().inflate(60)).stream().anyMatch(r -> !r.flying()), 1200);
        context.waitTicks(30);
        context.getInput().lookAt((float) Math.toDegrees(Math.atan2(-where.x, where.z)), -5);
        context.waitTicks(3);
        shot("rescue_2");
        check(world.getServer().computeOnServer(s -> {
            ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
            return p.getMainHandItem().isEmpty() && p.level().getEntitiesOfClass(RocketEntity.class, p.getBoundingBox().inflate(60)).getFirst().check().canGo();
        }), "the ship that came cannot fly home");
    }

    private static void check(boolean ok, String otherwise) {
        if (!ok) {
            throw new AssertionError(otherwise);
        }
    }
}
