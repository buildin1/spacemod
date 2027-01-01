package dev.stellarindustries.mixin;

import dev.stellarindustries.life.GearSlots;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** In creative mode the game tells the server which slot holds what, and only believes it about its own slots. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerImplMixin {
    @ModifyConstant(method = "handleSetCreativeModeSlot", constant = @Constant(intValue = 45))
    private int stellar$moreSlots(int last) {
        return Math.max(last, GearSlots.LAST);
    }
}
