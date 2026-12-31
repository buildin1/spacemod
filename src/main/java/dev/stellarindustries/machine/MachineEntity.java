package dev.stellarindustries.machine;

import dev.stellarindustries.registry.SIMachines;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ContainerStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.storage.base.CombinedStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.FilteringStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleVariantStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/** Any machine: its things, its power, its tanks, and how far it is with its work. What it does with them is up to its {@link MachineLogic}. */
public final class MachineEntity extends BaseContainerBlockEntity implements WorldlyContainer, ExtendedMenuProvider<BlockPos> {
    /** Numbers every open window is told. */
    static final int DATA = 24, D_STATE = 0, D_NOTE = 1, D_PROGRESS = 2, D_TOTAL = 3, D_POWER = 4, D_RATE = 6, D_TANKS = 8, D_A = 20;

    /** Set by the client: what a machine in sight does there every tick. */
    public static Consumer<MachineEntity> clientTick = m -> {
    };

    public final MachineType type;
    public final Power.Cell power;
    public final List<Tank> tanks;
    private NonNullList<ItemStack> items;
    private MachineLogic.State state = MachineLogic.State.IDLE;
    /** Says more about the state, see the texts {@code note.stellar_industries}. */
    public int note;
    public int progress, total;
    /** Power made or used in the last tick. */
    public int rate;
    /** For whatever the logic wants to remember, and the window to show. These three are saved. */
    public int a, b, c;
    /** For whatever the logic can find out again. */
    public @Nullable Object memo;
    /** Something in the machine has changed since the logic last looked. */
    public boolean stale = true;
    /** Client: how its parts are moving at the moment. */
    public @Nullable Object motion;
    private boolean tell;
    private int told;
    private int age;

    public MachineEntity(BlockPos pos, BlockState block) {
        super(SIMachines.ENTITY, pos, block);
        type = ((MachineBlock) block.getBlock()).machine();
        items = NonNullList.withSize(type.slots.size(), ItemStack.EMPTY);
        power = new Power.Cell(type.capacity, type.powerIn, type.powerOut, () -> {
        });
        List<Tank> t = new ArrayList<>();
        type.tanks.forEach(spec -> t.add(new Tank(spec, this::contentChanged)));
        tanks = List.copyOf(t);
    }

    public MachineLogic.State state() {
        return state;
    }

    public int age() {
        return age;
    }

    private void contentChanged() {
        stale = true;
        setChanged();
    }

    // ---- every tick -----------------------------------------------------------------------------------------

