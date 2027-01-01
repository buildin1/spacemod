package dev.stellarindustries.core.flight;

import dev.stellarindustries.core.math.Curve;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.core.math.Vec;

import java.util.List;
import java.util.function.DoubleUnaryOperator;

/**
 * The flight between Earth and the Moon, second by second: way, heading, thrust and everything that follows from them. Picture, sound,
 * instruments and the flat map all read this one script, so they cannot disagree.
 *
 * <p>The whole way lies in one plane. Lengths are kilometres with Earth or the Moon where they belong, angles are radians, and heights are
 * metres; close to the ground one metre is one block. The ship always points where it flies, or its engine does: nothing is moved
 * sideways, and the stars never turn.
 */
public final class FlightScript {
    public static final double EARTH_RADIUS = 6371, MOON_RADIUS = 1737.4;
    /** Where on each body the landing place lies, as an angle in the plane of the flight. */
    public static final double EARTH_SITE = Math.toRadians(155), MOON_SITE = Math.toRadians(139);
    private static final int HZ = 60;

    /** A part of the flight with a name of its own. {@code shown} is how long it takes once one has seen it all before. */
    public record Scene(String id, double start, double end, double shown) {
    }

    private static final List<Scene> SCENES_OUT = List.of(new Scene("ignition", 0, 6, 4), new Scene("lift_off", 6, 10, 3), new Scene("gravity_turn", 10, 26, 8),
            new Scene("out_of_the_air", 26, 34, 5), new Scene("around_earth", 34, 48, 5), new Scene("to_the_moon", 48, 56, 5), new Scene("looking_back", 56, 68, 5),
            new Scene("moon_ahead", 68, 86, 10), new Scene("flip", 86, 92, 4), new Scene("braking", 92, 104, 7), new Scene("around_moon", 104, 120, 10),
            new Scene("descent", 120, 138, 11), new Scene("touch_down", 138, 148, 7), new Scene("settling", 148, 152, 2));
    private static final List<Scene> SCENES_BACK = List.of(new Scene("ignition", 0, 4, 3), new Scene("leaving_moon", 4, 22, 10), new Scene("around_moon", 22, 32, 6),
            new Scene("to_earth", 32, 38, 4), new Scene("looking_back", 38, 48, 5), new Scene("earth_ahead", 48, 64, 9), new Scene("flip", 64, 70, 4),
            new Scene("braking", 70, 76, 4), new Scene("into_the_air", 76, 96, 13), new Scene("through_clouds", 96, 104, 5), new Scene("landing_burn", 104, 122, 12),
            new Scene("settling", 122, 126, 3));

    public static final FlightScript OUT = new FlightScript(true), BACK = new FlightScript(false);

    public final boolean out;
    /** Seconds of the whole flight, in full and once it is known. */
    public final double length, shortLength;
    /** +1 when the ship goes around the bodies with growing angles, -1 the other way. */
    public final int sense;
    /** When the ship begins to turn around. That takes six seconds. */
    public final double flipAt;
    /** Centres of the two bodies. */
    public final double earthX, earthY, moonX, moonY;
    /** The angle of the landing place seen from the centre of each body, and how far each body is turned from its map. */
    public final double earthSite, moonSite, earthSpin, moonSpin;

    private final double[] x, y, heading, height, angle;
    private final boolean[] nearFirst;
    private final DoubleUnaryOperator thrust, roll, toFull, toShown;

    /** One moment of the flight. */
    public static final class Moment {
        public double t, x, y, heading, height, angle, thrust, flip, nose, roll, legs, squat, along, fire, glow, gantry;
        /** +1 while the jets start the turn, -1 while they stop it. */
        public int jets;
        public boolean nearEarth;
        public double radius, bodyX, bodyY;

        public Body body() {
            return nearEarth ? Body.EARTH : Body.MOON;
        }

        /** The same moment further around the body, for a ship that waits in orbit until its landing place is ready. */
        void around(double turn) {
            double c = Math.cos(turn), q = Math.sin(turn), dx = x - bodyX, dy = y - bodyY;
            x = bodyX + dx * c - dy * q;
            y = bodyY + dx * q + dy * c;
            heading += turn;
            nose += turn;
            angle += turn;
            along += turn * radius * 1000;
        }
    }

    // ---- how it is made ---------------------------------------------------------------------------------------

