package dev.stellarindustries.air;

import dev.stellarindustries.core.machine.RoomScan;
import dev.stellarindustries.machine.MachineEntity;
import dev.stellarindustries.machine.MachineLogic.State;
import dev.stellarindustries.machine.Machines;
import dev.stellarindustries.machine.Tank;
import dev.stellarindustries.registry.SISounds;
import dev.stellarindustries.registry.SITags;
import dev.stellarindustries.world.Places;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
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
        Vec3 out = Vec3.ZERO;
        int wait;
        RoomScan.Result last = RoomScan.Result.LOOKING;
    }

    private final ServerLevel level;
    private final Map<BlockPos, Room> rooms = new HashMap<>();
    private final Map<BlockPos, Bubble> bubbles = new HashMap<>();
    private final Map<BlockPos, Survey> surveys = new HashMap<>();
    private final List<Gust> gusts = new ArrayList<>();

    /** The air of a room on its way out through a hole. */
    private record Gust(LongOpenHashSet cells, Vec3 hole, Vec3 out, long since) {
        static final int LENGTH = 34;
    }

    private Air(ServerLevel level) {
        this.level = level;
    }

    public static Air of(ServerLevel level) {
        return ALL.computeIfAbsent(level, Air::new);
    }

    public static void init() {
        ServerLevelEvents.UNLOAD.register((server, level) -> ALL.remove(level));
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            Air air = ALL.get(level);
            if (air != null && !air.gusts.isEmpty()) {
                air.blow();
            }
        });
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
        surveys.remove(machine);
    }

    /** A door has opened or closed here, so the rooms beside it look at themselves at once. */
    public void changed(BlockPos door) {
        for (Survey s : surveys.values()) {
            if (s.cells == null) {
                continue;
            }
            for (Direction d : Direction.values()) {
                if (s.cells.contains(door.relative(d).asLong())) {
                    s.wait = 0;
                    s.scan = null;
                    break;
                }
            }
        }
    }

    /** Whoever stands in a room that loses its air goes with it. */
    private void blow() {
        long now = level.getGameTime();
        gusts.removeIf(g -> now - g.since > Gust.LENGTH);
        for (Gust g : gusts) {
            double strong = (1 - (now - g.since) / (double) Gust.LENGTH) * Math.clamp(g.cells.size() / 400.0, 0.12, 1); // a large room has more to lose
            for (Entity e : level.getEntities((Entity) null, AABB.ofSize(g.hole, 30, 14, 30), e -> !e.isSpectator() && !(e instanceof Player p && p.getAbilities().flying) && (g.cells.contains(BlockPos.asLong(e.getBlockX(), (int) Math.floor(e.getY() + 0.4), e.getBlockZ())) || e.position().distanceToSqr(g.hole) < 12 && e.position().subtract(g.hole).dot(g.out) > -0.6))) {
                boolean within = g.cells.contains(BlockPos.asLong(e.getBlockX(), (int) Math.floor(e.getY() + 0.4), e.getBlockZ()));
                Vec3 way = within ? g.hole.subtract(e.position()) : g.out.scale(1.5); // once through, one flies on
                double far = way.length();
                if (far > 0.6) {
                    Vec3 push = way.scale(strong * 0.16 / far / (1 + far * 0.12));
                    e.push(push.x, push.y * 0.4 + 0.012 * strong, push.z);
                    if (e instanceof ServerPlayer) {
                        e.syncVelocity = true;
                    }
                }
            }
            if (now % 2 == 0 && !g.cells.isEmpty()) {
                for (int i = 0; i < 5; i++) {
                    double a = level.getRandom().nextDouble() * Math.PI * 2, r = 1 + level.getRandom().nextDouble() * 4;
                    BlockPos p = BlockPos.containing(g.hole.x + Math.cos(a) * r, g.hole.y, g.hole.z + Math.sin(a) * r);
                    if (g.cells.contains(p.asLong())) {
                        Vec3 way = g.hole.subtract(Vec3.atCenterOf(p)).normalize();
                        level.sendParticles(ParticleTypes.CLOUD, p.getX() + 0.5, g.hole.y - 0.3 + level.getRandom().nextDouble(), p.getZ() + 0.5, 0, way.x, way.y, way.z, 0.45 * strong);
                    }
                }
            }
        }
    }

    // ---- the sealer ------------------------------------------------------------------------------------------

    /** a: places in the room, b: pressure of 1000. With a leak a, b and c say where the hole is, counted from the machine. */
    public State sealer(MachineEntity m) {
        BlockPos pos = m.getBlockPos();
        Survey s = m.memo instanceof Survey known ? known : new Survey();
        m.memo = s;
        surveys.put(pos, s);
        look(s, pos);
        if (s.last == RoomScan.Result.LOOKING) {
            m.note = Machines.N_LOOKING;
            return State.IDLE;
        }
        if (s.last != RoomScan.Result.SEALED) {
            Room was = rooms.remove(pos);
            if (was != null && !s.way.isEmpty() && Places.airless(level.dimension())) {
                int[] hole = s.way.getLast();
                gusts.add(new Gust(was.cells, new Vec3(hole[0] + 0.5, hole[1] + 0.5, hole[2] + 0.5), s.out, level.getGameTime()));
                level.playSound(null, new BlockPos(hole[0], hole[1], hole[2]), SISounds.HISS, SoundSource.BLOCKS, 1.6f, 0.6f);
            }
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
            int end = 0;
            while (s.cells != null && end < way.size() && s.cells.contains(BlockPos.asLong(way.get(end)[0], way.get(end)[1], way.get(end)[2]))) {
                end++; // it was tight a moment ago, so the hole is where the air leaves the room it had
            }
            if (end == 0 || end >= way.size()) {
                int[] hole = s.scan.hole(walls);
                for (end = 0; end < way.size() - 1 && !java.util.Arrays.equals(way.get(end), hole); ) {
                    end++;
                }
            }
            if (!way.isEmpty()) {
                int[] before = way.get(Math.max(0, end - 1)), after = way.get(Math.min(way.size() - 1, end + 1));
                Vec3 out = new Vec3(after[0] - before[0], after[1] - before[1], after[2] - before[2]);
                s.out = out.lengthSqr() > 0 ? out.normalize() : Vec3.ZERO;
                end++;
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
