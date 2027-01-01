package dev.stellarindustries.client.map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.stellarindustries.StellarIndustries;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A body on the star map, from star_map.json, which tools/gen/star_map.py makes together with the shader's own table.
 *
 * @param number its row in the table of the shader, -1 for a place that is no body
 * @param radius on the large map, @param big when one looks at it alone
 * @param ring   0 none, 1 a broad one, 2 a thin one
 */
record BodyLook(String id, @Nullable String parent, int tier, int cost, String gravity, int number, double radius, double big, double spin, boolean star, int ring, boolean tip, double swell, List<String> moons) {
    /** One star and what goes around it: {distance, angle at the start, speed}. */
    record Group(String id, String star, double ring, Map<String, double[]> orbits, List<double[]> belts) {
    }

    private static Map<String, BodyLook> bodies = Map.of();
    private static Map<String, Group> groups = Map.of();

    static Map<String, BodyLook> all() {
        load();
        return bodies;
    }

    static BodyLook get(String id) {
        return all().get(id);
    }

    static Map<String, Group> groups() {
        load();
        return groups;
    }

    /** The star it belongs to. */
    static Group group(String id) {
        BodyLook b = get(id);
        String top = b.parent == null ? id : b.parent;
        for (Group g : groups().values()) {
            if (g.star.equals(top) || g.orbits.containsKey(top)) {
                return g;
            }
        }
        throw new IllegalStateException(id + " goes around nothing");
    }

    private static void load() {
        if (!bodies.isEmpty()) {
            return;
        }
        Map<String, BodyLook> all = new LinkedHashMap<>();
        Map<String, Group> stars = new LinkedHashMap<>();
        try (Reader in = Minecraft.getInstance().getResourceManager().openAsReader(StellarIndustries.id("star_map.json"))) {
            JsonObject o = JsonParser.parseReader(in).getAsJsonObject();
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("bodies").entrySet()) {
                JsonObject b = e.getValue().getAsJsonObject();
                boolean drawn = b.has("number");
                all.put(e.getKey(), new BodyLook(e.getKey(), b.has("parent") ? b.get("parent").getAsString() : null, b.get("tier").getAsInt(), b.get("cost").getAsInt(), b.get("gravity").getAsString(),
                        drawn ? b.get("number").getAsInt() : -1, drawn ? b.get("radius").getAsDouble() : 2, drawn ? b.get("big").getAsDouble() : 14, drawn ? b.get("spin").getAsDouble() : 0,
                        drawn && b.get("star").getAsBoolean(), drawn ? b.get("ring").getAsInt() : 0, drawn && b.get("tip").getAsBoolean(), drawn ? b.get("swell").getAsDouble() : 1, new ArrayList<>()));
            }
            for (BodyLook b : all.values()) {
                if (b.parent != null) {
                    all.get(b.parent).moons.add(b.id);
                }
            }
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("systems").entrySet()) {
                JsonObject s = e.getValue().getAsJsonObject();
                Map<String, double[]> orbits = new LinkedHashMap<>();
                s.getAsJsonObject("orbits").entrySet().forEach(q -> orbits.put(q.getKey(), numbers(q.getValue().getAsJsonArray())));
                List<double[]> belts = new ArrayList<>();
                s.getAsJsonArray("belts").forEach(q -> belts.add(numbers(q.getAsJsonArray())));
                stars.put(e.getKey(), new Group(e.getKey(), s.get("star").getAsString(), s.get("ring").getAsDouble(), orbits, belts));
            }
        } catch (Exception e) {
            throw new IllegalStateException("The star map cannot be read", e);
        }
        groups = stars;
        bodies = all;
    }

    private static double[] numbers(JsonArray a) {
        double[] d = new double[a.size()];
        for (int i = 0; i < d.length; i++) {
            d[i] = a.get(i).getAsDouble();
        }
        return d;
    }
}
