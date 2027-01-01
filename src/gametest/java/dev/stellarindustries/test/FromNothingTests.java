package dev.stellarindustries.test;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.air.BottleItem;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.machine.MachineEntity;
import dev.stellarindustries.machine.MachineRecipe;
import dev.stellarindustries.machine.MachineType;
import dev.stellarindustries.registry.SIBlocks;
import dev.stellarindustries.registry.SIEntities;
import dev.stellarindustries.registry.SIItems;
import dev.stellarindustries.registry.SIMachines;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * From what one digs up to a rocket with fuel and a suit with air, as somebody who plays would do it: every machine is made of what was made before,
 * runs on coal that was dug, and gives what the next one needs. First it is all planned, then it is all done.
 */
public final class FromNothingTests {
    /** What one finds, cuts and shears in the usual world. */
    private static final List<String> FOUND = List.of("oak_log", "cobblestone", "coal", "raw_iron", "raw_copper", "redstone", "sand", "gravel", "flint", "white_wool", "string", "leather", "dried_kelp", "sugar_cane",
            "gunpowder", "amethyst_shard", "quartz", "clay_ball", "stellar_industries:raw_aluminum", "stellar_industries:raw_tin", "stellar_industries:raw_lead", "stellar_industries:silica", "stellar_industries:crude_oil_bucket");
    /** Where the machines stand in the test, the wire runs between them. */
    private static final Map<String, BlockPos> PLACES = Map.ofEntries(Map.entry("hand_press", new BlockPos(0, 1, 0)), Map.entry("electric_press", new BlockPos(1, 1, 0)), Map.entry("electric_furnace", new BlockPos(2, 1, 0)),
            Map.entry("circuit_fabricator", new BlockPos(3, 1, 0)), Map.entry("suit_bench", new BlockPos(4, 1, 0)), Map.entry("arc_furnace", new BlockPos(5, 1, 0)), Map.entry("coal_generator", new BlockPos(6, 1, 0)),
            Map.entry("assembly_gantry", new BlockPos(2, 1, 3)), Map.entry("fuel_pump", new BlockPos(4, 1, 5)), Map.entry("refinery", new BlockPos(6, 1, 5)), Map.entry("oxygen_collector", new BlockPos(6, 1, 3)), Map.entry("oxygen_compressor", new BlockPos(5, 1, 3)));
    private static final BlockPos SECOND_COAL = new BlockPos(7, 1, 0), PAD = new BlockPos(2, 1, 5), PIPE = new BlockPos(5, 1, 5);
    private static final int OIL = 10;

    private enum Kind { BY_HAND, FURNACE, MACHINE, PLACE, LAUNCH }

    /** @param in what goes in for one time, in the order of the slots */
    private record Way(Kind kind, Identifier id, MachineRecipe.Kind machine, List<Map.Entry<Ingredient, Integer>> in, Item out, int count) {
    }

    private record Step(Way way, List<Map.Entry<Item, Integer>> in, int times) {
    }

    private record Doing(Runnable begin, java.util.function.BooleanSupplier done) {
    }

    private GameTestHelper h;
    private final Map<Item, Integer> rank = new HashMap<>(), planned = new HashMap<>(), have = new HashMap<>();
    private final Map<Item, Way> ways = new HashMap<>();
    private final Map<Item, Integer> dug = new LinkedHashMap<>();
    private final List<Step> steps = new ArrayList<>();
    private final Set<String> standing = new HashSet<>(), wanted = new HashSet<>();
    private int coalBurnt;

