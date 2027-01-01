package dev.stellarindustries.mixin;

import dev.stellarindustries.life.Gear;
import dev.stellarindustries.life.GearSlots;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The suit is worn like armour, so it stands beside the armour. */
@Mixin(InventoryMenu.class)
abstract class InventoryMenuMixin extends AbstractContainerMenu {
    private InventoryMenuMixin(MenuType<?> type, int id) {
        super(type, id);
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void stellar$slots(Inventory inventory, boolean active, Player owner, CallbackInfo info) {
        for (int i = 0; i < Gear.SLOTS; i++) {
            addSlot(new GearSlots(owner, i));
        }
    }

    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void stellar$wear(Player player, int index, CallbackInfoReturnable<ItemStack> info) {
        Slot from = slots.get(index);
        if (index < 9 || index >= 45 || !from.hasItem()) {
            return;
        }
        for (Slot to : slots) {
            if (to instanceof GearSlots && !to.hasItem() && to.mayPlace(from.getItem())) {
                to.setByPlayer(from.remove(1));
                from.setChanged();
                info.setReturnValue(ItemStack.EMPTY);
                return;
            }
        }
    }
}
