package dev.stellarindustries.core;

import dev.stellarindustries.core.flight.Body;
import dev.stellarindustries.core.flight.Film;
import dev.stellarindustries.core.flight.FlightPath;
import dev.stellarindustries.core.flight.FlightPhase;
import dev.stellarindustries.core.flight.FlightScript;
import dev.stellarindustries.core.flight.FlightTimes;
import dev.stellarindustries.core.flight.Plunge;
import dev.stellarindustries.core.flight.Stop;
import dev.stellarindustries.core.math.Vec;

import static dev.stellarindustries.core.CoreTests.check;

/** The rules every flight keeps: it points where it flies, nothing slides sideways, nothing jumps, and ground stays below. */
final class FlightTests {
    private static final double DEGREE = Math.PI / 180;

    private FlightTests() {
    }

    static void run() {
        for (int pace : new int[]{FlightTimes.IN_FULL, FlightTimes.KNOWN, FlightTimes.TEST}) {
            walk(new FlightPath(Stop.EARTH, Stop.MOON, pace), pace);
            walk(new FlightPath(Stop.MOON, Stop.EARTH, pace), pace);
            for (Stop[] hop : HOPS) {
                walk(new FlightPath(hop[0], hop[1], pace), pace);
            }
        }
        worlds();
        sky();
        waiting();
        stations();
        plunge();
    }

    /** A fall from a station: the sky never jumps, the ground comes nearer, and the parachute does what gravity and drag allow. */
    private static void plunge() {
        for (Body body : new Body[]{Body.EARTH, Body.MOON}) {
            FlightScript.Moment last = null;
            for (double t = 0; t <= Plunge.arrives(body); t += 0.5) {
                FlightScript.Moment m = Plunge.sky(body, t);
                if (last != null) {
                    check(Math.abs(m.angle - last.angle) < 0.05 && Math.abs(m.heading - m.angle - last.heading + last.angle) < 0.06, "the sky jumps at tick " + t + " over " + body.id());
                    check(m.height < last.height * 1.01 + 400 && m.height > last.height * 0.93, "the height jumps at tick " + t + " over " + body.id() + ": " + last.height + ", " + m.height);
                }
                last = m;
            }
            check(Math.abs(last.height - Plunge.TOP) < 60, "the world below begins elsewhere: " + last.height);
            for (double h = Plunge.TOP; h >= 0; h -= 2) {
                FlightScript.Moment m = Plunge.above(body, h);
                check(m.height == h && Math.abs(m.angle - last.angle) < 0.01 && Math.abs(m.along) < 420, "the sky jumps " + h + " above " + body.id());
            }
        }
        double v = 2.6, h = Plunge.OPENS, hardest = 0;
        int t = 0;
        while (h > 0 && t < 2000) {
            double next = Plunge.hang(v, t++);
            hardest = Math.max(hardest, v - next);
            h -= v = next;
        }
        check(v > 0.35 && v < 0.5 && t > 200, "down with " + v + " after " + t + " ticks");
        check(hardest > 0.06 && hardest < 0.15, "the jolt is " + hardest);
        check(Plunge.Ending.of(true, true, true, true, false) == Plunge.Ending.CHUTE && Plunge.Ending.of(true, false, true, true, false) == Plunge.Ending.METEOR && Plunge.Ending.of(true, false, false, true, false) == Plunge.Ending.ASH
                && Plunge.Ending.of(false, true, false, false, false) == Plunge.Ending.STONE && Plunge.Ending.of(false, false, false, true, false) == Plunge.Ending.JETS, "the endings are mixed up");
    }

    private static final Stop[][] HOPS = {{Stop.EARTH, Stop.EARTH_STATION}, {Stop.EARTH_STATION, Stop.EARTH}, {Stop.MOON, Stop.MOON_STATION}, {Stop.MOON_STATION, Stop.MOON}};

