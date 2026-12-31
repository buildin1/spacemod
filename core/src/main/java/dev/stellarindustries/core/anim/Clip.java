package dev.stellarindustries.core.anim;

import java.util.List;
import java.util.Map;

/**
 * One movement, on one timeline: bones, the camera, parts of the screen, sounds and particles. Read from
 * {@code assets/<namespace>/clips/<name>.json}, so that an addon or a resource pack can change it.
 *
 * @param length in ticks
 * @param turn   by the name of the bone, in degrees; likewise {@code shift} in pixels and {@code size}
 * @param values anything that is a number, such as the opacity of a panel or the field of view
 * @param cues   things that happen at one moment, in the order of time
 */
public record Clip(double length, boolean loop, Map<String, Track> turn, Map<String, Track> shift, Map<String, Track> size, Map<String, Track> values, List<Cue> cues) {
    public record Cue(double at, String kind, String what) {
    }

    public static final Clip NONE = new Clip(1, false, Map.of(), Map.of(), Map.of(), Map.of(), List.of());

    public Clip {
        if (!(length > 0)) {
            throw new IllegalArgumentException("A clip needs a length");
        }
        for (int i = 1; i < cues.size(); i++) {
            if (cues.get(i).at() < cues.get(i - 1).at()) {
                throw new IllegalArgumentException("Cues must be in the order of time");
            }
        }
    }

    /** The place on the timeline for a time that may lie outside of it. */
    public double wrap(double time) {
        return loop ? ((time % length) + length) % length : Math.clamp(time, 0, length);
    }

    /** Adds this movement to a pose. An amount below 1 makes it smaller. */
    public void apply(RigPose pose, double time, float amount) {
        double t = wrap(time);
        turn.forEach((bone, k) -> pose.turn(bone, k.at(t, 0) * amount, k.at(t, 1) * amount, k.at(t, 2) * amount));
        shift.forEach((bone, k) -> pose.shift(bone, k.at(t, 0) * amount, k.at(t, 1) * amount, k.at(t, 2) * amount));
        size.forEach((bone, k) -> pose.size(bone, 1 + (k.at(t, 0) - 1) * amount, 1 + (k.at(t, 1) - 1) * amount, 1 + (k.at(t, 2) - 1) * amount));
    }

    /** One of the free numbers, or {@code otherwise} when the clip does not speak of it. */
    public float value(String name, double time, float otherwise) {
        Track k = values.get(name);
        return k == null ? otherwise : k.at(wrap(time), 0);
    }
}
