package dev.stellarindustries.core.world;

import java.util.ArrayList;
import java.util.List;

/**
 * The plan of the abandoned base: what stands at each place, counted from its north-west corner and from the ground. A pure function,
 * so that every chunk can build its own part. North is the yard with the shaft that leads down to {@link DungeonPlan}, south of it are
 * six rooms.
 *
 * <pre>
 *        ( the yard, 33 across )
 *   greenhouse | command room | laboratory      air | air | air
 *   -----------+--------------+-----------
 *   quarters   | hall         | workshop        air | none | none, a hole in its roof
 * </pre>
 */
public final class BasePlan {
    public static final int WIDTH = 41, DEPTH = 74, DOWN = 12, UP = 16;
    /** The yard: its middle and how far the level ground goes. The cave of the machine is as wide. */
    public static final int RING_X = 20, RING_Z = 17;
    public static final double RING = 15.6;
    private static final int Z = 33, HIGH = 5;
    private static final int[] XS = {1, 13, 27, 39}, ZS = {Z + 3, Z + 17, Z + 29};

    public enum Stuff {
        /** Leave what is there. */ KEEP, /** Rock where there is nothing. */ FILL, AIR, ROCK, DUST, BASALT, CRUST, WALL, FLOOR, TRIM, GLASS, FRAME, CONTROLLER, BARS, SOIL, WATER, CROP, DEAD_BUSH, PAD, DESK, SCREEN, LAMP, DIM_LAMP, BEAM, GRATE
    }

    /** @param what a word for the kind and more words about it, @param facing 0 south, 1 west, 2 north, 3 east */
    public record Thing(int x, int y, int z, String what, int facing) {
    }

    /** A door in a wall. Without a controller it is only a hole. */
    private record Door(boolean alongX, int wall, int from, int to, boolean works) {
        boolean has(int x, int z, int y, int more) {
            int a = alongX ? x : z, b = alongX ? z : x;
            return b == wall && a >= from - more && a <= to + more && y >= 1 - more && y <= 3 + more;
        }
    }

    private static final Door[] DOORS = {
            new Door(false, 13, Z + 22, Z + 23, true), new Door(false, 27, Z + 22, Z + 23, false), new Door(true, Z + 17, 19, 21, true), new Door(true, Z + 17, 6, 7, true),
            new Door(false, 27, Z + 9, Z + 10, true), new Door(true, Z + 17, 32, 33, true), new Door(true, Z + 3, 19, 21, true), new Door(true, Z + 29, 19, 21, false)};

    private final long seed;

    public BasePlan(long seed) {
        this.seed = seed;
    }

    /** 0 to 1, always the same for one place. */
    private double chance(int x, int y, int z) {
        long h = seed + x * 0x9E3779B97F4A7C15L + y * 0xC2B2AE3D27D4EB4FL + z * 0x165667B19E3779F9L;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return ((h ^ h >>> 31) >>> 40) / (double) (1 << 24);
    }

    /** Middles of the places in the ring that do not hold much, as {x, z, radius}. */
    public static double[][] crusts() {
        double[][] all = new double[5][];
        for (int i = 0; i < all.length; i++) {
            double a = Math.PI * 2 * (i + 0.25) / all.length;
            all[i] = new double[]{RING_X + 0.5 + 9.2 * Math.cos(a), RING_Z + 0.5 + 9.2 * Math.sin(a), 4.4};
        }
        return all;
    }

    public Stuff at(int x, int y, int z) {
        boolean inside = x >= XS[0] && x <= XS[3] && z >= ZS[0] && z <= ZS[2];
        double ring = Math.hypot(x - RING_X, z - RING_Z);
        if (inside) {
            return house(x, y, z);
        }
        if (ring < RING + 2.6) {
            return ring(x, y, z, ring);
        }
        // around the house and before its door the ground is made level, and its edge runs out into the land
        double far = Math.max(Math.max(XS[0] - x, x - XS[3]), Math.max(ZS[0] - z, z - ZS[2]));
        if (far <= 0) {
            return Stuff.KEEP;
        }
        if (Math.abs(x - 20) <= 3 && z > ZS[2] + 3 && z <= ZS[2] + 9 && Math.abs(z - ZS[2] - 6) <= 1 && Math.abs(x - 20) <= 1 && y == 1) {
            return chance(x, 90, z) < 0.6 ? Stuff.PAD : Stuff.AIR; // what is left of their launch pad
        }
        return y > (far > 1 ? 1 : 0) && far < 3 + y * 0.8 || y > 0 && z > ZS[2] && Math.abs(x - 20) < 7 ? Stuff.AIR : y <= 0 && y > -DOWN + 2 && far < 3 ? (y == 0 ? Stuff.DUST : Stuff.FILL) : Stuff.KEEP;
    }

