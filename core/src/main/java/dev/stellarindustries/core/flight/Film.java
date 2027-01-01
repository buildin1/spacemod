package dev.stellarindustries.core.flight;

import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.core.math.Vec;

import static dev.stellarindustries.core.flight.FlightScript.dir;

/**
 * Where the camera is at every moment. The film is one single shot: each setting flows into the next, nothing is ever cut. All
 * directions are in the plane of the flight, with the ship in the middle; {@link Frame#game} turns them into those of the game.
 */
public final class Film {
    private Film() {
    }

    /** Directions that belong to one moment. The third axis of the plane is the same for all of them. */
    public static final class Frame {
        public static final Vec SIDE = new Vec(0, 0, -1);
        public final FlightScript script;
        public final FlightScript.Moment now;
        /** Where it flies, and "up" at a right angle to that; away from the body, and along its ground in the direction of the flight. */
        public final Vec forward, above, up, onward;
        /** The nose, and two sides of the hull. */
        public final Vec nose, left, right;
        /** Up and towards growing angles at the landing place, and where the ground there is as seen from the middle of the ship. */
        public final Vec siteUp, siteEast, ground;
        /** Blocks from the feet of the ship to its middle. */
        public static final double MIDDLE = 4;

        public Frame(FlightScript script, double t) {
            this(script, script.sample(t));
        }

        public Frame(FlightScript script, FlightScript.Moment m) {
            this.script = script;
            now = m;
            int s = script.sense;
            forward = dir(m.heading);
            above = dir(m.heading - s * Math.PI / 2);
            up = dir(m.angle);
            onward = dir(m.angle + Math.PI / 2).scale(s);
            nose = dir(m.nose);
            left = dir(m.nose - s * Math.PI / 2).rotate(nose, m.roll);
            right = left.cross(nose);
            siteUp = dir(m.site);
            siteEast = dir(m.site + Math.PI / 2);
            ground = siteEast.scale(-m.along).add(siteUp.scale(-m.rise - MIDDLE));
        }

        Vec of(char frame, double[] v) {
            return switch (frame) {
                case 'V' -> mix(forward, above, SIDE, v);
                case 'H' -> mix(onward, up, SIDE, v);
                case 'B' -> mix(nose, dir(now.nose - script.sense * Math.PI / 2), SIDE, v);
                default -> ground.add(mix(siteEast, siteUp, SIDE, v));
            };
        }

        /** From the plane of the flight to the game's axes, in which up is up at the landing place and the flight goes along x. */
        public Vec game(Vec v) {
            return new Vec(v.dot(siteEast), v.dot(siteUp), -v.z());
        }
    }

    private static Vec mix(Vec a, Vec b, Vec c, double[] v) {
        return a.scale(v[0]).add(b.scale(v[1])).add(c.scale(v[2]));
    }

    /** @param at from the middle of the ship */
    public record View(Vec at, Vec look, Vec up, double fov) {
        public Vec side() {
            return look.cross(up).normalize();
        }
    }

    /**
     * A setting. It begins at {@code start}, and for {@code blend} seconds the camera is on its way to it from the one before.
     * Frames: V with the way of the ship, H with the horizon, B with the hull, G stands on the ground.
     */
    private record Shot(double start, double blend, double end, char frame, double[] at0, double[] at1, double[] to0, double[] to1, char up, double fov) {
    }

    private static Shot shot(double start, double blend, double end, char frame, double x0, double y0, double z0, double x1, double y1, double z1, double a0, double b0, double c0, double a1, double b1, double c1, char up, double fov) {
        return new Shot(start, blend, end, frame, new double[]{x0, y0, z0}, new double[]{x1, y1, z1}, new double[]{a0, b0, c0}, new double[]{a1, b1, c1}, up, fov);
    }

