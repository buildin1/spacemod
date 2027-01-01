package dev.stellarindustries.life;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.air.BottleItem;
import dev.stellarindustries.registry.SIComponents;
import dev.stellarindustries.registry.SIItems;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** What somebody wears against space, beside the armour of the game: a suit, two bottles, a shell over the suit and something on the back. Others see it too. */
public record Gear(ItemStack suit, ItemStack left, ItemStack right, ItemStack shell, ItemStack pack) {
    public static final int SUIT = 0, LEFT = 1, RIGHT = 2, SHELL = 3, PACK = 4, SLOTS = 5;
    public static final Gear NONE = new Gear(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);

    private static MapCodec<ItemStack> slot(String name) {
        return ItemStack.OPTIONAL_CODEC.optionalFieldOf(name, ItemStack.EMPTY);
    }

    private static final Codec<Gear> CODEC = RecordCodecBuilder.create(i -> i.group(slot("suit").forGetter(Gear::suit), slot("left").forGetter(Gear::left), slot("right").forGetter(Gear::right),
            slot("shell").forGetter(Gear::shell), slot("pack").forGetter(Gear::pack)).apply(i, Gear::new));
    private static final StreamCodec<RegistryFriendlyByteBuf, ItemStack> STACK = ItemStack.OPTIONAL_STREAM_CODEC;
    private static final StreamCodec<RegistryFriendlyByteBuf, Gear> STREAM_CODEC = StreamCodec.composite(STACK, Gear::suit, STACK, Gear::left, STACK, Gear::right, STACK, Gear::shell, STACK, Gear::pack, Gear::new);
    public static final AttachmentType<Gear> TYPE = AttachmentRegistry.create(StellarIndustries.id("gear"), b -> b.persistent(CODEC).copyOnDeath().syncWith(STREAM_CODEC, AttachmentSyncPredicate.all()));

    public Gear(ItemStack suit, ItemStack left, ItemStack right) {
        this(suit, left, right, ItemStack.EMPTY, ItemStack.EMPTY);
    }

    static void init() {
    }

    public static Gear of(Player player) {
        return player.getAttachedOrElse(TYPE, NONE);
    }

    public void on(Player player) {
        player.setAttached(TYPE, this);
    }

    /** In a real suit, over which a shell can be worn. */
    public boolean suited() {
        return suit.getItem() instanceof SuitItem;
    }

    /** In nothing but the emergency suit. */
    public boolean emergency() {
        return !suited() && shell.getItem() instanceof ShellItem s && s.alone();
    }

    /** With a helmet that closes. */
    public boolean closed() {
        return suited() || emergency();
    }

    /** Whether the suit or what is worn over it can do this. A shell without a suit can do nothing. */
    public boolean has(Trait trait) {
        return trait.of(suit) || (suited() || emergency()) && trait.of(shell);
    }

    public boolean falls() {
        return pack.getItem() instanceof PackItem;
    }

    public ItemStack get(int slot) {
        return switch (slot) {
            case SUIT -> suit;
            case LEFT -> left;
            case RIGHT -> right;
            case SHELL -> shell;
            default -> pack;
        };
    }

    public Gear with(int slot, ItemStack stack) {
        return new Gear(slot == SUIT ? stack : suit, slot == LEFT ? stack : left, slot == RIGHT ? stack : right, slot == SHELL ? stack : shell, slot == PACK ? stack : pack);
    }

    /** Seconds of breath in both bottles, or in the emergency suit. */
    public int oxygen() {
        return emergency() ? ((ShellItem) shell.getItem()).left(shell) : BottleItem.level(left) + BottleItem.level(right);
    }

    public int room() {
        return emergency() ? 0 : size(left) + size(right) - oxygen();
    }

    /** What the emergency suit can hold, or both bottles. */
    public int whole() {
        return emergency() ? ((ShellItem) shell.getItem()).air() : size(left) + size(right);
    }

    /** Down to this temperature it keeps warm without end. */
    public double limit() {
        double limit = has(Trait.NIGHT) ? -185 : suit.getItem() instanceof SuitItem s ? s.limit() : emergency() ? -50 : 5;
        return shell.is(SIItems.LAVA_SHELL) && suited() ? limit + 30 : limit; // it lets heat out as badly as in
    }

    /** And up to this it keeps cool. */
    public double most() {
        return has(Trait.HEAT) ? 1e5 : shell.is(SIItems.CAVE_SHELL) && suited() ? 40 : 200;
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
        if (emergency()) {
            ItemStack s = shell.copy();
            s.set(SIComponents.OXYGEN, Math.max(0, oxygen() - amount));
            return with(SHELL, s);
        }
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
