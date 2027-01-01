package dev.stellarindustries.client.ui;

import com.google.common.base.Suppliers;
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
import dev.stellarindustries.core.flight.Speed;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.registry.SIFluids;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.function.Supplier;

/** The instruments of a flight: route and phase at the top, one large message in the middle when there is something to say. */
public final class FlightHud implements HudElement {
    private static final int QUIET = Kit.PALE, TEXT = Kit.WHITE, WARM = Kit.AMBER;
    private static final Supplier<ItemStack> FUEL = Suppliers.memoize(() -> SIFluids.bucket("rocket_fuel"));
    private static final String KEY = "flight.stellar_industries.";
    private @Nullable Playhead strip; // the interface is set up before there are any files to read
    private double shown, speed, rush;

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

    /** At the top where one is on the way, with one word and one number. */
    private void strip(GuiGraphicsExtractor g, Font font, ClientFlight flight, float partial) {
        int w = Math.round(Math.min(220, g.guiWidth() - 60) * part("open", 1)), x = (g.guiWidth() - w) / 2, y = Math.round(20 + part("drop", 0));
        double in = part("text", 1), time = flight.age() + partial;
        FlightPath path = flight.path();
        FlightPhase phase = flight.phase();
        double n = flight.ticks(partial), progress = phase == FlightPhase.ARRIVAL ? 1 : path.progress(phase, n);
        if (w < 20) {
            return;
        }
        Kit.bar(g, x, y, w, 5, progress, Kit.WAY, 0, time);
        double length = path.script().length;
        for (FlightScript.Scene scene : path.script().scenes()) { // a notch where a scene ends
            int nx = (int) Math.round(x + w * path.progress(scene.end()));
            if (scene.end() < length && nx < x + w) {
                Kit.box(g, nx, y, 1, 5, 0, 0.45);
            }
        }
        int left = x - 11, right = x + w + 11, line = y + 2;
        Pixels.planet(g, left, line, 7, 1, path.origin(), in);
        Pixels.planet(g, right, line, 7, 1, path.destination(), in);
        if (path.from().station()) {
            Pixels.station(g, left, line, time, in);
        }
        if (path.to().station()) {
            Pixels.station(g, right, line, time, in);
        }
        int at = (int) Math.round(x + w * progress);
        for (int k = 0; k < 4; k++) { // a dark rim, so that the ship stands out from the bar
            Pixels.ship(g, at + (k == 0 ? 1 : k == 1 ? -1 : 0), line + (k == 2 ? 1 : k == 3 ? -1 : 0), 0, 1, 0, 0.35 * in);
        }
        Pixels.ship(g, at, line, 0, 1, flight.thrust(partial), in);
        FlightScript.Moment m = flight.now(partial).moment();
        if (phase == FlightPhase.BOARDING) {
            return;
        }
        Kit.middle(g, font, Component.translatable(KEY + "scene." + (path.script().hop ? "hop." : path.script().out ? "out." : "back.") + path.script().scene(m.t).id()), g.guiWidth() / 2, y - 14, phase == FlightPhase.IGNITION ? Kit.AMBER : Kit.WHITE, in, true);
        // near a body its height counts, and on the long way between them how far it still is
        double station = Math.hypot(m.along, m.rise);
        boolean close = m.atStation && station < Math.min(5e6, m.height), far = m.height > 3e6, high = close ? station >= 10000 : m.height >= 10000;
        double number = close ? station / (high ? 1000 : 1) : far ? path.remaining(phase, n) : high ? m.height / 1000 : m.height;
        Component unit = Component.translatable(KEY + (high ? "km" : "m"), "");
        int digits = Pixels.rollingWidth(number), all = digits + 2 + font.width(unit), nx = (g.guiWidth() - all) / 2;
        Pixels.rolling(g, font, number, nx, y + 11, 0xC8D6E0, in, true);
        g.text(font, unit, nx + all - font.width(unit), y + 11, Pixels.alpha(0xC8D6E0, in), true);

        // below, as wide as the row of things one carries: fuel and speed
        int bx = g.guiWidth() / 2 - 91, by = g.guiHeight() - 30 + (int) Math.round(34 * (1 - in));
        Kit.box(g, bx, by, 182, 22, 0, 0.6);
        Kit.box(g, bx + 1, by + 1, 180, 20, 0x8B8B8B, 0.33);
        g.item(FUEL.get(), bx + 4, by + 3);
        Kit.bar(g, bx + 25, by + 9, 64, 5, flight.fuel(), flight.fuel() < 0.25 ? Kit.LOW : Kit.FUEL, 8, time);
        double v = Speed.at(path.script(), m);
        speed += (v - speed) * (1 - Math.exp(-0.12 * flight.rate()));
        boolean slow = close && speed < 1;
        Kit.right(g, font, Component.translatable(KEY + (slow ? "ms" : "kms"), String.format(Locale.ROOT, slow && speed * 1000 >= 10 ? "%.0f" : "%.1f", slow ? speed * 1000 : speed)), bx + 176, by + 7, Kit.WHITE, in, true);
        rush += g.deltaTracker().getRealtimeDeltaTicks() * (0.3 + speed * 0.2);
        for (int i = 0; i < 3; i++) { // lines that rush by, the faster the more
            int q = (int) ((rush + i * 7) % 20);
            Kit.box(g, bx + 98 + q, by + 6 + i * 4, Math.min(5, 20 - q), 1, 0x9FE2FB, 0.25 + 0.06 * speed);
        }
    }

