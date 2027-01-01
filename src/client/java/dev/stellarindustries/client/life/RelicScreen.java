package dev.stellarindustries.client.life;

import dev.stellarindustries.client.ui.Kit;
import dev.stellarindustries.client.ui.Pixels;
import dev.stellarindustries.client.ui.WindowScreen;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.relic.RelicMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Three cards that turn over one after the other. The one that is held down fills up, and then it is one's own. */
public final class RelicScreen extends WindowScreen<RelicMenu> {
    private static final int W = 92, H = 128, GAP = 8;
    private static final double HOLD = 16;
    private List<Item> choices;
    private double[] lift;
    private double time, held;
    private int down = -1, turned;
    private boolean sent;

    public RelicScreen(RelicMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 3 * W + 4 * GAP, H + 30);
        choices = RelicMenu.choices(inventory.player);
        lift = new double[choices.size()];
    }

    private int left(int i) {
        return GAP + i * (W + GAP);
    }

    private int over(double x, double y) {
        for (int i = 0; i < choices.size(); i++) {
            if (x >= leftPos + left(i) && x < leftPos + left(i) + W && y >= topPos + 22 && y < topPos + 22 + H) {
                return i;
            }
        }
        return -1;
    }

    private double mouseX, mouseY;

    @Override
    protected void advance(double ticks) {
        if (choices.isEmpty() && minecraft.player != null) { // the case can reach the hand a moment after the window
            choices = RelicMenu.choices(minecraft.player);
            lift = new double[choices.size()];
            return;
        }
        time += ticks;
        int over = over(mouseX, mouseY);
        for (int i = 0; i < lift.length; i++) {
            lift[i] = near(lift[i], i == over && time > 26 ? 1 : 0, ticks);
        }
        while (turned < choices.size() && time > 9 + 7 * turned) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.9f + 0.15f * turned++, 0.6f));
        }
        if (down >= 0 && over == down && !sent) {
            held += ticks;
            if (held >= HOLD) {
                sent = true;
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, down);
            }
        } else if (!sent) {
            held = Math.max(0, held - ticks * 2);
        }
    }

    @Override
    protected void inside(GuiGraphicsExtractor g) {
        for (int i = 0; i < choices.size(); i++) {
            double turn = Ease.clamp01((time - 8 - 7 * i) / 9);
            boolean front = turn > 0.5;
            double wide = Math.abs(Math.cos(Math.PI * turn));
            int w = Math.max(2, (int) Math.round(W * wide)), x = left(i) + (W - w) / 2, y = 22 - (int) Math.round(4 * lift[i]);
            box(g, x - 1, y - 1, w + 2, H + 2, lift[i] > 0.3 ? 0xF3D16A : 0x373737, 1);
            box(g, x, y, w, H, front ? 0xDCDCDC : 0x2A2413, 1);
            if (front) {
                box(g, x, y, w, 1, 0xFFFFFF, 1);
                box(g, x, y + H - 2, w, 2, 0x9A9A9A, 1);
            }
            if (!front) { // stripes on its back, like the machine it came from
                for (int s = 0; s < H; s += 16) {
                    box(g, x + 1, y + s, w - 2, 8, WARM, 0.25);
                }
                continue;
            }
            if (wide < 0.95) {
                continue;
            }
            Kit.sunk(g, x + 18, y + 10, W - 36, 50, 0x16171C);
            box(g, x + 18, y + 10, W - 36, 50, EDGE, 0.10 + 0.08 * Math.sin(time * 0.12 + i * 2) + 0.12 * lift[i]);
            if (i == down && held > 0) {
                int fill = (int) Math.round(H * Math.min(1, held / HOLD));
                box(g, x, y + H - fill, W, fill, 0xD97A1E, 0.45);
            }
        }
    }

    @Override
    protected void above(GuiGraphicsExtractor g) {
        for (int i = 0; i < choices.size(); i++) {
            if (Ease.clamp01((time - 8 - 7 * i) / 9) < 0.97) {
                continue;
            }
            int x = left(i), y = 22 - (int) Math.round(4 * lift[i]);
            ItemStack stack = new ItemStack(choices.get(i));
            g.pose().pushMatrix();
            float size = 2.6f + 0.25f * (float) lift[i];
            g.pose().translate(x + W / 2f, y + 36 + (float) Math.sin(time * 0.09 + i) * 1.5f);
            g.pose().scale(size, size);
            g.item(stack, -8, -8);
            g.pose().popMatrix();
            Component name = stack.getHoverName();
            g.text(font, name, x + (W - font.width(name)) / 2, y + 66, Pixels.alpha(Kit.INK, 1), false);
            int line = y + 79;
            for (FormattedCharSequence s : font.split(Component.translatable("hint." + BuiltInRegistries.ITEM.getKey(choices.get(i)).toLanguageKey()), W - 10)) {
                if (line > y + H - 9) {
                    break;
                }
                g.text(font, s, x + 5, line, Pixels.alpha(Kit.FAINT, 1), false);
                line += 9;
            }
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g) {
        float a = part("text");
        if (a > 0.04) {
            g.text(font, title, GAP, 8, Pixels.alpha(Kit.INK, a), false);
            Component hold = Component.translatable("gui.stellar_industries.relic.hold");
            g.text(font, hold, imageWidth - GAP - font.width(hold), 8, Pixels.alpha(Kit.FAINT, a), false);
        }
    }

    @Override
    public void mouseMoved(double x, double y) {
        mouseX = x;
        mouseY = y;
        super.mouseMoved(x, y);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        int over = over(event.x(), event.y());
        if (over >= 0 && time > 26) {
            down = over;
            held = 0;
            return true;
        }
        return super.mouseClicked(event, twice);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (!sent) {
            down = down >= 0 && held > 0 ? down : -1;
            if (held < HOLD) {
                down = -1;
                held = 0;
            }
        }
        return super.mouseReleased(event);
    }
}
