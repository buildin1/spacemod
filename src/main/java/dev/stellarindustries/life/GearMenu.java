package dev.stellarindustries.life;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.air.BottleItem;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The window for the suit and its bottles. */
public final class GearMenu extends AbstractContainerMenu {
    public static final int INVENTORY_X = 22, INVENTORY_Y = 107, SLOT_X = 88;
    public static final int[] SLOT_Y = {24, 45, 66};
    public static final MenuType<GearMenu> TYPE = Registry.register(BuiltInRegistries.MENU, StellarIndustries.id("gear"), new MenuType<>(GearMenu::new, FeatureFlags.VANILLA_SET));

    static void init() {
    }

    public static void open(ServerPlayer player) {
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new GearMenu(id, inventory, new Worn(p)), Component.translatable("gui.stellar_industries.gear")));
    }

    private GearMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(3));
    }

    private GearMenu(int id, Inventory inventory, Container worn) {
        super(TYPE, id);
        for (int i = 0; i < 3; i++) {
            boolean suit = i == 0;
            addSlot(new Slot(worn, i, SLOT_X, SLOT_Y[i], Slot.Section.EQUIPMENT) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return suit ? stack.getItem() instanceof SuitItem : stack.getItem() instanceof BottleItem;
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem().copy(), was = stack.copy();
        if (index < 3 ? !moveItemStackTo(stack, 3, slots.size(), true) : !moveItemStackTo(stack, 0, 3, false)) {
            return ItemStack.EMPTY;
        }
        slot.setByPlayer(stack);
        return stack.getCount() == was.getCount() ? ItemStack.EMPTY : was;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    /** Looks straight at what is worn, which changes while one breathes. */
    private record Worn(Player player) implements Container {
        @Override
        public int getContainerSize() {
            return 3;
        }

        @Override
        public boolean isEmpty() {
            return false;
        }

        @Override
        public ItemStack getItem(int slot) {
            return Gear.of(player).get(slot);
        }

        @Override
        public ItemStack removeItem(int slot, int count) {
            return removeItemNoUpdate(slot);
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            ItemStack was = getItem(slot).copy();
            setItem(slot, ItemStack.EMPTY);
            return was;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            Gear.of(player).with(slot, stack.copy()).on(player);
        }

        @Override
        public void setChanged() {
        }

        @Override
        public boolean stillValid(Player p) {
            return true;
        }

        @Override
        public void clearContent() {
            Gear.NONE.on(player);
        }
    }
}
