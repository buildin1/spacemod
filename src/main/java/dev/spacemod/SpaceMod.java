package dev.spacemod;

import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Common entrypoint. Client-only classes live in the client source set. */
public final class SpaceMod implements ModInitializer {
    /** The only place the id is written in code; the name of the mod is not final. */
    public static final String ID = "spacemod";
    public static final Logger LOGGER = LoggerFactory.getLogger(ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    @Override
    public void onInitialize() {
        LOGGER.info("Space mod is loading.");
    }
}
