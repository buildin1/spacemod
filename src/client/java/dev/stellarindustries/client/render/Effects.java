package dev.stellarindustries.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.stellarindustries.core.flight.Film;
import dev.stellarindustries.core.flight.FlightScript;
import dev.stellarindustries.core.flight.Light;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.core.math.Vec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.world.phys.Vec3;

/**
 * Flames, smoke, dust, ice, sparks and the fire of coming down, all made of small cubes and square shells. Everything is a function of
 * the second of the flight, so it looks the same for everybody who watches, and nothing has to be remembered from one picture to the next.
 */
final class Effects {
    /** Numbers that only look like chance. */
    private static final float[] CHANCE = new float[8192];

    static {
        java.util.Random r = new java.util.Random(99);
        for (int i = 0; i < CHANCE.length; i++) {
            CHANCE[i] = r.nextFloat();
        }
    }

    /** One picture's worth of cubes: where from the camera, how large, colour, how solid, how turned. */
    private static final class Cubes {
        float[] v = new float[9 * 1024];
        int n;

        void put(double x, double y, double z, double size, double r, double g, double b, double solid, double turned) {
            if (solid <= .01 || size <= .001) {
                return;
            }
            if ((n + 1) * 9 > v.length) {
                v = java.util.Arrays.copyOf(v, v.length * 2);
            }
            int i = n++ * 9;
            v[i] = (float) x;
            v[i + 1] = (float) y;
            v[i + 2] = (float) z;
            v[i + 3] = (float) size;
            v[i + 4] = (float) r;
            v[i + 5] = (float) g;
            v[i + 6] = (float) b;
            v[i + 7] = (float) solid;
            v[i + 8] = (float) turned;
        }
    }

    private final Film.Frame f;
    private final FlightScript s;
    private final FlightScript.Moment m;
    private final double t;
    /** From the camera to the middle of the ship. */
    private final Vec ship;
    private final Vec nose, left, right, way, above, side, ground;
    /** Solid ones that the Sun shines on, ones to see through, and ones that are light themselves. */
    private final Cubes solid = new Cubes(), thin = new Cubes(), bright = new Cubes();
    private final boolean few;

    private Effects(Film.Frame f, Vec ship) {
        this.f = f;
        s = f.script;
        m = f.now;
        t = m.t;
        this.ship = ship;
        nose = f.game(f.nose);
        left = f.game(f.left);
        right = f.game(f.right);
        way = f.game(f.forward);
        above = f.game(f.above);
        side = new Vec(0, 0, 1);
        ground = f.game(f.ground);
        few = Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL;
    }

    /** @param at from the camera to the middle of the ship */
    static void submit(SubmitNodeCollector out, Film.Frame f, Light by, Vec3 at, double inside) {
        if (f.now.t <= f.script.start) {
            return;
        }
        Effects e = new Effects(f, new Vec(at.x, at.y, at.z));
        e.ground();
        e.column();
        e.ice();
        e.space();
        e.sparks();
        e.jets();
        e.station();
        e.fire();
        if (inside > .5) {
            e.cabin();
        }
        PoseStack none = new PoseStack();
        Vec ship = e.ship;
        draw(out, none, Kinds.CUBES, e.solid, by, ship, inside);
        draw(out, none, Kinds.vapour(), e.thin, by, ship, inside);
        draw(out, none, Kinds.GLOW, e.bright, null, ship, inside);
        if (inside < .6) {
            out.submitCustomGeometry(none, Kinds.GLOW, (entry, buffer) -> e.flames(new Shells(entry, buffer, ship), by));
        }
    }

    private static double chance(int i, int k) {
        return CHANCE[i * 7 + k * 1013 & 8191];
    }

    private static double s(double a, double b, double x) {
        return Ease.smooth(Ease.ramp(a, b, x));
    }

    // ---- cubes -----------------------------------------------------------------------------------------------

    private static void draw(SubmitNodeCollector out, PoseStack none, net.minecraft.client.renderer.rendertype.RenderType kind, Cubes all, Light by, Vec ship, double inside) {
        if (all.n > 0) {
            out.submitCustomGeometry(none, kind, (entry, buffer) -> {
                double[] light = new double[3];
                for (int i = 0; i < all.n; i++) {
                    cube(entry, buffer, all.v, i * 9, by, ship, inside, light);
                }
            });
        }
    }

