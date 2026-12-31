package dev.stellarindustries.relic;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.registry.SIItems;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.function.Supplier;

/** One of three. The case is only gone once somebody has chosen. */
public final class RelicMenu extends AbstractContainerMenu {
    public static final MenuType<RelicMenu> TYPE = Registry.register(BuiltInRegistries.MENU, StellarIndustries.id("relic"), new MenuType<>(RelicMenu::new, FeatureFlags.VANILLA_SET));

    private RelicMenu(int id, Inventory inventory) {
        super(TYPE, id);
    }

    public static void init() {
    }

    /** What is in the case that this person holds. */
    public static List<Item> choices(Player player) {
        for (InteractionHand hand : InteractionHand.values()) {
            if (player.getItemInHand(hand).getItem() instanceof Case c) {
                return c.choices.get();
            }
        }
        return List.of();
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        List<Item> all = choices(player);
        if (button < 0 || button >= all.size() || !(player instanceof ServerPlayer p)) {
            return false;
        }
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = p.getItemInHand(hand);
            if (held.getItem() instanceof Case) {
                held.shrink(1);
                p.getInventory().placeItemBackInInventory(new ItemStack(all.get(button)), Prediction.SERVER_ONLY);
                p.level().playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8f, 1.3f);
                p.closeContainer();
                return true;
            }
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return !choices(player).isEmpty();
    }

    public static final class Case extends Item {
        private final Supplier<List<Item>> choices;

        public Case(Supplier<List<Item>> choices, Properties properties) {
            super(properties);
            this.choices = choices;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer p) {
                p.openMenu(new SimpleMenuProvider((id, inventory, who) -> new RelicMenu(id, inventory), Component.translatable("gui.stellar_industries.relic")));
            }
            return InteractionResult.SUCCESS;
        }
    }
}
