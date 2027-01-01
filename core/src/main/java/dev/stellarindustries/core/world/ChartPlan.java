package dev.stellarindustries.core.world;

/**
 * How the picture of the land around a landing place is divided: four squares around the same middle, each of them coarser and wider
 * than the one before, side by side in one texture. The sky shader knows the same numbers.
 */
public final class ChartPlan {
    public static final int SIZE = 256, LEVELS = 4, CELLS = SIZE * SIZE * LEVELS;
    /** Each level has cells this many powers of two wider than the last. */
    public static final int EARTH_STEP = 3, MOON_STEP = 2;

    private ChartPlan() {
    }

    /** Metres along one side of a cell. */
    public static int metres(int level, boolean moon) {
        return 2 << level * (moon ? MOON_STEP : EARTH_STEP);
    }

    /** The block in the middle of a cell. */
    public static int at(int middle, int level, int i, boolean moon) {
        int m = metres(level, moon);
        return middle + (i - SIZE / 2) * m + m / 2;
    }

    public static int cell(int level, int i, int j) {
        return (level * SIZE + j) * SIZE + i;
    }
}
