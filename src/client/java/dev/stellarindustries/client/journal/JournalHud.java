package dev.stellarindustries.client.journal;

import dev.stellarindustries.client.Options;
import dev.stellarindustries.client.anim.DeathScene;
import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.client.ui.Pixels;
import dev.stellarindustries.client.ui.WindowScreen;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.journal.Chapter;
import dev.stellarindustries.journal.Journal;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** At the edge of the screen: what one has just done, and what comes next. */
public final class JournalHud implements HudElement {
    private static final int STUCK = 20 * 60 * 12, STAY = 130, W = 168, READ = 20 * 14;
    private static final Deque<Chapter.Step> NEWS = new ArrayDeque<>();
    private static Set<String> known;
    private static Chapter.Step showing, next;
    private static int since, idle, ago, read;
    private static double time, shown, tracker;

    public static void tick(Minecraft game) {
        if (game.player == null || game.level == null) {
            known = null;
            NEWS.clear();
            showing = next = null;
            return;
        }
        while (JournalScreen.KEY.consumeClick()) {
            if (game.gui.screen() == null) {
                game.gui.setScreen(new JournalScreen());
            }
        }
        if (game.isPaused()) {
            return;
        }
        Journal j = Journal.of(game.player);
        List<Journal.Entry> chapters = Journal.chapters(game.level.registryAccess());
        if (known == null) {
            known = new HashSet<>(j.done());
        } else if (known.size() < j.done().size()) {
            for (Journal.Entry e : chapters) {
                for (int i = 0; i < e.chapter().steps().size(); i++) {
                    if (j.done().contains(e.step(i)) && known.add(e.step(i))) {
                        NEWS.add(e.chapter().steps().get(i));
                        idle = 0;
                    }
                }
            }
            known.addAll(j.done());
        }
        while (NEWS.size() > 4) { // somebody who has come far without looking does not want to read it all
            NEWS.poll();
        }
        int[] n = Journal.next(chapters, j);
        Chapter.Step was = next;
        next = n == null ? null : chapters.get(n[0]).chapter().steps().get(n[1]);
        read = next != was ? 0 : tracker > 0.9 ? read + 1 : read;
        idle++;
        if (busy(game)) { // it can wait until one has time to look
            return;
        }
        if (showing != null && ++since > STAY) {
            showing = null;
        }
        if (showing == null && ++ago > 12 && !NEWS.isEmpty() && Options.get().journal < 2) {
            showing = NEWS.poll();
            since = ago = 0;
            game.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME, 1.2f, 0.5f));
        }
    }

    private static boolean busy(Minecraft game) {
        return ClientFlight.underway() || game.player.getVehicle() instanceof dev.stellarindustries.flight.RocketEntity;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        Minecraft game = Minecraft.getInstance();
        if (game.player == null || game.gui.screen() instanceof JournalScreen) {
            return;
        }
        double ticks = Math.min(4, g.deltaTracker().getRealtimeDeltaTicks());
        time += ticks;
        boolean may = !busy(game) && !DeathScene.playing() && !game.player.isSpectator();
        shown = Math.clamp(shown + (showing != null && since < STAY - 10 && may ? ticks : -ticks) / 9, 0, 1);
        tracker = Math.clamp(tracker + (Options.get().journal == 0 && next != null && may && showing == null && shown == 0 && !game.player.hasInfiniteMaterials() ? ticks : -ticks) / 9, 0, 1);
        if (shown > 0.01 && showing != null) {
            card(g, game, showing, Ease.smooth(shown), true);
        } else if (tracker > 0.01 && next != null) {
            card(g, game, next, Ease.smooth(tracker), false);
        }
    }

    private static void card(GuiGraphicsExtractor g, Minecraft game, Chapter.Step s, double in, boolean done) {
        Component text = !done && idle > STUCK && idle % 1200 < 300 ? Component.translatable("gui.stellar_industries.journal.stuck") : Component.translatable(s.text());
        List<FormattedCharSequence> lines = game.font.split(text, W - 38);
        double small = done || idle > STUCK && idle % 1200 < 300 ? 0 : Ease.smooth(Ease.clamp01((read - READ) / 10.0)); // once read, only the name of the thing stays
        int rows = Math.min(done ? 1 : 4, lines.size()), h = done ? 26 : (int) Math.round(Ease.lerp(19 + rows * 9, 20, small)), x = (int) Math.round(-W + (W + 4) * in), y = 24;
        g.fill(x, y, x + W, y + h, Pixels.alpha(WindowScreen.PANEL, 0.72));
        g.fill(x, y, x + 2, y + h, Pixels.alpha(done ? WindowScreen.GOOD : WindowScreen.EDGE, 1));
        if (done) { // a light runs along it once
            double run = Ease.clamp01(since / 26.0);
            g.fill(x, y + h - 1, x + (int) (W * run), y + h, Pixels.alpha(WindowScreen.GOOD, 1));
        }
        g.item(new ItemStack(s.icon()), x + 9, y + 5 + (int) Math.round(Math.sin(time * 0.12) * 0.6));
        if (done) {
            double pop = Ease.clamp01((since - 5) / 7.0);
            if (pop > 0) { // the mark is drawn like with a pen
                for (int i = 0; i < 8 * pop; i++) {
                    int cx = x + 18 + i, cy = y + 16 + (i < 3 ? i : 5 - i) - 3;
                    g.fill(cx, cy, cx + 2, cy + 2, Pixels.alpha(WindowScreen.GOOD, 1));
                }
            }
            g.text(game.font, Component.translatable("gui.stellar_industries.journal.done"), x + 32, y + 5, Pixels.alpha(WindowScreen.GOOD, in), false);
            g.text(game.font, new ItemStack(s.icon()).getHoverName(), x + 32, y + 15, Pixels.alpha(WindowScreen.TEXT, in), false);
            return;
        }
        if (small > 0) {
            if (small > 0.9) {
                g.text(game.font, new ItemStack(s.icon()).getHoverName(), x + 32, y + 6, Pixels.alpha(WindowScreen.TEXT, in), false);
            }
            return;
        }
        for (int i = 0; i < rows; i++) {
            g.text(game.font, lines.get(i), x + 32, y + 5 + 9 * i, Pixels.alpha(WindowScreen.TEXT, in), false);
        }
        g.text(game.font, Component.translatable("gui.stellar_industries.journal.open", JournalScreen.KEY.getTranslatedKeyMessage()), x + 32, y + 7 + 9 * rows, Pixels.alpha(WindowScreen.QUIET, in), false);
    }
}
