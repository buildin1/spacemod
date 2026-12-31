package dev.stellarindustries.core.world;

import java.util.ArrayList;
import java.util.List;

/**
 * The first part of a space station, as it unfolds from its kit: a cabin with a window in its floor, a door with an airlock, a deck
 * for the ship in front of it, and a wing with solar panels. Counted from the plate in the middle of the launch pad.
 */
public final class StationPlan {
    public static final int DECK = 4, HALF = 5, NEAR = -5, FAR = -15, TOP = 4;

    public enum Stuff {
        AIR, WALL, TRIM, FLOOR, GLASS, FRAME, CONTROLLER, PAD, LAMP, WIRE, PANEL, BATTERY, SEALER, TANK, CHEST, BENCH, BED_FOOT, BED_HEAD, PUMP
    }

    public record Piece(int x, int y, int z, Stuff what) {
    }

    private StationPlan() {
    }

    /** What stands there, or null where the station has nothing. */
    public static Stuff at(int x, int y, int z) {
        int ax = Math.abs(x);
        if (z >= NEAR + 1) { // the deck, and a walk to the door
            if (y == -1) {
                boolean deck = ax <= DECK && z <= DECK && z >= -DECK;
                return !deck ? null : ax == DECK || z == DECK ? Stuff.TRIM : Stuff.WALL;
            }
            if (y == 0 && ax <= 1 && Math.abs(z) <= 1) {
                return Stuff.PAD;
            }
            if (y == 0 && x == 4 && z == 0) {
                return Stuff.PUMP;
            }
            return null;
        }
        if (z < FAR - 1 || y < -1 || y > TOP) {
            return null;
        }
        if (ax > HALF) { // the wing
            if (y == 1 && z == -10 && ax <= 13) {
                return Stuff.WIRE;
            }
            return y == 1 && (z == -9 || z == -11) && ax >= 7 && ax <= 13 ? Stuff.PANEL : null;
        }
        if (z < FAR) {
            return null;
        }
        boolean side = ax == HALF, front = z == NEAR, back = z == FAR;
        if (front && ax <= 2 && y <= 3) {
            boolean open = ax <= 1 && y >= 0 && y <= 2;
            return open ? Stuff.AIR : x == 2 && y == 1 ? Stuff.CONTROLLER : Stuff.FRAME;
        }
        if (side && y == 1 && z == -10) {
            return Stuff.BATTERY; // in the wall, so that power gets in and air does not get out
        }
        if (y == -1) {
            return ax <= 1 && z <= -8 && z >= -12 ? Stuff.GLASS : side || front || back ? Stuff.TRIM : Stuff.FLOOR;
        }
        if (y == TOP) {
            return Stuff.WALL;
        }
        if (back) {
            return ax <= 3 && y >= 0 && y <= 2 ? Stuff.GLASS : Stuff.WALL;
        }
        if (side) {
            return y == 1 && (z == -8 || z == -7 || z == -13 || z == -12) ? Stuff.GLASS : Stuff.WALL;
        }
        if (front) {
            return Stuff.WALL;
        }
        if (y == TOP - 1 && ax == 3 && (z == -7 || z == -13)) {
            return Stuff.LAMP;
        }
        if (y == 0) {
            if (ax == 4 && z == -10) {
                return Stuff.WIRE;
            }
            if (x == 4 && z == -11) {
                return Stuff.SEALER;
            }
            if (x == 4 && z == -12) {
                return Stuff.TANK;
            }
            if (x == -4 && z == -14) {
                return Stuff.CHEST;
            }
            if (x == -4 && z == -12) {
                return Stuff.BENCH;
            }
            if (x == 4 && z == -6) {
                return Stuff.BED_FOOT;
            }
            if (x == 4 && z == -7) {
                return Stuff.BED_HEAD;
            }
        }
        if (y == 1 && ax == 4 && z == -10) {
            return Stuff.WIRE;
        }
        return Stuff.AIR;
    }

    /** In the order in which it unfolds: from the pad outwards. */
    public static List<Piece> pieces() {
        List<Piece> all = new ArrayList<>();
        for (int x = -14; x <= 14; x++) {
            for (int y = -1; y <= TOP; y++) {
                for (int z = FAR - 1; z <= DECK; z++) {
                    Stuff s = at(x, y, z);
                    if (s != null) {
                        all.add(new Piece(x, y, z, s));
                    }
                }
            }
        }
        all.sort(java.util.Comparator.comparingDouble(p -> Math.hypot(p.x, p.z) + p.y * 0.1));
        return all;
    }
}
