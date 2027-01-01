package dev.stellarindustries.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.stellarindustries.client.fall.Falling;
import dev.stellarindustries.client.flight.ShipCamera;
import dev.stellarindustries.core.flight.Light;
import dev.stellarindustries.core.flight.Plunge;
import dev.stellarindustries.core.flight.Plunge.Ending;
import dev.stellarindustries.core.flight.Plunge.Stage;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.core.math.Vec;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Everything around somebody who falls from a station: the fire, the shield that blows itself up, the two parachutes with all their
 * lines, the jets. Worked out anew for each picture from how far the fall has come. Panels are made of small squares, like all else here.
 */
public final class FallDraw {
    /** Squares that wait to be drawn: four corners from the camera, and a colour. */
    private static final class Sheet {
        float[] v = new float[16 * 512];
        int n;

        void add(Vec a, Vec b, Vec c, Vec d, double r, double g, double bl, double solid) {
            if (solid <= 0.01) {
                return;
            }
            if ((n + 1) * 16 > v.length) {
                v = java.util.Arrays.copyOf(v, v.length * 2);
            }
            // whichever side is seen is the front
            Vec normal = b.add(a.scale(-1)).cross(c.add(a.scale(-1)));
            boolean turn = normal.dot(a.add(c)) > 0;
            int i = n++ * 16;
            put(i, a);
            put(i + 3, turn ? d : b);
            put(i + 6, c);
            put(i + 9, turn ? b : d);
            v[i + 12] = (float) Math.clamp(r, 0, 1);
            v[i + 13] = (float) Math.clamp(g, 0, 1);
            v[i + 14] = (float) Math.clamp(bl, 0, 1);
            v[i + 15] = (float) Math.min(1, solid);
        }

        private void put(int i, Vec p) {
            v[i] = (float) p.x();
            v[i + 1] = (float) p.y();
            v[i + 2] = (float) p.z();
        }

        void write(PoseStack.Pose entry, VertexConsumer buffer) {
            for (int q = 0; q < n * 16; q += 16) {
                for (int c = 0; c < 12; c += 3) {
                    buffer.addVertex(entry, v[q + c], v[q + c + 1], v[q + c + 2]).setColor(v[q + 12], v[q + 13], v[q + 14], v[q + 15]);
                }
            }
        }
    }

    private final Falling fall;
    private final float partial;
    private final Light by;
    private final Sheet solid = new Sheet(), thin = new Sheet(), bright = new Sheet();
    /** From the camera to the middle of the body, where the fall goes, and two directions across it. */
    private final Vec body, way, across, over;
    private final double ticks, time, fire;
    private final Quaternionf turn;
    private final boolean few;

    private FallDraw(Falling fall, float partial, Vec3 camera) {
        this.fall = fall;
        this.partial = partial;
        by = fall.now(partial).light();
        Vec3 at = fall.who().getPosition(partial).subtract(camera);
        body = new Vec(at.x, at.y + Falling.MIDDLE, at.z);
        way = fall.way(partial);
        Vec side = new Vec(0, 0, 1);
        across = way.cross(side).normalize();
        over = across.cross(way);
        ticks = fall.ticks(partial);
        time = fall.time(partial);
        fire = fall.fire(partial);
        turn = fall.turn(partial);
        few = Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL;
    }

    public static void submit(LevelSubmitContext context) {
        Minecraft game = Minecraft.getInstance();
        if (game.level == null) {
            return;
        }
        float partial = ShipCamera.partial();
        Vec3 camera = context.levelState().cameraRenderState.pos;
        SubmitNodeCollector out = context.submitNodeCollector();
        for (Falling f : Falling.all()) {
            if (f.who().level() != game.level) {
                continue;
            }
            FallDraw d = new FallDraw(f, partial, camera);
            if (f.landed(partial) >= 0) {
                if (f.fall().stage() == Stage.OPEN) {
                    d.canopyOnGround(camera);
                }
            } else {
                d.around();
                if (f == Falling.own()) {
                    Clouds.submit(out, f.now(partial), camera);
                }
            }
            d.hand(out);
        }
    }

