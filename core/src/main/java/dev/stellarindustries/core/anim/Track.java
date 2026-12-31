package dev.stellarindustries.core.anim;

import dev.stellarindustries.core.math.Ease;

import java.util.Arrays;
import java.util.Locale;

/** Some numbers that change over time, given at a few moments. */
public final class Track {
    /** How the numbers travel to a key from the one before it. */
    public enum Curve {
        LINEAR, SMOOTH, SMOOTHER, IN, OUT, BACK, BOUNCE, STEP;

        double of(double t) {
            return switch (this) {
                case LINEAR -> t;
                case SMOOTH -> Ease.smooth(t);
                case SMOOTHER -> Ease.smoother(t);
                case IN -> Ease.in(t);
                case OUT -> Ease.out(t);
                case BACK -> Ease.back(t);
                case BOUNCE -> Ease.bounce(t);
                case STEP -> t < 1 ? 0 : 1;
            };
        }

        public static Curve byName(String name) {
            return valueOf(name.toUpperCase(Locale.ROOT));
        }
    }

    private final double[] times;
    private final float[][] values;
    private final Curve[] curves;

    public Track(double[] times, float[][] values, Curve[] curves) {
        if (times.length == 0 || times.length != values.length || times.length != curves.length) {
            throw new IllegalArgumentException("A track needs at least one key");
        }
        for (int i = 1; i < times.length; i++) {
            if (times[i] <= times[i - 1] || values[i].length != values[0].length) {
                throw new IllegalArgumentException("Keys must follow each other in time and have the same size, at " + times[i]);
            }
        }
        this.times = times;
        this.values = values;
        this.curves = curves;
    }

    /** One number of the track, at a time in ticks. Before the first and after the last key nothing moves. */
    public float at(double time, int which) {
        int i = Arrays.binarySearch(times, time);
        if (i >= 0) {
            return values[i][which];
        }
        i = -i - 1; // the first key after this time
        if (i == 0) {
            return values[0][which];
        }
        if (i == times.length) {
            return values[i - 1][which];
        }
        double t = curves[i].of((time - times[i - 1]) / (times[i] - times[i - 1]));
        return (float) (values[i - 1][which] + (values[i][which] - values[i - 1][which]) * t);
    }

    public double end() {
        return times[times.length - 1];
    }

    int size() {
        return values[0].length;
    }
}
