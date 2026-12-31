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

    /** Blocks between a ship and the station when the last leg begins, and when it has cast off. */
    public static final double DOCKING = 150;
    /** Kilometres between a station and a ship that sets out for it from below. */
    private static final double BEHIND = 2400;

    private final Stop from, to;
    private final Body origin, destination, other;
    private final FlightTimes times;

    public FlightPath(Stop from, Stop to, FlightTimes pace) {
        this.from = from;
        this.to = to;
        origin = from.body();
        destination = to.body();
        other = origin != destination ? destination : origin == Body.EARTH ? Body.MOON : Body.EARTH;
        times = pace.on(from, to);
    }

    public FlightPath(Body origin, Body destination, FlightTimes times) {
        this(origin == Body.MOON ? Stop.MOON : Stop.EARTH, destination == Body.MOON ? Stop.MOON : Stop.EARTH, times);
    }

    public Stop from() {
        return from;
    }

    public Stop to() {
        return to;
    }

    public Body origin() {
        return origin;
    }

    public Body destination() {
        return destination;
    }

    /** The body that {@link Sky#destinationDir} speaks of: the destination, or the far one when the flight stays with one body. */
    public Body other() {
        return other;
    }

    public boolean stays() {
        return origin == destination;
    }

    /** Whether the ship is next to a station and not over the ground, if it is next to anything. */
    public boolean docking(FlightPhase phase) {
        return phase.where() == FlightPhase.Where.ORIGIN ? from.station() : phase.where() == FlightPhase.Where.DESTINATION && to.station();
    }

    public FlightTimes times() {
        return times;
    }

    /** Blocks above the pad (or above the landing place) in the world the ship is in. */
    public double climb(FlightPhase phase, double ticks) {
        double t = Ease.ramp(0, times.of(phase), ticks);
        return switch (phase) {
            case ASCENT -> from.station() ? DOCKING * t * t : CLIMB * rise(t);
            case ORBIT, CRUISE -> 0;
            case APPROACH -> to.station() ? DOCKING : CLIMB;
            case LANDING -> to.station() ? DOCKING * dock(t) : CLIMB * sink(t);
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

    /** Ever slower, with a stop shortly before the end to line up. */
    private static double dock(double t) {
        double line = 0.022;
        return t < 0.7 ? line + (1 - line) * Math.pow(1 - Ease.smooth(t / 0.7), 1.6) : line * (1 - Ease.smooth((t - 0.76) / 0.24));
    }

    /** What the sky shows. Distances are real ones in kilometres; only time runs faster than in reality. */
    public Sky sky(FlightPhase phase, double ticks) {
        double t = Ease.ramp(0, times.of(phase), ticks);
        if (stays()) {
            double km = switch (phase) {
                case BOARDING, IGNITION -> from.station() ? origin.orbit() : 0;
                case ASCENT -> from.station() ? origin.orbit() : kilometres(climb(phase, ticks));
                case ORBIT -> from.station() ? origin.orbit() : toOrbit(t);
                case CRUISE -> origin.orbit();
                case APPROACH -> to.station() ? origin.orbit() : Ease.geometric(origin.orbit(), KM_AT_TOP, Ease.smooth(t));
                case LANDING -> to.station() ? origin.orbit() : kilometres(climb(phase, ticks));
                case ARRIVAL -> to.station() ? origin.orbit() : 0;
            };
            return new Sky(Vec.DOWN, km, origin.otherInSky(), Body.EARTH_MOON - origin.radius() - other.radius() - km, 0, 0);
        }
        double fromOrigin; // kilometres above the ground of the origin, or -1 when the destination is the nearer one
        double fromDestination = -1;
        double way = 0; // 0 at the origin, 1 at the destination, for turning the sky
        switch (phase) {
            case BOARDING, IGNITION -> fromOrigin = from.station() ? origin.orbit() : 0;
            case ASCENT -> fromOrigin = from.station() ? origin.orbit() : kilometres(climb(phase, ticks));
            case ORBIT -> fromOrigin = from.station() ? origin.orbit() : toOrbit(t);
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
                fromDestination = to.station() ? destination.orbit() : Ease.geometric(destination.orbit(), KM_AT_TOP, Ease.smooth(t));
                way = 1;
            }
            case LANDING -> {
                fromOrigin = -1;
                fromDestination = to.station() ? destination.orbit() : kilometres(climb(phase, ticks));
                way = 1;
            }
            default -> {
                fromOrigin = -1;
                fromDestination = to.station() ? destination.orbit() : 0;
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

    /** Carries the speed of the climb over and lets it run out. */
    private double toOrbit(double t) {
        double way = origin.orbit() - KM_AT_TOP, speed = Math.min(climbRateAtTop() * times.orbit(), 2.9 * way);
        return KM_AT_TOP + speed * t * (1 - t) * (1 - t) + way * Ease.smooth(t);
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
        if (docking(phase) && phase == FlightPhase.LANDING) {
            return climb(phase, ticks) / 1000;
        }
        if (stays()) {
            double left = 1 - Ease.clamp01(progress(phase, ticks) / progress(FlightPhase.LANDING, 0));
            return (to.station() ? DOCKING / 1000 : KM_AT_TOP) + BEHIND * left * left;
        }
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
