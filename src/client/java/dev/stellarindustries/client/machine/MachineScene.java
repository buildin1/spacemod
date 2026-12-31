package dev.stellarindustries.client.machine;

import dev.stellarindustries.client.ui.Pixels;
import dev.stellarindustries.core.flight.Assembly;
import dev.stellarindustries.core.flight.Body;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.machine.MachineLogic.State;
import dev.stellarindustries.machine.MachineMenu;
import dev.stellarindustries.machine.MachineType.Role;
import dev.stellarindustries.machine.Machines;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/**
 * The look inside a machine, in the middle of its window. Everything is made from small rectangles and moves with the work that is
 * being done: it starts up, runs down and stands still when the machine does.
 */
final class MachineScene {
    private static final int STEEL = 0x8794A2, DARK = 0x3A4552, SHINE = 0xC3CED9, HOT = 0xFF7A2E, FLAME = 0xFFC04A, SPARK = 0xFFF1B8,
            EDGE = MachineScreen.EDGE, QUIET = MachineScreen.QUIET, WARM = MachineScreen.WARM, BAD = MachineScreen.BAD, GOOD = MachineScreen.GOOD;

    private final MachineMenu menu;
    /** Ticks since the window was opened, and the same but only counted while the machine works. */
    private double time, turned;
    private double speed, warm, progress, shake;
    private State last = State.IDLE;

    MachineScene(MachineMenu menu) {
        this.menu = menu;
    }

    double time() {
        return time;
    }

    void advance(double ticks) {
        boolean runs = menu.state() == State.RUNNING;
        speed += ((runs ? 1 : 0) - speed) * (1 - Math.exp(-ticks * (runs ? 0.14 : 0.08)));
        warm += ((runs ? 1 : 0) - warm) * (1 - Math.exp(-ticks * (runs ? 0.1 : 0.04)));
        time += ticks;
        turned += ticks * speed;
        double now = menu.total() > 0 ? Math.min(1, menu.progress() / (double) menu.total()) : 0;
        progress = now < progress - 0.2 || now == 0 ? now : progress + (now - progress) * (1 - Math.exp(-ticks * 0.6));
        if (menu.state() != last) {
            if (menu.state() != State.RUNNING && menu.state() != State.IDLE) {
                shake = 1;
            }
            last = menu.state();
        }
        shake *= Math.exp(-ticks * 0.16);
    }

    void draw(GuiGraphicsExtractor g, Font font, int w, int h) {
        for (int x = 6; x < w; x += 12) { // squared paper
            r(g, x, 0, 1, h, EDGE, 0.05);
        }
        for (int y = 6; y < h; y += 12) {
            r(g, 0, y, w, 1, EDGE, 0.05);
        }
        g.pose().pushMatrix();
        if (shake > 0.02) {
            g.pose().translate((float) (Math.sin(time * 2.6) * 2.5 * shake), 0);
        }
        switch (menu.type.id) {
            case "coal_generator" -> coal(g, w, h);
            case "solar_panel" -> solar(g, w, h);
            case "battery_box" -> battery(g, font, w, h);
            case "electric_press" -> press(g, w, h);
            case "crusher" -> crusher(g, w, h);
            case "electric_furnace" -> furnace(g, w, h);
            case "arc_furnace" -> arc(g, w, h);
            case "circuit_fabricator" -> fabricator(g, w, h);
            case "refinery" -> refinery(g, w, h);
            case "electrolyzer" -> electrolyzer(g, w, h);
            case "oxygen_collector" -> collector(g, w, h);
            case "oxygen_compressor" -> compressor(g, w, h);
            case "oxygen_sealer" -> sealer(g, w, h);
            case "oxygen_bubbler" -> bubbler(g, w, h);
            case "fuel_pump" -> pump(g, w, h);
            case "assembly_gantry" -> gantry(g, w, h);
            case "suit_bench" -> suit(g, w, h);
            default -> {
                List<ItemStack> in = items(Role.INPUT);
                if (!in.isEmpty()) {
                    item(g, in.getFirst(), w / 2.0, h / 2.0, 1.5, 1.5, 0);
                }
            }
        }
        g.pose().popMatrix();
        if (menu.type.recipes != null && menu.total() > 0) {
            r(g, 0, h - 2, w, 2, QUIET, 0.2);
            r(g, 0, h - 2, w * progress, 2, menu.state() == State.RUNNING ? EDGE : WARM, 0.95);
            if (progress > 0.01) {
                r(g, w * progress - 2, h - 2, 2, 2, 0xFFFFFF, 0.5 + 0.5 * Math.sin(time * 0.3));
            }
        }
    }

    // ---- small tools -----------------------------------------------------------------------------------------

    private static void r(GuiGraphicsExtractor g, double x, double y, double w, double h, int rgb, double a) {
        int x0 = (int) Math.round(x), y0 = (int) Math.round(y), x1 = (int) Math.round(x + w), y1 = (int) Math.round(y + h);
        if (x1 > x0 && y1 > y0 && a > 0.004) {
            g.fill(x0, y0, x1, y1, Pixels.alpha(rgb, a));
        }
    }

    /** A block with light on its upper and shadow on its lower edge. */
    private static void metal(GuiGraphicsExtractor g, double x, double y, double w, double h, int rgb) {
        r(g, x, y, w, h, rgb, 1);
        r(g, x, y, w, 1, MachineScreen.mix(rgb, 0xFFFFFF, 0.4), 1);
        r(g, x, y + h - 1, w, 1, MachineScreen.mix(rgb, 0, 0.4), 1);
    }

