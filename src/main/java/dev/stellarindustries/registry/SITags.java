package dev.stellarindustries.registry;

import dev.stellarindustries.StellarIndustries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

public final class SITags {
    public static final TagKey<Item> OXYGEN_BOTTLES = TagKey.create(Registries.ITEM, StellarIndustries.id("oxygen_bottles"));

    private SITags() {
    }
}