    private static final int[][] AXES = {{1, 2, 0}, {2, 0, 1}, {0, 1, 2}};

    private static void cube(PoseStack.Pose entry, VertexConsumer buffer, float[] v, int i, Light by, Vec ship, double inside, double[] light) {
        double x = v[i], y = v[i + 1], z = v[i + 2], size = v[i + 3], solid = v[i + 7], turned = v[i + 8], far = Math.sqrt(x * x + y * y + z * z);
        // nothing large may stand right in front of the eye
        if (inside > .5 && size > .06 && far < 5) {
            return;
        } else if (solid >= 1 && by != null && size > .09) {
            size *= s(4, 12, far);
        } else if (size > .09 && far < 7.5 && inside < .5) {
            size *= s(2.5, 7.5, far);
        }
        if (size < .002) {
            return;
        }
        double h = size / 2;
        double[][] a = {{1, 0, 0}, {0, 1, 0}, {0, 0, 1}};
        if (turned != 0) {
            double p = turned, q = turned * 1.7, cp = Math.cos(p), sp = Math.sin(p), cq = Math.cos(q), sq = Math.sin(q);
            a[0] = new double[]{cq, sp * sq, -cp * sq};
            a[1] = new double[]{0, cp, sp};
            a[2] = new double[]{sq, -sp * cq, cp * cq};
        }
        for (int[] k : AXES) {
            double[] u = a[k[0]], w = a[k[1]], n = a[k[2]];
            double d = n[0] * x + n[1] * y + n[2] * z, sign = d > 0 ? -1 : 1;
            if (Math.abs(d) <= h) { // seen exactly from the side
                continue;
            }
            double nx = n[0] * sign, ny = n[1] * sign, nz = n[2] * sign, r = v[i + 4], g = v[i + 5], b = v[i + 6];
            if (by != null) {
                by.onSmall(light, nx, ny, nz, x - ship.x(), y - ship.y(), z - ship.z());
                r = Light.soft(r * light[0]);
                g = Light.soft(g * light[1]);
                b = Light.soft(b * light[2]);
            }
            float fr = (float) Math.min(1, r), fg = (float) Math.min(1, g), fb = (float) Math.min(1, b), fa = (float) Math.min(1, solid);
            double cx = x + nx * h, cy = y + ny * h, cz = z + nz * h;
            for (int c = 0; c < 4; c++) {
                double p = (c == 0 || c == 3 ? -h : h), q = (c < 2 ? -h : h) * sign;
                buffer.addVertex(entry, (float) (cx + u[0] * p + w[0] * q), (float) (cy + u[1] * p + w[1] * q), (float) (cz + u[2] * p + w[2] * q)).setColor(fr, fg, fb, fa);
            }
        }
    }

    private interface Puff {
        void at(int i, double born, double age);
    }

    /** Things that come into being at an even rate. Those that still live at this moment are asked for one after the other. */
    private void stream(double from, double to, double rate, double life, Puff what) {
        int a = (int) Math.max(0, Math.ceil((t - life - from) * rate)), b = (int) Math.floor((Math.min(t, to) - from) * rate);
        for (int i = a; i <= b; i++) {
            what.at(i, from + i / rate, t - from - i / rate);
        }
    }

    private void put(Cubes to, Vec at, double size, double r, double g, double b, double solid, double turned) {
        to.put(ship.x() + at.x(), ship.y() + at.y(), ship.z() + at.z(), size, r, g, b, solid, turned);
    }

    private void onGround(Cubes to, double x, double y, double z, double size, double r, double g, double b, double solid, double turned) {
        to.put(ship.x() + ground.x() + x, ship.y() + ground.y() + y, ship.z() + ground.z() + z, size, r, g, b, solid, turned);
    }