    /** A bar about its middle, turned by an angle in radians. */
    private static void bar(GuiGraphicsExtractor g, double x, double y, double w, double h, double angle, int rgb, double a) {
        g.pose().pushMatrix();
        g.pose().translate((float) x, (float) y).rotate((float) angle).scale((float) w / 16, (float) h / 16);
        g.fill(-8, -8, 8, 8, Pixels.alpha(rgb, a));
        g.pose().popMatrix();
    }

    public static void item(GuiGraphicsExtractor g, ItemStack stack, double x, double y, double sx, double sy, float angle) {
        if (stack.isEmpty() || sx < 0.03 || sy < 0.03) {
            return;
        }
        g.pose().pushMatrix();
        g.pose().translate((float) x, (float) y).rotate(angle).scale((float) sx, (float) sy);
        g.fakeItem(stack, -8, -8);
        g.pose().popMatrix();
    }

    private List<ItemStack> items(Role role) {
        List<ItemStack> all = new ArrayList<>();
        for (int i = 0; i < menu.type.slots.size(); i++) {
            if (menu.type.slots.get(i).role() == role && !menu.shown(i).isEmpty()) {
                all.add(menu.shown(i));
            }
        }
        return all;
    }

    /** Always the same for the same number, from 0 to 1. */
    private static double dice(int n) {
        double v = Math.sin(n * 127.1 + 11.7) * 43758.5453;
        return v - Math.floor(v);
    }

    private void fire(GuiGraphicsExtractor g, double cx, double bottom, int wide, double high, double a) {
        for (int i = -wide; i < wide; i++) {
            double n = 0.55 + 0.3 * Math.sin(i * 1.3 + time * 0.37) + 0.25 * Math.sin(i * 0.7 - time * 0.23), up = high * a * n * (1 - Math.pow((i + 0.5) / wide, 2));
            r(g, cx + i * 2, bottom - up, 2, up, HOT, a);
            r(g, cx + i * 2, bottom - up * 0.6, 2, up * 0.6, FLAME, a);
            r(g, cx + i * 2, bottom - up * 0.28, 2, up * 0.28, SPARK, a);
        }
    }

    // ---- the machines ----------------------------------------------------------------------------------------

    private void press(GuiGraphicsExtractor g, int w, int h) {
        double c = w / 2.0, phase = turned / 25 % 1, down = phase < 0.16 ? 0 : phase < 0.32 ? Ease.in((phase - 0.16) / 0.16) : phase < 0.52 ? 1 : 1 - Ease.smoother((phase - 0.52) / 0.48);
        double hit = phase > 0.32 && phase < 0.55 ? 1 - (phase - 0.32) / 0.23 : 0, flat = 1 - 0.62 * progress, floor = h - 12;
        metal(g, c - 26, floor, 52, 6, DARK);
        metal(g, c - 32, 4, 5, h - 14, STEEL);
        metal(g, c + 27, 4, 5, h - 14, STEEL);
        metal(g, c - 34, 2, 68, 6, DARK);
        List<ItemStack> in = items(Role.INPUT);
        double thick = 16 * flat;
        if (!in.isEmpty()) {
            item(g, in.getFirst(), c, floor - thick / 2 + hit * 0.6, 1.1 + 0.6 * progress, flat, 0);
        }
        double head = Ease.lerp(9, floor - thick - 12, in.isEmpty() ? 0 : down);
        metal(g, c - 4, 7, 8, head - 6, SHINE);
        metal(g, c - 20, head, 40, 11, STEEL);
        r(g, c - 20, head + 3, 40, 2, WARM, 0.9);
        for (int i = 0; i < 10 && hit > 0 && !in.isEmpty(); i++) {
            double side = i % 2 == 0 ? 1 : -1, fly = (1 - hit) * (14 + 18 * dice(i));
            r(g, c + side * (18 + fly), floor - 2 - Math.sin(Math.PI * (1 - hit)) * 9 * dice(i + 40), 1.6, 1.6, SPARK, hit);
        }
    }

    private void crusher(GuiGraphicsExtractor g, int w, int h) {
        double c = w / 2.0, y = h * 0.56, turn = turned / 40 * Math.PI * 2;
        List<ItemStack> in = items(Role.INPUT);
        if (!in.isEmpty()) {
            double drop = progress < 0.1 ? Ease.bounce(progress / 0.1) : 1, small = 1.25 - 0.95 * Ease.ramp(0.35, 1, progress);
            item(g, in.getFirst(), c + Math.sin(turned * 0.9) * 1.2 * speed, Ease.lerp(-8, y - 14, drop) + 12 * progress, small, small, (float) (Math.sin(turned * 0.31) * 0.25));
        }
        for (int side = -1; side <= 1; side += 2) {
            double x = c + side * 15;
            for (int k = 0; k < 8; k++) {
                bar(g, x, y, 31, 4, -side * turn + k * Math.PI / 8, k % 2 == 0 ? STEEL : DARK, 1);
            }
            bar(g, x, y, 21, 21, -side * turn, STEEL, 1);
            bar(g, x, y, 21, 21, -side * turn + Math.PI / 4, STEEL, 1);
            bar(g, x, y, 9, 9, -side * turn, DARK, 1);
            bar(g, x, y, 3, 3, -side * turn, WARM, 1);
        }
        for (int i = 0; i < 14 && !in.isEmpty(); i++) { // crumbs
            double fall = (turned * 0.045 + dice(i)) % 1;
            r(g, c + (dice(i + 9) - 0.5) * 14 * (0.4 + fall), y + 8 + fall * fall * 22, 2, 2, i % 3 == 0 ? SHINE : 0x9A7B5C, warm);
        }
    }

