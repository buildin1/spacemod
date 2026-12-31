package dev.stellarindustries.core;

import dev.stellarindustries.core.flight.Body;
import dev.stellarindustries.core.flight.FlightClock;
import dev.stellarindustries.core.flight.FlightPath;
import dev.stellarindustries.core.flight.FlightPhase;
import dev.stellarindustries.core.flight.FlightTimes;
import dev.stellarindustries.core.flight.RocketSpec;
import dev.stellarindustries.core.math.Vec;

/** Runs every test of core/. A failed check throws. */
public final class CoreTests {
    private static int checks;

    static void check(boolean ok, String what) {
        checks++;
        if (!ok) {
            throw new AssertionError(what);
        }
    }

    public static void main(String[] args) {
        for (FlightTimes times : new FlightTimes[]{FlightTimes.NORMAL, FlightTimes.SHORT}) {
            flight(new FlightPath(Body.EARTH, Body.MOON, times));
            flight(new FlightPath(Body.MOON, Body.EARTH, times));
        }
        clock();
        rockets();
        System.out.println("core: " + checks + " checks passed");
    }

    /** Walks the whole flight in half ticks: nothing in the picture may jump, not even where the world changes. */
    private static void flight(FlightPath path) {
        FlightPath.Sky before = null;
        double lastProgress = -1;
        FlightPhase last = null;
        for (FlightPhase phase : FlightPhase.values()) {
            if (phase == FlightPhase.BOARDING) {
                continue;
            }
            int length = path.times().of(phase);
            for (double t = 0; t <= length; t += 0.5) {
                FlightPath.Sky sky = path.sky(phase, t);
                String at = path.origin().id() + " " + phase + " " + t;
                check(sky.toOrigin() >= -1e-6 && sky.toDestination() >= -1e-6, "under the ground at " + at);
                check(Math.abs(sky.originDir().length() - 1) < 1e-6 && Math.abs(sky.destinationDir().length() - 1) < 1e-6, "not a direction at " + at);
                if (before != null) {
                    double limit = path.times() == FlightTimes.SHORT ? 0.06 : 0.02;
                    check(angle(before.originDir(), sky.originDir()) < limit, "the origin jumps at " + at + " by " + angle(before.originDir(), sky.originDir()));
                    check(angle(before.destinationDir(), sky.destinationDir()) < limit, "the destination jumps at " + at);
                    check(size(before.toOrigin(), path.origin(), sky.toOrigin()) < 0.35, "the origin changes size at " + at);
                    check(size(before.toDestination(), path.destination(), sky.toDestination()) < 0.35, "the destination changes size at " + at);
                }
                double progress = path.progress(phase, t);
                check(progress >= lastProgress - 1e-9, "the flight goes backwards at " + at);
                lastProgress = progress;
                before = sky;
            }
            if (last == FlightPhase.LANDING) {
                check(path.climb(FlightPhase.LANDING, path.times().landing()) == 0, "does not reach the ground");
            }
            last = phase;
        }
        check(path.climb(FlightPhase.ASCENT, path.times().ascent()) == FlightPath.CLIMB, "does not reach the top");
        check(path.climb(FlightPhase.APPROACH, 0) == path.climb(FlightPhase.LANDING, 0), "landing starts at another height");
        double touchdown = path.climb(FlightPhase.LANDING, path.times().landing() - 20);
        check(touchdown < 1.5, "comes down too hard: " + touchdown + " blocks in the last second");
        // before and after the cruise the ground is where the engines are
        check(angle(path.sky(FlightPhase.ORBIT, 0).originDir(), Vec.DOWN) < 1e-6, "the origin is not below");
        check(angle(path.sky(FlightPhase.APPROACH, 0).destinationDir(), Vec.DOWN) < 1e-3, "the destination is not below");
    }

    private static double angle(Vec a, Vec b) {
        return Math.acos(Math.clamp(a.dot(b), -1, 1));
    }

    /** How much the seen size changes, as a share of itself. */
    private static double size(double a, Body body, double b) {
        double x = body.radius() / (body.radius() + a), y = body.radius() / (body.radius() + b);
        return Math.abs(x - y) / Math.max(x, y);
    }

    private static void clock() {
        FlightTimes times = FlightTimes.SHORT;
        FlightClock clock = new FlightClock(FlightPhase.IGNITION, 0);
        int changes = 0;
        for (int i = 0; i < 5000 && !clock.over(times); i++) {
            boolean ready = clock.phase() != FlightPhase.APPROACH || i > 2000; // the landing place takes its time
            if (clock.tick(times, ready)) {
                changes++;
            }
            check(clock.phase() != FlightPhase.LANDING || i >= 2000, "landed before the ground was there");
        }
        check(changes == 6 && clock.over(times), "the clock does not reach the end");
        for (FlightPhase p : FlightPhase.values()) {
            check(FlightPhase.byId(p.id()) == p, "phase " + p + " is not found by its id");
        }
    }

    private static void rockets() {
        RocketSpec r = RocketSpec.TIER_1;
        double moon = 45;
        check(r.check(1, moon, 0, 1) == RocketSpec.Verdict.THERE_AND_BACK, "a full basic rocket must reach the Moon and return");
        check(r.check(1, moon, 0, 0.6) == RocketSpec.Verdict.ONE_WAY, "60 percent is one way");
        check(r.check(1, moon, 0, 0.4) == RocketSpec.Verdict.NOT_ENOUGH_FUEL, "40 percent is not enough");
        check(r.check(2, moon, 0, 1) == RocketSpec.Verdict.TIER_TOO_LOW, "a tier 2 place refuses tier 1");
        check(r.check(1, moon, 28, 1) == RocketSpec.Verdict.TOO_HEAVY, "too much cargo");
        check(new RocketSpec(3, 300, 0.3, 27).range(27) > 230, "tanks and cargo");
        for (int tier = 1; tier <= 100; tier++) { // the same rule holds for every tier an addon can add
            RocketSpec s = new RocketSpec(tier, 100.0 * tier, 0, 27);
            check(s.check(tier, 50.0 * tier, 0, 1) == RocketSpec.Verdict.THERE_AND_BACK, "tier " + tier + " cannot return from its own places");
        }
        boolean refused = false;
        try {
            new RocketSpec(1, 500, 0, 27);
        } catch (IllegalArgumentException e) {
            refused = true;
        }
        check(refused, "a tier 1 engine must not reach like tier 5");
    }
}
