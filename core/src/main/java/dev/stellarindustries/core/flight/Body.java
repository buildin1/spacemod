package dev.stellarindustries.core.flight;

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

    public static Body byId(String id) {
        return id.equals("moon") ? MOON : EARTH;
    }
}
