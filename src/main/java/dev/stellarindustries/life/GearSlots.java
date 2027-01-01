package dev.stellarindustries.life;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.air.BottleItem;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The suit and its two bottles, as slots of the usual inventory, above the one for the other hand. */
public final class GearSlots extends Slot {
    /** Their numbers in the inventory: after those of the game. */
    public static final int FIRST = 46, LAST = 48;
    private static final Identifier NO_SUIT = StellarIndustries.id("container/slot/suit"), NO_BOTTLE = StellarIndustries.id("container/slot/bottle");
    private final boolean suit;

    public GearSlots(Player player, int which) {
        super(new Worn(player), which, 77, 8 + 18 * which, Slot.Section.EQUIPMENT);
        suit = which == 0;
    }

    public static boolean fits(int which, ItemStack stack) {
        return which == 0 ? stack.getItem() instanceof SuitItem : stack.getItem() instanceof BottleItem;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return fits(suit ? 0 : 1, stack);
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public Identifier getNoItemIcon() {
        return suit ? NO_SUIT : NO_BOTTLE;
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
            if (stack.isEmpty() || fits(slot, stack)) {
                Gear.of(player).with(slot, stack.copy()).on(player);
            }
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
