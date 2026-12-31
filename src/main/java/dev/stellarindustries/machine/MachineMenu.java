package dev.stellarindustries.machine;

import dev.stellarindustries.registry.SIMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

/** The window of any machine, on both sides. */
public final class MachineMenu extends AbstractContainerMenu {
    public static final int INVENTORY_X = 22, INVENTORY_Y = 107;

    public final MachineType type;
    public final BlockPos pos;
    private final Container container;
    private final ContainerData data;

    /** On the client, where only the place is known. */
    public MachineMenu(int id, Inventory inventory, BlockPos pos) {
        this(id, inventory, ((MachineBlock) inventory.player.level().getBlockState(pos).getBlock()).machine(), null, new SimpleContainerData(MachineEntity.DATA), pos);
    }

    MachineMenu(int id, Inventory inventory, MachineType type, @org.jspecify.annotations.Nullable MachineEntity m, ContainerData data, BlockPos pos) {
        super(SIMachines.MENU, id);
        this.type = type;
        this.pos = pos;
        this.data = data;
        container = m != null ? m : new SimpleContainer(type.slots.size());
        for (int i = 0; i < type.slots.size(); i++) {
            MachineType.SlotSpec s = type.slots.get(i);
            Slot.Section section = switch (s.role()) {
                case INPUT, DRAIN -> Slot.Section.INPUT;
                case FUEL -> Slot.Section.FUEL;
                case FILL, OUTPUT -> Slot.Section.RESULT;
            };
            addSlot(new Slot(container, i, s.x(), s.y(), section) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return m != null ? m.canPlaceItem(getContainerSlot(), stack) : s.role() != MachineType.Role.OUTPUT;
                }
            });
        }
        addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
        addDataSlots(data);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem(), was = stack.copy();
        int own = type.slots.size();
        if (index < own ? !moveItemStackTo(stack, own, slots.size(), true) : !moveItemStackTo(stack, 0, own, false)) {
            return ItemStack.EMPTY;
        }
        slot.setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
        if (stack.getCount() == was.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return was;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }

    // ---- what the window shows -------------------------------------------------------------------------------

    public MachineLogic.State state() {
        return MachineLogic.State.values()[Math.clamp(data.get(MachineEntity.D_STATE), 0, MachineLogic.State.values().length - 1)];
    }

    public int note() {
        return data.get(MachineEntity.D_NOTE);
    }

    public int progress() {
        return data.get(MachineEntity.D_PROGRESS);
    }

    public int total() {
        return data.get(MachineEntity.D_TOTAL);
    }

    public long power() {
        return data.get(MachineEntity.D_POWER) | (long) data.get(MachineEntity.D_POWER + 1) << 15;
    }

    public int rate() {
        return data.get(MachineEntity.D_RATE);
    }

    public Fluid fluid(int tank) {
        return BuiltInRegistries.FLUID.byId(data.get(MachineEntity.D_TANKS + 3 * tank));
    }

    public int level(int tank) {
        return data.get(MachineEntity.D_TANKS + 3 * tank + 1) | data.get(MachineEntity.D_TANKS + 3 * tank + 2) << 15;
    }

    /** One of the three numbers a machine keeps for itself. */
    public int extra(int i) {
        return data.get(MachineEntity.D_A + i);
    }

    public ItemStack shown(int slot) {
        return slots.get(slot).getItem();
    }
}
