package dev.stellarindustries.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.client.map.StarMapScreen;
import dev.stellarindustries.core.flight.Body;
import dev.stellarindustries.core.flight.FlightPath;
import dev.stellarindustries.core.flight.FlightPhase;
import dev.stellarindustries.core.flight.FlightScript;
import dev.stellarindustries.core.math.Ease;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** The flight as a flat map, for weak computers: nothing of space has to be drawn behind it. */
public final class RouteMap {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(StellarIndustries.id("main"));
    public static final KeyMapping KEY = new KeyMapping("key.stellar_industries.route_map", InputConstants.KEY_M, CATEGORY);
    private static boolean on;

    private RouteMap() {
    }

    public static void tick() {
        while (KEY.consumeClick()) {
            Minecraft game = Minecraft.getInstance();
            if (ClientFlight.underway()) {
                on = !on;
            } else if (game.player != null && game.gui.screen() == null) {
                game.gui.setScreen(new StarMapScreen());
            }
        }
    }

    /** For tests. */
    public static void show(boolean show) {
        on = show;
    }

    /** The map hides everything behind it. Only while there is no ground to see. */
    public static boolean covers() {
        ClientFlight flight = ClientFlight.flying();
        if (!on || flight == null) {
            return false;
        }
        FlightPhase p = flight.phase();
        return p == FlightPhase.ORBIT || p == FlightPhase.CRUISE || p == FlightPhase.APPROACH;
    }

    static void draw(GuiGraphicsExtractor g, ClientFlight flight, float partial) {
        int w = g.guiWidth(), h = g.guiHeight();
        g.fillGradient(0, 0, w, h, 0xFF060A14, 0xFF0B1424);
        for (int x = w % 32 / 2; x < w; x += 32) {
            g.fill(x, 0, x + 1, h, 0x141E90C8);
        }
        for (int y = h % 32 / 2; y < h; y += 32) {
            g.fill(0, y, w, y + 1, 0x141E90C8);
        }
        long seed = 77;
        for (int i = 0; i < 90; i++) {
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            int x = (int) Math.floorMod(seed >>> 20, (long) w), y = (int) Math.floorMod(seed >>> 40, (long) h);
            double twinkle = 0.35 + 0.3 * Math.sin((flight.age() + partial) * 0.05 + i);
            g.fill(x, y, x + 1, y + 1, Pixels.alpha(0xCFE4FF, twinkle));
        }
        FlightPath path = flight.path();
        FlightScript script = path.script();
        if (script.hop) {
            hop(g, flight, partial, w, h);
            return;
        }
        Chart chart = new Chart(script, w, h);
        int unit = Math.max(1, h / 130), cells = Math.max(8, (int) Math.round(chart.earthSize / unit)), small = Math.max(5, (int) Math.round(chart.moonSize / unit));
        Pixels.planet(g, chart.earthX, chart.middle, cells, unit, Body.EARTH, 1);
        Pixels.planet(g, chart.moonX, chart.middle, small, unit, Body.MOON, 1);
        FlightScript.Moment now = flight.now(partial).moment();
        double[] last = null;
        for (double t = 0; t <= script.length; t += 0.25) { // the true way, only that distances are drawn by their size and not by their length
            double[] p = chart.at(script.x(t), script.y(t));
            if (last == null || Math.hypot(p[0] - last[0], p[1] - last[1]) >= unit + 0.5) {
                int x = (int) Math.round(p[0]), y = (int) Math.round(p[1]);
                boolean flown = t <= now.t;
                g.fill(x, y, x + unit, y + unit, flown && script.thrust(t) > 0.05 ? 0xFFFF9A3C : flown ? 0xFF4FC3E8 : 0x808FA3B3);
                last = p;
            }
        }
        double near = Math.min(Math.hypot(now.x - script.earthX, now.y - script.earthY), Math.hypot(now.x - script.moonX, now.y - script.moonY)) * 0.01;
        double[] p = chart.at(now.x, now.y), e = chart.at(now.x + Math.cos(now.nose) * near, now.y + Math.sin(now.nose) * near);
        Pixels.ship(g, p[0], p[1], Math.atan2(e[1] - p[1], e[0] - p[0]), Math.max(1, unit), now.thrust, 1);
        var font = Minecraft.getInstance().font;
        g.centeredText(font, Component.translatable("flight.stellar_industries.earth"), chart.earthX, chart.middle + cells * unit + 6, 0xFFE6EEF4);
        g.centeredText(font, Component.translatable("flight.stellar_industries.moon"), chart.moonX, chart.middle + small * unit + 6, 0xFFE6EEF4);
    }

