package dev.stellarindustries.machine;

import dev.stellarindustries.core.machine.Shares;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The wires and pipes of a world. All pieces that touch are one line, looked up once and kept until something about it changes. A line
 * costs nothing while nobody feeds it, however long it is: only machines with something to give wake it.
 */
public final class Lines {
    /** What a whole line carries in a tick. */
    public static final long POWER_LIMIT = 2000, FLUID_LIMIT = 250 * Tank.MB;
    private static final int LONGEST = 4096;
    private static final Map<ServerLevel, Lines> ALL = new HashMap<>();

    private final ServerLevel level;
    private final Map<BlockPos, Line> at = new HashMap<>();
    private final Set<Line> awake = new LinkedHashSet<>();

    private Lines(ServerLevel level) {
        this.level = level;
    }

    public static Lines of(ServerLevel level) {
        return ALL.computeIfAbsent(level, Lines::new);
    }

    public static void init() {
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            Lines lines = ALL.get(level);
            if (lines != null) {
                lines.tick();
            }
        });
        ServerLevelEvents.UNLOAD.register((server, level) -> ALL.remove(level));
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, fresh) -> forgetNear(level, chunk.getPos()));
        ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> forgetNear(level, chunk.getPos()));
    }

    private static void forgetNear(ServerLevel level, ChunkPos chunk) {
        Lines lines = ALL.get(level);
        if (lines != null && !lines.at.isEmpty()) {
            for (Line line : new HashSet<>(lines.at.values())) {
                if (line.chunks.contains(ChunkPos.pack(chunk.x(), chunk.z()))) {
                    lines.forget(line);
                }
            }
        }
    }

    /** Another end of a line: a block that is no line itself, and the side on which it is reached. */
    private record End(BlockPos pos, Direction side) {
    }

    private static final class Line {
        final LineBlock.Kind kind;
        final List<BlockPos> pieces = new ArrayList<>();
        final List<End> ends = new ArrayList<>();
        /** Every chunk it touches, also those behind its last piece. */
        final Set<Long> chunks = new HashSet<>();
        int turn;

        Line(LineBlock.Kind kind) {
            this.kind = kind;
        }
    }

    /** Somebody at this piece has something to give. */
    void wake(BlockPos piece, LineBlock.Kind kind) {
        Line line = at.get(piece);
        if (line == null) {
            line = follow(piece.immutable(), kind);
        }
        awake.add(line);
    }

    /** A piece came, went, or got a new neighbour. */
    void changed(BlockPos pos) {
        Line line = at.get(pos);
        if (line != null) {
            forget(line);
        }
        for (Direction d : Direction.values()) {
            line = at.get(pos.relative(d));
            if (line != null) {
                forget(line);
            }
        }
    }

    private void forget(Line line) {
        line.pieces.forEach(at::remove);
        awake.remove(line);
    }

    private Line follow(BlockPos start, LineBlock.Kind kind) {
        Line line = new Line(kind);
        ArrayDeque<BlockPos> todo = new ArrayDeque<>();
        Set<BlockPos> ends = new HashSet<>();
        todo.add(start);
        at.put(start, line);
        while (!todo.isEmpty()) {
            BlockPos p = todo.poll();
            line.pieces.add(p);
            for (Direction d : Direction.values()) {
                BlockPos next = p.relative(d);
                line.chunks.add(ChunkPos.pack(next.getX() >> 4, next.getZ() >> 4));
                if (!level.isLoaded(next) || at.get(next) == line) {
                    continue;
                }
                BlockState state = level.getBlockState(next);
                if (state.getBlock() instanceof LineBlock other) {
                    if (other.kind() == kind && line.pieces.size() + todo.size() < LONGEST) {
                        at.put(next, line);
                        todo.add(next);
                    }
                } else if (!state.isAir() && (kind == LineBlock.Kind.FLUID || ends.add(next))) { // power has no sides, pipes do
                    line.ends.add(new End(next, d.getOpposite()));
                }
            }
        }
        return line;
    }

    private void tick() {
        if (awake.isEmpty()) {
            return;
        }
        List<Line> now = List.copyOf(awake);
        awake.clear();
        for (Line line : now) {
            if (line.kind == LineBlock.Kind.POWER) {
                power(line);
            } else {
                fluid(line);
            }
        }
    }

    /** Generators first, then batteries; what is left over goes into the batteries. */
    private void power(Line line) {
        List<Power> makers = new ArrayList<>(), users = new ArrayList<>(), stores = new ArrayList<>();
        for (End e : line.ends) {
            Power p = level.isLoaded(e.pos) ? Power.SIDED.find(level, e.pos, e.side) : null;
            if (p != null) {
                (p.takes() && p.gives() ? stores : p.gives() ? makers : users).add(p);
            }
        }
        long limit = POWER_LIMIT;
        long[] wants = asks(users, limit);
        long moved = move(makers, users, wants, limit);
        for (int i = 0; i < wants.length; i++) {
            wants[i] = users.get(i).insert(wants[i], true);
        }
        moved += move(stores, users, wants, limit - moved);
        move(makers, stores, asks(stores, limit), limit - moved);
    }

    private static long[] asks(List<Power> to, long limit) {
        long[] wants = new long[to.size()];
        for (int i = 0; i < wants.length; i++) {
            wants[i] = to.get(i).insert(limit, true);
        }
        return wants;
    }

    private static long move(List<Power> from, List<Power> to, long[] wants, long limit) {
        long asked = 0, there = 0;
        for (long w : wants) {
            asked += w;
        }
        for (Power p : from) {
            there += p.extract(limit, true);
        }
        long supply = Math.min(limit, Math.min(asked, there));
        if (supply <= 0) {
            return 0;
        }
        long[] gives = new long[from.size()];
        for (int i = 0; i < gives.length; i++) {
            gives[i] = from.get(i).extract(limit, true);
        }
        long[] shares = Shares.split(supply, gives), parts = Shares.split(supply, wants);
        for (int i = 0; i < shares.length; i++) {
            from.get(i).extract(shares[i], false);
        }
        for (int i = 0; i < parts.length; i++) {
            to.get(i).insert(parts[i], false);
        }
        return supply;
    }

    private void fluid(Line line) {
        List<Storage<FluidVariant>> ends = new ArrayList<>();
        List<BlockPos> where = new ArrayList<>();
        for (End e : line.ends) {
            Storage<FluidVariant> s = level.isLoaded(e.pos) ? FluidStorage.SIDED.find(level, e.pos, e.side) : null;
            if (s != null) {
                ends.add(s);
                where.add(e.pos);
            }
        }
        long left = FLUID_LIMIT;
        line.turn++;
        for (int k = 0; k < ends.size() && left > 0; k++) {
            int i = (k + line.turn) % ends.size(); // somebody else is first every time
            Storage<FluidVariant> from = ends.get(i);
            FluidVariant what = from.supportsExtraction() ? StorageUtil.findExtractableResource(from, null) : null;
            if (what == null) {
                continue;
            }
            long there = StorageUtil.simulateExtract(from, what, left, null);
            long[] wants = new long[ends.size()];
            for (int j = 0; j < wants.length; j++) {
                wants[j] = where.get(j).equals(where.get(i)) || !ends.get(j).supportsInsertion() ? 0 : StorageUtil.simulateInsert(ends.get(j), what, there, null);
            }
            long[] parts = Shares.split(there, wants);
            for (int j = 0; j < parts.length; j++) {
                if (parts[j] > 0) {
                    left -= StorageUtil.move(from, ends.get(j), what::equals, parts[j], null);
                }
            }
        }
    }

    /** For tests: how many pieces the line at this place has, 0 when nobody has used it yet. */
    public int length(BlockPos piece) {
        Line line = at.get(piece);
        return line == null ? 0 : line.pieces.size();
    }
}
