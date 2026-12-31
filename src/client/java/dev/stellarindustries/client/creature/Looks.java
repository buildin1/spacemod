package dev.stellarindustries.client.creature;

import dev.stellarindustries.client.anim.ClipFile;
import dev.stellarindustries.client.anim.Cues;
import dev.stellarindustries.client.render.RigFile;
import dev.stellarindustries.core.anim.Clip;
import dev.stellarindustries.core.anim.Mixer;
import dev.stellarindustries.core.anim.RigPose;
import dev.stellarindustries.core.anim.Spring;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;

/** What one creature is doing with its body: a clip that plays, and a few loose parts that follow. Lives as long as the creature is in sight. */
public final class Looks {
    public final Mixer mixer;
    /** For ears, tails and hoses. */
    public final Spring sway = new Spring(1.6, 0.25), bob = new Spring(2.1, 0.3);
    /** Anything else a creature wants to remember, from tick to tick. */
    public final double[] keep = new double[8], kept = new double[8];
    /** And whatever does not fit into numbers. */
    public Object own;
    private final RigPose pose;
    private int last = Integer.MIN_VALUE;

    Looks(Identifier rig) {
        mixer = new Mixer(RigFile.get(rig));
        pose = new RigPose(RigFile.get(rig));
    }

    /** Runs {@code each} for every tick since the last time, but not for long pauses. */
    void ticks(LivingEntity e, Runnable each) {
        if (last == Integer.MIN_VALUE || e.tickCount - last > 20) {
            last = e.tickCount - 1;
        }
        for (; last < e.tickCount; last++) {
            System.arraycopy(keep, 0, kept, 0, keep.length);
            each.run();
            mixer.tick(cue -> Cues.play(cue, e));
        }
    }

    /** Between the last two ticks. */
    public double kept(int i, float partial) {
        return kept[i] + (keep[i] - kept[i]) * partial;
    }

    public void play(String clip, double fade) {
        Clip c = ClipFile.get("creature/" + clip);
        mixer.play(c, fade);
    }

    public boolean plays(String clip) {
        return mixer.plays(ClipFile.get("creature/" + clip));
    }

    public boolean done() {
        return mixer.now() == null || mixer.now().done();
    }

    /** The pose of the clip, to be added to. */
    RigPose pose(float partial) {
        return pose.copy(mixer.pose(partial));
    }
}