    @GameTest(maxTicks = 80_000, skyAccess = true)
    public void fromNothing(GameTestHelper helper) {
        h = helper;
        for (String f : FOUND) {
            rank.put(item(f), 0);
        }
        learn();
        // the plan, in the order in which somebody would want things
        take(SIBlocks.LAUNCH_PAD.asItem(), 9);
        steps.add(new Step(new Way(Kind.PLACE, StellarIndustries.id("launch_pad"), null, List.of(), SIBlocks.LAUNCH_PAD.asItem(), 9), List.of(), 1));
        machine("electric_press");
        machine("assembly_gantry");
        for (String part : List.of("rocket_nose_t1", "rocket_hull_t1", "rocket_engine_t1", "basic_fins", "landing_legs")) {
            take(item("stellar_industries:" + part), 1);
        }
        machine("fuel_pump");
        machine("refinery");
        take(SIBlocks.FLUID_PIPE.asItem(), 1);
        take(item("stellar_industries:crude_oil_bucket"), OIL);
        machine("oxygen_collector");
        machine("oxygen_compressor");
        take(SIItems.OXYGEN_TANK_SMALL, 2);
        take(SIItems.ORBITAL_SUIT, 1);
        h.assertTrue(dug.getOrDefault(Items.RAW_IRON, 0) <= 110 && dug.getOrDefault(item("stellar_industries:raw_aluminum"), 0) <= 110, "the first trip costs too much: " + told(dug));
        // a home in orbit and a way back from it, and after the first landing everything one can wear
        take(SIItems.STATION_KIT, 1);
        take(SIItems.REENTRY_PACK, 1);
        MOON.forEach(f -> rank.put(item("stellar_industries:" + f), 0));
        learn();
        for (Item worn : List.of(SIItems.LUNAR_SUIT, SIItems.EVA_SHELL, SIItems.ASSAULT_SHELL, SIItems.CAVE_SHELL, SIItems.LAVA_SHELL)) {
            take(worn, 1);
        }
        have.putAll(dug);
        StellarIndustries.LOGGER.info("MACHINE from nothing: {} steps with {}", steps.size(), told(dug));
        // and doing it
        List<Doing> all = new ArrayList<>();
        List<String> names = new ArrayList<>();
        steps.forEach(s -> {
            doing(all, s);
            while (names.size() < all.size()) {
                names.add(s.way.id.toString());
            }
        });
        rocket(all);
        bottles(all);
        int[] at = {0};
        boolean[] begun = {false};
        h.onEachTick(() -> {
            coal();
            while (at[0] < all.size()) {
                Doing d = all.get(at[0]);
                if (!begun[0]) {
                    d.begin.run();
                    begun[0] = true;
                }
                if (!d.done.getAsBoolean()) {
                    return;
                }
                at[0]++;
                begun[0] = false;
            }
        });
        h.succeedWhen(() -> {
            String now = at[0] < names.size() ? names.get(at[0]) : "the end";
            h.assertTrue(at[0] >= all.size(), "still at " + at[0] + " of " + all.size() + ", " + now);
            StellarIndustries.LOGGER.info("MACHINE from nothing: done after {} ticks, {} coal burnt for power", h.getTick(), coalBurnt);
            h.findOneEntity(SIEntities.ROCKET).discard();
        });
    }

    /** What is found on the Moon or taken from what lives there. */
    private static final List<String> MOON = List.of("lunar_ice", "ilmenite", "rare_earth", "helium3_dust", "silica_sand", "moon_dust", "moon_rock", "moon_basalt", "moon_soil", "moon_fluff", "crab_glass", "suit_scrap");

