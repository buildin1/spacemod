package dev.stellarindustries.client.anim;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.stellarindustries.StellarIndustries;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** Remembers on this computer which scenes a person has watched, so that they take less time from then on. Can be switched off. */
public final class Seen {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("stellar_industries-seen.json");
    private static JsonObject data;

    private Seen() {
    }

    private static JsonObject data() {
        if (data == null) {
            data = new JsonObject();
            try {
                if (Files.exists(FILE)) {
                    data = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
                }
            } catch (Exception e) {
                StellarIndustries.LOGGER.warn("Starting afresh, could not read {}", FILE, e);
            }
            if (!data.has("shorten")) {
                data.addProperty("shorten", true);
            }
        }
        return data;
    }

    public static boolean shortens() {
        return data().get("shorten").getAsBoolean();
    }

    public static void shorten(boolean on) {
        data().addProperty("shorten", on);
        save();
    }

    /** Whether the camera leaves the cabin by itself when a flight begins. */
    public static boolean film() {
        return !data().has("film") || data().get("film").getAsBoolean();
    }

    public static void film(boolean on) {
        if (on != film()) {
            data().addProperty("film", on);
            save();
        }
    }

    public static boolean never(String scene) {
        return !data().has(scene);
    }

    /** Counts one more time and says how fast to play the scene now. */
    public static double speed(String scene) {
        int times = data().has(scene) ? data().get(scene).getAsInt() : 0;
        data().addProperty(scene, times + 1);
        save();
        return times > 0 && shortens() ? 2 : 1;
    }

    private static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, data().toString());
        } catch (Exception e) {
            StellarIndustries.LOGGER.warn("Could not write {}", FILE, e);
        }
    }
}
