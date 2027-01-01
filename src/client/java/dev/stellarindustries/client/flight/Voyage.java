package dev.stellarindustries.client.flight;

import dev.stellarindustries.client.fall.Falling;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Being on the way between two worlds, in a ship or without one. The sky, the haze and the clouds only need to know this much. */
public interface Voyage {
    ClientFlight.Now now(float partial);

    /** Blocks above the ground, or a very large number when no ground can be drawn. */
    double height(float partial);

    /** Whether the base belongs to the world that is being drawn. */
    boolean placed();

    /** The ground at the landing place. */
    Vec3 base();

    /** Off the ground. */
    static @Nullable Voyage under() {
        ClientFlight flight = ClientFlight.flying();
        return flight != null ? flight : Falling.own();
    }

    /** The same, and also somebody who still sits in a ship on its pad. */
    static @Nullable Voyage any() {
        ClientFlight flight = ClientFlight.get();
        return flight != null && flight.path() != null ? flight : Falling.own();
    }

    /** Nothing but the picture should be on the screen. */
    static boolean covers() {
        return ClientFlight.underway() || Falling.own() != null;
    }
}
