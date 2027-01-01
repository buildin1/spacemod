package dev.stellarindustries.core.world;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * What lies under the abandoned base: a shaft, a maze of rooms that is different for every base, and at its end the cave where the
 * machine keeps watch. Counted from the corner of {@link BasePlan} and from the ground there; a pure function of the seed, so that every
 * chunk can build its own part.
 *
 * <p>The way in, the control room with the card, the room before the gate, the cave and the vault are always there. Everything between
 * them is drawn from a pack of room kinds. Some rooms hold air and some do not, and between two that differ stands an airlock.
 */
public final class DungeonPlan {
    /** The floor of every room, and the lowest and highest block that is part of this plan. */
    public static final int FLOOR = -40, LOW = FLOOR - 9, TOP = 16;
    /** Rooms stand in squares of this size; five across and five deep. */
    public static final int CELL = 15, COLUMNS = 5, ROWS = 5, HIGH = 6;
    private static final int WALL = 6;
    /** The shaft, straight above the first room. */
    public static final int SHAFT_X = 20, SHAFT_Z = 17;
    /** The middle of the cave, its size, and the vault behind it. */
    public static final int KING_X = 20, KING_Z = 107, VAULT_Z = 137;
    public static final double CAVE = 18.4, CAVE_HIGH = 25;
    public static final int MIN_X = SHAFT_X - 2 * CELL - WALL - 1, MAX_X = SHAFT_X + 2 * CELL + WALL + 1, MIN_Z = 0, MAX_Z = VAULT_Z + WALL + 1;

    public enum Kind {
        ENTRY(false), CONTROL(true), REST(true), QUARTERS(true), GREENHOUSE(true), LABORATORY(true), STORE(false), POWER(false), CAVE_IN(false), CHASM(false), VALVES(true), VAULT(false);

        public final boolean air;

        Kind(boolean air) {
            this.air = air;
        }
    }

    public enum Stuff {
        KEEP, AIR, ROCK, DUST, BASALT, CRUST, /** Walls of the base. */ PLATE, RIB, FLOOR, GRATE, STRIPE, GLASS, FRAME, CONTROLLER, GATE, SEAL, LADDER, BEAM, RAIL, PIPE, CRATE, SHELF, CONSOLE, SCREEN, TANK, SOIL, WATER, CROP, LAMP, RED_LAMP, GREEN_LAMP, DEAD_LAMP, ICE, VALVE, CABLE
    }

    /** @param column 0 to 4 from west to east, @param row 0 to 4 from north to south, @param steps rooms between it and the shaft */
    public record Room(Kind kind, int column, int row, int steps, boolean onTheWay) {
        public int x() {
            return SHAFT_X + (column - 2) * CELL;
        }

        public int z() {
            return SHAFT_Z + row * CELL;
        }
    }

    private final long seed;
    private final Room[] rooms = new Room[COLUMNS * ROWS];
    /** For every cell: whether there is a way east, and whether there is one south. */
    private final boolean[] east = new boolean[COLUMNS * ROWS], south = new boolean[COLUMNS * ROWS];

    public DungeonPlan(long seed) {
        this.seed = seed;
        Random r = new Random(seed * 0x9E3779B97F4A7C15L + 0x51ED);
        while (!draw(r)) { // most are good at the first try
            Arrays.fill(rooms, null);
            Arrays.fill(east, false);
            Arrays.fill(south, false);
        }
    }

    // ---- the maze ------------------------------------------------------------------------------------------------

    private static final int START = 2, LAST = (ROWS - 1) * COLUMNS + 2;

    private static List<Integer> beside(int cell) {
        List<Integer> all = new ArrayList<>(4);
        int c = cell % COLUMNS;
        if (c > 0) {
            all.add(cell - 1);
        }
        if (c < COLUMNS - 1) {
            all.add(cell + 1);
        }
        if (cell >= COLUMNS) {
            all.add(cell - COLUMNS);
        }
        if (cell < COLUMNS * (ROWS - 1)) {
            all.add(cell + COLUMNS);
        }
        return all;
    }

    private void join(int a, int b) {
        int low = Math.min(a, b);
        (Math.abs(a - b) == 1 ? east : south)[low] = true;
    }

    public boolean joined(int a, int b) {
        int low = Math.min(a, b), far = Math.abs(a - b);
        return far == 1 && a / COLUMNS == b / COLUMNS ? east[low] : far == COLUMNS && south[low];
    }

