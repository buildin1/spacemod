package dev.stellarindustries.core.world;

import java.util.ArrayList;
import java.util.List;

/**
 * The shape of the Moon's ground. A pure function of the seed and the place: any thread may ask for any column at any time, and the
 * landing computer knows the ground before the world has made it.
 */
public final class MoonTerrain {
    public static final int MIN_Y = 0;
    public static final int HEIGHT = 256;
    /** The height around which everything lies. */
    public static final int LEVEL = 72;
    /** Distance between crater centres, largest radius, and how many of ten cells hold one. */
    private static final double[][] CRATERS = {{420, 150, 5}, {150, 52, 6}, {56, 19, 6}, {22, 7, 4}};

    private final long seed;

    public MoonTerrain(long seed) {
        this.seed = seed;
    }

    /** The y of the highest solid block, also at the bottom of a hole. */
    public int height(int x, int z) {
        double[] pit = pit(x, z);
        return pit != null && pit[1] < 1 ? (int) pit[0] : (int) Math.floor(exact(x, z)) + boulder(x, z);
    }

    private static final int BOULDER_CELL = 19;

    /** Blocks of rock that lie on top of the ground here: what the impacts threw out. More of them in the bright highlands. */
    public int boulder(int x, int z) {
        int cx = Math.floorDiv(x, BOULDER_CELL), cz = Math.floorDiv(z, BOULDER_CELL);
        long h = hash(cx, cz, 73);
        double radius = 0.7 + 2.3 * Math.pow(unit(h, 8), 3), px = (cx + 0.5) * BOULDER_CELL + 10 * (unit(h, 20) - 0.5), pz = (cz + 0.5) * BOULDER_CELL + 10 * (unit(h, 32) - 0.5);
        double dx = x + 0.5 - px, dz = (z + 0.5 - pz) * (0.8 + 0.5 * unit(h, 44)), d = Math.sqrt(dx * dx + dz * dz) / radius + 0.25 * (unit(hash(x, z, 74), 8) - 0.5);
        if (d >= 1 || Math.floorMod(h, 10) >= (sea(x, z) > 0.5 ? 2 : 4) || hollow(x, z)) {
            return 0;
        }
        return Math.max(1, (int) Math.round(radius * 1.15 * Math.sqrt(1 - Math.max(0, d) * Math.max(0, d))));
    }

    /** What the ground would be without holes in it. */
    public int surface(int x, int z) {
        return (int) Math.floor(exact(x, z));
    }

