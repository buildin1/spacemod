package dev.stellarindustries.client.map;

import dev.stellarindustries.core.math.Ease;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** The star map without the window around it: where everything is, how the camera moves, the way from here to there. */
final class StarMap {
    enum State {
        HERE(0x4FC3E8), YES(0x7CE0A0), ONE_WAY(0xFFB347), NO(0x7F8C99);

        final int rgb;

        State(int rgb) {
            this.rgb = rgb;
        }
    }

    /** Where something was drawn last, for the mouse and for names. */
    record Spot(double x, double y, double r, double a) {
    }

    /** The planes of the orbits are seen from the side. */
    private static final double SQ = 0.5, TAU = Math.PI * 2;
    private static final int EDGE = 0x4FC3E8;

    final Function<String, State> judge;
    String group = "sol", from = "earth";
    @Nullable String focus, pick, hover;
    /** Around the chosen body instead of down to it. */
    boolean orbit;
    Map<String, Spot> at = new LinkedHashMap<>();
    double open, warp, ping;
    private Map<String, Spot> was = new LinkedHashMap<>();
    private final Map<String, Double> near = new HashMap<>(), turn = new HashMap<>();
    private double t, age, camX, camY, zoom = 0.25, fit = 1, offX, offY, midX, midY, w, h, routeBorn;
    private String warpTo = "sol";
    private @Nullable String route;
    private Canvas cv;

    StarMap(Function<String, State> judge) {
        this.judge = judge;
    }

    private static double hash(int x, int y, int z, int s) {
        int k = x * 374761393 ^ y * 668265263 ^ z * 1274126177 ^ s * 1103515245;
        k = (k ^ k >>> 13) * 1274126177;
        return ((k ^ k >>> 16) & 0xFFFFFFFFL) / 4294967296.0;
    }

    private static double smooth(double k) {
        return Ease.smooth(Ease.clamp01(k));
    }

    private static double spring(double k) {
        k = Ease.clamp01(k) - 1;
        return 1 + 2.2 * k * k * k + 1.2 * k * k;
    }

    private double near(String id) {
        return near.getOrDefault(id, 0.0);
    }

    private static String top(String id) {
        BodyLook b = BodyLook.get(id);
        return b.parent() == null ? id : b.parent();
    }

    // ---- where things are ---------------------------------------------------------------------------------------

    private double angle(String id) {
        double[] o = BodyLook.group(id).orbits().get(id);
        return o == null ? 0 : o[1] + t * o[2] * 0.035;
    }

    private double[] plane(String id) {
        id = top(id);
        double[] o = BodyLook.group(id).orbits().get(id);
        if (o == null) {
            return new double[2];
        }
        double a = angle(id);
        return new double[]{Math.cos(a) * o[0], Math.sin(a) * o[0] * SQ};
    }

    /** {distance, angle} */
    private double[] moon(String id) {
        BodyLook p = BodyLook.get(BodyLook.get(id).parent());
        int i = p.moons().indexOf(id);
        return new double[]{p.big() * (p.ring() == 1 ? 1.62 : 1.08) + 13 + i * (p.moons().size() > 6 ? 8.5 : 11), i * 2.4 + 1 + t * 0.22 / Math.sqrt(i + 1) + turn.getOrDefault(p.id(), 0.0)};
    }

    private double spread(String planet) {
        double s = 1;
        List<String> moons = BodyLook.get(planet).moons();
        for (String m : moons) {
            s = Math.max(s, 1 + (moons.size() < 4 ? 1.75 : 1.1) * near(m));
        }
        return s;
    }

    private double sx(double x) {
        return midX + (x - camX) * zoom;
    }

    private double sy(double y) {
        return midY + (y - camY) * zoom;
    }

    // ---- what one does with it -----------------------------------------------------------------------------------

    void go(String to) {
        if (to.equals(group)) {
            back(true);
            return;
        }
        warp = 1;
        warpTo = to;
        focus = pick = hover = route = null;
    }

    void select(String id) {
        String g = BodyLook.group(id).id();
        if (!g.equals(group)) {
            group = g;
            open = 0.5;
        }
        pick = id;
        focus = top(id);
        orbit = BodyLook.get(id).number() < 0;
        plot();
        ping = 0;
    }

