package dev.stellarindustries.air;

import dev.stellarindustries.life.Gear;
import dev.stellarindustries.life.SuitItem;
import dev.stellarindustries.machine.Tank;
import dev.stellarindustries.registry.SIComponents;
import dev.stellarindustries.registry.SIFluids;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleVariantItemStorage;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/** A bottle of oxygen to wear. */
public final class BottleItem extends Item {
    private final int size;

    /** @param size in thousandths of a bucket, which is seconds of breath */
    public BottleItem(int size, Item.Properties properties) {
        super(properties);
        this.size = size;
    }

    public int size() {
        return size;
    }

    public static int level(ItemStack stack) {
        return stack.getOrDefault(SIComponents.OXYGEN, 0);
    }

    public ItemStack full() {
        ItemStack s = new ItemStack(this);
        s.set(SIComponents.OXYGEN, size);
        return s;
    }

    /** Into the suit one wears, in place of the emptier bottle. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        Gear gear = Gear.of(player);
        if (!gear.closed()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer p) {
            int slot = gear.left().isEmpty() ? 1 : gear.right().isEmpty() || level(gear.right()) < level(gear.left()) ? 2 : 1;
            SuitItem.swap(p, hand, slot);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13f * Math.min(size, level(stack)) / size);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return level(stack) * 4 < size ? 0xFF6B57 : 0x8FD3F4;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        int left = level(stack);
        lines.accept(Component.translatable("tooltip.stellar_industries.oxygen", left / 60, String.format("%02d", left % 60), size / 60));
    }

    /** So that machines and pipes can fill it. */
    public static final class Contents extends SingleVariantItemStorage<FluidVariant> {
        private final int size;

        public Contents(ContainerItemContext context, int size) {
            super(context);
            this.size = size;
        }

        @Override
        protected FluidVariant getBlankResource() {
            return FluidVariant.blank();
        }

        @Override
        protected FluidVariant getResource(ItemVariant item) {
            return getAmount(item) > 0 ? FluidVariant.of(SIFluids.LIQUID_OXYGEN) : FluidVariant.blank();
        }

        @Override
        protected long getAmount(ItemVariant item) {
            return level(item.toStack()) * Tank.MB;
        }

        @Override
        protected long getCapacity(FluidVariant what) {
            return size * Tank.MB;
        }

        @Override
        protected boolean canInsert(FluidVariant what) {
            return what.isOf(SIFluids.LIQUID_OXYGEN);
        }

        @Override
        protected ItemVariant getUpdatedVariant(ItemVariant item, FluidVariant what, long amount) {
            int mb = (int) (amount / Tank.MB);
            return item.withComponents(mb > 0 ? DataComponentPatch.builder().set(SIComponents.OXYGEN, mb).build() : DataComponentPatch.builder().remove(SIComponents.OXYGEN).build());
        }
    }
}
