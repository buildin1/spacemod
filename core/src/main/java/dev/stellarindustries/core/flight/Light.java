package dev.stellarindustries.core.flight;

import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.core.math.Vec;

/** The light at one moment of a flight: where the Sun stands and what stands before it, the air, and what the ground and the engine send back. */
public final class Light {
    /** All directions are in the game's axes, see {@link Film.Frame#game}. */
    public final Vec sun, up, bounceFrom;
    /** Colours, which may be brighter than 1. */
    public final double[] sunlight, above, below, bounce, engine, skyTop, skyEdge;
    /** Density of the air, 0..1; how much day it is below; haze for each metre of sight; 0 in the shadow of a body. */
    public final double air, day, haze, lit;
    private final Vec engineAt;

    /**
     * @param sunAngle the angle of the direction to the Sun in the plane of the flight
     * @param eye      blocks from the ground to the eye
     * @param time     seconds, for what flickers
     */
    public Light(Film.Frame f, double sunAngle, double eye, double time) {
        FlightScript.Moment m = f.now;
        FlightScript s = f.script;
        boolean earth = m.nearEarth;
        double h = m.height;
        sun = f.game(FlightScript.dir(sunAngle));
        up = f.game(f.up);
        double rise = up.dot(sun);
        air = earth ? Math.exp(-Math.max(eye, 0) / 13000) : 0;
        day = s(-.12, .25, rise);
        double low = 1 - s(.15, .6, rise);
        skyTop = mix(c(.02, .03, .07), mix(c(.36, .58, .98), c(.34, .5, .84), low * .6), day);
        skyEdge = mix(c(.05, .06, .11), mix(c(.74, .84, .97), c(.93, .83, .74), low * .5), day);
        double e = Math.max(eye, 1);
        haze = earth ? 8000 / e * (1 - Math.exp(-e / 8000)) / 40000 + 320 / e * (1 - Math.exp(-e / 320)) / 2600 : 0;
        double sx = Math.cos(sunAngle), sy = Math.sin(sunAngle);
        lit = shade(m, s.earthX, s.earthY, FlightScript.EARTH_RADIUS, sx, sy) * shade(m, s.moonX, s.moonY, FlightScript.MOON_RADIUS, sx, sy)
                * (earth && h < 2e5 ? Math.max(day, s(0, 2e5, h)) : 1);
        double warm = earth ? low * air : 0;
        sunlight = scale(mix(mix(c(1.75, 1.7, 1.6), c(1.15, 1.12, 1.06), earth ? air : .95 * (1 - s(3000, 90000, h))), c(1.45, 1.2, .9), warm), lit);
        // light from the bodies
        double ex = s.earthX - m.x, ey = s.earthY - m.y, mx = s.moonX - m.x, my = s.moonY - m.y, le = Math.hypot(ex, ey), lm = Math.hypot(mx, my);
        double ge = Math.pow(Math.min(1, FlightScript.EARTH_RADIUS / le), 2) * Math.pow(Ease.clamp01(.5 - (ex * sx + ey * sy) / le * .5), 1.5);
        double gm = Math.pow(Math.min(1, FlightScript.MOON_RADIUS / lm), 2) * Math.pow(Ease.clamp01(.5 - (mx * sx + my * sy) / lm * .5), 1.5);
        boolean byEarth = ge > gm;
        double[] b = scale(byEarth ? c(.34, .5, .78) : c(.6, .58, .55), Math.max(byEarth ? ge : gm, 0) * (1 - air) * .95);
        Vec from = byEarth ? new Vec(ex / le, ey / le, 0) : new Vec(mx / lm, my / lm, 0);
        if (b[0] <= .1) {
            b = scale(c(.11, .12, .14), 1 - air);
            from = new Vec(mx / lm, my / lm, 0);
        }
        bounce = b;
        bounceFrom = f.game(from);
        if (!earth && h < 3000) {
            above = c(.24, .24, .25);
            below = scale(c(.40, .395, .38), lit * .85);
        } else {
            above = mix(c(.25, .28, .37), scale(c(.46, .52, .62), .2 + .8 * day), air);
            below = mix(c(.13, .15, .20), scale(c(.38, .38, .33), .2 + .8 * day), air);
        }
        double flicker = .9 + .1 * Math.sin(time * 61) * Math.sin(time * 37);
        engine = scale(c(1.0, .56, .24), m.thrust * 2.6 * flicker);
        if (m.fire > .01) {
            engine[0] += 7 * m.fire * flicker;
            engine[1] += 2.7 * m.fire * flicker;
            engine[2] += .9 * m.fire * flicker;
        }
        engineAt = f.game(f.nose).scale(-4.9);
    }

    /** Blocks from the middle of the ship to where its engine shines from. */
    public Vec engineAt() {
        return engineAt;
    }

    /** What falls on a side of something solid. n is its direction in the game's axes, x y z where it is, from the middle of the ship. */
    public void on(double[] out, double nx, double ny, double nz, double x, double y, double z) {
        double d = Math.max(0, nx * sun.x() + ny * sun.y() + nz * sun.z()), k = (nx * up.x() + ny * up.y() + nz * up.z()) * .5 + .5;
        double r = Math.max(0, nx * bounceFrom.x() + ny * bounceFrom.y() + nz * bounceFrom.z());
        double ex = engineAt.x() - x, ey = engineAt.y() - y, ez = engineAt.z() - z, l = Math.sqrt(ex * ex + ey * ey + ez * ez) + 1e-6;
        double g = (Math.max(0, (nx * ex + ny * ey + nz * ez) / l) * .85 + .15) / (1 + l * l * .045);
        for (int i = 0; i < 3; i++) {
            out[i] = sunlight[i] * d + below[i] + (above[i] - below[i]) * k + bounce[i] * r + engine[i] * g;
        }
    }

    /** The same for a small cube of smoke, dust or ice, which lets some light through. */
    public void onSmall(double[] out, double nx, double ny, double nz, double x, double y, double z) {
        double d = Math.max(0, nx * sun.x() + ny * sun.y() + nz * sun.z()) * .6 + .12, k = (nx * up.x() + ny * up.y() + nz * up.z()) * .5 + .5;
        double ex = engineAt.x() - x, ey = engineAt.y() - y, ez = engineAt.z() - z, l = Math.sqrt(ex * ex + ey * ey + ez * ez) + 1e-6;
        double g = (Math.max(0, (nx * ex + ny * ey + nz * ez) / l) * .7 + .3) / (1 + l * l * .09);
        for (int i = 0; i < 3; i++) {
            out[i] = sunlight[i] * d + below[i] + (above[i] - below[i]) * k + Math.min(engine[i] * g, i == 0 ? .75 : i == 1 ? .42 : .2);
        }
    }

    /** What is too bright does not end at a hard white. */
    public static double soft(double x) {
        return Math.min(x, .72) + .24 * (1 - Math.exp(-Math.max(x - .72, 0) / .45));
    }

    private static double shade(FlightScript.Moment m, double bx, double by, double radius, double sx, double sy) {
        double dx = m.x - bx, dy = m.y - by;
        return dx * sx + dy * sy > 0 ? 1 : s(radius * .985, radius * 1.03, Math.abs(dx * sy - dy * sx));
    }

    private static double s(double a, double b, double x) {
        return Ease.smooth(Ease.ramp(a, b, x));
    }

    private static double[] c(double r, double g, double b) {
        return new double[]{r, g, b};
    }

    static double[] mix(double[] a, double[] b, double k) {
        return new double[]{a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k};
    }

    private static double[] scale(double[] a, double k) {
        return new double[]{a[0] * k, a[1] * k, a[2] * k};
    }
}
