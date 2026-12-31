package dev.stellarindustries.client.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.flight.RocketEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
    /** The heart of the seamless flight: the game goes on drawing the flight instead of a loading screen. */
    @WrapWithCondition(method = "startWaitingForNewLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;setScreenAndShow(Lnet/minecraft/client/gui/screens/Screen;)V"))
    private boolean stellar_industries$noLoadingScreen(Minecraft game, Screen screen) {
        return ClientFlight.flying() == null;
    }

    @WrapWithCondition(method = "handleSetEntityPassengersPacket", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;setOverlayMessage(Lnet/minecraft/network/chat/Component;Z)V"))
    private boolean stellar_industries$noMountHint(Hud hud, Component message, boolean animate) {
        return !(Minecraft.getInstance().player.getVehicle() instanceof RocketEntity);
    }
}
