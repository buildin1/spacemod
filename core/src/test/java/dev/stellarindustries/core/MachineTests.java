package dev.stellarindustries.core;

import dev.stellarindustries.core.flight.Assembly;
import dev.stellarindustries.core.machine.RoomScan;
import dev.stellarindustries.core.machine.Shares;

import java.util.Random;

import static dev.stellarindustries.core.CoreTests.check;

/** Sharing out, and finding the hole in the wall. */
final class MachineTests {
    private MachineTests() {
    }

    static void run() {
        shares();
        rooms();
        assembly();
    }

    private static void assembly() {
        double hook = 0;
        for (int k = 0; k <= 4000; k++) {
            double b = k / 4000.0, now = Assembly.hook(b);
            check(now >= 0 && now < Assembly.HOOK && Math.abs(now - hook) < 1.2, "the hook never jumps, at " + b);
            hook = now;
            for (int i = 0; i < Assembly.PIECES; i++) {
                double up = Assembly.above(b, i);
                check(up == -1 ? b * Assembly.PIECES <= i : b * Assembly.PIECES >= i, "a piece is there from its turn on");
                check(b < 1 || up == 0, "in the end all are in place");
            }
        }
    }

    private static void shares() {
        Random r = new Random(4);
        for (int n = 0; n < 2000; n++) {
            long[] wants = new long[r.nextInt(9)];
            long all = 0;
            for (int i = 0; i < wants.length; i++) {
                wants[i] = r.nextInt(4) == 0 ? 0 : r.nextInt(100);
                all += wants[i];
            }
            long supply = r.nextInt(500), sum = 0, least = Long.MAX_VALUE;
            long[] gets = Shares.split(supply, wants);
            for (int i = 0; i < wants.length; i++) {
                check(gets[i] >= 0 && gets[i] <= wants[i], "nobody gets more than asked for");
                sum += gets[i];
                if (gets[i] < wants[i]) {
                    least = Math.min(least, gets[i]);
                }
            }
            check(sum == Math.min(all, supply), "everything is shared out");
            for (long g : gets) {
                check(g <= least + 1 || least == Long.MAX_VALUE, "nobody gets more while another goes short");
            }
        }
    }

    /** A box of 5 by 4 by 5 places inside walls, with a door in a wall within and, if wanted, a hole in the roof. */
    private static RoomScan.Air box(int holeX, int holeZ) {
        return new RoomScan.Air() {
            private boolean solid(int x, int y, int z) {
                boolean wall = x == 0 || x == 6 || z == 0 || z == 6 || y == 0 || y == 5 || x == 3 && !(z == 2 && y == 1);
                return x >= 0 && x <= 6 && y >= 0 && y <= 5 && z >= 0 && z <= 6 && wall && !(x == holeX && z == holeZ && y == 5);
            }

            @Override
            public boolean flows(int x, int y, int z, int dx, int dy, int dz) {
                return !solid(x + dx, y + dy, z + dz);
            }

            @Override
            public boolean outside(int x, int y, int z) {
                return y > 5;
            }
        };
    }

    private static void rooms() {
        RoomScan whole = new RoomScan(1, 1, 1, 500);
        int steps = 0;
        while (whole.step(box(-9, -9), 7) == RoomScan.Result.LOOKING) {
            steps++;
        }
        check(whole.result() == RoomScan.Result.SEALED && whole.size() == 4 * 5 * 4 + 1, "a closed room is found whole, places " + whole.size());
        check(steps > 5, "in steps");
        RoomScan holed = new RoomScan(1, 1, 1, 500);
        RoomScan.Air air = box(5, 4);
        holed.step(air, 100000);
        int[] hole = holed.hole(air);
        check(holed.result() == RoomScan.Result.LEAKS, "a hole is noticed");
        check(hole[0] == 5 && hole[1] == 5 && hole[2] == 4, "and found: " + hole[0] + " " + hole[1] + " " + hole[2]);
        check(holed.wayOut().getFirst()[0] == 1 && holed.wayOut().size() < 20, "the way of the air starts at the machine");
        // the machine in a corner of one room, a wide door to the next, and that one without a roof
        RoomScan.Air two = new RoomScan.Air() {
            private boolean solid(int x, int y, int z) {
                boolean door = x == 10 && z >= 4 && z <= 5 && y >= 1 && y <= 3;
                return y < 1 || z < 1 || z > 9 || x < 1 || x > 20 || x == 10 && !door || y > 4 && x < 10;
            }

            @Override
            public boolean flows(int x, int y, int z, int dx, int dy, int dz) {
                return !solid(x + dx, y + dy, z + dz);
            }

            @Override
            public boolean outside(int x, int y, int z) {
                return y > 5;
            }
        };
        RoomScan corner = new RoomScan(1, 1, 1, 3000);
        corner.step(two, 100000);
        int[] door = corner.hole(two);
        check(door[0] == 10, "the door is the hole and not the corner with the machine: " + door[0] + " " + door[1] + " " + door[2]);
        RoomScan small = new RoomScan(1, 1, 1, 30);
        small.step(box(-9, -9), 100000);
        check(small.result() == RoomScan.Result.TOO_LARGE, "a room larger than the machine can fill");
    }
}
