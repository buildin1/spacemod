package dev.stellarindustries.world;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.core.world.Mark;
import dev.stellarindustries.creature.GlassCrab;
import dev.stellarindustries.creature.MoonHare;
import dev.stellarindustries.registry.SIBlocks;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.stream.LongStream;

/** Where there is no wind, what one leaves in the dust stays. Each chunk keeps its own marks, and they are still there years later. */
public final class Prints {
    /** Ground soft enough to keep a mark. Addons may put theirs in. */
    public static final TagKey<Block> SOFT = TagKey.create(Registries.BLOCK, StellarIndustries.id("keeps_prints"));
    /** More than this in one chunk and the oldest go. */
    public static final int MOST = 1200;
    private static final Map<Entity, Walk> WALKS = new WeakHashMap<>();

    /** The marks of one chunk. The array is never changed, only replaced, because it may be on its way to somebody at any time. */
    public static final class Marks {
        private volatile long[] all;

        public Marks(long[] all) {
            this.all = all;
        }

        public long[] all() {
            return all;
        }

        public void add(long mark) {
            long[] old = all;
            for (int i = old.length - 1; i >= Math.max(0, old.length - 40); i--) {
                if (old[i] == mark) { // in a world of one's own, client and server look at the same object
                    return;
                }
            }
            int from = old.length >= MOST ? MOST / 10 : 0;
            long[] now = Arrays.copyOfRange(old, from, old.length + 1);
            now[now.length - 1] = mark;
            all = now;
        }
    }

    public static final AttachmentType<Marks> TYPE = AttachmentRegistry.create(StellarIndustries.id("prints"), b -> b
            .persistent(com.mojang.serialization.Codec.LONG_STREAM.xmap(s -> new Marks(s.toArray()), m -> LongStream.of(m.all())))
            .syncWith(StreamCodec.of((buffer, m) -> buffer.writeLongArray(m.all()), buffer -> new Marks(buffer.readLongArray())), AttachmentSyncPredicate.all()));

