package dev.stellarindustries.core.flight;

/**
 * Phase and time of one flight. The server owns one; a client keeps its own and lets the server correct it.
 * The clock stops at the end of a phase whose exit is still closed, for example while the landing place is being made.
 */
public final class FlightClock {
    private FlightPhase phase;
    private int ticks;

    public FlightClock(FlightPhase phase, int ticks) {
        this.phase = phase;
        this.ticks = Math.max(ticks, 0);
    }

    public FlightPhase phase() {
        return phase;
    }

    public int ticks() {
        return ticks;
    }

    public void set(FlightPhase phase, int ticks) {
        this.phase = phase;
        this.ticks = Math.max(ticks, 0);
    }

    /**
     * One tick further.
     *
     * @param mayLeave whether the next phase may begin
     * @return true when a new phase has just begun
     */
    public boolean tick(FlightTimes times, boolean mayLeave) {
        int length = times.of(phase);
        if (ticks < length) {
            ticks++;
        }
        if (ticks < length || !mayLeave || phase == FlightPhase.ARRIVAL) {
            return false;
        }
        phase = phase.next();
        ticks = 0;
        return true;
    }

    /** The end of the flight has been reached. */
    public boolean over(FlightTimes times) {
        return phase == FlightPhase.ARRIVAL && ticks >= times.of(FlightPhase.ARRIVAL);
    }
}
