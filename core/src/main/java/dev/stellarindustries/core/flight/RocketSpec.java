package dev.stellarindustries.core.flight;

/**
 * What a rocket can do. The one rule every tier follows, ours and those of addons.
 *
 * @param tier     1 or more
 * @param reach    what the engine reaches with an empty hold
 * @param tanks    extra tanks, 0 to 0.3
 * @param payload  the greatest mass it can lift
 */
public record RocketSpec(int tier, double reach, double tanks, double payload) {
    /** The basic rocket: tier 1, no extra tanks. */
    public static final RocketSpec TIER_1 = new RocketSpec(1, 100, 0, 27);

    public RocketSpec {
        if (tier < 1 || reach < 100.0 * tier || reach > 115.0 * tier || tanks < 0 || tanks > 0.3) {
            throw new IllegalArgumentException("Tier " + tier + " must reach between " + 100 * tier + " and " + 115 * tier + " with at most 0.3 extra tanks");
        }
    }

    public double range(double cargo) {
        return reach * (1 + tanks) * (1 - 0.4 * Math.min(cargo / payload, 1));
    }

    /** What a trip of this cost would mean with this much fuel (0..1) in the tank. */
    public Verdict check(int neededTier, double cost, double cargo, double fuel) {
        if (tier < neededTier) {
            return Verdict.TIER_TOO_LOW;
        }
        if (cargo > payload) {
            return Verdict.TOO_HEAVY;
        }
        if (range(cargo) < cost) {
            return Verdict.TOO_FAR;
        }
        double left = range(cargo) * fuel;
        return left < cost ? Verdict.NOT_ENOUGH_FUEL : left < 2 * cost ? Verdict.ONE_WAY : Verdict.THERE_AND_BACK;
    }

    /** The part of a full tank that a trip burns. */
    public double burn(double cost, double cargo) {
        return cost / range(cargo);
    }

    public enum Verdict {
        THERE_AND_BACK, ONE_WAY, NOT_ENOUGH_FUEL, TOO_FAR, TOO_HEAVY, TIER_TOO_LOW;

        public boolean canGo() {
            return this == THERE_AND_BACK || this == ONE_WAY;
        }
    }
}
