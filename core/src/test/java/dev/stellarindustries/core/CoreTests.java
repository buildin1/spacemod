package dev.stellarindustries.core;

import dev.stellarindustries.core.flight.Stop;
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
        for (FlightTimes times : new FlightTimes[]{FlightTimes.NORMAL, FlightTimes.SEEN, FlightTimes.SHORT}) {
            for (Stop from : Stop.ALL) {
                for (Stop to : Stop.ALL) {
                    if (from != to) {
                        flight(new FlightPath(from, to, times), times);
                    }
                }
            }
        }
        clock();
        rockets();
        speed();
        bodies();
        moon();
        rigs();
        AnimTests.run();
        MachineTests.run();
        LifeTests.run();
        BaseTests.run();
        System.out.println("core: " + checks + " checks passed");
    }

    /** Walks the whole flight in half ticks: nothing in the picture may jump, not even where the world changes. */
    private static void flight(FlightPath path, FlightTimes pace) {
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
                String at = path.from().id() + " to " + path.to().id() + " " + phase + " " + t;
                check(sky.toOrigin() >= -1e-6 && sky.toDestination() >= -1e-6, "under the ground at " + at);
                check(Math.abs(sky.originDir().length() - 1) < 1e-6 && Math.abs(sky.destinationDir().length() - 1) < 1e-6, "not a direction at " + at);
                if (before != null) {
                    double limit = pace == FlightTimes.SHORT ? 0.06 : pace == FlightTimes.SEEN ? 0.035 : 0.02;
                    check(angle(before.originDir(), sky.originDir()) < limit, "the origin jumps at " + at + " by " + angle(before.originDir(), sky.originDir()));
                    check(angle(before.destinationDir(), sky.destinationDir()) < limit, "the destination jumps at " + at);
                    check(size(before.toOrigin(), path.origin(), sky.toOrigin()) < 0.35, "the origin changes size at " + at);
                    check(size(before.toDestination(), path.other(), sky.toDestination()) < 0.35, "the destination changes size at " + at);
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
        check(path.climb(FlightPhase.ASCENT, path.times().ascent()) == (path.from().station() ? 2 * FlightPath.DOCKING * 0.5 : FlightPath.CLIMB), "does not reach the top");
        check(path.climb(FlightPhase.APPROACH, 0) == path.climb(FlightPhase.LANDING, 0), "landing starts at another height");
        double touchdown = path.climb(FlightPhase.LANDING, path.times().landing() - 20);
        check(touchdown < 1.5, "comes down too hard: " + touchdown + " blocks in the last second");
        // before and after the cruise the ground is where the engines are
        check(angle(path.sky(FlightPhase.ORBIT, 0).originDir(), Vec.DOWN) < 1e-6, "the origin is not below");
        check(path.stays() || angle(path.sky(FlightPhase.APPROACH, 0).destinationDir(), Vec.DOWN) < 1e-3, "the destination is not below");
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

    /** The ship must not stop dead between two phases that follow each other without a pause. */
    private static void speed() {
        for (FlightTimes times : new FlightTimes[]{FlightTimes.NORMAL, FlightTimes.SEEN, FlightTimes.SHORT}) {
            FlightPath path = new FlightPath(Body.EARTH, Body.MOON, times);
            double before = path.sky(FlightPhase.ASCENT, times.ascent()).toOrigin() - path.sky(FlightPhase.ASCENT, times.ascent() - 1).toOrigin();
            double after = path.sky(FlightPhase.ORBIT, 1).toOrigin() - path.sky(FlightPhase.ORBIT, 0).toOrigin();
            check(after > before * 0.7 && after < before * 1.3, "speed jumps from " + before + " to " + after + " when the engine stops");
            double last = 0;
            for (int t = 0; t <= times.orbit(); t++) {
                double h = path.sky(FlightPhase.ORBIT, t).toOrigin();
                check(h >= last, "sinks while it should rise");
                last = h;
            }
            check(path.climb(FlightPhase.LANDING, 0) - path.climb(FlightPhase.LANDING, 1) < 0.3, "the descent begins with a jerk");
        }
    }

    private static void bodies() {
        for (Body body : new Body[]{Body.EARTH, Body.MOON}) {
            double last = 2;
            for (double h = 0.001; h < 400_000; h *= 1.05) {
                double r = body.seen(h)[0];
                check(r <= last * 1.08, body.id() + " grows while one flies away at " + h);
                check(Math.abs(body.seen(h)[1] - (1 - r * r)) < 1e-9, "the two numbers disagree at " + h);
                last = Math.min(last, r);
            }
        }
    }

    private static void moon() {
        for (long seed : new long[]{0, 1, -7, 123456789L}) {
            dev.stellarindustries.core.world.MoonTerrain t = new dev.stellarindustries.core.world.MoonTerrain(seed);
            int low = 999, high = 0, steep = 0;
            for (int x = -600; x < 600; x += 3) {
                for (int z = -600; z < 600; z += 7) {
                    int y = t.height(x, z);
                    low = Math.min(low, y);
                    high = Math.max(high, y);
                    if (Math.abs(y - t.height(x + 1, z)) > 1) {
                        steep++;
                    }
                }
            }
            check(low > 12 && high < 150, "ground from " + low + " to " + high);
            check(high - low > 14, "too flat");
            check(steep < 4000, "too many steps higher than one block: " + steep);
            for (int i = 0; i < 40; i++) {
                int[] site = t.landingSite(i * 997, i * -613);
                check(t.unevenness(site[0], site[1], 3) <= 2, "no flat place to land near " + i * 997);
            }
        }
        long start = System.nanoTime();
        dev.stellarindustries.core.world.MoonTerrain t = new dev.stellarindustries.core.world.MoonTerrain(5);
        int sum = 0;
        for (int i = 0; i < 256 * 200; i++) {
            sum += t.height(i % 640, i / 640);
        }
        System.out.println("moon: " + (System.nanoTime() - start) / 200 / 1000 + " microseconds for the ground of a chunk (" + sum % 10 + ")");
    }

    private static void rigs() {
        java.util.List<float[]> quads = new java.util.ArrayList<>();
        dev.stellarindustries.core.anim.Rig.cube(quads, new float[]{-1, 0, -2}, new float[]{3, 4, 5}, new float[]{0, 0, 4, 4}, new float[3], 16, 16);
        dev.stellarindustries.core.anim.Rig.ring(quads, 8, 0, 4, 5, 3, new float[]{0, 0, 8, 4}, new float[]{0, 0, 4, 4}, new float[]{0, 0, 4, 4}, 16, 16);
        check(quads.size() == 6 + 8 + 4 + 4, "number of sides");
        for (int i = 0; i < quads.size(); i++) { // every side looks outwards
            float[] q = quads.get(i);
            float cx = i < 6 ? 1 : 0, cy = 2, cz = i < 6 ? 1.5f : 0;
            float mx = (q[0] + q[5] + q[10] + q[15]) / 4 - cx, my = (q[1] + q[6] + q[11] + q[16]) / 4 - cy, mz = (q[2] + q[7] + q[12] + q[17]) / 4 - cz;
            check(mx * q[20] + my * q[21] + mz * q[22] > 0, "side " + i + " looks inwards");
        }
        var bone = new dev.stellarindustries.core.anim.Rig.Bone("a", -1, new float[3], new float[3], new float[0][]);
        var rig = new dev.stellarindustries.core.anim.Rig("t", java.util.List.of(bone));
        var pose = new dev.stellarindustries.core.anim.RigPose(rig).turn("a", 10, 0, 0).turn("missing", 5, 5, 5);
        pose.blend(new dev.stellarindustries.core.anim.RigPose(rig), 0.5f);
        check(pose.get(0, 0) == 5 && pose.get(0, 6) == 1, "blending");
    }
}
