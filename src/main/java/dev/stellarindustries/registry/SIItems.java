package dev.stellarindustries.registry;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.flight.RocketItem;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.function.Function;

public final class SIItems {
    public static final Item ROCKET_T1 = register("rocket_t1", RocketItem::new, new Item.Properties().stacksTo(1));

    private SIItems() {
    }

    public static void init() {
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, StellarIndustries.id("main"), FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.stellar_industries.main"))
                .icon(() -> new ItemStack(ROCKET_T1))
                .displayItems((context, output) -> {
                    output.accept(ROCKET_T1);
                    SIBlocks.ITEMS.forEach(output::accept);
                }).build());
    }

    private static Item register(String name, Function<Item.Properties, Item> make, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, StellarIndustries.id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, make.apply(properties.setId(key)));
    }
}