    /** @return whether there was anything to go back from */
    boolean back(boolean all) {
        route = null;
        if (pick != null && BodyLook.get(pick).parent() != null && !all) {
            focus = top(pick);
            pick = null;
            return true;
        }
        boolean had = focus != null;
        focus = pick = null;
        return had;
    }

    void plot() {
        route = pick == null || pick.equals(from) ? null : pick;
        routeBorn = age;
    }

    /** @param panel what the window on the right takes away */
    void step(double dt, double width, double height, double panel) {
        w = width;
        h = height;
        age += dt;
        t += dt;
        ping += dt;
        open = Ease.clamp01(open + dt / 1.5);
        if (warp > 0) {
            double before = warp;
            warp = Math.max(0, warp - dt / 1.1);
            if (before > 0.5 && warp <= 0.5) {
                group = warpTo;
                open = zoom = 0.25;
                camX = camY = 0;
            }
        }
        double k = 1 - Math.exp(-dt * 5.2);
        fit = Math.min((w - panel) / 2 / 268, h / 2 / (268 * SQ) * 0.9) * 262 / BodyLook.groups().get(group).ring();
        for (String id : BodyLook.all().keySet()) {
            double on = id.equals(focus) || id.equals(pick) ? 1 : 0, v = near(id);
            near.put(id, Math.abs(on - v) < 0.002 ? on : v + (on - v) * k);
        }
        double[] f = focus != null && BodyLook.group(focus).id().equals(group) ? plane(focus) : new double[2];
        zoom *= Math.pow((focus != null ? 5.5 : fit) / zoom, k);
        camX += (f[0] - camX) * k;
        camY += (f[1] - camY) * k;
        double ox = 0, oy = 0;
        if (pick != null && BodyLook.get(pick).parent() != null) { // the camera goes over to the moon, which comes to the upper left of its planet
            String p = top(pick);
            double d = (3.62 - moon(pick)[1]) % TAU;
            d = d > Math.PI ? d - TAU : d < -Math.PI ? d + TAU : d;
            turn.merge(p, d * k, Double::sum);
            double[] q = moon(pick);
            double g = spread(p);
            ox = -Math.cos(q[1]) * q[0] * g * 0.82;
            oy = -Math.sin(q[1]) * q[0] * SQ * g * 0.82;
        }
        offX += (ox - offX) * k;
        offY += (oy - offY) * k;
        midX = (w - panel) / 2 + offX;
        midY = h / 2 + 4 + offY;
    }

    // ---- the picture -----------------------------------------------------------------------------------------------

    /** One planet with its moons: the best of them counts while they cannot be seen. */
    State state(String id) {
        State s = judge.apply(id);
        if (near(id) < 0.4 && s == State.NO) {
            for (String m : BodyLook.get(id).moons()) {
                State q = judge.apply(m);
                if (q.ordinal() < s.ordinal() && q != State.HERE) {
                    s = q;
                }
            }
        }
        return s;
    }