    /** The height of a square of ground that is this many blocks wide, as one sees it from far away: without boulders, and on average. */
    public int roughly(int x, int z, int wide) {
        if (wide <= 8) {
            double[] pit = pit(x, z);
            return pit != null && pit[1] < 1 ? (int) pit[0] : surface(x, z);
        }
        double sum = 0;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                sum += exact(x + i * wide / 3.0, z + j * wide / 3.0);
            }
        }
        return (int) Math.round(sum / 9);
    }

    // ---- holes: pits that the Sun never reaches, and tunnels where lava ran --------------------------------------

    private static final double PIT_CELL = 230;
    /** How far the bottom of a pit goes on under the rock, as a share of its radius, and how high it is there. */
    public static final double UNDER = 1.75;
    public static final int UNDER_HEIGHT = 6;

    /** The pit at this place as {floor, distance from its middle in radii}, or null. Its shaft ends at 1, the hall below at {@link #UNDER}. */
    public double[] pit(int x, int z) {
        int cx = (int) Math.floor(x / PIT_CELL), cz = (int) Math.floor(z / PIT_CELL);
        long h = hash(cx, cz, 71);
        if (Math.floorMod(h, 10) >= 5) {
            return null;
        }
        double radius = 8 + 6 * unit(h, 8), px = (cx + 0.2 + 0.6 * unit(h, 20)) * PIT_CELL, pz = (cz + 0.2 + 0.6 * unit(h, 32)) * PIT_CELL;
        double dx = x - px, dz = z - pz, wobble = 1 + 0.12 * Math.sin(3 * Math.atan2(dz, dx) + unit(h, 40) * 6), d = Math.sqrt(dx * dx + dz * dz) / (radius * wobble);
        return d >= UNDER ? null : new double[]{Math.max(MIN_Y + 10, Math.floor(exact(px, pz)) - 34), d};
    }

    /** The tunnel under this place as {lowest, highest} block of air, or null. They run under the dark plains. */
    public int[] tube(int x, int z) {
        double sea = sea(x, z);
        if (sea < 0.5) {
            return null;
        }
        double n = Math.abs(fbm(x / 170.0, z / 170.0, 81, 2) - 0.5) / 0.022;
        if (n >= 1) {
            return null;
        }
        double middle = LEVEL - 34 + 9 * (noise(x / 90.0, z / 90.0, 83) - 0.5), high = Math.sqrt(1 - n * n);
        int low = (int) Math.floor(middle - 2.4 * high), top = (int) Math.floor(middle + 5.2 * high);
        return top - low < 2 ? null : new int[]{low, top};
    }

    /** Where the roof of a tunnel has fallen in, so that one can look down into it. */
    public boolean skylight(int x, int z) {
        if (noise(x / 23.0, z / 23.0, 85) < 0.86) {
            return false;
        }
        return Math.abs(fbm(x / 170.0, z / 170.0, 81, 2) - 0.5) / 0.022 < 0.8 && tube(x, z) != null;
    }

    /** No place to put a ship. */
    public boolean hollow(int x, int z) {
        return pit(x, z) != null || tube(x, z) != null;
    }

    // ---- ores ----------------------------------------------------------------------------------------------------

    public enum Ore {
        ILMENITE, RARE_EARTH
    }

    /** A lump of ore around a point. */
    public record Vein(Ore ore, double x, double y, double z, double radius) {
        /** @param ragged 0..1, different for each block */
        public boolean holds(int bx, int by, int bz, double ragged) {
            double dx = bx - x, dy = (by - y) * 1.3, dz = bz - z;
            return dx * dx + dy * dy + dz * dz < radius * radius * (0.6 + 0.6 * ragged);
        }
    }

    /** The lumps whose middle lies in this chunk. */
    public List<Vein> veins(int cx, int cz) {
        List<Vein> all = new ArrayList<>();
        for (int k = 0; k < 9; k++) {
            long h = hash(cx, cz, 90 + k);
            double x = cx * 16 + 16 * unit(h, 4), z = cz * 16 + 16 * unit(h, 16), down = unit(h, 28);
            boolean plain = sea(x, z) > 0.5;
            if (plain ? k < 9 : k < 3) {
                int top = surface((int) x, (int) z);
                all.add(new Vein(plain ? Ore.ILMENITE : Ore.RARE_EARTH, x, plain ? top - 1 - 46 * down * down : top - 6 - 40 * down, z, (plain ? 1.5 : 1.2) + 0.9 * unit(h, 40)));
            }
        }
        return all;
    }

    /** Patches of dust that has caught what the Sun blows out. */
    public boolean helium(int x, int z) {
        double dx = 9 * (noise(x / 7.0, z / 7.0, 88) - 0.5), dz = 9 * (noise(x / 7.0, z / 7.0, 89) - 0.5); // so that its edge is ragged
        return sea(x, z) > 0.2 && noise((x + dx) / 15.0, (z + dz) / 15.0, 87) + 0.16 * (unit(hash(x, z, 90), 8) - 0.5) > 0.84;
    }

    private double exact(double x, double z) {
        double sea = sea(x, z);
        double rough = 1 - 0.75 * sea;
        double y = LEVEL - 9 * sea + 11 * rough * (fbm(x / 230, z / 230, 11, 4) - 0.5) * 2 + 2.2 * (noise(x / 31, z / 31, 12) - 0.5);
        for (int i = 0; i < CRATERS.length; i++) {
            y += craters(x, z, i) * (i == 0 ? 1 - 0.5 * sea : 1 - 0.3 * sea);
        }
        return Math.clamp(y, MIN_Y + 8, MIN_Y + HEIGHT - 40);
    }

    /** 0 in the bright highlands, 1 in the dark plains of old lava. */
    public double sea(double x, double z) {
        double n = fbm(x / 900, z / 900, 3, 3);
        double t = Math.clamp((n - 0.47) / 0.10, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private double craters(double x, double z, int kind) {
        double cell = CRATERS[kind][0], largest = CRATERS[kind][1];
        int cx = (int) Math.floor(x / cell), cz = (int) Math.floor(z / cell);
        double sum = 0;
        for (int i = cx - 1; i <= cx + 1; i++) {
            for (int j = cz - 1; j <= cz + 1; j++) {
                long h = hash(i, j, 40 + kind);
                if (Math.floorMod(h, 10) >= CRATERS[kind][2]) {
                    continue;
                }
                double radius = largest * (0.35 + 0.65 * unit(h, 8));
                double px = (i + 0.2 + 0.6 * unit(h, 20)) * cell, pz = (j + 0.2 + 0.6 * unit(h, 32)) * cell;
                double d = Math.sqrt((x - px) * (x - px) + (z - pz) * (z - pz)) / radius;
                if (d < 1.8) {
                    sum += bowl(d, radius);
                }
            }
        }
        return sum;
    }

    /** A bowl, a raised rim and a gentle slope outside. Large craters are flatter and have a hill in the middle. */
    private static double bowl(double d, double radius) {
        double depth = radius < 25 ? radius * 0.30 : 7.5 + (radius - 25) * 0.11, rim = depth * 0.28;
        if (d < 1) {
            double y = (depth + rim) * d * d * (radius > 40 ? d * d : 1) - depth;
            if (radius > 60 && d < 0.22) {
                double k = 1 - d / 0.22;
                y += depth * 0.55 * k * k * (3 - 2 * k);
            }
            return y;
        }
        double k = (1.8 - d) / 0.8;
        return rim * k * k * (3 - 2 * k);
    }

    /** How uneven the ground is where a ship of this radius would stand: the difference between the highest and the lowest block. */
    public int unevenness(int x, int z, int radius) {
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (int i = -radius; i <= radius; i += Math.max(1, radius / 2)) {
            for (int j = -radius; j <= radius; j += Math.max(1, radius / 2)) {
                int y = height(x + i, z + j);
                low = Math.min(low, y);
                high = Math.max(high, y);
                if (hollow(x + i, z + j)) {
                    return 100;
                }
            }
        }
        return high - low;
    }

    /** The flattest place near the one that was asked for, as {x, z}. Looks outwards in rings and stops at the first flat one. */
    public int[] landingSite(int x, int z) {
        int[] best = {x, z};
        int least = unevenness(x, z, 3);
        for (int ring = 8; ring <= 160 && least > 1; ring += 8) {
            for (int k = 0; k < 16; k++) {
                int px = x + (int) Math.round(ring * Math.cos(k * Math.PI / 8)), pz = z + (int) Math.round(ring * Math.sin(k * Math.PI / 8));
                int uneven = unevenness(px, pz, 3);
                if (uneven < least) {
                    least = uneven;
                    best = new int[]{px, pz};
                }
            }
        }
        return best;
    }

    private double fbm(double x, double z, int salt, int octaves) {
        double sum = 0, weight = 0.5, all = 0;
        for (int i = 0; i < octaves; i++) {
            sum += weight * noise(x, z, salt + 100 * i);
            all += weight;
            x = x * 2.03 + 17.3;
            z = z * 2.03 - 9.1;
            weight *= 0.5;
        }
        return sum / all;
    }

    private double noise(double x, double z, int salt) {
        int i = (int) Math.floor(x), j = (int) Math.floor(z);
        double fx = x - i, fz = z - j;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        double a = unit(hash(i, j, salt), 10), b = unit(hash(i + 1, j, salt), 10), c = unit(hash(i, j + 1, salt), 10), d = unit(hash(i + 1, j + 1, salt), 10);
        return (a + (b - a) * fx) * (1 - fz) + (c + (d - c) * fx) * fz;
    }

    /** 0..1 from ten bits of a hash. */
    private static double unit(long h, int shift) {
        return ((h >>> shift) & 1023) / 1023.0;
    }

    public long hash(int x, int z, int salt) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL) ^ (salt * 0x165667B19E3779F9L);
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }
}