    /** To a station and from it: the worlds are changed out of its sight, it comes down on the deck and not beside it, and the ship stands there as the next flight finds it. */
    private static void stations() {
        for (Stop[] hop : HOPS) {
            for (int pace = 0; pace < 3; pace++) {
                FlightPath p = new FlightPath(hop[0], hop[1], pace);
                FlightScript s = p.script();
                String name = hop[0].id() + " to " + hop[1].id() + ", pace " + pace;
                check(p.climb(FlightPhase.ASCENT, p.times().of(FlightPhase.ASCENT)) > 850, "leaves the world too low: " + name + " " + p.climb(FlightPhase.ASCENT, 1e9));
                check(p.climb(FlightPhase.LANDING, 0) == FlightPath.TOP && p.climb(FlightPhase.APPROACH, 0) == FlightPath.TOP, "comes into the world too low: " + name);
                check(p.climb(FlightPhase.BOARDING, 0) < 1e-3 && Math.abs(p.beside(FlightPhase.BOARDING, 0)) < 1e-3, "does not stand on its pad: " + name);
                FlightScript.Moment m = s.sample(p.second(FlightPhase.APPROACH, 0));
                check(m.thrust > 0.3 && m.atStation == hop[1].station(), "the engine should run when the world changes: " + name);
                m = s.sample(p.second(FlightPhase.LANDING, 0));
                check(m.thrust < 0.05 && m.jets == 0 && m.flip % 1 == 0, "waits while it does something: " + name);
                double wait = Math.abs(s.sample(m.t).angle - s.sample(m.t - 0.05).angle) / p.times().circling();
                check(Math.abs(wait - 1) < 0.1, "waiting is not as fast as arriving: " + name + " " + wait);
                for (double t = s.start; t < s.length; t += 0.02) {
                    m = s.sample(t);
                    double far = Math.hypot(m.along, m.rise);
                    check(!m.atStation || far > 400 || m.thrust < 0.35, "burns at the station from " + far + " blocks: " + name + " " + t);
                    check(!m.atStation || m.rise < -1 || m.rise > 250 || Math.abs(m.along) < 240 || Math.abs(m.along) > 50_000, "comes along too low: " + name + " " + t + " " + m.along + " " + m.rise);
                }
                for (FlightPhase phase : FlightPhase.values()) {
                    for (int i = 0; i < p.times().of(phase) && i < 5000; i++) {
                        int back = p.times().ticksAt(phase, p.second(phase, i));
                        check(phase == FlightPhase.BOARDING || Math.abs(back - i) <= 1, "the seconds do not lead back: " + name + " " + phase + " " + i + " " + back);
                    }
                }
                Vec side = side(s, s.length), next = side(new FlightPath(hop[1], hop[0], pace).script(), 0);
                check(angle(side, next) < 1e-3, "the ship turns around after " + name);
                check(angle(side(s, 0), side(hop[0].body() == Body.EARTH && !hop[0].station() ? FlightScript.OUT : !hop[0].station() ? FlightScript.BACK : s, 0)) < 1e-3, "the ship turns around when one chooses " + name);
                Film.Frame f = new Film.Frame(s, 0), g = new Film.Frame(s, s.length);
                check(angle(f.siteUp, f.nose) < 1e-6 && angle(g.siteUp, g.nose) < 1e-2, "does not stand upright: " + name);
            }
        }
    }

    private static double angle(Vec a, Vec b) {
        return Math.acos(Math.clamp(a.dot(b), -1, 1));
    }

    /** Sixty pictures a second, the whole way. */
    private static void walk(FlightPath path, int pace) {
        FlightScript s = path.script();
        Film.Frame before = null;
        Film.View shot = null;
        double quick = path.times().speed(), most = (pace == FlightTimes.IN_FULL ? 0.9 : 1.6) * quick * DEGREE, lastSecond = -1, lastProgress = -1;
        for (FlightPhase phase : FlightPhase.values()) {
            if (phase == FlightPhase.BOARDING) {
                continue;
            }
            int n = path.times().of(phase);
            for (int i = 0; i < n * 3; i++) {
                double ticks = i / 3.0, t = path.second(phase, ticks);
                String at = path.from().id() + " to " + path.to().id() + " " + phase + " " + ticks + " (" + t + " s, pace " + pace + ")";
                check(t >= lastSecond - 1e-9, "time runs backwards at " + at);
                check(path.progress(phase, ticks) >= lastProgress - 1e-9, "the flight goes backwards at " + at);
                lastSecond = t;
                lastProgress = path.progress(phase, ticks);
                Film.Frame f = new Film.Frame(s, t);
                check(f.now.height >= -1e-6, "under the ground at " + at);
                moves(s, f, t, at);
                Film.View v = Film.film(f);
                check(v.at().length() > 1.4, "the camera is inside the ship at " + at);
                if (before != null) {
                    check(angle(before.nose, f.nose) < most * 1.1, "the nose jerks at " + at + " by " + angle(before.nose, f.nose) / DEGREE);
                    check(angle(shot.look(), v.look()) < most, "the camera jerks at " + at + " by " + angle(shot.look(), v.look()) / DEGREE);
                    check(angle(shot.side(), v.side()) < most * 1.2, "the camera rolls too fast at " + at);
                    check(v.at().add(shot.at().scale(-1)).length() < (pace == FlightTimes.IN_FULL ? 0.8 : 1.5) * quick, "the camera jumps at " + at);
                }
                before = f;
                shot = v;
            }
        }
        check(path.climb(FlightPhase.LANDING, path.times().of(FlightPhase.LANDING)) < 0.02, "does not reach the ground");
        double last = path.climb(FlightPhase.LANDING, path.times().of(FlightPhase.LANDING) - 20 / quick);
        check(last < (pace == FlightTimes.IN_FULL ? 1.6 : 2.4), "comes down too hard: " + last + " blocks in the last second");
        check(path.remaining(FlightPhase.ARRIVAL, 0) < 1e-3, "has arrived, and there is still something left");
    }

