package dev.stellarindustries.core.life;

/**
 * What somebody has left, and the one number that matters: how long they can stay. Both reserves go from 1 to 0, and at 0 it hurts.
 *
 * @param breath the air in the lungs and in the helmet
 * @param warmth how far the cold is from getting through, or the heat
 */
public record Vitals(double breath, double warmth) {
    public static final Vitals FULL = new Vitals(1, 1);
    /** Seconds without any oxygen: with a closed helmet, and with nothing at all. */
    public static final int HELMET = 30, BARE = 12;
    /** Longer than anybody has to plan, "for ever". */
    public static final int LONG = 100_000;
    private static final double DEGREE_SECONDS = 57_600, HOT_SECONDS = 15_000;

    public enum Threat {
        NONE, SUFFOCATION, COLD, HEAT
    }

    /**
     * @param air     there is something to breathe outside of the suit
     * @param suit    in a closed suit
     * @param oxygen  seconds of oxygen in the bottles
     * @param celsius how warm it is here
     * @param limit   down to this the clothes keep one warm without end
     * @param most    and up to this they keep one cool
     */
    public record Around(boolean air, boolean suit, int oxygen, double celsius, double limit, double most) {
        /** Share of the breath that goes in a second. */
        private double gasping() {
            return air || suit && oxygen > 0 ? 0 : 1.0 / (suit ? HELMET : BARE);
        }

        private double cooling() {
            return air ? 0 : celsius > most ? (celsius - most) / HOT_SECONDS : Math.max(0, limit - celsius) / DEGREE_SECONDS;
        }

        private boolean hot() {
            return celsius > most;
        }
    }

    public Vitals after(Around a, double seconds) {
        double gasping = a.gasping(), cooling = a.cooling();
        return new Vitals(Math.clamp(breath + seconds * (gasping > 0 ? -gasping : 0.2), 0, 1),
                Math.clamp(warmth + seconds * (cooling > 0 ? -cooling : 1 / 60.0), 0, 1));
    }

    private double airLeft(Around a) {
        return a.air ? LONG : a.suit ? a.oxygen + breath * HELMET : breath * BARE;
    }

    private double warmthLeft(Around a) {
        return a.cooling() > 0 ? warmth / a.cooling() : LONG;
    }

    /** Seconds until it begins to hurt, if nothing changes. */
    public int left(Around a) {
        return (int) Math.min(LONG, Math.min(airLeft(a), warmthLeft(a)));
    }

    /** What will end the stay first. */
    public Threat threat(Around a) {
        double air = airLeft(a), warm = warmthLeft(a);
        return Math.min(air, warm) >= LONG ? Threat.NONE : air <= warm ? Threat.SUFFOCATION : a.hot() ? Threat.HEAT : Threat.COLD;
    }
}
