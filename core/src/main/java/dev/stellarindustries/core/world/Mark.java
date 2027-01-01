package dev.stellarindustries.core.world;

/**
 * A mark that something left in soft ground, packed into one number so that a chunk can keep many: where in the chunk (in 1/256 of a
 * block), how high (in 1/16), which way it points, what made it and how deep it is.
 */
public final class Mark {
    public enum Kind {
        /** Width and length in pixels, 16 to a block, and where the picture is on the sheet. */
        LEFT(7, 10, 0, 0), RIGHT(7, 10, 8, 0), HARE(6, 6, 16, 0), CLAW(4, 6, 24, 0), FOOT(16, 16, 32, 0), STREAK(9, 32, 0, 16), HOLLOW(14, 20, 16, 16);

        public final int wide, longways, u, v;

        Kind(int wide, int longways, int u, int v) {
            this.wide = wide;
            this.longways = longways;
            this.u = u;
            this.v = v;
        }

        private static final Kind[] ALL = values();
    }

    private Mark() {
    }

    /** @param turn in degrees, 0 towards +z as a player looks, growing to the right; @param deep 0..3 */
    public static long of(Kind kind, double x, double y, double z, double turn, int deep) {
        long a = (long) Math.floor((x - 16 * Math.floor(x / 16)) * 256) & 0xFFF, c = (long) Math.floor((z - 16 * Math.floor(z / 16)) * 256) & 0xFFF;
        long b = Math.round(y * 16) + 0x8000 & 0xFFFF, t = Math.round(turn * 256 / 360) & 0xFF;
        return a | c << 12 | b << 24 | t << 40 | (long) kind.ordinal() << 48 | (long) Math.clamp(deep, 0, 3) << 53;
    }

    /** From the corner of the chunk. */
    public static double x(long m) {
        return ((m & 0xFFF) + 0.5) / 256;
    }

    public static double z(long m) {
        return ((m >>> 12 & 0xFFF) + 0.5) / 256;
    }

    public static double y(long m) {
        return ((m >>> 24 & 0xFFFF) - 0x8000) / 16.0;
    }

    public static double turn(long m) {
        return (m >>> 40 & 0xFF) * 360 / 256.0;
    }

    public static Kind kind(long m) {
        return Kind.ALL[(int) Math.min(m >>> 48 & 31, Kind.ALL.length - 1)];
    }

    public static int deep(long m) {
        return (int) (m >>> 53 & 3);
    }
}