    private boolean draw(Random r) {
        int n = COLUMNS * ROWS;
        int[] from = new int[n];
        Arrays.fill(from, -1);
        from[START] = START;
        ArrayDeque<Integer> open = new ArrayDeque<>(List.of(START));
        while (!open.isEmpty()) { // wander until every cell has been seen
            int at = open.peek();
            List<Integer> next = beside(at);
            next.removeIf(c -> from[c] >= 0 || c == LAST && r.nextInt(3) > 0);
            if (next.isEmpty()) {
                open.pop();
                continue;
            }
            int to = next.get(r.nextInt(next.size()));
            from[to] = at;
            if (to != LAST) {
                open.push(to);
            }
        }
        if (from[LAST] < 0) {
            return false;
        }
        List<Integer> way = new ArrayList<>();
        for (int c = LAST; c != START; c = from[c]) {
            way.add(c);
        }
        way.add(START);
        Collections.reverse(way);
        if (way.size() < 7 || way.size() > 10) {
            return false;
        }
        boolean[] kept = new boolean[n];
        way.forEach(c -> kept[c] = true);
        for (int i = 1; i < way.size(); i++) {
            join(way.get(i - 1), way.get(i));
        }
        // rooms to the side, each hung on one that is kept, and none on the first or the last
        int rest = 15 - way.size() + r.nextInt(3);
        List<Integer> cells = new ArrayList<>();
        for (int c = 0; c < n; c++) {
            cells.add(c);
        }
        for (int round = 0; round < 6 && rest > 0; round++) {
            Collections.shuffle(cells, r);
            for (int c : cells) {
                if (!kept[c] && rest > 0) {
                    for (int b : beside(c)) {
                        if (kept[b] && b != LAST && b != START) {
                            kept[c] = true;
                            join(c, b);
                            rest--;
                            break;
                        }
                    }
                }
            }
        }
        int[] steps = steps();
        int control = -1;
        for (int c = 0; c < n; c++) { // the card lies in the farthest room that leads nowhere
            if (kept[c] && !way.contains(c) && doors(c) == 1 && (control < 0 || steps[c] > steps[control])) {
                control = c;
            }
        }
        if (control < 0 || steps[control] < 4) {
            return false;
        }
        List<Kind> pack = new ArrayList<>();
        List<Kind> first = new ArrayList<>(List.of(Kind.CHASM, Kind.VALVES, Kind.POWER, Kind.CAVE_IN, Kind.STORE, Kind.QUARTERS, Kind.GREENHOUSE, Kind.LABORATORY));
        Collections.shuffle(first, r);
        pack.addAll(first);
        Collections.shuffle(first, r);
        pack.addAll(first);
        int card = 0;
        for (int pass = 0; pass < 2; pass++) { // those on the way first, so that the special ones are met
            for (int c = 0; c < n; c++) {
                if (kept[c] && way.contains(c) == (pass == 0)) {
                    Kind k = c == START ? Kind.ENTRY : c == LAST ? Kind.REST : c == control ? Kind.CONTROL : pack.get(card++);
                    if (k == Kind.CHASM && !straight(c)) { // a bridge needs two ends
                        k = Kind.CAVE_IN;
                    }
                    rooms[c] = new Room(k, c % COLUMNS, c / COLUMNS, steps[c], pass == 0);
                }
            }
        }
        return Arrays.stream(rooms).anyMatch(q -> q != null && q.kind == Kind.CHASM) && Arrays.stream(rooms).anyMatch(q -> q != null && q.kind == Kind.VALVES);
    }

    private int doors(int c) {
        int n = 0;
        for (int b : beside(c)) {
            n += joined(c, b) ? 1 : 0;
        }
        return n;
    }

    /** Whether one goes in on one side and out on the other, and nowhere else. */
    private boolean straight(int c) {
        int col = c % COLUMNS;
        boolean ew = col > 0 && col < COLUMNS - 1 && joined(c, c - 1) && joined(c, c + 1), ns = c >= COLUMNS && c < COLUMNS * (ROWS - 1) && joined(c, c - COLUMNS) && joined(c, c + COLUMNS);
        return doors(c) == 2 && (ew || ns);
    }