    /** Clouds of smoke on Earth, dust that flies far and flat on the Moon. */
    private void ground() {
        if (m.height > 1500) {
            return;
        }
        if (m.nearEarth) {
            stream(s.out ? 2 : 113.5, s.out ? 11.5 : 122.1, few ? 40 : 74, 6.3, (i, born, age) -> {
                double k = Ease.clamp01(1 - s.height(born) / 34) * Math.min(1, s.thrust(born) * 1.3);
                if (k < .05 || chance(i, 9) > k + .25) {
                    return;
                }
                double to = (s.out ? .96 : 1.15) + (i % 2 == 1 ? Math.PI : 0) + (chance(i, 1) + chance(i, 7) - 1) * 1.7, v = (5 + 11 * chance(i, 2)) * (.4 + .6 * k);
                double r = 1.6 + v * (1 - Math.exp(-age * .8)) / .8, cx = Math.cos(to) * r, cz = Math.sin(to) * r, big = (.75 + .55 * chance(i, 5)) * Math.min(1, .35 + age * .9) * (1 + age * .10);
                double y = .2 + age * (.28 + .75 * chance(i, 3)) + big * .5, warm = Math.exp(-age * 2.2) * k;
                // one puff is one large, four middle and eight small cubes; it does not fade but shrinks
                for (int j = 0; j < (few ? 5 : 13); j++) {
                    int h = i * 13 + j, kind = j == 0 ? 0 : j < 5 ? 1 : 2;
                    double a = chance(h, 11) * 6.283, off = (kind == 0 ? .12 : kind == 1 ? .95 : 1.35) * (.6 + .4 * chance(h, 13)), oy = kind == 0 ? .1 : (chance(h, 12) - .32) * 1.35;
                    double end = (kind == 0 ? 6.2 : kind == 1 ? 5.2 : 4) - 1.4 * chance(h, 14), g = age / end;
                    if (g >= 1) {
                        continue;
                    }
                    double size = big * (kind == 0 ? 1.25 : kind == 1 ? .78 : .40) * (.75 + .35 * chance(h, 15)) * Math.min(1, age * 5) * Math.sqrt(1 - g * g * g);
                    double c = .72 + .06 * chance(h, 16) + .16 * Ease.clamp01(oy * .7 + .35);
                    onGround(solid, cx + Math.cos(a) * off * big, Math.max(y + oy * big, size * .5), cz + Math.sin(a) * off * big, size, c + .25 * warm, c * .985 + .05 * warm, c * .965 - .08 * warm, 1, 0);
                }
            });
        } else if (m.height < 400) {
            stream(s.out ? 134.5 : 1.2, s.out ? 148 : 9, few ? 90 : 190, 2.6, (i, born, age) -> {
                double k = Ease.clamp01(1 - s.height(born) / 46) * Math.min(1, s.thrust(born) * 2);
                if (k < .04 || chance(i, 9) > k) {
                    return;
                }
                double to = chance(i, 1) * 6.283, v = (13 + 20 * chance(i, 2)) * (.45 + .55 * k), up = v * (.03 + .17 * chance(i, 3) * chance(i, 4)), y = up * age - .8 * age * age; // there is no air to stop it
                if (y < -.05) {
                    return;
                }
                double r = 1 + 2.2 * chance(i, 7) + v * age, c = .66 + .14 * chance(i, 6);
                onGround(solid, Math.cos(to) * r, y + .1, Math.sin(to) * r, .1 + .26 * chance(i, 5), c * 1.1, c * 1.1, c * 1.06, 1, i);
            });
        }
    }

    /** What the ship leaves behind it in the air. */
    private void column() {
        if (!s.out || !m.nearEarth || t <= 6 || t >= 34) {
            return;
        }
        stream(6, 27.5, few ? 16 : 34, 11, (i, born, age) -> { // it stays over the ground it came from
            FlightScript.Moment q = s.sample(born);
            double back = 4 + 5 * age / (age + .6), d = .7 + age * .42;
            double site = s.earthSite, nx = Math.sin(q.nose - site), ny = Math.cos(q.nose - site);
            Vec p = new Vec(q.along - m.along - nx * back, q.height - m.height - ny * back, 0);
            for (int j = 0; j < (few ? 4 : 9); j++) {
                int h = i * 9 + j;
                double g = age / (5 + 6 * chance(h, 24));
                if (g < 1) {
                    double c = .78 + .18 * chance(h, 26), size = (.4 + .6 * chance(h, 21)) * (1 + age * .12) * Math.min(1, age * 3) * Math.sqrt(1 - g * g) * (1 - s(25, 29, t));
                    put(solid, p.add(new Vec((chance(h, 22) - .5) * d * 2, (chance(h, 23) - .5) * d * 2, (chance(h, 25) - .5) * d * 2)), size, c, c, c, 1, 0);
                }
            }
        });
    }

