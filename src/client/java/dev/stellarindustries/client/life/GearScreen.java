package dev.stellarindustries.client.life;

import com.mojang.blaze3d.platform.InputConstants;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.client.ui.Pixels;
import dev.stellarindustries.client.ui.WindowScreen;
import dev.stellarindustries.life.Gear;
import dev.stellarindustries.life.GearMenu;
import dev.stellarindustries.life.SuitItem;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/** Oneself in the suit, and the slots for it. */
public final class GearScreen extends WindowScreen<GearMenu> {
    public static final KeyMapping KEY = new KeyMapping("key.stellar_industries.gear", InputConstants.KEY_U, dev.stellarindustries.client.ui.RouteMap.CATEGORY);
    private double time, left, right;

    public GearScreen(GearMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 204, 188);
    }

    @Override
    protected void advance(double ticks) {
        time += ticks;
        left = near(left, share(1), ticks * 0.5);
        right = near(right, share(2), ticks * 0.5);
    }

    private double share(int slot) {
        return menu.slots.get(slot).getItem().getItem() instanceof dev.stellarindustries.air.BottleItem b ? dev.stellarindustries.air.BottleItem.level(menu.slots.get(slot).getItem()) / (double) b.size() : 0;
    }

    private boolean dressed() {
        return menu.slots.getFirst().getItem().getItem() instanceof SuitItem;
    }

    @Override
    protected void inside(GuiGraphicsExtractor g) {
        box(g, 10, 20, 70, 72, 0x080D14, 1);
        for (int i = 0; i < 6; i++) { // rings that rise around whoever stands there
            double t = (time * 0.012 + i / 6.0) % 1;
            box(g, 10 + 8, (int) (90 - 68 * t), 54, 1, EDGE, 0.25 * Math.sin(Math.PI * t));
        }
        frame(g, 10, 20, 70, 72, EDGE, 0.35);
        for (Slot s : menu.slots) {
            slot(g, s.x, s.y, s.index < 3 ? s.index == 0 ? WARM : EDGE : QUIET, s.index < 3 ? 0.55 : 0.22);
            if (s.index > 0 && s.index < 3 && s.getItem().isEmpty()) { // a bottle belongs here
                box(g, s.x + 7, s.y + 2, 2, 2, QUIET, 0.35);
                box(g, s.x + 5, s.y + 4, 6, 10, QUIET, 0.25);
            } else if (s.index == 0 && s.getItem().isEmpty()) {
                box(g, s.x + 5, s.y + 2, 6, 5, QUIET, 0.35);
                box(g, s.x + 4, s.y + 8, 8, 6, QUIET, 0.25);
            }
        }
        for (int i = 1; i <= 2; i++) {
            int y = GearMenu.SLOT_Y[i];
            box(g, 110, y + 9, 84, 5, INSET, 1);
            box(g, 110, y + 9, (int) Math.round(84 * (i == 1 ? left : right)), 5, EDGE, 0.9);
            frame(g, 110, y + 9, 84, 5, QUIET, 0.3);
        }
        box(g, 10, 105, imageWidth - 20, 1, QUIET, 0.15);
    }

    @Override
    protected void above(GuiGraphicsExtractor g) {
        if (minecraft.player != null) {
            g.pose().pushMatrix();
            g.pose().translate(-leftPos, -topPos);
            EntityPortraitWidget.extractEntityInInventoryFollowsMouse(g, leftPos + 11, topPos + 21, leftPos + 79, topPos + 91, 29, 0.0625f, minecraft.player);
            g.pose().popMatrix();
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g) {
        float a = part("text");
        if (a < 0.04) {
            return;
        }
        g.text(font, title, 10, 7, Pixels.alpha(TEXT, a), false);
        Component suit = dressed() ? Component.translatable("gui.stellar_industries.gear.limit", (int) ((SuitItem) menu.slots.getFirst().getItem().getItem()).limit()) : Component.translatable("gui.stellar_industries.gear.none");
        g.text(font, suit, 110, GearMenu.SLOT_Y[0] + 4, Pixels.alpha(dressed() ? TEXT : WARM, a), false);
        for (int i = 1; i <= 2; i++) {
            int s = dev.stellarindustries.air.BottleItem.level(menu.slots.get(i).getItem());
            g.text(font, Component.translatable("gui.stellar_industries.gear.oxygen", LifeHud.clock(s)), 110, GearMenu.SLOT_Y[i] - 1, Pixels.alpha(menu.slots.get(i).getItem().isEmpty() ? QUIET : TEXT, a), false);
        }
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
