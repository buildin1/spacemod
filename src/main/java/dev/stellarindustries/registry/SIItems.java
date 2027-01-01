package dev.stellarindustries.registry;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.air.BottleItem;
import dev.stellarindustries.flight.CarrierEntity;
import dev.stellarindustries.flight.RescueBeacon;
import dev.stellarindustries.flight.RocketItem;
import dev.stellarindustries.life.PackItem;
import dev.stellarindustries.life.ShellItem;
import dev.stellarindustries.life.SuitItem;
import dev.stellarindustries.relic.RelicMenu;
import dev.stellarindustries.relic.Relics;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.minecraft.core.Registry;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Every item that is not just a block. */
public final class SIItems {
    /** In the order in which they stand in the creative tab. */
    public static final List<Item> ALL = new ArrayList<>();

    public static final Item ROCKET_T1 = register("rocket_t1", RocketItem::new, new Item.Properties().stacksTo(1));
    public static final BottleItem OXYGEN_TANK_SMALL = bottle("oxygen_tank_small", 600), OXYGEN_TANK_MEDIUM = bottle("oxygen_tank_medium", 1200), OXYGEN_TANK_LARGE = bottle("oxygen_tank_large", 2400);

    public static final SuitItem ORBITAL_SUIT = register("orbital_suit", p -> new SuitItem(-50, p), new Item.Properties().stacksTo(1));
    public static final SuitItem LUNAR_SUIT = register("lunar_suit", p -> new SuitItem(-185, p), new Item.Properties().stacksTo(1));
    public static final ShellItem EMERGENCY_SUIT = shell("emergency_suit", 180), EVA_SHELL = shell("eva_shell", 0), ASSAULT_SHELL = shell("assault_shell", 0), CAVE_SHELL = shell("cave_shell", 0), LAVA_SHELL = shell("lava_shell", 0);
    public static final PackItem REENTRY_PACK = register("reentry_pack", PackItem::new, new Item.Properties().stacksTo(1));
    public static final Item STATION_KIT = register("station_kit", Item::new, new Item.Properties().stacksTo(1)), SATELLITE_CARRIER = register("satellite_carrier", CarrierEntity.Item::new, new Item.Properties().stacksTo(16)), RESCUE_BEACON = register("rescue_beacon", RescueBeacon::new, new Item.Properties().stacksTo(16));

    public static final Item SEPARATION_BLUEPRINT = register("separation_blueprint", Item::new, new Item.Properties().stacksTo(16).rarity(Rarity.RARE)), CRAB_BEARING = register("crab_bearing", Item::new, new Item.Properties().rarity(Rarity.RARE));
    public static final Item GATE_CARD = register("gate_card", Item::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final Item MAGNETIC_BOOTS = register("magnetic_boots", Item::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.FEET).setAsset(EquipmentAssets.IRON).build()));
    public static final Item BLINK_THRUSTER = register("blink_thruster", Relics.Blink::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)), STATIC_GLOVES = register("static_gloves", Relics.Gloves::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
    public static final Item CRAB_RELIC_CASE = register("crab_relic_case", p -> new RelicMenu.Case(() -> List.of(MAGNETIC_BOOTS, BLINK_THRUSTER, STATIC_GLOVES), p), new Item.Properties().stacksTo(16).rarity(Rarity.EPIC));

    static {
        for (String name : List.of("rocket_nose_t1", "rocket_hull_t1", "rocket_engine_t1", "basic_fins", "landing_legs", "flight_data",
                "basic_chip", "silicon_wafer", "solar_cell", "motor", "battery", "valve", "filter", "sealed_fabric", "pressure_glass_lens", "silica", "ilmenite", "lunar_ice", "helium3_dust", "rare_earth", "sensor", "small_rocket_tube",
                "raw_aluminum", "aluminum_dust", "aluminum_ingot", "aluminum_nugget", "aluminum_plate", "raw_tin", "tin_dust", "tin_ingot", "tin_nugget", "tin_plate", "raw_lead", "lead_dust", "lead_ingot", "lead_nugget", "lead_plate",
                "steel_ingot", "steel_nugget", "steel_plate", "titanium_ingot", "titanium_nugget", "titanium_plate",
                "iron_dust", "copper_dust", "gold_dust", "moon_fluff", "crab_glass", "suit_scrap", "heat_tile", "thermal_cloth", "lead_lining")) {
            register(name, Item::new, new Item.Properties());
        }
        for (EntityType<?> type : List.of(SIEntities.MOON_HARE, SIEntities.GLASS_CRAB, SIEntities.HOLLOW_SUIT, SIEntities.CRAB_KING)) {
            register(BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath() + "_spawn_egg", SpawnEggItem::new, new Item.Properties().spawns(type).dispensed(DispenseBehaviorIds.SPAWN_EGG));
        }
    }

    private SIItems() {
    }

    public static void init() {
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, StellarIndustries.id("main"), FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.stellar_industries.main"))
                .icon(() -> new ItemStack(ROCKET_T1))
                .displayItems((context, output) -> {
                    output.accept(ROCKET_T1);
                    SIBlocks.ITEMS.forEach(output::accept);
                    for (Item item : ALL) {
                        if (item != ROCKET_T1) {
                            output.accept(item);
                        }
                        if (item instanceof BottleItem bottle) {
                            output.accept(bottle.full());
                        }
                    }
                }).build());
    }

    private static ShellItem shell(String name, int air) {
        return register(name, p -> new ShellItem(air, p), new Item.Properties().stacksTo(1));
    }

    private static BottleItem bottle(String name, int size) {
        BottleItem item = register(name, p -> new BottleItem(size, p), new Item.Properties().stacksTo(1));
        FluidStorage.ITEM.registerForItems((stack, context) -> new BottleItem.Contents(context, size), item);
        return item;
    }

    private static <T extends Item> T register(String name, Function<Item.Properties, T> make, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, StellarIndustries.id(name));
        T item = Registry.register(BuiltInRegistries.ITEM, key, make.apply(properties.setId(key)));
        ALL.add(item);
        return item;
    }
}