    void serverTick(ServerLevel level) {
        age++;
        rate = 0;
        long before = power.stored();
        int noted = note;
        pourSlots();
        MachineLogic.State now = type.logic.tick(this, level);
        if (now != state || noted != note) {
            state = now;
            tell = true;
        }
        if (age % 4 == 0) {
            pushOut(level);
        }
        if (type.powerOut > 0) {
            pushPower(level);
        }
        if (power.stored() != before || state == MachineLogic.State.RUNNING) {
            level.blockEntityChanged(worldPosition);
        }
        if (stale && age % 10 == 0 && told != look()) {
            tell = true;
        }
        if (tell) {
            tell = false;
            told = look();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Whoever is near should see what is in the machine now. */
    public void show() {
        tell = true;
    }

    /** A number that changes when the machine looks different from outside. */
    private int look() {
        int h = 7;
        for (ItemStack s : items) {
            h = h * 31 + (s.isEmpty() ? 0 : BuiltInRegistries.ITEM.getId(s.getItem()) + 1);
        }
        for (Tank t : tanks) {
            h = h * 31 + BuiltInRegistries.FLUID.getId(t.fluid()) * 40 + t.level() * 16 / t.size();
        }
        return h;
    }

    /** Buckets and bottles in their slots. */
    private void pourSlots() {
        for (int i = 0; i < items.size(); i++) {
            MachineType.Role role = type.slots.get(i).role();
            if (role != MachineType.Role.DRAIN && role != MachineType.Role.FILL || items.get(i).isEmpty()) {
                continue;
            }
            Storage<FluidVariant> held = held(i);
            if (held == null) {
                continue;
            }
            for (Tank t : tanks) {
                if (role == MachineType.Role.DRAIN && t.spec().way() != Tank.Way.OUT) {
                    StorageUtil.move(held, t, v -> true, Long.MAX_VALUE, null);
                } else if (role == MachineType.Role.FILL && t.spec().way() != Tank.Way.IN) {
                    StorageUtil.move(t, held, v -> true, Long.MAX_VALUE, null);
                }
            }
        }
    }

    /** What a thing in a slot holds or could hold, or null when it is nothing of that kind. */
    public @Nullable Storage<FluidVariant> held(int slot) {
        return ContainerItemContext.ofSingleSlot(ContainerStorage.of(this, null).getSlot(slot)).find(FluidStorage.ITEM);
    }

    private void pushOut(ServerLevel level) {
        for (Direction side : Direction.values()) {
            Storage<FluidVariant> own = fluids(side);
            if (own == null || !own.supportsExtraction() || tanks.stream().allMatch(t -> t.amount == 0 || t.spec().way() == Tank.Way.IN)) {
                continue;
            }
            BlockPos next = worldPosition.relative(side);
            if (level.getBlockState(next).getBlock() instanceof LineBlock line) {
                if (line.kind() == LineBlock.Kind.FLUID) {
                    Lines.of(level).wake(next, line.kind());
                }
            } else {
                Storage<FluidVariant> other = FluidStorage.SIDED.find(level, next, side.getOpposite());
                if (other != null && other.supportsInsertion()) {
                    StorageUtil.move(own, other, v -> true, 500 * Tank.MB, null);
                }
            }
        }
    }

    private void pushPower(ServerLevel level) {
        for (Direction side : Direction.values()) {
            BlockPos next = worldPosition.relative(side);
            if (level.getBlockState(next).getBlock() instanceof LineBlock line) {
                if (line.kind() == LineBlock.Kind.POWER) {
                    Lines.of(level).wake(next, line.kind());
                }
            } else if (power.stored() > 0) {
                Power other = Power.SIDED.find(level, next, side.getOpposite());
                if (other != null && other.takes() && !(other.gives() && power.takes())) { // two stores would pass it back and forth
                    power.extract(other.insert(power.extract(Long.MAX_VALUE, true), false), false);
                }
            }
        }
    }

    // ---- what the logic needs --------------------------------------------------------------------------------

    /** The things in slots of a kind. They are the real ones, not copies; call {@link #setChanged} after changing them. */
    public List<ItemStack> in(MachineType.Role role) {
        List<ItemStack> found = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            if (type.slots.get(i).role() == role) {
                found.add(items.get(i));
            }
        }
        return found;
    }

    public int slot(MachineType.Role role) {
        for (int i = 0; i < items.size(); i++) {
            if (type.slots.get(i).role() == role) {
                return i;
            }
        }
        return -1;
    }

    /** Puts what was made into the slots for it. @return false when it does not all fit, and then nothing has been done unless {@code force} */
    public boolean output(List<ItemStack> made, boolean simulate) {
        ItemStack[] now = new ItemStack[items.size()];
        for (int i = 0; i < now.length; i++) {
            now[i] = items.get(i).copy();
        }
        for (ItemStack one : made) {
            int left = one.getCount();
            for (int pass = 0; pass < 2 && left > 0; pass++) { // first where there is some already
                for (int i = 0; i < now.length && left > 0; i++) {
                    if (type.slots.get(i).role() != MachineType.Role.OUTPUT) {
                        continue;
                    }
                    if (pass == 0 && !now[i].isEmpty() && ItemStack.isSameItemSameComponents(now[i], one)) {
                        int n = Math.min(left, now[i].getMaxStackSize() - now[i].getCount());
                        now[i].grow(n);
                        left -= n;
                    } else if (pass == 1 && now[i].isEmpty()) {
                        int n = Math.min(left, one.getMaxStackSize());
                        now[i] = one.copyWithCount(n);
                        left -= n;
                    }
                }
            }
            if (left > 0) {
                return false;
            }
        }
        if (!simulate) {
            for (int i = 0; i < now.length; i++) {
                if (type.slots.get(i).role() == MachineType.Role.OUTPUT) {
                    items.set(i, now[i]);
                }
            }
            contentChanged();
        }
        return true;
    }

    public MachineRecipe.Input input() {
        return new MachineRecipe.Input(in(MachineType.Role.INPUT), tanks);
    }

    /** How long a thing burns, in ticks. */
    public int burnTime(ServerLevel level, ItemStack fuel) {
        return net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt.getFromItem(fuel, DataComponents.COOKING_FUEL, net.minecraft.world.item.component.CookingFuel::burnTime, getLootContext(level), 0);
    }

    /** What pipes on this side reach, or null. */
    public @Nullable Storage<FluidVariant> fluids(@Nullable Direction side) {
        if (tanks.isEmpty()) {
            return null;
        }
        List<Storage<FluidVariant>> parts = new ArrayList<>();
        for (Tank t : tanks) {
            parts.add(switch (t.spec().way()) {
                case IN -> FilteringStorage.insertOnlyOf(t);
                case OUT -> FilteringStorage.extractOnlyOf(t);
                case BOTH -> side == null ? t : side == Direction.DOWN ? FilteringStorage.extractOnlyOf(t) : FilteringStorage.insertOnlyOf(t);
            });
        }
        return parts.size() == 1 ? parts.getFirst() : new CombinedStorage<>(parts);
    }

    // ---- things ----------------------------------------------------------------------------------------------

    @Override
    protected Component getDefaultName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
        stale = true;
    }

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    public void setChanged() {
        stale = true;
        super.setChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return switch (type.slots.get(slot).role()) {
            case OUTPUT -> false;
            case FUEL -> stack.has(DataComponents.COOKING_FUEL);
            case DRAIN, FILL -> ContainerItemContext.withConstant(stack).find(FluidStorage.ITEM) != null;
            case INPUT -> type.logic.wants(this, stack);
        };
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        int[] all = new int[items.size()];
        int n = 0;
        for (int i = 0; i < all.length; i++) {
            boolean out = switch (type.slots.get(i).role()) {
                case OUTPUT -> true;
                case INPUT, FUEL -> false;
                case DRAIN, FILL -> side == Direction.DOWN;
            };
            if (out == (side == Direction.DOWN) || type.slots.get(i).role() == MachineType.Role.OUTPUT && side != Direction.UP) {
                all[n++] = i;
            }
        }
        return Arrays.copyOf(all, n);
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        MachineType.Role role = type.slots.get(slot).role();
        if (role == MachineType.Role.DRAIN || role == MachineType.Role.FILL) { // only when it is done with it
            Storage<FluidVariant> held = held(slot);
            if (held == null) {
                return true;
            }
            for (var view : held) {
                boolean empty = view.isResourceBlank() || view.getAmount() == 0;
                if (role == MachineType.Role.DRAIN && !empty || role == MachineType.Role.FILL && view.getAmount() < view.getCapacity()) {
                    return false;
                }
            }
            return true;
        }
        return role == MachineType.Role.OUTPUT;
    }

