package dev.stellarindustries.test;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.air.Air;
import dev.stellarindustries.air.BottleItem;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.machine.Lines;
import dev.stellarindustries.machine.MachineEntity;
import dev.stellarindustries.machine.MachineLogic.State;
import dev.stellarindustries.machine.MachineRecipe;
import dev.stellarindustries.machine.Machines;
import dev.stellarindustries.registry.SIBlocks;
import dev.stellarindustries.registry.SIEntities;
import dev.stellarindustries.registry.SIFluids;
import dev.stellarindustries.registry.SIItems;
import dev.stellarindustries.registry.SIMachines;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** Power, pipes, machines, air and the rocket on the pad, all in a real world. */
public final class MachineTests {
    private static MachineEntity put(GameTestHelper h, int x, int y, int z, Block block) {
        BlockPos p = new BlockPos(x, y, z);
        h.setBlock(p, block);
        return h.getBlockEntity(p, MachineEntity.class);
    }

    /** Always enough power, for tests about something else. */
    private static void feed(GameTestHelper h, MachineEntity... all) {
        h.onEachTick(() -> {
            for (MachineEntity m : all) {
                m.power.set(m.power.capacity());
            }
        });
    }

    /** Fills the slots with what a recipe asks for, eight times over where that fits. */
    static void fill(ServerLevel level, MachineEntity m, String recipe) {
        for (RecipeHolder<?> held : level.recipeAccess().getRecipes()) {
            if (held.id().identifier().equals(StellarIndustries.id(recipe)) && held.value() instanceof MachineRecipe r) {
                for (int i = 0; i < r.items().size(); i++) {
                    ItemStack s = new ItemStack(r.items().get(i).item().items().findFirst().orElseThrow());
                    m.setItem(i, s.copyWithCount(Math.min(s.getMaxStackSize(), r.items().get(i).count() * 8)));
                }
                return;
            }
        }
        throw new AssertionError("no recipe " + recipe);
    }

    private static Item item(String name) {
        Item i = BuiltInRegistries.ITEM.getValue(StellarIndustries.id(name));
        if (i == Items.AIR) {
            throw new IllegalStateException("No item " + name);
        }
        return i;
    }

    private static ItemStack stack(String name, int n) {
        return new ItemStack(item(name), n);
    }

    /** Coal in at one end of a wire, plates out at the other. */
    @GameTest(maxTicks = 400)
    public void powerAndWork(GameTestHelper h) {
        MachineEntity coal = put(h, 0, 1, 0, SIMachines.COAL_GENERATOR);
        for (int x = 1; x <= 4; x++) {
            h.setBlock(x, 1, 0, SIBlocks.ALUMINUM_WIRE);
        }
        MachineEntity press = put(h, 5, 1, 0, SIMachines.ELECTRIC_PRESS), battery = put(h, 3, 2, 0, SIMachines.BATTERY_BOX);
        coal.setItem(0, new ItemStack(Items.COAL));
        press.setItem(0, stack("steel_ingot", 3));
        h.succeedWhen(() -> {
            h.assertTrue(press.getItem(1).is(item("steel_plate")) && press.getItem(1).getCount() == 3, "three plates, but there is " + press.getItem(1) + ", " + press.state() + ", power " + press.power.stored());
            h.assertTrue(press.getItem(0).isEmpty(), "ingots used up");
            h.assertTrue(coal.getItem(0).isEmpty(), "coal burnt");
            h.assertTrue(battery.power.stored() > 0, "what is left over goes into the battery");
            h.assertTrue(Lines.of(h.getLevel()).length(h.absolutePos(new BlockPos(2, 1, 0))) == 4, "one line of four pieces");
        });
    }

