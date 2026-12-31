package dev.stellarindustries.machine;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;

import java.util.List;
import java.util.Optional;

/** What a machine makes of what. One kind for every machine, all written the same way. */
public final class MachineRecipe implements Recipe<MachineRecipe.Input> {
    /** @param chance how often it comes, 1 is always */
    public record Out(ItemStackTemplate item, float chance) {
        static final Codec<Out> CODEC = RecordCodecBuilder.create(i -> i.group(
                ItemStackTemplate.MAP_CODEC.forGetter(Out::item),
                Codec.floatRange(0, 1).optionalFieldOf("chance", 1f).forGetter(Out::chance)).apply(i, Out::new));
        static final StreamCodec<RegistryFriendlyByteBuf, Out> STREAM = StreamCodec.composite(ItemStackTemplate.STREAM_CODEC, Out::item, ByteBufCodecs.FLOAT, Out::chance, Out::new);
    }

    public record In(Ingredient item, int count) {
        static final Codec<In> CODEC = RecordCodecBuilder.create(i -> i.group(
                Ingredient.CODEC.fieldOf("item").forGetter(In::item),
                Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(In::count)).apply(i, In::new));
        static final StreamCodec<RegistryFriendlyByteBuf, In> STREAM = StreamCodec.composite(Ingredient.CONTENTS_STREAM_CODEC, In::item, ByteBufCodecs.VAR_INT, In::count, In::new);
    }

    /** @param mb thousandths of a bucket */
    public record Liquid(Fluid fluid, int mb) {
        static final Codec<Liquid> CODEC = RecordCodecBuilder.create(i -> i.group(
                BuiltInRegistries.FLUID.byNameCodec().fieldOf("fluid").forGetter(Liquid::fluid),
                Codec.intRange(1, 1_000_000).fieldOf("mb").forGetter(Liquid::mb)).apply(i, Liquid::new));
        static final StreamCodec<RegistryFriendlyByteBuf, Liquid> STREAM = StreamCodec.composite(ByteBufCodecs.registry(Registries.FLUID), Liquid::fluid, ByteBufCodecs.VAR_INT, Liquid::mb, Liquid::new);
    }

    /** Everything that is in the machine to begin with. */
    public record Input(List<ItemStack> items, List<Tank> tanks) implements RecipeInput {
        @Override
        public ItemStack getItem(int index) {
            return items.get(index);
        }

        @Override
        public int size() {
            return items.size();
        }

        @Override
        public boolean isEmpty() {
            return items.stream().allMatch(ItemStack::isEmpty) && tanks.stream().allMatch(t -> t.amount == 0);
        }
    }

    /** The type and the way it is written, for one machine. */
    public static final class Kind {
        public final RecipeType<MachineRecipe> type;
        public final RecipeSerializer<MachineRecipe> serializer;

        public Kind(String name) {
            type = new RecipeType<>() {
                @Override
                public String toString() {
                    return name;
                }
            };
            MapCodec<MachineRecipe> codec = RecordCodecBuilder.mapCodec(i -> i.group(
                    In.CODEC.listOf().optionalFieldOf("ingredients", List.of()).forGetter(r -> r.items),
                    Liquid.CODEC.listOf().optionalFieldOf("fluids", List.of()).forGetter(r -> r.liquids),
                    Out.CODEC.listOf().optionalFieldOf("results", List.of()).forGetter(r -> r.results),
                    Liquid.CODEC.listOf().optionalFieldOf("fluid_results", List.of()).forGetter(r -> r.liquidResults),
                    Codec.intRange(0, 100_000_000).optionalFieldOf("energy", 0).forGetter(r -> r.energy),
                    Codec.intRange(1, 1_000_000).fieldOf("ticks").forGetter(r -> r.ticks)
            ).apply(i, (a, b, c, d, e, t) -> new MachineRecipe(this, a, b, c, d, e, t)));
            StreamCodec<RegistryFriendlyByteBuf, MachineRecipe> stream = StreamCodec.composite(
                    In.STREAM.apply(ByteBufCodecs.list()), r -> r.items,
                    Liquid.STREAM.apply(ByteBufCodecs.list()), r -> r.liquids,
                    Out.STREAM.apply(ByteBufCodecs.list()), r -> r.results,
                    Liquid.STREAM.apply(ByteBufCodecs.list()), r -> r.liquidResults,
                    ByteBufCodecs.VAR_INT, r -> r.energy,
                    ByteBufCodecs.VAR_INT, r -> r.ticks,
                    (a, b, c, d, e, t) -> new MachineRecipe(this, a, b, c, d, e, t));
            serializer = new RecipeSerializer<>(codec, stream);
        }
    }

    private final Kind kind;
    private final List<In> items;
    private final List<Liquid> liquids;
    private final List<Out> results;
    private final List<Liquid> liquidResults;
    private final int energy, ticks;

    private MachineRecipe(Kind kind, List<In> items, List<Liquid> liquids, List<Out> results, List<Liquid> liquidResults, int energy, int ticks) {
        this.kind = kind;
        this.items = items;
        this.liquids = liquids;
        this.results = results;
        this.liquidResults = liquidResults;
        this.energy = energy;
        this.ticks = ticks;
    }

    public List<In> items() {
        return items;
    }

    public List<Liquid> liquids() {
        return liquids;
    }

    public List<Out> results() {
        return results;
    }

    public List<Liquid> liquidResults() {
        return liquidResults;
    }

    public int energy() {
        return energy;
    }

    public int ticks() {
        return ticks;
    }

    @Override
    public boolean matches(Input input, Level level) {
        for (In in : items) {
            int there = 0;
            for (ItemStack s : input.items) {
                there += in.item.test(s) ? s.getCount() : 0;
            }
            if (there < in.count) {
                return false;
            }
        }
        for (Liquid l : liquids) {
            if (input.tanks.stream().noneMatch(t -> t.fluid() == l.fluid && t.level() >= l.mb)) {
                return false;
            }
        }
        return true;
    }

    /** Whether this could ever go into the machine for this recipe. */
    public boolean wants(ItemStack stack) {
        return items.stream().anyMatch(in -> in.item.test(stack));
    }

    /** Takes what the recipe uses up. */
    public void consume(List<ItemStack> from, List<Tank> tanks) {
        for (In in : items) {
            int left = in.count;
            for (ItemStack s : from) {
                if (left > 0 && in.item.test(s)) {
                    int n = Math.min(left, s.getCount());
                    s.shrink(n);
                    left -= n;
                }
            }
        }
        for (Liquid l : liquids) {
            for (Tank t : tanks) {
                if (t.spec().way() != Tank.Way.OUT && t.fluid() == l.fluid && t.level() >= l.mb) {
                    t.take(l.mb);
                    break;
                }
            }
        }
    }

    @Override
    public ItemStack assemble(Input input) {
        return results.isEmpty() ? ItemStack.EMPTY : results.getFirst().item.create();
    }

    @Override
    public boolean isSpecial() {
        return true; // not for the recipe book of the crafting table
    }

    @Override
    public boolean showNotification() {
        return false;
    }

    @Override
    public String group() {
        return "";
    }

    @Override
    public RecipeSerializer<MachineRecipe> getSerializer() {
        return kind.serializer;
    }

    @Override
    public RecipeType<MachineRecipe> getType() {
        return kind.type;
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.CRAFTING_MISC;
    }

    /** Only for what a recipe with a chance may leave behind. */
    Optional<ItemStack> roll(Out out, float luck) {
        return out.chance >= 1 || luck < out.chance ? Optional.of(out.item.create()) : Optional.empty();
    }
}
