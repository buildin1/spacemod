package dev.stellarindustries.journal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.stellarindustries.StellarIndustries;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

import java.util.List;

/**
 * One chapter of the logbook, from {@code data/<name>/stellar_industries/journal/<chapter>.json}. Other mods add theirs the same way.
 *
 * @param order where it stands among the others
 * @param place what is drawn on its tab: earth, station or moon, or anything else for its first step's picture
 */
public record Chapter(int order, String title, String place, List<Step> steps) {
    public static final ResourceKey<Registry<Chapter>> KEY = ResourceKey.createRegistryKey(StellarIndustries.id("journal"));

    /**
     * @param text  a translation key; the same with {@code .more} says it in more detail
     * @param icon  what is shown moving beside it
     * @param check what has to be true, see {@link Checks}
     * @param of    what about, an item for example
     * @param needs what one should have for it
     * @param gift  what Number Seven sends for it
     */
    public record Step(String id, String text, Item icon, Identifier check, String of, List<Item> needs, List<Gift> gift) {
        static final Codec<Step> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("id").forGetter(Step::id),
                Codec.STRING.fieldOf("text").forGetter(Step::text),
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("icon").forGetter(Step::icon),
                Identifier.CODEC.fieldOf("check").forGetter(Step::check),
                Codec.STRING.optionalFieldOf("of", "").forGetter(Step::of),
                BuiltInRegistries.ITEM.byNameCodec().listOf().optionalFieldOf("needs", List.of()).forGetter(Step::needs),
                Gift.CODEC.listOf().optionalFieldOf("gift", List.of()).forGetter(Step::gift)).apply(i, Step::new));
    }

    public record Gift(Item item, int count) {
        static final Codec<Gift> CODEC = RecordCodecBuilder.create(i -> i.group(BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").forGetter(Gift::item), Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(Gift::count)).apply(i, Gift::new));
    }

    private static final Codec<Chapter> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("order").forGetter(Chapter::order),
            Codec.STRING.fieldOf("title").forGetter(Chapter::title),
            Codec.STRING.optionalFieldOf("place", "").forGetter(Chapter::place),
            Step.CODEC.listOf().fieldOf("steps").forGetter(Chapter::steps)).apply(i, Chapter::new));

    static void init() {
        DynamicRegistries.registerSynced(KEY, CODEC);
    }
}