    private static final Shot[] OUT = {
            shot(0, 0, 12, 'G', -13, .7, 9, -15.5, .7, 5, 0, 1.8, 0, 0, .8, 0, 'N', 62),
            shot(10.2, 3.6, 25, 'H', -13, 5, 11, -12, 6.5, 10, 2, -1.5, 0, 3, -1, 0, 'N', 62),
            shot(23.5, 4, 34, 'V', -16, 3, 7, -15, 5, 5, 7, 0, 0, 7, -1, 0, 'N', 64),
            shot(32, 4.3, 38, 'B', 2.5, 11, 2, 1.6, 2.2, 0, 4.2, -6, 0, 3.6, -4, 0, 'B', 66),
            shot(36.3, 2.2, 45, 'B', 1.55, .75, 0, 1.6, .15, .1, 3.4, -9, 0, 4.4, -9, 0, 'B', 74),
            shot(44, 2.4, 47, 'B', 1.6, 2.4, .2, 0, 9, 3, 6, -6, 0, 5, -3, 0, 'B', 66),
            shot(45.4, 4, 57, 'V', -13, -3.2, 9, -15, -4, 7, 6, -1.4, 0, 6, -1.8, 0, 'U', 60),
            shot(47.6, 7.4, 68, 'V', 9.5, -3.2, 7.5, 11.5, -2.6, 5.5, -8, -2.2, -1, -10, -1.6, 0, 'U', 56),
            shot(66, 6.5, 86, 'V', -12, -3.4, 6.5, -14, -3, 5, 10, -2, .5, 10, -1.6, 1, 'U', 52),
            shot(83.5, 3, 93, 'V', -13, -3.4, 10, -12.5, -3.4, 10.5, 4, -1.9, 0, 4, -1.9, 0, 'U', 58),
            shot(91.3, 3.2, 104, 'V', -11, -2, 6.5, -10, 3.4, 7, 9, -1.6, 0, 9, -2, 0, 'U', 60),
            shot(102.5, 4, 121, 'V', -15, 3.4, 8, -15, 2.6, 9, 8, -.8, 0, 8, .6, 0, 'N', 62),
            shot(119.3, 5, 142, 'H', -13, 1.5, 9, -8, 8.5, 11, 2, -1, 0, 1, -4.5, 0, 'N', 62),
            shot(138.9, 5.3, 148, 'G', -13, 4.2, 10, -11, 1.7, 8.5, 1, -.6, 0, 1, .9, 0, 'N', 64),
            shot(148.3, 3.7, 152, 'G', -7, 1.62, 6, -6.8, 1.62, 5.8, 2, 1.2, 0, 3, 2.2, 0, 'N', 74)};
    private static final Shot[] BACK = {
            shot(0, 0, 7, 'G', -12, .5, 7.5, -13, .5, 6, 0, .8, 0, 0, .8, 0, 'N', 62),
            shot(5.2, 4.6, 20, 'H', 4, 5, 13, -4, 4.5, 13, 1, -2, 0, 3, -1, 0, 'N', 62),
            shot(18, 4, 33, 'V', -15, 3.5, 8, -15, 2.6, 7, 8, -.8, 0, 8, .3, 0, 'N', 62),
            shot(31, 3, 39, 'V', -13, -2, 9, -15, -4, 7, 6, -1, 0, 6, -1.8, 0, 'U', 60),
            shot(34, 7, 48, 'V', 9.5, -3.2, 7.5, 11.5, -2.6, 5.5, -8, -2.2, -1, -10, -1.6, 0, 'U', 56),
            shot(45.5, 6.5, 64, 'V', -12, -3.4, 6.5, -14, -3, 5, 10, -2, .5, 10, -1.6, 1, 'U', 52),
            shot(61.3, 3, 71, 'V', -13, -3.4, 10, -12.5, -3.4, 10.5, 4, -1.9, 0, 4, -1.9, 0, 'U', 58),
            shot(69.3, 3.2, 80, 'V', -11, -2, 6.5, -10, 3.4, 8, 9, -1.6, 0, 9, -2, 0, 'U', 60),
            shot(79, 5, 97, 'V', -7, 4, 13, -3, 3, 14, 1, -.6, 0, 1, -.6, 0, 'N', 58),
            shot(94.5, 5, 106, 'H', -9, 8, 12, -8, 9, 11, 1, -3, 0, 0, -4, 0, 'N', 64),
            shot(104.5, 4, 116, 'H', 7, -6, 11, 8, -7, 10, 0, 0, 0, 0, 0, 0, 'N', 60),
            shot(111.5, 6, 122, 'G', -14, .8, 10, -14, .8, 9, 0, .8, 0, 0, .8, 0, 'N', 62),
            shot(122, 4, 126, 'G', -11, 1.2, 8, -10.5, 1.2, 7.6, 0, .4, 0, 0, .4, 0, 'N', 62)};