    void draw(Canvas canvas) {
        cv = canvas;
        double far = 0;
        for (double v : near.values()) {
            far = Math.max(far, v);
        }
        was = at;
        at = new LinkedHashMap<>();
        BodyLook.Group s = BodyLook.groups().get(group);
        cv.sky(w, h, camX * zoom * 0.012, camY * zoom * 0.012);
        if (far < 0.6) { // rings to measure by
            for (int k = 0; k < 2; k++) {
                double r = (k == 1 ? 1 : 0.5) * s.ring() * 1.08;
                for (int i = 0; i < 72; i++) {
                    double a = i / 72.0 * TAU;
                    cv.dot(sx(Math.cos(a) * r), sy(Math.sin(a) * r * SQ), EDGE, (i % 6 == 0 ? 0.3 : 0.1) * (1 - far) * smooth(open * 2 - 0.6));
                }
            }
        }
        double out = 1 - smooth(far) * 0.86, large = Math.clamp(zoom / fit, 0.75, 1.6);
        int n = 0;
        for (Map.Entry<String, double[]> e : s.orbits().entrySet()) { // orbits are drawn from the inside out, bright behind the planet
            String id = e.getKey();
            double r = e.getValue()[0], grow = smooth(open * 2.2 - n++ * 0.07), a0 = angle(id);
            if (id.equals("ceres") || grow <= 0) {
                continue;
            }
            int c = state(id).rgb, len = Math.max(60, (int) Math.ceil(Math.min(r * zoom * 3.2, 1500)));
            boolean hot = id.equals(hover) || id.equals(pick);
            for (int i = 0; i < len * grow; i++) {
                if (i % 3 == 2 && !hot) {
                    continue;
                }
                double q = i / (double) len, a = a0 - q * TAU, x = sx(Math.cos(a) * r), y = sy(Math.sin(a) * r * SQ);
                if (x > -2 && y > -2 && x < w + 2 && y < h + 2) {
                    cv.dot(x, y, c, ((hot ? 0.75 : 0.42) * Math.pow(1 - q, 1.6) + 0.1) * out);
                }
            }
        }
        for (double[] b : s.belts()) {
            int seed = (int) b[0];
            for (int i = 0; i < b[2] && i / b[2] <= open * 1.5 - 0.3; i++) {
                double a = hash(i, 1, 0, seed) * TAU + t * 0.012 * (1 + hash(i, 3, 0, seed)), r = Ease.lerp(b[0], b[1], (hash(i, 2, 0, seed) + hash(i, 4, 0, seed)) / 2);
                cv.dot(sx(Math.cos(a) * r), sy(Math.sin(a) * r * SQ + (hash(i, 5, 0, seed) - 0.5) * 4), (int) b[3], (0.3 + 0.5 * hash(i, 6, 0, seed)) * out);
            }
        }
        if (route != null) {
            Map<String, Spot> now = at;
            at = was;
            path(false);
            at = now;
        }
        List<String> order = new ArrayList<>(s.orbits().keySet());
        List<String> inside = List.copyOf(order);
        order.add(s.star());
        order.sort(Comparator.comparingDouble(id -> plane(id)[1]));
        for (String id : order) {
            BodyLook l = BodyLook.get(id);
            double close = smooth(near(id)), born = l.star() ? spring(open * 3) : spring(open * 2.4 - 0.25 - inside.indexOf(id) * 0.055);
            if (born <= 0) {
                continue;
            }
            double[] p = plane(id);
            double big = l.big() * (pick != null && !l.moons().isEmpty() && id.equals(BodyLook.get(pick).parent()) ? 1 - 0.12 * near(pick) : 1);
            double x = sx(p[0]), y = sy(p[1]), r = Ease.lerp(l.radius() * large * (l.star() ? 1 : 1.12), big, close) * born, a = Ease.lerp(1, close, smooth(far * 1.3));
            cv.ball(l, x, y, r, t * l.spin() * 0.25 + 0.1, l.star() ? new double[]{0, 0, 1} : light(p, close), a);
            if (a > 0.25) {
                at.put(id, new Spot(x, y, Math.max(r * (l.ring() == 1 ? 1.5 : 1), 3), a));
                mark(id, l, x, y, r, a, close);
            }
            if (close > 0.02 && !l.moons().isEmpty()) {
                moons(l, x, y, close * a);
            }
        }
        if (pick != null) {
            target();
        }
        if (route != null) {
            path(true);
        }
        if (hover != null && at.containsKey(hover) && !hover.equals(pick)) {
            Spot q = at.get(hover);
            corners(Math.floor(q.x), Math.floor(q.y), q.r + 4 + Math.sin(t * 5), state(hover).rgb, 0.8);
        }
        if (warp > 0) {
            double p = 1 - Math.abs(warp * 2 - 1);
            for (int i = 0; i < 150; i++) {
                double a = hash(i, 1, 1, 8) * TAU, d = (hash(i, 2, 1, 8) + age * 0.9) % 1, r = d * d * w * 0.7, l = p * p * 60 * d;
                cv.line(w / 2 + Math.cos(a) * r, h / 2 + Math.sin(a) * r * 0.7, w / 2 + Math.cos(a) * (r + l), h / 2 + Math.sin(a) * (r + l) * 0.7, 0xBEE1FF, p * 0.8);
            }
            if (p > 0.8) {
                cv.glow(w / 2, h / 2, Math.max(w, h) * 1.3, 0xBED7F0, (p - 0.8) * 4);
            }
        }
        cv.flush();
    }

