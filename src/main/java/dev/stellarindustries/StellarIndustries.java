package dev.stellarindustries;

import dev.stellarindustries.flight.Flights;
import dev.stellarindustries.air.Airlock;
import dev.stellarindustries.boss.Boss;
import dev.stellarindustries.life.Life;
import dev.stellarindustries.network.FlightPayloads;
import dev.stellarindustries.journal.Journal;
import dev.stellarindustries.relic.RelicMenu;
import dev.stellarindustries.registry.SIBlocks;
import dev.stellarindustries.registry.SIComponents;
import dev.stellarindustries.registry.SIEntities;
import dev.stellarindustries.registry.SIFluids;
import dev.stellarindustries.registry.SIItems;
import dev.stellarindustries.registry.SIMachines;
import dev.stellarindustries.registry.SISounds;
import dev.stellarindustries.world.EarthGround;
import dev.stellarindustries.world.MoonBase;
import dev.stellarindustries.world.GroundChart;
import dev.stellarindustries.world.MoonGenerator;
import dev.stellarindustries.world.Prints;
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
        SIComponents.init();
        SIBlocks.init();
        SIFluids.init();
        SIMachines.init();
        SIEntities.init();
        SIItems.init();
        SISounds.init();
        MoonGenerator.register();
        MoonBase.init();
        EarthGround.init();
        Prints.init();
        FlightPayloads.register();
        Flights.init();
        dev.stellarindustries.flight.ShipMark.init();
        GroundChart.init();
        Boss.init();
        Life.init();
        dev.stellarindustries.fall.Falls.init();
        Airlock.init();
        RelicMenu.init();
        Journal.init();
        LOGGER.info("Stellar Industries is ready.");
    }
}
