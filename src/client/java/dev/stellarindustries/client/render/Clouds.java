package dev.stellarindustries.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.core.flight.Light;
import dev.stellarindustries.core.math.Ease;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.phys.Vec3;

/**
 * A high deck of square clouds over the launch site. Going through it is the moment in which the real ground is exchanged for the
 * picture of it, so nobody sees that happen.
 */
public final class Clouds {
    /** Blocks above the ground. */
    static final double DECK = 438;
    private static final double SIZE = 12, GONE = 7000;
    private static final int REACH = 110;
    private static final byte[] TALL = new byte[(2 * REACH + 1) * (2 * REACH + 1)];

    static {
        for (int x = -REACH; x <= REACH; x++) {
            for (int z = -REACH; z <= REACH; z++) {
                double edge = Math.hypot(x, z) / (REACH * (0.8 + 0.2 * noise(x / 9.0, z / 9.0, 34)));
                boolean here = edge < 1 && noise(x / 8.0, z / 6.0, 31) * 0.65 + noise(x / 3.0, z / 2.5, 32) * 0.35 > 0.53;
                // none where the ship flies through: the white of the cloud is drawn over the whole picture there
                TALL[(x + REACH) * (2 * REACH + 1) + z + REACH] = (byte) (here ? 1 + (int) (noise(x / 4.0, z / 4.0, 33) * 3.2) : 0);
            }
        }
    }

    private Clouds() {
    }

    private static double hash(int x, int z, int s) {
        int n = x * 374761393 + z * 668265263 + s * 1274126177;
        n = (n ^ n >>> 13) * 1274126177;
        return ((n ^ n >>> 16) & 0x7FFFFFFF) / 2147483648.0;
    }

    private static double noise(double x, double z, int s) {
        int i = (int) Math.floor(x), j = (int) Math.floor(z);
        double f = Ease.smooth(x - i), g = Ease.smooth(z - j);
        return Ease.lerp(Ease.lerp(hash(i, j, s), hash(i + 1, j, s), f), Ease.lerp(hash(i, j + 1, s), hash(i + 1, j + 1, s), f), g);
    }

    private static int tall(int x, int z) {
        return Math.abs(x) > REACH || Math.abs(z) > REACH ? 0 : TALL[(x + REACH) * (2 * REACH + 1) + z + REACH];
    }

    /** 0..1, how white everything is because the eye is in the middle of a cloud. */
    public static double veil(ClientFlight.Now now, Vec3 eye) {
        if (!now.moment().nearEarth || now.moment().height > 2000) {
            return 0;
        }
        double h = now.moment().height + 4 + eye.y - now.middle().y;
        return Ease.smooth(Ease.ramp(DECK - 42, DECK - 8, h)) * (1 - Ease.smooth(Ease.ramp(DECK + 12, DECK + 46, h)));
    }

    public static void submit(SubmitNodeCollector out, ClientFlight.Now now, Vec3 eye) {
        double h = now.moment().height;
        if (!now.moment().nearEarth || h < 60 || h > GONE) {
            return;
        }
        // from the eye to the middle of the deck
        double y = DECK - (h + 4 + eye.y - now.middle().y), x = -now.moment().along - (eye.x - now.middle().x), z = now.middle().z - eye.z;
        double less = Ease.smooth(Ease.ramp(2600, GONE, h)), reach = Math.max(380, Math.min(REACH * SIZE, Math.abs(y) * 6));
        // what is far away is drawn smaller and nearer, which looks the same but stays within what the camera can see
        double scale = Math.min(1, 380 / reach);
        Light by = now.light();
        int cells = (int) Math.ceil(reach / SIZE), mx = (int) Math.round(-x / SIZE), mz = (int) Math.round(-z / SIZE);
        double[] top = new double[3], below = new double[3], flank = new double[3], flank2 = new double[3];
        by.on(top, 0, 1, 0, 0, 1e4, 0);
        by.on(below, 0, -1, 0, 0, 1e4, 0);
        for (int i = 0; i < 3; i++) { // light finds its way through, so that they are not as brown as the ground below them
            below[i] = Ease.lerp(below[i], top[i] * 0.8, 0.6);
        }
        by.on(flank, 0, 0, 1, 0, 1e4, 0);
        by.on(flank2, by.sun.x() > 0 ? 1 : -1, 0, 0, 0, 1e4, 0);
        out.submitCustomGeometry(new PoseStack(), Kinds.CUBES, (entry, buffer) -> {
            for (int i = mx - cells; i <= mx + cells; i++) {
                for (int j = mz - cells; j <= mz + cells; j++) {
                    int t = tall(i, j);
                    if (t == 0 || less > 0 && hash(i, j, 77) < less) {
                        continue;
                    }
                    double x0 = x + i * SIZE, z0 = z + j * SIZE, x1 = x0 + SIZE, z1 = z0 + SIZE, y0 = y, y1 = y + t * 6;
                    double d = Math.hypot((x0 + x1) / 2, (z0 + z1) / 2);
                    if (d > reach) {
                        continue;
                    }
                    double k = scale, q = 1 - Ease.smooth(Ease.ramp(reach * 0.55, reach, d));
                    if (y1 < 0) {
                        quad(entry, buffer, by, top, q, k, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
                    }
                    if (y0 > 0) {
                        quad(entry, buffer, by, below, q, k, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1);
                    }
                    if (x0 > 0 && tall(i - 1, j) < t) {
                        quad(entry, buffer, by, flank2, q, k, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1);
                    }
                    if (x1 < 0 && tall(i + 1, j) < t) {
                        quad(entry, buffer, by, flank2, q, k, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0);
                    }
                    if (z0 > 0 && tall(i, j - 1) < t) {
                        quad(entry, buffer, by, flank, q, k, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0);
                    }
                    if (z1 < 0 && tall(i, j + 1) < t) {
                        quad(entry, buffer, by, flank, q, k, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1);
                    }
                }
            }
        });
    }

    /** Further away it takes on the colour of the haze. */
    private static void quad(PoseStack.Pose entry, VertexConsumer buffer, Light by, double[] light, double clear, double k, double... p) {
        float[] c = new float[3];
        for (int i = 0; i < 3; i++) {
            c[i] = (float) Math.clamp(Ease.lerp(by.skyEdge[i], Light.soft(light[i] * 0.92 + 0.16 * by.day), 0.25 + 0.75 * clear), 0, 1);
        }
        for (int i = 0; i < 12; i += 3) {
            buffer.addVertex(entry, (float) (p[i] * k), (float) (p[i + 1] * k), (float) (p[i + 2] * k)).setColor(c[0], c[1], c[2], 1f);
        }
    }
}