    private interface Rate {
        double at(double t, double height, double climb);
    }

    private record Around(double[] height, double[] rate, double[] angle, int n) {
    }

    /** A way around a body: heights over time, and how fast it goes around, given directly or by the slope of the climb. */
    private static Around around(double from, double to, DoubleUnaryOperator height, Rate rate) {
        int n = (int) Math.round((to - from) * HZ);
        double[] h = new double[n + 1], w = new double[n + 1], a = new double[n + 1];
        for (int i = 0; i <= n; i++) {
            h[i] = height.applyAsDouble(from + (double) i / HZ);
        }
        h = Curve.soften(h, 18);
        for (int i = 0; i <= n; i++) {
            double climb = (h[Math.min(n, i + 1)] - h[Math.max(0, i - 1)]) * HZ / (i > 0 && i < n ? 2 : 1);
            w[i] = rate.at(from + (double) i / HZ, h[i], climb);
        }
        w = Curve.soften(w, 24);
        for (int i = 1; i <= n; i++) {
            a[i] = a[i - 1] + (w[i] + w[i - 1]) / 2 / HZ;
        }
        return new Around(h, w, a, n);
    }

    private static double[] k(double a, double b) {
        return new double[]{a, b};
    }

    private static double smooth(double a, double b, double x) {
        return Ease.smooth(Ease.ramp(a, b, x));
    }