    private float part(String name, float otherwise) {
        return strip.clip().value(name, strip.time(1), otherwise);
    }

    private void middle(GuiGraphicsExtractor g, Minecraft game, ClientFlight flight, float partial) {
        FlightPhase phase = flight.phase();
        double n = flight.ticks(partial);
        int cx = g.guiWidth() / 2, low = g.guiHeight() - 43; // no hotbar is in the way during a flight
        switch (phase) {
            case BOARDING -> {
                RocketSpec.Verdict verdict = RocketSpec.Verdict.values()[Math.clamp(flight.verdict(), 0, RocketSpec.Verdict.values().length - 1)];
                boolean free = game.player.hasInfiniteMaterials(), kit = flight.needsKit() && !free, can = !kit && (verdict.canGo() || free);
                Component say = kit ? Component.translatable(KEY + "verdict.needs_kit") : !can ? Component.translatable(KEY + "verdict." + verdict.name().toLowerCase(Locale.ROOT))
                        : Component.translatable(KEY + (flight.warned() ? "hint.anyway" : "hint.launch"), game.options.keyJump.getTranslatedKeyMessage());
                Checklist.board(g, game.font, game.player, flight, Component.translatable(KEY + flight.path().to().id()), say, can, Ease.smooth(flight.held(partial)), Component.translatable(KEY + "hint.stars", RouteMap.KEY.getTranslatedKeyMessage()), shown);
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
                large(g, game.font, Component.translatable(KEY + flight.path().to().id()), cx, g.guiHeight() / 2 - 46, 2.2 + 0.25 * (1 - Ease.smooth(Ease.ramp(0, 0.4, t))), TEXT, Ease.ramp(0, 0.25, t));
            }
            default -> {
            }
        }
    }

    /** Before one gets out: only if something is missing, otherwise nothing should cover the view. */
    private static void lacking(GuiGraphicsExtractor g, Minecraft game, ClientFlight flight, double in) {
        if (Checklist.risky(game.player, flight, true)) {
            Checklist.missing(g, game.font, game.player, flight, in);
        }
    }

    private static void hint(GuiGraphicsExtractor g, Font font, Component text, int cx, int y, int rgb, double alpha) {
        Kit.middle(g, font, text, cx, y, rgb, alpha, true);
    }

    private static void large(GuiGraphicsExtractor g, Font font, Component text, int cx, int cy, double size, int rgb, double alpha) {
        if (alpha > 0.03) {
            g.pose().pushMatrix();
            g.pose().translate(cx, cy);
            g.pose().scale((float) size, (float) size);
            Kit.middle(g, font, text, 0, -4, rgb, alpha, true);
            g.pose().popMatrix();
        }
    }
}
