package dev.stellarindustries.core.flight;

/** How many ticks each phase takes. Twenty ticks are one second. */
public record FlightTimes(int ignition, int ascent, int orbit, int cruise, int approach, int landing, int arrival) {
    public static final FlightTimes NORMAL = new FlightTimes(120, 560, 200, 1200, 320, 560, 60);
    /** From the second time on. */
    public static final FlightTimes SEEN = new FlightTimes(80, 420, 100, 560, 220, 420, 40);
    /** For tests. */
    public static final FlightTimes SHORT = new FlightTimes(40, 240, 60, 240, 120, 240, 20);

    /** 0 the first time, 1 when everybody on board has made the trip before, 2 for tests. */
    public static FlightTimes pace(int pace) {
        return pace == 0 ? NORMAL : pace == 1 ? SEEN : SHORT;
    }

    /** Casting off and docking take less time than a climb and a landing, and there is not much to see between two places above one body. */
    public FlightTimes on(Stop from, Stop to) {
        boolean stays = from.body() == to.body();
        if (!stays && !from.station() && !to.station()) {
            return this;
        }
        return new FlightTimes(from.station() ? ignition / 2 : ignition, from.station() ? ascent * 3 / 8 : ascent, from.station() ? orbit / 2 : orbit, stays ? Math.max(60, cruise / 6) : cruise,
                to.station() ? approach / 2 : approach, to.station() ? landing * 4 / 5 : landing, arrival);
    }

    public int of(FlightPhase phase) {
        return switch (phase) {
            case BOARDING -> Integer.MAX_VALUE; // until somebody launches
            case IGNITION -> ignition;
            case ASCENT -> ascent;
            case ORBIT -> orbit;
            case CRUISE -> cruise;
            case APPROACH -> approach;
            case LANDING -> landing;
            case ARRIVAL -> arrival;
        };
    }
}
