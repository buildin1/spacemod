package dev.stellarindustries.core.flight;

/**
 * How many ticks each phase takes, and which second of the {@link FlightScript} belongs to each of them. Twenty ticks are one second.
 *
 * @param bounds the second of the script at which each phase begins, and the end of the last one
 * @param starts the ticks since ignition at which each phase begins, and the end of the last one
 * @param speed  how many seconds of what is shown go by in one second
 */
public record FlightTimes(FlightScript script, int pace, double[] bounds, int[] starts, double speed) {
    /** 0 the first time, 1 when everybody on board has made the trip before, 2 for tests. */
    public static final int IN_FULL = 0, KNOWN = 1, TEST = 2;
    /**
     * Ignition, ascent, space, the long way, the other world, landing, settling. Worlds are changed high above the ground with the engine
     * running. The last one before the landing ends on a quiet orbit, where the ship can go around as often as the ground needs.
     */
    private static final double[] OUT = {0, 6, 24.1, 48, 96, 108, 148, 152}, BACK = {0, 4, 13.3, 32, 71.5, 82, 122, 126};
    private static final FlightTimes[] MADE = new FlightTimes[6];

    static {
        for (int i = 0; i < 6; i++) {
            MADE[i] = make(i < 3 ? FlightScript.OUT : FlightScript.BACK, i % 3);
        }
    }

    public static FlightTimes of(boolean out, int pace) {
        return MADE[(out ? 0 : 3) + Math.clamp(pace, 0, 2)];
    }

    private static FlightTimes make(FlightScript script, int pace) {
        double[] bounds = script.out ? OUT : BACK;
        double speed = pace == TEST ? 2 : 1;
        int[] starts = new int[bounds.length];
        for (int i = 0; i < starts.length; i++) {
            double shown = bounds[i];
            if (pace != IN_FULL) { // look for it, because there is no formula for the way back
                double a = 0, b = script.shortLength;
                for (int k = 0; k < 50; k++) {
                    double m = (a + b) / 2;
                    if (script.toFull(m) < bounds[i]) {
                        a = m;
                    } else {
                        b = m;
                    }
                }
                shown = (a + b) / 2;
            }
            starts[i] = (int) Math.round(shown * 20 / speed);
        }
        return new FlightTimes(script, pace, bounds, starts, speed);
    }

    public int of(FlightPhase phase) {
        int i = phase.ordinal() - 1;
        return i < 0 ? Integer.MAX_VALUE : starts[i + 1] - starts[i]; // on board, until somebody launches
    }

    /** All of it, from ignition until the engine is off again. */
    public int all() {
        return starts[starts.length - 2];
    }

    /** The second of the script. */
    public double second(FlightPhase phase, double ticks) {
        if (phase == FlightPhase.BOARDING) {
            return 0;
        }
        double shown = (starts[phase.ordinal() - 1] + Math.min(ticks, of(phase))) / 20 * speed;
        return pace == IN_FULL ? shown : script.toFull(shown);
    }

    /** How far into the phase a second of the script is. */
    public int ticksAt(FlightPhase phase, double second) {
        int a = 0, b = of(phase);
        while (a < b) {
            int m = (a + b) / 2;
            if (second(phase, m) < second) {
                a = m + 1;
            } else {
                b = m;
            }
        }
        return a;
    }

    /** Between the two burns there is time to lose, and one may want to lose it faster. */
    public boolean mayHurry(double second) {
        return script.out ? second > 58 && second < 82 : second > 41 && second < 60;
    }

    /** Radians that the ship goes around in one tick while it waits for the ground. */
    public double circling() {
        return Math.toRadians(script.out ? 11.5 : 9) / 20;
    }

    /** Ticks for one round. Only after a whole one may the landing begin, for then Sun and ground are where they were. */
    public int round() {
        return (int) Math.round(2 * Math.PI / circling());
    }
}
