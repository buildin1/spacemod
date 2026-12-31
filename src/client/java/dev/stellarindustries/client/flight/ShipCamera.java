package dev.stellarindustries.client.flight;

import dev.stellarindustries.client.render.ShipModel;
import dev.stellarindustries.flight.RocketEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class ShipCamera {
    public static final float DISTANCE = 14;

    /** @param blocked there is ground near the ship that could hide it */
    public record View(Vec3 at, float yaw, float pitch, boolean blocked) {
    }

    private ShipCamera() {
    }

    public static @Nullable View view(Entity eyes, float partial, boolean outside) {
        ClientFlight flight = ClientFlight.get();
        Minecraft game = Minecraft.getInstance();
        if (flight == null || flight.path() == null || eyes != game.player || !(flight.phase().flying() || eyes.getVehicle() instanceof RocketEntity)) {
            return null;
        }
        float strength = flight.shake(partial) * game.options.screenEffectScale().get().floatValue() * (outside ? 0.35f : 0.8f);
        double time = flight.age() + partial;
        float yaw = strength * (float) (Math.sin(time * 2.9) * 0.6 + Math.sin(time * 5.3 + 1) * 0.4);
        float pitch = strength * (float) (Math.sin(time * 3.7 + 2) * 0.6 + Math.sin(time * 6.1) * 0.4);
        Vec3 at = flight.position(partial).add(0, (outside ? 4.6 : ShipModel.EYE) - 0.15 * flight.squat(partial) + strength * 0.02 * Math.sin(time * 4.3), 0);
        return new View(at, yaw, pitch, flight.height(partial) < 60);
    }
}