    /** It flies along its nose, or along its engine when it brakes. */
    private static void moves(FlightScript s, Film.Frame f, double t, String at) {
        if (f.now.rise < 30 && f.now.rise > -1 || t < s.start + 0.1 || f.now.flip > 0 && f.now.flip < 1 || t < 0.1 || t > s.length - 0.1) {
            return;
        }
        FlightScript.Moment a = s.sample(t - 0.02), b = s.sample(t + 0.02);
        if (a.nearEarth != b.nearEarth || f.now.atStation && Math.hypot(f.now.along, f.now.rise) < 50_000) {
            return;
        }
        Vec way = new Vec(b.x - a.x, b.y - a.y, 0);
        if (way.length() > 1e-5) {
            double off = angle(way.normalize(), f.now.flip >= 1 ? f.nose.scale(-1) : f.nose);
            check(off < 0.5 * DEGREE, "slides sideways by " + off / DEGREE + " degrees at " + at);
        }
    }

    /** Where the world is changed there is nothing of the ground to be seen, and both sides agree on where the ship is. */
    private static void worlds() {
        for (boolean out : new boolean[]{true, false}) {
            for (int pace = 0; pace < 3; pace++) {
                FlightPath p = new FlightPath(out ? Stop.EARTH : Stop.MOON, out ? Stop.MOON : Stop.EARTH, pace);
                check(p.climb(FlightPhase.ASCENT, p.times().of(FlightPhase.ASCENT)) > 850, "leaves the world too low: " + p.climb(FlightPhase.ASCENT, 1e9));
                check(p.climb(FlightPhase.LANDING, 0) == FlightPath.TOP && p.climb(FlightPhase.APPROACH, 0) == FlightPath.TOP, "comes into the world too low");
                FlightScript.Moment m = p.script().sample(p.second(FlightPhase.APPROACH, 0));
                check(m.body() == p.destination() && m.thrust > 0.3, "the engine should run when the world changes");
                m = p.script().sample(p.second(FlightPhase.LANDING, 0));
                check(m.thrust < 0.05 && m.height > 200_000, "waits with the engine on");
                for (FlightPhase phase : FlightPhase.values()) {
                    for (int i = 0; i < p.times().of(phase) && i < 5000; i++) {
                        check(Math.abs(p.beside(phase, i)) <= FlightPath.BESIDE, "too far from the landing place");
                        int back = p.times().ticksAt(phase, p.second(phase, i));
                        check(phase == FlightPhase.BOARDING || Math.abs(back - i) <= 1, "the seconds do not lead back: " + phase + " " + i + " " + back);
                    }
                }
            }
        }
    }

    private static void sky() {
        check(Body.MOON.otherInSky().y() > 0.7, "Earth should stand high over the Moon");
        check(FlightScript.OUT.earthLarger(20) == 1 && FlightScript.BACK.earthLarger(50) == 1 && FlightScript.OUT.earthLarger(150) == Body.EARTH_OVER_MOON && FlightScript.BACK.earthLarger(0) == Body.EARTH_OVER_MOON, "Earth has the wrong size");
        // the hatch is on the same side after a flight as before the next one
        Vec out0 = side(FlightScript.OUT, 0), out1 = side(FlightScript.OUT, 152), back0 = side(FlightScript.BACK, 0), back1 = side(FlightScript.BACK, 126);
        check(angle(out1, back0) < 1e-3 && angle(back1, out0) < 1e-3, "the ship turns around between two flights");
    }

    private static Vec side(FlightScript s, double t) {
        Film.Frame f = new Film.Frame(s, t);
        return f.game(f.left);
    }

    /** A ship that waits goes around the body, and after a whole round everything is as it was. */
    private static void waiting() {
        for (boolean out : new boolean[]{true, false}) {
            FlightTimes times = FlightTimes.of(out, 0);
            FlightScript s = times.script();
            double t = times.second(FlightPhase.LANDING, 0);
            FlightScript.Moment a = s.sample(t), b = s.sample(t, times.circling() * times.round()), c = s.sample(t, 1);
            check(Math.hypot(a.x - b.x, a.y - b.y) < 20, "a round does not end where it began");
            check(Math.abs(Math.hypot(c.x - c.bodyX, c.y - c.bodyY) - Math.hypot(a.x - a.bodyX, a.y - a.bodyY)) < 1e-6, "the orbit is not round");
            double speed = Math.abs(s.sample(t).angle - s.sample(t - 0.05).angle);
            check(Math.abs(speed / times.circling() - 1) < 0.1, "waiting is not as fast as arriving: " + speed + " and " + times.circling());
        }
    }
}
