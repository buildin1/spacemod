package dev.stellarindustries.core.flight;

import dev.stellarindustries.core.math.Ease;

/**
 * A flight from one place to another, as the phases and ticks of the {@link FlightClock} see it. The server and every client compute
 * everything from the same few numbers, so nothing but a phase and a count has to be sent, and a flight can be picked up at any moment.
 */
public final class FlightPath {
    /** Higher than this the ship does not go in the world of a body: from here on there is only the picture of its ground. */
    public static final double TOP = 900;
    /** And no further to the side than this, as far as the world is concerned, so that the chunks around the landing place stay loaded. */
    public static final double BESIDE = 80;

    private final Stop from, to;
    private final FlightTimes times;

    public FlightPath(Stop from, Stop to, int pace) {
        if (from.body() == to.body()) {
            throw new IllegalArgumentException("From " + from + " to " + to);
        }
        this.from = from;
        this.to = to;
        times = FlightTimes.of(from.body() == Body.EARTH, pace);
    }

    public Stop from() {
        return from;
    }

    public Stop to() {
        return to;
    }

    public Body origin() {
        return from.body();
    }

    public Body destination() {
        return to.body();
    }

    public FlightTimes times() {
        return times;
    }

    public FlightScript script() {
        return times.script();
    }

    public double second(FlightPhase phase, double ticks) {
        return times.second(phase, ticks);
    }

    /** Blocks above the place it starts from or lands on, as far as the world it is in is concerned. */
    public double climb(FlightPhase phase, double ticks) {
        return phase.where() == FlightPhase.Where.SPACE ? 0 : Math.min(TOP, script().height(second(phase, ticks)));
    }

    /** Blocks to the east of that place, in the same sense. */
    public double beside(FlightPhase phase, double ticks) {
        return phase.where() == FlightPhase.Where.SPACE ? 0 : Math.clamp(script().along(second(phase, ticks)), -BESIDE, BESIDE);
    }

    /** Kilometres still to fly, for the display. */
    public double remaining(FlightPhase phase, double ticks) {
        FlightScript.Moment m = script().sample(second(phase, ticks));
        boolean earth = to.body() == Body.EARTH;
        double d = Math.hypot(m.x - (earth ? script().earthX : script().moonX), m.y - (earth ? script().earthY : script().moonY));
        return Math.max(0, d - to.body().radius());
    }

    /** 0..1 over the whole flight. */
    public double progress(FlightPhase phase, double ticks) {
        if (phase == FlightPhase.BOARDING) {
            return 0;
        }
        return Ease.clamp01((times.starts()[phase.ordinal() - 1] + Math.min(ticks, times.of(phase))) / times.all());
    }

    /** The same for a second of the script. */
    public double progress(double second) {
        double shown = times.pace() == FlightTimes.IN_FULL ? second : script().toShown(second);
        return Ease.clamp01(shown * 20 / times.speed() / times.all());
    }
}