    private int[] steps() {
        int[] d = new int[COLUMNS * ROWS];
        Arrays.fill(d, -1);
        d[START] = 0;
        ArrayDeque<Integer> q = new ArrayDeque<>(List.of(START));
        while (!q.isEmpty()) {
            int a = q.poll();
            for (int b : beside(a)) {
                if (joined(a, b) && d[b] < 0) {
                    d[b] = d[a] + 1;
                    q.add(b);
                }
            }
        }
        return d;
    }

    public List<Room> rooms() {
        return Arrays.stream(rooms).filter(java.util.Objects::nonNull).toList();
    }

    public Room room(int column, int row) {
        return column < 0 || row < 0 || column >= COLUMNS || row >= ROWS ? null : rooms[row * COLUMNS + column];
    }

    // ---- what stands where ---------------------------------------------------------------------------------------

    private double chance(int x, int y, int z) {
        long h = seed + x * 0x9E3779B97F4A7C15L + y * 0xC2B2AE3D27D4EB4FL + z * 0x165667B19E3779F9L;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return ((h ^ h >>> 31) >>> 40) / (double) (1 << 24);
    }

    public Stuff at(int x, int y, int z) {
        Stuff shaft = shaft(x - SHAFT_X, y, z - SHAFT_Z, FLOOR + HIGH, false);
        if (shaft != Stuff.KEEP) {
            return shaft;
        }
        shaft = shaft(x - KING_X, y, z - VAULT_Z, FLOOR + HIGH, true);
        if (shaft != Stuff.KEEP) {
            return shaft;
        }
        int h = y - FLOOR;
        Stuff gate = gate(x - KING_X, h, z);
        if (gate != Stuff.KEEP) {
            return gate;
        }
        Stuff cave = cave(x - KING_X, h, z - KING_Z);
        if (cave != Stuff.KEEP) {
            return cave;
        }
        if (h > HIGH + 1 || h < -8) {
            return Stuff.KEEP;
        }
        if (Math.abs(x - KING_X) <= WALL + 1 && Math.abs(z - VAULT_Z) <= WALL + 1) {
            return room(Kind.VAULT, x - KING_X, h, z - VAULT_Z, -1);
        }
        int c = Math.floorDiv(x - SHAFT_X + 2 * CELL + CELL / 2, CELL), r = Math.floorDiv(z - SHAFT_Z + CELL / 2, CELL);
        Room room = room(c, r);
        int dx = x - SHAFT_X - (c - 2) * CELL, dz = z - SHAFT_Z - r * CELL;
        Stuff door = room == null ? Stuff.KEEP : passage(c, r, dx, h, dz);
        return door != Stuff.KEEP ? door : room == null || Math.abs(dx) > WALL || Math.abs(dz) > WALL ? Stuff.KEEP : room(room.kind, dx, h, dz, r * COLUMNS + c);
    }

    /** A shaft of three by three with a ladder and a landing every eight blocks. */
    private Stuff shaft(int x, int y, int z, int bottom, boolean closed) {
        int d = Math.max(Math.abs(x), Math.abs(z));
        if (d > 2 || y < bottom || y > 0) {
            return Stuff.KEEP;
        }
        if (d == 2) {
            return y == 0 ? Stuff.STRIPE : Math.floorMod(y, 8) == 0 ? Stuff.RIB : x == 0 && z == 2 && Math.floorMod(y, 8) == 4 ? Stuff.LAMP : Stuff.PLATE;
        }
        if (closed && y == bottom + 3) { // nobody gets at the vault from above
            return Stuff.SEAL;
        }
        return z == -1 && x == 0 ? Stuff.LADDER : Math.floorMod(y, 8) == 0 && y < 0 && (Math.floorMod(y, 16) == 0 ? x == 1 : x == -1) ? Stuff.GRATE : Stuff.AIR;
    }

    /** What goes on upwards from the plan to the real ground, for the hole in the roof of the cave and the shaft of the vault.
     * @param ground the height of the ground at this place */
    public Stuff above(int x, int y, int z, int ground) {
        int ax = Math.abs(x - KING_X), az = Math.abs(z - VAULT_Z);
        if (ax <= 2 && az <= 2) {
            return y > Math.max(0, ground) + 1 ? Stuff.KEEP : Math.max(ax, az) == 2 ? y == Math.max(0, ground) + 1 ? Stuff.STRIPE : Stuff.PLATE : ax == 0 && z == VAULT_Z - 1 ? Stuff.LADDER : Stuff.AIR;
        }
        double d = Math.hypot(x - KING_X, z - KING_Z);
        if (d >= 4) {
            return Stuff.KEEP;
        }
        boolean hole = d < 2.3 + 0.5 * chance(x, 31, z);
        return hole ? y == ground ? Stuff.GRATE : y < ground + 2 ? Stuff.AIR : Stuff.KEEP : y == ground && ground > FLOOR + CAVE_HIGH ? Stuff.STRIPE : Stuff.KEEP;
    }

