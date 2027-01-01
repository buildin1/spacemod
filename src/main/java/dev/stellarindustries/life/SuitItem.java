package dev.stellarindustries.life;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/** A suit against space. Worn beside armour; using it puts it on. */
public final class SuitItem extends Item {
    private final double limit;

    /** @param limit down to this temperature it keeps warm without end */
    public SuitItem(double limit, Properties properties) {
        super(properties);
        this.limit = limit;
    }

    public double limit() {
        return limit;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer p) {
            swap(p, hand, 0);
        }
        return InteractionResult.SUCCESS;
    }

    /** What is in the hand goes into the slot, and what was there into the hand. */
    public static void swap(ServerPlayer player, InteractionHand hand, int slot) {
        Gear gear = Gear.of(player);
        ItemStack held = player.getItemInHand(hand), was = gear.get(slot);
        gear.with(slot, held.copyWithCount(1)).on(player);
        held.shrink(1);
        if (held.isEmpty()) {
            player.setItemInHand(hand, was.copy());
        } else if (!was.isEmpty()) {
            player.getInventory().placeItemBackInInventory(was.copy(), Prediction.SERVER_ONLY);
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), slot == Gear.LEFT || slot == Gear.RIGHT ? SoundEvents.ARMOR_EQUIP_IRON.value() : SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.8f, slot == Gear.LEFT || slot == Gear.RIGHT ? 1.5f : 0.8f);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        traits(stack, lines);
        lines.accept(Component.translatable("tooltip.stellar_industries.suit", (int) limit).withStyle(ChatFormatting.GRAY));
    }

    /** One short line with what it protects from. */
    static void traits(ItemStack stack, Consumer<Component> lines) {
        MutableComponent all = null;
        for (Trait t : Trait.values()) {
            if (t.of(stack)) {
                MutableComponent name = Component.translatable("trait.stellar_industries." + t.id());
                all = all == null ? name : all.append(" · ").append(name);
            }
        }
        if (all != null) {
            lines.accept(all.withStyle(ChatFormatting.AQUA));
        }
    }
}
