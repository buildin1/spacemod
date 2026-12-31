package dev.stellarindustries.core.anim;

import dev.stellarindustries.core.math.Ease;

import java.util.function.Consumer;

/**
 * Plays one movement after another on a rig, and lets each grow out of the last. The change starts from the pose the rig is really
 * in, even in the middle of another change, so nothing ever jumps.
 */
public final class Mixer {
    private final RigPose pose;
    private final RigPose from;
    private Playhead now;
    private double fade;
    private double faded;
    private double fadedBefore;

    public Mixer(Rig rig) {
        pose = new RigPose(rig);
        from = new RigPose(rig);
    }

    public boolean plays(Clip clip) {
        return now != null && now.clip() == clip;
    }

    public Playhead now() {
        return now;
    }

    /** Starts a clip unless it is the one that is playing. */
    public Playhead play(Clip clip, double fadeTicks) {
        if (!plays(clip)) {
            from.copy(pose(1));
            fade = fadeTicks;
            faded = fadedBefore = now == null ? fadeTicks : 0;
            now = new Playhead(clip);
        }
        return now;
    }

    public void tick(Consumer<Clip.Cue> cues) {
        fadedBefore = faded;
        faded = Math.min(fade, faded + 1);
        if (now != null) {
            now.advance(1, cues);
        }
    }

    /** The pose of this frame. It is the same object every time. */
    public RigPose pose(float partial) {
        pose.reset();
        if (now != null) {
            now.clip().apply(pose, now.time(partial), 1);
            double t = fadedBefore + (faded - fadedBefore) * partial;
            if (t < fade) {
                pose.blend(from, (float) (1 - Ease.smooth(t / fade)));
            }
        }
        return pose;
    }
}