    /** Ice that is shaken off at the start. */
    private void ice() {
        if (!s.out || t <= 2 || t >= 16) {
            return;
        }
        stream(2, 13, 24, 2.6, (i, born, age) -> {
            double a = chance(i, 1) * 6.283, x = Math.cos(a), z = Math.sin(a);
            Vec p = left.scale(x * 1.15).add(nose.scale(-1 + 4 * chance(i, 2))).add(right.scale(z * 1.15));
            put(solid, p.add(new Vec(x * age * .8, -4.2 * age * age - 1.5 * age, z * age * .8)), .07 + .13 * chance(i, 3), .9, .97, 1, 1, i + age * 3);
        });
    }

    private static final double[][] DRIFT = new double[FlightScript.Way.values().length][];

    /** How far the ice in space has gone past the ship. It goes faster while the engine pushes, so that one can see it. */
    private static double drift(FlightScript s, double t) {
        double[] d = DRIFT[s.way.ordinal()];
        if (d == null) {
            d = new double[(int) (s.length * 30) + 2];
            for (int i = 1; i < d.length; i++) {
                FlightScript.Moment o = s.sample(i / 30.0);
                d[i] = d[i - 1] + (1.3 + o.thrust * 34 * (o.flip > .5 ? -.55 : 1)) / 30;
            }
            DRIFT[s.way.ordinal()] = d;
        }
        double q = Math.clamp(t * 30, 0, d.length - 1.001);
        int i = (int) q;
        return d[i] + (d[i + 1] - d[i]) * (q - i);
    }

    private void space() {
        double here = s.out ? s(31, 35, t) * (1 - s(122, 127, t)) : s(16, 20, t) * (1 - s(80, 84, t));
        if (s.hop) { // none of it flies past while the ship creeps up to a deck or away from it
            here = m.atStation ? s(40, 600, Math.hypot(m.along, m.rise)) * (s.up ? s.out ? s(31, 35, t) : s(16, 20, t) : 1) : s.up ? s.out ? s(31, 35, t) : s(16, 20, t) : here;
        }
        if (here <= 0) {
            return;
        }
        double length = 64, d = drift(s, t), fast = Ease.clamp01(m.thrust * 1.4);
        for (int i = 0; i < (few ? 50 : 130); i++) {
            double q = chance(i, 1) * length - d * (.8 + .4 * chance(i, 2));
            q -= Math.floor(q / length) * length + length * .5;
            double r = 2.6 + 17 * Math.pow(chance(i, 3), .8), a = chance(i, 4) * 6.283, edge = s(0, 8, length * .5 - Math.abs(q)), size = (.035 + .075 * chance(i, 5)) * edge * here;
            Vec p = way.scale(q).add(above.scale(Math.cos(a) * r)).add(side.scale(Math.sin(a) * r));
            double turned = i + t * (chance(i, 6) - .5) * 2;
            put(solid, p, size, .82, .92, 1, 1, turned);
            put(bright, p, size, .82, .92, 1, .4, turned); // it can be seen in the dark too
            if (fast > .05) {
                for (int k = 1; k < 4; k++) {
                    put(bright, p.add(way.scale(k * size * 2.2 * fast)), size * (1 - k * .2), .45, .55, .65, .5 * fast, i);
                }
            }
        }
    }

    private void sparks() {
        if (m.thrust <= .05 || m.nearEarth && m.height < 3) {
            return;
        }
        Vec back = nose.scale(-1);
        for (int i = 0; i < 26; i++) {
            double ph = (t * (1.2 + chance(i, 1)) + chance(i, 2)) % 1, a = chance(i, 3) * 6.283, off = 1.2 * chance(i, 4) * ph;
            put(bright, back.scale(4.4 + ph * (9 + 12 * m.thrust)).add(left.scale(Math.cos(a) * off)).add(right.scale(Math.sin(a) * off)), .09 * (1 - ph), 1, .62, .2, m.thrust, i);
        }
    }

