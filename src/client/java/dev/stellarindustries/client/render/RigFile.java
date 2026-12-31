package dev.stellarindustries.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.core.anim.Rig;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Reads pixel models with bones from {@code assets/<namespace>/rigs/<name>.json}. A resource pack may replace them. */
public final class RigFile {
    private static final Map<Identifier, Rig> LOADED = new HashMap<>();
    private static final Rig NONE = new Rig("minecraft:textures/misc/white.png", List.of());

    private RigFile() {
    }

    public static Rig get(Identifier id) {
        return LOADED.computeIfAbsent(id, RigFile::load);
    }

    public static void forgetAll() {
        LOADED.clear();
    }

    private static Rig load(Identifier id) {
        ResourceManager files = Minecraft.getInstance().getResourceManager();
        try (Reader in = files.openAsReader(id.withPath(p -> "rigs/" + p + ".json"))) {
            return read(JsonParser.parseReader(in).getAsJsonObject());
        } catch (Exception e) {
            StellarIndustries.LOGGER.error("Could not read the model {}", id, e);
            return NONE;
        }
    }

    static Rig read(JsonObject file) {
        float[] size = numbers(file.get("texture_size"));
        List<Rig.Bone> bones = new ArrayList<>();
        Map<String, Integer> index = new HashMap<>();
        for (JsonElement e : file.getAsJsonArray("bones")) {
            JsonObject b = e.getAsJsonObject();
            List<float[]> quads = new ArrayList<>();
            for (JsonElement s : b.getAsJsonArray("shapes")) {
                shape(quads, s.getAsJsonObject(), size[0], size[1]);
            }
            String name = b.get("name").getAsString();
            int parent = b.has("parent") ? index.get(b.get("parent").getAsString()) : -1;
            index.put(name, bones.size());
            bones.add(new Rig.Bone(name, parent, numbers(b.get("pivot")), b.has("turn") ? numbers(b.get("turn")) : new float[3], quads.toArray(new float[0][])));
        }
        return new Rig(file.get("texture").getAsString(), bones);
    }

    private static void shape(List<float[]> out, JsonObject s, float w, float h) {
        if (s.has("ring")) {
            float[] y = numbers(s.get("y")), r = numbers(s.get("radius"));
            Rig.ring(out, s.get("ring").getAsInt(), y[0], y[1], r[0], r[1], numbers(s.get("uv")), s.has("top") ? numbers(s.get("top")) : null, s.has("bottom") ? numbers(s.get("bottom")) : null, w, h);
        } else {
            Rig.cube(out, numbers(s.get("from")), numbers(s.get("to")), numbers(s.get("uv")), s.has("turn") ? numbers(s.get("turn")) : new float[3], w, h);
        }
    }

    private static float[] numbers(JsonElement e) {
        JsonArray a = e.getAsJsonArray();
        float[] n = new float[a.size()];
        for (int i = 0; i < n.length; i++) {
            n[i] = a.get(i).getAsFloat();
        }
        return n;
    }
}
