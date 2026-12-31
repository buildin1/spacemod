package dev.stellarindustries.machine;

import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The one machine without a window: put metal in with one hand, turn the crank with the other. */
final class HandPress {
    /** How far one pull at the crank gets it. */
    static final int PULL = 12;

    private HandPress() {
    }

    /** Lays what the player holds into the press. */
    static boolean give(MachineEntity m, Player player, ItemStack held) {
        int slot = m.slot(MachineType.Role.INPUT);
        if (slot < 0 || !m.canPlaceItem(slot, held)) {
            return false;
        }
        ItemStack in = m.getItem(slot);
        if (!in.isEmpty() && !ItemStack.isSameItemSameComponents(in, held)) {
            return false;
        }
        int n = Math.min(held.getCount(), held.getMaxStackSize() - in.getCount());
        if (n <= 0) {
            return false;
        }
        if (!player.level().isClientSide()) {
            m.setItem(slot, held.copyWithCount(in.getCount() + n));
            held.shrink(player.hasInfiniteMaterials() ? 0 : n);
            m.show();
        }
        return true;
    }

    static void crank(MachineEntity m, Player player) {
        int in = m.slot(MachineType.Role.INPUT), out = m.slot(MachineType.Role.OUTPUT);
        if (player.isSecondaryUseActive() || m.getItem(in).isEmpty()) { // everything back into the hands
            for (int slot : new int[]{out, in}) {
                if (!m.getItem(slot).isEmpty()) {
                    player.getInventory().placeItemBackInInventory(m.removeItemNoUpdate(slot), Prediction.SERVER_ONLY);
                }
            }
            m.progress = 0;
            m.setChanged();
            m.show();
            return;
        }
        if (m.a < PULL) {
            m.a += PULL;
            m.show();
            player.causeFoodExhaustion(0.05f);
        }
    }
}