    private void hand(SubmitNodeCollector out) {
        PoseStack none = new PoseStack();
        if (solid.n > 0) {
            out.submitCustomGeometry(none, Kinds.CUBES, solid::write);
        }
        if (thin.n > 0) {
            out.submitCustomGeometry(none, Kinds.vapour(), thin::write);
        }
        if (bright.n > 0) {
            out.submitCustomGeometry(none, Kinds.GLOW, bright::write);
        }
        boolean meteor = fall.fall().ending() != Ending.CHUTE;
        if (fire > 0.01) {
            out.submitCustomGeometry(none, Kinds.GLOW, (entry, buffer) -> {
                Effects.Shells s = new Effects.Shells(entry, buffer, body);
                Vec tail = way.scale(-1);
                double wide = meteor ? 0.62 : 1.75, front = meteor ? 0.75 : 1.15, low = fall.fall().stage() == Stage.DROP ? 0.6 : 1, t = time;
                s.shell(way.scale(front + 0.25), tail, across, over, wide * 1.25, (meteor ? 9 : 13) * (0.6 + 0.4 * fire) * low, 1, t, 3, 1, .36, .1, .40 * fire, 12);
                s.shell(way.scale(front + 0.12), tail, across, over, wide, (meteor ? 6 : 8) * low, .8, t, 9, 1, .64, .25, .34 * fire, 10);
                s.shell(way.scale(front + 0.1), tail, across, over, wide * .85, 1.6, .4, t, 19, 1, .95, .85, .42 * fire, 6);
            });
        }
        if (fall.landed(partial) < 0 && fall.fall().stage() == Stage.BRAKE) {
            out.submitCustomGeometry(none, Kinds.GLOW, (entry, buffer) -> {
                Effects.Shells s = new Effects.Shells(entry, buffer, body);
                for (int k = -1; k <= 1; k += 2) {
                    s.shell(model(0.2 * k, 0.05, 0.38), new Vec(0, -1, 0), new Vec(1, 0, 0), new Vec(0, 0, 1), .07, 1.5 * burn(), 2.2, time, k + 3, .75, .88, 1, .6 * burn(), 7);
                }
            });
        }
    }

    // ---- shapes ------------------------------------------------------------------------------------------------

    /** A point fixed to the body, from the camera's point of view but without its distance: right, up, and to the back. */
    private Vec model(double x, double y, double z) {
        Vector3f p = turn.transform(new Vector3f((float) x, (float) y, (float) z));
        return new Vec(p.x, p.y, p.z);
    }

    private double[] lit(Vec normal, double r, double g, double b) {
        double[] l = new double[3];
        by.on(l, normal.x(), normal.y(), normal.z(), 0, 1e4, 0);
        return new double[]{Light.soft(r * l[0]), Light.soft(g * l[1]), Light.soft(b * l[2])};
    }

    /** A flat piece with light on it. What lies behind it shows through a little if it is cloth. */
    private void piece(Vec a, Vec b, Vec c, Vec d, double r, double g, double bl, double cloth) {
        Vec n = b.add(a.scale(-1)).cross(c.add(a.scale(-1)));
        double len = n.length();
        if (len < 1e-9) {
            return;
        }
        n = n.scale((n.dot(a.add(c)) > 0 ? -1 : 1) / len);
        double[] l = lit(n, r, g, bl);
        if (cloth > 0) {
            double[] o = lit(n.scale(-1), r, g, bl);
            for (int i = 0; i < 3; i++) {
                l[i] = Math.max(l[i], Ease.lerp(l[i], o[i], cloth));
            }
        }
        solid.add(a, b, c, d, l[0], l[1], l[2], 1);
    }

    private void cube(Sheet to, Vec at, double size, double r, double g, double b, double alpha, boolean shaded) {
        double h = size / 2;
        for (int axis = 0; axis < 3; axis++) {
            double c = axis == 0 ? at.x() : axis == 1 ? at.y() : at.z(), sign = c > 0 ? -1 : 1;
            if (Math.abs(c) <= h) {
                continue;
            }
            Vec n = new Vec(axis == 0 ? sign : 0, axis == 1 ? sign : 0, axis == 2 ? sign : 0), u = axis == 0 ? new Vec(0, h, 0) : new Vec(h, 0, 0), w = axis == 2 ? new Vec(0, h, 0) : new Vec(0, 0, h), m = at.add(n.scale(h));
            double[] l = shaded ? lit(n, r, g, b) : new double[]{r, g, b};
            to.add(m.add(u.scale(-1)).add(w.scale(-1)), m.add(u).add(w.scale(-1)), m.add(u).add(w), m.add(u.scale(-1)).add(w), l[0], l[1], l[2], alpha);
        }
    }

