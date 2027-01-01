package dev.stellarindustries.client.anim;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.core.anim.Clip;
import dev.stellarindustries.core.anim.Track;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads movements from {@code assets/<namespace>/clips/<name>.json}. A key is a list: its time in ticks, its numbers, and if wanted
 * the name of the curve that leads to it, which is "smooth" otherwise.
 */
public final class ClipFile {
    private static final Map<Identifier, Clip> LOADED = new HashMap<>();

    private ClipFile() {
    }

    public static Clip get(String ownName) {
        return get(StellarIndustries.id(ownName));
    }

    public static Clip get(Identifier id) {
        Clip clip = LOADED.get(id);
        if (clip == null) {
            clip = load(id);
            LOADED.put(id, clip);
        }
        return clip;
    }

    /** The clip, or {@link Clip#NONE} without a word when there is no such file. */
    public static Clip ifThere(String ownName) {
        Identifier id = StellarIndustries.id(ownName);
        return LOADED.containsKey(id) || Minecraft.getInstance().getResourceManager().getResource(id.withPath(p -> "clips/" + p + ".json")).isPresent() ? get(id) : Clip.NONE;
    }

    public static void forgetAll() {
        LOADED.clear();
    }

    private static Clip load(Identifier id) {
        try (Reader in = Minecraft.getInstance().getResourceManager().openAsReader(id.withPath(p -> "clips/" + p + ".json"))) {
            return read(JsonParser.parseReader(in).getAsJsonObject());
        } catch (Exception e) {
            StellarIndustries.LOGGER.error("Could not read the clip {}", id, e);
            return Clip.NONE;
        }
    }

    static Clip read(JsonObject file) {
        Map<String, Track> turn = new HashMap<>(), shift = new HashMap<>(), size = new HashMap<>(), values = new HashMap<>();
        if (file.has("bones")) {
            for (Map.Entry<String, JsonElement> bone : file.getAsJsonObject("bones").entrySet()) {
                JsonObject b = bone.getValue().getAsJsonObject();
                put(turn, bone.getKey(), b.get("turn"), 3);
                put(shift, bone.getKey(), b.get("shift"), 3);
                put(size, bone.getKey(), b.get("size"), 3);
            }
        }
        if (file.has("values")) {
            file.getAsJsonObject("values").entrySet().forEach(e -> put(values, e.getKey(), e.getValue(), 1));
        }
        List<Clip.Cue> cues = new ArrayList<>();
        if (file.has("cues")) {
            for (JsonElement e : file.getAsJsonArray("cues")) {
                JsonArray c = e.getAsJsonArray();
                cues.add(new Clip.Cue(c.get(0).getAsDouble(), c.get(1).getAsString(), c.get(2).getAsString()));
            }
        }
        cues.sort(java.util.Comparator.comparingDouble(Clip.Cue::at));
        return new Clip(file.get("length").getAsDouble(), file.has("loop") && file.get("loop").getAsBoolean(), Map.copyOf(turn), Map.copyOf(shift), Map.copyOf(size), Map.copyOf(values), List.copyOf(cues));
    }

    private static void put(Map<String, Track> to, String name, JsonElement keys, int numbers) {
        if (keys == null) {
            return;
        }
        JsonArray all = keys.getAsJsonArray();
        double[] times = new double[all.size()];
        float[][] values = new float[times.length][numbers];
        Track.Curve[] curves = new Track.Curve[times.length];
        for (int i = 0; i < times.length; i++) {
            JsonArray k = all.get(i).getAsJsonArray();
            times[i] = k.get(0).getAsDouble();
            for (int j = 0; j < numbers; j++) {
                values[i][j] = k.get(j + 1).getAsFloat();
            }
            curves[i] = k.size() > numbers + 1 ? Track.Curve.byName(k.get(numbers + 1).getAsString()) : Track.Curve.SMOOTH;
        }
        to.put(name, new Track(times, values, curves));
    }
}
