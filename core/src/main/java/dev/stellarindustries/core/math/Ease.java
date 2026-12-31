package dev.stellarindustries.core.math;

/** Curves with no sudden start or stop. Every input is clamped to 0..1. */
public final class Ease {
    private Ease() {
    }

    public static double clamp01(double t) {
        return t < 0 ? 0 : Math.min(t, 1);
    }

    /** How far x has come on its way from a to b, 0..1. */
    public static double ramp(double a, double b, double x) {
        return clamp01((x - a) / (b - a));
    }

    /** Speed is zero at both ends. */
    public static double smooth(double t) {
        t = clamp01(t);
        return t * t * (3 - 2 * t);
    }

    /** Speed and acceleration are zero at both ends. */
    public static double smoother(double t) {
        t = clamp01(t);
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    /** Starts slowly. */
    public static double in(double t) {
        t = clamp01(t);
        return t * t;
    }

    /** Ends slowly. */
    public static double out(double t) {
        t = 1 - clamp01(t);
        return 1 - t * t;
    }

    /** Goes a little too far and comes back. */
    public static double back(double t) {
        t = clamp01(t) - 1;
        return 1 + t * t * (2.7 * t + 1.7);
    }

    /** Falls, and bounces twice. */
    public static double bounce(double t) {
        t = clamp01(t);
        if (t < 0.5) {
            return 4 * t * t;
        }
        if (t < 0.8) {
            t = (t - 0.65) / 0.15;
            return 0.88 + 0.12 * t * t;
        }
        t = (t - 0.9) / 0.1;
        return 0.97 + 0.03 * t * t;
    }

    public static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    /** Between two positive numbers of very different size, so that every tenth of the way multiplies by the same factor. */
    public static double geometric(double a, double b, double t) {
        return a * Math.pow(b / a, t);
    }
}