    /** A rope: always as wide as this, from wherever one looks. */
    private void rope(Vec a, Vec b, double wide, double r, double g, double bl) {
        Vec along = b.add(a.scale(-1)), middle = a.add(b).scale(0.5), side = along.cross(middle);
        double len = side.length();
        if (len < 1e-6) {
            return;
        }
        side = side.scale(Math.max(wide, middle.length() * 0.0016) / 2 / len);
        double[] l = lit(new Vec(0, 1, 0), r, g, bl);
        solid.add(a.add(side), b.add(side), b.add(side.scale(-1)), a.add(side.scale(-1)), l[0], l[1], l[2], 1);
    }

    // ---- who falls ---------------------------------------------------------------------------------------------

    private void around() {
        Ending ending = fall.fall().ending();
        Stage stage = fall.fall().stage();
        if (ending == Ending.CHUTE) {
            double shed = fall.shed(partial);
            if (stage == Stage.SPACE && ticks > 196 || stage == Stage.DROP && shed < 0) {
                double full = stage == Stage.SPACE ? blown(Ease.ramp(200, 246, ticks)) : 1;
                shield(body.add(way.scale(0.42)), way, across, over, full, 1);
            } else if (shed >= 0 && shed < 70 && (stage == Stage.DROP || stage == Stage.OPEN)) { // it has less weight for its size, so it stays behind
                double s = shed;
                Vec at = body.add(new Vec(0.10 * s, 0.0105 * s * s + 0.02 * s - 0.4, -0.055 * s));
                Quaternionf q = new Quaternionf().rotateX((float) (0.05 * s)).rotateZ((float) (-0.035 * s));
                shield(at, spin(q, 0, -1, 0), spin(q, 1, 0, 0), spin(q, 0, 0, 1), 1 - 0.25 * Ease.ramp(0, 70, s), 1 - Ease.smooth(Ease.ramp(56, 70, s)));
            }
            if (stage == Stage.OPEN) {
                chutes();
            }
        }
        if (fire > 0.01) {
            embers(ending != Ending.CHUTE);
        }
        if (stage == Stage.BRAKE) {
            gas();
        }
        if (stage == Stage.SPACE && ticks > 200 && ticks < 250 && ending == Ending.CHUTE) { // the gas that fills it
            for (int i = 0; i < 30; i++) {
                double q = (time * 2 + Effects.chance(i, 1)) % 1, a = Effects.chance(i, 2) * 6.283;
                cube(thin, body.add(way.scale(0.4)).add(across.scale(Math.cos(a) * (0.3 + q * 1.8))).add(over.scale(Math.sin(a) * (0.3 + q * 1.8))), 0.05 + 0.12 * q, .93, .97, 1, 0.5 * (1 - q), false);
            }
        }
    }

    private static Vec spin(Quaternionf q, double x, double y, double z) {
        Vector3f v = q.transform(new Vector3f((float) x, (float) y, (float) z));
        return new Vec(v.x, v.y, v.z);
    }

    /** Blown up in gusts. */
    private static double blown(double t) {
        return Ease.clamp01(t + 0.07 * Math.sin(t * 22) * (1 - t)) * (t > 0 ? 1 : 0);
    }

    private static final double[][] RINGS = {{0.00, 1.02}, {0.42, 0.98}, {0.52, 0.74}, {0.86, 0.70}, {0.94, 0.46}, {1.26, 0.42}, {1.34, 0.18}, {1.66, 0.14}, {1.78, -0.04}, {1.70, -0.20}, {1.40, -0.06}, {0.0, 0.34}};

