package dev.stellarindustries.client.ui;

import dev.stellarindustries.client.anim.ClipFile;
import dev.stellarindustries.client.anim.Cues;
import dev.stellarindustries.core.anim.Playhead;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** The look all our windows share: how they unfold, their frame and their slots. */
public abstract class WindowScreen<M extends AbstractContainerMenu> extends AbstractContainerScreen<M> {
    public static final int PANEL = 0x0C131C, INSET = 0x141F2B, EDGE = 0x4FC3E8, TEXT = 0xE6EEF4, QUIET = 0x8FA3B3, WARM = 0xFFB347, BAD = 0xFF6B57, GOOD = 0x7CE0A0;

    private final Playhead open = new Playhead(ClipFile.get("ui/machine_window"));

    protected WindowScreen(M menu, Inventory inventory, Component title, int width, int height) {
        super(menu, inventory, title, width, height);
    }

    /** Once a frame. */
    protected abstract void advance(double ticks);

    /** Everything under the slots. The origin is the corner of the window. */
    protected abstract void inside(GuiGraphicsExtractor g);

    /** Everything above the slots. */
    protected void above(GuiGraphicsExtractor g) {
    }

    protected void tooltips(GuiGraphicsExtractor g) {
    }

    protected final float part(String name) {
        return open.clip().value(name, open.time(1), 1);
    }

    /** How far things come towards where they should be in this frame. */
    protected static double near(double from, double to, double ticks) {
        return Math.abs(to - from) < 0.0005 ? to : to + (from - to) * Math.exp(-ticks * 0.35);
    }

    protected static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int rgb, double a) {
        g.fill(x, y, x + w, y + h, Pixels.alpha(rgb, a));
    }

    protected static void frame(GuiGraphicsExtractor g, int x, int y, int w, int h, int rgb, double a) {
        box(g, x - 1, y - 1, w + 2, 1, rgb, a);
        box(g, x - 1, y + h, w + 2, 1, rgb, a);
        box(g, x - 1, y, 1, h, rgb, a);
        box(g, x + w, y, 1, h, rgb, a);
    }

    protected static void slot(GuiGraphicsExtractor g, int x, int y, int rgb, double a) {
        box(g, x, y, 16, 16, INSET, 1);
        frame(g, x, y, 16, 16, rgb, a);
    }

    @Override
    public final void extractBackground(GuiGraphicsExtractor g) {
        super.extractBackground(g);
        double ticks = Math.min(4, g.deltaTracker().getRealtimeDeltaTicks());
        open.advance(ticks, cue -> {
            if (minecraft.player != null) {
                Cues.play(cue, minecraft.player);
            }
        });
        advance(ticks);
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
    public final void extractContents(GuiGraphicsExtractor g) {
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
        above(g);
        g.pose().popMatrix();
        if (closed) {
            g.disableScissor();
        } else {
            tooltips(g);
        }
    }
}
