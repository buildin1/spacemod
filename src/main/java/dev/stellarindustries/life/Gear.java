package dev.stellarindustries.life;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.air.BottleItem;
import dev.stellarindustries.registry.SIComponents;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** What somebody wears against space, beside the armour of the game: a suit and two bottles. Others see it too. */
public record Gear(ItemStack suit, ItemStack left, ItemStack right) {
    public static final Gear NONE = new Gear(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);
    private static final Codec<Gear> CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("suit", ItemStack.EMPTY).forGetter(Gear::suit),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("left", ItemStack.EMPTY).forGetter(Gear::left),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("right", ItemStack.EMPTY).forGetter(Gear::right)).apply(i, Gear::new));
    private static final StreamCodec<RegistryFriendlyByteBuf, Gear> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, Gear::suit, ItemStack.OPTIONAL_STREAM_CODEC, Gear::left, ItemStack.OPTIONAL_STREAM_CODEC, Gear::right, Gear::new);
    public static final AttachmentType<Gear> TYPE = AttachmentRegistry.create(StellarIndustries.id("gear"), b -> b.persistent(CODEC).copyOnDeath().syncWith(STREAM_CODEC, AttachmentSyncPredicate.all()));

    static void init() {
    }

    public static Gear of(Player player) {
        return player.getAttachedOrElse(TYPE, NONE);
    }

    public void on(Player player) {
        player.setAttached(TYPE, this);
    }

    /** With a helmet that closes. */
    public boolean closed() {
        return suit.getItem() instanceof SuitItem;
    }

    public ItemStack get(int slot) {
        return slot == 0 ? suit : slot == 1 ? left : right;
    }

    public Gear with(int slot, ItemStack stack) {
        return new Gear(slot == 0 ? stack : suit, slot == 1 ? stack : left, slot == 2 ? stack : right);
    }

    /** Seconds of breath in both bottles. */
    public int oxygen() {
        return BottleItem.level(left) + BottleItem.level(right);
    }

    public int room() {
        return size(left) + size(right) - oxygen();
    }

    private static int size(ItemStack s) {
        return s.getItem() instanceof BottleItem b ? b.size() : 0;
    }

    private static ItemStack changed(ItemStack bottle, int by) {
        ItemStack s = bottle.copy();
        int now = BottleItem.level(bottle) + by;
        if (now > 0) {
            s.set(SIComponents.OXYGEN, now);
        } else {
            s.remove(SIComponents.OXYGEN);
        }
        return s;
    }

    /** Breathes. The bottle with less in it goes first, so that there is an empty one to change. */
    public Gear breathe(int amount) {
        Gear g = this;
        while (amount > 0 && g.oxygen() > 0) {
            int a = BottleItem.level(g.left), b = BottleItem.level(g.right), slot = a > 0 && (a <= b || b == 0) ? 1 : 2, take = Math.min(amount, slot == 1 ? a : b);
            g = g.with(slot, changed(g.get(slot), -take));
            amount -= take;
        }
        return g;
    }

    public Gear refill(int amount) {
        Gear g = this;
        for (int slot = 1; slot <= 2 && amount > 0; slot++) {
            ItemStack s = g.get(slot);
            int give = Math.min(amount, size(s) - BottleItem.level(s));
            if (give > 0) {
                g = g.with(slot, changed(s, give));
                amount -= give;
            }
        }
        return g;
    }
}
