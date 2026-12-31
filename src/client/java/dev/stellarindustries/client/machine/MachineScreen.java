package dev.stellarindustries.client.machine;

import dev.stellarindustries.client.anim.ClipFile;
import dev.stellarindustries.client.anim.Cues;
import dev.stellarindustries.client.ui.Pixels;
import dev.stellarindustries.core.anim.Playhead;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.machine.MachineEntity;
import dev.stellarindustries.machine.MachineLogic.State;
import dev.stellarindustries.machine.MachineMenu;
import dev.stellarindustries.machine.MachineType;
import dev.stellarindustries.machine.MachineType.Box;
import dev.stellarindustries.machine.MachineType.Role;
import dev.stellarindustries.machine.Machines;
import dev.stellarindustries.machine.Tank;
import dev.stellarindustries.registry.SIMachines;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The window of every machine: what goes in on the left, what comes out on the right, and between them a look inside. */
public final class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    static final int PANEL = 0x0C131C, INSET = 0x141F2B, EDGE = 0x4FC3E8, TEXT = 0xE6EEF4, QUIET = 0x8FA3B3, WARM = 0xFFB347, BAD = 0xFF6B57, GOOD = 0x7CE0A0;
    private static final String GUI = "gui.stellar_industries.";

    /** Something finished on its way into its slot. */
    private static final class Hop {
        final ItemStack stack;
        final int slot;
        double age;

        Hop(ItemStack stack, int slot) {
            this.stack = stack;
            this.slot = slot;
        }
    }

    private final Playhead open = new Playhead(ClipFile.get("ui/machine_window"));
    private final MachineScene scene;
    private final double[] levels;
    private final int[] counts;
    private final List<Hop> hops = new ArrayList<>();
    private double power, rate, since;
    private State last = State.IDLE;
    private int lastNote;
    private boolean first = true;

    public MachineScreen(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, MachineType.WINDOW_WIDTH, MachineType.WINDOW_HEIGHT);
        scene = new MachineScene(menu);
        levels = new double[menu.type.tanks.size()];
        counts = new int[menu.type.slots.size()];
    }

    /** How far things come towards where they should be in this frame. */
    private static double near(double from, double to, double ticks) {
        return Math.abs(to - from) < 0.0005 ? to : to + (from - to) * Math.exp(-ticks * 0.35);
    }

    private void advance(double ticks) {
        open.advance(ticks, cue -> {
            if (minecraft.player != null) {
                Cues.play(cue, minecraft.player);
            }
        });
        long capacity = Math.max(1, menu.type.capacity);
        power = near(power, menu.power() / (double) capacity, first ? 100 : ticks);
        rate = near(rate, Math.abs(menu.rate()), ticks);
        for (int i = 0; i < levels.length; i++) {
            levels[i] = near(levels[i], menu.level(i) / (double) size(i), first ? 100 : ticks);
        }
        for (int i = 0; i < counts.length; i++) {
            ItemStack now = menu.shown(i);
            if (!first && menu.type.slots.get(i).role() == Role.OUTPUT && now.getCount() > counts[i] && menu.getCarried().isEmpty()) {
                hops.add(new Hop(now.copyWithCount(1), i));
            }
            counts[i] = now.getCount();
        }
        hops.forEach(h -> h.age += ticks / 9);
        hops.removeIf(h -> h.age >= 1);
        if (menu.state() != last || menu.note() != lastNote) {
            last = menu.state();
            lastNote = menu.note();
            since = 0;
        }
        since += ticks;
        scene.advance(ticks);
        first = false;
    }

    private int size(int tank) {
        return menu.type.tanks.get(tank).buckets() * 1000;
    }

    private float part(String name) {
        return open.clip().value(name, open.time(1), 1);
    }

    private static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int rgb, double a) {
        g.fill(x, y, x + w, y + h, Pixels.alpha(rgb, a));
    }

    private static void frame(GuiGraphicsExtractor g, int x, int y, int w, int h, int rgb, double a) {
        box(g, x - 1, y - 1, w + 2, 1, rgb, a);
        box(g, x - 1, y + h, w + 2, 1, rgb, a);
        box(g, x - 1, y, 1, h, rgb, a);
        box(g, x + w, y, 1, h, rgb, a);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        super.extractBackground(g);
        advance(Math.min(4, g.deltaTracker().getRealtimeDeltaTicks()));
        int w = Math.round(imageWidth * part("wide")), h = Math.round(imageHeight * part("tall")), x = leftPos + (imageWidth - w) / 2, y = topPos + (imageHeight - h) / 2;
        box(g, x, y, w, h, PANEL, 0.94);
        box(g, x, y, w, 1, EDGE, 0.8);
        box(g, x, y + h - 1, w, 1, EDGE, 0.8);
        float c = part("corners");
        int len = Math.round(9 * c);
        for (int side = 0; side < 2; side++) { // brackets that grow at the four corners
            int cx = side == 0 ? x - 1 : x + w - 1;
            box(g, cx, y - 1, 2, len, WARM, c);
            box(g, cx, y + h + 1 - len, 2, len, WARM, c);
            box(g, side == 0 ? x - 1 : x + w + 1 - len, y - 1, len, 2, WARM, c);
            box(g, side == 0 ? x - 1 : x + w + 1 - len, y + h - 1, len, 2, WARM, c);
        }
    }

    @Override
    public void extractContents(GuiGraphicsExtractor g) {
        int h = Math.round(imageHeight * Math.min(1, part("tall"))), y = topPos + (imageHeight - h) / 2;
        if (part("wide") < 1) {
            return;
        }
        boolean closed = h < imageHeight;
        if (closed) {
            g.enableScissor(leftPos, y, leftPos + imageWidth, y + h);
        }
        g.pose().pushMatrix();
        g.pose().translate(leftPos, topPos);
        inside(g);
        g.pose().popMatrix();
        super.extractContents(g);
        g.pose().pushMatrix();
        g.pose().translate(leftPos, topPos);
        g.nextStratum();
        hopping(g);
        g.pose().popMatrix();
        if (closed) {
            g.disableScissor();
        } else {
            tooltips(g);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g) {
        float a = part("text");
        if (a < 0.04) {
            return;
        }
        g.text(font, title, 10, 7, Pixels.alpha(TEXT, a), false);
        if (menu.type.capacity > 0 && rate > 0.4) {
            Component words = Component.translatable(GUI + (menu.type.powerOut > 0 && menu.type.powerIn == 0 ? "makes" : "uses"), Math.round(rate));
            g.text(font, words, imageWidth - 10 - font.width(words), 7, Pixels.alpha(menu.type.powerOut > 0 ? GOOD : WARM, a), false);
        }
        int colour = colour(menu.state());
        boolean alarm = menu.state() != State.RUNNING && menu.state() != State.IDLE;
        double blink = alarm ? 0.55 + 0.45 * Math.cos(since * 0.3) : menu.state() == State.RUNNING ? 0.8 + 0.2 * Math.sin(since * 0.12) : 0.7;
        box(g, 10, 87, 6, 6, colour, a * blink);
        box(g, 9, 86, 8, 8, colour, a * blink * 0.25);
        Component say = menu.note() > 0 ? Component.translatable("note.stellar_industries." + menu.note()) : Component.translatable("state.stellar_industries." + menu.state().name().toLowerCase(Locale.ROOT));
        double in = Ease.out(Ease.clamp01(since / 6)); // new words slide in
        g.enableScissor(20, 84, imageWidth - 10, 96);
        g.text(font, say, 20, (int) Math.round(86 + 10 * (1 - in)), Pixels.alpha(alarm ? colour : TEXT, a * in), false);
        g.disableScissor();
        Component more = details();
        if (more != null) {
            g.text(font, more, 20, 96, Pixels.alpha(QUIET, a), false);
        }
    }

    static int colour(State state) {
        return switch (state) {
            case RUNNING -> GOOD;
            case IDLE -> QUIET;
            case NO_POWER, FULL -> WARM;
            case TROUBLE -> BAD;
        };
    }

    private @Nullable Component details() {
        int a = menu.extra(0), b = menu.extra(1), c = menu.extra(2);
        return switch (menu.type.id) {
            case "solar_panel" -> Component.translatable(GUI + "sun", a / 10);
            case "battery_box" -> Component.translatable(GUI + "power", menu.power(), menu.type.capacity);
            case "oxygen_collector" -> Component.translatable(GUI + "leaves", a, Machines.MOST_LEAVES);
            case "oxygen_compressor" -> b > 0 ? Component.translatable(GUI + "bottle", 100 * a / b) : null;
            case "oxygen_bubbler" -> a > 0 ? Component.translatable(GUI + "radius", String.format(Locale.ROOT, "%.1f", a / 10.0)) : null;
            case "fuel_pump" -> b == 0 ? null : a >= c ? Component.translatable(GUI + "fuel.ok") : Component.translatable(GUI + "fuel.far", c - a);
            case "oxygen_sealer" -> menu.note() == Machines.N_LEAK ? Component.translatable(GUI + "hole", where(a, b, c))
                    : menu.note() == 0 && a > 0 ? Component.translatable(GUI + "room", a, b / 10) : null;
            default -> menu.total() > 0 && menu.progress() > 0 && menu.type.recipes != null ? Component.translatable(GUI + "percent", 100 * menu.progress() / menu.total()) : null;
        };
    }

    /** "3 up, 2 north" */
    private static Component where(int x, int y, int z) {
        List<Component> parts = new ArrayList<>();
        if (y != 0) {
            parts.add(Component.translatable(GUI + (y > 0 ? "up" : "down"), Math.abs(y)));
        }
        if (z != 0) {
            parts.add(Component.translatable(GUI + (z > 0 ? "south" : "north"), Math.abs(z)));
        }
        if (x != 0) {
            parts.add(Component.translatable(GUI + (x > 0 ? "east" : "west"), Math.abs(x)));
        }
        return net.minecraft.network.chat.ComponentUtils.formatList(parts, Component.literal(" "));
    }

    private void inside(GuiGraphicsExtractor g) {
        double t = scene.time();
        int top = MachineType.TOP, height = MachineType.BOTTOM - top;
        if (menu.type.capacity > 0) {
            box(g, 10, top, 8, height, INSET, 1);
            int lit = (int) Math.round(power * (height - 2));
            for (int i = 0; i < height - 2; i++) { // small bars, and a glint that runs through them while power flows
                if (i % 4 == 3) {
                    continue;
                }
                boolean on = i < lit;
                double glint = on && rate > 0.4 ? Math.pow(Math.max(0, Math.sin(i * 0.12 - t * 0.25 * (menu.type.powerIn == 0 ? 1 : -1))), 8) : 0;
                box(g, 11, top + height - 2 - i, 6, 1, on ? power < 0.12 ? BAD : EDGE : QUIET, on ? 0.7 + 0.3 * glint : 0.12);
                if (glint > 0.3) {
                    box(g, 11, top + height - 2 - i, 6, 1, 0xFFFFFF, 0.35 * glint);
                }
            }
            frame(g, 10, top, 8, height, QUIET, 0.35);
        }
        for (int i = 0; i < menu.type.gauges.size(); i++) {
            gauge(g, i, t);
        }
        for (Slot s : menu.slots) {
            boolean own = s.index < menu.type.slots.size();
            Role role = own ? menu.type.slots.get(s.index).role() : null;
            box(g, s.x, s.y, 16, 16, INSET, 1);
            frame(g, s.x, s.y, 16, 16, role == Role.OUTPUT || role == Role.FILL ? WARM : own ? EDGE : QUIET, own ? 0.55 : 0.22);
            if (own && s.getItem().isEmpty()) {
                sign(g, role, s.x, s.y);
            }
        }
        Box b = menu.type.scene;
        if (b.w() > 20) {
            box(g, b.x(), b.y(), b.w(), b.h(), 0x080D14, 1);
            g.enableScissor(b.x(), b.y(), b.x() + b.w(), b.y() + b.h());
            g.pose().pushMatrix();
            g.pose().translate(b.x(), b.y());
            scene.draw(g, font, b.w(), b.h());
            g.pose().popMatrix();
            g.disableScissor();
            frame(g, b.x(), b.y(), b.w(), b.h(), menu.state() == State.TROUBLE ? BAD : EDGE, 0.35);
        }
        box(g, 10, 105, imageWidth - 20, 1, QUIET, 0.15);
    }

    /** What an empty slot is waiting for. */
    private static void sign(GuiGraphicsExtractor g, Role role, int x, int y) {
        switch (role) {
            case FUEL -> {
                int[] wide = {1, 1, 2, 3, 3, 4, 4, 3};
                for (int i = 0; i < 8; i++) {
                    box(g, x + 8 - wide[i], y + 4 + i, wide[i] * 2, 1, WARM, 0.25);
                }
            }
            case DRAIN, FILL -> { // a bucket with an arrow into or out of it
                for (int i = 0; i < 5; i++) {
                    box(g, x + 4 + i / 2, y + 9 + i, 8 - i / 2 * 2, 1, QUIET, 0.3);
                }
                for (int i = 0; i < 3; i++) {
                    box(g, x + 7 - (role == Role.DRAIN ? 2 - i : i), y + 3 + i, 2 + 2 * (role == Role.DRAIN ? 2 - i : i), 1, role == Role.DRAIN ? EDGE : WARM, 0.45);
                }
            }
            default -> {
            }
        }
    }

    private void gauge(GuiGraphicsExtractor g, int i, double t) {
        Box b = menu.type.gauges.get(i);
        box(g, b.x(), b.y(), b.w(), b.h(), INSET, 1);
        int rgb = MachineRenderer.colour(menu.fluid(i)), light = mix(rgb, 0xFFFFFF, 0.35);
        double high = levels[i] * b.h();
        if (high > 0.2) {
            for (int x = 0; x < b.w(); x++) { // each column by itself: the surface is never quite still
                double wave = Math.min(1.4, high * 0.5) * Math.sin(x * 0.55 + t * 0.13 + i * 2) * 0.7;
                int up = (int) Math.round(Math.clamp(high + wave, 1, b.h()));
                box(g, b.x() + x, b.y() + b.h() - up, 1, up, rgb, 1);
                box(g, b.x() + x, b.y() + b.h() - up, 1, 1, light, 1);
            }
            for (int k = 0; k < 4; k++) {
                double rise = (t * 0.012 + k * 0.27) % 1;
                if (rise * b.h() < high - 3) {
                    box(g, b.x() + 2 + (k * 5 + i * 3) % (b.w() - 4), (int) (b.y() + b.h() - 2 - rise * b.h()), 1, 1, light, 0.6);
                }
            }
        }
        for (int k = 1; k < 8; k++) {
            box(g, b.x() + b.w() - (k % 2 == 0 ? 5 : 3), b.y() + b.h() * k / 8, k % 2 == 0 ? 5 : 3, 1, TEXT, 0.35);
        }
        box(g, b.x() + 1, b.y() + 1, 1, b.h() - 2, 0xFFFFFF, 0.16);
        frame(g, b.x(), b.y(), b.w(), b.h(), menu.type.tanks.get(i).way() == Tank.Way.OUT ? WARM : EDGE, 0.55);
    }

    static int mix(int a, int b, double t) {
        int r = (int) Ease.lerp(a >> 16 & 255, b >> 16 & 255, t), gr = (int) Ease.lerp(a >> 8 & 255, b >> 8 & 255, t), bl = (int) Ease.lerp(a & 255, b & 255, t);
        return r << 16 | gr << 8 | bl;
    }

    private void hopping(GuiGraphicsExtractor g) {
        Box b = menu.type.scene;
        for (Hop h : hops) {
            Slot s = menu.slots.get(h.slot);
            double t = Ease.smooth(h.age), x = Ease.lerp(b.x() + b.w() / 2.0, s.x + 8, t), y = Ease.lerp(b.y() + b.h() * 0.6, s.y + 8, t) - 26 * 4 * h.age * (1 - h.age) * 0.5;
            MachineScene.item(g, h.stack, x, y, 1 + 0.25 * Math.sin(Math.PI * h.age), 1 + 0.25 * Math.sin(Math.PI * h.age), (float) ((1 - t) * 1.2));
        }
    }

    private void tooltips(GuiGraphicsExtractor g) {
        int mx = g.mouseX(), my = g.mouseY();
        if (menu.type.capacity > 0 && over(mx, my, new Box(9, MachineType.TOP, 10, MachineType.BOTTOM - MachineType.TOP))) {
            g.setTooltipForNextFrame(Component.translatable(GUI + "power", menu.power(), menu.type.capacity), mx, my);
        }
        for (int i = 0; i < levels.length; i++) {
            if (over(mx, my, menu.type.gauges.get(i))) {
                g.setTooltipForNextFrame(menu.level(i) == 0 ? Component.translatable(GUI + "empty")
                        : Component.translatable(GUI + "tank", SIMachines.name(menu.fluid(i)), menu.level(i), size(i)), mx, my);
            }
        }
    }

    private boolean over(int mx, int my, Box b) {
        return mx >= leftPos + b.x() && mx < leftPos + b.x() + b.w() && my >= topPos + b.y() && my < topPos + b.y() + b.h();
    }

    /** For tests and addons: which machine this is about. */
    public @Nullable MachineEntity machine() {
        return minecraft.level != null && minecraft.level.getBlockEntity(menu.pos) instanceof MachineEntity m ? m : null;
    }
}
