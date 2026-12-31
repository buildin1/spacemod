package dev.stellarindustries.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.core.flight.FlightPath;
import dev.stellarindustries.core.flight.FlightPhase;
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
            on = !on;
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
        int unit = Math.max(1, h / 130), cy = h / 2 + 12;
        int ax = w / 7, bx = w - w / 7;
        Pixels.planet(g, ax, cy + 14, 15, unit, path.origin(), 1);
        Pixels.planet(g, bx, cy - 14, 15, unit, path.destination(), 1);
        if (path.from().station()) {
            Pixels.station(g, ax, cy + 14 - 8 * unit, flight.age() + partial, 1);
        }
        if (path.to().station()) {
            Pixels.station(g, bx, cy - 14 - 8 * unit, flight.age() + partial, 1);
        }
        double x0 = ax + 17 * unit, y0 = cy + 4, x1 = w / 2.0, y1 = cy - h * 0.34, x2 = bx - 17 * unit, y2 = cy - 4;
        double n = flight.ticks(partial), t = span(path, flight.phase(), n);
        for (int i = 0; i <= 60; i++) {
            double u = i / 60.0;
            int x = (int) Math.round(bend(x0, x1, x2, u)), y = (int) Math.round(bend(y0, y1, y2, u));
            g.fill(x, y, x + 1, y + 1, u <= t ? 0xFF4FC3E8 : 0x708FA3B3);
        }
        double x = bend(x0, x1, x2, t), y = bend(y0, y1, y2, t);
        double ahead = Math.atan2(bend(y0, y1, y2, t + 0.01) - y, bend(x0, x1, x2, t + 0.01) - x);
        double flip = path.sky(flight.phase(), n).flip(); // engines first on the way down
        Pixels.ship(g, x, y, ahead + Math.PI * flip, Math.max(1, unit), flight.thrust(partial), 1);
        var font = Minecraft.getInstance().font;
        g.centeredText(font, Component.translatable("flight.stellar_industries." + path.from().id()), ax, cy + 20 + 15 * unit, 0xFFE6EEF4);
        g.centeredText(font, Component.translatable("flight.stellar_industries." + path.to().id()), bx, cy - 8 + 15 * unit, 0xFFE6EEF4);
    }

    /** 0..1 along the arc between the two bodies. */
    private static double span(FlightPath path, FlightPhase phase, double ticks) {
        double from = path.progress(FlightPhase.ORBIT, 0), to = path.progress(FlightPhase.LANDING, 0);
        return Math.clamp((path.progress(phase, ticks) - from) / (to - from), 0, 1);
    }

    private static double bend(double a, double b, double c, double t) {
        return (1 - t) * (1 - t) * a + 2 * t * (1 - t) * b + t * t * c;
    }
}
