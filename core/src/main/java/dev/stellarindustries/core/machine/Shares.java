package dev.stellarindustries.core.machine;

/** Divides what there is among those who ask, so that nobody at the far end of a line goes without. */
public final class Shares {
    private Shares() {
    }

    /**
     * Everybody gets the same, except that nobody gets more than they asked for. What such a one leaves goes to the others.
     *
     * @return what each gets; never more than {@code supply} in all
     */
    public static long[] split(long supply, long[] wants) {
        long[] gets = new long[wants.length];
        long left = Math.max(0, supply);
        int hungry = 0;
        for (long w : wants) {
            hungry += w > 0 ? 1 : 0;
        }
        while (left > 0 && hungry > 0) {
            long each = left / hungry;
            if (each == 0) { // less than one for each: the first in the row get it
                for (int i = 0; i < wants.length && left > 0; i++) {
                    if (gets[i] < wants[i]) {
                        gets[i]++;
                        left--;
                    }
                }
                break;
            }
            int still = 0;
            for (int i = 0; i < wants.length; i++) {
                long missing = wants[i] - gets[i];
                if (missing > 0) {
                    long give = Math.min(each, missing);
                    gets[i] += give;
                    left -= give;
                    still += give < missing ? 1 : 0;
                }
            }
            hungry = still;
        }
        return gets;
    }
}