    private void furnace(GuiGraphicsExtractor g, int w, int h) {
        double c = w / 2.0;
        metal(g, c - 34, 5, 68, 4, DARK);
        metal(g, c - 34, h - 12, 68, 4, DARK);
        for (int row = 0; row < 2; row++) {
            for (int i = 0; i < 60; i++) { // a wire bent into waves, and the glow running along it
                double y = (row == 0 ? 13 : h - 17) + 2.6 * Math.sin(i * 0.52), run = 0.75 + 0.25 * Math.sin(i * 0.3 - turned * 0.35);
                r(g, c - 30 + i, y, 1.4, 3, MachineScreen.mix(0x4A3A38, MachineScreen.mix(HOT, SPARK, 0.4 * run), warm * run), 1);
            }
        }
        for (int i = 0; i < 5; i++) {
            r(g, c - 28, 18 + i, 56, 1, HOT, 0.09 * warm * (5 - i));
            r(g, c - 28, h - 20 - i, 56, 1, HOT, 0.09 * warm * (5 - i));
        }
        List<ItemStack> in = items(Role.INPUT);
        for (int i = 0; i < in.size(); i++) {
            double x = c + (i - (in.size() - 1) / 2.0) * 22 * (1 - Ease.smooth(progress));
            item(g, in.get(i), x, h / 2.0 - 1 + Math.sin(time * 0.08 + i) * 0.7, 1.35, 1.35, 0);
        }
        for (int i = 0; i < 9; i++) {
            double up = (turned * 0.03 + dice(i)) % 1;
            r(g, c - 24 + 48 * dice(i + 20) + Math.sin(up * 9 + i) * 2, h - 18 - up * (h - 34), 1.2, 1.2, FLAME, warm * (1 - up) * 0.9);
        }
    }

    private void arc(GuiGraphicsExtractor g, int w, int h) {
        double c = w / 2.0, melt = 5 + 8 * Ease.smooth(progress), top = h - 9 - melt;
        metal(g, c - 34, h - 26, 5, 18, DARK);
        metal(g, c + 29, h - 26, 5, 18, DARK);
        metal(g, c - 34, h - 9, 68, 5, DARK);
        List<ItemStack> in = items(Role.INPUT);
        for (int i = 0; i < in.size(); i++) {
            double s = 1.1 * (1 - 0.85 * Ease.smooth(progress));
            item(g, in.get(i), c + (i - (in.size() - 1) / 2.0) * 18, top - 4 + 7 * progress, s, s, (float) (progress * (i - 1)));
        }
        if (warm > 0.03 || progress > 0) {
            double hot = Math.max(warm, Math.min(1, progress * 3) * 0.5);
            for (int x = -29; x < 29; x++) {
                double wave = Math.sin(x * 0.4 + time * 0.2) + 0.6 * Math.sin(x * 0.9 - time * 0.31);
                r(g, c + x, top + wave, 1, h - 9 - top - wave, HOT, hot);
                r(g, c + x, top + wave, 1, 2, SPARK, hot);
            }
        }
        int beat = (int) (turned / 2);
        for (int k = -1; k <= 1; k++) {
            double x = c + k * 18, end = 20 + 3 * Math.sin(turned * 0.21 + k * 2);
            metal(g, x - 4, 0, 8, end, STEEL);
            r(g, x - 4, end - 4, 8, 4, HOT, warm * 0.85);
            if (speed > 0.3 && dice(beat * 3 + k) > 0.25) { // lightning, new every other tick
                double px = x, step = (top - end) / 6;
                for (int i = 0; i < 6; i++) {
                    double nx = x + (i == 5 ? 0 : (dice(beat * 17 + i * 5 + k) - 0.5) * 11), mx = (px + nx) / 2, len = Math.hypot(nx - px, step) + 1, angle = Math.atan2(step, nx - px);
                    bar(g, mx, end + step * (i + 0.5), len, 3.4, angle, EDGE, 0.4);
                    bar(g, mx, end + step * (i + 0.5), len, 1.3, angle, 0xFFFFFF, 1);
                    px = nx;
                }
            }
        }
    }

    /** Where the lines on the board go, as corners in fields of 0 to 15 by 0 to 8. */
    private static final int[][] LINES = {{1, 1, 5, 1, 5, 4, 9, 4}, {14, 1, 11, 1, 11, 3, 7, 3, 7, 7}, {1, 7, 3, 7, 3, 3}, {14, 7, 12, 7, 12, 5, 9, 5}};

    private void fabricator(GuiGraphicsExtractor g, int w, int h) {
        double c = w / 2.0, bw = 80, bh = 40, x0 = c - bw / 2, y0 = h / 2.0 - bh / 2 - 1;
        metal(g, x0 - 2, y0 - 2, bw + 4, bh + 4, DARK);
        r(g, x0, y0, bw, bh, 0x14523A, 1);
        double total = 0;
        for (int[] line : LINES) {
            for (int i = 2; i < line.length; i += 2) {
                total += Math.abs(line[i] - line[i - 2]) + Math.abs(line[i + 1] - line[i - 1]);
            }
        }
        double left = progress * total, hx = x0, hy = y0;
        for (int[] line : LINES) {
            for (int i = 0; i < line.length; i += 2) {
                double x = x0 + line[i] * 5 + 2, y = y0 + line[i + 1] * 4.6 + 1;
                if (i > 0 && left > 0) {
                    double px = x0 + line[i - 2] * 5 + 2, py = y0 + line[i - 1] * 4.6 + 1, len = Math.abs(line[i] - line[i - 2]) + Math.abs(line[i + 1] - line[i - 1]), t = Math.min(1, left / len);
                    hx = Ease.lerp(px, x, t);
                    hy = Ease.lerp(py, y, t);
                    r(g, Math.min(px, hx), Math.min(py, hy), Math.abs(hx - px) + 2, Math.abs(hy - py) + 2, 0xE8B45A, 1);
                    left -= len;
                }
                if (left > 0 || i == 0) {
                    r(g, x - 1, y - 1, 4, 4, 0xE8D9A8, left > 0 ? 1 : 0.35);
                }
            }
        }
        List<ItemStack> in = items(Role.INPUT);
        for (int i = 0; i < in.size(); i++) {
            double away = Ease.smooth(Ease.ramp(0.05, 0.3, progress));
            item(g, in.get(i), Ease.lerp(x0 - 9, c + (i - 1) * 16, away), Ease.lerp(12 + i * 18, h / 2.0, away), 0.8, 0.8, 0);
        }
        metal(g, hx - 1, 0, 4, h, STEEL);
        metal(g, hx - 4, hy - 13, 10, 8, SHINE);
        if (speed > 0.2) {
            r(g, hx, hy - 5, 2, 6, 0xFFFFFF, speed);
            r(g, hx - 2, hy - 1, 6, 4, EDGE, 0.5 * speed);
            for (int i = 0; i < 5; i++) {
                double fly = (turned * 0.14 + dice(i)) % 1, angle = dice(i + (int) (turned * 0.14 + dice(i)) * 7) * 6.28;
                r(g, hx + 1 + Math.cos(angle) * fly * 10, hy + Math.sin(angle) * fly * 7, 1.2, 1.2, SPARK, (1 - fly) * speed);
            }
        }
    }