    private static double[] light(double[] p, double close) {
        double d = Math.max(1, Math.hypot(p[0], p[1])), x = -p[0] / d * 0.8, y = -p[1] / d * 0.5 - 0.12 * close, z = 0.42 + 0.5 * close, n = Math.sqrt(x * x + y * y + z * z);
        return new double[]{x / n, y / n, z / n};
    }

    private void moons(BodyLook planet, double x, double y, double a) {
        double g = spread(planet.id());
        double[][] m = new double[planet.moons().size()][];
        for (int i = 0; i < m.length; i++) {
            double[] o = moon(planet.moons().get(i));
            double r = o[0] * g * spring(a * 1.5 - i * 0.05);
            m[i] = new double[]{r, o[1], x + Math.cos(o[1]) * r, y + Math.sin(o[1]) * r * SQ};
            String id = planet.moons().get(i);
            boolean hot = id.equals(hover) || id.equals(pick);
            int c = state(id).rgb, len = (int) Math.ceil(r * 4.4);
            for (int k = 0; k < len; k++) {
                double q = k / (double) len, b = o[1] - q * TAU, px = x + Math.cos(b) * r, py = y + Math.sin(b) * r * SQ;
                if ((k % 3 != 2 || hot) && !(Math.sin(b) < 0 && Math.hypot(px - x, py - y) < planet.big())) {
                    cv.dot(px, py, c, ((hot ? 0.8 : 0.5) * (1 - q) + 0.1) * a);
                }
            }
        }
        for (int i = 0; i < m.length; i++) {
            BodyLook l = BodyLook.get(planet.moons().get(i));
            double close = smooth(near(l.id())), mx = m[i][2], my = m[i][3], r = l.number() < 0 ? 5 + close * 10 : Ease.lerp(Math.max(3.4, l.radius() * 2.6), l.big(), close);
            boolean hidden = Math.sin(m[i][1]) < 0 && Math.hypot(mx - x, my - y) < planet.big() * 0.95;
            if (!hidden) {
                if (l.number() < 0) {
                    station(mx, my, a, close);
                } else {
                    cv.ball(l, mx, my, r, t * l.spin() * 0.25 + 0.2, light(plane(planet.id()), 1), a);
                }
                mark(l.id(), l, mx, my, r, a, close);
            }
            at.put(l.id(), new Spot(mx, my, Math.max(r, 4), hidden ? 0.3 : a));
        }
    }

    private void station(double x, double y, double a, double close) {
        int s = 1 + (int) Math.round(close * 2);
        for (int k = -3 * s; k <= 3 * s; k++) {
            for (int j = 0; j < s; j++) {
                cv.put(x + k, y + j, Math.abs(k) > s ? 0x4678C8 : 0xD7DEE4, a);
            }
        }
        for (int j = -s; j <= 2 * s; j++) {
            for (int k = 0; k < s; k++) {
                cv.put(x + k, y + j, 0xD7DEE4, a);
            }
        }
        if (Math.sin(t * 4) > 0.6) {
            cv.put(x, y - s - 1, 0xFF6B57, a);
        }
    }

    /** Shapes, not only colours: a full diamond, a hollow one, an arrow for where one is, a line. */
    private void mark(String id, BodyLook l, double x, double y, double r, double a, double close) {
        State s = state(id);
        double v = a * (1 - close) * smooth(open * 3 - 1.6), cx = Math.floor(x), cy = Math.floor(y + Math.max(r, 2) * (l.tip() ? 1.1 : 1) + 4);
        int[][] dots = switch (s) {
            case YES -> new int[][]{{0, -1}, {-1, 0}, {0, 0}, {1, 0}, {0, 1}};
            case ONE_WAY -> new int[][]{{0, -1}, {-1, 0}, {1, 0}, {0, 1}};
            case HERE -> new int[][]{{-2, 1}, {-1, 0}, {0, -1}, {1, 0}, {2, 1}};
            case NO -> new int[][]{{-1, 0}, {0, 0}, {1, 0}};
        };
        for (int[] d : dots) {
            cv.put(cx + d[0], cy + d[1] + (s == State.HERE ? Math.floor(t * 2) % 2 : 0), s.rgb, v * (s == State.NO ? 0.6 : 1));
        }
    }

