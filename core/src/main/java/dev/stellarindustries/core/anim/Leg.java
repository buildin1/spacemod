package dev.stellarindustries.core.anim;

/** A leg of two parts that always finds the place where its foot stands. */
public final class Leg {
    private Leg() {
    }

    /**
     * The turns that bring the end of a leg to a place. The leg points straight out to its side in the file and its knee goes up.
     *
     * @param side 1 for a leg on the right (towards +x), -1 for one on the left
     * @param x    from the hip to the foot, and {@code y} and {@code z} likewise
     * @return the turn of the hip around y, of the upper part around z and of the lower part around z, in degrees
     */
    public static float[] reach(int side, double x, double y, double z, double offset, double upper, double lower) {
        double turn = Math.atan2(-z * side, x * side), out = Math.max(1, Math.hypot(x, z) - offset);
        double far = Math.clamp(Math.hypot(out, y), Math.abs(upper - lower) + 0.5, upper + lower - 0.5);
        double down = Math.atan2(y, out);
        double hip = Math.acos(Math.clamp((upper * upper + far * far - lower * lower) / (2 * upper * far), -1, 1)), knee = Math.acos(Math.clamp((upper * upper + lower * lower - far * far) / (2 * upper * lower), -1, 1));
        return new float[]{(float) Math.toDegrees(turn), (float) (Math.toDegrees(down + hip) * side), (float) ((Math.toDegrees(knee) - 180) * side)};
    }

    /** Where the foot is after these turns, from the hip: the other way round, for tests. */
    public static double[] foot(int side, float[] turns, double offset, double upper, double lower) {
        double a = Math.toRadians(turns[1] * side), b = a + Math.toRadians(turns[2] * side), h = Math.toRadians(turns[0]);
        double out = offset + upper * Math.cos(a) + lower * Math.cos(b);
        return new double[]{side * out * Math.cos(h), upper * Math.sin(a) + lower * Math.sin(b), -side * out * Math.sin(h)};
    }
}
