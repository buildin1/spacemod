package dev.stellarindustries.journal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.stellarindustries.StellarIndustries;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * How far somebody is in the logbook.
 *
 * @param done steps as chapter/step
 * @param seen things that happened and leave no other trace
 */
public record Journal(List<String> done, List<String> seen) {
    public static final Journal NONE = new Journal(List.of(), List.of());
    private static final Codec<Journal> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.STRING.listOf().optionalFieldOf("done", List.of()).forGetter(Journal::done), Codec.STRING.listOf().optionalFieldOf("seen", List.of()).forGetter(Journal::seen)).apply(i, Journal::new));
    private static final StreamCodec<FriendlyByteBuf, Journal> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Journal::done, ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Journal::seen, Journal::new);
    public static final AttachmentType<Journal> TYPE = AttachmentRegistry.create(StellarIndustries.id("journal"), b -> b.persistent(CODEC).copyOnDeath().syncWith(STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));
    private static final Map<Player, Integer> LOOKED = new WeakHashMap<>();

    /** A chapter and what it is called. */
    public record Entry(String name, Chapter chapter) {
        public String step(int i) {
            return name + "/" + chapter.steps().get(i).id();
        }
    }

    public static void init() {
        Chapter.init();
        Checks.init();
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if ((p.tickCount + p.getId()) % 20 == 0 && p.isAlive() && !p.isSpectator()) {
                    look(p);
                }
            }
        });
    }

    public static Journal of(Player player) {
        return player.getAttachedOrElse(TYPE, NONE);
    }

    public static List<Entry> chapters(RegistryAccess access) {
        Registry<Chapter> all = access.lookupOrThrow(Chapter.KEY);
        return all.entrySet().stream().map(e -> new Entry(e.getKey().identifier().toString(), e.getValue())).sorted(Comparator.comparingInt((Entry e) -> e.chapter.order()).thenComparing(Entry::name)).toList();
    }

    /** Something happened that nobody could see afterwards. */
    public static void happened(ServerPlayer player, String what) {
        Journal j = of(player);
        if (!j.seen.contains(what)) {
            List<String> seen = new ArrayList<>(j.seen);
            seen.add(what);
            player.setAttached(TYPE, new Journal(j.done, List.copyOf(seen)));
        }
    }

    static void look(ServerPlayer p) {
        Journal j = of(p);
        int changed = p.getInventory().getTimesChanged();
        boolean items = !Integer.valueOf(changed).equals(LOOKED.put(p, changed));
        List<String> news = null;
        for (Entry e : chapters(p.registryAccess())) {
            for (int i = 0; i < e.chapter.steps().size(); i++) {
                Chapter.Step s = e.chapter.steps().get(i);
                String name = e.step(i);
                if (j.done.contains(name) || !items && s.check().equals(Checks.ITEM) || !Checks.done(p, s)) {
                    continue;
                }
                if (news == null) {
                    news = new ArrayList<>(j.done);
                }
                news.add(name);
                for (Chapter.Gift g : s.gift()) {
                    p.getInventory().placeItemBackInInventory(new ItemStack(g.item(), g.count()), Prediction.SERVER_ONLY);
                }
            }
        }
        if (news != null) {
            p.setAttached(TYPE, new Journal(List.copyOf(news), of(p).seen));
        }
    }

    /** The first step that is not done yet, as {chapter, step}, or null at the end. */
    public static int[] next(List<Entry> chapters, Journal j) {
        for (int c = 0; c < chapters.size(); c++) {
            for (int s = 0; s < chapters.get(c).chapter.steps().size(); s++) {
                if (!j.done.contains(chapters.get(c).step(s))) {
                    return new int[]{c, s};
                }
            }
        }
        return null;
    }
}