    /** A blunt cone of rings full of gas, one on top of the other. The side that meets the air glows and is black afterwards. */
    private void shield(Vec at, Vec to, Vec u, Vec v, double full, double there) {
        if (full <= 0.02 || there <= 0) {
            return;
        }
        int parts = 20;
        double hot = fire, burnt = fall.fall().stage() == Stage.SPACE ? Ease.ramp(300, 430, ticks) : 1;
        for (int i = 0; i + 1 < RINGS.length; i++) {
            double r0 = RINGS[i][0] * (0.25 + 0.75 * full), r1 = RINGS[i + 1][0] * (0.25 + 0.75 * full), y0 = RINGS[i][1] * (0.3 + 0.7 * full), y1 = RINGS[i + 1][1] * (0.3 + 0.7 * full);
            boolean front = i < 8, seam = i % 2 == 1;
            for (int k = 0; k < parts; k++) {
                double noise = Effects.chance(i * 37 + k, 5);
                if (there < 1 && Effects.chance(i * 53 + k, 8) > there) {
                    continue;
                }
                double a0 = k * Math.PI * 2 / parts, a1 = (k + 1) * Math.PI * 2 / parts;
                Vec p = spot(at, to, u, v, a0, r0, y0), q = spot(at, to, u, v, a1, r0, y0), w = spot(at, to, u, v, a1, r1, y1), x = spot(at, to, u, v, a0, r1, y1);
                double s = 0.92 + 0.12 * noise, r = (seam ? .55 : k % 5 == 0 ? .88 : .93) * s, g = (seam ? .28 : k % 5 == 0 ? .86 : .47) * s, b = (seam ? .08 : k % 5 == 0 ? .80 : .13) * s;
                if (!front) {
                    r = .46 * s;
                    g = .48 * s;
                    b = .52 * s;
                }
                double c = front ? burnt * (0.55 + 0.45 * noise) : 0;
                piece(p, q, w, x, Ease.lerp(r, .17, c), Ease.lerp(g, .13, c), Ease.lerp(b, .11, c), 0);
                if (front && hot > 0.02) { // red where it is hottest, in patches
                    double glow = hot * (1 - 0.55 * i / 8.0) * (0.7 + 0.3 * Math.sin(time * 9 + noise * 20));
                    bright.add(lift(p), lift(q), lift(w), lift(x), glow, glow * (.42 - .03 * i), glow * .12, 0.9);
                }
            }
        }
        if (there >= 1) {
            for (int k = 0; k < 4; k++) { // four straps hold on to whoever lies in it
                double a = Math.PI / 4 + k * Math.PI / 2;
                rope(spot(at, to, u, v, a, 1.45 * (0.25 + 0.75 * full), 0), body.add(model(k % 2 == 0 ? .2 : -.2, k < 2 ? .35 : -.35, .15)), .05, .2, .22, .25);
            }
        }
    }

    /** A hair's breadth nearer to the eye, so that light lies on top of what it shines on. */
    private static Vec lift(Vec p) {
        return p.scale(1 - 0.004);
    }

    private static Vec spot(Vec at, Vec to, Vec u, Vec v, double a, double r, double y) {
        return at.add(to.scale(y)).add(u.scale(Math.cos(a) * r)).add(v.scale(Math.sin(a) * r));
    }

    /** Glowing pieces that are left behind. */
    private void embers(boolean bare) {
        boolean low = fall.fall().stage() == Stage.DROP;
        int n = few ? 60 : low ? 120 : 190;
        double wide = bare ? 0.45 : 1.7, length = bare ? low ? 9 : 14 : 20;
        for (int i = 0; i < n; i++) {
            double q = (time * (.9 + .8 * Effects.chance(i, 1)) + Effects.chance(i, 2)) % 1, a = Effects.chance(i, 3) * 6.283, r = wide * (.8 + .4 * Effects.chance(i, 4)) + q * (.5 + .9 * Effects.chance(i, 5));
            double g = q < .25 ? .88 : q < .55 ? .55 : .26, b = q < .25 ? .62 : q < .55 ? .2 : .1;
            Vec at = body.add(way.scale((bare ? .8 : 1.1) - q * length)).add(across.scale(Math.cos(a) * r)).add(over.scale(Math.sin(a) * r));
            cube(bright, at, (.20 - .13 * q) * (.6 + .8 * Effects.chance(i, 6)), 1, g, b, fire * (1 - q) * .9, false);
            if (low && i % 2 == 0) { // and smoke in the thick air
                cube(thin, body.add(way.scale(-2 - q * 26)).add(across.scale(Math.cos(a) * (r + q * 1.5))).add(over.scale(Math.sin(a) * (r + q * 1.5))), .25 + .8 * q, .2, .19, .19, .5 * (1 - q), false);
            }
        }
    }

    private double burn() {
        return Ease.smooth(Ease.ramp(0, 8, ticks)) * (0.72 + 0.28 * Math.sin(time * 31) * Math.sin(time * 17));
    }