    /** The way through the wall between two rooms, four blocks long. */
    private Stuff passage(int c, int r, int dx, int h, int dz) {
        for (int k = 0; k < 4; k++) {
            int sx = k == 0 ? 1 : k == 1 ? -1 : 0, sz = k == 2 ? 1 : k == 3 ? -1 : 0, along = dx * sx + dz * sz, side = sx != 0 ? dz : dx;
            Room a = room(c, r), b = room(c + sx, r + sz);
            if (along < WALL || Math.abs(side) > 2 || h < 0 || h > 4 || b == null || !joined(r * COLUMNS + c, (r + sz) * COLUMNS + c + sx)) {
                continue;
            }
            boolean lock = a.kind.air || b.kind.air, hole = Math.abs(side) <= 1 && h >= 1 && h <= 3;
            if (hole) {
                return Stuff.AIR;
            }
            if (along == WALL) {
                return h == 0 ? lock ? Stuff.FRAME : Stuff.STRIPE : lock ? h == 2 && side == 2 * (sx + sz) ? Stuff.CONTROLLER : Stuff.FRAME : Stuff.RIB;
            }
            // a lamp tells what is behind: green for air, red for none
            return h == 4 && side == 0 ? lock ? b.kind.air ? Stuff.GREEN_LAMP : Stuff.RED_LAMP : Stuff.LAMP : h == 0 ? Stuff.GRATE : Stuff.PLATE;
        }
        return Stuff.KEEP;
    }

    /** The gate that only the card opens, and the one behind the cave that opens when the machine is still. */
    private Stuff gate(int x, int h, int z) {
        int first = SHAFT_Z + (ROWS - 1) * CELL + WALL, end = (int) (KING_Z - CAVE + 3), back = (int) (KING_Z + CAVE - 3), vault = VAULT_Z - WALL;
        boolean before = z >= first && z <= end, behind = z >= back && z <= vault;
        if (!before && !behind || Math.abs(x) > 4 || h < 0 || h > 7) {
            return Stuff.KEEP;
        }
        if (before && z == first) { // the last room keeps its air: an airlock, and then the gate
            int ax = Math.abs(x);
            return ax <= 1 && h >= 1 && h <= 3 ? Stuff.AIR : ax <= 2 && h <= 4 ? h == 2 && x == 2 ? Stuff.CONTROLLER : Stuff.FRAME : h == HIGH || ax == 3 ? Stuff.RIB : Stuff.PLATE;
        }
        int wide = before ? 3 : 1, high = before ? 6 : 3;
        boolean hole = Math.abs(x) <= wide && h >= 1 && h <= high;
        if (before && z == first + 3 && hole) {
            return Stuff.GATE;
        }
        if (behind && z == vault - 1 && hole) {
            return Stuff.SEAL;
        }
        if (hole) {
            return before && h == high && Math.abs(x) == wide ? z % 4 == 0 ? Stuff.RED_LAMP : Stuff.STRIPE : Stuff.AIR;
        }
        if (Math.abs(x) > wide + 1 || h > high + 1) {
            return Stuff.KEEP;
        }
        return h == 0 ? Math.abs(x) == wide ? Stuff.STRIPE : Stuff.GRATE : z % 4 == 0 ? Stuff.RIB : Stuff.PLATE;
    }

