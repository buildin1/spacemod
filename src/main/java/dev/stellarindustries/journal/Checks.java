package dev.stellarindustries.journal;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.air.Air;
import dev.stellarindustries.core.flight.Stop;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.life.Gear;
import dev.stellarindustries.world.Places;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

/** What a step of the logbook can wait for. It only looks at how things are, never at the order in which they came. */
public final class Checks {
    /** @see Chapter.Step#of */
    public interface Check {
        boolean done(ServerPlayer player, String of);
    }

    private static final Map<Identifier, Check> ALL = new HashMap<>();
    /** Has it in the inventory. */
    public static final Identifier ITEM = StellarIndustries.id("item");

    private Checks() {
    }

    public static void register(Identifier id, Check check) {
        if (ALL.putIfAbsent(id, check) != null) {
            throw new IllegalArgumentException(id + " is there already");
        }
    }

    static boolean done(ServerPlayer player, Chapter.Step step) {
        Check check = ALL.get(step.check());
        return check != null && check.done(player, step.of());
    }

    private static Item item(String name) {
        return BuiltInRegistries.ITEM.getValue(Identifier.parse(name));
    }

    private static boolean rocket(ServerPlayer p, Predicate<RocketEntity> is) {
        return p.level().getEntitiesOfClass(RocketEntity.class, p.getBoundingBox().inflate(16), r -> r.built() >= 1 && !r.isRescue() && is.test(r)).size() > 0;
    }

    static void init() {
        register(ITEM, (p, of) -> {
            Predicate<ItemStack> is = of.startsWith("#") ? s -> s.is(TagKey.create(Registries.ITEM, Identifier.parse(of.substring(1)))) : s -> s.is(item(of));
            Gear gear = Gear.of(p); // what one wears counts too
            for (int i = 0; i < Gear.SLOTS; i++) {
                if (is.test(gear.get(i))) {
                    return true;
                }
            }
            return p.getInventory().contains(is);
        });
        register(StellarIndustries.id("placed"), (p, of) -> p.getStats().getValue(Stats.ITEM_USED.get(item(of))) > 0);
        register(StellarIndustries.id("killed"), (p, of) -> p.getStats().getValue(Stats.ENTITY_KILLED.get(BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse(of)))) > 0);
        register(StellarIndustries.id("in_world"), (p, of) -> p.level().dimension().identifier().toString().equals(of));
        register(StellarIndustries.id("event"), (p, of) -> Journal.of(p).seen().contains(of));
        register(StellarIndustries.id("rocket"), (p, of) -> rocket(p, r -> true));
        register(StellarIndustries.id("rocket_ready"), (p, of) -> rocket(p, r -> r.fuelLevel() >= r.fuelForReturn()));
        register(StellarIndustries.id("flying"), (p, of) -> p.getVehicle() instanceof RocketEntity r && r.flying());
        register(StellarIndustries.id("suit"), (p, of) -> Gear.of(p).closed());
        register(StellarIndustries.id("oxygen"), (p, of) -> Gear.of(p).oxygen() >= Integer.parseInt(of));
        register(StellarIndustries.id("own_air"), (p, of) -> Places.airless(p.level().dimension()) && p.level().dimension().identifier().toString().equals(of) && Air.of(p.level()).filled(p.blockPosition()) && !inside(p, "stellar_industries:moon_base"));
        register(StellarIndustries.id("inside"), Checks::inside);
        register(StellarIndustries.id("at"), (p, of) -> !(p.getVehicle() instanceof RocketEntity r && r.flying()) && Places.stop(p.level().dimension(), p.getZ()) instanceof Stop s && s.id().equals(of));
    }

    private static boolean inside(ServerPlayer p, String structure) {
        ServerLevel level = p.level();
        var key = ResourceKey.create(Registries.STRUCTURE, Identifier.parse(structure));
        return level.structureManager().getStructureWithPieceAt(p.blockPosition(), s -> s.is(key)) != null;
    }
}