    // ---- window ----------------------------------------------------------------------------------------------

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new MachineMenu(id, inventory, type, this, new ContainerData() {
            @Override
            public int get(int i) {
                return number(i);
            }

            @Override
            public void set(int i, int value) {
            }

            @Override
            public int getCount() {
                return DATA;
            }
        }, worldPosition);
    }

    @Override
    public BlockPos getScreenOpeningData(ServerPlayer player) {
        return worldPosition;
    }

    /** Numbers travel to windows with 16 bits each, so large ones take two. */
    private int number(int i) {
        if (i >= D_TANKS && i < D_A) {
            int t = (i - D_TANKS) / 3;
            if (t >= tanks.size()) {
                return 0;
            }
            Tank tank = tanks.get(t);
            return switch ((i - D_TANKS) % 3) {
                case 0 -> BuiltInRegistries.FLUID.getId(tank.fluid());
                case 1 -> tank.level() & 0x7FFF;
                default -> tank.level() >> 15;
            };
        }
        return switch (i) {
            case D_STATE -> state.ordinal();
            case D_NOTE -> note;
            case D_PROGRESS -> Math.min(progress, 32000);
            case D_TOTAL -> Math.min(total, 32000);
            case D_POWER -> (int) (power.stored() & 0x7FFF);
            case D_POWER + 1 -> (int) (power.stored() >> 15);
            case D_RATE -> rate;
            case D_A -> a;
            case D_A + 1 -> b;
            case D_A + 2 -> c;
            default -> 0;
        };
    }

    // ---- data ------------------------------------------------------------------------------------------------

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        items = NonNullList.withSize(type.slots.size(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(in, items);
        power.set(in.getLongOr("power", 0));
        for (int i = 0; i < tanks.size(); i++) {
            Tank t = tanks.get(i);
            in.child("tank_" + i).ifPresentOrElse(v -> SingleVariantStorage.readValue(t, FluidVariant.CODEC, FluidVariant::blank, v), () -> {
                t.variant = FluidVariant.blank();
                t.amount = 0;
            });
        }
        progress = in.getIntOr("progress", 0);
        total = in.getIntOr("total", 0);
        a = in.getIntOr("a", 0);
        b = in.getIntOr("b", 0);
        c = in.getIntOr("c", 0);
        note = in.getIntOr("note", 0);
        state = MachineLogic.State.values()[Math.clamp(in.getIntOr("state", 0), 0, MachineLogic.State.values().length - 1)];
        stale = true;
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        ContainerHelper.saveAllItems(out, items);
        out.putLong("power", power.stored());
        for (int i = 0; i < tanks.size(); i++) {
            if (tanks.get(i).amount > 0) {
                SingleVariantStorage.writeValue(tanks.get(i), FluidVariant.CODEC, out.child("tank_" + i));
            }
        }
        out.putInt("progress", progress);
        out.putInt("total", total);
        out.putInt("a", a);
        out.putInt("b", b);
        out.putInt("c", c);
        out.putInt("note", note);
        out.putInt("state", state.ordinal());
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState block) {
        super.preRemoveSideEffects(pos, block);
        if (level instanceof ServerLevel server) {
            type.logic.gone(this, server);
        }
    }
}