    /** After the first landing nothing may be out of reach: whatever this mod has must be found, made, or be a gift of the king. */
    @GameTest
    public void nothingIsOutOfReach(GameTestHelper h) {
        FromNothingTests all = new FromNothingTests();
        all.h = h;
        FOUND.forEach(f -> all.rank.put(item(f), 0));
        all.learn();
        for (String early : List.of("station_kit", "reentry_pack", "emergency_suit", "orbital_suit")) { // wanted before anybody has been on the Moon
            h.assertTrue(all.rank.containsKey(item("stellar_industries:" + early)), early + " cannot be made before the first landing");
        }
        all.rank.keySet().removeIf(i -> all.rank.get(i) > 0);
        all.ways.clear();
        MOON.forEach(f -> all.rank.put(item("stellar_industries:" + f), 0));
        all.learn();
        List<String> gifts = List.of("blink_thruster", "crab_bearing", "crab_relic_case", "magnetic_boots", "static_gloves", "separation_blueprint", "gate_card", "rocket_t1", "supply_crate", "supply_shelf", "hot_groove");
        List<String> missing = new ArrayList<>();
        for (Item i : BuiltInRegistries.ITEM) {
            Identifier id = BuiltInRegistries.ITEM.getKey(i);
            String name = id.getPath();
            boolean built = name.contains("base_") || name.endsWith("_ore") || name.endsWith("_spawn_egg") || name.endsWith("_bucket") || name.endsWith("_dust") || name.startsWith("crumbling") || name.startsWith("helium3_regolith");
            if (id.getNamespace().equals(StellarIndustries.ID) && !built && !gifts.contains(name) && !all.rank.containsKey(i)) {
                missing.add(name);
            }
        }
        h.assertTrue(missing.isEmpty(), "there is no way to " + missing);
        h.succeed();
    }

    // ---- the plan --------------------------------------------------------------------------------------------

    /** Finds a way to everything, always from things that were known before. */
    private void learn() {
        List<Way> open = new ArrayList<>();
        List<RecipeHolder<?>> all = new ArrayList<>(h.getLevel().recipeAccess().getRecipes());
        all.sort(Comparator.comparing(r -> r.id().identifier().toString()));
        for (RecipeHolder<?> held : all) {
            Identifier id = held.id().identifier();
            if (id.getPath().startsWith("crushing/")) {
                continue;
            }
            if (held.value() instanceof MachineRecipe r && r.items().size() > 0 && r.results().size() == 1) {
                MachineRecipe.Kind kind = r.getType() == SIMachines.PRESSING.type ? SIMachines.PRESSING : r.getType() == SIMachines.HEATING.type ? SIMachines.HEATING : r.getType() == SIMachines.FABRICATING.type ? SIMachines.FABRICATING
                        : r.getType() == SIMachines.ASSEMBLY.type ? SIMachines.ASSEMBLY : r.getType() == SIMachines.TAILORING.type ? SIMachines.TAILORING : r.getType() == SIMachines.ARC_SMELTING.type ? SIMachines.ARC_SMELTING : null;
                if (kind != null && r.results().getFirst().item().item().value() != SIItems.ROCKET_T1) {
                    ItemStack out = r.results().getFirst().item().create();
                    open.add(new Way(Kind.MACHINE, id, kind, r.items().stream().map(i -> Map.entry(i.item(), i.count())).toList(), out.getItem(), out.getCount()));
                }
            } else if (held.value() instanceof SmeltingRecipe r) {
                open.add(new Way(Kind.FURNACE, id, null, List.of(Map.entry(r.input(), 1)), r.assemble(null).getItem(), 1));
            } else if (held.value() instanceof BlastingRecipe r) {
                open.add(new Way(Kind.FURNACE, id, null, List.of(Map.entry(r.input(), 1)), r.assemble(null).getItem(), 1));
            } else if (held.value() instanceof ShapedRecipe || held.value() instanceof ShapelessRecipe) {
                CraftingRecipe r = (CraftingRecipe) held.value();
                ItemStack out = r.assemble(CraftingInput.EMPTY);
                if (!out.isEmpty()) {
                    open.add(new Way(Kind.BY_HAND, id, null, r.placementInfo().ingredients().stream().map(i -> Map.entry(i, 1)).toList(), out.getItem(), out.getCount()));
                }
            }
        }
        Item data = item("stellar_industries:flight_data");
        open.add(new Way(Kind.LAUNCH, StellarIndustries.id("flight_data"), null, List.of(Map.entry(Ingredient.of(SIItems.SATELLITE_CARRIER), 1)), data, 1));
        open.sort(Comparator.comparing(Way::kind)); // by hand rather than in a furnace, and there rather than in a machine
        for (int round = 1; round < 40; round++) {
            Map<Item, Way> news = new LinkedHashMap<>();
            for (Way w : open) {
                if (!rank.containsKey(w.out) && !w.in.isEmpty() && w.in.stream().allMatch(i -> best(i.getKey()) != null)) {
                    news.putIfAbsent(w.out, w);
                }
            }
            if (news.isEmpty()) {
                return;
            }
            ways.putAll(news);
            int now = round;
            news.keySet().forEach(i -> rank.put(i, now));
        }
    }