    private Stuff cave(int x, int h, int z) {
        double d = Math.hypot(x, z);
        if (d > CAVE + 4 || h > CAVE_HIGH + 2 && d > 3.2) {
            return Stuff.KEEP;
        }
        if (h > 0) {
            if (d < 2.3 + 0.5 * chance(x, 31, z) && h > CAVE_HIGH - 3) { // light falls in from above
                return h + FLOOR <= 0 ? Stuff.AIR : Stuff.KEEP;
            }
            double a = Math.atan2(z, x), wide = CAVE * (1 + 0.05 * Math.sin(3 * a + 1) + 0.035 * Math.sin(7 * a + h * 0.3)), in = Math.pow(d / wide, 2.8) + Math.pow(h / CAVE_HIGH, 2.8) + 0.06 * (chance(x, h, z) - 0.5);
            if (in >= 1) {
                double turn = Math.abs(Math.IEEEremainder(a - Math.PI / 8, Math.PI / 4));
                if (h == 4 && in < 1.17 && turn * d < 0.6 && Math.abs(x) > 4) { // work lamps in the wall, some of them still burn
                    return chance(x, 51, z) < 0.35 ? Stuff.DEAD_LAMP : Stuff.LAMP;
                }
                return in < 1.5 ? chance(x, h, z) < 0.25 ? Stuff.BASALT : Stuff.ROCK : Stuff.KEEP;
            }
            for (int k = 0; k < 4; k++) { // rocks to hide behind from its lamps
                double b = Math.PI / 4 + k * Math.PI / 2, rx = 13.4 * Math.cos(b), rz = 13.4 * Math.sin(b), e = Math.hypot(x - rx, z - rz);
                if (e < 1.9 - h * 0.18 + 0.4 * chance(x, h, z) && h <= 5) {
                    return chance(x, h, z) < 0.12 ? Stuff.ICE : Stuff.BASALT;
                }
            }
            if (z >= -7 && z <= 7 && z % 2 == 0 && x == 15 && h <= 1 + Math.floorMod(z / 2, 3)) { // stones that it has put in order
                return Stuff.ROCK;
            }
            if (x == -15 && (z == -3 || z == -2 || z == 1) && h <= (z == -2 ? 2 : 1)) {
                return Stuff.CRATE;
            }
            return Stuff.AIR;
        }
        if (d > CAVE + 1 || h < -8) {
            return h < -8 || d > CAVE + 2.5 ? Stuff.KEEP : Stuff.ROCK;
        }
        for (double[] c : BasePlan.crusts()) {
            double r = Math.hypot(x + 0.5 - (c[0] - BasePlan.RING_X), z + 0.5 - (c[1] - BasePlan.RING_Z));
            if (r < c[2]) {
                return h > -2 ? Stuff.CRUST : h > (r > c[2] - 1 ? -5 : -7) ? Stuff.AIR : Stuff.BASALT;
            }
        }
        return h == 0 ? chance(x, 92, z) < 0.08 ? Stuff.BASALT : Stuff.DUST : Stuff.ROCK;
    }

    private Stuff room(Kind kind, int x, int h, int z, int cell) {
        int ax = Math.abs(x), az = Math.abs(z), d = Math.max(ax, az);
        if (d > WALL || h > HIGH) {
            return Stuff.KEEP;
        }
        if (kind == Kind.CHASM && h < 0) {
            return d == WALL || h == -8 ? Stuff.BASALT : h == -7 ? chance(x, 5, z) < 0.3 ? Stuff.ICE : Stuff.DUST : Stuff.AIR;
        }
        if (h < 0) {
            return Stuff.KEEP;
        }
        boolean wall = d == WALL, corner = ax >= WALL - 1 && az >= WALL - 1;
        if (h == HIGH) {
            return ax == 3 && az == 3 && kind != Kind.CAVE_IN ? lamp(kind, x, z) : Math.floorMod(x, 4) == 0 ? Stuff.RIB : Stuff.PLATE;
        }
        if (kind == Kind.CAVE_IN && !(wall && (ax <= 2 || az <= 2))) { // rock has come through its wall
            double fall = Math.hypot(x - 5.5, z - 5.5) * 0.75 + h * 0.9 + 1.4 * chance(x, h, z), other = Math.hypot(x + 6, z - 5) * 0.9 + h * 1.1 + 1.4 * chance(x, h, z);
            if (h > 0 && (fall < 6.2 || other < 4.4)) {
                return chance(x, h, z) < 0.07 ? Stuff.ICE : chance(h, x, z) < 0.3 ? Stuff.BASALT : Stuff.ROCK;
            }
        }
        if (wall || corner) {
            return corner ? Stuff.RIB : h == 1 ? Stuff.STRIPE : ax == 3 || az == 3 ? Stuff.RIB : Stuff.PLATE;
        }
        return inner(kind, x, h, z, cell);
    }