    private FlightScript(boolean out) {
        this.out = out;
        length = out ? 152 : 126;
        sense = out ? 1 : -1;
        flipAt = out ? 86 : 64;
        int n = (int) (length * HZ), s = sense;
        x = new double[n + 1];
        y = new double[n + 1];
        height = new double[n + 1];
        angle = new double[n + 1];
        double[] f = new double[n + 1];
        nearFirst = new boolean[n + 1];
        double firstRadius = out ? EARTH_RADIUS : MOON_RADIUS, lastRadius = out ? MOON_RADIUS : EARTH_RADIUS;
        double firstSite = out ? EARTH_SITE : MOON_SITE, lastSite = out ? MOON_SITE : EARTH_SITE;
        double t1 = out ? 48 : 32, t2 = out ? 58 : 40, t3 = out ? 91 : 71, t4 = out ? 104 : 82, ahead = out ? 0 : Math.PI;
        double arriving = out ? 1050 : 1700;
        DoubleUnaryOperator h1, h2, faster;
        Rate w1, w2;
        double[][] middle;
        double far = Body.EARTH_MOON;
        if (out) {
            h1 = Curve.restingGeometric(10, k(6, 0), k(8, 4), k(10, 20), k(14, 100), k(18, 235), k(22, 440), k(24, 850), k(26, 1900), k(30, 15000), k(34, 62000), k(41, 230000), k(48, 409000));
            DoubleUnaryOperator slope = Curve.resting(k(10, 90), k(14, 81), k(18, 69), k(22, 55), k(26, 35), k(30, 18), k(34, 7));
            DoubleUnaryOperator turn = Curve.resting(k(32.5, 1), k(37, 7), k(46, 7), k(48, 6.2));
            w1 = (t, h, climb) -> t <= 10 ? 0 : rising(t, h, climb, slope, turn, smooth(31.5, 35, t), firstRadius);
            faster = Curve.through(0, Double.NaN, k(48, 0), k(52, .55), k(58, 2.55));
            h2 = Curve.restingGeometric(10, k(104, 232000), k(112, 190000), k(120, 100000), k(126, 21000), k(132, 1900), k(138, 60), k(143, 3), k(144, 3), k(148, 0));
            DoubleUnaryOperator turn2 = Curve.resting(k(104, 11.5), k(113, 11.5), k(120, 5.6), k(124, 2.6));
            DoubleUnaryOperator slope2 = Curve.resting(k(119, 4), k(123, 11), k(127, 25), k(131, 46), k(135, 70), k(138, 89.9));
            w2 = (t, h, climb) -> t >= 138 ? 0 : sinking(t, h, climb, slope2, turn2, smooth(119.5, 123.5, t), lastRadius);
            middle = new double[][]{{68, 182500, 0}, {78, 62000, 1}, {86, 18100, 1}};
        } else {
            h1 = Curve.restingGeometric(10, k(4, 0), k(6, 9), k(9, 50), k(12, 330), k(15, 4200), k(18, 42000), k(22, 150000), k(32, 215000));
            DoubleUnaryOperator slope = Curve.resting(k(8, 90), k(10, 78), k(12, 60), k(14, 41), k(16, 23), k(18, 10));
            DoubleUnaryOperator turn = Curve.resting(k(14.5, 2), k(18, 8), k(22, 14), k(32, 14));
            w1 = (t, h, climb) -> t <= 8 ? 0 : rising(t, h, climb, slope, turn, smooth(14.8, 18.6, t), firstRadius);
            faster = Curve.through(0, Double.NaN, k(32, 0), k(35, .6), k(40, 2.2));
            h2 = Curve.restingGeometric(6, k(82, 340000), k(86, 150000), k(90, 70000), k(94, 24000), k(98, 5000), k(101, 1400), k(104, 400), k(111, 130), k(118, 14), k(121, 1.2), k(122, 0));
            DoubleUnaryOperator turn2 = Curve.resting(k(82, 9), k(87, 8.6), k(91.5, 3.6));
            DoubleUnaryOperator slope2 = Curve.resting(k(88, 6), k(92, 14), k(96, 33), k(100, 63), k(104, 89.9));
            w2 = (t, h, climb) -> t >= 104 ? 0 : sinking(t, h, climb, slope2, turn2, smooth(88.5, 92, t), lastRadius);
            middle = new double[][]{{48, 199000, 0}, {57, 88000, 1}, {64, 31500, 1}};
        }

        // First part: around the body it starts from. Then the whole of it is turned so that the burn ends on the line to the other one.
        Around a = around(0, t1, h1, w1), e = around(t4, length, h2, w2);
        int i1 = (int) (t1 * HZ), i2 = (int) (t2 * HZ), i3 = (int) (t3 * HZ), i4 = (int) (t4 * HZ);
        double[][] p1 = new double[2][n + 1], p2 = new double[2][n + 1];
        double rate1 = a.rate[i1], r1 = firstRadius + a.height[i1] / 1000, burn1 = t2 - t1, bend1 = rate1 * burn1 / 3;
        double spin1 = ahead - s * bend1 - (firstSite + s * a.angle[i1] + s * Math.PI / 2);
        for (int i = 0; i <= i1; i++) {
            double at = firstSite + s * a.angle[i] + spin1, r = firstRadius + a.height[i] / 1000;
            p1[0][i] = r * Math.cos(at);
            p1[1][i] = r * Math.sin(at);
            height[i] = a.height[i];
            angle[i] = at;
        }
        double v1 = rate1 * r1;
        DoubleUnaryOperator head1 = t -> {
            double q = Ease.clamp01((t - t1) / burn1);
            return ahead - s * bend1 + s * rate1 * burn1 * (1 - Math.pow(1 - q, 3)) / 3;
        };
        for (int i = i1 + 1; i <= i2; i++) {
            double t = (i - .5) / HZ, v = v1 * Math.exp(faster.applyAsDouble(t)), at = head1.applyAsDouble(t);
            p1[0][i] = p1[0][i - 1] + Math.cos(at) * v / HZ;
            p1[1][i] = p1[1][i - 1] + Math.sin(at) * v / HZ;
        }
        double away = Math.hypot(p1[0][i2], p1[1][i2]), leaving = v1 * Math.exp(faster.applyAsDouble(t2));

        // Last part: backwards from the landing place, around the other body and out again along the line.
        double rate4 = e.rate[0], r4 = lastRadius + e.height[0] / 1000, burn4 = t4 - t3, bend4 = rate4 * burn4 / 3, last = e.angle[e.n];
        double spin2 = ahead + s * bend4 - (lastSite - s * last + s * Math.PI / 2);
        for (int j = 0; j <= e.n; j++) {
            int i = i4 + j;
            double at = lastSite - s * (last - e.angle[j]) + spin2, r = lastRadius + e.height[j] / 1000;
            p2[0][i] = r * Math.cos(at);
            p2[1][i] = r * Math.sin(at);
            height[i] = e.height[j];
            angle[i] = at;
        }
        double v4 = rate4 * r4;
        DoubleUnaryOperator speed4 = t -> {
            double q = Ease.smooth((t - t3) / burn4);
            return Math.exp(Math.log(arriving) * (1 - q) + Math.log(v4) * q);
        };
        DoubleUnaryOperator head4 = t -> ahead + s * bend4 * Math.pow(Ease.clamp01((t - t3) / burn4), 3);
        for (int i = i4 - 1; i >= i3; i--) {
            double t = (i + .5) / HZ, at = head4.applyAsDouble(t), v = speed4.applyAsDouble(t);
            p2[0][i] = p2[0][i + 1] - Math.cos(at) * v / HZ;
            p2[1][i] = p2[1][i + 1] - Math.sin(at) * v / HZ;
        }
        double before = Math.hypot(p2[0][i3], p2[1][i3]);

        // Between them a straight line, slow near the bodies and fast in the middle, so that both change their size evenly.
        double line = far - away - before, whole = line + before;
        DoubleUnaryOperator share = q -> Math.log((q + away) / (whole - q));
        double[][] keys = new double[middle.length + 2][];
        keys[0] = k(t2, share.applyAsDouble(0));
        for (int i = 0; i < middle.length; i++) {
            keys[i + 1] = k(middle[i][0], share.applyAsDouble(middle[i][2] == 0 ? middle[i][1] - away : whole - middle[i][1]));
        }
        keys[keys.length - 1] = k(t3, share.applyAsDouble(line));
        DoubleUnaryOperator shares = Curve.through(leaving * (1 / away + 1 / whole), speed4.applyAsDouble(t3) * (1 / (line + away) + 1 / before), keys);
        double dir = Math.cos(ahead);
        for (int i = i2 + 1; i < i3; i++) {
            double u = Math.exp(shares.applyAsDouble((double) i / HZ));
            p1[0][i] = p1[0][i2] + dir * (u * whole - away) / (1 + u);
            p1[1][i] = p1[1][i2];
        }
        double ox = p1[0][i2] + dir * line - p2[0][i3], oy = p1[1][i2] - p2[1][i3], shiftX = out ? 0 : -ox, shiftY = out ? 0 : -oy;
        for (int i = 0; i <= n; i++) {
            x[i] = (i < i3 ? p1[0][i] : p2[0][i] + ox) + shiftX;
            y[i] = (i < i3 ? p1[1][i] : p2[1][i] + oy) + shiftY;
            nearFirst[i] = i < i3 - (i3 - i2) / 2.0;
        }
        earthX = out ? 0 : ox + shiftX;
        earthY = out ? 0 : oy + shiftY;
        moonX = out ? ox : shiftX;
        moonY = out ? oy : shiftY;
        earthSpin = out ? spin1 : spin2;
        moonSpin = out ? spin2 : spin1;
        earthSite = EARTH_SITE + earthSpin;
        moonSite = MOON_SITE + moonSpin;
        for (int i = i1 + 1; i < i4; i++) {
            boolean earth = nearFirst[i] == out;
            double dx = x[i] - (earth ? earthX : moonX), dy = y[i] - (earth ? earthY : moonY);
            height[i] = (Math.hypot(dx, dy) - (earth ? EARTH_RADIUS : MOON_RADIUS)) * 1000;
            angle[i] = Math.atan2(dy, dx);
        }
        // The heading, near the ground from height and way over ground, because there the differences of large numbers would be too coarse.
        for (int i = 0; i <= n; i++) {
            double t = (double) i / HZ;
            if (i < i1 - 2) {
                double climb = (a.height[i + 1] - a.height[Math.max(0, i - 1)]) * HZ / (i > 0 ? 2 : 1), over = a.rate[i] * (firstRadius * 1000 + a.height[i]);
                f[i] = angle[i] + (climb + over < .02 ? 0 : s * Math.atan2(over, Math.max(climb, 0) + 1e-6));
            } else if (i < i3) {
                f[i] = t < t2 ? head1.applyAsDouble(t) : ahead;
            } else if (i < i4) {
                f[i] = head4.applyAsDouble(t);
            } else {
                int j = i - i4;
                double climb = (e.height[Math.min(e.n, j + 1)] - e.height[Math.max(0, j - 1)]) * HZ / 2, over = e.rate[j] * (lastRadius * 1000 + e.height[j]);
                f[i] = angle[i] + (Math.abs(climb) + over < .02 || e.rate[j] < 1e-12 ? s * Math.PI : s * Math.atan2(over, climb));
            }
        }
        unwind(f);
        unwind(angle);
        heading = Curve.soften(f, 12);

        thrust = Curve.steps(out
                ? new double[][]{{1.9, 0}, {2.3, .35}, {6, 1}, {15.5, 1}, {16.5, .8}, {19.5, .8}, {20.5, 1}, {33, 1}, {34.3, 0}, {47.9, 0}, {48.8, .7}, {55.2, .7}, {56.4, 0}, {91.9, 0}, {92.8, .75}, {102, .75},
                {104.3, 0}, {110, 0}, {110.15, .35}, {110.9, .35}, {111.05, 0}, {116.5, 0}, {116.65, .35}, {117.5, .35}, {117.65, 0}, {119.3, 0}, {120.3, .8}, {130, .7}, {138, .4}, {143, .3}, {147.6, .25}, {148.02, 0}}
                : new double[][]{{.9, 0}, {1.3, .3}, {2, .7}, {20, .7}, {22.2, 0}, {31.8, 0}, {32.6, .7}, {37.4, .7}, {38.6, 0}, {69.9, 0}, {70.7, .6}, {75, .6}, {76.3, 0}, {103.9, 0}, {104.6, .9}, {112, .75},
                {118, .42}, {121.5, .3}, {122.02, 0}});
        roll = out ? Curve.resting(k(9, 0), k(22, 35), k(60, 35), k(66, 35), k(86, 215), k(104, 215), k(132, 180), k(138, 180))
                : Curve.resting(k(5, 0), k(18, 35), k(46, 35), k(64, 215), k(90, 215), k(104, 180)); // the hatch ends up where it was at the start
        List<Scene> scenes = scenes();
        double[][] full = new double[scenes.size() + 1][], known = new double[scenes.size() + 1][];
        double sum = 0;
        full[0] = k(0, 0);
        known[0] = k(0, 0);
        for (int i = 0; i < scenes.size(); i++) {
            sum += scenes.get(i).shown;
            full[i + 1] = k(sum, scenes.get(i).end);
            known[i + 1] = k(scenes.get(i).end, sum);
        }
        shortLength = sum;
        toFull = Curve.through(Double.NaN, Double.NaN, full);
        toShown = Curve.through(Double.NaN, Double.NaN, known);
    }

