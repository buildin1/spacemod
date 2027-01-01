package dev.stellarindustries.test;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.client.machine.MachineScreen;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.machine.MachineBlock;
import dev.stellarindustries.machine.MachineEntity;
import dev.stellarindustries.machine.MachineLogic;
import dev.stellarindustries.machine.MachineType;
import dev.stellarindustries.registry.SIBlocks;
import dev.stellarindustries.registry.SIEntities;
import dev.stellarindustries.registry.SIFluids;
import dev.stellarindustries.registry.SIMachines;
import dev.stellarindustries.world.LaunchPadBlock;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import java.util.Set;

/** Sets up every machine at work, looks at it in the world and into its window, and watches a rocket being put together. */
public final class MachineClientTests implements FabricClientGameTest {
    /** What has to be put into a machine so that it works for a long time. */
    private static final Map<String, List<String>> FOOD = Map.of(
            "hand_press", List.of("stellar_industries:tin_ingot 1"),
            "coal_generator", List.of("minecraft:coal 16"),
            "electric_press", List.of("stellar_industries:steel_ingot 32"),
            "crusher", List.of("minecraft:raw_iron 32"),
            "electric_furnace", List.of("minecraft:raw_gold 32", "minecraft:raw_iron 32"),
            "arc_furnace", List.of("minecraft:iron_ingot 32", "minecraft:coal 32"));

