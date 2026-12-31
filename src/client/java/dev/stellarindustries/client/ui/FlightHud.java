package dev.stellarindustries.client.ui;

import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.core.flight.FlightPath;
import dev.stellarindustries.core.flight.FlightPhase;
import dev.stellarindustries.core.flight.RocketSpec;
import dev.stellarindustries.core.math.Ease;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/** The instruments of a flight: route and phase at the top, one large message in the middle when there is something to say. */
public final class FlightHud implements HudElement {
    private static final int PANEL = 0x0C131C, EDGE = 0x4FC3E8, TEXT = 0xE6EEF4, QUIET = 0x8FA3B3, WARM = 0xFFB347, BAD = 0xFF6B57, GOOD = 0x7CE0A0;
    private static final String KEY = "flight.stellar_industries.";
    private double shown;

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        DeltaTracker delta = g.deltaTracker();
        ClientFlight flight = ClientFlight.get();
        Minecraft game = Minecraft.getInstance();
        boolean on = flight != null && flight.path() != null && game.player != null;
        double step = delta.getRealtimeDeltaTicks() / 9.0;
        shown = Math.clamp(shown + (on ? step : -1), 0, 1);
        if (!on) {
            return;
        }
        float partial = delta.getGameTimeDeltaPartialTick(false);
        if (RouteMap.covers()) {
            RouteMap.draw(g, flight, partial);
        }
        strip(g, game.font, flight, partial);
        middle(g, game, flight, partial);
    }

    private void strip(GuiGraphicsExtractor g, Font font, ClientFlight flight, float partial) {
        double in = Ease.smoother(shown);
        int w = Math.min(280, g.guiWidth() - 24), h = 38, x = (g.guiWidth() - w) / 2, y = (int) Math.round(6 - (1 - in) * 50);
        g.fill(x, y, x + w, y + h, Pixels.alpha(PANEL, 0.72 * in));
        g.fill(x, y + h - 1, x + w, y + h, Pixels.alpha(EDGE, 0.55 * in));
        corners(g, x, y, w, h, in);
        FlightPath path = flight.path();
        FlightPhase phase = flight.phase();
        double n = flight.ticks(partial), progress = phase == FlightPhase.ARRIVAL ? 1 : path.progress(phase, n);

        int left = x + 16, right = x + w - 16, line = y + 12;
        Pixels.planet(g, left, line, 7, 1, path.origin(), in);
        Pixels.planet(g, right, line, 7, 1, path.destination(), in);
        int a = left + 12, b = right - 12, at = (int) Math.round(a + (b - a) * progress);
        g.fill(a, line, b, line + 1, Pixels.alpha(QUIET, 0.4 * in));
        g.fill(a, line, at, line + 1, Pixels.alpha(EDGE, 0.95 * in));
        double sum = 0, all = 0;
        for (int i = FlightPhase.IGNITION.ordinal(); i <= FlightPhase.LANDING.ordinal(); i++) {
            all += path.times().of(FlightPhase.values()[i]);
        }
        for (int i = FlightPhase.IGNITION.ordinal(); i < FlightPhase.LANDING.ordinal(); i++) { // a notch where a phase ends
            sum += path.times().of(FlightPhase.values()[i]);
            int nx = (int) Math.round(a + (b - a) * sum / all);
            g.fill(nx, line - 2, nx + 1, line + 3, Pixels.alpha(nx <= at ? EDGE : QUIET, 0.7 * in));
        }
        Pixels.ship(g, at, line, 0, 1, flight.thrust(partial), in);

        int row = y + 25;
        Component name = Component.translatable(KEY + "phase." + phase.id());
        g.text(font, name, x + 8, row, Pixels.alpha(phase == FlightPhase.IGNITION ? WARM : TEXT, in), false);
        String big = phase.where() == FlightPhase.Where.SPACE || phase == FlightPhase.APPROACH ? null : metres(flight, partial);
        Component middle = big != null ? Component.translatable(KEY + "height").append(" ").append(Component.translatable(KEY + "m", big))
                : Component.translatable(KEY + "left").append(" ").append(kilometres(path.remaining(phase, n)));
        g.centeredText(font, middle, x + w / 2, row, Pixels.alpha(TEXT, in));
        Component fuel = Component.translatable(KEY + "fuel");
        int bar = 36, fx = x + w - 8 - bar;
        g.text(font, fuel, fx - 4 - font.width(fuel), row, Pixels.alpha(QUIET, in), false);
        int c = flight.fuel() < 0.25 ? BAD : flight.fuel() < 0.5 ? WARM : GOOD, cells = 9;
        for (int i = 0; i < cells; i++) {
            boolean full = i < Math.round(flight.fuel() * cells);
            g.fill(fx + i * 4, row, fx + i * 4 + 3, row + 7, Pixels.alpha(full ? c : QUIET, (full ? 0.95 : 0.25) * in));
        }
    }

    private static void corners(GuiGraphicsExtractor g, int x, int y, int w, int h, double in) {
        int c = Pixels.alpha(EDGE, 0.9 * in);
        for (int k = 0; k < 4; k++) {
            int cx = k % 2 == 0 ? x : x + w - 5, cy = k < 2 ? y : y + h - 1, vx = k % 2 == 0 ? x : x + w - 1, vy = k < 2 ? y : y + h - 5;
            g.fill(cx, cy, cx + 5, cy + 1, c);
            g.fill(vx, vy, vx + 1, vy + 5, c);
        }
    }

    private static String metres(ClientFlight flight, float partial) {
        return String.format(Locale.ROOT, "%,d", Math.round(FlightPath.kilometres(flight.path().climb(flight.phase(), flight.ticks(partial))) * 1000));
    }

    static Component kilometres(double km) {
        return Component.translatable(KEY + "km", String.format(Locale.ROOT, "%,d", Math.round(km)));
    }

    private void middle(GuiGraphicsExtractor g, Minecraft game, ClientFlight flight, float partial) {
        FlightPhase phase = flight.phase();
        double n = flight.ticks(partial);
        int cx = g.guiWidth() / 2, low = g.guiHeight() - 74;
        switch (phase) {
            case BOARDING -> {
                RocketSpec.Verdict verdict = RocketSpec.Verdict.values()[Math.clamp(flight.verdict(), 0, RocketSpec.Verdict.values().length - 1)];
                if (!verdict.canGo() && !game.player.hasInfiniteMaterials()) {
                    hint(g, game.font, Component.translatable(KEY + "verdict." + verdict.name().toLowerCase(Locale.ROOT)), cx, low, BAD, shown);
                    return;
                }
                float held = flight.held(partial);
                hint(g, game.font, Component.translatable(KEY + "hint.launch", game.options.keyJump.getTranslatedKeyMessage()), cx, low, TEXT, shown);
                int w = 120;
                g.fill(cx - w / 2, low + 13, cx + w / 2, low + 15, Pixels.alpha(QUIET, 0.35 * shown));
                if (held > 0) {
                    g.fill(cx - w / 2, low + 13, (int) Math.round(cx - w / 2.0 + w * Ease.smooth(held)), low + 15, Pixels.alpha(WARM, shown));
                }
            }
            case IGNITION -> {
                double left = (flight.path().times().ignition() - n) / 20, part = left - Math.floor(left);
                int number = (int) Math.floor(left) + 1;
                large(g, game.font, Component.literal(String.valueOf(number)), cx, g.guiHeight() / 2 - 40, 4 + 1.6 * Math.pow(part, 6), WARM, Math.min(1, 1.6 * (part + 0.15)));
                hint(g, game.font, Component.translatable(KEY + "hint.abort", game.options.keyShift.getTranslatedKeyMessage()), cx, low, QUIET, 1);
            }
            case ORBIT -> hint(g, game.font, Component.translatable(KEY + "hint.map", RouteMap.KEY.getTranslatedKeyMessage()), cx, low, QUIET, Ease.ramp(20, 40, n));
            case CRUISE -> {
                if (flight.rate() > 1) {
                    hint(g, game.font, Component.literal("▶▶ ×" + flight.rate()), cx, low, WARM, 1);
                } else {
                    double fade = 1 - Ease.ramp(120, 160, n);
                    hint(g, game.font, Component.translatable(KEY + "hint.hurry", game.options.keyJump.getTranslatedKeyMessage()), cx, low, QUIET, fade);
                }
            }
            case APPROACH -> {
                if (flight.waiting()) {
                    hint(g, game.font, Component.translatable(KEY + "waiting"), cx, low, QUIET, 0.7 + 0.3 * Math.sin(flight.age() * 0.15));
                }
            }
            case ARRIVAL -> {
                double t = n / flight.path().times().arrival();
                large(g, game.font, Component.translatable(KEY + "landed", Component.translatable(KEY + flight.path().destination().id())), cx, g.guiHeight() / 2 - 46, 2.2 + 0.25 * (1 - Ease.smooth(Ease.ramp(0, 0.4, t))), TEXT, Ease.ramp(0, 0.25, t));
            }
            default -> {
            }
        }
    }

    private static void hint(GuiGraphicsExtractor g, Font font, Component text, int cx, int y, int rgb, double alpha) {
        if (alpha > 0.03) {
            int w = font.width(text) / 2 + 6;
            g.fill(cx - w, y - 4, cx + w, y + 11, Pixels.alpha(PANEL, 0.5 * alpha));
            g.centeredText(font, text, cx, y, Pixels.alpha(rgb, alpha));
        }
    }

    private static void large(GuiGraphicsExtractor g, Font font, Component text, int cx, int cy, double size, int rgb, double alpha) {
        if (alpha > 0.03) {
            g.pose().pushMatrix();
            g.pose().translate(cx, cy);
            g.pose().scale((float) size, (float) size);
            g.centeredText(font, text, 0, -4, Pixels.alpha(rgb, alpha));
            g.pose().popMatrix();
        }
    }
}