    private static double rising(double t, double h, double climb, DoubleUnaryOperator slope, DoubleUnaryOperator turn, double q, double radius) {
        double over = Math.max(climb, 0) / Math.tan(Math.toRadians(Math.max(slope.applyAsDouble(t), 1))) / (radius * 1000 + h);
        return over * (1 - q) + Math.toRadians(turn.applyAsDouble(t)) * q;
    }

    private static double sinking(double t, double h, double climb, DoubleUnaryOperator slope, DoubleUnaryOperator turn, double q, double radius) {
        double over = Math.max(-climb, 0) / Math.tan(Math.toRadians(slope.applyAsDouble(t))) / (radius * 1000 + h);
        return Math.toRadians(turn.applyAsDouble(t)) * (1 - q) + q * over;
    }

    private static void unwind(double[] a) {
        for (int i = 1; i < a.length; i++) {
            a[i] -= 2 * Math.PI * Math.round((a[i] - a[i - 1]) / (2 * Math.PI));
        }
    }

    // ---- what others ask --------------------------------------------------------------------------------------

    public List<Scene> scenes() {
        return out ? SCENES_OUT : SCENES_BACK;
    }

    public Scene scene(double t) {
        List<Scene> all = scenes();
        for (Scene s : all) {
            if (t < s.end) {
                return s;
            }
        }
        return all.getLast();
    }

