package dev.stellarindustries.core.math;

/** A small immutable vector of doubles, because space needs more digits than a float has. */
public record Vec(double x, double y, double z) {
    public static final Vec UP = new Vec(0, 1, 0);
    public static final Vec DOWN = new Vec(0, -1, 0);

    public Vec add(Vec o) {
        return new Vec(x + o.x, y + o.y, z + o.z);
    }

    public Vec scale(double s) {
        return new Vec(x * s, y * s, z * s);
    }

    public double dot(Vec o) {
        return x * o.x + y * o.y + z * o.z;
    }

    public Vec cross(Vec o) {
        return new Vec(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x);
    }

    public double length() {
        return Math.sqrt(dot(this));
    }

    public Vec normalize() {
        double l = length();
        return l < 1e-12 ? UP : scale(1 / l);
    }

    /** Turned by the angle (radians) around a unit axis. */
    public Vec rotate(Vec axis, double angle) {
        double c = Math.cos(angle), s = Math.sin(angle);
        return scale(c).add(axis.cross(this).scale(s)).add(axis.scale(axis.dot(this) * (1 - c)));
    }

    /** Along the shortest arc from a to b; both must have length 1. */
    public static Vec slerp(Vec a, Vec b, double t) {
        double d = Math.clamp(a.dot(b), -1, 1);
        if (d > 0.99999) {
            return a.scale(1 - t).add(b.scale(t)).normalize();
        }
        Vec axis = a.cross(b);
        if (axis.length() < 1e-5) { // opposite: any axis at a right angle will do, so take the same one every time
            axis = a.cross(Math.abs(a.x) < 0.9 ? new Vec(1, 0, 0) : new Vec(0, 0, 1));
        }
        return a.rotate(axis.normalize(), Math.acos(d) * t);
    }
}
