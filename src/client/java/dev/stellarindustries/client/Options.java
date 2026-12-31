package dev.stellarindustries.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.stellarindustries.StellarIndustries;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** What each person sets for themselves, in config/stellar_industries.json. */
public final class Options {
    /** 0 shows the next step, 1 only what is done, 2 nothing at all. */
    public int journal = 0;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Options now;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve(StellarIndustries.ID + ".json");
    }

    public static Options get() {
        if (now == null) {
            try {
                now = Files.exists(file()) ? GSON.fromJson(Files.readString(file()), Options.class) : null;
            } catch (IOException | RuntimeException e) {
                StellarIndustries.LOGGER.warn("Could not read {}", file(), e);
            }
            now = now == null ? new Options() : now;
        }
        return now;
    }

    public void save() {
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(this));
        } catch (IOException e) {
            StellarIndustries.LOGGER.warn("Could not write {}", file(), e);
        }
    }
}