    private ClientGameTestContext context;
    private BlockPos origin;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (Set.of("flight", "base", "sky", "items", "orbit").contains(String.valueOf(System.getenv("STELLAR_TESTS")))) {
            return;
        }
        this.context = context;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            Map<String, BlockPos> places = world.getServer().computeOnServer(server -> build(server.getPlayerList().getPlayers().getFirst()));
            world.getServer().runOnServer(server -> feed(server.getPlayerList().getPlayers().getFirst().level(), places));
            double[][] views = {{4.5, 1.1, 4.6, 180, 14}, {13.5, 1.1, 4.6, 180, 14}, {4.5, 1.1, 3, 0, 12}, {12.5, 1.3, 2.6, 0, 8}, {9, 0.4, 2.4, 180, 18}, {15.6, 0.4, 2.4, 180, 18}, {2.5, 0.4, 5.2, 0, 18}};
            for (int i = 0; i < views.length; i++) {
                double[] v = views[i];
                places.forEach((id, at) -> {
                    if (!id.equals("battery_box") && !id.equals("coal_generator") && MachineType.byId(id).powerIn > 0) {
                        keepOn(world, at);
                    }
                });
                stand(world, v[0], v[1], v[2], (float) v[3], (float) v[4]);
                context.waitTicks(i == 0 ? 50 : 12);
                context.takeScreenshot("machines_" + (i + 1));
            }
            for (MachineType type : MachineType.all()) {
                if (type.window) {
                    window(world, type, places.get(type.id));
                }
            }
            rocket(world, places.get("assembly_gantry"));
        }
    }

    private Map<String, BlockPos> build(ServerPlayer p) {
        ServerLevel level = p.level();
        p.setGameMode(GameType.CREATIVE);
        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, p.blockPosition());
        origin = new BlockPos(top.getX(), top.getY() + 3, top.getZ());
        BlockPos.betweenClosed(origin.offset(-8, -1, -14), origin.offset(32, 15, 16)).forEach(b ->
                level.setBlock(b, (b.getY() == origin.getY() - 1 ? Blocks.SMOOTH_STONE : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS));
        Map<String, BlockPos> places = new HashMap<>();
        int i = 0;
        for (Block b : SIMachines.BLOCKS) { // two rows that look at each other
            MachineType type = ((MachineBlock) b).machine();
            boolean back = i >= 9;
            BlockPos at = type.id.equals("assembly_gantry") ? origin.offset(24, 0, 0) : origin.offset((back ? i - 9 : i) * 2, 0, back ? 7 : 0);
            level.setBlockAndUpdate(at, b.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, back ? Direction.NORTH : Direction.SOUTH));
            places.put(type.id, at);
            i++;
        }
        return places;
    }

    private static ItemStack stack(String words) {
        String[] w = words.split(" ");
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(w[0])), Integer.parseInt(w[1]));
    }

    private void feed(ServerLevel level, Map<String, BlockPos> places) {
        places.forEach((id, at) -> {
            MachineEntity m = (MachineEntity) level.getBlockEntity(at);
            m.power.set(id.equals("battery_box") ? m.power.capacity() * 7 / 10 : id.equals("coal_generator") || id.equals("solar_panel") ? 0 : m.power.capacity());
            int slot = 0;
            for (String food : FOOD.getOrDefault(id, List.of())) {
                m.setItem(slot++, stack(food));
            }
            switch (id) {
                case "suit_bench" -> give(level, m, "tailoring/orbital_suit");
                case "circuit_fabricator" -> give(level, m, "fabricating/basic_chip");
                case "refinery" -> m.tanks.getFirst().put(SIFluids.CRUDE_OIL, 7000);
                case "electrolyzer" -> m.tanks.getFirst().put(Fluids.WATER, 7000);
                case "fluid_tank" -> m.tanks.getFirst().put(SIFluids.ROCKET_FUEL, 11000);
                case "oxygen_compressor", "oxygen_sealer", "oxygen_bubbler" -> m.tanks.getFirst().put(SIFluids.LIQUID_OXYGEN, 3500);
                case "fuel_pump" -> m.tanks.getFirst().put(SIFluids.ROCKET_FUEL, 7000);
                default -> {
                }
            }
            if (id.equals("oxygen_compressor")) {
                m.setItem(0, stack("stellar_industries:oxygen_tank_large 1"));
            }
            if (id.equals("oxygen_collector")) {
                for (int k = 0; k < 9; k++) {
                    level.setBlockAndUpdate(at.offset(k % 3 - 1, 3 + k / 9, k / 3 - 1), Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
                }
            }
        });
        BlockPos pump = places.get("fuel_pump"), pad = pump.offset(0, 0, 3);
        pad(level, pad);
        RocketEntity rocket = SIEntities.ROCKET.create(level, EntitySpawnReason.COMMAND);
        rocket.standOn(pad.getX() + 0.5, pad.getY() + LaunchPadBlock.THICKNESS, pad.getZ() + 0.5);
        level.addFreshEntity(rocket);
    }

    private static void pad(ServerLevel level, BlockPos middle) {
        BlockPos.betweenClosed(middle.offset(-1, 0, -1), middle.offset(1, 0, 1)).forEach(b -> level.setBlockAndUpdate(b, SIBlocks.LAUNCH_PAD.defaultBlockState()));
    }

    /** Fills the slots with what a recipe asks for. */
    private static void give(ServerLevel level, MachineEntity m, String recipe) {
        MachineTests.fill(level, m, recipe);
    }

    private void stand(TestSingleplayerContext world, double x, double y, double z, float yaw, float pitch) {
        world.getServer().runOnServer(server -> {
            ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
            p.getAbilities().mayfly = true;
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.setDeltaMovement(Vec3.ZERO);
            p.teleportTo(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
        });
        context.waitTicks(4);
        context.getInput().lookAt(yaw, pitch);
        context.waitTicks(2);
    }

    private void window(TestSingleplayerContext world, MachineType type, BlockPos at) {
        world.getServer().runOnServer(server -> {
            ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
            p.teleportTo(at.getX() + 0.5, at.getY() + 1.2, at.getZ() + (at.getZ() > origin.getZ() ? -1 : 2));
            MachineEntity m = (MachineEntity) p.level().getBlockEntity(at);
            if (!type.id.equals("battery_box") && type.powerIn > 0) {
                m.power.set(m.power.capacity());
            }
            p.openMenu(m);
        });
        context.waitFor(c -> c.gui.screen() instanceof MachineScreen, 60);
        if (type.id.equals("crusher")) {
            context.waitTicks(3);
            context.takeScreenshot("window_opening");
        }
        context.waitTicks(34);
        context.takeScreenshot("window_" + type.id);
        MachineLogic.State state = context.computeOnClient(c -> ((MachineEntity) c.level.getBlockEntity(at)).state());
        MachineLogic.State shown = context.computeOnClient(c -> ((MachineScreen) c.gui.screen()).getMenu().state());
        if (state != shown) {
            throw new AssertionError(type.id + " is " + state + " but its window says " + shown);
        }
        StellarIndustries.LOGGER.info("MACHINE " + type.id + " is " + state);
        context.runOnClient(c -> c.player.closeContainer());
        context.waitTicks(4); // or the server closes the next window for it
        context.waitFor(c -> c.gui.screen() == null, 40);
    }

    private void rocket(TestSingleplayerContext world, BlockPos gantry) {
        world.getServer().runOnServer(server -> {
            ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
            pad(p.level(), gantry.offset(-2, 0, 0));
            give(p.level(), (MachineEntity) p.level().getBlockEntity(gantry), "assembly/rocket_t1");
        });
        stand(world, 21.5, 3.2, 10.5, 180, -8);
        for (int k = 0; k < 6; k++) {
            context.waitTicks(k == 0 ? 60 : 92);
            keepOn(world, gantry);
            context.takeScreenshot("assembly_" + k);
            if (k == 2) {
                window(world, MachineType.byId("assembly_gantry"), gantry);
                stand(world, 21.5, 3.2, 10.5, 180, -8);
            }
        }
        context.waitFor(c -> c.level.getEntitiesOfClass(RocketEntity.class, new net.minecraft.world.phys.AABB(gantry).inflate(4)).stream().anyMatch(r -> r.built() >= 1), 700);
        context.waitTicks(45);
        context.takeScreenshot("assembly_done");
    }

    private static void keepOn(TestSingleplayerContext world, BlockPos at) {
        world.getServer().runOnServer(server -> {
            MachineEntity m = (MachineEntity) server.getPlayerList().getPlayers().getFirst().level().getBlockEntity(at);
            m.power.set(m.power.capacity());
        });
    }
}