    private void coal(GuiGraphicsExtractor g, int w, int h) {
        double burning = menu.extra(1) > 0 ? menu.extra(0) / (double) menu.extra(1) : 0, x = w * 0.27, turn = turned * Math.PI * 2 / 30;
        metal(g, x - 24, h - 10, 48, 5, DARK);
        metal(g, x - 24, 9, 48, 5, DARK);
        metal(g, x - 24, 9, 4, h - 16, DARK);
        metal(g, x + 20, 9, 4, h - 16, DARK);
        fire(g, x, h - 10, 9, 30, Math.max(warm, 0));
        List<ItemStack> fuel = items(Role.FUEL);
        if (!fuel.isEmpty() && warm < 0.3) {
            item(g, fuel.getFirst(), x, h - 19, 1.1, 1.1, 0);
        }
        double cx = w * 0.7, cy = h / 2.0;
        for (int i = 0; i < 6; i++) {
            double a = turn + i * Math.PI / 6;
            bar(g, cx, cy, 42, 5, a, i % 2 == 0 ? STEEL : DARK, 1);
        }
        bar(g, cx, cy, 28, 28, turn, DARK, 1);
        bar(g, cx, cy, 28, 28, turn + Math.PI / 4, DARK, 1);
        bar(g, cx, cy, 22, 22, turn, 0xB66A35, 1);
        bar(g, cx, cy, 22, 22, turn + Math.PI / 4, 0xB66A35, 1);
        bar(g, cx, cy, 8, 8, turn, SHINE, 1);
        for (int i = 0; i < 6; i++) { // steam on its way over
            double t = (turned * 0.04 + i / 6.0) % 1;
            r(g, Ease.lerp(x + 24, cx - 16, t), 16 + 5 * Math.sin(t * 6 + i) + t * 6, 4 - 2 * t, 4 - 2 * t, 0xDDE6EE, warm * 0.6 * Math.sin(Math.PI * t));
        }
        r(g, x - 24, 4, 48, 2, QUIET, 0.2);
        r(g, x - 24, 4, 48 * burning, 2, WARM, 0.9);
    }

