package dev.stellarindustries.core.flight;

import dev.stellarindustries.core.math.Curve;
import dev.stellarindustries.core.math.Ease;

import java.util.function.DoubleUnaryOperator;

/**
 * Falling from a station down to the body it goes around. The sky follows the way a ship would come down, only quicker; the last
 * {@link #TOP} blocks are fallen for real. All times are ticks, all speeds blocks in a tick.
 */
public final class Plunge {
    /** What becomes of somebody, and that is decided when the air begins to glow. */
    public enum Ending {
        /** With a re-entry pack: behind a shield through the fire, then under a parachute. */
        CHUTE,
        /** In a suit that fire does not get through, but with nothing to stop the fall. */
        METEOR,
        /** With neither. */
        ASH,
        /** On a body without air the jets of the suit are enough. */
        JETS,
        /** And without a suit nothing is. */
        STONE;

        public static Ending of(boolean air, boolean pack, boolean heatproof, boolean suit, boolean spared) {
            return air ? pack || spared ? CHUTE : heatproof ? METEOR : ASH : suit || spared ? JETS : STONE;
        }

        public boolean lives() {
            return this == CHUTE || this == JETS;
        }
    }

    public enum Stage {
        /** Away from the station and, if there is air, through the fire. In the world of space. */
        SPACE,
        /** In the world below, faster than anybody should be. */
        DROP,
        /** The parachute opens. */
        OPEN,
        /** The jets of the suit burn against the fall. */
        BRAKE
    }

    /** Below this height beside a station the body pulls, and a little lower nobody gets back by themselves. A deck lies at 64. */
    public static final double PULL = 54, GONE = 44;
    /** When the ending is decided, and when nothing but ashes is left. */
    public static final int DECIDED = 240, ASHES = 410;
    /** How high above the ground the world below begins. */
    public static final double TOP = 900;
    /** Where the shield is thrown off, where the parachute opens, and where on the Moon the jets begin. */
    public static final double SHED = 335, OPENS = 240, BRAKES = 200;
    private static final double GRAVITY = 0.0245, FAST = 2.6, FASTER = 3.1, SINK = 0.42;
    /** Seconds of the script against ticks. */
    private static final DoubleUnaryOperator EARTH = Curve.through(0.02, 0.07, k(0, 44), k(60, 55), k(150, 66), k(240, 81), k(330, 87), k(440, 95), k(520, 102.05)),
            MOON = Curve.through(0.02, 0.07, k(0, 70), k(60, 81), k(150, 92.5), k(240, 108), k(330, 123), k(440, 133.35));

    private Plunge() {
    }

    private static double[] k(double tick, double second) {
        return new double[]{tick, second};
    }

    /** Ticks until the world below is reached. */
    public static int arrives(Body body) {
        return body == Body.EARTH ? 520 : 440;
    }

    /** The sky at this moment of the first part. Up in the world is always up from the ground below. */
    public static FlightScript.Moment sky(Body body, double tick) {
        return calm(FlightScript.down(body).sample(second(body, tick)));
    }

    public static double second(Body body, double tick) {
        return (body == Body.EARTH ? EARTH : MOON).applyAsDouble(Math.clamp(tick, 0, arrives(body)));
    }

    /** The same for somebody who is this many blocks above the ground. */
    public static FlightScript.Moment above(Body body, double height) {
        FlightScript s = FlightScript.down(body);
        double a = second(body, arrives(body)), b = s.length;
        for (int i = 0; i < 26; i++) { // the script only ever goes down here
            double m = (a + b) / 2;
            if (s.height(m) > height) {
                a = m;
            } else {
                b = m;
            }
        }
        FlightScript.Moment m = calm(s.sample(a));
        m.height = m.rise = Math.max(0, height);
        m.along *= Ease.smooth(Ease.ramp(430, TOP - 20, height)); // what is seen through the clouds lies where it really is
        m.over = m.along;
        m.atStation = false;
        return m;
    }

    private static FlightScript.Moment calm(FlightScript.Moment m) {
        m.site = m.angle;
        m.thrust = m.puff = m.roll = 0;
        m.jets = 0;
        return m;
    }

    /** How fast somebody falls away from the station. From some time on nothing is near that would show it. */
    public static double away(double tick) {
        return tick < DECIDED ? 0.035 * tick : 0.035 * DECIDED * (1 - Ease.smooth(Ease.ramp(DECIDED + 20, DECIDED + 90, tick)));
    }

    /** The speed of the next tick of a fall without anything that slows it down. */
    public static double drop(Ending ending, double speed) {
        double end = ending == Ending.METEOR ? FASTER : FAST;
        return speed + (end - speed) * 0.08;
    }

    /** On the jets, this high above the ground. */
    public static double brake(double height) {
        return Math.min(FAST, 0.11 + Math.max(0, height) * 0.0125);
    }

    // ---- the parachute ---------------------------------------------------------------------------------------

    /** Ticks at which the small parachute pulls the bag out, the large one leaves it, is held together by its rope, and is open. */
    public static final int PILOT = 3, OUT = 14, HELD = 24, FREED = 36, FULL = 62;

    /** 0..1 and a little more: how far the large parachute is open. First a long bundle, held by a rope for a moment, and then with a jolt all of it. */
    public static double open(double tick) {
        if (tick < OUT) {
            return 0;
        }
        double held = 0.16 * Ease.smooth(Ease.ramp(OUT, HELD, tick)), q = Ease.ramp(FREED, FULL, tick);
        double full = q <= 0 ? 0 : q * q * (3 - 2 * q), after = tick - FULL;
        double breath = after > -6 ? 0.10 * Math.exp(-Math.max(0, after) / 16) * Math.sin((after + 6) * 0.34) : 0; // too wide, too narrow, and then right
        return held + (1 - held) * full + breath;
    }

    /** Air against the canopy: with its area the drag grows, and that goes with the square of how far it is open. */
    private static double drag(double tick) {
        double whole = GRAVITY / (SINK * SINK), body = GRAVITY / (FAST * FAST), pilot = tick >= PILOT ? body * 0.5 : 0, o = open(tick);
        return body + pilot + whole * o * o;
    }

    /** The speed after this tick under the parachute, as gravity and drag have it. */
    public static double hang(double speed, double tick) {
        double v = speed;
        for (int i = 0; i < 8; i++) { // small steps, for the jolt is a hard one
            double c = drag(tick + i / 8.0);
            v = (v + GRAVITY / 8) / (1 + c * v / 8);
        }
        return v;
    }
}
