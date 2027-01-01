package dev.stellarindustries.life;

import dev.stellarindustries.air.BottleItem;
import dev.stellarindustries.registry.SIComponents;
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

/** Worn over the suit for one kind of place, and worth nothing without one. Only the emergency suit is worn by itself. */
public final class ShellItem extends Item {
    private final int air;

    /** @param air seconds of breath in it, for one that needs no suit below */
    public ShellItem(int air, Properties properties) {
        super(properties);
        this.air = air;
    }

    /** One that is worn in place of a suit, and only once. */
    public boolean alone() {
        return air > 0;
    }

    public int left(ItemStack stack) {
        return stack.getOrDefault(SIComponents.OXYGEN, air);
    }

    public int air() {
        return air;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!alone() && !Gear.of(player).suited()) {
            if (player instanceof ServerPlayer p) {
                p.sendOverlayMessage(Component.translatable("message.stellar_industries.shell.needs_suit"));
            }
            return InteractionResult.FAIL;
        }
        if (player instanceof ServerPlayer p) {
            SuitItem.swap(p, hand, Gear.SHELL);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return alone() && left(stack) < air;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13f * left(stack) / air);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return left(stack) * 4 < air ? 0xFF6B57 : 0x8FD3F4;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        SuitItem.traits(stack, lines);
        lines.accept(Component.translatable(getDescriptionId() + ".why").withStyle(net.minecraft.ChatFormatting.GRAY));
        if (alone()) {
            lines.accept(Component.translatable("tooltip.stellar_industries.oxygen", left(stack) / 60, String.format("%02d", left(stack) % 60), air / 60));
        }
    }
}