    private void solar(GuiGraphicsExtractor g, int w, int h) {
        double sun = menu.extra(0) / 1000.0, day = menu.note() == Machines.N_NIGHT ? 0 : 1, c = w / 2.0;
        r(g, 0, 0, w, h, MachineScreen.mix(0x0A1226, 0x3A78B8, sun), 0.75);
        for (int i = 0; i < 30; i++) {
            r(g, dice(i) * w, dice(i + 50) * (h - 24), 1, 1, 0xFFFFFF, (1 - sun) * (0.35 + 0.5 * Math.pow(Math.sin(time * 0.05 + i), 2)));
        }
        double x = c + 30 * (1 - sun), y = 34 - 22 * Math.max(sun, 0);
        if (sun > 0.01) {
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4 + time * 0.01;
                bar(g, x + Math.cos(a) * 14, y + Math.sin(a) * 14, 5 + 2 * Math.sin(time * 0.1 + i * 2), 2, a, FLAME, 0.8 * sun);
            }
            bar(g, x, y, 15, 15, 0, FLAME, 1);
            bar(g, x, y, 11, 19, 0, FLAME, 1);
            bar(g, x, y, 19, 11, 0, FLAME, 1);
            bar(g, x, y, 11, 11, 0, SPARK, 1);
        } else if (day == 0) {
            Pixels.planet(g, (int) (c + 26), 15, 8, 1, Body.MOON, 0.9);
        }
        metal(g, c - 2, h - 16, 4, 12, STEEL);
        metal(g, c - 14, h - 6, 28, 3, DARK);
        for (int i = 0; i < 8; i++) {
            for (int k = 0; k < 2; k++) {
                r(g, c - 40 + i * 10, h - 26 + k * 6, 9, 5, 0x1D3F78, 1);
                double glint = Math.pow(Math.max(0, Math.sin(i * 0.7 + k * 0.4 - time * 0.07)), 10) * sun;
                r(g, c - 40 + i * 10, h - 26 + k * 6, 9, 5, 0x9FD8FF, 0.15 * sun + 0.6 * glint);
            }
        }
        r(g, c - 41, h - 27, 81, 1, SHINE, 1);
        r(g, c - 41, h - 14, 81, 1, SHINE, 1);
        for (int i = 0; i < 4; i++) { // power running down the pole
            double t = (turned * 0.05 + i / 4.0) % 1;
            r(g, c - 1, h - 14 + t * 10, 2, 2, EDGE, warm);
        }
    }

    private void battery(GuiGraphicsExtractor g, Font font, int w, int h) {
        double full = menu.power() / (double) Math.max(1, menu.type.capacity), c = w / 2.0;
        for (int i = 0; i < 10; i++) {
            double x = c - 66 + (i % 5) * 27, y = i < 5 ? 5 : 26, part = Ease.clamp01(full * 10 - i);
            metal(g, x + 21, y + 4, 3, 7, STEEL);
            metal(g, x, y, 21, 15, DARK);
            r(g, x + 2, y + 2, 17, 11, 0x0A1018, 1);
            r(g, x + 2, y + 2, 17 * part, 11, full < 0.12 ? BAD : MachineScreen.mix(EDGE, GOOD, full), 0.9);
            double glint = (time * 0.03 - i * 0.12) % 2;
            if (part > 0.1 && glint > 0 && glint < 1) {
                r(g, x + 2 + glint * 15 * part, y + 2, 2, 11, 0xFFFFFF, 0.4 * Math.sin(Math.PI * glint));
            }
        }
        double shown = full * 100;
        int width = Pixels.rollingWidth(shown);
        Pixels.rolling(g, font, shown, (int) c - width / 2 - 4, h - 14, MachineScreen.TEXT, 1);
        g.text(font, "%", (int) c + width / 2 - 2, h - 14, Pixels.alpha(QUIET, 1), false);
    }

    private void refinery(GuiGraphicsExtractor g, int w, int h) {
        double c = w / 2.0;
        int oil = 0x5A4632, fuel = MachineRenderer.colour(dev.stellarindustries.registry.SIFluids.ROCKET_FUEL);
        metal(g, c - 13, 5, 26, h - 20, DARK);
        for (int i = 0; i < 5; i++) { // trays, the lighter the higher
            double y = 8 + i * 7.6;
            r(g, c - 11, y, 22, 6, MachineScreen.mix(MachineScreen.mix(fuel, oil, i / 4.0), 0, 0.5 * (1 - warm)), 0.95);
            for (int k = 0; k < 3; k++) {
                double up = (turned * 0.05 + dice(i * 3 + k)) % 1;
                r(g, c - 9 + 18 * dice(i * 5 + k), y + 5 - up * 5, 1.4, 1.4, SPARK, warm * 0.7 * Math.sin(Math.PI * up));
            }
        }
        fire(g, c, h - 4, 8, 12, warm);
        metal(g, 0, h - 24, c - 13, 5, STEEL);
        metal(g, c + 13, 12, w - c - 13, 5, STEEL);
        for (int i = 0; i < 4; i++) {
            double t = (turned * 0.03 + i / 4.0) % 1;
            r(g, t * (c - 15), h - 23, 4, 3, oil, warm);
            r(g, c + 13 + t * (w - c - 15), 13, 4, 3, fuel, warm);
        }
    }

    private void electrolyzer(GuiGraphicsExtractor g, int w, int h) {
        double c = w / 2.0, top = 15;
        r(g, c - 28, top, 56, h - top - 8, 0x3F76E4, 0.45);
        for (int x = -28; x < 28; x++) {
            r(g, c + x, top + Math.sin(x * 0.4 + time * 0.12) * 1.1, 1, 1.4, 0xBFD7FF, 0.8);
        }
        r(g, c - 29, 8, 1, h - 15, SHINE, 0.7);
        r(g, c + 28, 8, 1, h - 15, SHINE, 0.7);
        r(g, c - 29, h - 8, 58, 1, SHINE, 0.7);
        for (int side = -1; side <= 1; side += 2) {
            metal(g, c + side * 14 - 2, 5, 4, h - 18, side < 0 ? 0xC9713C : SHINE);
            r(g, c + side * 14 - 2, 5 + (turned * 0.8) % (h - 20), 4, 3, EDGE, warm * 0.8);
            for (int i = 0; i < (side < 0 ? 7 : 13); i++) { // twice as much hydrogen as oxygen
                double up = (turned * 0.028 + dice(i + side * 30)) % 1, size = 1.5 + 1.6 * dice(i + 70);
                r(g, c + side * 14 + (dice(i + side * 9) - 0.5) * 14 + Math.sin(up * 8 + i) * 1.5, h - 14 - up * (h - 30), size, size, side < 0 ? 0x9FE0FF : 0xFFFFFF, warm * Math.min(1, 4 * (1 - up)));
            }
        }
        r(g, c - 16, 3, 32, 2, WARM, 0.8);
    }

    private void collector(GuiGraphicsExtractor g, int w, int h) {
        double x = w * 0.68, y = h / 2.0, turn = turned * Math.PI * 2 / 12;
        for (int i = 0; i < Math.min(12, 3 + menu.extra(0) / 5); i++) { // a twig, and what it breathes out
            double lx = 12 + 26 * dice(i), ly = 10 + (h - 22) * dice(i + 31), sway = Math.sin(time * 0.06 + i) * 1.5;
            int leaf = MachineScreen.mix(0x3E8A3A, 0x7CC35A, dice(i + 77));
            if (menu.extra(0) > 0) {
                bar(g, lx + sway, ly, 8, 5, 0.6 + dice(i + 5), leaf, 1);
                bar(g, lx + sway, ly, 5, 8, 0.6 + dice(i + 5), leaf, 1);
            }
            double t = (turned * 0.02 + dice(i + 13)) % 1;
            r(g, Ease.lerp(lx + 4, x - 4, Ease.in(t)), Ease.lerp(ly, y, t) + Math.sin(t * 7 + i) * 3, 2, 2, 0x9FE0FF, warm * Math.sin(Math.PI * t));
        }
        bar(g, x, y, 46, 46, 0, DARK, 1);
        bar(g, x, y, 40, 40, 0, 0x0A1018, 1);
        for (int k = 0; k < 4; k++) {
            double a = turn + k * Math.PI / 2;
            bar(g, x + Math.cos(a) * 10, y + Math.sin(a) * 10, 17, 7, a + 0.35, STEEL, 1);
        }
        bar(g, x, y, 8, 8, turn, WARM, 1);
        for (int i = -1; i <= 1; i++) {
            r(g, x - 20, y + i * 11, 40, 1, SHINE, 0.35);
        }
    }

    private void compressor(GuiGraphicsExtractor g, int w, int h) {
        double c = w / 2.0, full = menu.extra(1) > 0 ? menu.extra(0) / (double) menu.extra(1) : 0, y0 = 14, high = h - 24;
        for (int side = -1; side <= 1; side += 2) {
            double x = c + side * 38, move = 0.5 + 0.5 * Math.cos(turned * Math.PI * 2 / 24 + (side > 0 ? Math.PI : 0));
            metal(g, x - 9, 18, 18, h - 26, DARK);
            r(g, x - 7, 20, 14, h - 30, 0x0A1018, 1);
            r(g, x - 7, 24 + move * 14, 14, h - 34 - move * 14, 0x9FE0FF, 0.25 + 0.35 * move * warm);
            metal(g, x - 7, 20 + move * 14, 14, 5, SHINE);
            metal(g, x - 2, 4 + move * 14, 4, 17, STEEL);
            double t = turned / 12 % 1;
            r(g, side < 0 ? Ease.lerp(x + 9, c - 13, t) : Ease.lerp(x - 9, c + 13, t) - 3, h - 13, 3, 2, 0x9FE0FF, warm);
        }
        if (menu.extra(1) > 0) { // the bottle
            metal(g, c - 4, 5, 8, 6, WARM);
            metal(g, c - 12, y0 - 3, 24, high + 5, STEEL);
            r(g, c - 9, y0, 18, high, 0x0A1018, 1);
            for (int x = -9; x < 9; x++) {
                double up = Math.clamp(full * high + Math.sin(x * 0.6 + time * 0.15), 0, high);
                r(g, c + x, y0 + high - up, 1, up, 0x8FD3F4, 0.95);
            }
            r(g, c - 7, y0 + 1, 2, high - 2, 0xFFFFFF, 0.3);
        } else {
            for (int i = 0; i < 12; i++) {
                r(g, c - 12 + i * 2, y0 - 3, 1, 1, QUIET, 0.6);
                r(g, c - 12 + i * 2, y0 + high + 1, 1, 1, QUIET, 0.6);
                r(g, c - 12, y0 - 3 + i * 3.6, 1, 1.4, QUIET, 0.6);
                r(g, c + 11, y0 - 3 + i * 3.6, 1, 1.4, QUIET, 0.6);
            }
        }
    }

    private void sealer(GuiGraphicsExtractor g, int w, int h) {
        double c = w / 2.0, x0 = c - 46, y0 = 7, rw = 92, rh = h - 17;
        boolean leak = menu.note() == Machines.N_LEAK, open = menu.note() == Machines.N_TOO_LARGE;
        double air = leak || open ? 0.25 : menu.extra(1) / 1000.0;
        r(g, x0, y0, rw, rh, 0x2C6E9C, 0.12 + 0.4 * air);
        for (int i = 0; i < 40; i++) {
            if (dice(i + 3) > 0.15 + air) {
                continue;
            }
            double x, y, a = 0.75;
            if (leak || open) { // all of it wants out of the hole
                double t = (time * 0.018 + dice(i)) % 1;
                x = Ease.lerp(x0 + rw * dice(i + 60), x0 + rw + 6, Ease.in(t));
                y = Ease.lerp(y0 + rh * dice(i + 90), y0 + 15, t);
                a *= Math.sin(Math.PI * t);
            } else {
                x = x0 + 3 + (rw - 6) * (0.5 + 0.5 * Math.sin(time * 0.011 * (0.5 + dice(i + 5)) + i * 2.4));
                y = y0 + 3 + (rh - 6) * (0.5 + 0.5 * Math.sin(time * 0.013 * (0.5 + dice(i + 25)) + i * 1.7));
            }
            r(g, x, y, 1.6, 1.6, 0xBFEAFF, a);
        }
        int wall = leak || open ? BAD : STEEL;
        r(g, x0 - 3, y0 - 3, rw + 6, 3, wall, 1);
        r(g, x0 - 3, y0 + rh, rw + 6, 3, wall, 1);
        r(g, x0 - 3, y0, 3, rh, wall, 1);
        r(g, x0 + rw, y0, 3, leak || open ? 9 : rh, wall, 1);
        if (leak || open) {
            r(g, x0 + rw, y0 + 21, 3, rh - 21, wall, 1);
            r(g, x0 + rw - 1, y0 + 9, 5, 12, BAD, 0.35 + 0.35 * Math.sin(time * 0.35));
        }
        if (menu.note() == Machines.N_LOOKING) {
            r(g, x0 + (time * 1.6) % rw, y0, 2, rh, EDGE, 0.7);
        }
        metal(g, c - 9, y0 + rh - 11, 18, 11, DARK);
        for (int k = 0; k < 3; k++) {
            bar(g, c, y0 + rh - 12, 16 * Math.abs(Math.cos(turned * 0.3 + k)), 2, 0, SHINE, 1);
        }
    }

    private void bubbler(GuiGraphicsExtractor g, int w, int h) {
        double c = w / 2.0, ground = h - 11, size = menu.extra(0) / 50.0, radius = 4 + 40 * size;
        for (int i = 0; i < 24; i++) {
            r(g, dice(i) * w, dice(i + 20) * ground, 1, 1, 0xFFFFFF, 0.4);
        }
        r(g, 0, ground, w, 11, 0x85868A, 1);
        for (int i = 0; i < 6; i++) {
            r(g, dice(i + 9) * w, ground + 2 + 5 * dice(i), 7, 2, 0x6A6B70, 1);
        }
        if (size > 0.02) {
            for (int y = 0; y < ground; y++) {
                double up = ground - y - 0.5, half = radius > up ? Math.sqrt(radius * radius - up * up) : 0;
                double wave = 0.13 + 0.12 * Math.pow(0.5 + 0.5 * Math.sin(up * 0.25 - time * 0.09), 4);
                r(g, c - half, y, 2 * half, 1, EDGE, wave);
                double edge = radius > up ? Math.min(half, Math.max(1.5, half - Math.sqrt(Math.max(0, (radius - 1.5) * (radius - 1.5) - up * up)))) : 0;
                r(g, c - half, y, edge, 1, 0xBFEAFF, 0.85);
                r(g, c + half - edge, y, edge, 1, 0xBFEAFF, 0.85);
            }
        }
        metal(g, c - 7, ground - 8, 14, 8, DARK);
        double glow = 3 + 1.2 * Math.sin(time * 0.12) * warm;
        bar(g, c, ground - 12, glow * 2, glow * 2, time * 0.03, 0x9FE0FF, 0.4 + 0.6 * warm);
        double man = c + 20; // someone who can take the helmet off there
        r(g, man, ground - 13, 5, 5, size * 40 > 24 ? 0xE0AC80 : 0xE8ECEF, 1);
        r(g, man, ground - 8, 5, 5, 0xE8ECEF, 1);
        r(g, man, ground - 3, 2, 3, 0xC4CCD4, 1);
        r(g, man + 3, ground - 3, 2, 3, 0xC4CCD4, 1);
    }

    /** Half the width of the rocket at each height, from the tip down, in 46 rows. */
    private static double hull(double row) {
        return row < 12 ? 1 + 8 * Math.sqrt(row / 12) : 9;
    }

    private void pump(GuiGraphicsExtractor g, int w, int h) {
        double x = w * 0.66, full = menu.extra(1) > 0 ? menu.extra(0) / (double) menu.extra(1) : 0, need = menu.extra(1) > 0 ? menu.extra(2) / (double) menu.extra(1) : 0;
        boolean there = menu.extra(1) > 0;
        int fuel = MachineRenderer.colour(dev.stellarindustries.registry.SIFluids.ROCKET_FUEL);
        r(g, 0, h - 7, w, 3, DARK, 1);
        for (int row = 0; row < 46; row++) {
            double half = hull(row), y = 4 + row;
            r(g, x - half, y, 2 * half, 1, there ? 0xDDE4EA : QUIET, there ? 1 : 0.18);
            if (row > 13 && row < 42 && there) {
                r(g, x - half + 2, y, 2 * half - 4, 1, 0x141F2B, 1);
                if ((42 - row) / 28.0 <= full + 0.01 * Math.sin(time * 0.2)) {
                    r(g, x - half + 2, y, 2 * half - 4, 1, fuel, 1);
                }
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 8; i++) {
                r(g, side < 0 ? x - 10 - i / 2.0 : x + 9, 40 + i, 1 + i / 2.0, 1, 0xE0692F, there ? 1 : 0.18);
            }
        }
        if (there) {
            double y = 46 - need * 28;
            r(g, x + 11, y, 12, 1, menu.extra(0) >= menu.extra(2) ? GOOD : WARM, 0.9);
            for (int i = 0; i < 3; i++) {
                r(g, x + 11 + i, y - i, 1, 1 + 2 * i, menu.extra(0) >= menu.extra(2) ? GOOD : WARM, 0.9);
            }
        }
        double from = w * 0.2, to = x - 9;
        metal(g, from - 14, h - 27, 26, 20, STEEL);
        r(g, from - 14, h - 22, 26, 3, WARM, 0.9);
        for (int k = 0; k < 3; k++) {
            bar(g, from - 1, h - 13, 9, 2, turned * 0.2 + k * Math.PI / 3, DARK, 1);
        }
        if (there) {
            for (int i = 0; i <= 40; i++) { // the hose, with gulps going through it
                double t = i / 40.0, y = Ease.lerp(h - 20, 34, t) + 26 * t * (1 - t), gulp = Math.pow(Math.max(0, Math.sin(t * 14 - turned * 0.4)), 4) * speed;
                r(g, Ease.lerp(from + 12, to, t) - 1, y - 1 - gulp, 2, 3 + 2 * gulp, MachineScreen.mix(0x222A33, fuel, gulp), 1);
            }
        }
    }

    /** A suit on a stand, sewn together from the boots up. */
    private void suit(GuiGraphicsExtractor g, int w, int h) {
        double c = w / 2.0, floor = h - 8;
        r(g, c - 20, floor, 40, 3, DARK, 1);
        String[] rows = {"   gggggg   ", "  gyyyyyyg  ", "  gyyyyyyg  ", "  gyyyyyyg  ", "   gggggg   ", " oowwwwwwoo ", " wwwwwwwwww ", " wwwbbbbwww ", " wwwbbbbwww ", " ww wwww ww ", " dd oooo dd ", "    wwww    ", "    ww ww   ", "    ww ww   ", "    ww ww   ", "    dd dd   ", "   ddd ddd  "};
        double done = progress * rows.length, size = 2.7;
        for (int y = 0; y < rows.length; y++) {
            boolean there = rows.length - 1 - y < done;
            for (int x = 0; x < 12; x++) {
                int rgb = switch (rows[y].charAt(x)) {
                    case 'g' -> STEEL;
                    case 'y' -> 0xE0A33A;
                    case 'o' -> 0xD9622B;
                    case 'w' -> 0xE4E7E9;
                    case 'b' -> 0x0F2C38;
                    case 'd' -> 0x545C65;
                    default -> -1;
                };
                if (rgb >= 0) {
                    r(g, c + (x - 6) * size, floor - (rows.length - y) * size, size + 0.4, size + 0.4, there ? rgb : QUIET, there ? 1 : 0.16);
                }
            }
        }
        List<ItemStack> in = items(Role.INPUT);
        for (int i = 0; i < in.size(); i++) {
            item(g, in.get(i), c - 38 + (i % 2) * 76, 14 + (i / 2) * 20 + Math.sin(time * 0.08 + i) * 1.5, 0.9, 0.9, 0);
        }
        if (speed > 0.05) { // the needle runs to and fro along the seam
            double x = c + 17 * Math.sin(turned * 0.35), y = floor - done * size;
            r(g, x - 0.5, y - 9 + 3 * Math.abs(Math.sin(turned * 0.9)), 1.4, 9, SHINE, speed);
            for (int i = 0; i < 12; i++) {
                r(g, x + (c + 34 - x) * i / 12, y - 6 + 4 * Math.sin(i * 0.5 + turned * 0.2), 1.2, 1.2, WARM, speed * 0.8);
            }
        }
    }

    private void gantry(GuiGraphicsExtractor g, int w, int h) {
        double c = w * 0.6, floor = h - 8, k = (floor - 5) / Assembly.HOOK;
        RocketEntity ship = null;
        if (Minecraft.getInstance().level != null) {
            for (RocketEntity r : Minecraft.getInstance().level.getEntitiesOfClass(RocketEntity.class, new AABB(menu.pos).inflate(3, 2, 3))) {
                ship = r.built() < 1 || ship == null ? r : ship;
            }
        }
        double built = ship == null ? 0 : ship.built();
        r(g, c - 22, floor, 44, 3, DARK, 1);
        rocket(g, c, floor, k, 1, QUIET, 0.2);
        if (ship != null) {
            rocket(g, c, floor, k, built, -1, 1);
        }
        double mast = w * 0.22;
        for (int i = 0; i < 9; i++) {
            double y = floor - 6 * (i + 1);
            r(g, mast - 3, y, 1, 6, WARM, 0.9);
            r(g, mast + 2, y, 1, 6, WARM, 0.9);
            bar(g, mast, y + 3, 7, 1, i % 2 == 0 ? 0.9 : -0.9, WARM, 0.7);
        }
        r(g, mast - 8, 4, c - mast + 10, 2, WARM, 0.95);
        metal(g, mast - 10, 3, 6, 6, DARK);
        double drop = ship != null && built < 1 ? Assembly.hook(built) * k : 4 + 2 * Math.sin(time * 0.05);
        r(g, c, 6, 1, drop, SHINE, 0.9);
        r(g, c - 2, 5 + drop, 5, 3, WARM, 1);
        List<ItemStack> in = items(Role.INPUT);
        if (ship == null && speed > 0.05 && !in.isEmpty()) { // small parts are made on the bench
            for (int i = 0; i < in.size(); i++) {
                double a = turned * 0.05 + i * Math.PI * 2 / in.size(), away = 20 * (1 - Ease.smooth(progress));
                item(g, in.get(i), c + Math.cos(a) * away, h / 2.0 + Math.sin(a) * away * 0.6, 0.9, 0.9, 0);
            }
        }
    }

    /** The rocket from the side, as far as it is built: engine, hull, fins, nose. Colour -1 for its own colours. */
    private static void rocket(GuiGraphicsExtractor g, double c, double floor, double k, double built, int rgb, double a) {
        for (int i = 0; i < Assembly.PIECES; i++) {
            double up = built >= 1 ? 0 : Assembly.above(built, i) * k;
            if (up < 0) {
                continue;
            }
            double y = floor - up;
            switch (i) {
                case 0 -> {
                    r(g, c - 4, y - 34 * k, 8, 14 * k, rgb < 0 ? 0x56616D : rgb, a);
                    r(g, c - 6, y - 20 * k, 12, 8 * k, rgb < 0 ? 0x39424C : rgb, a);
                    r(g, c - 11, y - 24 * k, 2, 24 * k, rgb < 0 ? STEEL : rgb, a);
                    r(g, c + 9, y - 24 * k, 2, 24 * k, rgb < 0 ? STEEL : rgb, a);
                }
                case 1 -> {
                    r(g, c - 8, y - 112 * k, 16, 78 * k, rgb < 0 ? 0xDDE4EA : rgb, a);
                    if (rgb < 0) {
                        r(g, c + 4, y - 112 * k, 4, 78 * k, 0xAEB8C2, 1);
                        r(g, c - 3, y - 96 * k, 6, 12 * k, 0x62BEE0, 1);
                        r(g, c - 8, y - 72 * k, 16, 5 * k, 0xE0692F, 1);
                    }
                }
                case 2 -> {
                    for (int side = -1; side <= 1; side += 2) {
                        for (int row = 0; row < 8; row++) {
                            double wide = 1 + row * 0.7;
                            r(g, side < 0 ? c - 8 - wide : c + 8, y - 56 * k + row, wide, 1, rgb < 0 ? 0xE0692F : rgb, a);
                        }
                    }
                }
                default -> {
                    double high = 38 * k;
                    for (int row = 0; row < high; row++) {
                        double half = 8 * Math.sqrt((row + 0.5) / high);
                        r(g, c - half, y - 150 * k + row, 2 * half, 1, rgb < 0 ? row < 4 ? 0xE0692F : 0xDDE4EA : rgb, a);
                    }
                }
            }
        }
    }
}