    private Stuff lamp(Kind kind, int x, int z) {
        return switch (kind) {
            case CHASM, STORE, POWER -> chance(x, 50, z) < 0.3 ? Stuff.DEAD_LAMP : Stuff.LAMP;
            case REST, VAULT, GREENHOUSE -> Stuff.LAMP;
            default -> chance(x, 50, z) < 0.12 ? Stuff.DEAD_LAMP : Stuff.LAMP;
        };
    }

    /** The inside of a room, eleven by eleven and five high. The middle and the ways to the four doors stay free. */
    private Stuff inner(Kind kind, int x, int h, int z, int cell) {
        int ax = Math.abs(x), az = Math.abs(z);
        boolean free = ax <= 1 || az <= 1;
        if (h == 0) {
            if (kind == Kind.GREENHOUSE && ax >= 2 && az >= 2 && z > -4) {
                return ax == 3 && az == 3 ? Stuff.WATER : Stuff.SOIL;
            }
            if (kind == Kind.CHASM) { // a bridge with a piece missing; the rest is down below
                int col = cell % COLUMNS;
                boolean ew = col > 0 && col < COLUMNS - 1 && joined(cell, cell - 1) && joined(cell, cell + 1);
                int along = ew ? x : z, side = ew ? az : ax;
                return Math.abs(along) == 5 ? Stuff.FLOOR : side <= 1 && Math.abs(along) >= 3 && chance(x, 6, z) < 0.9 ? Stuff.GRATE : Stuff.AIR;
            }
            return kind == Kind.POWER && (ax == 2 || az == 2) ? Stuff.CABLE : kind == Kind.ENTRY && ax <= 2 && az <= 2 ? Stuff.GRATE : ax == 2 && az <= 1 || az == 2 && ax <= 1 ? Stuff.STRIPE : Stuff.FLOOR;
        }
        if (free && kind != Kind.VAULT) {
            return Stuff.AIR;
        }
        return switch (kind) {
            case ENTRY -> ax == 5 && az >= 3 && h <= (z > 0 ? 2 : 1) ? Stuff.CRATE : ax == 2 && az == 2 && h <= 5 ? Stuff.BEAM : Stuff.AIR;
            case CONTROL -> az == 4 && ax >= 2 && ax <= 4 && h == 1 && !(z < 0 && x <= -3) /* the sealer blows there */ ? Stuff.CONSOLE : z == -5 && h >= 2 && h <= 4 || z == 5 && h >= 2 && h <= 3 ? Stuff.SCREEN : Stuff.AIR;
            case REST -> x == -5 && az >= 3 && h <= 2 ? Stuff.SHELF : Stuff.AIR;
            case QUARTERS -> ax == 2 && az == 3 && h <= 4 ? Stuff.BEAM : ax == 5 && az == 2 && h <= 2 ? Stuff.SHELF : Stuff.AIR;
            case GREENHOUSE -> ax == 5 && az == 5 ? Stuff.PIPE : h == 1 && z > -4 && !(ax == 3 && az == 3) && chance(x, 7, z) < 0.7 ? Stuff.CROP : h == 5 && az == 3 ? Stuff.PIPE : Stuff.AIR;
            case LABORATORY -> ax == 5 && h <= 3 && az >= 3 ? az == 4 ? Stuff.GLASS : Stuff.TANK : ax == 3 && az == 3 && h == 1 ? Stuff.CONSOLE : ax == 3 && az == 3 && h == 2 ? Stuff.GLASS : Stuff.AIR;
            case STORE -> { // stacks that make one look around corners
                int high = (int) (1 + 4 * chance(x / 2, 8, z / 2));
                yield (ax == 2 || ax == 3 || ax == 5) && (az == 2 || az == 3 || az == 5) && h <= high ? chance(x / 2, 9, z / 2) < 0.3 ? Stuff.SHELF : Stuff.CRATE : Stuff.AIR;
            }
            case POWER -> ax >= 3 && ax <= 4 && az >= 3 && az <= 4 ? h <= 3 ? Stuff.TANK : h == 4 ? Stuff.PIPE : Stuff.AIR : ax == 5 && az == 5 ? Stuff.PIPE : Stuff.AIR;
            case VALVES -> ax == 4 && az == 4 ? h <= 1 ? Stuff.BEAM : h == 2 ? Stuff.VALVE : Stuff.PIPE : ax == 5 && h == 4 || az == 5 && h == 4 ? Stuff.PIPE : Stuff.AIR;
            case VAULT -> ax <= 2 && az <= 2 && h == 1 && !(ax <= 1 && az <= 1) && z > 0 ? Stuff.STRIPE : ax == 5 && az >= 2 && h <= 3 ? Stuff.SHELF : Stuff.AIR;
            case CHASM, CAVE_IN -> Stuff.AIR;
        };
    }

