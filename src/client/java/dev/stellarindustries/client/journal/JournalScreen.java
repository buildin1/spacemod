package dev.stellarindustries.client.journal;

import com.mojang.blaze3d.platform.InputConstants;
import dev.stellarindustries.client.Options;
import dev.stellarindustries.client.ui.Pixels;
import dev.stellarindustries.client.ui.RouteMap;
import dev.stellarindustries.client.ui.WindowScreen;
import dev.stellarindustries.core.flight.Body;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.journal.Chapter;
import dev.stellarindustries.journal.Journal;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** The logbook: each chapter is a course through the stars, each step a stop on it, and Number Seven speaks beside it. */
public final class JournalScreen extends Screen {
    public static final KeyMapping KEY = new KeyMapping("key.stellar_industries.journal", InputConstants.KEY_J, RouteMap.CATEGORY);
    private static final int W = 384, H = 214, SIDE = 146, TOP = 20;
    private List<Journal.Entry> chapters = List.of();
    private Journal journal = Journal.NONE;
    private int chapter, step;
    private boolean more;
    /** In ticks: since it was opened, since the chapter was turned to, since the step was chosen. */
    private double time, page, said;
    private double mouseX, mouseY, course;
    private int left, top;

    public JournalScreen() {
        super(Component.translatable("gui.stellar_industries.journal"));
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        if (chapters.isEmpty() && minecraft.level != null) {
            chapters = Journal.chapters(minecraft.level.registryAccess());
            journal = Journal.of(minecraft.player);
            int[] n = Journal.next(chapters, journal);
            chapter = n == null ? Math.max(0, chapters.size() - 1) : n[0];
            step = n == null ? chapters.get(chapter).chapter().steps().size() - 1 : n[1];
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.8f, 0.7f));
        }
    }

    /** For tests: opens another place in the book. */
    public void turnTo(int chapter, int step) {
        this.chapter = Math.clamp(chapter, 0, chapters.size() - 1);
        this.step = Math.clamp(step, 0, now().steps().size() - 1);
        page = said = course = 0;
        more = false;
    }

    private Chapter now() {
        return chapters.get(chapter).chapter();
    }

    private boolean done(int i) {
        return journal.done().contains(chapters.get(chapter).step(i));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Where a stop lies on the chart: a course that swings to and fro and rises. */
    private int[] at(int i) {
        int n = now().steps().size(), per = 6, row = i / per, col = i % per, rows = (n + per - 1) / per;
        double x = row % 2 == 0 ? col : per - 1 - col;
        double wave = Math.sin(i * 1.7 + chapter * 2) * 7;
        int wide = W - SIDE - 44, high = H - TOP - 52;
        return new int[]{left + 22 + (int) Math.round(x * wide / (per - 1.0)), top + TOP + 26 + (int) Math.round((rows == 1 ? 0.5 : row / (rows - 1.0)) * (high - 14) + wave) + 6};
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        super.extractBackground(g);
        if (chapters.isEmpty()) {
            return;
        }
        double ticks = Math.min(4, g.deltaTracker().getRealtimeDeltaTicks());
        time += ticks;
        page += ticks;
        said += ticks;
        journal = Journal.of(minecraft.player);
        double open = Ease.smooth(Ease.clamp01(time / 9));
        int w = (int) Math.round(W * open), x = left + (W - w) / 2, chart = left + W - SIDE;
        box(g, x, top, w, H, 0x060A14, 0.96);
        box(g, x, top, w, 1, WindowScreen.EDGE, 0.8);
        box(g, x, top + H - 1, w, 1, WindowScreen.EDGE, 0.8);
        for (int k = 0; k < 2; k++) {
            box(g, k == 0 ? x - 1 : x + w - 1, top - 1, 2, 12, WindowScreen.WARM, open);
            box(g, k == 0 ? x - 1 : x + w - 1, top + H - 11, 2, 12, WindowScreen.WARM, open);
        }
        if (open < 1) {
            return;
        }
        g.enableScissor(left, top + 1, left + W, top + H - 1);
        long seed = 41 + chapter;
        for (int i = 0; i < 70; i++) { // stars drift by, the near ones faster
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            double drift = time * (0.01 + 0.03 * (i % 3));
            int sx = (int) Math.floorMod((seed >>> 20) - (long) drift, (long) (W - SIDE)), sy = (int) Math.floorMod(seed >>> 40, (long) (H - TOP));
            box(g, left + sx, top + TOP + sy, 1, 1, i % 7 == 0 ? 0xFFD9A8 : 0xCFE4FF, 0.3 + 0.3 * Math.sin(time * 0.05 + i));
        }
        double slide = Ease.smooth(Ease.clamp01(page / 14));
        String place = now().place();
        if (place.equals("earth") || place.equals("moon")) {
            Pixels.planet(g, left + (W - SIDE) / 2, top + H + 58 - (int) Math.round(34 * slide), 24, 3, place.equals("moon") ? Body.MOON : Body.EARTH, 0.55 * slide);
        }
        course(g, slide);
        box(g, chart, top + TOP, 1, H - TOP, WindowScreen.EDGE, 0.35);
        box(g, chart + 1, top + TOP, SIDE - 1, H - TOP, WindowScreen.PANEL, 0.9);
        box(g, left, top + TOP - 1, W, 1, WindowScreen.EDGE, 0.35);
        tabs(g);
        speech(g, chart + 9);
        g.disableScissor();
    }

    private void course(GuiGraphicsExtractor g, double slide) {
        List<Chapter.Step> steps = now().steps();
        int far = 0;
        while (far < steps.size() && done(far)) {
            far++;
        }
        course += (Math.min(1, page / 40.0) * steps.size() - course) * 0.2;
        for (int i = 0; i + 1 < steps.size(); i++) {
            int[] a = at(i), b = at(i + 1);
            int n = Math.max(1, (int) Math.hypot(b[0] - a[0], b[1] - a[1]) / 4);
            for (int k = 1; k < n; k++) {
                double t = k / (double) n;
                if (i + t > course * slide + 0.2) {
                    break;
                }
                boolean lit = done(i) && done(i + 1);
                double run = lit ? 0.75 + 0.25 * Math.sin(time * 0.2 - (i + t) * 5) : 0.3;
                box(g, (int) Math.round(a[0] + (b[0] - a[0]) * t), (int) Math.round(a[1] + (b[1] - a[1]) * t), lit ? 2 : 1, lit ? 2 : 1, lit ? WindowScreen.GOOD : WindowScreen.QUIET, run);
            }
        }
        for (int i = 0; i < steps.size(); i++) {
            double in = Ease.smooth(Ease.clamp01((page - 2 - i * 1.6) / 8));
            if (in <= 0) {
                continue;
            }
            int[] p = at(i);
            boolean chosen = i == step, done = done(i), next = i == far;
            int r = (int) Math.round((chosen ? 13 : 11) * in);
            int edge = done ? WindowScreen.GOOD : next ? WindowScreen.WARM : WindowScreen.EDGE;
            if (next) { // a call that spreads
                double wave = time * 0.03 % 1;
                int q = r + (int) (12 * wave);
                ring(g, p[0], p[1], q, WindowScreen.WARM, 0.5 * (1 - wave));
            }
            box(g, p[0] - r, p[1] - r + 2, 2 * r, 2 * r - 4, WindowScreen.INSET, 0.97);
            box(g, p[0] - r + 2, p[1] - r, 2 * r - 4, 2 * r, WindowScreen.INSET, 0.97);
            ring(g, p[0], p[1], r, edge, chosen ? 1 : 0.6);
            if (in > 0.9) {
                g.item(new ItemStack(steps.get(i).icon()), p[0] - 8, p[1] - 8);
                g.nextStratum();
                if (!done && !next && !chosen) {
                    box(g, p[0] - 8, p[1] - 8, 16, 16, WindowScreen.INSET, 0.62);
                }
                if (done) {
                    for (int k = 0; k < 7; k++) {
                        box(g, p[0] + 3 + k, p[1] + 6 + (k < 3 ? k : 5 - k), 2, 2, WindowScreen.GOOD, 1);
                    }
                }
            }
        }
        int[] s = at(Math.min(far, steps.size() - 1));
        double sway = Math.sin(time * 0.07);
        if (page > 26) {
            ship(g, s[0] - 1, s[1] - 25 + sway * 2, time);
        }
    }

    /** The little rocket that waits above the next stop. */
    private static void ship(GuiGraphicsExtractor g, double x, double y, double time) {
        int cx = (int) Math.round(x), cy = (int) Math.round(y);
        int[][] rows = {{0, 0xE0692F}, {1, 0xE0692F}, {1, 0xE8ECEF}, {1, 0x62BEE0}, {1, 0xE8ECEF}, {1, 0xE8ECEF}, {2, 0xE0692F}};
        for (int i = 0; i < rows.length; i++) {
            box(g, cx - rows[i][0], cy + i, 2 * rows[i][0] + 1, 1, rows[i][1], 1);
        }
        box(g, cx, cy + 7, 1, 1 + (int) (1.6 + 1.4 * Math.sin(time * 1.1)), 0xFFD35A, 0.9);
    }

    private static void ring(GuiGraphicsExtractor g, int x, int y, int r, int rgb, double a) {
        box(g, x - r + 2, y - r, 2 * r - 4, 1, rgb, a);
        box(g, x - r + 2, y + r - 1, 2 * r - 4, 1, rgb, a);
        box(g, x - r, y - r + 2, 1, 2 * r - 4, rgb, a);
        box(g, x + r - 1, y - r + 2, 1, 2 * r - 4, rgb, a);
        for (int k = 0; k < 4; k++) {
            box(g, k % 2 == 0 ? x - r + 1 : x + r - 2, k < 2 ? y - r + 1 : y + r - 2, 1, 1, rgb, a);
        }
    }

    private void tabs(GuiGraphicsExtractor g) {
        int x = left + 8;
        for (int i = 0; i < chapters.size(); i++) {
            Component name = Component.translatable(chapters.get(i).chapter().title());
            int w = font.width(name) + 14;
            boolean over = inside(x, top + 2, w, TOP - 4);
            int all = chapters.get(i).chapter().steps().size(), done = 0;
            for (int k = 0; k < all; k++) {
                done += journal.done().contains(chapters.get(i).step(k)) ? 1 : 0;
            }
            g.text(font, name, x + 7, top + 6, Pixels.alpha(i == chapter ? WindowScreen.TEXT : over ? WindowScreen.EDGE : WindowScreen.QUIET, 1), false);
            box(g, x + 3, top + TOP - 3, w - 6, 2, WindowScreen.QUIET, 0.2);
            box(g, x + 3, top + TOP - 3, (int) Math.round((w - 6) * done / (double) all), 2, done == all ? WindowScreen.GOOD : WindowScreen.EDGE, i == chapter ? 1 : 0.5);
            x += w + 4;
        }
        Component mode = Component.translatable("gui.stellar_industries.journal.mode." + Options.get().journal);
        int w = font.width(mode);
        boolean over = inside(left + W - w - 24, top + 2, w + 18, TOP - 4);
        box(g, left + W - w - 19, top + 8, 4, 4, Options.get().journal == 0 ? WindowScreen.GOOD : Options.get().journal == 1 ? WindowScreen.WARM : WindowScreen.QUIET, 1);
        g.text(font, mode, left + W - w - 10, top + 6, Pixels.alpha(over ? WindowScreen.TEXT : WindowScreen.QUIET, 1), false);
    }

    private void speech(GuiGraphicsExtractor g, int x) {
        Chapter.Step s = now().steps().get(step);
        boolean end = Journal.next(chapters, journal) == null;
        int y = top + TOP + 9, w = SIDE - 18;
        Component text = Component.translatable(end ? "gui.stellar_industries.journal.end" : more ? s.text() + ".more" : s.text());
        List<FormattedCharSequence> lines = font.split(text, w);
        int total = text.getString().length(), letters = (int) (said * 1.6);
        Seven.draw(g, x, y, 2, time, letters < total ? 1 : 0, 1);
        g.text(font, Component.translatable("gui.stellar_industries.journal.seven"), x + 46, y + 4, Pixels.alpha(WindowScreen.EDGE, 1), false);
        g.text(font, new ItemStack(s.icon()).getHoverName(), x + 46, y + 15, Pixels.alpha(WindowScreen.QUIET, 1), false);
        y += 36;
        int left = letters;
        for (FormattedCharSequence line : lines) { // it types
            int[] n = {0};
            line.accept((i, style, c) -> {
                n[0]++;
                return true;
            });
            if (left <= 0) {
                break;
            }
            if (left < n[0]) {
                g.enableScissor(x, y, x + font.width(line) * left / Math.max(1, n[0]) + 1, y + 10);
                g.text(font, line, x, y, Pixels.alpha(WindowScreen.TEXT, 1), false);
                g.disableScissor();
            } else {
                g.text(font, line, x, y, Pixels.alpha(WindowScreen.TEXT, 1), false);
            }
            left -= n[0];
            y += 10;
        }
        y = top + H - 74;
        if (!s.needs().isEmpty()) {
            g.text(font, Component.translatable("gui.stellar_industries.journal.needs"), x, y, Pixels.alpha(WindowScreen.QUIET, 1), false);
            for (int i = 0; i < s.needs().size(); i++) {
                thing(g, s.needs().get(i), 1, x + i * 20, y + 11, minecraft.player.getInventory().countItem(s.needs().get(i)) > 0);
            }
        }
        if (!s.gift().isEmpty()) {
            int gx = x + Math.max(font.width(Component.translatable("gui.stellar_industries.journal.needs")) + 12, s.needs().size() * 20 + 6);
            gx = s.needs().isEmpty() ? x : Math.min(gx, x + w - 20 * s.gift().size());
            int gy = s.needs().size() > 4 ? y - 31 : y;
            gx = s.needs().size() > 4 ? x : gx;
            g.text(font, Component.translatable("gui.stellar_industries.journal.gift"), gx, gy, Pixels.alpha(WindowScreen.QUIET, 1), false);
            for (int i = 0; i < s.gift().size(); i++) {
                thing(g, s.gift().get(i).item(), s.gift().get(i).count(), gx + i * 20, gy + 11, done(step));
            }
        }
        boolean over = inside(x, top + H - 24, w, 15);
        box(g, x, top + H - 24, w, 15, WindowScreen.INSET, 1);
        box(g, x, top + H - 24, more ? w : 2, 15, WindowScreen.EDGE, more ? 0.25 : 1);
        Component button = done(step) && !more ? Component.translatable("gui.stellar_industries.journal.done") : Component.translatable("gui.stellar_industries.journal.more");
        g.text(font, button, x + (w - font.width(button)) / 2, top + H - 20, Pixels.alpha(done(step) && !more ? WindowScreen.GOOD : over ? WindowScreen.EDGE : WindowScreen.TEXT, 1), false);
    }

    private void thing(GuiGraphicsExtractor g, Item item, int count, int x, int y, boolean has) {
        box(g, x, y, 18, 18, WindowScreen.INSET, 1);
        box(g, x, y + 17, 18, 1, has ? WindowScreen.GOOD : WindowScreen.QUIET, has ? 1 : 0.4);
        ItemStack stack = new ItemStack(item, count);
        g.item(stack, x + 1, y);
        if (count > 1) {
            g.itemDecorations(font, stack, x + 1, y);
        }
        if (inside(x, y, 18, 18)) {
            g.setTooltipForNextFrame(font, stack, (int) mouseX, (int) mouseY);
        }
    }

    private boolean inside(int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    private static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int rgb, double a) {
        g.fill(x, y, x + w, y + h, Pixels.alpha(rgb, a));
    }

    @Override
    public void mouseMoved(double x, double y) {
        mouseX = x;
        mouseY = y;
    }

    private void click(float pitch) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, pitch, 0.25f));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        mouseMoved(event.x(), event.y());
        if (chapters.isEmpty()) {
            return false;
        }
        int x = left + 8;
        for (int i = 0; i < chapters.size(); i++) {
            int w = font.width(Component.translatable(chapters.get(i).chapter().title())) + 14;
            if (inside(x, top + 2, w, TOP - 4)) {
                int[] n = Journal.next(List.of(chapters.get(i)), journal);
                turnTo(i, n == null ? 0 : n[1]);
                click(1.1f);
                return true;
            }
            x += w + 4;
        }
        if (inside(left + W - font.width(Component.translatable("gui.stellar_industries.journal.mode." + Options.get().journal)) - 24, top + 2, 200, TOP - 4)) {
            Options.get().journal = (Options.get().journal + 1) % 3;
            Options.get().save();
            click(1);
            return true;
        }
        if (inside(left + W - SIDE + 9, top + H - 24, SIDE - 18, 15)) {
            more = !more;
            said = 0;
            click(1.2f);
            return true;
        }
        for (int i = 0; i < now().steps().size(); i++) {
            int[] p = at(i);
            if (inside(p[0] - 12, p[1] - 12, 24, 24)) {
                step = i;
                said = 0;
                more = false;
                click(1.4f);
                return true;
            }
        }
        return super.mouseClicked(event, twice);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (KEY.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }
}
