package dev.stellarindustries.core.flight;

import dev.stellarindustries.core.math.Vec;

/**
 * A place one can fly to.
 *
 * @param id         the id without the namespace
 * @param radius     in kilometres
 * @param orbit      height of the parking orbit in kilometres
 * @param atmosphere 0 for none, 1 for the air of Earth
 */
public record Body(String id, double radius, double orbit, double atmosphere) {
    public static final Body EARTH = new Body("earth", FlightScript.EARTH_RADIUS, 409, 1);
    public static final Body MOON = new Body("moon", FlightScript.MOON_RADIUS, 232, 0);
    /** Kilometres between the centres of Earth and the Moon. */
    public static final double EARTH_MOON = 384_400;
    /** In truth Earth over the Moon would be only a few pixels wide, so there it is drawn this many times larger. */
    public static final double EARTH_OVER_MOON = 3.3;

    /**
     * Where the other body stands in the sky over the landing place; up is y, and every flight sets out along x. The Moon always shows
     * Earth the same side, so Earth never moves there. It is where the flights see it, or it would jump when one begins.
     */
    public Vec otherInSky() {
        return this == MOON ? FROM_MOON : FROM_EARTH;
    }

    private static final Vec FROM_MOON = other(FlightScript.OUT, FlightScript.OUT.length), FROM_EARTH = other(FlightScript.OUT, 0);

    private static Vec other(FlightScript s, double t) {
        FlightScript.Moment m = s.sample(t);
        double x = m.nearEarth ? s.moonX : s.earthX, y = m.nearEarth ? s.moonY : s.earthY;
        return new Film.Frame(s, m).game(new Vec(x - m.x, y - m.y, 0)).normalize();
    }

    public static Body byId(String id) {
        return id.equals("moon") ? MOON : EARTH;
    }
}