    /** Everything that is more than a block. Facings as in {@link BasePlan.Thing}. */
    public List<BasePlan.Thing> things() {
        List<BasePlan.Thing> all = new ArrayList<>();
        int y = FLOOR + 1;
        all.add(new BasePlan.Thing(KING_X, y, KING_Z, "king", 2));
        for (int k = -1; k <= 1; k += 2) {
            all.add(new BasePlan.Thing(KING_X + 3 * k, y, VAULT_Z + 3, "chest dungeon_vault", 2));
        }
        for (Room r : rooms()) {
            int x = r.x(), z = r.z(), c = r.row * COLUMNS + r.column;
            boolean end = doors(c) == 1;
            if (r.kind.air) {
                all.add(new BasePlan.Thing(x - 4, y, z - 5, "machine oxygen_sealer", 0));
                all.add(new BasePlan.Thing(x - 3, y, z - 5, "machine battery_box", 0));
            }
            switch (r.kind) {
                case CONTROL -> {
                    all.add(new BasePlan.Thing(x, y, z, "card", 0));
                    all.add(new BasePlan.Thing(x - 3, y, z + 2, "mob hollow_suit", 0));
                    all.add(new BasePlan.Thing(x + 3, y, z - 2, "mob hollow_suit", 0));
                }
                case REST -> {
                    all.add(new BasePlan.Thing(x + 4, y, z + 3, "bed", 3));
                    all.add(new BasePlan.Thing(x + 4, y, z + 5, "bed", 3));
                    all.add(new BasePlan.Thing(x + 5, y, z - 3, "machine oxygen_compressor", 1));
                    all.add(new BasePlan.Thing(x + 5, y, z - 4, "chest dungeon_supplies", 1));
                }
                case QUARTERS -> {
                    all.add(new BasePlan.Thing(x + 3, y, z + 4, "bed", 3));
                    all.add(new BasePlan.Thing(x + 3, y, z - 4, "bed", 3));
                    all.add(new BasePlan.Thing(x - 3, y, z + 4, "bed", 1));
                }
                case LABORATORY -> all.add(new BasePlan.Thing(x + 3, y, z + 4, "mob glass_crab", 0));
                case STORE, CAVE_IN -> all.add(new BasePlan.Thing(x - 3, y, z - 4, r.steps % 2 == 0 ? "mob glass_crab" : "mob hollow_suit", 0));
                case POWER -> {
                    all.add(new BasePlan.Thing(x + 2, y, z - 2, "mob hollow_suit", 0));
                    all.add(new BasePlan.Thing(x - 2, y, z + 2, "mob hollow_suit", 0));
                }
                default -> {
                }
            }
            if (end && r.kind != Kind.CONTROL && r.kind != Kind.REST && r.kind != Kind.ENTRY || r.kind == Kind.STORE) {
                all.add(new BasePlan.Thing(x + (r.kind == Kind.STORE ? 4 : 5), y, z - (r.kind == Kind.LABORATORY ? 2 : 4), "chest dungeon_supplies", 1));
            }
        }
        return all;
    }

    /** The rooms one has to go through, as their places in order: to the card, and from there to the gate. */
    public List<Room> walk() {
        List<Room> all = new ArrayList<>();
        int card = 0;
        for (Room r : rooms()) {
            card = r.kind == Kind.CONTROL ? r.row * COLUMNS + r.column : card;
        }
        all.addAll(between(START, card));
        all.addAll(between(card, LAST).subList(1, between(card, LAST).size()));
        return all;
    }

    private List<Room> between(int a, int b) {
        int[] from = new int[COLUMNS * ROWS];
        Arrays.fill(from, -1);
        from[b] = b;
        ArrayDeque<Integer> q = new ArrayDeque<>(List.of(b));
        while (!q.isEmpty()) {
            int c = q.poll();
            for (int d : beside(c)) {
                if (joined(c, d) && from[d] < 0) {
                    from[d] = c;
                    q.add(d);
                }
            }
        }
        List<Room> all = new ArrayList<>();
        for (int c = a; ; c = from[c]) {
            all.add(rooms[c]);
            if (c == b) {
                return all;
            }
        }
    }
}
