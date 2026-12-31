package dev.stellarindustries.core.flight;

import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.core.math.Vec;

/**
 * Where the ship is and what the sky looks like at every moment of a flight.
 * The server and every client compute this from the same three things (route, phase, ticks into the phase), so nothing but a
 * phase and a number has to be sent, and a flight can be picked up again at any moment.
 *
 * <p>Up is always +y for the ship. In the middle of the cruise it is the sky that turns around it, so that the destination,
 * which was overhead, ends up under the engines.
 */
public final class FlightPath {
    /** How many blocks the ship climbs or sinks in the real world. */
    public static final double CLIMB = 900;
    /** Kilometres above the ground when the ship has climbed that far. From there to orbit nothing of the ground is drawn block by block. */
    private static final double KM_AT_TOP = 60;

    private final Body origin;
    private final Body destination;
    private final FlightTimes times;

    public FlightPath(Body origin, Body destination, FlightTimes times) {
        this.origin = origin;
        this.destination = destination;
        this.times = times;
    }

    public Body origin() {
        return origin;
    }

    public Body destination() {
        return destination;
    }

    public FlightTimes times() {
        return times;
    }

    /** Blocks above the pad (or above the landing place) in the world the ship is in. */
    public double climb(FlightPhase phase, double ticks) {
        double t = Ease.ramp(0, times.of(phase), ticks);
        return switch (phase) {
            case ASCENT -> CLIMB * rise(t);
            case ORBIT, CRUISE -> 0;
            case APPROACH -> CLIMB;
            case LANDING -> CLIMB * sink(t);
            default -> 0;
        };
    }

    /** Slow off the pad, then faster and faster. */
    private static double rise(double t) {
        return 0.12 * t * t + 0.88 * t * t * t;
    }

    /** Fast at first; the last fifth of the time goes into the last few blocks. */
    private static double sink(double t) {
        double soft = 0.16; // the descent begins gently, because the ship may have been circling for a while
        double way = (t < soft ? t * t / (2 * soft) : t - soft / 2) / (1 - soft / 2);
        double u = 1 - way;
        return 0.94 * u * u * u + 0.06 * u * u;
    }

    /** What the sky shows. Distances are real ones in kilometres; only time runs faster than in reality. */
    public Sky sky(FlightPhase phase, double ticks) {
        double t = Ease.ramp(0, times.of(phase), ticks);
        double fromOrigin; // kilometres above the ground of the origin, or -1 when the destination is the nearer one
        double fromDestination = -1;
        double way = 0; // 0 at the origin, 1 at the destination, for turning the sky
        switch (phase) {
            case BOARDING, IGNITION -> fromOrigin = 0;
            case ASCENT -> fromOrigin = kilometres(climb(phase, ticks));
            case ORBIT -> { // carries the speed of the climb over and lets it run out
                double way2 = origin.orbit() - KM_AT_TOP;
                double speed = Math.min(climbRateAtTop() * times.orbit(), 2.9 * way2);
                fromOrigin = KM_AT_TOP + speed * t * (1 - t) * (1 - t) + way2 * Ease.smooth(t);
            }
            case CRUISE -> {
                double cruise = Ease.smooth(t);
                double far = Body.EARTH_MOON / 2, a = Math.log(far / origin.orbit()), b = Math.log(far / destination.orbit());
                double middle = a / (a + b);
                if (cruise < middle) {
                    fromOrigin = Ease.geometric(origin.orbit(), far, cruise / middle);
                } else {
                    fromOrigin = -1;
                    fromDestination = Ease.geometric(destination.orbit(), far, (1 - cruise) / (1 - middle));
                }
                way = t;
            }
            case APPROACH -> {
                fromOrigin = -1;
                fromDestination = Ease.geometric(destination.orbit(), KM_AT_TOP, Ease.smooth(t));
                way = 1;
            }
            case LANDING -> {
                fromOrigin = -1;
                fromDestination = kilometres(climb(phase, ticks));
                way = 1;
            }
            default -> {
                fromOrigin = -1;
                fromDestination = 0;
                way = 1;
            }
        }
        double between = Body.EARTH_MOON - origin.radius() - destination.radius();
        if (fromDestination < 0) {
            fromDestination = between - fromOrigin;
        } else {
            fromOrigin = between - fromDestination;
        }
        // The flip takes most of the cruise, so that both bodies slowly pass the windows. Before it the destination is overhead, after it the origin is.
        double flip = Ease.smoother(Ease.ramp(0.16, 0.84, way));
        Vec originDir = Vec.DOWN.rotate(FLIP_AXIS, Math.PI * flip);
        Vec destinationDir = Vec.UP.rotate(FLIP_AXIS, Math.PI * flip);
        // On the ground the other body stands somewhere in the sky, not exactly overhead.
        double settledAtStart = 1 - Ease.smoother(Ease.ramp(0, 0.3, way));
        double settledAtEnd = Ease.smoother(Ease.ramp(0.74, 1, way));
        destinationDir = Vec.slerp(destinationDir, origin.otherInSky(), settledAtStart);
        originDir = Vec.slerp(originDir, destination.otherInSky(), settledAtEnd);
        return new Sky(originDir, fromOrigin, destinationDir, fromDestination, flip, way);
    }

    private static final Vec FLIP_AXIS = new Vec(0.96, 0, 0.28).normalize();

    public static Vec flipAxis() {
        return FLIP_AXIS;
    }

    /** Kilometres per tick when the climb ends. */
    private double climbRateAtTop() {
        double blocksPerTick = CLIMB * (0.24 + 2.64) / times.ascent();
        return blocksPerTick * (1 / 1000.0 + (KM_AT_TOP - CLIMB / 1000) * 4 / CLIMB);
    }

    /** Near the ground one block is one metre; higher up the ship gains more and more height for every block. */
    public static double kilometres(double blocks) {
        double metres = Math.max(blocks, 0);
        double u = metres / CLIMB;
        return metres / 1000 + (KM_AT_TOP - CLIMB / 1000) * u * u * u * u;
    }

    /** Kilometres still to fly, for the display. */
    public double remaining(FlightPhase phase, double ticks) {
        return sky(phase, ticks).toDestination();
    }

    /** 0..1 over the whole flight, for the route map. */
    public double progress(FlightPhase phase, double ticks) {
        double done = 0, all = 0;
        for (FlightPhase p : FlightPhase.values()) {
            if (p == FlightPhase.BOARDING || p == FlightPhase.ARRIVAL) {
                continue;
            }
            all += times.of(p);
            if (p.ordinal() < phase.ordinal()) {
                done += times.of(p);
            } else if (p == phase) {
                done += Math.min(ticks, times.of(p));
            }
        }
        return done / all;
    }

    /**
     * @param originDir      unit vector from the ship to the centre of the origin, in world axes
     * @param toOrigin       kilometres to its surface
     * @param destinationDir the same for the destination
     * @param flip           0..1, how far the sky has turned over
     * @param way            0..1, how far along the cruise is
     */
    public record Sky(Vec originDir, double toOrigin, Vec destinationDir, double toDestination, double flip, double way) {
    }
}
