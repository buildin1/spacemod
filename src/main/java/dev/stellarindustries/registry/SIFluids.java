package dev.stellarindustries.registry;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.fluid.SIFluid;
import dev.stellarindustries.fluid.SIGas;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import java.util.LinkedHashMap;
import java.util.Map;

/** Liquids with their blocks and buckets, and the gas that has neither. */
public final class SIFluids {
    /** What each looks like in a tank, 0xRRGGBB. */
    public static final Map<Fluid, Integer> COLOURS = new LinkedHashMap<>();
    private static final Map<String, Block> BLOCKS = new LinkedHashMap<>();

    public static final SIFluid CRUDE_OIL = liquid("crude_oil", 22, 0.45f, MapColor.COLOR_BLACK, 0x1B1712);
    public static final SIFluid ROCKET_FUEL = liquid("rocket_fuel", 5, 0.75f, MapColor.COLOR_ORANGE, 0xE39A2B);
    public static final SIFluid LIQUID_OXYGEN = liquid("liquid_oxygen", 4, 0.85f, MapColor.COLOR_LIGHT_BLUE, 0x8FD3F4);
    public static final Fluid HYDROGEN = register("hydrogen", new SIGas(Fluid.Properties.of()), 0xD9DEE8);

    private SIFluids() {
    }

    public static void init() {
    }

    private static ResourceKey<Item> bucketKey(String name) {
        return ResourceKey.create(Registries.ITEM, StellarIndustries.id(name + "_bucket"));
    }

    private static SIFluid liquid(String name, int thickness, float drag, MapColor map, int colour) {
        SIFluid fluid = register(name, new SIFluid(() -> BLOCKS.get(name), thickness, Fluid.Properties.of().bucketItem(bucketKey(name)).soundEvent(SoundEvents.BUCKET_FILL)
                .explosionResistance(100).drag(drag).fogType(FogType.WATER).fallDistanceMultiplier(0)), colour);
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, StellarIndustries.id(name));
        BLOCKS.put(name, Registry.register(BuiltInRegistries.BLOCK, key, new LiquidBlock(fluid, BlockBehaviour.Properties.of().setId(key).mapColor(map).replaceable().noCollision().strength(100)
                .pushReaction(PushReaction.POPPED).noLootTable().liquid().noSound())));
        ResourceKey<Item> bucket = bucketKey(name);
        SIItems.ALL.add(Registry.register(BuiltInRegistries.ITEM, bucket, new BucketItem(fluid, new Item.Properties().setId(bucket).craftRemainder(Items.BUCKET).stacksTo(1))));
        return fluid;
    }

    private static <T extends Fluid> T register(String name, T fluid, int colour) {
        Registry.register(BuiltInRegistries.FLUID, StellarIndustries.id(name), fluid);
        COLOURS.put(fluid, colour);
        return fluid;
    }

    public static ItemStack bucket(String name) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(bucketKey(name)));
    }

    public static Block block(String name) {
        return BLOCKS.get(name);
    }
}