    /** What to use where several things would do. */
    private Item best(Ingredient in) {
        return in.items().map(net.minecraft.core.Holder::value).filter(rank::containsKey).min(Comparator.comparingInt(rank::get)).orElse(null);
    }

    private void take(Item i, int n) {
        while (planned.getOrDefault(i, 0) < n) {
            make(i, n - planned.getOrDefault(i, 0));
        }
        planned.merge(i, -n, Integer::sum);
    }

    private void make(Item i, int n) {
        if (rank.getOrDefault(i, -1) == 0) {
            dug.merge(i, n, Integer::sum);
            planned.merge(i, n, Integer::sum);
            return;
        }
        Way w = ways.get(i);
        h.assertTrue(w != null, "no way to " + i);
        if (w.kind == Kind.MACHINE) {
            machine(w.machine == SIMachines.PRESSING ? standing.contains("electric_press") ? "electric_press" : "hand_press" : w.machine == SIMachines.HEATING ? "electric_furnace" : w.machine == SIMachines.FABRICATING ? "circuit_fabricator"
                    : w.machine == SIMachines.ASSEMBLY ? "assembly_gantry" : w.machine == SIMachines.TAILORING ? "suit_bench" : "arc_furnace");
        }
        int times = (n + w.count - 1) / w.count;
        List<Map.Entry<Item, Integer>> in = new ArrayList<>();
        for (Map.Entry<Ingredient, Integer> e : w.in) {
            in.add(Map.entry(best(e.getKey()), e.getValue()));
        }
        Map<Item, Integer> sum = new LinkedHashMap<>();
        in.forEach(e -> sum.merge(e.getKey(), e.getValue() * times, Integer::sum));
        sum.forEach((item, all) -> { // everything has to be there at once
            while (planned.getOrDefault(item, 0) < all) {
                make(item, all - planned.getOrDefault(item, 0));
            }
        });
        for (Map.Entry<Item, Integer> e : sum.entrySet()) {
            take(e.getKey(), e.getValue());
        }
        steps.add(new Step(w, in, times));
        planned.merge(i, times * w.count, Integer::sum);
    }

    private void machine(String id) {
        if (standing.contains(id)) {
            return;
        }
        h.assertTrue(wanted.add(id), "to make a " + id + " one needs a " + id);
        if (!id.equals("hand_press") && !id.equals("suit_bench") && !id.equals("coal_generator")) {
            machine("coal_generator");
        }
        Item block = MachineType.byId(id) == null ? Items.AIR : item("stellar_industries:" + id);
        int n = id.equals("coal_generator") ? 2 : 1;
        take(block, n);
        if (id.equals("coal_generator")) {
            take(SIBlocks.ALUMINUM_WIRE.asItem(), 16);
        }
        steps.add(new Step(new Way(Kind.PLACE, StellarIndustries.id(id), null, List.of(), block, n), List.of(), 1));
        standing.add(id);
    }

    // ---- doing it --------------------------------------------------------------------------------------------

    private void use(Item i, int n) {
        int left = have.getOrDefault(i, 0) - n;
        h.assertTrue(left >= 0, "too little " + i + ", " + -left + " missing");
        have.put(i, left);
    }

    private MachineEntity at(String id) {
        return h.getBlockEntity(PLACES.get(id), MachineEntity.class);
    }