    private void corners(double x, double y, double r, int rgb, double a) {
        long q = Math.round(r), l = Math.max(2, Math.round(r * 0.3));
        for (int i = -1; i <= 1; i += 2) {
            for (int j = -1; j <= 1; j += 2) {
                for (int k = 0; k < l; k++) {
                    cv.put(x + i * q - i * k, y + j * q, rgb, a);
                    cv.put(x + i * q, y + j * q - j * k, rgb, a);
                }
            }
        }
    }

    private void target() {
        Spot p = at.get(pick);
        if (p == null || near(pick) < 0.5) {
            return;
        }
        BodyLook l = BodyLook.get(pick);
        double a = smooth(near(pick) * 2 - 1), r0 = l.big();
        corners(Math.floor(p.x), Math.floor(p.y), r0 + 9 - 3 * smooth(ping * 2), state(pick).rgb, 0.85 * a);
        if (orbit && l.number() >= 0) {
            double r = r0 * 1.28, q = t * 0.5;
            for (int i = 1; i < 120; i += 2) {
                double b = i / 120.0 * TAU;
                if (!(Math.sin(b) < 0 && Math.abs(Math.cos(b) * r) < r0)) {
                    cv.dot(p.x + Math.cos(b) * r, p.y + Math.sin(b) * r * 0.34, EDGE, 0.6 * a);
                }
            }
            if (!(Math.sin(q) < 0 && Math.abs(Math.cos(q) * r) < r0)) {
                station(p.x + Math.cos(q) * r, p.y + Math.sin(q) * r * 0.34, a, 0.2);
            }
        }
    }

    // ---- the way there -----------------------------------------------------------------------------------------------

    /** As the flights go: once around where one is, along half an ellipse, once around the other. */
    private List<double[]> points() {
        List<double[]> out = new ArrayList<>();
        Spot goal = at.get(route), home = at.getOrDefault(from, at.get(top(from)));
        boolean family = top(route).equals(top(from));
        if (family || top(from).equals(focus)) {
            if (goal == null || home == null) {
                return out;
            }
            double ea = Math.atan2((goal.y - home.y) / SQ, goal.x - home.x), a0 = ea + Math.PI / 2, ra = home.r + 4, rb = goal.r * 0.62 + 5, d = Math.hypot(goal.x - home.x, (goal.y - home.y) / SQ);
            for (int i = 0; i <= 26; i++) {
                double a = a0 + Math.PI * (1.5 + 0.5 * i / 26);
                out.add(new double[]{home.x + Math.cos(a) * ra, home.y + Math.sin(a) * ra * (0.55 + 0.2 * SQ)});
            }
            double[] s = out.getLast();
            double ex = goal.x + Math.cos(ea) * rb, ey = goal.y + Math.sin(ea) * rb * 0.7;
            for (int i = 1; i <= 50; i++) {
                double k = i / 50.0, b = Math.sin(k * Math.PI) * d * 0.16 * (1 - k * 1.5);
                out.add(new double[]{Ease.lerp(s[0], ex, k) + Math.sin(ea) * b, Ease.lerp(s[1], ey, k) - Math.cos(ea) * b});
            }
            for (int i = 1; i <= 20; i++) {
                double a = ea - Math.PI * i / 20, r = rb * (1 - 0.25 * i / 20);
                out.add(new double[]{goal.x + Math.cos(a) * r, goal.y + Math.sin(a) * r * 0.7});
            }
            return out;
        }
        if (!BodyLook.group(route).id().equals(BodyLook.group(from).id())) {
            double gx = goal == null ? midX : goal.x, gy = goal == null ? midY : goal.y;
            for (int i = 0; i <= 60; i++) {
                double k = i / 60.0;
                out.add(new double[]{Ease.lerp(-6, gx, k), Ease.lerp(h * 0.82, gy, k) - Math.sin(k * Math.PI) * 26});
            }
            return out;
        }
        String fa = top(from), fb = top(route);
        double[] oa = BodyLook.group(fa).orbits().get(fa), ob = BodyLook.group(fb).orbits().get(fb);
        double ra = oa == null ? 4 : oa[0], rb = ob == null ? 13 : ob[0], a0 = oa == null ? angle(fb) + 2 : angle(fa), a1 = ob == null ? a0 + Math.PI : angle(fb), around = (a1 - a0) % TAU;
        around = around < 0 ? around + TAU : around;
        around = around < 1.1 ? around + TAU : around;
        int n = (int) Math.ceil(40 + around * 18);
        for (int i = 0; i <= n; i++) {
            double k = i / (double) n, r = 2 * ra * rb / (ra + rb + (rb - ra) * Math.cos(k * Math.PI)), a = a0 + around * k;
            out.add(new double[]{sx(Math.cos(a) * r), sy(Math.sin(a) * r * SQ)});
        }
        if (goal != null) {
            out.set(n, new double[]{goal.x, goal.y});
        }
        return out;
    }

