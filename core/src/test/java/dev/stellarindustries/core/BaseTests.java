package dev.stellarindustries.core;

import dev.stellarindustries.core.anim.Leg;
import dev.stellarindustries.core.world.BasePlan;
import dev.stellarindustries.core.world.StationPlan;
import dev.stellarindustries.core.world.BasePlan.Stuff;
import dev.stellarindustries.core.machine.RoomScan;

import java.util.HashSet;
import java.util.Set;

import static dev.stellarindustries.core.CoreTests.check;

/** The abandoned base: which rooms hold their air, and that nothing stands in a wall. */
final class BaseTests {
    private BaseTests() {
    }

    private static boolean open(Stuff s) {
        return switch (s) {
            case AIR, CROP, LAMP, DIM_LAMP, WATER, SOIL, BARS, KEEP -> true;
            default -> false;
        };
    }

    /** As the game's own scan sees it, with every door closed that works. */
    private static RoomScan.Result scan(BasePlan plan, int x, int y, int z) {
        RoomScan.Air air = new RoomScan.Air() {
            @Override
            public boolean flows(int ax, int ay, int az, int dx, int dy, int dz) {
                int bx = ax + dx, by = ay + dy, bz = az + dz;
                return open(plan.at(bx, by, bz)) && !door(plan, bx, by, bz);
            }

            @Override
            public boolean outside(int ax, int ay, int az) {
                return ay > 6 || ax < 0 || az < 34 || ax > 40 || az > 64;
            }
        };
        RoomScan s = new RoomScan(x, y, z, 4000);
        RoomScan.Result r;
        do {
            r = s.step(air, 500);
        } while (r == RoomScan.Result.LOOKING);
        if (r != RoomScan.Result.SEALED && System.getenv("SHOW") != null) {
            s.wayOut().forEach(p -> System.out.print(p[0] + "," + p[1] + "," + p[2] + " "));
            System.out.println(r + " " + s.size());
        }
        return r;
    }

    /** Whether a controller stands in the ring around this hole. */
    private static boolean door(BasePlan plan, int x, int y, int z) {
        if (plan.at(x, y, z) != Stuff.AIR) {
            return false;
        }
        for (int[] d : new int[][]{{1, 0}, {0, 1}}) {
            int a = 0, b = 0;
            while (a < 6 && plan.at(x + d[0] * a, 2, z + d[1] * a) == Stuff.AIR) {
                a++;
            }
            while (b < 6 && plan.at(x - d[0] * b, 2, z - d[1] * b) == Stuff.AIR) {
                b++;
            }
            boolean frames = y >= 1 && y <= 3 && a < 6 && b < 6 && plan.at(x + d[0] * a, 2, z + d[1] * a) == Stuff.CONTROLLER && plan.at(x - d[0] * b, 2, z - d[1] * b) == Stuff.FRAME;
            if (frames) {
                return true;
            }
        }
        return false;
    }

    static void run() {
        legs();
        station();
        for (long seed = 0; seed < 40; seed++) {
            BasePlan plan = new BasePlan(seed * 7919 + 3);
            check(scan(plan, 6, 2, 56) == RoomScan.Result.SEALED, "the quarters hold their air");
            check(scan(plan, 7, 2, 42) == RoomScan.Result.SEALED, "the greenhouse holds its air");
            check(scan(plan, 20, 2, 44) == RoomScan.Result.SEALED, "the command room holds its air");
            check(scan(plan, 33, 2, 44) == RoomScan.Result.SEALED, "the laboratory holds its air");
            check(scan(plan, 33, 2, 55) == RoomScan.Result.LEAKS, "the workshop has a hole in its roof");
            check(scan(plan, 20, 2, 57) == RoomScan.Result.LEAKS, "the hall is open");
            Set<String> taken = new HashSet<>();
            for (BasePlan.Thing t : plan.things()) {
                check(taken.add(t.x() + " " + t.y() + " " + t.z()), "two things in one place: " + t);
                check(plan.at(t.x(), t.y(), t.z()) == Stuff.AIR && !door(plan, t.x(), t.y(), t.z()), t + " stands in " + plan.at(t.x(), t.y(), t.z()));
                Stuff under = plan.at(t.x(), 0, t.z());
                check(under == Stuff.FLOOR || t.what().equals("king") && (under == Stuff.DUST || under == Stuff.BASALT), t + " stands on " + plan.at(t.x(), 0, t.z()));
            }
            int crust = 0;
            for (int x = 0; x < BasePlan.WIDTH; x++) {
                for (int z = 0; z < 34; z++) {
                    crust += plan.at(x, 0, z) == Stuff.CRUST ? 1 : 0;
                    check(plan.at(x, 0, z) != Stuff.CRUST || plan.at(x, -3, z) == Stuff.AIR, "a thin crust has a hole under it");
                }
            }
            check(crust > 200 && crust < 400, "five thin places, " + crust);
        }
    }