    private static Shot[] join(int from, int to, Shot[] of, Shot... more) {
        java.util.List<Shot> all = new java.util.ArrayList<>(java.util.List.of(of).subList(from, to));
        all.addAll(from == 0 ? all.size() : 0, java.util.List.of(more)); // the way up begins as usual, the way down ends as usual
        return all.toArray(Shot[]::new);
    }

    /** Up to a station: one sees it ahead as a point of light, turns around, and comes down on its deck. */
    private static final Shot[] UP_EARTH = join(0, 5, OUT,
            shot(43.5, 5, 55, 'V', -13, -3.2, 9, -15, -3.6, 7, 10, -1.6, 0, 10, -1.2, 0, 'U', 56),
            shot(51.8, 3, 61, 'V', -13, -3.4, 10, -12.5, -3.4, 10.5, 4, -1.9, 0, 4, -1.9, 0, 'U', 58),
            shot(59.3, 3.4, 72, 'V', -11, 1.5, 6.5, -10, 3.4, 7, 9, -1.6, 0, 9, -2, 0, 'N', 60),
            shot(64.5, 6, 80, 'H', -11, 8, 9, -10, 7, 12, 1, -3.5, 0, 0, -5, 0, 'N', 62),
            shot(77, 6, 87, 'G', -13, 5.2, 9, -11, 2.4, 9.5, 0, .6, 0, 0, 1.6, 0, 'N', 60),
            shot(86.4, 3.6, 90, 'G', -9, 1.9, 9, -8.6, 1.9, 8.8, 0, 1.9, 0, 0, 2, 0, 'N', 66));
    private static final Shot[] UP_MOON = join(0, 3, BACK,
            shot(29.5, 5, 41, 'V', -13, -3.2, 9, -15, -3.6, 7, 10, -1.6, 0, 10, -1.2, 0, 'U', 56),
            shot(37.8, 3, 47, 'V', -13, -3.4, 10, -12.5, -3.4, 10.5, 4, -1.9, 0, 4, -1.9, 0, 'U', 58),
            shot(45.3, 3.4, 58, 'V', -11, 1.5, 6.5, -10, 3.4, 7, 9, -1.6, 0, 9, -2, 0, 'N', 60),
            shot(50.5, 6, 66, 'H', -11, 8, 9, -10, 7, 12, 1, -3.5, 0, 0, -5, 0, 'N', 62),
            shot(63, 6, 73, 'G', -13, 5.2, 9, -11, 2.4, 9.5, 0, .6, 0, 0, 1.6, 0, 'N', 60),
            shot(72.4, 3.6, 76, 'G', -9, 1.9, 9, -8.6, 1.9, 8.8, 0, 1.9, 0, 0, 2, 0, 'N', 66));
    /** Down from one: the deck falls away below, then it turns against its way and burns. */
    private static final Shot[] DOWN_EARTH = join(6, 13, BACK,
            shot(44, 0, 50, 'G', -10, 1.9, 9, -11, 2.4, 9, 0, 1.6, 0, 0, 1.2, 0, 'N', 62),
            shot(49, 6, 60, 'H', -10, 8, 11, -12, 5, 11, 0, -4, 0, 2, -2, 0, 'N', 62),
            shot(57, 6, 64, 'V', -13, 3, 10, -14, -1.5, 9, 7, -1, 0, 7, -1.6, 0, 'N', 60));
    private static final Shot[] DOWN_MOON = join(11, 15, OUT,
            shot(70, 0, 76, 'G', -10, 1.9, 9, -11, 2.4, 9, 0, 1.6, 0, 0, 1.2, 0, 'N', 62),
            shot(75, 6, 86, 'H', -10, 8, 11, -12, 5, 11, 0, -4, 0, 2, -2, 0, 'N', 62),
            shot(83, 6, 90, 'V', -13, 3, 10, -14, -1.5, 9, 7, -1, 0, 7, -1.6, 0, 'N', 60),
            shot(87.5, 3.5, 97, 'V', -13, -3.4, 10, -12.5, -3.4, 10.5, 4, -1.9, 0, 4, -1.9, 0, 'U', 58),
            shot(95.5, 3.4, 104, 'V', -11, -2, 6.5, -10, 3.4, 7, 9, -1.6, 0, 9, -2, 0, 'U', 60));