    private void doing(List<Doing> all, Step s) {
        switch (s.way.kind) {
            case BY_HAND, FURNACE -> all.add(new Doing(() -> {
                s.in.forEach(e -> use(e.getKey(), e.getValue() * s.times));
                have.merge(s.way.out, s.way.count * s.times, Integer::sum);
            }, () -> true));
            case PLACE -> all.add(new Doing(() -> place(s.way.id.getPath(), s.way.out, s.way.count), () -> true));
            case LAUNCH -> all.add(new Doing(() -> {
                use(SIItems.SATELLITE_CARRIER, 1);
                Player p = h.makeMockPlayer(GameType.SURVIVAL);
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SIItems.SATELLITE_CARRIER));
                h.useBlock(PAD, p);
                h.assertTrue(p.getItemInHand(InteractionHand.MAIN_HAND).isEmpty(), "the small rocket does not start");
            }, () -> {
                AABB box = new AABB(h.absolutePos(PAD)).inflate(6, 80, 6);
                List<ItemEntity> found = h.getLevel().getEntitiesOfClass(ItemEntity.class, box, i -> i.getItem().is(s.way.out));
                if (found.isEmpty()) {
                    return false;
                }
                found.getFirst().discard();
                have.merge(s.way.out, 1, Integer::sum);
                return true;
            }));
            case MACHINE -> {
                int most = s.times;
                for (Map.Entry<Item, Integer> e : s.in) {
                    most = Math.min(most, e.getKey().getDefaultMaxStackSize() / e.getValue());
                }
                most = Math.max(1, Math.min(most, s.way.out.getDefaultMaxStackSize() / s.way.count));
                for (int left = s.times; left > 0; left -= most) {
                    int n = Math.min(most, left);
                    MachineEntity[] m = new MachineEntity[1];
                    all.add(new Doing(() -> {
                        m[0] = h.getBlockEntity(where(s.way.machine), MachineEntity.class);
                        for (int i = 0; i < s.in.size(); i++) {
                            use(s.in.get(i).getKey(), s.in.get(i).getValue() * n);
                            m[0].setItem(i, new ItemStack(s.in.get(i).getKey(), s.in.get(i).getValue() * n));
                        }
                    }, () -> {
                        int slot = m[0].slot(MachineType.Role.OUTPUT);
                        ItemStack out = m[0].getItem(slot);
                        if (!out.is(s.way.out) || out.getCount() < n * s.way.count) {
                            if (m[0].type.id.equals("hand_press") && h.getTick() % 12 == 0) {
                                h.useBlock(PLACES.get("hand_press"), h.makeMockPlayer(GameType.SURVIVAL));
                            }
                            return false;
                        }
                        have.merge(s.way.out, out.getCount(), Integer::sum);
                        m[0].setItem(slot, ItemStack.EMPTY);
                        for (int i = 0; i < s.in.size(); i++) {
                            h.assertTrue(m[0].getItem(i).isEmpty(), s.way.id + " leaves " + m[0].getItem(i));
                        }
                        return true;
                    }));
                }
            }
        }
    }

    private BlockPos where(MachineRecipe.Kind kind) {
        for (Map.Entry<String, BlockPos> e : PLACES.entrySet()) {
            if (MachineType.byId(e.getKey()).recipes == kind && h.getLevel().getBlockEntity(h.absolutePos(e.getValue())) instanceof MachineEntity && !(e.getKey().equals("hand_press")
                    && h.getLevel().getBlockEntity(h.absolutePos(PLACES.get("electric_press"))) instanceof MachineEntity)) {
                return e.getValue();
            }
        }
        throw new AssertionError("no machine for it stands there");
    }

    private void place(String id, Item block, int n) {
        use(block, n);
        Block b = Block.byItem(block);
        if (id.equals("launch_pad")) {
            BlockPos.betweenClosed(PAD.offset(-1, 0, -1), PAD.offset(1, 0, 1)).forEach(p -> h.setBlock(p.immutable(), b));
            return;
        }
        h.setBlock(PLACES.get(id), b);
        if (id.equals("coal_generator")) {
            h.setBlock(SECOND_COAL, b);
            use(SIBlocks.ALUMINUM_WIRE.asItem(), 16);
            for (int x = 0; x <= 7; x++) {
                h.setBlock(x, 1, 1, SIBlocks.ALUMINUM_WIRE);
            }
            for (int z = 2; z <= 5; z++) {
                h.setBlock(7, 1, z, SIBlocks.ALUMINUM_WIRE);
            }
            for (int z = 2; z <= 4; z++) {
                h.setBlock(4, 1, z, SIBlocks.ALUMINUM_WIRE);
            }
            h.setBlock(2, 1, 2, SIBlocks.ALUMINUM_WIRE);
        } else if (id.equals("oxygen_collector")) { // it stands under a tree
            BlockPos.betweenClosed(5, 4, 2, 7, 6, 4).forEach(p -> h.setBlock(p.immutable(), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true)));
        }
    }

    /** Somebody has to lay coal into the generators. */
    private void coal() {
        for (BlockPos p : List.of(PLACES.get("coal_generator"), SECOND_COAL)) {
            if (h.getLevel().getBlockEntity(h.absolutePos(p)) instanceof MachineEntity m && m.getItem(0).isEmpty() && m.power.stored() < m.power.capacity() / 2) {
                m.setItem(0, new ItemStack(Items.COAL));
                coalBurnt++;
            }
        }
    }

    private void rocket(List<Doing> all) {
        all.add(new Doing(() -> {
            MachineEntity gantry = at("assembly_gantry");
            int slot = 0;
            for (String part : List.of("rocket_nose_t1", "rocket_hull_t1", "rocket_engine_t1", "basic_fins", "landing_legs")) {
                use(item("stellar_industries:" + part), 1);
                gantry.setItem(slot++, new ItemStack(item("stellar_industries:" + part)));
            }
        }, () -> {
            List<RocketEntity> r = h.getLevel().getEntitiesOfClass(RocketEntity.class, new AABB(h.absolutePos(PAD)).inflate(1));
            return !r.isEmpty() && r.getFirst().built() >= 1;
        }));
        all.add(new Doing(() -> {
            use(SIBlocks.FLUID_PIPE.asItem(), 1);
            h.setBlock(PIPE, SIBlocks.FLUID_PIPE);
        }, () -> {
            MachineEntity refinery = at("refinery");
            if (refinery.getItem(0).is(Items.BUCKET)) {
                refinery.setItem(0, ItemStack.EMPTY);
            }
            Item oil = item("stellar_industries:crude_oil_bucket");
            if (refinery.getItem(0).isEmpty() && have.getOrDefault(oil, 0) > 0) {
                use(oil, 1);
                refinery.setItem(0, new ItemStack(oil));
            }
            RocketEntity r = h.findOneEntity(SIEntities.ROCKET);
            return r.fuelLevel() >= r.fuelForReturn();
        }));
    }

    private void bottles(List<Doing> all) {
        for (int i = 0; i < 2; i++) {
            all.add(new Doing(() -> {
                use(SIItems.OXYGEN_TANK_SMALL, 1);
                at("oxygen_compressor").setItem(0, new ItemStack(SIItems.OXYGEN_TANK_SMALL));
            }, () -> {
                MachineEntity m = at("oxygen_compressor");
                boolean full = m.getItem(1).is(SIItems.OXYGEN_TANK_SMALL) && BottleItem.level(m.getItem(1)) == 600;
                if (full) {
                    m.setItem(1, ItemStack.EMPTY);
                }
                return full;
            }));
        }
        all.add(new Doing(() -> use(SIItems.ORBITAL_SUIT, 1), () -> true));
    }

    private static Item item(String name) {
        Item i = BuiltInRegistries.ITEM.getValue(Identifier.parse(name));
        if (i == Items.AIR) {
            throw new IllegalStateException("No item " + name);
        }
        return i;
    }

    private static Map<String, Integer> told(Map<Item, Integer> all) {
        Map<String, Integer> t = new TreeMap<>();
        all.forEach((i, n) -> t.put(BuiltInRegistries.ITEM.getKey(i).getPath(), n));
        return t;
    }
}
