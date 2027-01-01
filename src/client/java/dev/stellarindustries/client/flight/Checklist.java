package dev.stellarindustries.client.flight;

import dev.stellarindustries.client.life.LifeHud;
import dev.stellarindustries.client.ui.Kit;
import dev.stellarindustries.client.ui.Pixels;
import dev.stellarindustries.core.flight.Stop;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.life.Gear;
import dev.stellarindustries.registry.SIFluids;
import dev.stellarindustries.registry.SIItems;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** What somebody should have before the engine starts, and again before they step out. */
public final class Checklist {
    private static final String KEY = "gui.stellar_industries.check";
    /** Ten minutes are enough for a first look around. */
    private static final int OXYGEN = 600;

    /** @param needed without it one does not last long, the others are only good to have */
    record Row(ItemStack icon, Component name, boolean fine, boolean needed, String number) {
    }

    private Checklist() {
    }

    static List<Row> rows(Player p, ClientFlight flight, boolean landing) {
        List<Row> all = new ArrayList<>();
        if (flight.path().to() == Stop.EARTH) {
            return all;
        }
        Gear gear = Gear.of(p);
        all.add(new Row(new ItemStack(SIItems.ORBITAL_SUIT), Component.translatable(KEY + ".suit"), gear.closed(), true, ""));
        all.add(new Row(new ItemStack(SIItems.OXYGEN_TANK_SMALL), Component.translatable(KEY + ".oxygen"), gear.oxygen() >= OXYGEN, true, LifeHud.clock(gear.oxygen())));
        all.add(new Row(SIFluids.bucket("rocket_fuel"), Component.translatable(KEY + ".fuel"), flight.fuel() >= (landing ? 0.445 : 0.895), true, Math.round(flight.fuel() * 100) + "%"));
        if (flight.path().to() == Stop.EARTH_STATION) { // only good to have, but whoever drifts off without one does not come back
            all.add(new Row(new ItemStack(SIItems.REENTRY_PACK), Component.translatable(KEY + ".pack"), gear.falls(), false, ""));
        }
        all.add(new Row(new ItemStack(SIItems.RESCUE_BEACON), Component.translatable(KEY + ".beacon"), p.getInventory().contains(s -> s.is(SIItems.RESCUE_BEACON)), false, ""));
        return all;
    }

    /** Whether somebody should think again before this launch. */
    public static boolean risky(Player p, ClientFlight flight, boolean landing) {
        return !p.isCreative() && !p.isSpectator() && rows(p, flight, landing).stream().anyMatch(r -> r.needed && !r.fine);
    }

    private static final int W = 176;

    /** Everything about the start on one panel: where to, what is missing, and the button that one holds down. */
    public static void board(GuiGraphicsExtractor g, Font font, Player p, ClientFlight flight, Component to, Component button, boolean live, double held, Component below, double a) {
        List<Row> rows = rows(p, flight, false);
        int list = rows.isEmpty() ? 0 : rows.size() * 18 + 6, h = 24 + list + 30, x = (g.guiWidth() - W) / 2, clear = g.guiHeight() - 55 - (p.getArmorValue() > 0 ? 10 : 0) - h; // of the hearts, also in a small window
        int y = (int) Math.round(Math.min(g.guiHeight() / 2.0 - h / 2.0 + 16, clear) + 40 * (1 - Ease.smooth(a)));
        Kit.panel(g, x, y, W, h);
        g.enableScissor(x + 20, y + 5, x + W - 20, y + 18);
        Kit.middle(g, font, to, x + W / 2 + Math.round(flight.turned() * 40), y + 8, Kit.INK, 1 - 0.7 * Math.abs(flight.turned()), false);
        g.disableScissor();
        for (int side = -1; side <= 1; side += 2) { // arrows for the next place
            double push = Math.max(0, flight.turned() * side);
            int ax = x + W / 2 + side * (W / 2 - 9) + (int) Math.round(side * 2 * push);
            for (int i = 0; i < 5; i++) {
                Kit.box(g, ax - side * i, y + 11 - i, 1, 1 + 2 * i, push > 0.1 ? 0xD97A1E : Kit.INK);
            }
        }
        if (!rows.isEmpty()) {
            Kit.sunk(g, x + 8, y + 22, W - 16, rows.size() * 18, 0x8B8B8B);
        }
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            int ry = y + 22 + i * 18;
            double in = Ease.smooth(Ease.clamp01(a * (rows.size() + 2) - i));
            Kit.box(g, x + 9, ry + 1, W - 18, 16, i % 2 == 0 ? 0x9D9D9D : 0x959595);
            g.item(r.icon, x + 10, ry + 1 + (int) Math.round(4 * (1 - in)));
            g.text(font, r.name, x + 31, ry + 5, Pixels.alpha(Kit.WHITE, in), true);
            Kit.right(g, font, Component.literal(r.number), x + W - 28, ry + 5, r.fine ? Kit.WHITE : Kit.RED, in, true);
            if (r.fine || r.needed) {
                double beat = r.fine ? 1 : 0.65 + 0.35 * Math.sin(flight.age() * 0.25);
                Kit.mark(g, x + W - 22, ry + 4, r.fine, in * beat);
            } else {
                Kit.warn(g, x + W - 22, ry + 4, in);
            }
        }
        int by = y + 24 + list;
        Kit.button(g, x + 20, by, W - 40, 20, live, held);
        Kit.middle(g, font, button, x + W / 2, by + 6, live ? Kit.WHITE : 0xA0A0A0, 1, true);
        Kit.middle(g, font, below, x + W / 2, y + h + 4, Kit.PALE, a, true);
    }

    /** Before one gets out: only what is missing. */
    public static void missing(GuiGraphicsExtractor g, Font font, Player p, ClientFlight flight, double a) {
        int y = g.guiHeight() / 2 - 20;
        for (Row r : rows(p, flight, true)) {
            if (r.needed && !r.fine && a > 0.03) {
                int w = font.width(r.name) + 40, x = g.guiWidth() - w - 6 + (int) Math.round(30 * (1 - Ease.smooth(a)));
                Kit.box(g, x, y, w, 20, 0, 0.55 * a);
                g.item(r.icon, x + 3, y + 2);
                g.text(font, r.name, x + 23, y + 6, Pixels.alpha(Kit.WHITE, a), true);
                Kit.mark(g, x + w - 13, y + 5, false, a * (0.65 + 0.35 * Math.sin(flight.age() * 0.25)));
                y += 23;
            }
        }
    }
}