    /** From seconds of the short version to seconds of the full one. No scene begins or ends with a jerk. */
    public double toFull(double shown) {
        return Math.clamp(toFull.applyAsDouble(shown), 0, length);
    }

    /** About the other way round; exact at the borders of the scenes. */
    public double toShown(double full) {
        return Math.clamp(toShown.applyAsDouble(full), 0, shortLength);
    }

    private static double at(double[] a, double t) {
        double q = Math.clamp(t * HZ, 0, a.length - 1);
        int i = Math.min(a.length - 2, (int) q);
        double k = q - i;
        return a[i] * (1 - k) + a[i + 1] * k;
    }

    public double height(double t) {
        return at(height, t);
    }

    public double x(double t) {
        return at(x, t);
    }

    public double y(double t) {
        return at(y, t);
    }

    public double thrust(double t) {
        return thrust.applyAsDouble(t);
    }

    /** Metres along the ground from the landing place, positive towards growing angles. */
    public double along(double t) {
        boolean first = nearFirst[(int) Math.round(Math.clamp(t * HZ, 0, x.length - 1))], earth = first == out;
        double a = at(angle, t), site = earth ? earthSite : moonSite;
        return (a - site - 2 * Math.PI * Math.round((a - site) / (2 * Math.PI))) * (earth ? EARTH_RADIUS : MOON_RADIUS) * 1000;
    }

