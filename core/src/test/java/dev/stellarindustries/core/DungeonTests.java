package dev.stellarindustries.core;

import dev.stellarindustries.core.world.BasePlan;
import dev.stellarindustries.core.world.DungeonPlan;
import dev.stellarindustries.core.world.DungeonPlan.Stuff;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import static dev.stellarindustries.core.CoreTests.check;

/** The halls under the old base: everybody can get to the end, nobody can skip the card, and what should hold air does. */
final class DungeonTests {
    private static final int X = DungeonPlan.MIN_X - 1, Y = DungeonPlan.LOW - 1, Z = -1, W = DungeonPlan.MAX_X - X + 2, H = 3 - Y, D = DungeonPlan.MAX_Z - Z + 2;

    private DungeonTests() {
    }

    private static boolean open(Stuff s) {
        return switch (s) {
            case AIR, LADDER, CROP, WATER, BEAM, PIPE -> true;
            default -> false;
        };
    }

    /** Everything one gets to from a place through open blocks. Doors stand open when {@code doors}, and those of steel when named. */
    private static boolean[] reach(Stuff[] all, int x, int y, int z, boolean gate, boolean seal) {
        boolean[] seen = new boolean[all.length];
        ArrayDeque<Integer> look = new ArrayDeque<>();
        look.add(at(x, y, z));
        seen[at(x, y, z)] = true;
        int[] steps = {1, -1, W, -W, W * H, -W * H};
        while (!look.isEmpty()) {
            int p = look.poll();
            for (int d : steps) {
                int q = p + d;
                if (q >= 0 && q < all.length && !seen[q] && (open(all[q]) || gate && all[q] == Stuff.GATE || seal && all[q] == Stuff.SEAL)) {
                    seen[q] = true;
                    look.add(q);
                }
            }
        }
        return seen;
    }

    private static int at(int x, int y, int z) {
        return x - X + W * (y - Y + H * (z - Z));
    }

    static void run() {
        Set<String> shapes = new HashSet<>();
        for (long seed = 0; seed < 500; seed++) {
            DungeonPlan plan = new DungeonPlan(seed * 7919 + 3);
            int n = plan.rooms().size();
            check(n >= 15 && n <= 17, n + " rooms");
            shapes.add(plan.rooms().toString());
            if (seed % 5 == 0) {
                one(plan, seed);
            }
        }
        check(shapes.size() > 490, "only " + shapes.size() + " different halls of 500");
    }

    private static void one(DungeonPlan plan, long seed) {
        Stuff[] all = new Stuff[W * H * D];
        for (int z = 0; z < D; z++) {
            for (int y = 0; y < H; y++) {
                for (int x = 0; x < W; x++) {
                    all[x + W * (y + H * z)] = plan.at(x + X, y + Y, z + Z);
                }
            }
        }
        int floor = DungeonPlan.FLOOR + 1;
        int[] top = {DungeonPlan.SHAFT_X, 0, DungeonPlan.SHAFT_Z}, king = {DungeonPlan.KING_X, floor, DungeonPlan.KING_Z}, vault = {DungeonPlan.KING_X, floor, DungeonPlan.VAULT_Z};
        boolean[] first = reach(all, top[0], top[1], top[2], false, false), second = reach(all, top[0], top[1], top[2], true, false), third = reach(all, top[0], top[1], top[2], true, true);
        for (DungeonPlan.Room r : plan.rooms()) {
            boolean there = false; // one of its corners by the desk, the card itself stands in the middle
            for (int k = -1; k <= 1; k += 2) {
                there |= first[at(r.x() + k, floor + (r.kind() == DungeonPlan.Kind.CHASM ? -2 : 0), r.z() + k)];
            }
            check(there, "nobody gets into " + r + ", seed " + seed);
        }
        check(!first[at(king[0], king[1], king[2])], "the cave is open without the card, seed " + seed);
        check(second[at(king[0], king[1], king[2])], "the card does not lead to the cave, seed " + seed);
        check(!second[at(vault[0], vault[1], vault[2])], "the vault is open before the end, seed " + seed);
        check(third[at(vault[0], vault[1], vault[2])], "the vault stays shut, seed " + seed);
        check(third[at(DungeonPlan.KING_X, 0, DungeonPlan.VAULT_Z)], "no way out of the vault, seed " + seed);
        boolean card = false;
        Set<String> taken = new HashSet<>();
        for (BasePlan.Thing t : plan.things()) {
            check(taken.add(t.x() + " " + t.y() + " " + t.z()), "two things in one place: " + t);
            Stuff in = plan.at(t.x(), t.y(), t.z()), under = plan.at(t.x(), t.y() - 1, t.z());
            check(in == Stuff.AIR, t + " stands in " + in + ", seed " + seed);
            check(under != Stuff.AIR && under != Stuff.KEEP && under != Stuff.WATER, t + " stands on " + under + ", seed " + seed);
            card |= t.what().equals("card");
        }
        check(card, "no card, seed " + seed);
        for (DungeonPlan.Room r : plan.rooms()) { // a room with air is closed but for its doors
            if (!r.kind().air) {
                continue;
            }
            int size = 0;
            for (int x = -7; x <= 7; x++) {
                for (int z = -7; z <= 7; z++) {
                    for (int y = DungeonPlan.FLOOR; y <= DungeonPlan.FLOOR + DungeonPlan.HIGH; y++) {
                        Stuff s = plan.at(r.x() + x, y, r.z() + z);
                        boolean edge = Math.max(Math.abs(x), Math.abs(z)) == 6 || y == DungeonPlan.FLOOR || y == DungeonPlan.FLOOR + DungeonPlan.HIGH, in = Math.max(Math.abs(x), Math.abs(z)) <= 6;
                        size += in && s == Stuff.AIR ? 1 : 0;
                        if (edge && in && s == Stuff.AIR) { // only where a controller stands beside it
                            boolean door = false;
                            for (int d = -4; d <= 4; d++) {
                                door |= plan.at(r.x() + x + d, DungeonPlan.FLOOR + 2, r.z() + z) == Stuff.CONTROLLER || plan.at(r.x() + x, DungeonPlan.FLOOR + 2, r.z() + z + d) == Stuff.CONTROLLER;
                            }
                            check(door, r + " leaks at " + x + " " + y + " " + z + ", seed " + seed);
                        }
                        check(!(edge && in) || s != Stuff.KEEP, r + " has no wall at " + x + " " + y + " " + z);
                    }
                }
            }
            check(size < 1000, r + " is too large");
        }
        int crust = 0;
        for (int x = -20; x <= 20; x++) {
            for (int z = -20; z <= 20; z++) {
                boolean thin = plan.at(king[0] + x, DungeonPlan.FLOOR, king[2] + z) == Stuff.CRUST;
                crust += thin ? 1 : 0;
                check(!thin || plan.at(king[0] + x, DungeonPlan.FLOOR - 3, king[2] + z) == Stuff.AIR, "a thin crust has a hole under it");
            }
        }
        check(crust > 200 && crust < 400, "five thin places, " + crust);
    }
}