    private Stuff ring(int x, int y, int z, double d) {
        boolean gate = Math.abs(x - RING_X) <= 2 && z > RING_Z;
        if (d >= RING) { // a wall of rock around it, but for the way to the house
            int high = (int) (2 + 2.4 * (1 - Math.abs(d - RING - 1.2) / 1.6) + chance(x, 91, z));
            return gate ? y > 0 ? Stuff.AIR : y == 0 ? Stuff.FLOOR : Stuff.FILL : y > high ? Stuff.AIR : y >= 1 ? Stuff.ROCK : Stuff.FILL;
        }
        if (y > 0) {
            return tower(x - RING_X, y, z - RING_Z);
        }
        return y == 0 ? chance(x, 92, z) < 0.07 ? Stuff.BASALT : Stuff.DUST : Stuff.ROCK;
    }

    /** Over the shaft: four legs, a deck, and the wheel that once let the cage down. */
    private Stuff tower(int x, int y, int z) {
        int ax = Math.abs(x), az = Math.abs(z), d = Math.max(ax, az);
        if (y <= 9) {
            return ax == 4 && az == 4 ? Stuff.BEAM : y == 1 && d == 2 && !(ax <= 1 && z == 2) ? Stuff.BARS : y == 9 && d == 3 && ax == az ? Stuff.LAMP : Stuff.AIR;
        }
        if (y == 10) {
            return d <= 4 && d >= 2 ? Stuff.GRATE : Stuff.AIR;
        }
        double wheel = Math.hypot(z, y - 13);
        return x == 0 && wheel < 2.9 && (wheel > 1.9 || wheel < 0.6 || z == 0 || y == 13) ? Stuff.BEAM : ax == 1 && z == 0 && y <= 13 ? Stuff.BEAM : Stuff.AIR;
    }