    private static Shot[] shots(FlightScript s) {
        return switch (s.way) {
            case OUT -> OUT;
            case BACK -> BACK;
            case UP_EARTH -> UP_EARTH;
            case DOWN_EARTH -> DOWN_EARTH;
            case UP_MOON -> UP_MOON;
            case DOWN_MOON -> DOWN_MOON;
        };
    }

    private static double[] mix(double[] a, double[] b, double k) {
        return new double[]{Ease.lerp(a[0], b[0], k), Ease.lerp(a[1], b[1], k), Ease.lerp(a[2], b[2], k)};
    }

    private static View take(Frame f, Shot s, double t) {
        double k = Ease.smooth(Ease.ramp(s.start, s.end, t));
        double[] p = mix(s.at0, s.at1, k), q = mix(s.to0, s.to1, k);
        Vec at = f.of(s.frame, p), to = s.frame == 'G' ? mix(f.siteEast, f.siteUp, Frame.SIDE, q) : f.of(s.frame, q);
        return new View(at, to.add(at.scale(-1)).normalize(), s.up == 'N' ? f.up : s.up == 'B' ? f.nose : f.above, s.fov);
    }

    /** What the director shows. */
    public static View film(Frame f) {
        Shot[] shots = shots(f.script);
        double t = f.now.t;
        View v = take(f, shots[0], t);
        for (int i = 1; i < shots.length && t >= shots[i].start; i++) {
            double k = Ease.smoother(Ease.ramp(shots[i].start, shots[i].start + shots[i].blend, t));
            v = k >= 1 ? take(f, shots[i], t) : blend(v, take(f, shots[i], t), k);
        }
        return v;
    }

    /** Out of the window, from the seat. */
    public static View seat(Frame f) {
        Vec side = dir(f.now.nose + f.script.sense * Math.PI / 2).rotate(f.nose, Math.PI * f.now.flip);
        double high = Ease.smooth(Ease.ramp(.3, 3, f.now.height / 1000));
        Vec look = side.add(f.nose.scale(Ease.lerp(.1, .5, high) * (f.now.flip > .5 ? .9 : 1)));
        return new View(f.nose.scale(1.6).add(side.scale(-.25)), look.normalize(), f.nose, 78);
    }

    /** From behind, at an angle one may choose. */
    public static View chase(Frame f, double yaw, double pitch, double distance) {
        double c = Math.cos(pitch);
        double[] v = {-Math.cos(yaw) * c, Math.sin(pitch), Math.sin(yaw) * c};
        double h = f.now.height;
        Vec up = h < 3e6 ? Vec.slerp(f.above, f.up, 1 - Ease.smooth(Ease.ramp(1e6, 3e6, h))) : f.above;
        Vec level = mix(f.onward, f.up, Frame.SIDE, v), free = mix(f.forward, f.above, Frame.SIDE, v);
        Vec at = Vec.slerp(level.normalize(), free.normalize(), Ease.smooth(Ease.ramp(2e6, 6e6, h)));
        return new View(at.scale(distance), at.scale(-1), up, 62);
    }

    public static View blend(View a, View b, double k) {
        double la = Math.max(a.at.length(), 1e-6), lb = Math.max(b.at.length(), 1e-6);
        double l = la < 3 || lb < 3 ? Ease.lerp(la, lb, k) : Math.exp(Ease.lerp(Math.log(la), Math.log(lb), k));
        return new View(Vec.slerp(a.at.scale(1 / la), b.at.scale(1 / lb), k).scale(l), Vec.slerp(a.look, b.look, k), Vec.slerp(a.up, b.up, k).normalize(), Ease.lerp(a.fov, b.fov, k));
    }
}
