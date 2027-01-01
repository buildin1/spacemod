package dev.stellarindustries.client.journal;

import dev.stellarindustries.client.Options;
import dev.stellarindustries.client.anim.DeathScene;
import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.client.ui.Kit;
import dev.stellarindustries.client.ui.Pixels;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.journal.Chapter;
import dev.stellarindustries.journal.Journal;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** At the edge of the screen: what one has just done, and what comes next. */
public final class JournalHud implements HudElement {
    private static final int STUCK = 20 * 60 * 12, STAY = 130, READ = 20 * 14;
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
        return dev.stellarindustries.client.flight.Voyage.covers() || !game.level.getEntitiesOfClass(dev.stellarindustries.boss.CrabKing.class, game.player.getBoundingBox().inflate(40)).isEmpty() || game.player.getVehicle() instanceof dev.stellarindustries.flight.RocketEntity;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        Minecraft game = Minecraft.getInstance();
        if (game.player == null || game.gui.screen() instanceof JournalScreen) {
            return;
        }
        double ticks = Math.min(4, g.deltaTracker().getRealtimeDeltaTicks());
        time += ticks;
        boolean may = !busy(game) && !DeathScene.playing() && !dev.stellarindustries.client.anim.FirstStep.playing() && !game.player.isSpectator();
        shown = Math.clamp(shown + (showing != null && since < STAY - 10 && may ? ticks : -ticks) / 9, 0, 1);
        tracker = Math.clamp(tracker + (Options.get().journal == 0 && next != null && may && showing == null && shown == 0 && !game.player.hasInfiniteMaterials() ? ticks : -ticks) / 9, 0, 1);
        if (shown > 0.01 && showing != null) {
            card(g, game, showing, Ease.smooth(shown), true);
        } else if (tracker > 0.01 && next != null) {
            card(g, game, next, Ease.smooth(tracker), false);
        }
    }

    /** A picture and a name, as the game's own notes have them. What there is to say about it is in the log. */
    private static void card(GuiGraphicsExtractor g, Minecraft game, Chapter.Step s, double in, boolean done) {
        Component name = new ItemStack(s.icon()).getHoverName(), top = done ? Component.translatable("gui.stellar_industries.journal.done") : null;
        boolean stuck = !done && idle > STUCK && idle % 1200 < 300;
        Component low = stuck || !done && read < READ ? Component.translatable("gui.stellar_industries.journal.open", JournalScreen.KEY.getTranslatedKeyMessage()) : null;
        int wide = game.font.width(name);
        for (Component c : new Component[]{top, low}) {
            wide = c == null ? wide : Math.max(wide, game.font.width(c));
        }
        int w = wide + 36, h = top != null || low != null ? 26 : 20, x = (int) Math.round(-w - 2 + (w + 6) * in), y = 24;
        Kit.box(g, x - 1, y, w + 2, h, 0);
        Kit.box(g, x, y - 1, w, h + 2, 0);
        Kit.box(g, x, y, w, h, stuck ? 0xC9982F : 0x555555);
        Kit.box(g, x + 1, y + 1, w - 2, h - 2, 0x212121);
        g.item(new ItemStack(s.icon()), x + 6, y + h / 2 - 8 + (int) Math.round(Math.sin(time * 0.12) * 0.6));
        if (done) {
            Kit.box(g, x, y + h - 1, (int) (w * Ease.clamp01(since / 26.0)), 1, Kit.YES); // a light runs along it once
            if (since > 5) {
                g.nextStratum();
                Kit.mark(g, x + 17, y + 13, true, Ease.clamp01((since - 5) / 4.0));
            }
        }
        int row = y + (h == 20 ? 6 : 4);
        if (top != null) {
            g.text(game.font, top, x + 29, row, Pixels.alpha(0xFFFF00, in), false);
            row += 10;
        }
        g.text(game.font, name, x + 29, row, Pixels.alpha(Kit.WHITE, in), false);
        if (low != null) {
            g.text(game.font, low, x + 29, row + 10, Pixels.alpha(Kit.PALE, in), false);
        }
    }
}
