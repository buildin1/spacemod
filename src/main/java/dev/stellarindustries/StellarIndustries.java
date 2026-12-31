package dev.stellarindustries;

import dev.stellarindustries.flight.Flights;
import dev.stellarindustries.network.FlightPayloads;
import dev.stellarindustries.registry.SIBlocks;
import dev.stellarindustries.registry.SIEntities;
import dev.stellarindustries.registry.SIItems;
import dev.stellarindustries.world.MoonGenerator;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Common entrypoint. Client-only classes live in the client source set. */
public final class StellarIndustries implements ModInitializer {
    /** The only place the id is written in code. */
    public static final String ID = "stellar_industries";
    public static final Logger LOGGER = LoggerFactory.getLogger("Stellar Industries");

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    @Override
    public void onInitialize() {
        SIBlocks.init();
        SIEntities.init();
        SIItems.init();
        MoonGenerator.register();
        FlightPayloads.register();
        Flights.init();
        LOGGER.info("Stellar Industries is ready.");
    }
}
