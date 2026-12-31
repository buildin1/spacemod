package dev.stellarindustries.core.flight;

import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.core.math.Vec;

/**
 * A place one can fly to.
 *
 * @param id           the id without the namespace
 * @param radius       in kilometres
 * @param orbit        height of the parking orbit in kilometres
 * @param atmosphere   0 for none, 1 for the air of Earth
 * @param otherInSky   where the body at the other end of the route stands in the sky when one is on the ground here
 */
public record Body(String id, double radius, double orbit, double atmosphere, Vec otherInSky) {
    public static final Body EARTH = new Body("earth", 6371, 400, 1, new Vec(0.35, 0.86, -0.37).normalize());
    /** The Moon always shows Earth the same side, so Earth never moves in its sky. */
    public static final Body MOON = new Body("moon", 1737.4, 100, 0, new Vec(-0.62, 0.62, 0.48).normalize());
    /** Kilometres between the centres of Earth and the Moon. */
    public static final double EARTH_MOON = 384_400;

    /**
     * How a body looks from far away. True size is what one sees near it; from very far it is drawn larger, up to 3.5 times,
     * because a true Earth over the Moon would be only a few pixels wide.
     *
     * @return {radius / distance, 1 - (radius / distance)^2}, the second computed without losing digits close to the ground
     */
    public double[] seen(double kilometresAbove) {
        double h = Math.max(kilometresAbove, 0), d = radius + h, r = radius / d;
        double larger = 1 + 2.5 * Ease.smooth(Ease.ramp(8, 60, d / radius));
        if (larger == 1) {
            return new double[]{r, h * (2 * radius + h) / (d * d)};
        }
        r *= larger;
        return new double[]{r, 1 - r * r};
    }

    public static Body byId(String id) {
        return id.equals("moon") ? MOON : EARTH;
    }
}
