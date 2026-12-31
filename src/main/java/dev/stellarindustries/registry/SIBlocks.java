package dev.stellarindustries.registry;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.world.LaunchPadBlock;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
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

    private SIBlocks() {
    }

    public static void init() {
    }

    private static Block register(String name, Function<BlockBehaviour.Properties, Block> make, BlockBehaviour.Properties properties) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, StellarIndustries.id(name));
        Block block = Registry.register(BuiltInRegistries.BLOCK, key, make.apply(properties.setId(key)));
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, StellarIndustries.id(name));
        ITEMS.add(Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix())));
        return block;
    }
}
