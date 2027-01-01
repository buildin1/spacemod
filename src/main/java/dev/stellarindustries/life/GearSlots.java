package dev.stellarindustries.life;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.air.BottleItem;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** What is worn in space, as slots of the usual inventory: suit, shell and pack above the one for the other hand, the bottles below the crafting. */
public final class GearSlots extends Slot {
    /** Their numbers in the inventory: after those of the game. */
    public static final int FIRST = 46, LAST = FIRST + Gear.SLOTS - 1;
    /** Where they stand, in the numbers of {@link Gear}. */
    private static final int[][] AT = {{77, 8}, {134, 62}, {152, 62}, {77, 26}, {77, 44}}, CREATIVE = {{130, 11}, {139, 29}, {157, 29}, {148, 11}, {166, 11}};
    private static final Identifier[] EMPTY = {StellarIndustries.id("container/slot/suit"), StellarIndustries.id("container/slot/bottle"), StellarIndustries.id("container/slot/bottle"), StellarIndustries.id("container/slot/shell"), StellarIndustries.id("container/slot/pack")};
    private final int which;

    public GearSlots(Player player, int which) {
        super(new Worn(player), which, AT[which][0], AT[which][1], Slot.Section.EQUIPMENT);
        this.which = which;
    }

    public static boolean fits(int which, ItemStack stack) {
        return switch (which) {
            case Gear.SUIT -> stack.getItem() instanceof SuitItem;
            case Gear.LEFT, Gear.RIGHT -> stack.getItem() instanceof BottleItem;
            case Gear.SHELL -> stack.getItem() instanceof ShellItem;
            default -> stack.getItem() instanceof PackItem;
        };
    }

    /** Where one of them stands in the window. */
    public static int[] at(int which, boolean creative) {
        return (creative ? CREATIVE : AT)[which];
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return fits(which, stack);
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public Identifier getNoItemIcon() {
        return EMPTY[which];
    }

    /** Looks straight at what is worn, which changes while one breathes. */
    private record Worn(Player player) implements Container {
        @Override
        public int getContainerSize() {
            return Gear.SLOTS;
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
