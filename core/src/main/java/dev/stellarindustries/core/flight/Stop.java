package dev.stellarindustries.core.flight;

import java.util.List;

/**
 * Where a flight can begin and end: on the ground of a body, or at a station in its orbit.
 *
 * @param effort what it takes to get from here into a transfer orbit or back, in the numbers of {@link RocketSpec}
 */
public record Stop(Body body, boolean station, double effort) {
    public static final Stop EARTH = new Stop(Body.EARTH, false, 25), MOON = new Stop(Body.MOON, false, 5);
    public static final Stop EARTH_STATION = new Stop(Body.EARTH, true, 0), MOON_STATION = new Stop(Body.MOON, true, 0);
    /** What the way between the two bodies costs. */
    private static final double TRANSFER = 15;
    /** Docking and small corrections cost something too. */
    private static final double LEAST = 8;
    /** In the order in which they are offered. */
    public static final List<Stop> ALL = List.of(EARTH, MOON, EARTH_STATION, MOON_STATION);
    /** Stations cannot be flown to before their own way there is as good as the one between the bodies. */
    public static final List<Stop> OFFERED = List.of(EARTH, MOON);

    /** Whether there is a way from one to the other. */
    public static boolean leads(Stop from, Stop to) {
        return from.body != to.body;
    }

    public String id() {
        return station ? body.id() + "_station" : body.id();
    }

    public static Stop byId(String id) {
        return ALL.stream().filter(s -> s.id().equals(id)).findFirst().orElse(EARTH);
    }

    public int number() {
        return ALL.indexOf(this);
    }

    public static Stop byNumber(int n) {
        return ALL.get(Math.floorMod(n, ALL.size()));
    }

    /** The cost of a flight from here. */
    public double costTo(Stop to) {
        return Math.max(LEAST, effort + to.effort + (body == to.body ? 0 : TRANSFER));
    }
}
