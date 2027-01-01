package dev.stellarindustries.client.flight;

import dev.stellarindustries.client.life.LifeHud;
import dev.stellarindustries.client.ui.Pixels;
import dev.stellarindustries.client.ui.WindowScreen;
import dev.stellarindustries.core.flight.Stop;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.life.Gear;
import dev.stellarindustries.registry.SIItems;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

/** What somebody should have before the engine starts, and again before they step out. */
public final class Checklist {
    private static final String KEY = "gui.stellar_industries.check";
    /** Ten minutes are enough for a first look around. */
    private static final int OXYGEN = 600;

    /** @param needed without it one does not last long, the others are only good to have */
    record Row(Component name, boolean fine, boolean needed, Component state) {
    }

    private Checklist() {
    }

    static List<Row> rows(Player p, ClientFlight flight, boolean landing) {
        List<Row> all = new ArrayList<>();
        if (flight.path().to() == Stop.EARTH) {
            return all;
        }
        Gear gear = Gear.of(p);
        Component missing = Component.translatable(KEY + ".missing"), nice = Component.translatable(KEY + ".optional");
        all.add(new Row(Component.translatable(KEY + ".suit"), gear.closed(), true, gear.closed() ? Component.literal("✔") : missing));
        all.add(new Row(Component.translatable(KEY + ".oxygen"), gear.oxygen() >= OXYGEN, true, gear.oxygen() > 0 ? Component.literal(LifeHud.clock(gear.oxygen())) : missing));
        boolean back = flight.fuel() >= (landing ? 0.445 : 0.895);
        all.add(new Row(Component.translatable(KEY + ".fuel"), back, true, Component.literal(Math.round(flight.fuel() * 100) + "%")));
        boolean beacon = p.getInventory().contains(s -> s.is(SIItems.RESCUE_BEACON));
        all.add(new Row(Component.translatable(KEY + ".beacon"), beacon, false, beacon ? Component.literal("✔") : nice));
        return all;
    }

    /** Whether somebody should think again before this launch. */
    public static boolean risky(Player p, ClientFlight flight, boolean landing) {
        return !p.isCreative() && !p.isSpectator() && rows(p, flight, landing).stream().anyMatch(r -> r.needed && !r.fine);
    }

    public static void draw(GuiGraphicsExtractor g, Font font, Player p, ClientFlight flight, boolean landing, double a) {
        List<Row> rows = rows(p, flight, landing);
        if (rows.isEmpty() || a < 0.03) {
            return;
        }
        int w = Math.max(128, 31 + rows.stream().mapToInt(r -> font.width(r.name) + font.width(r.state)).max().orElse(0)), h = 20 + rows.size() * 13, x = g.guiWidth() - w - 10 + (int) Math.round(30 * (1 - Ease.smooth(a))), y = g.guiHeight() / 2 - h / 2;
        g.fill(x, y, x + w, y + h, Pixels.alpha(WindowScreen.PANEL, 0.72 * a));
        g.fill(x, y, x + w, y + 1, Pixels.alpha(WindowScreen.EDGE, 0.7 * a));
        g.text(font, Component.translatable(landing ? KEY + ".landing" : KEY), x + 7, y + 6, Pixels.alpha(WindowScreen.QUIET, a), false);
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            double in = Ease.smooth(Ease.clamp01(a * (rows.size() + 2) - i));
            int ry = y + 19 + i * 13, c = r.fine ? WindowScreen.GOOD : r.needed ? WindowScreen.BAD : WindowScreen.QUIET;
            double beat = r.fine || !r.needed ? 1 : 0.65 + 0.35 * Math.sin(flight.age() * 0.25);
            if (r.fine) { // a tick or a cross, drawn
                for (int k = 0; k < 5; k++) {
                    int px = x + 7 + k, py = ry + (k < 2 ? 3 + k : 6 - k);
                    g.fill(px, py, px + 1, py + 2, Pixels.alpha(c, in));
                }
            } else {
                for (int k = 0; k < 5; k++) {
                    g.fill(x + 7 + k, ry + 1 + k, x + 8 + k, ry + 2 + k, Pixels.alpha(c, in * beat));
                    g.fill(x + 11 - k, ry + 1 + k, x + 12 - k, ry + 2 + k, Pixels.alpha(c, in * beat));
                }
            }
            g.text(font, r.name, x + 17, ry, Pixels.alpha(WindowScreen.TEXT, in), false);
            g.text(font, r.state, x + w - 6 - font.width(r.state), ry, Pixels.alpha(c, in * beat), false);
        }
    }
}