    private double jet() {
        return m.jets == 0 ? 0 : Math.sin(Ease.clamp01(m.jets > 0 ? (t - s.flipAt) / 1.5 : (t - s.flipAt - 4.5) / 1.5) * Math.PI);
    }

    /** Across the nose, towards where the ship turns. */
    private Vec across() {
        return f.game(f.nose.cross(new Vec(0, 0, -1))).scale(s.sense * m.jets);
    }

    /** From far away a station is a star that blinks, and it grows into what it is. Close by small jets at the sides push the ship, never the engine. */
    private void station() {
        if (!s.hop) {
            return;
        }
        double far = ground.length();
        if (m.atStation && far > 250 && (m.rise > -20_000 || m.height > 2e5)) {
            Vec at = ground.scale(1 / far).scale(260);
            double big = Math.clamp(34 * 260 / far, .55, 12), shows = s(250, 700, far) * (1 - s(4e5, 3e6, far)), blink = Math.pow(Math.max(0, Math.sin(t * 2.4)), 12);
            put(bright, at, big * .8, .86, .93, 1, .85 * shows, 0);
            put(bright, at, big * 1.7, .5, .7, 1, .22 * shows, 0);
            for (int k = -3; k <= 3; k++) { // its wings catch the Sun
                put(bright, at.add(new Vec(k * big * .55, 0, 0)), big * .34, .55, .74, 1, (k == 0 ? 0 : .7) * shows, 0);
            }
            put(bright, at, big * (1 + blink), 1, .35, .2, .75 * blink * shows, 0);
        }
        if (m.puff > .01) {
            Vec back = nose.scale(-1);
            for (int side = 0; side < 4; side++) {
                Vec off = side == 0 ? left : side == 1 ? left.scale(-1) : side == 2 ? right : right.scale(-1);
                for (int i = 0; i < 26; i++) {
                    double ph = (t * 1.6 + chance(i, side)) % 1, a = chance(i, side + 4) * 6.283, r = ph * ph * 1.3 * chance(i, 8);
                    put(thin, off.scale(1.25 + ph * .8).add(nose.scale(2.9)).add(back.scale(ph * 5)).add(left.scale(Math.cos(a) * r)).add(right.scale(Math.sin(a) * r)), .07 + ph * .34, .93, .97, 1, m.puff * (1 - ph) * .7, i);
                }
            }
        }
    }

    /** Cold gas that turns the ship. */
    private void jets() {
        if (m.jets == 0) {
            return;
        }
        double w = jet();
        Vec to = across();
        for (int end = 0; end < 2; end++) {
            double y = end == 0 ? 3.3 : -2.2, k = end == 0 ? -1 : 1;
            for (int i = 0; i < 70; i++) {
                double ph = (t * 1.5 + chance(i, 1) + (end == 0 ? .3 : 0)) % 1, a = chance(i, 3) * 6.283, r = ph * 1.5 * chance(i, 4), z = i % 2 == 1 ? .55 : -.55;
                put(thin, nose.scale(y).add(side.scale(z)).add(to.scale(k * (1.1 + ph * 6.5))).add(nose.scale(Math.cos(a) * r)).add(side.scale(Math.sin(a) * r)), .1 + ph * .42, .93, .97, 1, w * (1 - ph) * .75, i);
            }
        }
    }

    /** Glowing pieces of air that stream past when it comes down fast. */
    private void fire() {
        if (m.fire <= .01) {
            return;
        }
        Vec tail = way.scale(-1);
        for (int i = 0; i < (few ? 100 : 260); i++) {
            double ph = (t * (.9 + .8 * chance(i, 1)) + chance(i, 2)) % 1, a = chance(i, 3) * 6.283, r = 1.15 + .5 * chance(i, 4) + ph * (1.3 + 1.6 * chance(i, 5));
            double g = ph < .25 ? .88 : ph < .55 ? .55 : .26, b = ph < .25 ? .62 : ph < .55 ? .2 : .1;
            put(bright, tail.scale(-4.6 + ph * 24).add(above.scale(Math.cos(a) * r)).add(side.scale(Math.sin(a) * r)), (.34 - .24 * ph) * (.6 + .8 * chance(i, 6)), 1, g, b, m.fire * (1 - ph) * .9, i + t * 3);
        }
    }