    private void gas() {
        for (int k = -1; k <= 1; k += 2) {
            Vec from = body.add(model(0.2 * k, 0.05, 0.38));
            for (int i = 0; i < (few ? 20 : 60); i++) {
                double q = (time * 1.9 + Effects.chance(i, k + 2)) % 1, a = Effects.chance(i, 5) * 6.283, r = q * q * .9 * Effects.chance(i, 6);
                cube(thin, from.add(new Vec(Math.cos(a) * r, -q * 4.2, Math.sin(a) * r)), .05 + q * .26, .93, .97, 1, burn() * (1 - q) * .7, false);
            }
        }
    }

    // ---- parachutes --------------------------------------------------------------------------------------------

    private static final int GORES = 16, ROWS = 8;
    private static final double WIDE = 5, TALL = 3.3, ROPES = 7.2;

    /** How tall the small one trails behind. */
    private void chutes() {
        Vec pack = body.add(model(0, 0.25, 0.3));
        double open = Plunge.open(ticks);
        Quaternionf lean = lean();
        if (ticks >= Plunge.PILOT) {
            double out = Ease.out(Ease.ramp(Plunge.PILOT, Plunge.OUT, ticks));
            // while the large one is not out yet the small one pulls at its bag, and afterwards it sits on top of it
            double top = ticks < Plunge.OUT ? 2 + out * (ROPES + 4.5) : ROPES + crown(open) + 2.6;
            Vec high = body.add(spin(lean, 0.25 * Math.sin(time * 5), top, 0.2 * Math.cos(time * 4)));
            canopy(high, lean, 0.25 + 0.75 * Ease.smooth(Ease.ramp(Plunge.PILOT + 2, Plunge.PILOT + 8, ticks)), 0.85, 0.7, 1.3, 8, 3, true, null, 1);
            rope(ticks < Plunge.OUT ? pack.add(spin(lean, 0, out * (ROPES + 1.5), 0)) : body.add(spin(lean, 0, ROPES + crown(open), 0)), high.add(spin(lean, 0, -1.2, 0)), .05, .85, .85, .82);
            if (ticks < Plunge.OUT + 3) {
                Vec bag = pack.add(spin(lean, 0, out * (ROPES + 1.5), 0));
                cube(solid, bag, .42, .24, .33, .24, 1, true);
                rope(body.add(model(-.24, .5, .1)), bag, .05, .8, .8, .78);
                rope(body.add(model(.24, .5, .1)), bag, .05, .8, .8, .78);
            }
        }
        if (ticks >= Plunge.OUT) {
            Vec[] hands = {body.add(model(-.3, .52, .05)), body.add(model(.3, .52, .05))};
            canopy(body.add(spin(lean, 0, ROPES, 0)), lean, open, WIDE, TALL, 0, GORES, ROWS, false, hands, 1);
        }
    }

    /** The canopy flies ahead while the person swings below it. */
    private Quaternionf lean() {
        Vec3 v = fall.who().getDeltaMovement();
        double swing = 0.16 * Math.exp(-Math.max(0, ticks - Plunge.FREED) / 60) * Math.sin(Math.max(0, ticks - Plunge.FREED) * 0.105 + 1);
        return new Quaternionf().rotateX((float) (swing + v.z * 0.5)).rotateZ((float) (-v.x * 0.5 + 0.03 * Math.sin(time * 0.9)));
    }

    /** How high the crown stands over the rim. */
    private static double crown(double open) {
        double o = Ease.smooth(Ease.clamp01(open * 1.55));
        return Ease.lerp(5.2, TALL, o);
    }

