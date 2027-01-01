package dev.stellarindustries.core.math;

import java.util.function.DoubleUnaryOperator;

/** Curves through given points. None of them ever swings past a point, so nothing grows, shrinks or turns the wrong way for a moment. */
public final class Curve {
    private Curve() {
    }

    /** Through all points {time, value}, with the given slopes at both ends; goes on straight outside. NaN takes the slope of the first or last piece. */
    public static DoubleUnaryOperator through(double startSlope, double endSlope, double[]... keys) {
        int n = keys.length;
        double[] x = new double[n], y = new double[n], d = new double[n - 1], m = new double[n];
        for (int i = 0; i < n; i++) {
            x[i] = keys[i][0];
            y[i] = keys[i][1];
        }
        for (int i = 0; i < n - 1; i++) {
            d[i] = (y[i + 1] - y[i]) / (x[i + 1] - x[i]);
        }
        for (int i = 1; i < n - 1; i++) {
            m[i] = d[i - 1] * d[i] <= 0 ? 0 : 2 * d[i - 1] * d[i] / (d[i - 1] + d[i]);
        }
        m[0] = Double.isNaN(startSlope) ? d[0] : startSlope;
        m[n - 1] = Double.isNaN(endSlope) ? d[n - 2] : endSlope;
        return t -> {
            if (t <= x[0]) {
                return y[0] + (t - x[0]) * m[0];
            }
            if (t >= x[n - 1]) {
                return y[n - 1] + (t - x[n - 1]) * m[n - 1];
            }
            int i = 0;
            while (t > x[i + 1]) {
                i++;
            }
            double h = x[i + 1] - x[i], q = (t - x[i]) / h, a = q * q, b = a * q;
            return y[i] * (2 * b - 3 * a + 1) + h * m[i] * (b - 2 * a + q) + y[i + 1] * (3 * a - 2 * b) + h * m[i + 1] * (b - a);
        };
    }

    /** At rest before the first and after the last point. */
    public static DoubleUnaryOperator resting(double[]... keys) {
        DoubleUnaryOperator f = through(0, 0, keys);
        double[] a = keys[0], b = keys[keys.length - 1];
        return t -> t <= a[0] ? a[1] : t >= b[0] ? b[1] : f.applyAsDouble(t);
    }

    /** The same for numbers that span many powers of ten. {@code plus} keeps zero within reach. */
    public static DoubleUnaryOperator restingGeometric(double plus, double[]... keys) {
        double[][] logs = new double[keys.length][];
        for (int i = 0; i < keys.length; i++) {
            logs[i] = new double[]{keys[i][0], Math.log(keys[i][1] + plus)};
        }
        DoubleUnaryOperator f = through(0, 0, logs);
        double[] a = keys[0], b = keys[keys.length - 1];
        return t -> t <= a[0] ? a[1] : t >= b[0] ? b[1] : Math.exp(f.applyAsDouble(t)) - plus;
    }

    /** From point to point, resting at each. */
    public static DoubleUnaryOperator steps(double[]... keys) {
        return t -> {
            if (t <= keys[0][0]) {
                return keys[0][1];
            }
            for (int i = 1; i < keys.length; i++) {
                if (t <= keys[i][0]) {
                    double q = (t - keys[i - 1][0]) / (keys[i][0] - keys[i - 1][0]);
                    return keys[i - 1][1] + (keys[i][1] - keys[i - 1][1]) * q * q * (3 - 2 * q);
                }
            }
            return keys[keys.length - 1][1];
        };
    }

    /** Takes the corners out of a row of numbers, {@code width} on each side. */
    public static double[] soften(double[] a, int width) {
        int n = a.length;
        double[] out = new double[n];
        for (int i = 0; i < n; i++) {
            int r = Math.min(width, Math.min(i, n - 1 - i));
            double sum = 0, weight = 0;
            for (int j = -r; j <= r; j++) {
                double k = 1 + Math.cos(Math.PI * j / (r + 1));
                sum += a[i + j] * k;
                weight += k;
            }
            out[i] = sum / weight;
        }
        return out;
    }
}
