package dev.stellarindustries.core.anim;

import java.util.Arrays;

/** Where every bone of a rig is at one moment: a turn in degrees, a shift in pixels and a size. Reused from frame to frame. */
public final class RigPose {
    private static final int N = 9;
    private final Rig rig;
    private final float[] v;

    public RigPose(Rig rig) {
        this.rig = rig;
        this.v = new float[rig.bones().size() * N];
        reset();
    }

    public Rig rig() {
        return rig;
    }

    public RigPose reset() {
        Arrays.fill(v, 0);
        for (int i = 6; i < v.length; i += N) {
            v[i] = v[i + 1] = v[i + 2] = 1;
        }
        return this;
    }

    /** Adds to the turn of a bone. A bone this rig does not have is skipped. */
    public RigPose turn(String bone, float x, float y, float z) {
        return add(bone, 0, x, y, z);
    }

    public RigPose shift(String bone, float x, float y, float z) {
        return add(bone, 3, x, y, z);
    }

    public RigPose size(String bone, float x, float y, float z) {
        int i = rig.bone(bone) * N; // negative when there is none
        if (i >= 0) {
            v[i + 6] *= x;
            v[i + 7] *= y;
            v[i + 8] *= z;
        }
        return this;
    }

    private RigPose add(String bone, int at, float x, float y, float z) {
        int i = rig.bone(bone) * N;
        if (i >= 0) {
            v[i + at] += x;
            v[i + at + 1] += y;
            v[i + at + 2] += z;
        }
        return this;
    }

    /** One of the nine numbers of a bone: turn 0..2, shift 3..5, size 6..8. */
    public float get(int bone, int what) {
        return v[bone * N + what];
    }

    public RigPose copy(RigPose other) {
        System.arraycopy(other.v, 0, v, 0, v.length);
        return this;
    }

    /** Moves this pose towards another one; 0 changes nothing, 1 takes it over. */
    public RigPose blend(RigPose to, float amount) {
        for (int i = 0; i < v.length; i++) {
            v[i] += (to.v[i] - v[i]) * amount;
        }
        return this;
    }
}