    public Moment sample(double t) {
        Moment o = new Moment();
        o.t = t;
        o.x = at(x, t);
        o.y = at(y, t);
        o.heading = at(heading, t);
        o.height = at(height, t);
        o.angle = at(angle, t);
        o.nearEarth = nearFirst[(int) Math.round(Math.clamp(t * HZ, 0, x.length - 1))] == out;
        o.radius = o.nearEarth ? EARTH_RADIUS : MOON_RADIUS;
        o.bodyX = o.nearEarth ? earthX : moonX;
        o.bodyY = o.nearEarth ? earthY : moonY;
        o.thrust = thrust.applyAsDouble(t);
        o.flip = flip((t - flipAt) / 6);
        o.nose = o.heading + sense * Math.PI * o.flip;
        o.roll = Math.toRadians(roll.applyAsDouble(t));
        o.legs = out ? t < 132 ? 1 - smooth(11, 13.5, t) : 1 : t < 90 ? 1 - smooth(6, 8.5, t) : smooth(106, 109, t);
        if (out && t >= 100) {
            o.legs = smooth(132, 134.4, t);
        }
        o.jets = t > flipAt && t < flipAt + 1.5 ? 1 : t > flipAt + 4.5 && t < flipAt + 6 ? -1 : 0;
        o.squat = out ? t < 20 ? smooth(1.9, 2.5, t) * (1 - smooth(4.6, 6.2, t)) * .9 : bounce(t, 148) : t < 20 ? smooth(.9, 1.3, t) * (1 - smooth(2.9, 4.1, t)) * .7 : bounce(t, 122);
        o.along = along(t);
        o.fire = out ? 0 : smooth(82, 86.5, t) * (1 - smooth(93, 97.5, t));
        o.glow = out ? 0 : smooth(84, 91, t) * (1 - smooth(98, 125, t));
        o.gantry = out ? smooth(.4, 1.9, t) : t < 60 ? 1 : 1 - smooth(122.6, 125, t);
        return o;
    }

    /** @param turn radians the ship has gone around while it waited */
    public Moment sample(double t, double turn) {
        Moment m = sample(t);
        if (turn != 0) {
            m.around(sense * turn);
        }
        return m;
    }

    /** From seconds of the whole flight: how the other body looks when it is not as small as in truth. */
    public double earthLarger(double t) {
        double q = out ? smooth(104.5, 112, t) : 1 - smooth(24.5, 31, t); // changed only while the Moon hides it
        return 1 + (Body.EARTH_OVER_MOON - 1) * q;
    }

    /** The second in which the feet meet the ground. */
    public double touch() {
        return out ? 148 : 122;
    }

    /** One leg, 0 folded, 1 out. Before a landing they snap open one after the other, a little too far at first. */
    public double leg(int which, double t) {
        double opening = out ? 132 : 106;
        return t > opening - 1 ? Ease.back(Ease.ramp(0, .5, t - opening - .55 * which)) : sample(t).legs;
    }

    private static double bounce(double t, double since) {
        return t < since ? 0 : 1.1 * Math.exp(-(t - since) * 2.3) * Math.abs(Math.cos((t - since) * 5.2)) * smooth(0, .12, t - since + .02);
    }

    /** 1.5 seconds to start, 3 at an even pace, 1.5 to stop. */
    private static double flip(double q) {
        double a = .25, v = 1 / (1 - a);
        return q <= 0 ? 0 : q >= 1 ? 1 : q < a ? v * q * q / (2 * a) : q > 1 - a ? 1 - v * (1 - q) * (1 - q) / (2 * a) : v * (q - a / 2);
    }

    static Vec dir(double angle) {
        return new Vec(Math.cos(angle), Math.sin(angle), 0);
    }
}
