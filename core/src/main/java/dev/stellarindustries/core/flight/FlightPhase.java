package dev.stellarindustries.core.flight;

/** The eight parts of a flight, in order. A flight only ever moves forward, except that ignition can be aborted. */
public enum FlightPhase {
    BOARDING, IGNITION, ASCENT, ORBIT, CRUISE, APPROACH, LANDING, ARRIVAL;

    private static final FlightPhase[] ALL = values();

    public FlightPhase next() {
        return ALL[Math.min(ordinal() + 1, ALL.length - 1)];
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public static FlightPhase byId(String id) {
        for (FlightPhase p : ALL) {
            if (p.id().equals(id)) {
                return p;
            }
        }
        return BOARDING;
    }

    /** The ship is off the ground and nobody may get out. */
    public boolean flying() {
        return ordinal() >= ASCENT.ordinal() && ordinal() <= LANDING.ordinal();
    }

    /** Which world the ship is in during this phase. */
    public Where where() {
        return switch (this) {
            case BOARDING, IGNITION, ASCENT -> Where.ORIGIN;
            case ORBIT, CRUISE -> Where.SPACE;
            case APPROACH, LANDING, ARRIVAL -> Where.DESTINATION;
        };
    }

    public enum Where { ORIGIN, SPACE, DESTINATION }
}
