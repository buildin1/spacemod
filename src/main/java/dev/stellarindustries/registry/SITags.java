package dev.stellarindustries.registry;

import dev.stellarindustries.StellarIndustries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

public final class SITags {
    public static final TagKey<Item> OXYGEN_BOTTLES = TagKey.create(Registries.ITEM, StellarIndustries.id("oxygen_bottles"));

    /** What the surface of the Moon is made of, dust to basalt. */
    public static final TagKey<Block> MOON_GROUND = TagKey.create(Registries.BLOCK, StellarIndustries.id("moon_ground"));

    /** Air does not get through these, whatever their shape. */
    public static final TagKey<Block> AIRTIGHT = TagKey.create(Registries.BLOCK, StellarIndustries.id("airtight"));

    /** Magnetic boots hold on these. */
    public static final TagKey<Block> MAGNETIC = TagKey.create(Registries.BLOCK, StellarIndustries.id("magnetic"));

    private SITags() {
    }
}