    /** One more mark, just made. */
    public record Fresh(int chunkX, int chunkZ, long mark, boolean hard) implements CustomPacketPayload {
        public static final Type<Fresh> TYPE = new Type<>(StellarIndustries.id("fresh_print"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Fresh> CODEC = StreamCodec.of((b, f) -> {
            b.writeInt(f.chunkX);
            b.writeInt(f.chunkZ);
            b.writeLong(f.mark);
            b.writeBoolean(f.hard);
        }, b -> new Fresh(b.readInt(), b.readInt(), b.readLong(), b.readBoolean()));

        @Override
        public Type<Fresh> type() {
            return TYPE;
        }
    }

    /** How somebody is walking. */
    private static final class Walk {
        double x, z, gone;
        boolean left, flew = true;
        double falling;
    }

    private Prints() {
    }

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(Fresh.TYPE, Fresh.CODEC);
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            if (level.dimension().equals(Places.MOON)) {
                for (Entity e : level.getAllEntities()) {
                    if (e instanceof LivingEntity one) {
                        walk(level, one);
                    }
                }
            } else {
                for (ServerPlayer p : level.players()) {
                    walk(level, p);
                }
            }
        });
    }

    /** True if a mark can be there: soft ground below and nothing on top of it. */
    public static boolean keeps(BlockGetter level, BlockPos.MutableBlockPos at, double x, double y, double z) {
        at.set(Math.floor(x), Math.round(y) - 1, Math.floor(z));
        if (!level.getBlockState(at).is(SOFT)) {
            return false;
        }
        at.move(0, 1, 0);
        return level.getBlockState(at).getCollisionShape(level, at).isEmpty();
    }

    private static void walk(ServerLevel level, LivingEntity e) {
        if (e.isSpectator() || e.isPassenger() || e.isInvisible() && !(e instanceof ServerPlayer)) {
            WALKS.remove(e);
            return;
        }
        Walk w = WALKS.get(e);
        if (w == null) {
            WALKS.put(e, w = new Walk());
            w.x = e.getX();
            w.z = e.getZ();
            return;
        }
        double dx = e.getX() - w.x, dz = e.getZ() - w.z, step = Math.sqrt(dx * dx + dz * dz);
        if (!e.onGround()) {
            w.flew = true;
            w.falling = Math.max(w.falling, -e.getDeltaMovement().y);
            w.x = e.getX();
            w.z = e.getZ();
            return;
        }
        double size = e.getBbWidth();
        boolean crab = e instanceof GlassCrab, hare = e instanceof MoonHare;
        if (w.flew) { // both feet come down together, and deeper
            boolean hard = w.falling > 0.3;
            w.flew = false;
            w.falling = 0;
            w.gone = 0;
            if (!crab) {
                Vec3 to = Vec3.directionFromRotation(0, e.yBodyRot);
                print(level, hare ? Mark.Kind.HARE : Mark.Kind.LEFT, e, to, -1, hard ? 3 : 2, hard);
                if (!hare) {
                    print(level, Mark.Kind.RIGHT, e, to, 1, hard ? 3 : 2, hard);
                }
            }
        } else if (step > 0.004) {
            w.gone += step;
            double stride = crab ? 0.35 : hare ? 0.6 : e.isSprinting() ? 1.05 : e.isShiftKeyDown() ? 0.5 : 0.78 * Math.max(0.6, size / 0.6);
            if (w.gone >= stride) {
                w.gone = 0;
                w.left = !w.left;
                print(level, crab ? Mark.Kind.CLAW : hare ? Mark.Kind.HARE : w.left ? Mark.Kind.LEFT : Mark.Kind.RIGHT, e, new Vec3(dx / step, 0, dz / step), hare ? 0 : w.left ? -1 : 1, e.isSprinting() ? 2 : 1, false);
            }
        }
        w.x = e.getX();
        w.z = e.getZ();
    }

    private static void print(ServerLevel level, Mark.Kind kind, LivingEntity e, Vec3 to, int side, int deep, boolean hard) {
        double apart = side * e.getBbWidth() * 0.24;
        add(level, kind, e.getX() - to.z * apart, e.getY(), e.getZ() + to.x * apart, Math.toDegrees(Math.atan2(-to.x, to.z)), deep, hard);
    }

    public static boolean add(ServerLevel level, Mark.Kind kind, double x, double y, double z, double turn, int deep, boolean hard) {
        if (!keeps(level, new BlockPos.MutableBlockPos(), x, y, z)) {
            return false;
        }
        ChunkPos at = new ChunkPos((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
        if (!level.hasChunk(at.x(), at.z())) {
            return false;
        }
        LevelChunk chunk = level.getChunk(at.x(), at.z());
        long mark = Mark.of(kind, x, Math.round(y), z, turn, deep);
        chunk.getAttachedOrCreate(TYPE, () -> new Marks(new long[0])).add(mark);
        chunk.markUnsaved();
        Fresh fresh = new Fresh(at.x(), at.z(), mark, hard);
        for (ServerPlayer p : PlayerLookup.tracking(level, at)) {
            if (ServerPlayNetworking.canSend(p, Fresh.TYPE)) {
                ServerPlayNetworking.send(p, fresh);
            }
        }
        return true;
    }

    /** Distance from the middle of the ship to the middle of each of its four feet. */
    public static final double FEET = 1.95;

    /** What a ship does to the ground: the jet blows the dust away from under it and draws streaks, and the feet sink in. */
    public static void ship(ServerLevel level, double x, double y, double z, boolean feet) {
        RandomSource r = level.getRandom();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = -3; i <= 3; i++) {
            for (int k = -3; k <= 3; k++) {
                double far = Math.sqrt(i * i + k * k);
                at.set(Math.floor(x) + i, Math.floor(y + 0.01) - 1, Math.floor(z) + k);
                if (far + r.nextDouble() * 1.1 < 2.9 && level.getBlockState(at).is(SIBlocks.MOON_DUST) && level.getBlockState(at.above()).isAir()) {
                    level.setBlockAndUpdate(at, SIBlocks.MOON_SOIL.defaultBlockState());
                }
            }
        }
        for (int i = 0; i < 26; i++) {
            double a = (i + r.nextDouble() * 0.8) / 26 * Math.PI * 2, far = 2.6 + r.nextDouble() * 3.6, px = x + Math.sin(a) * far, pz = z + Math.cos(a) * far;
            for (int up = 1; up >= -2; up--) {
                if (add(level, Mark.Kind.STREAK, px, Math.round(y) + up, pz, Math.toDegrees(-a), far < 4 ? 2 : 1, false)) {
                    break;
                }
            }
        }
        if (feet) {
            for (int i = 0; i < 4; i++) {
                add(level, Mark.Kind.FOOT, x + FEET * (i == 0 ? 1 : i == 2 ? -1 : 0), y, z + FEET * (i == 1 ? 1 : i == 3 ? -1 : 0), 0, 3, true);
            }
        }
    }
}
