package dev.stellarindustries.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.stellarindustries.core.world.Mark;
import dev.stellarindustries.world.Places;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Grains of dust where there is no air: each flies in a clean arc and falls back like a stone, and no cloud ever hangs about. */
public final class Motes {
    private static final int MOST = 900;
    /** Where it was, where it is, how fast, where the ground is; then size, grey, age, life. */
    private static final float[][] ALL = new float[MOST][14];
    private static final RandomSource RANDOM = RandomSource.create();
    private static int next;
    private static ClientLevel of;

    private Motes() {
    }

    public static void add(double x, double y, double z, double vx, double vy, double vz, double size) {
        float[] m = ALL[next++ % MOST];
        m[0] = m[3] = (float) (x - home.x);
        m[1] = m[4] = (float) (y - home.y);
        m[2] = m[5] = (float) (z - home.z);
        m[6] = (float) vx;
        m[7] = (float) vy;
        m[8] = (float) vz;
        m[9] = (float) (y - home.y);
        m[10] = (float) size;
        m[11] = 0.5f + 0.24f * RANDOM.nextFloat();
        m[12] = 0;
        m[13] = 200;
    }

    /** All places are kept from here, so that small numbers are enough far away from the middle of the world. */
    private static Vec3 home = Vec3.ZERO;

    private static void at(ClientLevel level, double x, double y, double z) {
        if (level != of || home.distanceToSqr(x, y, z) > 1e6) {
            of = level;
            home = new Vec3(Math.floor(x), Math.floor(y), Math.floor(z));
            for (float[] m : ALL) {
                m[13] = 0;
            }
        }
    }

    /** Dust that a foot throws up: a little to the front with each step, all around when somebody comes down hard. */
    static void print(ClientLevel level, double x, double y, double z, Mark.Kind kind, double turn, boolean hard) {
        if (kind == Mark.Kind.STREAK || !Places.airless(level.dimension())) {
            return;
        }
        at(level, x, y, z);
        double a = Math.toRadians(turn), big = kind == Mark.Kind.FOOT ? 2.2 : 1;
        int n = kind == Mark.Kind.FOOT ? 40 : hard ? 22 : kind == Mark.Kind.CLAW ? 2 : 7;
        for (int i = 0; i < n; i++) {
            double b = hard ? RANDOM.nextDouble() * Math.PI * 2 : a + (RANDOM.nextDouble() - 0.5) * 2.2, fast = (hard ? 0.035 + 0.06 * RANDOM.nextDouble() : 0.015 + 0.045 * RANDOM.nextDouble()) * big;
            add(x - Math.sin(b) * 0.16 * big, y + 0.03, z + Math.cos(b) * 0.16 * big, -Math.sin(b) * fast, 0.035 + (hard ? 0.085 : 0.05) * RANDOM.nextDouble() * big, Math.cos(b) * fast, (0.03 + 0.04 * RANDOM.nextDouble()) * (kind == Mark.Kind.FOOT ? 1.6 : 1));
        }
    }

    public static void tick(Minecraft game) {
        if (game.level == null || game.level != of || game.isPaused()) {
            return;
        }
        double pull = Places.airless(game.level.dimension()) ? 0.0133 : 0.06;
        for (float[] m : ALL) {
            if (m[12] >= m[13]) {
                continue;
            }
            m[12]++;
            System.arraycopy(m, 3, m, 0, 3);
            if (m[7] == 0 && m[6] == 0) {
                continue;
            }
            m[3] += m[6];
            m[4] += m[7];
            m[5] += m[8];
            m[7] -= (float) pull;
            if (m[4] < m[9] && m[7] < 0) { // down again: it lies there a moment and is ground once more
                m[4] = m[9];
                m[6] = m[7] = m[8] = 0;
                m[13] = m[12] + 14;
            }
        }
    }

    public static void submit(LevelSubmitContext context) {
        Minecraft game = Minecraft.getInstance();
        if (game.level == null || game.level != of) {
            return;
        }
        boolean any = false;
        for (float[] m : ALL) {
            any |= m[12] < m[13];
        }
        if (!any) {
            return;
        }
        Vec3 camera = context.levelState().cameraRenderState.pos;
        float partial = game.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        int light = LightCoordsUtil.getLightCoords(game.level, BlockPos.containing(camera));
        float sky = game.level.environmentAttributes().getDimensionValue(net.minecraft.world.attribute.EnvironmentAttributes.SKY_LIGHT_FACTOR), bright = Math.clamp(Math.max(LightCoordsUtil.sky(light) / 15f * sky, LightCoordsUtil.block(light) / 15f), 0.12f, 1);
        PoseStack stack = context.poseStack();
        stack.pushPose();
        stack.translate(home.x - camera.x, home.y - camera.y, home.z - camera.z);
        context.submitNodeCollector().submitCustomGeometry(stack, Kinds.CUBES, (entry, buffer) -> {
            for (float[] m : ALL) {
                if (m[12] < m[13]) {
                    float k = partial, s = m[10] / 2 * Math.min(1, (m[13] - m[12]) / 14);
                    cube(entry, buffer, m[0] + (m[3] - m[0]) * k, m[1] + (m[4] - m[1]) * k + s, m[2] + (m[5] - m[2]) * k, s, m[11] * bright);
                }
            }
        });
        stack.popPose();
    }

    private static void cube(PoseStack.Pose e, VertexConsumer b, float x, float y, float z, float s, float grey) {
        float x0 = x - s, x1 = x + s, y0 = y - s, y1 = y + s, z0 = z - s, z1 = z + s;
        face(e, b, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, grey);
        face(e, b, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, grey * 0.8f);
        face(e, b, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, grey * 0.8f);
        face(e, b, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, grey * 0.62f);
        face(e, b, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, grey * 0.62f);
    }

    private static void face(PoseStack.Pose e, VertexConsumer b, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, float grey) {
        int c = ARGB.colorFromFloat(1, grey, grey, grey * 0.985f);
        b.addVertex(e, ax, ay, az).setColor(c);
        b.addVertex(e, bx, by, bz).setColor(c);
        b.addVertex(e, cx, cy, cz).setColor(c);
        b.addVertex(e, dx, dy, dz).setColor(c);
    }
}