    private Stuff house(int x, int y, int z) {
        if (y > HIGH + 1) {
            boolean mast = x == 24 && z == Z + 25;
            return mast && y <= HIGH + 9 ? Stuff.BARS : Stuff.AIR;
        }
        if (y < 0) {
            return y > -DOWN + 2 ? Stuff.ROCK : Stuff.FILL;
        }
        boolean wx = x == XS[0] || x == XS[1] || x == XS[2] || x == XS[3], wz = z == ZS[0] || z == ZS[1] || z == ZS[2];
        boolean west = x < XS[1], east = x > XS[2], north = z < ZS[1];
        for (Door d : DOORS) {
            if (d.has(x, z, y, 0)) {
                return Stuff.AIR;
            }
            if (d.has(x, z, y, 1)) {
                int along = d.alongX ? x : z;
                return d.works && y == 2 && along == d.to + 1 ? Stuff.CONTROLLER : d.works || chance(x, y, z) < 0.7 ? Stuff.FRAME : Stuff.WALL;
            }
        }
        // the roof of the workshop, where something came through, and a corner of the hall
        double hole = Math.hypot(Math.hypot(x - 34, z - (Z + 24)), (y - 5) * 0.8) - 1.2 * chance(x, y, z), corner = Math.hypot(Math.hypot(x - 16.8, z - (Z + 29)), (y - 3) * 1.1) - 1.1 * chance(x, y, z);
        if (y > 0 && (hole < 3.4 || corner < 1.6)) {
            return Stuff.AIR;
        }
        if (y == HIGH + 1) {
            boolean edge = wx || wz;
            return edge && (x == XS[0] || x == XS[3] || z == ZS[0] || z == ZS[2]) ? Stuff.TRIM : Stuff.AIR;
        }
        if (y == HIGH) {
            return !wx && !wz && west && north && x > 3 && x < 11 && z > ZS[0] + 2 && z < ZS[1] - 2 ? Stuff.GLASS : Stuff.WALL;
        }
        if (wx || wz) {
            boolean window = y >= 2 && y <= 3 && (z == ZS[0] && (x >= 15 && x <= 17 || x >= 23 && x <= 25) || x == XS[0] && (z > ZS[0] + 3 && z < ZS[0] + 8 || z > ZS[1] + 3 && z < ZS[1] + 6) || x == XS[3] && z > ZS[0] + 4 && z < ZS[0] + 9);
            return window ? Stuff.GLASS : y == 1 ? Stuff.TRIM : Stuff.WALL;
        }
        if (y == 0) {
            if (west && north && z >= ZS[0] + 2 && z <= ZS[1] - 3 && x != 7) {
                return x == 4 || x == 10 ? Stuff.WATER : x == 2 || x == 12 ? Stuff.FLOOR : chance(x, 93, z) < 0.18 ? Stuff.DEAD_BUSH : Stuff.SOIL;
            }
            return Stuff.FLOOR;
        }
        if (y == HIGH - 1) {
            boolean dark = !west && !north;
            if ((x == 7 || x == 17 || x == 23 || x == 33) && (z == ZS[0] + 7 || z == ZS[1] + 6)) {
                return dark ? chance(x, 94, z) < 0.6 ? Stuff.DIM_LAMP : Stuff.AIR : west && north ? Stuff.AIR : Stuff.LAMP;
            }
        }
        if (y == 1 && west && north && z >= ZS[0] + 2 && z <= ZS[1] - 3 && x != 7 && x != 4 && x != 10 && x > 2 && x < 12 && chance(x, 93, z) >= 0.18 && chance(x, 95, z) < 0.5) {
            return Stuff.CROP;
        }
        if (!west && !east && north && z == ZS[0] + 3 && x >= 15 && x <= 25 && Math.abs(x - 20) > 1) { // the desk under the windows
            return y == 1 ? Stuff.DESK : y == 2 && x % 2 == 0 ? Stuff.SCREEN : Stuff.AIR;
        }
        return Stuff.AIR;
    }

    /** Everything that is more than a block. */
    public List<Thing> things() {
        List<Thing> all = new ArrayList<>();
        int n = ZS[0], s = ZS[1];
        // quarters
        for (int i = 0; i < 3; i++) {
            all.add(new Thing(3, 1, s + 2 + i * 3, "bed", 1));
        }
        all.add(new Thing(12, 1, s + 10, "chest base_quarters", 1));
        all.add(new Thing(2, 1, s + 11, "machine oxygen_sealer", 3));
        all.add(new Thing(3, 1, s + 11, "machine battery_box", 2));
        // greenhouse
        all.add(new Thing(12, 1, n + 1, "machine oxygen_sealer", 1));
        all.add(new Thing(11, 1, n + 1, "machine battery_box", 0));
        all.add(new Thing(2, 1, n + 1, "machine fluid_tank", 0));
        // command room
        all.add(new Thing(14, 1, s - 1, "machine oxygen_sealer", 2));
        all.add(new Thing(15, 1, s - 1, "machine battery_box", 2));
        all.add(new Thing(26, 1, s - 1, "chest base_command", 2));
        // laboratory
        all.add(new Thing(38, 1, n + 1, "machine oxygen_sealer", 1));
        all.add(new Thing(37, 1, n + 1, "machine battery_box", 0));
        all.add(new Thing(38, 1, s - 2, "machine circuit_fabricator empty", 1));
        all.add(new Thing(38, 1, s - 4, "machine electrolyzer empty", 1));
        all.add(new Thing(30, 1, n + 1, "chest base_laboratory", 0));
        // workshop
        all.add(new Thing(37, 1, s + 11, "machine arc_furnace empty", 2));
        all.add(new Thing(29, 1, s + 11, "chest base_workshop", 2));
        all.add(new Thing(30, 1, s + 7, "mob hollow_suit", 0));
        all.add(new Thing(34, 1, s + 4, "mob glass_crab", 0));
        // hall
        all.add(new Thing(16, 1, s + 4, "mob hollow_suit", 0));
        all.add(new Thing(24, 1, s + 8, "mob hollow_suit", 0));
        return all;
    }
}
