package dev.stellarindustries.core;

import dev.stellarindustries.core.life.Vitals;
import dev.stellarindustries.core.life.Vitals.Around;
import dev.stellarindustries.core.life.Vitals.Threat;

import static dev.stellarindustries.core.CoreTests.check;

final class LifeTests {
    private LifeTests() {
    }

    /** The number shown must be true: count down with it until it hurts. */
    private static int until(Around a, boolean bottles) {
        Vitals v = Vitals.FULL;
        int oxygen = a.oxygen();
        for (int t = 0; t < 20_000; t++) {
            Around now = new Around(a.air(), a.suit(), oxygen, a.celsius(), a.limit(), a.most());
            check(Math.abs(v.left(now) - (v.left(a) - (bottles ? a.oxygen() - oxygen : 0))) < 2 || v.threat(now) != Threat.SUFFOCATION, "the clock runs evenly");
            v = v.after(now, 1);
            oxygen = Math.max(0, oxygen - 1);
            if (v.breath() <= 0 || v.warmth() <= 0) {
                return t + 1;
            }
        }
        return -1;
    }

    static void run() {
        Around bare = new Around(false, false, 0, 90, 5, 200), suit = new Around(false, true, 1200, 90, -50, 200), night = new Around(false, true, 1200, -170, -50, 200), home = new Around(true, false, 0, -100, 5, 200);
        check(Vitals.FULL.left(bare) == Vitals.BARE && until(bare, false) == Vitals.BARE, "seconds with nothing on");
        check(Vitals.FULL.left(suit) == 1230 && Math.abs(until(suit, true) - 1230) <= 1, "two small bottles last twenty minutes, " + until(suit, true));
        check(Vitals.FULL.threat(suit) == Threat.SUFFOCATION && Vitals.FULL.threat(night) == Threat.COLD, "at night the cold comes first");
        int cold = until(night, false);
        check(Math.abs(cold - 480) <= 1 && Vitals.FULL.left(night) == 480, "eight minutes in the night, " + cold);
        check(Vitals.FULL.left(home) == Vitals.LONG && Vitals.FULL.threat(home) == Threat.NONE, "nothing to fear at home");
        Around moon = new Around(false, true, 9000, -170, -185, 200), cave = new Around(false, true, 9000, 90, -185, 40);
        check(Vitals.FULL.threat(moon) == Threat.SUFFOCATION, "a suit for the night is warm enough");
        check(Vitals.FULL.threat(cave) == Threat.HEAT && Math.abs(until(cave, false) - 300) <= 1, "five minutes in the Sun in a suit for caves, " + until(cave, false));
        Vitals tired = new Vitals(0, 0.1).after(home, 5);
        check(tired.breath() == 1 && tired.warmth() > 0.18, "one recovers at home");
    }
}
