package dev.stellarindustries.core.machine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Follows the air from one place through every opening, a few places at a time, until it has seen the whole room or found the way out.
 * It works in steps so that even a hall costs no tick more than a cupboard.
 */
public final class RoomScan {
    /** The world, as far as air cares. */
    public interface Air {
        /** @return true when air gets from here to the neighbour in this direction */
        boolean flows(int x, int y, int z, int dx, int dy, int dz);

        /** @return true when this place is plainly outside, so that looking on is of no use */
        boolean outside(int x, int y, int z);
    }

    public enum Result {
        LOOKING, SEALED, LEAKS, TOO_LARGE
    }

    private static final int[][] WAYS = {{0, 1, 0}, {0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}};

    private final int x0, y0, z0, most;
    private final List<Long> cells = new ArrayList<>();
    private final Map<Long, Integer> seen = new HashMap<>();
    private final List<Integer> from = new ArrayList<>();
    private int next;
    private int exit = -1;
    private Result result = Result.LOOKING;

    public RoomScan(int x, int y, int z, int most) {
        x0 = x;
        y0 = y;
        z0 = z;
        this.most = most;
        add(x, y, z, -1);
    }

    private int add(int x, int y, int z, int parent) {
        long key = key(x - x0, y - y0, z - z0);
        if (seen.putIfAbsent(key, cells.size()) == null) {
            cells.add(key);
            from.add(parent);
        }
        return cells.size() - 1;
    }

    private static long key(int x, int y, int z) {
        return (long) (x + 0x80000) << 40 | (long) (y + 0x80000) << 20 | z + 0x80000;
    }

    /** Looks at up to {@code budget} more places. */
    public Result step(Air air, int budget) {
        for (int k = 0; k < budget && result == Result.LOOKING; k++) {
            if (next >= cells.size()) {
                result = Result.SEALED;
                break;
            }
            int i = next++;
            int[] p = at(i);
            if (air.outside(p[0], p[1], p[2])) {
                exit = i;
                result = Result.LEAKS;
                break;
            }
            for (int[] w : WAYS) {
                if (air.flows(p[0], p[1], p[2], w[0], w[1], w[2])) {
                    add(p[0] + w[0], p[1] + w[1], p[2] + w[2], i);
                }
            }
            if (cells.size() > most) {
                exit = i;
                result = Result.TOO_LARGE;
            }
        }
        return result;
    }

    public Result result() {
        return result;
    }

    public int size() {
        return cells.size();
    }

    /** Place number {@code i} in the order in which the air reached it. */
    public int[] at(int i) {
        long key = cells.get(i);
        return new int[]{(int) (key >> 40) - 0x80000 + x0, (int) (key >> 20 & 0xFFFFF) - 0x80000 + y0, (int) (key & 0xFFFFF) - 0x80000 + z0};
    }

    /** The shortest way of the air from the machine to where it was lost. Empty unless there is one. */
    public List<int[]> wayOut() {
        List<int[]> way = new ArrayList<>();
        for (int i = exit; i >= 0; i = from.get(i)) {
            way.add(at(i));
        }
        Collections.reverse(way);
        return way;
    }

    /**
     * The hole: the narrowest place on the way out, measured across the way the air goes. Of several the last one, because doors inside
     * come before the hole in the outer wall. A corner has walls around it too, but the air has the whole room to pass it.
     */
    public int[] hole(Air air) {
        List<int[]> way = wayOut();
        int best = Integer.MAX_VALUE;
        int[] hole = way.isEmpty() ? new int[]{x0, y0, z0} : way.getLast();
        for (int k = 1; k < way.size(); k++) {
            int[] p = way.get(k), b = way.get(k - 1);
            int wide = 1;
            for (int axis = 0; axis < 3; axis++) {
                if (p[axis] == b[axis]) {
                    wide *= span(air, p, axis);
                }
            }
            if (wide <= best) {
                best = wide;
                hole = p;
            }
        }
        return hole;
    }

    /** How many places lie open beside this one along x, y or z, itself counted. */
    private static int span(Air air, int[] p, int axis) {
        int n = 1;
        for (int side = -1; side <= 1; side += 2) {
            int[] q = p.clone();
            int dx = axis == 0 ? side : 0, dy = axis == 1 ? side : 0, dz = axis == 2 ? side : 0;
            for (int i = 0; i < 6 && air.flows(q[0], q[1], q[2], dx, dy, dz); i++) {
                q[axis] += side;
                n++;
            }
        }
        return n;
    }
}