    /** Drops of water and a pen that float while nothing pulls at them. */
    private void cabin() {
        double fl = s.out ? s(34, 37.5, t) * (1 - s(46.5, 48.5, t)) : s(22, 25, t) * (1 - s(31, 32.5, t));
        if (fl <= .02) {
            return;
        }
        Vec ahead = left.scale(-1);
        for (int i = 0; i < 9; i++) {
            Vec p = ahead.scale(.55 + .25 * chance(i, 1) + .05 * Math.sin(t * .6 + i)).add(nose.scale(ShipModel.EYE - .45 * (1 - fl) - .1 + .55 * (chance(i, 2) - .35) * fl + .05 * Math.sin(t * .5 + i * 2)))
                    .add(right.scale((chance(i, 3) - .5) * 1.3 + .05 * Math.cos(t * .44 + i)));
            put(thin, p, .018 + .03 * chance(i, 4) * (1 + .12 * Math.sin(t * 3 + i)), .55, .8, 1, .85 * fl, t * .4 + i);
        }
        double a = t * .55;
        Vec pen = ahead.scale(.72).add(nose.scale(ShipModel.EYE - .48 + .52 * fl + .05 * Math.sin(t * .7))).add(right.scale(.28 + .1 * Math.sin(t * .3)));
        Vec axis = ahead.scale(Math.cos(a) * .3).add(nose.scale(Math.sin(a) * fl)).add(right.scale(Math.cos(a) + .3)).normalize();
        for (int k = -4; k <= 4; k++) {
            put(solid, pen.add(axis.scale(k * .021)), .026, k > 2 ? .95 : k < -3 ? .15 : .93, k > 2 ? .45 : k < -3 ? .15 : .93, k > 2 ? .12 : k < -3 ? .2 : .95, 1, 0);
        }
    }

    // ---- flames ----------------------------------------------------------------------------------------------

    /** Square shells of light, one inside the other, each made of a few pieces that flicker by themselves. */
    private record Shells(PoseStack.Pose entry, VertexConsumer buffer, Vec ship) {
        void shell(Vec o, Vec d, Vec u, Vec v, double wide, double length, double spread, double t, double seed, double r, double g, double b, double alpha, int parts) {
            double w0 = wide * .62, y0 = 0;
            for (int i = 0; i < parts; i++) {
                double q = (i + 1.0) / parts, flicker = 1 + .13 * Math.sin(t * 38 + i * 2.3 + seed) + .09 * Math.sin(t * 74 + i * 5.1 + seed);
                double w1 = wide * (.62 + .75 * Math.sin(Math.PI * Math.min(1, q * .9 + .1)) * spread) * (1 - q * q * .85) * flicker, y1 = length * q * (.94 + .06 * Math.sin(t * 54 + seed));
                float a0 = (float) (alpha * Math.pow(1 - i / (double) parts, 1.4)), a1 = (float) (alpha * Math.pow(1 - q, 1.4));
                for (int k = 0; k < 4; k++) {
                    corner(o, d, u, v, w0, y0, k, r, g, b, a0);
                    corner(o, d, u, v, w1, y1, k, r, g, b, a1);
                    corner(o, d, u, v, w1, y1, (k + 1) % 4, r, g, b, a1);
                    corner(o, d, u, v, w0, y0, (k + 1) % 4, r, g, b, a0);
                }
                w0 = w1;
                y0 = y1;
            }
        }