    /** For people: the ground floor as letters. */
    public static void main(String[] args) {
        BasePlan plan = new BasePlan(5);
        for (int y : new int[]{0, 1, 2, 5}) {
            for (int z = 0; z < BasePlan.DEPTH; z++) {
                StringBuilder b = new StringBuilder();
                for (int x = 0; x < BasePlan.WIDTH; x++) {
                    Stuff s = plan.at(x, y, z);
                    b.append(s == Stuff.AIR ? '.' : s == Stuff.KEEP ? ' ' : s.name().charAt(0));
                }
                System.out.println(b);
            }
            System.out.println("---- " + y);
        }
    }

    /** A leg puts its foot where it is asked to. */
    static void legs() {
        for (int side = -1; side <= 1; side += 2) {
            for (double x = 20; x < 110; x += 9) {
                for (double y = -90; y < 30; y += 13) {
                    for (double z = -60; z <= 60; z += 15) {
                        double far = Math.hypot(Math.hypot(x, z) - 4, y);
                        if (far > 130 || far < 52) {
                            continue;
                        }
                        double[] f = Leg.foot(side, Leg.reach(side, x * side, y, z, 4, 44, 92), 4, 44, 92);
                        check(Math.abs(f[0] - x * side) < 0.01 && Math.abs(f[1] - y) < 0.01 && Math.abs(f[2] - z) < 0.01, "foot at " + f[0] + " " + f[1] + " " + f[2] + " and not " + x * side + " " + y + " " + z);
                    }
                }
            }
        }
    }

    /** The station that unfolds holds its air, and nothing in it hangs in the middle of nowhere. */
    static void station() {
        RoomScan.Air air = new RoomScan.Air() {
            private boolean solid(int x, int y, int z) {
                StationPlan.Stuff s = StationPlan.at(x, y, z);
                boolean door = z == StationPlan.NEAR && Math.abs(x) <= 1 && y >= 0 && y <= 2;
                return door || s != null && s != StationPlan.Stuff.AIR && s != StationPlan.Stuff.LAMP && s != StationPlan.Stuff.WIRE && s != StationPlan.Stuff.BED_FOOT && s != StationPlan.Stuff.BED_HEAD && s != StationPlan.Stuff.CHEST;
            }

            @Override
            public boolean flows(int ax, int ay, int az, int dx, int dy, int dz) {
                return !solid(ax + dx, ay + dy, az + dz);
            }

            @Override
            public boolean outside(int ax, int ay, int az) {
                return ay > 6 || ay < -3 || Math.abs(ax) > 15 || az > 6 || az < -18;
            }
        };
        RoomScan s = new RoomScan(0, 1, -10, 4000);
        RoomScan.Result r;
        do {
            r = s.step(air, 500);
        } while (r == RoomScan.Result.LOOKING);
        check(r == RoomScan.Result.SEALED, "the new station leaks");
        check(s.size() > 250 && s.size() < 500, "its room has " + s.size() + " blocks");
        check(StationPlan.pieces().size() > 400 && StationPlan.pieces().getFirst().what() == StationPlan.Stuff.PAD || StationPlan.pieces().getFirst().y() == -1, "it unfolds from the pad");
    }
}
