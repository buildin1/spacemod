package dev.stellarindustries.client.ui;

import dev.stellarindustries.client.journal.JournalScreen;
import dev.stellarindustries.client.map.StarMapScreen;
import dev.stellarindustries.registry.SIItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** One book with three pages: what one carries, the log and the star map. The tabs stand on top of each of them. */
public final class Tabs {
    public static final int HEIGHT = 28, WIDE = 28, STEP = 29;

    public enum Page {
        BAG, LOG, MAP
    }

    private Tabs() {
    }

    private static ItemStack icon(Page p) {
        return new ItemStack(switch (p) {
            case BAG -> SIItems.ORBITAL_SUIT;
            case LOG -> Items.WRITABLE_BOOK;
            case MAP -> Items.SPYGLASS;
        });
    }

    /** Before the panel below is drawn. @param x the left edge of that panel, @param y its top */
    public static void behind(GuiGraphicsExtractor g, int x, int y, Page open) {
        for (Page p : Page.values()) {
            if (p != open) {
                int at = x + 4 + p.ordinal() * STEP;
                Kit.panel(g, at, y - 25, WIDE, 30);
                Kit.box(g, at + 3, y - 22, WIDE - 6, 24, 0x000000, 0.14);
            }
        }
    }

    /** After it. */
    public static void front(GuiGraphicsExtractor g, int x, int y, Page open) {
        int at = x + 4 + open.ordinal() * STEP;
        Kit.panel(g, at, y - HEIGHT, WIDE, 34);
        Kit.box(g, at + 3, y, WIDE - 6, 6, 0xC6C6C6);
        Kit.box(g, at + 1, y + 1, WIDE - 2, 2, 0xC6C6C6);
        Kit.box(g, at + 1, y + 1, 2, 2, 0xFFFFFF);
        Kit.box(g, at + 1, y + 3, WIDE - 2, 3, 0xC6C6C6);
        if (open != Page.BAG) {
            Kit.box(g, at, y + 1, 1, 2, 0xFFFFFF);
        }
        for (Page p : Page.values()) {
            g.item(icon(p), x + 10 + p.ordinal() * STEP, y - (p == open ? 21 : 19));
        }
    }

    private static Page at(int x, int y, double mx, double my) {
        for (Page p : Page.values()) {
            int left = x + 4 + p.ordinal() * STEP;
            if (mx >= left && mx < left + WIDE && my >= y - HEIGHT && my < y) {
                return p;
            }
        }
        return null;
    }

    public static void tooltip(GuiGraphicsExtractor g, int x, int y, int mx, int my) {
        Page p = at(x, y, mx, my);
        if (p != null) {
            g.setTooltipForNextFrame(name(p), mx, my);
        }
    }

    public static Component name(Page p) {
        return Component.translatable("gui.stellar_industries.page." + p.name().toLowerCase(java.util.Locale.ROOT));
    }

    /** @return whether the click was for one of them */
    public static boolean click(int x, int y, double mx, double my, Page open) {
        Page p = at(x, y, mx, my);
        if (p == null) {
            return false;
        }
        if (p != open) {
            go(p);
        }
        return true;
    }

    public static void go(Page p) {
        Minecraft game = Minecraft.getInstance();
        if (game.player == null) {
            return;
        }
        game.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1, 0.25f));
        game.gui.setScreen(switch (p) {
            case BAG -> new InventoryScreen(game.player);
            case LOG -> new JournalScreen();
            case MAP -> new StarMapScreen();
        });
    }
}
