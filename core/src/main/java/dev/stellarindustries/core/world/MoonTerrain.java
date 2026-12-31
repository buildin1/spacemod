package dev.stellarindustries.core.world;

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

    /** The y of the highest solid block. */
    public int height(int x, int z) {
        return (int) Math.floor(exact(x, z));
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
