package dev.stellarindustries.registry;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.air.Air;
import dev.stellarindustries.machine.Lines;
import dev.stellarindustries.machine.MachineBlock;
import dev.stellarindustries.machine.MachineEntity;
import dev.stellarindustries.machine.MachineLogic;
import dev.stellarindustries.machine.MachineMenu;
import dev.stellarindustries.machine.MachineRecipe;
import dev.stellarindustries.machine.MachineType;
import dev.stellarindustries.machine.MachineType.Role;
import dev.stellarindustries.machine.Machines;
import dev.stellarindustries.machine.Power;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;

import java.util.ArrayList;
import java.util.List;

/** The machines, with everything the game has to know about them. */
public final class SIMachines {
    public static final List<Block> BLOCKS = new ArrayList<>();

    public static final MachineRecipe.Kind PRESSING = kind("pressing"), CRUSHING = kind("crushing"), HEATING = kind("heating"), ARC_SMELTING = kind("arc_smelting"),
            FABRICATING = kind("fabricating"), REFINING = kind("refining"), ELECTROLYSIS = kind("electrolysis"), ASSEMBLY = kind("assembly"), TAILORING = kind("tailoring");

    public static final Block HAND_PRESS = add(12, MachineType.of("hand_press", new Machines.Process(false, true)).slots(Role.INPUT, 1).slots(Role.OUTPUT, 1).recipes(PRESSING).noWindow());
    public static final Block COAL_GENERATOR = add(16, MachineType.of("coal_generator", Machines::coal).slots(Role.FUEL, 1).power(16_000, 0, 200));
    public static final Block SOLAR_PANEL = add(6, MachineType.of("solar_panel", Machines::solar).power(4_000, 0, 200));
    public static final Block BATTERY_BOX = add(16, MachineType.of("battery_box", Machines::store).power(200_000, 400, 400));
    public static final Block ELECTRIC_PRESS = add(16, process("electric_press", false, PRESSING, 1, 1));
    public static final Block CRUSHER = add(16, process("crusher", false, CRUSHING, 1, 2));
    public static final Block ELECTRIC_FURNACE = add(16, process("electric_furnace", true, HEATING, 2, 1));
    public static final Block ARC_FURNACE = add(16, process("arc_furnace", false, ARC_SMELTING, 3, 1).power(12_000, 400, 0));
    public static final Block CIRCUIT_FABRICATOR = add(16, process("circuit_fabricator", false, FABRICATING, 3, 1));
    public static final Block FLUID_TANK = add(16, MachineType.of("fluid_tank", Machines::store).tankBoth(16).noWindow());
    public static final Block REFINERY = add(16, MachineType.of("refinery", new Machines.Process(false, false)).slots(Role.DRAIN, 1).slots(Role.FILL, 1)
            .tankIn(8, f -> f == SIFluids.CRUDE_OIL || f == SIFluids.HYDROGEN).tankOut(8).power(6_000, 200, 0).recipes(REFINING));
    public static final Block ELECTROLYZER = add(16, MachineType.of("electrolyzer", new Machines.Process(false, false)).slots(Role.DRAIN, 1).slots(Role.FILL, 1)
            .tankIn(8, f -> f == Fluids.WATER).tankOut(8).tankOut(8).power(6_000, 200, 0).recipes(ELECTROLYSIS));
    public static final Block OXYGEN_COLLECTOR = add(16, MachineType.of("oxygen_collector", Machines::collector).slots(Role.FILL, 1).tankOut(4).power(3_000, 100, 0));
    public static final Block OXYGEN_COMPRESSOR = add(16, MachineType.of("oxygen_compressor", new Machines.Compressor()).slots(Role.INPUT, 1).slots(Role.OUTPUT, 1)
            .tankIn(4, SIMachines::isOxygen).power(3_000, 100, 0));
    public static final Block OXYGEN_SEALER = add(16, MachineType.of("oxygen_sealer", new Machines.Sealer()).slots(Role.DRAIN, 1).tankIn(8, SIMachines::isOxygen).power(6_000, 200, 0));
    public static final Block OXYGEN_BUBBLER = add(14, MachineType.of("oxygen_bubbler", new Machines.Bubbler()).slots(Role.DRAIN, 1).tankIn(4, SIMachines::isOxygen).power(3_000, 100, 0));
    public static final Block FUEL_PUMP = add(16, MachineType.of("fuel_pump", Machines::fuelPump).slots(Role.DRAIN, 1).tankIn(8, f -> f == SIFluids.ROCKET_FUEL).power(3_000, 100, 0));
    public static final Block ASSEMBLY_GANTRY = add(16, MachineType.of("assembly_gantry", new Machines.Gantry()).slots(Role.INPUT, 6).slots(Role.OUTPUT, 1).power(8_000, 400, 0).recipes(ASSEMBLY));

    public static final Block SUIT_BENCH = add(16, MachineType.of("suit_bench", new Machines.Process(false, false)).slots(Role.INPUT, 4).slots(Role.OUTPUT, 1).recipes(TAILORING));

    public static final BlockEntityType<MachineEntity> ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, StellarIndustries.id("machine"),
            FabricBlockEntityTypeBuilder.<MachineEntity>create(MachineEntity::new, BLOCKS.toArray(Block[]::new)).build());
    public static final MenuType<MachineMenu> MENU = Registry.register(BuiltInRegistries.MENU, StellarIndustries.id("machine"), new ExtendedMenuType<>(MachineMenu::new, BlockPos.STREAM_CODEC));

    private SIMachines() {
    }

    public static void init() {
        Power.SIDED.registerForBlockEntity((m, side) -> m.type.capacity > 0 ? m.power : null, ENTITY);
        FluidStorage.SIDED.registerForBlockEntity(MachineEntity::fluids, ENTITY);
        Lines.init();
        Air.init();
    }

    private static boolean isOxygen(Fluid f) {
        return f == SIFluids.LIQUID_OXYGEN;
    }

    /** The name of a fluid, whether it can be poured out or not. */
    public static Component name(Fluid fluid) {
        return Component.translatable(net.minecraft.util.Util.makeDescriptionId("block", BuiltInRegistries.FLUID.getKey(fluid)));
    }

    private static MachineType.Builder process(String id, boolean smelts, MachineRecipe.Kind kind, int in, int out) {
        MachineLogic logic = new Machines.Process(smelts, false);
        return MachineType.of(id, logic).slots(Role.INPUT, in).slots(Role.OUTPUT, out).power(4_000, 200, 0).recipes(kind);
    }

    private static MachineRecipe.Kind kind(String name) {
        MachineRecipe.Kind kind = new MachineRecipe.Kind(name);
        Registry.register(BuiltInRegistries.RECIPE_TYPE, StellarIndustries.id(name), kind.type);
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, StellarIndustries.id(name), kind.serializer);
        return kind;
    }

    private static Block add(int height, MachineType.Builder builder) {
        MachineType type = builder.build();
        Block block = SIBlocks.register(type.id, p -> new MachineBlock(type, height, p), BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3, 6).requiresCorrectToolForDrops().sound(BlockSoundSets.METAL).noOcclusion());
        BLOCKS.add(block);
        return block;
    }
}
