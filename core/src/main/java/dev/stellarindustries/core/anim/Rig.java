package dev.stellarindustries.core.anim;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A pixel model with bones. One format for rockets, creatures, machines and parts of the screen; read from
 * {@code assets/<namespace>/rigs/<name>.json}. Lengths are in pixels, 16 to a block, and y points up.
 */
public final class Rig {
    /**
     * @param parent index of the parent, or -1; a parent always comes before its children
     * @param pivot  the point the bone turns around
     * @param turn   how the bone stands before any animation, in degrees
     * @param quads  its surface, 4 corners of 5 numbers each: x y z u v, with u and v in 0..1; then the normal, 3 numbers
     */
    public record Bone(String name, int parent, float[] pivot, float[] turn, float[][] quads) {
    }

    /** Numbers in one entry of {@link Bone#quads}. */
    public static final int QUAD = 23;

    private final List<Bone> bones;
    private final Map<String, Integer> byName = new HashMap<>();
    private final String texture;

    public Rig(String texture, List<Bone> bones) {
        this.texture = texture;
        this.bones = List.copyOf(bones);
        for (int i = 0; i < this.bones.size(); i++) {
            Bone b = this.bones.get(i);
            if (b.parent() >= i) {
                throw new IllegalArgumentException("Bone " + b.name() + " stands before its parent");
            }
            if (byName.put(b.name(), i) != null) {
                throw new IllegalArgumentException("Two bones are called " + b.name());
            }
        }
    }

    public String texture() {
        return texture;
    }

    public List<Bone> bones() {
        return bones;
    }

    /** Index of a bone, or -1 when this rig has none of that name; an animation simply skips it then. */
    public int bone(String name) {
        return byName.getOrDefault(name, -1);
    }

    /** An eight-sided (or n-sided) piece of hull between two heights. */
    public static void ring(List<float[]> out, int sides, float y0, float y1, float r0, float r1, float[] uv, float[] top, float[] bottom, float w, float h) {
        double out0 = r0 / Math.cos(Math.PI / sides), out1 = r1 / Math.cos(Math.PI / sides);
        float facet = uv[2] / sides;
        for (int k = 0; k < sides; k++) {
            float[] a = rim(out1, y1, k, sides), b = rim(out0, y0, k, sides), c = rim(out0, y0, k + 1, sides), d = rim(out1, y1, k + 1, sides);
            float u0 = (uv[0] + facet * k) / w, u1 = (uv[0] + facet * (k + 1)) / w, v0 = uv[1] / h, v1 = (uv[1] + uv[3]) / h;
            out.add(quad(a, u0, v0, b, u0, v1, c, u1, v1, d, u1, v0));
        }
        if (top != null) {
            cap(out, sides, out1, r1, y1, top, true, w, h);
        }
        if (bottom != null) {
            cap(out, sides, out0, r0, y0, bottom, false, w, h);
        }
    }

    private static void cap(List<float[]> out, int sides, double corner, float r, float y, float[] uv, boolean up, float w, float h) {
        for (int k = 0; k < sides; k += 2) {
            float[][] p = {{0, y, 0}, rim(corner, y, k, sides), rim(corner, y, k + 1, sides), rim(corner, y, k + 2, sides)};
            if (!up) {
                float[] swap = p[1];
                p[1] = p[3];
                p[3] = swap;
            }
            float[] t = new float[8];
            for (int i = 0; i < 4; i++) {
                t[i * 2] = (uv[0] + uv[2] * (0.5f + p[i][0] / (2.2f * r))) / w;
                t[i * 2 + 1] = (uv[1] + uv[3] * (0.5f + p[i][2] / (2.2f * r))) / h;
            }
            out.add(quad(p[0], t[0], t[1], p[1], t[2], t[3], p[2], t[4], t[5], p[3], t[6], t[7]));
        }
    }

    private static float[] rim(double r, float y, int k, int sides) {
        double a = (k - 0.5) * 2 * Math.PI / sides;
        return new float[]{(float) (r * Math.sin(a)), y, (float) (r * Math.cos(a))};
    }

    /**
     * A box, turned around the middle axis of the model by {@code turn} degrees (x, then y, then z).
     *
     * @param uv four numbers, one rectangle for every side; or two, a corner from which each side is cut in its own size; or 24, a
     *           rectangle for each side: +z, -z, +x, -x, +y, -y
     */
    public static void cube(List<float[]> out, float[] a, float[] b, float[] uv, float[] turn, float w, float h) {
        int[][] faces = {{3, 2, 6, 7}, {5, 4, 0, 1}, {7, 6, 4, 5}, {1, 0, 2, 3}, {1, 3, 7, 5}, {2, 0, 4, 6}}; // bits: x = 4, z = 2, y = 1
        float[][] size = {{b[0] - a[0], b[1] - a[1]}, {b[2] - a[2], b[1] - a[1]}, {b[0] - a[0], b[2] - a[2]}};
        double[] m = matrix(turn);
        for (int k = 0; k < 6; k++) {
            int[] f = faces[k];
            int o = uv.length == 24 ? k * 4 : 0;
            float u0 = uv[o] / w, v0 = uv[o + 1] / h;
            float u1 = (uv[o] + (uv.length == 2 ? size[k / 2][0] : uv[o + 2])) / w, v1 = (uv[o + 1] + (uv.length == 2 ? size[k / 2][1] : uv[o + 3])) / h;
            float[][] p = new float[4][];
            for (int i = 0; i < 4; i++) {
                float x = (f[i] & 4) != 0 ? b[0] : a[0], y = (f[i] & 1) != 0 ? b[1] : a[1], z = (f[i] & 2) != 0 ? b[2] : a[2];
                p[i] = new float[]{(float) (m[0] * x + m[1] * y + m[2] * z), (float) (m[3] * x + m[4] * y + m[5] * z), (float) (m[6] * x + m[7] * y + m[8] * z)};
            }
            out.add(quad(p[0], u0, v0, p[1], u0, v1, p[2], u1, v1, p[3], u1, v0));
        }
    }

    /** Rz * Ry * Rx, row by row, from degrees. */
    public static double[] matrix(float[] degrees) {
        double x = Math.toRadians(degrees[0]), y = Math.toRadians(degrees[1]), z = Math.toRadians(degrees[2]);
        double cx = Math.cos(x), sx = Math.sin(x), cy = Math.cos(y), sy = Math.sin(y), cz = Math.cos(z), sz = Math.sin(z);
        return new double[]{cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx,
                sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx,
                -sy, cy * sx, cy * cx};
    }

    private static float[] quad(float[] a, float ua, float va, float[] b, float ub, float vb, float[] c, float uc, float vc, float[] d, float ud, float vd) {
        float[] q = {a[0], a[1], a[2], ua, va, b[0], b[1], b[2], ub, vb, c[0], c[1], c[2], uc, vc, d[0], d[1], d[2], ud, vd, 0, 0, 0};
        // of the diagonals, so that a quad with two corners in one place still has a normal
        float px = c[0] - a[0], py = c[1] - a[1], pz = c[2] - a[2], qx = d[0] - b[0], qy = d[1] - b[1], qz = d[2] - b[2];
        float nx = py * qz - pz * qy, ny = pz * qx - px * qz, nz = px * qy - py * qx;
        float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (l > 0) {
            q[20] = nx / l;
            q[21] = ny / l;
            q[22] = nz / l;
        }
        return q;
    }
}
