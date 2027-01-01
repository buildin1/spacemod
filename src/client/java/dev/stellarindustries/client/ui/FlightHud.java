package dev.stellarindustries.client.ui;

import dev.stellarindustries.client.anim.ClipFile;
import dev.stellarindustries.client.anim.Cues;
import dev.stellarindustries.client.flight.Checklist;
import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.client.flight.ShipCamera;
import dev.stellarindustries.client.render.Clouds;
import dev.stellarindustries.core.anim.Playhead;
import dev.stellarindustries.core.flight.FlightPath;
import dev.stellarindustries.core.flight.FlightPhase;
import dev.stellarindustries.core.flight.FlightScript;
import dev.stellarindustries.core.flight.RocketSpec;
import dev.stellarindustries.core.math.Ease;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/** The instruments of a flight: route and phase at the top, one large message in the middle when there is something to say. */
public final class FlightHud implements HudElement {
    private static final int PANEL = 0x0C131C, EDGE = 0x4FC3E8, TEXT = 0xE6EEF4, QUIET = 0x8FA3B3, WARM = 0xFFB347, BAD = 0xFF6B57, GOOD = 0x7CE0A0;
    private static final String KEY = "flight.stellar_industries.";
    private @Nullable Playhead strip; // the interface is set up before there are any files to read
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
            strip = null;
            return;
        }
        if (strip == null) {
            strip = new Playhead(ClipFile.get("ui/flight_strip"));
        }
        strip.advance(delta.getRealtimeDeltaTicks(), cue -> Cues.play(cue, game.player));
        float partial = delta.getGameTimeDeltaPartialTick(false);
        double white = ShipCamera.shot() != null && flight.phase().flying() ? Clouds.veil(flight.now(partial), ShipCamera.shot().at()) : 0;
        if (white > 0.005) { // in the middle of a cloud
            double[] edge = flight.now(partial).light().skyEdge;
            int c = (int) Math.round(255 * (0.45 * edge[0] + 0.55 * flight.now(partial).light().day)) << 16 | (int) Math.round(255 * (0.45 * edge[1] + 0.55 * flight.now(partial).light().day)) << 8 | (int) Math.round(255 * (0.45 * edge[2] + 0.55 * flight.now(partial).light().day));
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), Pixels.alpha(c, white));
        }
        if (RouteMap.covers()) {
            RouteMap.draw(g, flight, partial);
        }
        strip(g, game.font, flight, partial);
        middle(g, game, flight, partial);
    }

    private void strip(GuiGraphicsExtractor g, Font font, ClientFlight flight, float partial) {
        int most = Math.min(300, g.guiWidth() - 24), h = 38, w = Math.round(most * part("open", 1)), x = (g.guiWidth() - w) / 2, y = Math.round(6 + part("drop", 0));
        double panel = part("panel", 1), in = part("text", 1);
        g.fill(x, y, x + w, y + h, Pixels.alpha(PANEL, 0.72 * panel));
        g.fill(x, y + h - 1, x + w, y + h, Pixels.alpha(EDGE, 0.55 * panel));
        corners(g, x, y, w, h, part("corners", 1));
        if (in < 0.03) {
            return;
        }
        FlightPath path = flight.path();
        FlightPhase phase = flight.phase();
        double n = flight.ticks(partial), progress = phase == FlightPhase.ARRIVAL ? 1 : path.progress(phase, n);

        int left = x + 16, right = x + w - 16, line = y + 12;
        Pixels.planet(g, left, line, 7, 1, path.origin(), in);
        Pixels.planet(g, right, line, 7, 1, path.destination(), in);
        if (path.from().station()) {
            Pixels.station(g, left, line, flight.age() + partial, in);
        }
        if (path.to().station()) {
            Pixels.station(g, right, line, flight.age() + partial, in);
        }
        int a = left + 12, b = right - 12, at = (int) Math.round(a + (b - a) * progress);
        g.fill(a, line, b, line + 1, Pixels.alpha(QUIET, 0.4 * in));
        g.fill(a, line, at, line + 1, Pixels.alpha(EDGE, 0.95 * in));
        double length = path.script().length;
        for (FlightScript.Scene scene : path.script().scenes()) { // a notch where a scene ends
            int nx = (int) Math.round(a + (b - a) * path.progress(scene.end()));
            if (scene.end() < length && nx < b) {
                g.fill(nx, line - 2, nx + 1, line + 3, Pixels.alpha(nx <= at ? EDGE : QUIET, 0.7 * in));
            }
        }
        Pixels.ship(g, at, line, 0, 1, flight.thrust(partial), in);

        int row = y + 25;
        FlightScript.Moment m = flight.now(partial).moment();
        boolean under = phase != FlightPhase.BOARDING;
        Component name = Component.translatable(under ? KEY + "scene." + (path.script().out ? "out." : "back.") + path.script().scene(m.t).id() : KEY + "phase.boarding");
        // near a body its height counts, and on the long way between them how far it still is
        boolean far = m.height > 3e6, high = m.height >= 10000;
        double number = far ? path.remaining(phase, n) : high ? m.height / 1000 : m.height;
        Component before = Component.translatable(KEY + (far ? "left" : "height")), unit = Component.translatable(KEY + (high ? "km" : "m"), "");
        int numberWidth = Pixels.rollingWidth(number), all3 = font.width(before) + 4 + numberWidth + 2 + font.width(unit), mx = x + 8;
        g.text(font, before, mx, row, Pixels.alpha(QUIET, in), false);
        Pixels.rolling(g, font, number, mx + font.width(before) + 4, row, TEXT, in);
        g.text(font, unit, mx + all3 - font.width(unit), row, Pixels.alpha(TEXT, in), false);
        Component fuel = Component.translatable(KEY + "fuel");
        int bar = 36, fx = x + w - 8 - bar;
        g.text(font, fuel, fx - 4 - font.width(fuel), row, Pixels.alpha(QUIET, in), false);
        int wide = font.width(name), middle = Math.max(mx + all3 + 8 + wide / 2, Math.min(x + w / 2 + 8, fx - 12 - font.width(fuel) - wide / 2)); // between the number and the fuel, never over either
        g.centeredText(font, name, middle, row, Pixels.alpha(phase == FlightPhase.IGNITION ? WARM : TEXT, in));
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

    private float part(String name, float otherwise) {
        return strip.clip().value(name, strip.time(1), otherwise);
    }

    static Component kilometres(double km) {
        return Component.translatable(KEY + "km", String.format(Locale.ROOT, "%,d", Math.round(km)));
    }

    /** Where to: the name slides to the side when one goes on to the next place. */
    private void where(GuiGraphicsExtractor g, Minecraft game, ClientFlight flight, int cx, int y) {
        Component name = Component.translatable(KEY + "to", Component.translatable(KEY + flight.path().to().id()));
        int w = Math.max(110, game.font.width(name) + 44);
        g.fill(cx - w / 2, y - 5, cx + w / 2, y + 13, Pixels.alpha(PANEL, 0.72 * shown));
        g.fill(cx - w / 2, y + 12, cx + w / 2, y + 13, Pixels.alpha(EDGE, 0.7 * shown));
        g.enableScissor(cx - w / 2 + 14, y - 4, cx + w / 2 - 14, y + 12);
        g.text(game.font, name, cx - game.font.width(name) / 2 + Math.round(flight.turned() * 40), y, Pixels.alpha(TEXT, shown * (1 - 0.7 * Math.abs(flight.turned()))), false);
        g.disableScissor();
        for (int side = -1; side <= 1; side += 2) {
            double push = Math.max(0, flight.turned() * side);
            int ax = cx + side * (w / 2 - 8) + (int) Math.round(side * 3 * push);
            for (int i = 0; i < 4; i++) {
                int x = ax - side * i;
                g.fill(x, y + 3 - i, x + 1, y + 4 + i, Pixels.alpha(push > 0.1 ? WARM : EDGE, shown));
            }
        }
    }

    private void middle(GuiGraphicsExtractor g, Minecraft game, ClientFlight flight, float partial) {
        FlightPhase phase = flight.phase();
        double n = flight.ticks(partial);
        int cx = g.guiWidth() / 2, low = g.guiHeight() - (phase == FlightPhase.BOARDING ? 74 : 30); // no hotbar is in the way during a flight
        switch (phase) {
            case BOARDING -> {
                where(g, game, flight, cx, low - 30);
                if (flight.needsKit() && !game.player.hasInfiniteMaterials()) {
                    hint(g, game.font, Component.translatable(KEY + "verdict.needs_kit"), cx, low, WARM, shown);
                    return;
                }
                RocketSpec.Verdict verdict = RocketSpec.Verdict.values()[Math.clamp(flight.verdict(), 0, RocketSpec.Verdict.values().length - 1)];
                if (!verdict.canGo() && !game.player.hasInfiniteMaterials()) {
                    hint(g, game.font, Component.translatable(KEY + "verdict." + verdict.name().toLowerCase(Locale.ROOT)), cx, low, BAD, shown);
                    return;
                }
                float held = flight.held(partial);
                Checklist.draw(g, game.font, game.player, flight, false, shown);
                hint(g, game.font, flight.warned() ? Component.translatable("gui.stellar_industries.check.again") : Component.translatable(KEY + "hint.launch", game.options.keyJump.getTranslatedKeyMessage()), cx, low, flight.warned() ? BAD : TEXT, shown);
                int w = 120;
                g.fill(cx - w / 2, low + 13, cx + w / 2, low + 15, Pixels.alpha(QUIET, 0.35 * shown));
                if (held > 0) {
                    g.fill(cx - w / 2, low + 13, (int) Math.round(cx - w / 2.0 + w * Ease.smooth(held)), low + 15, Pixels.alpha(WARM, shown));
                }
            }
            case IGNITION -> {
                double left = (flight.path().times().of(FlightPhase.IGNITION) - n) / 20, part = left - Math.floor(left);
                int number = (int) Math.floor(left) + 1;
                large(g, game.font, Component.literal(String.valueOf(number)), cx, g.guiHeight() / 2 - 40, 4 + 1.6 * Math.pow(part, 6), WARM, Math.min(1, 1.6 * (part + 0.15)));
                hint(g, game.font, Component.translatable(KEY + "hint.abort", game.options.keyShift.getTranslatedKeyMessage()), cx, low, QUIET, 1);
            }
            case ORBIT -> hint(g, game.font, Component.translatable(KEY + "hint.map", RouteMap.KEY.getTranslatedKeyMessage()), cx, low, QUIET, Ease.ramp(20, 40, n));
            case CRUISE -> {
                if (flight.rate() > 1) {
                    hint(g, game.font, Component.literal("▶▶ ×" + flight.rate()), cx, low, WARM, 1);
                } else if (flight.mayHurry()) {
                    double t = flight.now(partial).t(), fade = flight.path().script().out ? 1 - Ease.ramp(66, 68, t) : 1 - Ease.ramp(48, 50, t);
                    hint(g, game.font, Component.translatable(KEY + "hint.hurry", game.options.keyJump.getTranslatedKeyMessage()), cx, low, QUIET, fade);
                }
            }
            case LANDING -> lacking(g, game, flight, 1);
            case APPROACH -> {
                lacking(g, game, flight, Ease.ramp(5, 25, n));
                if (flight.waiting()) {
                    hint(g, game.font, Component.translatable(KEY + "waiting"), cx, low, QUIET, 0.7 + 0.3 * Math.sin(flight.age() * 0.15));
                }
            }
            case ARRIVAL -> {
                double t = n / flight.path().times().of(FlightPhase.ARRIVAL);
                large(g, game.font, Component.translatable(KEY + "landed", Component.translatable(KEY + flight.path().destination().id())), cx, g.guiHeight() / 2 - 46, 2.2 + 0.25 * (1 - Ease.smooth(Ease.ramp(0, 0.4, t))), TEXT, Ease.ramp(0, 0.25, t));
            }
            default -> {
            }
        }
    }

    /** Before one gets out: only if something is missing, otherwise nothing should cover the view. */
    private static void lacking(GuiGraphicsExtractor g, Minecraft game, ClientFlight flight, double in) {
        if (Checklist.risky(game.player, flight, true)) {
            Checklist.draw(g, game.font, game.player, flight, true, in);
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
