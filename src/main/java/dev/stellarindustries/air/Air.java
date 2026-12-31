package dev.stellarindustries.air;

import dev.stellarindustries.core.machine.RoomScan;
import dev.stellarindustries.machine.MachineEntity;
import dev.stellarindustries.machine.MachineLogic.State;
import dev.stellarindustries.machine.Machines;
import dev.stellarindustries.machine.Tank;
import dev.stellarindustries.registry.SITags;
import dev.stellarindustries.world.Places;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Where there is air to breathe in a world that has none: rooms filled by a sealer, and bubbles. */
public final class Air {
    public static final int LARGEST_ROOM = 3000, BUBBLE = 5, SEALER_POWER = 16, BUBBLER_POWER = 10;
    /** Places looked at in one tick by one machine. */
    private static final int STEP = 300;
    /** What a machine said counts for so many ticks. */
    private static final int FRESH = 60;
    /** The pressure at which a room may be entered without a helmet, of 1000. */
    public static final int ENOUGH = 300;
    private static final Map<ServerLevel, Air> ALL = new HashMap<>();

    private record Room(LongOpenHashSet cells, long said) {
    }

    private record Bubble(double radius, long said) {
    }

    /** What a sealer knows about its room. */
    private static final class Survey {
        RoomScan scan;
        LongOpenHashSet cells;
        List<int[]> way = List.of();
        int wait;
        RoomScan.Result last = RoomScan.Result.LOOKING;
    }

    private final ServerLevel level;
    private final Map<BlockPos, Room> rooms = new HashMap<>();
    private final Map<BlockPos, Bubble> bubbles = new HashMap<>();

    private Air(ServerLevel level) {
        this.level = level;
    }

    public static Air of(ServerLevel level) {
        return ALL.computeIfAbsent(level, Air::new);
    }

    public static void init() {
        ServerLevelEvents.UNLOAD.register((server, level) -> ALL.remove(level));
    }

    /** Whether one can breathe here without a suit. */
    public boolean breathable(BlockPos pos) {
        return !Places.airless(level.dimension()) || filled(pos);
    }

    /** Whether a machine keeps air here. */
    public boolean filled(BlockPos pos) {
        long now = level.getGameTime(), key = pos.asLong();
        for (Room r : rooms.values()) {
            if (now - r.said < FRESH && r.cells.contains(key)) {
                return true;
            }
        }
        for (Map.Entry<BlockPos, Bubble> b : bubbles.entrySet()) {
            if (now - b.getValue().said < FRESH && b.getKey().distSqr(pos) <= b.getValue().radius * b.getValue().radius) {
                return true;
            }
        }
        return false;
    }

    public void forget(BlockPos machine) {
        rooms.remove(machine);
        bubbles.remove(machine);
    }

    // ---- the sealer ------------------------------------------------------------------------------------------

    /** a: places in the room, b: pressure of 1000. With a leak a, b and c say where the hole is, counted from the machine. */
    public State sealer(MachineEntity m) {
        BlockPos pos = m.getBlockPos();
        Survey s = m.memo instanceof Survey known ? known : new Survey();
        m.memo = s;
        look(s, pos);
        if (s.last == RoomScan.Result.LOOKING) {
            m.note = Machines.N_LOOKING;
            return State.IDLE;
        }
        if (s.last != RoomScan.Result.SEALED) {
            rooms.remove(pos);
            m.note = s.last == RoomScan.Result.LEAKS ? Machines.N_LEAK : Machines.N_TOO_LARGE;
            if (!s.way.isEmpty()) {
                int[] hole = s.way.getLast();
                m.a = hole[0] - pos.getX();
                m.b = hole[1] - pos.getY();
                m.c = hole[2] - pos.getZ();
                if (m.age() % 2 == 0) { // a trail that shows the way the air takes
                    int[] p = s.way.get(m.age() / 2 % s.way.size());
                    level.sendParticles(ParticleTypes.END_ROD, p[0] + 0.5, p[1] + 0.5, p[2] + 0.5, 1, 0.05, 0.05, 0.05, 0.005);
                }
            }
            return State.TROUBLE;
        }
        if (m.c != 0 || m.b < 0) { // there was a leak until now
            m.b = 0;
        }
        m.c = 0;
        m.a = s.cells.size();
        Tank oxygen = m.tanks.getFirst();
        int uses = 1 + m.a / 100;
        boolean due = m.age() % 20 == 0;
        if (oxygen.level() < uses) {
            m.b = Math.max(0, m.b - 4);
            m.note = Machines.N_NO_OXYGEN;
            said(pos, s, m.b);
            return State.IDLE;
        }
        m.note = 0;
        if (!m.power.use(SEALER_POWER)) {
            m.b = Math.max(0, m.b - 4);
            said(pos, s, m.b);
            return State.NO_POWER;
        }
        m.rate = -SEALER_POWER;
        if (due) {
            oxygen.take(uses);
        }
        m.b = Math.min(1000, m.b + Math.max(4, 40 - m.a / 40));
        said(pos, s, m.b);
        return State.RUNNING;
    }

