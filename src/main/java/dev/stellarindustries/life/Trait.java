package dev.stellarindustries.life;

import dev.stellarindustries.StellarIndustries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/**
 * What a suit, or a shell worn over it, protects from and what else it can do. Each is an item tag {@code stellar_industries:trait/...}:
 * whatever carries the tag has the trait, so a new suit, also one of another mod, needs no code for what others can do already.
 */
public enum Trait {
    /** Keeps the air in. */
    SEALED,
    /** Warm through the night of the Moon and in pits where the Sun never shines. */
    NIGHT,
    RADIATION,
    /** Neither fire nor the glow of falling through the air gets through. */
    HEAT,
    LAMP,
    /** Jets that push where there is nothing to push against, twice as hard as those of every suit. */
    JETS,
    ARMOR;

    public final TagKey<Item> tag = TagKey.create(Registries.ITEM, StellarIndustries.id("trait/" + id()));

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean of(ItemStack stack) {
        return !stack.isEmpty() && stack.is(tag);
    }
}
