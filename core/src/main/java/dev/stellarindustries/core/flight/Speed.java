package dev.stellarindustries.core.flight;

import dev.stellarindustries.core.math.Ease;

/**
 * How fast a ship would really go where it is, in kilometres a second. The flight on the screen is much shorter than a real one, so
 * this cannot be measured on it; it follows from the height and from which engine burns are over.
 */
public final class Speed {
    /** Gravity of the two bodies, in km³/s². */
    private static final double EARTH = 398_600, MOON = 4_903;
    /** Half the length of the long way, and how much faster than it must one comes to the Moon. */
    private static final double TRANSFER = 195_000, PASSING = -5_000;

    private Speed() {
    }

    private static double burnt(FlightScript s, String scene, double t) {
        for (FlightScript.Scene c : s.scenes()) {
            if (c.id().equals(scene)) {
                return Ease.smooth(Ease.ramp(c.start(), c.end(), t));
            }
        }
        return 0;
    }

    public static double at(FlightScript s, FlightScript.Moment m) {
        if (m.atStation && Math.hypot(m.along, m.rise) < 20_000) { // here it only matters how fast one comes closer
            FlightScript.Moment a = s.sample(m.t - .05), c = s.sample(m.t + .05);
            return Math.min(Math.hypot(a.along - c.along, a.rise - c.rise) / 100, around(s, m));
        }
        return around(s, m);
    }

    private static double around(FlightScript s, FlightScript.Moment m) {
        Body b = m.nearEarth ? Body.EARTH : Body.MOON;
        double km = Math.max(0, m.height / 1000), r = b.radius() + km, free, slow;
        if (m.nearEarth) {
            free = s.hop ? 0 : s.out ? burnt(s, "to_the_moon", m.t) : 1;
            slow = s.out || s.up ? Math.sqrt(Ease.clamp01(km / b.orbit())) : Math.pow(Ease.clamp01(km / 110), 0.7);
        } else {
            free = s.hop ? 0 : s.out ? 1 - burnt(s, "braking", m.t) : burnt(s, "to_earth", m.t);
            slow = Math.sqrt(Ease.clamp01(km / b.orbit()));
        }
        double a = Ease.lerp(1 / r, 1 / (m.nearEarth ? TRANSFER : PASSING), free);
        return Math.sqrt(Math.max(0, (m.nearEarth ? EARTH : MOON) * (2 / r - a))) * slow;
    }
}