    /** A line that is cut carries nothing, and mended it does again. */
    @GameTest(maxTicks = 200)
    public void cutWire(GameTestHelper h) {
        MachineEntity from = put(h, 0, 1, 0, SIMachines.BATTERY_BOX), to = put(h, 4, 1, 0, SIMachines.CRUSHER);
        for (int x = 1; x <= 3; x++) {
            h.setBlock(x, 1, 0, SIBlocks.ALUMINUM_WIRE);
        }
        from.power.set(100_000);
        long[] at = new long[2];
        h.startSequence().thenExecuteAfter(10, () -> {
            h.assertTrue(to.power.stored() > 0, "power arrives");
            h.setBlock(2, 1, 0, Blocks.AIR);
        }).thenExecuteAfter(2, () -> at[0] = to.power.stored()).thenExecuteAfter(10, () -> {
            h.assertTrue(to.power.stored() == at[0], "nothing through a cut wire");
            h.setBlock(2, 1, 0, SIBlocks.ALUMINUM_WIRE);
        }).thenExecuteAfter(10, () -> h.assertTrue(to.power.stored() > at[0], "and again when it is mended")).thenSucceed();
    }

    /** Hoppers feed a machine from above and empty it from below. */
    @GameTest(maxTicks = 500)
    public void hoppers(GameTestHelper h) {
        h.setBlock(1, 1, 1, Blocks.HOPPER);
        MachineEntity crusher = put(h, 1, 2, 1, SIMachines.CRUSHER);
        h.setBlock(1, 3, 1, Blocks.HOPPER);
        feed(h, crusher);
        h.getBlockEntity(new BlockPos(1, 3, 1), HopperBlockEntity.class).setItem(0, new ItemStack(Items.RAW_IRON, 2));
        HopperBlockEntity below = h.getBlockEntity(new BlockPos(1, 1, 1), HopperBlockEntity.class);
        h.succeedWhen(() -> h.assertTrue(below.getItem(0).is(item("iron_dust")) && below.getItem(0).getCount() == 4, "four heaps of crushed iron below, but there is " + below.getItem(0) + ", " + crusher.state()));
    }

    /** No power needed, only a hand. */
    @GameTest(maxTicks = 200)
    public void handPress(GameTestHelper h) {
        MachineEntity press = put(h, 1, 1, 1, SIMachines.HAND_PRESS);
        press.setItem(0, stack("aluminum_ingot", 2));
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        h.onEachTick(() -> {
            if (h.getTick() % 12 == 0 && h.getTick() < 70) {
                h.useBlock(new BlockPos(1, 1, 1), p);
            }
        });
        h.succeedWhen(() -> h.assertTrue(press.getItem(1).is(item("aluminum_plate")), "a plate after five pulls, but it is at " + press.progress));
    }

    /** Oil into the refinery, fuel through a pipe into a tank, and out of its bottom into another. */
    @GameTest(maxTicks = 700)
    public void oilAndPipes(GameTestHelper h) {
        MachineEntity refinery = put(h, 0, 2, 0, SIMachines.REFINERY);
        feed(h, refinery);
        refinery.setItem(0, new ItemStack(item("crude_oil_bucket")));
        for (int x = 1; x <= 3; x++) {
            h.setBlock(x, 2, 0, SIBlocks.FLUID_PIPE);
        }
        MachineEntity tank = put(h, 4, 2, 0, SIMachines.FLUID_TANK), lower = put(h, 4, 1, 0, SIMachines.FLUID_TANK);
        h.succeedWhen(() -> {
            h.assertTrue(refinery.getItem(0).is(Items.BUCKET), "an empty bucket is left");
            h.assertTrue(lower.tanks.getFirst().fluid() == SIFluids.ROCKET_FUEL && lower.tanks.getFirst().level() == 800,
                    "800 of fuel in the lower tank, but there is " + lower.tanks.getFirst().level() + " and above " + tank.tanks.getFirst().level() + ", refinery " + refinery.state());
        });
    }

    /** Water becomes oxygen, and the oxygen ends in a bottle. */
    @GameTest(maxTicks = 900)
    public void waterToBottle(GameTestHelper h) {
        MachineEntity split = put(h, 0, 1, 0, SIMachines.ELECTROLYZER);
        feed(h, split);
        split.tanks.getFirst().put(Fluids.WATER, 1000);
        h.setBlock(1, 1, 0, SIBlocks.FLUID_PIPE);
        MachineEntity bottles = put(h, 2, 1, 0, SIMachines.OXYGEN_COMPRESSOR);
        feed(h, bottles);
        bottles.setItem(0, new ItemStack(SIItems.OXYGEN_TANK_SMALL));
        h.succeedWhen(() -> h.assertTrue(BottleItem.level(bottles.getItem(1)) == 600, "a full bottle, but " + BottleItem.level(bottles.getItem(0)) + " and " + bottles.getItem(1) + ", " + bottles.state() + ", " + split.state()));
    }

