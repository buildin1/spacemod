package dev.stellarindustries.core.flight;

/** How many ticks each phase takes. Twenty ticks are one second. */
public record FlightTimes(int ignition, int ascent, int orbit, int cruise, int approach, int landing, int arrival) {
    public static final FlightTimes NORMAL = new FlightTimes(120, 560, 200, 1200, 320, 560, 60);
    /** For tests, and for people who have seen it all before. */
    public static final FlightTimes SHORT = new FlightTimes(40, 240, 60, 240, 120, 240, 20);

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
