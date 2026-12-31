package dev.stellarindustries.core.flight;

import dev.stellarindustries.core.math.Ease;

/** How a rocket is put together: four pieces, each lowered by a crane and set down. All lengths in pixels, 16 to a block. */
public final class Assembly {
    /** The tip of the hook when it is all the way up. */
    public static final double HOOK = 165;
    /** Upper end of each piece when it is in place: engine with legs, hull, fins with hatch, nose. */
    private static final double[] TOP = {35, 112, 56, 150};
    public static final int PIECES = TOP.length;
    /** The part of its time after which a piece stands. */
    public static final double SET_DOWN = 0.55;

    private Assembly() {
    }

    /** @return how far piece {@code i} hangs above its place, or -1 when it is not there yet */
    public static double above(double built, int i) {
        double t = built * PIECES - i;
        return t >= SET_DOWN ? 0 : t <= 0 ? -1 : (HOOK - TOP[i]) * (1 - Ease.smoother(t / SET_DOWN));
    }

    /** How far the hook is let down. */
    public static double hook(double built) {
        if (built <= 0 || built >= 1) {
            return 0;
        }
        int i = (int) (built * PIECES);
        double t = built * PIECES - i;
        return t <= 0 ? 0 : t < SET_DOWN ? HOOK - TOP[i] - above(built, i) : (HOOK - TOP[i]) * (1 - Ease.smoother(Ease.ramp(SET_DOWN + 0.08, 0.98, t)));
    }
}
