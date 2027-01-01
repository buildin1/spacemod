package dev.stellarindustries.core.flight;

import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.core.math.Vec;

/** What the sky shader is told about one picture. The order of the numbers is that of space_sky.fsh. */
public final class Sky {
    public static final int VECTORS = 26;
    private static final int UP = 0, EAST = 2, PLACE = 4, OFF = 6, SUN = 18, AIR = 19, HAZE = 20, LOOK = 21, NEAR = 22, STARS = 23, LAND = 24, CHART = 25;
    public final float[] values = new float[VECTORS * 4];

    /**
     * @param eye    from the middle of the ship to the eye, in the game's axes
     * @param larger how many times larger than in truth Earth is drawn over the Moon
     */
    public void look(Film.Frame f, Light light, Vec eye, double larger) {
        FlightScript.Moment m = f.now;
        FlightScript s = f.script;
        double site = m.site;
        Vec up = f.game(f.up), east = f.game(FlightScript.dir(m.angle + Math.PI / 2));
        double over = m.height + Film.Frame.MIDDLE + eye.dot(up), beside = m.over + m.drift * m.radius * 1000 + eye.dot(east);
        for (int b = 0; b < 2; b++) {
            boolean earth = b == 0, near = earth == m.nearEarth;
            double radius = (earth ? Body.EARTH : Body.MOON).radius() * 1000, angle, height;
            if (near) {
                angle = m.angle + eye.dot(east) / (radius + m.height);
                height = Math.max(over, .25) / radius;
            } else {
                double dx = m.x - (earth ? s.earthX : s.moonX), dy = m.y - (earth ? s.earthY : s.moonY);
                angle = Math.atan2(dy, dx);
                height = Math.hypot(dx, dy) * 1000 / radius;
                height = height / (earth ? 1 + (larger - 1) * Ease.ramp(2, 8, height) : 1) - 1;
            }
            put(UP + b, f.game(FlightScript.dir(angle)), height);
            put(EAST + b, f.game(FlightScript.dir(angle + Math.PI / 2)), near ? eye.z() : 0);
            double map = angle - (earth ? s.earthSpin : s.moonSpin) + (near ? m.drift : 0);
            put(PLACE + b, Math.cos(map), Math.sin(map), 0, 0);
            double from = near ? beside : (map - (earth ? FlightScript.EARTH_SITE : FlightScript.MOON_SITE)) * radius;
            for (int j = 0; j < 24; j++) {
                double c = from / Math.scalb(1.0, j);
                values[(OFF + b * 6) * 4 + j] = (float) (c - Math.floor(c / 4096) * 4096);
            }
        }
        put(SUN, light.sun, 1);
        put(AIR, light.skyTop[0], light.skyTop[1], light.skyTop[2], light.air);
        put(HAZE, light.skyEdge[0], light.skyEdge[1], light.skyEdge[2], 0);
        put(LOOK, 1, 0, .001, m.nearEarth ? 0 : 1);
        put(NEAR, light.haze, beside, m.nearEarth ? Ease.smooth(Ease.ramp(9000, 24000, m.height)) : 1, 1 - Ease.smooth(m.nearEarth ? Ease.ramp(16000, 42000, m.height) : Ease.ramp(2500, 14000, m.height)));
        double turned = site - s.moonSite; // over the Moon the stars stand still, on the way there and back
        put(STARS, Math.cos(turned), -Math.sin(turned), 1, 1);
        chart(false, 0, 0);
        land(.44, .575, .255, 1);
        if (!m.nearEarth) {
            land(.615, .612, .603, 0);
        }
    }

    /** @param pixel the angle one pixel covers */
    public void screen(double opacity, double seconds, double pixel) {
        int i = LOOK * 4;
        values[i] = (float) opacity;
        values[i + 1] = (float) seconds;
        values[i + 2] = (float) pixel;
    }

    /** Colours of the game's own sky, so that one passes into the other. */
    public void air(double[] above, double[] edge, double share) {
        for (int i = 0; i < 3; i++) {
            values[AIR * 4 + i] = (float) Ease.lerp(values[AIR * 4 + i], above[i], share);
            values[HAZE * 4 + i] = (float) Ease.lerp(values[HAZE * 4 + i], edge[i], share);
        }
    }

    /** Within so many metres of the landing place the ground has the colour of the haze in which the real ground ends. */
    public void cover(double r, double g, double b, double share, double metres) {
        put(HAZE, r, g, b, share);
        values[STARS * 4 + 3] = (float) metres;
    }

    /** Whether there is a picture of the real land, and how far the landing place is from its middle. See {@link dev.stellarindustries.core.world.ChartPlan}. */
    public void chart(boolean there, double east, double south) {
        boolean moon = values[LOOK * 4 + 3] > .5;
        put(CHART, there ? 1 : 0, moon ? dev.stellarindustries.core.world.ChartPlan.MOON_STEP : dev.stellarindustries.core.world.ChartPlan.EARTH_STEP, east, south);
    }

    public void land(double r, double g, double b, double woods) {
        put(LAND, r, g, b, woods);
    }

    private void put(int i, Vec v, double w) {
        put(i, v.x(), v.y(), v.z(), w);
    }

    private void put(int i, double x, double y, double z, double w) {
        values[i * 4] = (float) x;
        values[i * 4 + 1] = (float) y;
        values[i * 4 + 2] = (float) z;
        values[i * 4 + 3] = (float) w;
    }
}
