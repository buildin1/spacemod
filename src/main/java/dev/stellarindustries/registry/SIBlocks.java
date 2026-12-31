package dev.stellarindustries.registry;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.air.Airlock;
import dev.stellarindustries.machine.LineBlock;
import dev.stellarindustries.world.CrumblingRock;
import dev.stellarindustries.world.HotGroove;
import dev.stellarindustries.world.LaunchPadBlock;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ColorRGBA;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ColoredFallingBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Every block, and the item that places it. */
public final class SIBlocks {
    /** In the order in which they stand in the creative tab. */
    public static final List<Item> ITEMS = new ArrayList<>();

    public static final Block LAUNCH_PAD = register("launch_pad", LaunchPadBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.5f, 6).requiresCorrectToolForDrops().sound(BlockSoundSets.METAL));
    public static final Block MOON_DUST = register("moon_dust", Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(0.5f).sound(BlockSoundSets.SAND));
    public static final Block MOON_SOIL = register("moon_soil", Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(0.7f).sound(BlockSoundSets.GRAVEL));
    public static final Block MOON_ROCK = register("moon_rock", Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(1.6f, 6).requiresCorrectToolForDrops().sound(BlockSoundSets.STONE));
    public static final Block MOON_BASALT = register("moon_basalt", Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(1.8f, 6).requiresCorrectToolForDrops().sound(BlockSoundSets.STONE));

    public static final Block BAUXITE_ORE = ore("bauxite_ore", false), DEEPSLATE_BAUXITE_ORE = ore("deepslate_bauxite_ore", true);
    public static final Block CASSITERITE_ORE = ore("cassiterite_ore", false), DEEPSLATE_CASSITERITE_ORE = ore("deepslate_cassiterite_ore", true);
    public static final Block GALENA_ORE = ore("galena_ore", false), DEEPSLATE_GALENA_ORE = ore("deepslate_galena_ore", true);
    public static final Block SILICA_SAND = register("silica_sand", p -> new ColoredFallingBlock(new ColorRGBA(0xE4DCC8FF), p), BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(0.5f).sound(BlockSoundSets.SAND));
    public static final Block RAW_ALUMINUM_BLOCK = raw("raw_aluminum_block"), RAW_TIN_BLOCK = raw("raw_tin_block"), RAW_LEAD_BLOCK = raw("raw_lead_block");
    public static final Block ALUMINUM_BLOCK = metal("aluminum_block"), TIN_BLOCK = metal("tin_block"), LEAD_BLOCK = metal("lead_block"), STEEL_BLOCK = metal("steel_block"), TITANIUM_BLOCK = metal("titanium_block");
    public static final Block ILMENITE_ORE = ore("ilmenite_ore", false), LUNAR_ICE_ORE = ore("lunar_ice_ore", false), RARE_EARTH_ORE = ore("rare_earth_ore", false);
    public static final Block HELIUM3_REGOLITH = register("helium3_regolith", Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(0.6f).sound(BlockSoundSets.SAND));
    /** Holds a person, but nothing heavier. */
    public static final Block CRUMBLING_ROCK = register("crumbling_rock", CrumblingRock::new, BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(0.8f, 1).sound(BlockSoundSets.GRAVEL));
    public static final Block HOT_GROOVE = register("hot_groove", HotGroove::new, BlockBehaviour.Properties.of().mapColor(MapColor.FIRE).strength(0.8f, 1).lightLevel(s -> 9).sound(BlockSoundSets.GRAVEL));
    public static final Block AIRLOCK_FRAME = register("airlock_frame", Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3, 6).requiresCorrectToolForDrops().sound(BlockSoundSets.METAL));
    public static final Block AIRLOCK_CONTROLLER = register("airlock_controller", Airlock.Controller::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3, 6).requiresCorrectToolForDrops().sound(BlockSoundSets.METAL));
    /** Fills the frame. Nobody carries it: the controller puts it there and takes it away. */
    public static final Block AIRLOCK_DOOR = registerAlone("airlock_door", Airlock.Door::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(-1, 3_600_000).noLootTable().noOcclusion().sound(BlockSoundSets.METAL));
    public static final Block ALUMINUM_WIRE = register("aluminum_wire", p -> new LineBlock(LineBlock.Kind.POWER, 4, p), BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(0.4f).sound(BlockSoundSets.WOOL));
    public static final Block FLUID_PIPE = register("fluid_pipe", p -> new LineBlock(LineBlock.Kind.FLUID, 6, p), BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(0.8f).sound(BlockSoundSets.METAL));

    private SIBlocks() {
    }

    public static void init() {
    }

    private static Block ore(String name, boolean deep) {
        return register(name, Block::new, BlockBehaviour.Properties.of().mapColor(deep ? MapColor.DEEPSLATE : MapColor.STONE).strength(deep ? 4.5f : 3, 3).requiresCorrectToolForDrops().sound(deep ? BlockSoundSets.DEEPSLATE : BlockSoundSets.STONE));
    }

    private static Block raw(String name) {
        return register(name, Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.RAW_IRON).strength(5, 6).requiresCorrectToolForDrops().sound(BlockSoundSets.STONE));
    }

    private static Block metal(String name) {
        return register(name, Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5, 6).requiresCorrectToolForDrops().sound(BlockSoundSets.METAL));
    }

    private static Block registerAlone(String name, Function<BlockBehaviour.Properties, Block> make, BlockBehaviour.Properties properties) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, StellarIndustries.id(name));
        return Registry.register(BuiltInRegistries.BLOCK, key, make.apply(properties.setId(key)));
    }

    static Block register(String name, Function<BlockBehaviour.Properties, Block> make, BlockBehaviour.Properties properties) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, StellarIndustries.id(name));
        Block block = Registry.register(BuiltInRegistries.BLOCK, key, make.apply(properties.setId(key)));
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, StellarIndustries.id(name));
        ITEMS.add(Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix())));
        return block;
    }
}