    /** Leaves give oxygen. */
    @GameTest(maxTicks = 300)
    public void leavesGiveOxygen(GameTestHelper h) {
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                h.setBlock(x, 3, z, Blocks.OAK_LEAVES);
            }
        }
        MachineEntity collector = put(h, 2, 1, 2, SIMachines.OXYGEN_COLLECTOR);
        feed(h, collector);
        h.succeedWhen(() -> h.assertTrue(collector.tanks.getFirst().level() >= 100 && collector.a > 10, "oxygen from the leaves, but " + collector.tanks.getFirst().level() + " from " + collector.a));
    }

    /** A closed room is filled; a hole in it is found where it is. */
    @GameTest(maxTicks = 500, skyAccess = true)
    public void roomAndLeak(GameTestHelper h) {
        for (BlockPos p : BlockPos.betweenClosed(0, 1, 0, 6, 5, 6)) {
            boolean wall = p.getX() == 0 || p.getX() == 6 || p.getZ() == 0 || p.getZ() == 6 || p.getY() == 1 || p.getY() == 5;
            h.setBlock(p.immutable(), wall ? p.getY() == 3 ? Blocks.GLASS : Blocks.STONE : Blocks.AIR);
        }
        MachineEntity sealer = put(h, 1, 2, 1, SIMachines.OXYGEN_SEALER);
        feed(h, sealer);
        sealer.tanks.getFirst().put(SIFluids.LIQUID_OXYGEN, 4000);
        Air air = Air.of(h.getLevel());
        BlockPos inside = h.absolutePos(new BlockPos(4, 3, 4)), hole = new BlockPos(6, 4, 3);
        h.startSequence().thenWaitUntil(() -> {
            h.assertTrue(sealer.state() == State.RUNNING && sealer.a == 75, "a room of 75 places, but " + sealer.a + ", " + sealer.state() + ", note " + sealer.note);
            h.assertTrue(air.filled(inside), "air in the room");
            h.assertTrue(!air.filled(h.absolutePos(new BlockPos(7, 3, 4))), "none outside");
        }).thenExecute(() -> h.setBlock(hole, Blocks.AIR)).thenWaitUntil(() -> {
            h.assertTrue(sealer.state() == State.TROUBLE && sealer.note == Machines.N_LEAK, "the leak is noticed, " + sealer.state() + ", note " + sealer.note);
            BlockPos found = sealer.getBlockPos().offset(sealer.a, sealer.b, sealer.c);
            h.assertTrue(found.equals(h.absolutePos(hole)), "at the hole, but at " + h.relativePos(found));
            h.assertTrue(!air.filled(inside), "and the air is gone");
        }).thenExecute(() -> h.setBlock(hole, Blocks.GLASS)).thenWaitUntil(() -> h.assertTrue(air.filled(inside), "mended, it fills again")).thenSucceed();
    }

    @GameTest(maxTicks = 200)
    public void bubble(GameTestHelper h) {
        MachineEntity m = put(h, 3, 1, 3, SIMachines.OXYGEN_BUBBLER);
        feed(h, m);
        m.tanks.getFirst().put(SIFluids.LIQUID_OXYGEN, 1000);
        h.succeedWhen(() -> h.assertTrue(Air.of(h.getLevel()).filled(h.absolutePos(new BlockPos(6, 2, 3))), "air three blocks away, radius " + m.a));
    }

    /** Parts in, a rocket on the pad, fuel in the rocket. */
    @GameTest(maxTicks = 1500, skyAccess = true)
    public void rocketOnPad(GameTestHelper h) {
        for (int x = 1; x <= 3; x++) {
            for (int z = 1; z <= 3; z++) {
                h.setBlock(x, 1, z, SIBlocks.LAUNCH_PAD);
            }
        }
        MachineEntity gantry = put(h, 0, 1, 2, SIMachines.ASSEMBLY_GANTRY), pump = put(h, 4, 1, 2, SIMachines.FUEL_PUMP);
        feed(h, gantry, pump);
        pump.tanks.getFirst().put(SIFluids.ROCKET_FUEL, 8000);
        int slot = 0;
        for (String part : List.of("rocket_nose_t1", "rocket_hull_t1", "rocket_engine_t1", "basic_fins", "landing_legs")) {
            gantry.setItem(slot++, stack(part, 1));
        }
        h.startSequence().thenExecuteAfter(100, () -> {
            RocketEntity r = h.findOneEntity(SIEntities.ROCKET);
            h.assertTrue(r.built() > 0.1 && r.built() < 0.9, "half a rocket, but " + r.built() + ", " + gantry.state() + ", note " + gantry.note);
        }).thenWaitUntil(() -> {
            RocketEntity r = h.findOneEntity(SIEntities.ROCKET);
            h.assertTrue(r.built() == 1 && gantry.getItem(0).isEmpty(), "a whole rocket and the parts used up, " + r.built());
            h.assertTrue(r.fuelLevel() == RocketEntity.TANK, "full of fuel, but " + r.fuelLevel() + ", " + pump.state());
            h.assertTrue(pump.c == 7200, "a trip there and back needs 7200, but " + pump.c);
        }).thenExecute(() -> h.findOneEntity(SIEntities.ROCKET).discard()).thenSucceed();
    }

    /** What was in a machine is in it after the world is loaded again. */
    @GameTest
    public void saved(GameTestHelper h) {
        MachineEntity m = put(h, 1, 1, 1, SIMachines.ELECTROLYZER);
        m.power.set(1234);
        m.progress = 7;
        m.tanks.get(0).put(Fluids.WATER, 333);
        m.tanks.get(2).put(SIFluids.HYDROGEN, 44);
        m.setItem(0, new ItemStack(Items.BUCKET));
        var tag = m.saveWithFullMetadata(h.getLevel().registryAccess());
        MachineEntity n = (MachineEntity) net.minecraft.world.level.block.entity.BlockEntity.loadStatic(m.getBlockPos(), m.getBlockState(), tag, h.getLevel().registryAccess());
        h.assertTrue(n != null && n.power.stored() == 1234 && n.progress == 7 && n.tanks.get(0).level() == 333 && n.tanks.get(0).fluid() == Fluids.WATER
                && n.tanks.get(1).amount == 0 && n.tanks.get(2).level() == 44 && n.tanks.get(2).fluid() == SIFluids.HYDROGEN && n.getItem(0).is(Items.BUCKET), "everything is there again");
        h.succeed();
    }

    /** Two hundred machines at work. */
    @GameTest
    public void manyMachines(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        List<MachineEntity> all = new ArrayList<>();
        BlockState state = SIMachines.ELECTRIC_PRESS.defaultBlockState();
        BlockPos p = h.absolutePos(new BlockPos(1, 1, 1));
        for (int i = 0; i < 200; i++) {
            MachineEntity m = new MachineEntity(p, state);
            m.setLevel(level);
            m.power.set(16_000);
            m.setItem(0, stack("tin_ingot", 64));
            all.add(m);
        }
        @SuppressWarnings("unchecked")
        BlockEntityTicker<MachineEntity> ticker = (BlockEntityTicker<MachineEntity>) (Object) state.getTicker(level, SIMachines.ENTITY);
        long best = Long.MAX_VALUE;
        for (int round = 0; round < 12; round++) {
            long t = System.nanoTime();
            for (int k = 0; k < 20; k++) {
                all.forEach(m -> ticker.tick(level, p, state, m));
            }
            best = Math.min(best, (System.nanoTime() - t) / 20);
        }
        StellarIndustries.LOGGER.info("MACHINES 200 working machines take {} microseconds a tick", best / 1000);
        h.assertTrue(best < 5_000_000, "200 machines in 5 ms, but " + best / 1000 + " microseconds");
        h.assertTrue(all.getFirst().getItem(1).getCount() == 2, "and they do work");
        h.succeed();
    }

    /** Starting with what the usual world has, everything of ours can be made in the end. */
    @GameTest
    public void everythingCanBeMade(GameTestHelper h) {
        Set<Item> have = new HashSet<>();
        BuiltInRegistries.ITEM.forEach(i -> {
            if (BuiltInRegistries.ITEM.getKey(i).getNamespace().equals("minecraft")) {
                have.add(i);
            }
        });
        for (String found : List.of("crumbling_rock", "hot_groove", "separation_blueprint", "crab_bearing", "crab_relic_case", "magnetic_boots", "blink_thruster", "static_gloves", "lunar_mech_crab_king_spawn_egg", "raw_aluminum", "raw_tin", "raw_lead", "silica", "bauxite_ore", "deepslate_bauxite_ore", "cassiterite_ore", "deepslate_cassiterite_ore", "galena_ore", "deepslate_galena_ore", "silica_sand", "crude_oil_bucket",
                "ilmenite", "lunar_ice", "rare_earth", "helium3_dust", "ilmenite_ore", "lunar_ice_ore", "rare_earth_ore", "helium3_regolith", "moon_dust", "moon_soil", "moon_rock", "moon_basalt", "moon_fluff", "crab_glass", "suit_scrap", // from the Moon
                "base_beam", "base_cable", "base_console", "base_floor", "base_grate", "base_lamp", "base_plating", "base_rib", "base_screen", "base_stripes", "base_tank", "base_valve", "cracked_base_plating", "dead_base_lamp", "gate_card", "green_base_lamp", "red_base_lamp", "supply_crate", "supply_shelf", // out of the halls under the old base
                "rocket_fuel_bucket", "liquid_oxygen_bucket")) { // out of machines
            have.add(item(found));
        }
        Set<Item> used = new HashSet<>();
        boolean more = true;
        while (more) {
            more = false;
            for (RecipeHolder<?> held : h.getLevel().recipeAccess().getRecipes()) {
                List<Ingredient> in = new ArrayList<>();
                List<Item> out = new ArrayList<>();
                if (held.value() instanceof MachineRecipe r) {
                    r.items().forEach(i -> in.add(i.item()));
                    r.results().forEach(o -> out.add(o.item().item().value()));
                } else if (held.value() instanceof AbstractCookingRecipe r) {
                    in.add(r.input());
                    out.add(r.assemble(null).getItem());
                } else if (held.value() instanceof CraftingRecipe r && ours(held.id().identifier())) {
                    in.addAll(r.placementInfo().ingredients());
                    out.add(r.assemble(net.minecraft.world.item.crafting.CraftingInput.EMPTY).getItem());
                } else {
                    continue;
                }
                in.forEach(i -> i.items().forEach(t -> used.add(t.value())));
                if (have.contains(item("satellite_carrier"))) {
                    have.add(item("flight_data")); // it brings that back
                }
                if (in.stream().allMatch(i -> i.items().anyMatch(t -> have.contains(t.value())))) {
                    more |= have.addAll(out);
                }
            }
        }
        Set<String> missing = new TreeSet<>(), useless = new TreeSet<>();
        for (Item i : BuiltInRegistries.ITEM) {
            Identifier id = BuiltInRegistries.ITEM.getKey(i);
            if (ours(id)) {
                if (!have.contains(i) && !(i instanceof net.minecraft.world.item.SpawnEggItem) && i != dev.stellarindustries.registry.SIItems.STATION_KIT) { // stations come later
                    missing.add(id.getPath());
                }
                if (!used.contains(i) && !(i instanceof net.minecraft.world.item.SpawnEggItem) && !(i instanceof net.minecraft.world.item.BlockItem) && !(i instanceof BottleItem) && !(i instanceof net.minecraft.world.item.BucketItem)) {
                    useless.add(id.getPath());
                }
            }
        }
        StellarIndustries.LOGGER.info("RECIPES without a use so far: {}", useless);
        h.assertTrue(missing.isEmpty(), "cannot be made: " + missing);
        h.succeed();
    }

    private static boolean ours(Identifier id) {
        return id.getNamespace().equals(StellarIndustries.ID);
    }
}