    /** To a station one only goes around one body, which has the middle of the picture to itself. */
    private static void hop(GuiGraphicsExtractor g, ClientFlight flight, float partial, int w, int h) {
        FlightScript s = flight.path().script();
        Body body = flight.path().destination();
        int unit = Math.max(1, h / 120), cells = Math.max(9, Math.round(h * 0.25f / unit)), cx = w / 2, cy = h / 2 + 4;
        double ground = cells * unit, orbit = ground * 1.42, top = body.orbit() * 1000;
        Pixels.planet(g, cx, cy, cells, unit, body, 1);
        for (int i = 0; i < 120; i++) {
            double a = i * Math.PI / 60;
            dot(g, cx + Math.cos(a) * orbit, cy - Math.sin(a) * orbit, unit, 0x405F7A8C);
        }
        // what has happened at the place of the pad stays at the top of the picture
        double turn = Math.PI / 2 - s.firstSite();
        FlightScript.Moment now = flight.now(partial).moment();
        double[] last = null;
        for (double t = s.start; t <= s.length; t += 0.1) {
            FlightScript.Moment m = s.sample(t);
            double r = ground + (orbit - ground) * Math.pow(Math.clamp(m.height / top, 0, 1), 0.6), x = cx + Math.cos(m.angle + turn) * r, y = cy - Math.sin(m.angle + turn) * r;
            if (last == null || Math.hypot(x - last[0], y - last[1]) >= unit * 2) {
                dot(g, x, y, unit, t > now.t ? 0x808FA3B3 : m.thrust > 0.05 ? 0xFFFF9A3C : 0xFF4FC3E8);
                last = new double[]{x, y};
            }
        }
        double station = (s.up ? s.lastSite() : s.firstSite()) + turn, r = ground + (orbit - ground) * Math.pow(Math.clamp(now.height / top, 0, 1), 0.6), a = now.angle + turn;
        Pixels.station(g, (int) Math.round(cx + Math.cos(station) * orbit), (int) Math.round(cy - Math.sin(station) * orbit), flight.age() + partial, 1);
        Pixels.ship(g, cx + Math.cos(a) * r, cy - Math.sin(a) * r, -(now.nose + turn), Math.max(1, unit), now.thrust, 1);
        var font = Minecraft.getInstance().font;
        g.centeredText(font, Component.translatable("flight.stellar_industries." + flight.path().to().id()), cx, h - 46, 0xFFE6EEF4);
    }

    private static void dot(GuiGraphicsExtractor g, double x, double y, int unit, int color) {
        int px = (int) Math.round(x), py = (int) Math.round(y);
        g.fill(px, py, px + unit, py + unit, color);
    }

    /** Puts the way on the flat picture. Around each body the logarithm of the distance counts, so that orbit and long way both have room. */
    private static final class Chart {
        final int earthX, moonX, middle;
        final double earthSize, moonSize, half;
        private final FlightScript s;

        Chart(FlightScript s, int w, int h) {
            this.s = s;
            earthSize = h * 0.15;
            moonSize = h * 0.09;
            earthX = (int) Math.round(w * 0.2);
            moonX = (int) Math.round(w * 0.82);
            middle = h / 2 + 8;
            half = w * 0.52;
        }

        private double[] around(double dx, double dy, double d, double radius, double x, double base, double reach) {
            double q = base + (reach - base) * Math.log(Math.max(d / radius, 1)) / Math.log(192_000 / radius);
            return new double[]{x + dx / d * q, middle - dy / d * q};
        }

        double[] at(double x, double y) {
            double ax = x - s.earthX, ay = y - s.earthY, bx = x - s.moonX, by = y - s.moonY, da = Math.hypot(ax, ay), db = Math.hypot(bx, by);
            double[] p = around(ax, ay, da, Body.EARTH.radius(), earthX, earthSize, half - earthX), q = around(bx, by, db, Body.MOON.radius(), moonX, moonSize, moonX - half);
            double k = Ease.smooth(Ease.ramp(-0.9, 0.9, Math.log(da / db)));
            return new double[]{Ease.lerp(p[0], q[0], k), Ease.lerp(p[1], q[1], k)};
        }
    }
}
