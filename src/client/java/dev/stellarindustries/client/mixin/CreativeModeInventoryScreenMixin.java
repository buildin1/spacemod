package dev.stellarindustries.client.mixin;

import dev.stellarindustries.client.ui.Kit;
import dev.stellarindustries.life.Gear;
import dev.stellarindustries.life.GearSlots;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In creative mode the suit and its bottles stand to the right of oneself. */
@Mixin(CreativeModeInventoryScreen.class)
abstract class CreativeModeInventoryScreenMixin extends AbstractContainerScreen<CreativeModeInventoryScreen.ItemPickerMenu> {
    @Shadow
    private static CreativeModeTab selectedTab;

    private CreativeModeInventoryScreenMixin(CreativeModeInventoryScreen.ItemPickerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @ModifyArg(method = "showTab", index = 2, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen$SlotWrapper;<init>(Lnet/minecraft/world/inventory/Slot;III)V"))
    private int stellar$x(Slot target, int index, int x, int y) {
        return target instanceof GearSlots ? GearSlots.at(index - GearSlots.FIRST, true)[0] : x;
    }

    @ModifyArg(method = "showTab", index = 3, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen$SlotWrapper;<init>(Lnet/minecraft/world/inventory/Slot;III)V"))
    private int stellar$y(Slot target, int index, int x, int y) {
        return target instanceof GearSlots ? GearSlots.at(index - GearSlots.FIRST, true)[1] : y;
    }

    @Inject(method = "extractBackground", at = @At("RETURN"))
    private void stellar$frames(GuiGraphicsExtractor g, CallbackInfo info) {
        if (selectedTab.getType() == CreativeModeTab.Type.INVENTORY) {
            for (int i = 0; i < Gear.SLOTS; i++) {
                Kit.slot(g, leftPos + GearSlots.at(i, true)[0], topPos + GearSlots.at(i, true)[1]);
            }
        }
    }
}
