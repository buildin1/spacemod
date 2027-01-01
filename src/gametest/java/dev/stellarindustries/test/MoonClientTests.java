package dev.stellarindustries.test;

import net.minecraft.world.item.Items;
import net.minecraft.core.registries.BuiltInRegistries;
import dev.stellarindustries.journal.Journal;
import dev.stellarindustries.client.journal.JournalScreen;
import java.util.function.Predicate;
import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.InteractionHand;
import dev.stellarindustries.boss.CrabKing;
import dev.stellarindustries.boss.Boss;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.air.Air;
import dev.stellarindustries.client.map.StarMapScreen;
import dev.stellarindustries.core.world.BasePlan;
import dev.stellarindustries.core.world.DungeonPlan;
import dev.stellarindustries.core.world.MoonTerrain;
import dev.stellarindustries.creature.GlassCrab;
import dev.stellarindustries.creature.HollowSuit;
import dev.stellarindustries.creature.MoonHare;
import dev.stellarindustries.flight.CarrierEntity;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.life.Gear;
import dev.stellarindustries.life.GearSlots;
import dev.stellarindustries.life.Life;
import dev.stellarindustries.machine.MachineEntity;
import dev.stellarindustries.registry.SIBlocks;
import dev.stellarindustries.registry.SIEntities;
import dev.stellarindustries.registry.SIFluids;
import dev.stellarindustries.registry.SIItems;
import dev.stellarindustries.registry.SIMachines;
import dev.stellarindustries.world.LaunchPadBlock;
import dev.stellarindustries.world.MoonBase;
import dev.stellarindustries.world.MoonGenerator;
import dev.stellarindustries.world.Places;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.CreativeModeTab;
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
    private final List<String> wrong = new java.util.ArrayList<>();
    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private BlockPos yard = BlockPos.ZERO;
    private DungeonPlan halls;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (java.util.Set.of("flight", "sky", "items", "orbit").contains(String.valueOf(System.getenv("STELLAR_TESTS")))) {
            return;
        }
        this.context = context;
        try (TestSingleplayerContext w = context.worldBuilder().adjustSettings(c -> c.setGenerateStructures(true)).create()) {
            world = w;
            w.getConnection().waitForChunksRender();
            w.getServer().runOnServer(LifeTests::moonGround);
            w.getServer().runOnServer(LifeTests::danger);
            if ("base".equals(System.getenv("STELLAR_TESTS"))) {
                suit();
                base();
            } else {
                journal();
                carrier();
                suit();
                creatures();
                ground();
                base();
                house();
                help();
            }
        }
        if (!wrong.isEmpty()) {
            throw new AssertionError(wrong.size() + " wrong: " + String.join("; ", wrong));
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

    /** The logbook: the card at the edge, a step that is done by having something, and its pages. */
    private void journal() {
        server((p, level) -> {
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().add(new ItemStack(BuiltInRegistries.ITEM.getValue(StellarIndustries.id("raw_tin")), 3));
        });
        context.waitTicks(50);
        shot("log_card_done");
        check(world.getServer().computeOnServer(s -> Journal.of(s.getPlayerList().getPlayers().getFirst()).done()).equals(List.of("stellar_industries:leaving_home/tin")), "tin was found, and the log says something else");
        check(world.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().countItem(Items.BREAD)) == 6, "no bread for the tin");
        context.waitTicks(130);
        shot("log_card_next");
        context.setScreen(JournalScreen::new);
        context.waitTicks(12);
        shot("log_opens");
        context.waitTicks(60);
        shot("log_chapter_1");
        context.runOnClient(c -> ((JournalScreen) c.gui.screen()).turnTo(0, 12));
        context.waitTicks(70);
        shot("log_rocket");
        context.runOnClient(c -> ((JournalScreen) c.gui.screen()).turnTo(9, 6));
        context.waitTicks(90);
        shot("log_moon");
        context.setScreen(() -> null);
        context.waitTicks(3);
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
        bag();
        stars();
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

    /** The suit in the usual inventory: seen, taken off, put on again with a shift-click, and the same in creative mode. */
    private void bag() {
        server((p, level) -> p.setGameMode(GameType.SURVIVAL));
        context.waitTicks(3);
        context.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
        context.waitTicks(20);
        shot("window_bag");
        click(GearSlots.FIRST);
        context.waitTicks(6);
        check(world.getServer().computeOnServer(s -> Gear.of(s.getPlayerList().getPlayers().getFirst()).suit().isEmpty()), "the suit does not come off in the inventory");
        int in = context.computeOnClient(c -> c.player.inventoryMenu.slots.stream().filter(q -> q.getItem().is(SIItems.ORBITAL_SUIT)).mapToInt(q -> q.index).findFirst().orElse(-1));
        check(in >= 9, "the suit is gone, slot " + in);
        shot("window_bag_bare");
        click(in);
        context.waitTicks(6);
        check(world.getServer().computeOnServer(s -> Gear.of(s.getPlayerList().getPlayers().getFirst()).closed()), "the suit does not go on in the inventory");
        context.runOnClient(c -> c.player.closeContainer());
        context.waitFor(c -> c.gui.screen() == null, 40);
        server((p, level) -> p.setGameMode(GameType.CREATIVE));
        context.waitTicks(5);
        context.runOnClient(c -> c.gameMode.handleCreativeModeItemAdd(SIItems.OXYGEN_TANK_MEDIUM.full(), GearSlots.FIRST + Gear.RIGHT));
        context.waitTicks(5);
        check(world.getServer().computeOnServer(s -> Gear.of(s.getPlayerList().getPlayers().getFirst()).right().is(SIItems.OXYGEN_TANK_MEDIUM)), "creative mode cannot fill the slots");
        context.setScreen(() -> {
            var c = net.minecraft.client.Minecraft.getInstance();
            return new CreativeModeInventoryScreen(c.player, c.player.connection.enabledFeatures(), false);
        });
        context.waitTicks(4);
        context.runOnClient(c -> {
            try {
                var tab = CreativeModeInventoryScreen.class.getDeclaredMethod("showTab", CreativeModeTab.class);
                tab.setAccessible(true);
                tab.invoke(c.gui.screen(), BuiltInRegistries.CREATIVE_MODE_TAB.stream().filter(t -> t.getType() == CreativeModeTab.Type.INVENTORY).findFirst().orElseThrow());
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
        context.waitTicks(4);
        shot("window_creative");
        context.runOnClient(c -> c.gui.setScreen(null));
        server((p, level) -> p.setGameMode(GameType.SURVIVAL));
        context.waitTicks(5);
    }

    private void click(int slot) {
        context.runOnClient(c -> c.gameMode.handleContainerInput(c.player.inventoryMenu.containerId, slot, 0, ContainerInput.QUICK_MOVE, c.player));
    }

    /** The star map: all of it, the Earth and its moons, a planet with a ring, the other star. */
    private void stars() {
        context.setScreen(StarMapScreen::new);
        context.waitTicks(70);
        shot("map_all");
        for (String id : List.of("moon", "saturn", "europa")) {
            context.runOnClient(c -> ((StarMapScreen) c.gui.screen()).choose(id));
            context.waitTicks(60);
            shot("map_" + id);
        }
        context.runOnClient(c -> ((StarMapScreen) c.gui.screen()).travel("proxima"));
        context.waitTicks(70);
        shot("map_proxima");
        context.runOnClient(c -> c.gui.setScreen(null));
        context.waitTicks(3);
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

    /** The old base: from above, inside with air, and what happens to somebody at the wrong door. */
    private void base() {
        BlockPos at = world.getServer().computeOnServer(s -> {
            ServerLevel moon = s.getLevel(Places.MOON);
            var found = moon.getChunkSource().getGenerator().findNearestMapStructure(moon, HolderSet.direct(moon.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(MoonBase.KEY)), BlockPos.ZERO, 60, false);
            return found == null ? null : found.getFirst();
        });
        check(at != null, "no old base within sixty regions");
        BlockPos o = world.getServer().computeOnServer(s -> {
            ServerLevel moon = s.getLevel(Places.MOON);
            for (var start : moon.getChunk(at.getX() >> 4, at.getZ() >> 4).getAllStarts().values()) {
                if (start.getPieces().getFirst() instanceof MoonBase.Piece piece) {
                    halls = piece.halls();
                    return piece.corner();
                }
            }
            return at;
        });
        StellarIndustries.LOGGER.info("MACHINE the old base stands at {}, found at {}", o, at);
        server((p, level) -> {
            p.setGameMode(GameType.CREATIVE);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
        });
        go(o.getX() + 20.5, o.getY() + 34, o.getZ() + 88.5);
        server((p, level) -> p.getAbilities().flying = true);
        context.getInput().lookAt(180, 34);
        context.waitTicks(30);
        shot("base_above");
        server((p, level) -> p.teleportTo(o.getX() + 20.5, o.getY() + 2, o.getZ() + 70.5));
        context.getInput().lookAt(180, 0);
        context.waitTicks(10);
        shot("base_front");
        server((p, level) -> {
            p.teleportTo(o.getX() + 7.5, o.getY() + 1, o.getZ() + 47.5);
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
        });
        context.waitTicks(160);
        context.getInput().lookAt(180, 14);
        shot("base_greenhouse");
        check(world.getServer().computeOnServer(s -> Air.of(s.getLevel(Places.MOON)).filled(o.offset(7, 1, 42))), "no air in the old greenhouse");
        server((p, level) -> p.teleportTo(o.getX() + 20.5, o.getY() + 1, o.getZ() + 48.2));
        context.waitTicks(60);
        context.getInput().lookAt(180, 4);
        shot("base_command");
        server((p, level) -> p.teleportTo(o.getX() + 33, o.getY() + 1, o.getZ() + 40.5));
        context.waitTicks(100);
        check(world.getServer().computeOnServer(s -> Air.of(s.getLevel(Places.MOON)).filled(o.offset(33, 1, 42))), "no air in the old laboratory");
        server((p, level) -> {
            p.setGameMode(GameType.SURVIVAL);
            p.teleportTo(o.getX() + 33, o.getY() + 1, o.getZ() + 48.2); // before the door to the workshop, which has no roof
        });
        context.getInput().lookAt(0, 5);
        double[] far = {0};
        for (int i = 0; i < 60; i++) {
            context.waitTick();
            far[0] = Math.max(far[0], context.computeOnClient(c -> c.player.getZ()) - o.getZ());
            if (i == 14) {
                shot("base_wrong_door");
            }
            if (i % 4 == 0) {
                StellarIndustries.LOGGER.info("MACHINE the laboratory: {}", (Object) world.getServer().computeOnServer(s -> {
                    ServerLevel moon = s.getLevel(Places.MOON);
                    MachineEntity m = (MachineEntity) moon.getBlockEntity(o.offset(38, 1, 37));
                    ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
                    return m.state() + " note " + m.note + " " + m.a + " " + m.b + " " + m.c + ", door " + moon.getBlockState(o.offset(33, 1, 50)) + ", speed " + p.getDeltaMovement() + " at " + p.position();
                }));
            }
        }
        StellarIndustries.LOGGER.info("MACHINE the air took somebody from 48.2 to {}", far[0]);
        check(far[0] > 50.5, "nobody was carried off, only to " + far[0]);
        // the king must stay, so no clearing here
        server((p, level) -> {
            p.setHealth(20);
            p.setAttached(Life.TYPE, Life.FINE);
        });
        halls(o);
        king(o);
    }

    /** Down the shaft and through one room of each kind, to the card and the gate. */
    private void halls(BlockPos o) {
        int floor = DungeonPlan.FLOOR + 1;
        server((p, level) -> {
            p.setGameMode(GameType.CREATIVE);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.teleportTo(o.getX() + 20.5, o.getY() + 7, o.getZ() + 32.5);
        });
        context.getInput().lookAt(180, 14);
        context.waitTicks(20);
        shot("hall_tower");
        server((p, level) -> p.teleportTo(o.getX() + 20.5, o.getY() - 6, o.getZ() + 17.9));
        context.getInput().lookAt(180, 50);
        context.waitTicks(20);
        shot("hall_shaft");
        Set<DungeonPlan.Kind> seen = new java.util.HashSet<>();
        for (DungeonPlan.Room r : halls.rooms()) {
            if (seen.add(r.kind())) {
                server((p, level) -> p.teleportTo(o.getX() + r.x() + 4.5, o.getY() + floor + 0.1, o.getZ() + r.z() - 1.2));
                context.getInput().lookAt(62, 12);
                context.waitTicks(r.kind().air ? 130 : 30);
                shot("hall_" + r.kind().name().toLowerCase(java.util.Locale.ROOT));
                if (r.kind().air) {
                    check(world.getServer().computeOnServer(s -> Air.of(s.getLevel(Places.MOON)).filled(o.offset(r.x(), floor + 1, r.z() + 1))), "no air in " + r);
                }
            }
        }
        DungeonPlan.Room watch = halls.rooms().stream().filter(r -> r.kind() == DungeonPlan.Kind.CONTROL).findFirst().orElseThrow();
        server((p, level) -> {
            BlockPos desk = o.offset(watch.x(), floor, watch.z());
            check(level.getBlockState(desk).is(SIBlocks.CARD_DESK), "no card in the control room, but " + level.getBlockState(desk));
            use(p, level, desk);
            check(p.getInventory().countItem(SIItems.GATE_CARD) == 1, "the desk gives no card");
            p.teleportTo(o.getX() + 20.5, o.getY() + floor + 0.1, o.getZ() + 84.2);
        });
        context.getInput().lookAt(0, -4);
        context.waitTicks(30);
        shot("hall_gate");
        BlockPos gate = o.offset(20, floor, 86);
        server((p, level) -> {
            check(level.getBlockState(gate).is(SIBlocks.BASE_GATE), "no gate, but " + level.getBlockState(gate));
            use(p, level, gate);
        });
        context.waitTicks(26);
        shot("hall_gate_opens");
        context.waitTicks(40);
        check(world.getServer().computeOnServer(s -> s.getLevel(Places.MOON).getBlockState(gate.above(5)).isAir()), "the gate stays shut");
        server((p, level) -> {
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            p.setGameMode(GameType.SURVIVAL);
        });
    }

    private static void use(ServerPlayer p, ServerLevel level, BlockPos at) {
        level.getBlockState(at).useWithoutItem(level, p, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(at), net.minecraft.core.Direction.NORTH, at, false));
    }

    /** The king in its cave: every move once, the fall through the thin roof, its end and what it leaves. */
    private void king(BlockPos corner) {
        BlockPos o = corner.offset(DungeonPlan.KING_X - BasePlan.RING_X, DungeonPlan.FLOOR, DungeonPlan.KING_Z - BasePlan.RING_Z); // the cave is laid out like the yard above
        BlockPos home = o.offset(BasePlan.RING_X, 1, BasePlan.RING_Z);
        yard = home;
        double[] crust = BasePlan.crusts()[0];
        server((p, level) -> {
            p.teleportTo(o.getX() + 20.5, o.getY() + 1, o.getZ() + 1.5);
            p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100000, 4));
        });
        context.getInput().lookAt(0, 0);
        context.waitTicks(30);
        shot("king_sleeps");
        check(king(k -> k.move() == CrabKing.SLEEP && k.home().equals(home)), "no sleeping king at " + home);
        server((p, level) -> p.teleportTo(o.getX() + 20.5, o.getY() + 1, o.getZ() + 6.5));
        context.waitTicks(44);
        shot("king_wakes");
        check(king(k -> k.move() == CrabKing.WAKE), "the king sleeps on");
        context.waitTicks(40);
        // on solid ground first
        act(CrabKing.SLAM);
        context.waitTicks(18);
        shot("king_slam_1");
        context.waitTicks(18);
        shot("king_slam_2");
        context.waitTicks(20);
        shot("king_slam_3");
        server((p, level) -> p.teleportTo(o.getX() + 20.5, o.getY() + 1, o.getZ() + 4.5));
        act(CrabKing.SWEEP);
        context.waitTicks(22);
        shot("king_sweep_1");
        context.waitTicks(12);
        shot("king_sweep_2");
        act(CrabKing.LAMPS);
        context.waitTicks(58);
        shot("king_lamps_1");
        context.waitTicks(40);
        shot("king_lamps_2");
        act(CrabKing.CALL);
        context.waitTicks(26);
        shot("king_calls_1");
        context.waitTicks(20);
        shot("king_calls_2");
        double before = world.getServer().computeOnServer(s -> (double) kings(s.getLevel(Places.MOON)).getFirst().getHealth());
        server((p, level) -> kings(level).getFirst().hurtServer(level, level.damageSources().playerAttack(p), 10));
        double shell = before - world.getServer().computeOnServer(s -> (double) kings(s.getLevel(Places.MOON)).getFirst().getHealth());
        check(shell < 1.5, "the shell lets " + shell + " through");
        // and now where it is hollow
        server((p, level) -> {
            level.getEntitiesOfClass(HollowSuit.class, p.getBoundingBox().inflate(40)).forEach(Entity::discard);
            p.teleportTo(o.getX() + crust[0], o.getY() + 1, o.getZ() + crust[1]);
        });
        act(CrabKing.SLAM);
        context.waitTicks(24);
        server((p, level) -> p.teleportTo(o.getX() + crust[0] - 2, o.getY() + 1, o.getZ() + crust[1] + 9));
        context.getInput().lookAt(190, 12);
        context.waitTicks(30);
        shot("king_falls_1");
        context.waitTicks(50);
        shot("king_falls_2");
        check(king(CrabKing::open), "the king did not fall");
        server((p, level) -> kings(level).getFirst().hurtServer(level, level.damageSources().playerAttack(p), 40));
        double open = before - shell - world.getServer().computeOnServer(s -> (double) kings(s.getLevel(Places.MOON)).getFirst().getHealth());
        check(open > 25, "open, but only " + open + " got through");
        server((p, level) -> kings(level).getFirst().setHealth(100));
        context.waitTicks(150);
        shot("king_climbs");
        context.waitTicks(46);
        check(king(k -> k.phase() == 1), "no second phase");
        shot("king_breaks");
        context.waitTicks(60);
        server((p, level) -> kings(level).getFirst().hurtServer(level, level.damageSources().genericKill(), 10000));
        context.waitTicks(30);
        shot("king_dies_1");
        context.waitTicks(45);
        shot("king_dies_2");
        context.waitTicks(50);
        shot("king_gifts");
        check(world.getServer().computeOnServer(s -> kings(s.getLevel(Places.MOON)).isEmpty()), "the king does not go");
        check(world.getServer().computeOnServer(s -> s.getLevel(Places.MOON).getEntitiesOfClass(ItemEntity.class, new AABB(home).inflate(30)).stream().map(i -> i.getItem().getItem()).filter(i -> i == SIItems.SEPARATION_BLUEPRINT || i == SIItems.CRAB_BEARING || i == SIItems.CRAB_RELIC_CASE).count()
                + s.getPlayerList().getPlayers().getFirst().getInventory().countItem(SIItems.CRAB_RELIC_CASE) * 3L) >= 3, "the king leaves nothing");
        context.waitTicks(60);
        BlockPos seal = corner.offset(DungeonPlan.KING_X, DungeonPlan.FLOOR + 1, DungeonPlan.VAULT_Z - 7);
        check(world.getServer().computeOnServer(s -> s.getLevel(Places.MOON).getBlockState(seal).isAir() && s.getLevel(Places.MOON).getBlockState(seal.offset(0, 9, 6)).is(Blocks.LADDER)), "the vault stays shut");
        server((p, level) -> p.teleportTo(seal.getX() + 0.5, seal.getY(), seal.getZ() - 0.5));
        context.getInput().lookAt(0, 6);
        context.waitTicks(20);
        shot("hall_vault");
        server((p, level) -> p.teleportTo(o.getX() + 20.5, o.getY() + 1, o.getZ() + 4.5)); // where there is room to jump
        context.waitTicks(20);
        relics();
        clear();
        server((p, level) -> {
            p.removeAllEffects();
            p.setHealth(20);
        });
    }

    /** Opens the case, takes the middle one and jumps with it. */
    private void relics() {
        server((p, level) -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SIItems.CRAB_RELIC_CASE)));
        context.waitTicks(3);
        server((p, level) -> {
            p.getMainHandItem().use(level, p, InteractionHand.MAIN_HAND);
        });
        context.waitTicks(12);
        shot("relic_1");
        context.waitTicks(30);
        shot("relic_2");
        context.runOnClient(c -> c.gameMode.handleInventoryButtonClick(c.player.containerMenu.containerId, 1));
        context.waitTicks(6);
        check(world.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().countItem(SIItems.BLINK_THRUSTER)) == 1, "the chosen one is not there");
        double[] went = {0};
        server((p, level) -> {
            p.teleportTo(p.getX(), p.getY() + 5, p.getZ());
            p.setOnGround(false);
            p.setXRot(-30);
            double y = p.getY();
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SIItems.BLINK_THRUSTER));
            p.getMainHandItem().use(level, p, InteractionHand.MAIN_HAND);
            went[0] = p.getY() - y;
        });
        check(went[0] > 2, "blinked only " + went[0]);
        context.waitTicks(3);
        shot("relic_blink");
        context.waitTicks(40);
    }

    private static List<CrabKing> kings(ServerLevel level) {
        return level.getEntitiesOfClass(CrabKing.class, level.players().getFirst().getBoundingBox().inflate(60));
    }

    private boolean king(Predicate<CrabKing> is) {
        return world.getServer().computeOnServer(s -> kings(s.getLevel(Places.MOON)).stream().anyMatch(is));
    }

    private void act(Boss.Move move) {
        server((p, level) -> {
            p.setHealth(20);
            if (kings(level).isEmpty()) { // wrong, and said so already, but the rest can still be looked at
                CrabKing k = dev.stellarindustries.registry.SIEntities.CRAB_KING.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                k.snapTo(yard.getX() + 0.5, yard.getY(), yard.getZ() + 0.5, 0, 0);
                k.home(yard);
                level.addFreshEntity(k);
            }
            kings(level).getFirst().start(move);
        });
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

    /** One run takes long, so it goes on after a fault and names all of them at the end. */
    private void check(boolean ok, String otherwise) {
        if (!ok) {
            StellarIndustries.LOGGER.error("WRONG {}", otherwise);
            wrong.add(otherwise);
        }
    }
}