    /**
     * A round parachute. Shut it is a long bundle; the air fills it from the crown down, and its rim comes free last.
     *
     * @param rim  the middle of its lower edge
     * @param down how long its ropes are if it has no hands to go to
     */
    private void canopy(Vec rim, Quaternionf lean, double open, double wide, double tall, double down, int gores, int rows, boolean small, Vec @Nullable [] hands, double there) {
        int around = gores * 2;
        Vec[][] p = new Vec[rows + 1][around];
        for (int j = 0; j <= rows; j++) {
            double s = 0.045 + 0.955 * j / rows, o = Ease.smooth(Ease.clamp01(open * 1.75 - 0.75 * s * (1 - Math.min(1, open)) - 0.12 * s)), turnedIn = s * 1.48;
            double over = Math.max(0, open - 1), r = Ease.lerp(0.10 + 0.20 * Math.sqrt(s), wide * Math.sin(turnedIn) * (1 + over * 0.5), o), y = Ease.lerp((1 - s) * (small ? 1.2 : 5.2), tall * (Math.cos(turnedIn) - Math.cos(1.48)) * (1 - over * 0.6), o);
            for (int k = 0; k < around; k++) {
                double a = k * Math.PI * 2 / around, flap = (1 - o) * 0.16 * Math.sin(time * 27 + k * 2.1 + j * 1.7) + o * 0.035 * Math.sin(time * 6 + k * 0.8 + j * 0.9) * s;
                double bulge = k % 2 == 1 ? 1 + 0.045 * o * Math.sqrt(s) : 1, fold = k % 2 == 1 ? 1 - 0.45 * (1 - o) : 1;
                double q = r * bulge * fold + flap * (0.4 + s);
                p[j][k] = rim.add(spin(lean, Math.cos(a) * q, y + (k % 2 == 1 ? 0.10 * o * s : 0) + flap * 0.4, Math.sin(a) * q));
            }
        }
        for (int j = 0; j < rows; j++) {
            for (int k = 0; k < around; k++) {
                int n = (k + 1) % around, gore = k / 2;
                Vec a = p[j][k], b = p[j][n], c = p[j + 1][n], d = p[j + 1][k];
                int cells = small ? 1 : 2;
                for (int x = 0; x < cells; x++) {
                    for (int y = 0; y < cells; y++) {
                        double noise = Effects.chance((j * cells + y) * 97 + k * cells + x, 3);
                        if (there < 1 && noise > there) {
                            continue;
                        }
                        double x0 = (double) x / cells, x1 = (x + 1.0) / cells, y0 = (double) y / cells, y1 = (y + 1.0) / cells, s = 0.93 + 0.09 * noise;
                        boolean band = !small && (j == rows - 3 || j == 0), light = small ? gore % 2 == 0 : gore % 4 < 2;
                        double r = band ? .17 : light ? .95 : .94, g = band ? .24 : light ? .94 : .45, bl = band ? .42 : light ? .90 : .12;
                        piece(mix(a, b, c, d, x0, y0), mix(a, b, c, d, x1, y0), mix(a, b, c, d, x1, y1), mix(a, b, c, d, x0, y1), r * s, g * s, bl * s, .55);
                    }
                }
            }
        }
        if (there < 1) {
            return;
        }
        for (int k = 0; k < gores; k++) {
            Vec edge = p[rows][k * 2];
            Vec to = hands == null ? rim.add(spin(lean, 0, -down, 0)) : hands[edge.add(hands[0].scale(-1)).length() < edge.add(hands[1].scale(-1)).length() ? 0 : 1];
            rope(edge, to, .035, .80, .80, .78);
        }
    }

    private static Vec mix(Vec a, Vec b, Vec c, Vec d, double x, double y) {
        return a.scale((1 - x) * (1 - y)).add(b.scale(x * (1 - y))).add(c.scale(x * y)).add(d.scale((1 - x) * y));
    }

    /** It loses its air, sinks beside whoever it carried, and is gone square by square. */
    private void canopyOnGround(Vec3 camera) {
        double t = fall.landed(partial), sinks = Ease.smooth(Ease.ramp(0, 42, t));
        Vec3 at = fall.lay().subtract(camera);
        Vec foot = new Vec(at.x + 3.4 * Ease.smooth(Ease.ramp(0, 50, t)), at.y + 0.08, at.z + 1.2 * sinks);
        double high = Ease.lerp(ROPES + Falling.MIDDLE, 0.05, sinks * sinks);
        canopy(foot.add(new Vec(0, high, 0)), new Quaternionf().rotateZ((float) (-0.5 * Math.sin(Math.PI * sinks))), 1 - 0.1 * sinks, WIDE * (1 - 0.25 * sinks), TALL * (1 - 0.9 * sinks), 0.05, GORES, ROWS, false, t < 30 && !(fall.who() == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson()) ? new Vec[]{
                new Vec(at.x - .2, at.y + 1.4, at.z), new Vec(at.x + .2, at.y + 1.4, at.z)} : null, t > 48 ? Math.max(0, 1 - (t - 48) / (Falling.LIES - 50)) : 1);
    }
}