        private void corner(Vec o, Vec d, Vec u, Vec v, double w, double y, int k, double r, double g, double b, float a) {
            double p = k < 2 ? w : -w, q = k == 0 || k == 3 ? w : -w;
            buffer.addVertex(entry, (float) (ship.x() + o.x() + d.x() * y + u.x() * p + v.x() * q), (float) (ship.y() + o.y() + d.y() * y + u.y() * p + v.y() * q),
                    (float) (ship.z() + o.z() + d.z() * y + u.z() * p + v.z() * q)).setColor((float) Math.min(1, r), (float) Math.min(1, g), (float) Math.min(1, b), Math.min(1, a));
        }
    }

    private void flames(Shells out, Light by) {
        Vec back = nose.scale(-1);
        if (m.thrust > .02) {
            double air = m.nearEarth ? Math.exp(-m.height / 9000) : 0, thin = 1 - air, length = (2.4 + 5.2 * m.thrust) * (1.45 - .45 * air);
            Vec o = nose.scale(-3.68);
            out.shell(o, back, left, right, .66, length * (1 + .5 * thin), 1 + 1.1 * thin, t, 11, Ease.lerp(.50, 1, air), Ease.lerp(.36, .34, air), Ease.lerp(.55, .08, air), Ease.lerp(.10, .36, air), 14);
            out.shell(o, back, left, right, .5, length * .78, 1 + .35 * thin, t, 23, 1, Ease.lerp(.52, .62, air), Ease.lerp(.26, .2, air), Ease.lerp(.34, .55, air), 12);
            out.shell(o, back, left, right, .3, length * .5, 1, t, 37, .95, .95, 1, .9, 9);
            out.shell(nose.scale(-3.5), back, left, right, 1.05, length * .5, 1.5, t, 5, 1, .5, .2, .10 * m.thrust, 7); // and the air around it
            if (air > .15) { // bright knots one behind the other, as in the flame of a strong engine
                for (int i = 1; i < 5; i++) {
                    out.shell(o.add(back.scale(.5 + i * 1.02 * (.6 + .4 * m.thrust))), back, left, right, .26 - i * .03, .5, .4, t, i, 1, .9, .7, .6 * air, 3);
                }
            }
        }
        if (m.puff > .01) {
            for (int side = 0; side < 4; side++) {
                Vec off = side == 0 ? left : side == 1 ? left.scale(-1) : side == 2 ? right : right.scale(-1);
                out.shell(nose.scale(2.9).add(off.scale(1.2)), back.add(off.scale(.18)).normalize(), left, right, .08, 3.6, 4, t, side, .8, .9, 1, .45 * m.puff, 6);
            }
        }
        if (m.jets != 0) {
            double w = jet();
            Vec to = across();
            for (int end = 0; end < 2; end++) {
                double y = end == 0 ? 3.3 : -2.2, k = end == 0 ? -1 : 1;
                for (int j = -1; j <= 1; j += 2) {
                    out.shell(nose.scale(y).add(side.scale(j * .55)).add(to.scale(k)), to.scale(k), nose, side, .09, 5.5, 5, t, y + j, .8, .9, 1, .5 * w, 6);
                }
            }
        }
        if (s.out && t > 15 && t < 21.5) { // a cone of mist where it gets faster than sound
            double k = s(15, 16.5, t) * (1 - s(19.5, 21.5, t)) * (.75 + .25 * Math.sin(t * 9));
            for (int i = 0; i < 3; i++) {
                out.shell(nose.scale(4.4 - i * .3), back, left, right, .9 + i * .42, 1.5 + i * .35, .9, 0, 0, .9, .95, 1, .13 * k, 5);
            }
        }
        if (m.fire > .01) {
            double hot = m.fire * (1 - .55 * by.air), pink = 1 - s(83, 88, t);
            Vec tail = way.scale(-1);
            out.shell(way.scale(5.3), tail, left, right, 1.7, 20 + 8 * hot, 1, t, 3, 1, Ease.lerp(.34, .45, pink), Ease.lerp(.08, .62, pink), .42 * hot, 12);
            out.shell(way.scale(5), tail, left, right, 1.45, 14, .8, t, 9, 1, Ease.lerp(.62, .66, pink), Ease.lerp(.22, .8, pink), .34 * hot, 10);
            out.shell(way.scale(4.9), tail, left, right, 1.3, 4, .5, t, 19, 1, .95, .85, .4 * hot, 6);
        }
    }
}