    private void said(BlockPos pos, Survey s, int pressure) {
        if (pressure >= ENOUGH) {
            rooms.put(pos, new Room(s.cells, level.getGameTime()));
        } else {
            rooms.remove(pos);
        }
    }

    private void look(Survey s, BlockPos pos) {
        if (s.scan == null) {
            if (--s.wait > 0) {
                return;
            }
            s.scan = new RoomScan(pos.getX(), pos.getY(), pos.getZ(), LARGEST_ROOM);
        }
        Walls walls = new Walls(level, pos);
        RoomScan.Result r = s.scan.step(walls, STEP);
        if (r == RoomScan.Result.LOOKING) {
            return;
        }
        if (r == RoomScan.Result.SEALED) {
            LongOpenHashSet cells = new LongOpenHashSet(s.scan.size());
            for (int i = 0; i < s.scan.size(); i++) {
                int[] p = s.scan.at(i);
                cells.add(BlockPos.asLong(p[0], p[1], p[2]));
            }
            s.cells = cells;
            s.way = List.of();
        } else {
            List<int[]> way = s.scan.wayOut();
            int[] hole = s.scan.hole(walls);
            int end = way.size();
            for (int i = 0; i < way.size(); i++) {
                if (java.util.Arrays.equals(way.get(i), hole)) {
                    end = i + 1;
                }
            }
            s.way = List.copyOf(way.subList(0, end));
        }
        s.last = r;
        s.scan = null;
        s.wait = r == RoomScan.Result.SEALED ? 40 : 20;
    }

    /** The world as air sees it. A closed door holds, a hedge does not. */
    private record Walls(ServerLevel level, BlockPos machine) implements RoomScan.Air {
        @Override
        public boolean flows(int x, int y, int z, int dx, int dy, int dz) {
            BlockPos from = new BlockPos(x, y, z), to = from.offset(dx, dy, dz);
            if (!level.isLoaded(to)) {
                return false;
            }
            Direction way = Direction.getNearest(dx, dy, dz, Direction.UP);
            BlockState there = level.getBlockState(to);
            if (there.is(SITags.AIRTIGHT) && !Airlock.isOpen(there)) {
                return false;
            }
            if (!there.getFluidState().isEmpty() || !there.isAir() && there.isFaceSturdy(level, to, way.getOpposite())) {
                return false;
            }
            if (from.equals(machine)) {
                return true;
            }
            BlockState here = level.getBlockState(from);
            return here.isAir() || !here.isFaceSturdy(level, from, way);
        }

        private boolean open(int x, int y, int z) {
            return y >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        }

        /** Under the sky, and not only because there is a hole in the roof. */
        @Override
        public boolean outside(int x, int y, int z) {
            if (level.isOutsideBuildHeight(y)) {
                return true;
            }
            return open(x, y, z) && (open(x + 1, y, z) ? 1 : 0) + (open(x - 1, y, z) ? 1 : 0) + (open(x, y, z + 1) ? 1 : 0) + (open(x, y, z - 1) ? 1 : 0) >= 3;
        }
    }

    // ---- the bubbler -----------------------------------------------------------------------------------------

    /** a: radius in tenths of a block. */
    public State bubbler(MachineEntity m) {
        BlockPos pos = m.getBlockPos();
        Tank oxygen = m.tanks.getFirst();
        State state = oxygen.level() < 1 ? State.IDLE : m.power.use(BUBBLER_POWER) ? State.RUNNING : State.NO_POWER;
        m.note = state == State.IDLE ? Machines.N_NO_OXYGEN : 0;
        int was = m.a;
        if (state == State.RUNNING) {
            m.rate = -BUBBLER_POWER;
            if (m.age() % 4 == 0) {
                oxygen.take(1);
            }
            m.a = Math.min(BUBBLE * 10, m.a + 1);
        } else {
            m.a = Math.max(0, m.a - 1);
        }
        if (m.a > 0) {
            bubbles.put(pos, new Bubble(m.a / 10.0, level.getGameTime()));
        } else {
            bubbles.remove(pos);
        }
        if (was != m.a && m.a % 5 == 0) {
            m.show();
        }
        return state;
    }
}