    private void path(boolean front) {
        List<double[]> all = points();
        if (all.size() < 2) {
            return;
        }
        int c = state(route).rgb;
        double drawn = smooth((age - routeBorn - 0.25) / 1.15);
        int last = (int) Math.floor((all.size() - 1) * drawn);
        if (front) {
            if (drawn > 0 && drawn < 1) {
                cv.glow(all.get(last)[0], all.get(last)[1], 5, c, 0.6);
                cv.put(all.get(last)[0], all.get(last)[1], 0xFFFFFF, 1);
            } else if (drawn >= 1) { // a ship goes ahead and shows how it will be
                double k = (age - routeBorn - 1.6) / 4.2 % 1.25;
                if (k > 0 && k < 1) {
                    ship(all, k);
                }
            }
            return;
        }
        for (int i = 1; i <= last; i++) {
            double[] a = all.get(i - 1), b = all.get(i);
            int m = Math.clamp((int) Math.ceil(Math.hypot(b[0] - a[0], b[1] - a[1])), 1, 40);
            for (int k = 0; k < m; k++) {
                double q = (i + k / (double) m) * 1.7 - t * 7;
                cv.dot(Ease.lerp(a[0], b[0], k / (double) m), Ease.lerp(a[1], b[1], k / (double) m), c, q - Math.floor(q / 6) * 6 < 3.6 ? 0.95 : 0.2);
            }
        }
    }

    private void ship(List<double[]> all, double k) {
        double f = k * (all.size() - 1);
        int i = Math.min(all.size() - 2, (int) f);
        double[] p = all.get(i), q = all.get(i + 1);
        double x = Ease.lerp(p[0], q[0], f - i), y = Ease.lerp(p[1], q[1], f - i), g = Math.atan2(q[1] - p[1], q[0] - p[0]) + Math.PI * smooth((k - 0.56) / 0.08), ux = Math.cos(g), uy = Math.sin(g);
        for (int s = -3; s <= 3; s++) {
            cv.put(x + ux * s, y + uy * s, s > 1 ? 0xF07A3C : 0xEEF2F5, 0.85);
            if (s < 1 && s > -3) {
                cv.put(x + ux * s - uy, y + uy * s + ux, 0xBEC6CD, 0.75);
            }
        }
        if (k < 0.16 || k > 0.8) {
            for (int s = 4; s < 9 + Math.sin(age * 40) * 2; s++) {
                cv.put(x - ux * s, y - uy * s, s < 6 ? 0xFFF0C8 : 0xFF963C, 0.85 * (1 - (s - 4) / 7.0));
            }
        }
    }

    @Nullable String pickAt(double x, double y) {
        String best = null;
        double least = 7;
        for (Map.Entry<String, Spot> e : at.entrySet()) {
            Spot p = e.getValue();
            double d = Math.hypot(p.x - x, p.y - y) - p.r;
            if (p.a > 0.5 && d < least) {
                least = d;
                best = e.getKey();
            }
        }
        return best;
    }
}
