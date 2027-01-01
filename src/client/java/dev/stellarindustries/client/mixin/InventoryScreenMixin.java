package dev.stellarindustries.client.mixin;

import dev.stellarindustries.client.life.LifeHud;
import dev.stellarindustries.client.ui.Kit;
import dev.stellarindustries.client.ui.Tabs;
import dev.stellarindustries.life.Gear;
import dev.stellarindustries.life.GearSlots;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.CraftingRecipeBookComponent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The usual inventory with the suit in it, how long its air lasts, and the tabs to the log and the star map. */
@Mixin(InventoryScreen.class)
abstract class InventoryScreenMixin extends AbstractRecipeBookScreen<InventoryMenu> {
    @Unique
    private double stellar$time;

    private InventoryScreenMixin(InventoryMenu menu, Inventory inventory, Component title) {
        super(menu, new CraftingRecipeBookComponent(menu), inventory, title);
    }

    @Inject(method = "extractBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
    private void stellar$tabsBehind(GuiGraphicsExtractor g, CallbackInfo info) {
        Tabs.behind(g, leftPos, topPos, Tabs.Page.BAG);
    }

    @Inject(method = "extractBackground", at = @At("RETURN"))
    private void stellar$suit(GuiGraphicsExtractor g, CallbackInfo info) {
        stellar$time += Math.min(4, g.deltaTracker().getRealtimeDeltaTicks());
        Tabs.front(g, leftPos, topPos, Tabs.Page.BAG);
        for (int i = 0; i < Gear.SLOTS; i++) {
            Kit.slot(g, leftPos + GearSlots.at(i, false)[0], topPos + GearSlots.at(i, false)[1]);
        }
        Gear gear = Gear.of(minecraft.player);
        if (gear.closed() && gear.whole() > 0) { // over the bottles, how long they last
            Kit.right(g, font, Component.literal(LifeHud.clock(gear.oxygen())), leftPos + 168, topPos + 51, gear.oxygen() < 60 ? Kit.WRONG : Kit.WATER, 1, false);
        }
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void stellar$names(GuiGraphicsExtractor g, CallbackInfo info) {
        Tabs.tooltip(g, leftPos, topPos, g.mouseX(), g.mouseY());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        return menu.getCarried().isEmpty() && Tabs.click(leftPos, topPos, event.x(), event.y(), Tabs.Page.BAG) || super.mouseClicked(event, twice);
    }
}
