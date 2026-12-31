package dev.stellarindustries.core;

import dev.stellarindustries.core.anim.Clip;
import dev.stellarindustries.core.anim.Mixer;
import dev.stellarindustries.core.anim.Playhead;
import dev.stellarindustries.core.anim.Rig;
import dev.stellarindustries.core.anim.RigPose;
import dev.stellarindustries.core.anim.Spring;
import dev.stellarindustries.core.anim.Track;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static dev.stellarindustries.core.CoreTests.check;

/** Timelines, blending and loose parts. */
final class AnimTests {
    private AnimTests() {
    }

    static void run() {
        tracks();
        heads();
        mixing();
        springs();
        manyRigs();
    }

    private static Track track(Track.Curve curve, double... timeAndValue) {
        int n = timeAndValue.length / 2;
        double[] times = new double[n];
        float[][] values = new float[n][];
        Track.Curve[] curves = new Track.Curve[n];
        for (int i = 0; i < n; i++) {
            times[i] = timeAndValue[2 * i];
            float v = (float) timeAndValue[2 * i + 1];
            values[i] = new float[]{v, v / 2, 0};
            curves[i] = curve;
        }
        return new Track(times, values, curves);
    }

    private static Clip clip(double length, boolean loop, Track arm) {
        return new Clip(length, loop, Map.of("arm", arm), Map.of(), Map.of(), Map.of("light", arm), List.of(new Clip.Cue(0, "sound", "start"), new Clip.Cue(length / 2, "sound", "half"), new Clip.Cue(length, "sound", "end")));
    }

    private static void tracks() {
        for (Track.Curve curve : Track.Curve.values()) {
            Track k = track(curve, 0, 0, 10, 40, 20, -10);
            check(k.at(-5, 0) == 0 && k.at(0, 0) == 0 && k.at(10, 0) == 40 && k.at(20, 0) == -10 && k.at(99, 0) == -10, curve + " misses a key");
            if (curve != Track.Curve.STEP) {
                for (double t = 0; t < 20; t += 0.01) {
                    check(Math.abs(k.at(t + 0.01, 0) - k.at(t, 0)) < 0.35, curve + " jumps at " + t);
                }
            }
        }
    }

    private static List<String> play(Playhead head, double step, int steps) {
        List<String> heard = new ArrayList<>();
        for (int i = 0; i < steps; i++) {
            head.advance(step, cue -> heard.add(cue.what()));
        }
        return heard;
    }

    private static void heads() {
        Track k = track(Track.Curve.LINEAR, 0, 0, 20, 20);
        for (double step : new double[]{0.3, 1, 3.7, 50}) {
            Playhead head = new Playhead(clip(20, false, k));
            check(play(head, step, 80).equals(List.of("start", "half", "end")), "cues at step " + step);
            check(head.done() && head.time(1) == 20, "not at the end");
            head.speed(-1);
            check(!head.done(), "cannot go back");
            check(play(head, step, 80).equals(List.of("half", "start")) || step == 50, "cues backwards at step " + step);
            check(head.done() && head.time(1) == 0, "not back at the start");
        }
        Playhead round = new Playhead(clip(20, true, k));
        check(play(round, 7, 10).size() == 10, "a loop that went round 3.5 times"); // 0 10 20 | 0 10 20 | 0 10 20 | 0
        check(Math.abs(round.time(1) - 10) < 1e-9, "a loop is at the wrong place");
        Playhead held = new Playhead(clip(20, false, k));
        held.advance(5, c -> { });
        held.pause(true);
        held.advance(5, c -> { });
        check(held.time(1) == 5, "does not hold still");
        List<String> heard = new ArrayList<>();
        held.skip(c -> heard.add(c.what()));
        check(heard.equals(List.of("half", "end")) && held.done(), "skipping");
    }

    private static Rig rig() {
        return new Rig("none", List.of(new Rig.Bone("body", -1, new float[3], new float[3], new float[0][]), new Rig.Bone("arm", 0, new float[3], new float[3], new float[0][])));
    }

    /** Changes the movement again and again, also in the middle of a change. */
    private static void mixing() {
        Clip up = clip(20, true, track(Track.Curve.SMOOTH, 0, 0, 10, 60, 20, 0)), down = clip(30, true, track(Track.Curve.SMOOTH, 0, -50, 15, -80, 30, -50));
        Mixer mixer = new Mixer(rig());
        mixer.play(up, 6);
        float before = mixer.pose(0).get(1, 0);
        int[] changes = {13, 17, 40, 41, 44, 70};
        for (int tick = 0; tick < 120; tick++) {
            for (int at : changes) {
                if (tick == at) {
                    mixer.play(mixer.plays(up) ? down : up, 8);
                }
            }
            mixer.tick(c -> { });
            for (int f = 1; f <= 4; f++) {
                float now = mixer.pose(f / 4f).get(1, 0);
                check(Math.abs(now - before) < 9, "the arm jumps by " + (now - before) + " in tick " + tick);
                before = now;
            }
        }
        check(mixer.play(up, 8) == mixer.now(), "started again although it was playing");
    }

    private static void springs() {
        Spring s = new Spring(1.2, 0.2);
        s.put(0);
        double top = 0;
        for (int i = 0; i < 400; i++) {
            s.tick(10);
            top = Math.max(top, s.at(1));
        }
        check(top > 13 && top < 18, "does not swing past its goal: " + top);
        check(Math.abs(s.at(1) - 10) < 0.01, "does not come to rest");
        int[] ticks = new int[2];
        for (int k = 0; k < 2; k++) {
            Spring p = new Spring(1.2, 0.1);
            p.put(10);
            while (p.at(1) > 0) {
                p.tick(0, k == 0 ? 1 : 0.17);
                ticks[k]++;
            }
        }
        check(ticks[1] >= 2 * ticks[0], "a tail on the Moon should swing more slowly: " + ticks[0] + " and " + ticks[1]);
        Spring wild = new Spring(30, 0);
        wild.push(1000);
        for (int i = 0; i < 10000; i++) {
            wild.tick(0);
            check(Math.abs(wild.at(1)) < 6, "blows up");
        }
    }

    /** Thirty rigs of thirty bones, all moving, must cost next to nothing. */
    private static void manyRigs() {
        List<Rig.Bone> bones = new ArrayList<>();
        Map<String, Track> turns = new java.util.HashMap<>();
        for (int i = 0; i < 30; i++) {
            bones.add(new Rig.Bone("b" + i, i - 1, new float[3], new float[3], new float[0][]));
            turns.put("b" + i, track(Track.Curve.SMOOTHER, 0, 0, 7, 40, 13, -10, 20, 0));
        }
        Rig rig = new Rig("none", bones);
        Clip clip = new Clip(20, true, turns, Map.of(), Map.of(), Map.of(), List.of());
        List<Mixer> all = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            all.add(new Mixer(rig));
            all.get(i).play(clip, 5);
        }
        float sum = 0;
        long best = Long.MAX_VALUE;
        for (int frame = 0; frame < 400; frame++) {
            long t = System.nanoTime();
            for (Mixer m : all) {
                m.tick(c -> { });
                sum += m.pose(0.5f).get(3, 0);
            }
            best = Math.min(best, System.nanoTime() - t);
        }
        check(sum != 0 && best < 2_000_000, "thirty poses take " + best / 1000 + " microseconds");
        System.out.println("thirty rigs of thirty bones: " + best / 1000 + " microseconds a frame");
    }
}
