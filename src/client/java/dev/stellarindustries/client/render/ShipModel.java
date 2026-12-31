package dev.stellarindustries.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.client.flight.ShipMotion;
import dev.stellarindustries.core.anim.RigPose;
import dev.stellarindustries.core.flight.Assembly;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** The rocket with everything on it that moves. Used for one's own ship in flight and for everybody else's. */
public final class ShipModel {
    private static final Identifier ROCKET = StellarIndustries.id("rocket_t1");
    private static final Identifier CABIN = StellarIndustries.id("cabin_t1");
    private static final Identifier GANTRY = StellarIndustries.id("gantry_t1");
    /** Height of the eyes of the person in the seat above the feet of the ship, in blocks. */
    public static final double EYE = 5.6;

    /** What belongs to each piece of {@link Assembly}. */
    private static final String[][] PIECES = {{"engine", "leg_1", "leg_2", "leg_3", "leg_4"}, {"hull"}, {"fin_1", "fin_2", "fin_3", "fin_4", "hatch"}, {"nose"}};

    private ShipModel() {
    }

    /**
     * @param legs   0 folded, 1 out
     * @param squat  0..1, how far the legs are pressed in
     * @param thrust 0..1
     * @param air    0..1; in thin air the flame spreads out
     * @param time   ticks, for everything that flickers
     * @param built  below 1 it is still being put together
     */
    public static void submit(PoseStack stack, SubmitNodeCollector out, double legs, double squat, double thrust, double air, double time, int light, ShipMotion motion, float partial, double built) {
        RigPose pose = new RigPose(RigFile.get(ROCKET));
        motion.poseShip(pose, partial);
        if (built < 1) {
            for (int i = 0; i < PIECES.length; i++) {
                double up = Assembly.above(built, i);
                for (String bone : PIECES[i]) {
                    if (up < 0) {
                        pose.size(bone, 0, 0, 0);
                    } else {
                        pose.shift(bone, 0, (float) up, 0);
                    }
                }
            }
        }
        float deployed = (float) legs, press = (float) squat;
        for (int i = 1; i <= 4; i++) {
            pose.turn("leg_" + i, 0, 0, 26 * deployed + 5 * press);
            pose.turn("foot_" + i, 0, 0, -26 * deployed - 5 * press - 78 * (1 - deployed));
        }
        pose.shift("root", 0, -2.4f * press, 0);
        float wobble = (float) (thrust * 1.6);
        pose.turn("engine", wobble * (float) Math.sin(time * 0.37), 0, wobble * (float) Math.cos(time * 0.29));
        float blink = (time % 30) < 4 ? 1.25f : 1;
        pose.size("lamp", blink, blink, blink);
        RigDraw.submit(stack, out, pose, light);
        if (thrust > 0.02) {
            flame(stack, out, thrust, air, time);
        }
    }

    /** What the person in the seat sees of the ship. The origin of the stack is the eye. */
    public static void submitCabin(PoseStack stack, SubmitNodeCollector out, int light, ShipMotion motion, float partial) {
        RigPose pose = new RigPose(RigFile.get(CABIN));
        motion.poseCabin(pose, partial);
        RigDraw.submit(stack, out, pose, light);
    }

    /** The mast on the pad. The origin of the stack is the ground under the ship. */
    public static void submitGantry(PoseStack stack, SubmitNodeCollector out, int light, ShipMotion motion, float partial) {
        RigPose pose = new RigPose(RigFile.get(GANTRY));
        if (motion.poseGantry(pose, partial)) {
            RigDraw.submit(stack, out, pose, light);
        }
    }

    /** Square shells of light, one inside the other, each made of a few pieces that flicker by themselves. */
    private static void flame(PoseStack stack, SubmitNodeCollector out, double thrust, double air, double time) {
        out.submitCustomGeometry(stack, RenderTypes.lightning(), (entry, buffer) -> {
            double length = (2.2 + 4.6 * thrust) * (1.25 - 0.35 * air), spread = 1 + 1.5 * (1 - air);
            shell(entry, buffer, 0.62, length, spread, time, 11, 1.0f, 0.36f, 0.08f, 0.34f * (float) (0.45 + 0.55 * air));
            shell(entry, buffer, 0.44, length * 0.72, 1 + (spread - 1) * 0.5, time, 23, 1.0f, 0.66f, 0.22f, 0.50f);
            shell(entry, buffer, 0.26, length * 0.42, 1, time, 37, 0.85f, 0.95f, 1.0f, 0.85f);
        });
    }

    private static void shell(PoseStack.Pose entry, VertexConsumer buffer, double wide, double length, double spread, double time, int seed, float r, float g, float b, float alpha) {
        final int parts = 7;
        double top = 0.36; // just inside the bell
        double before = wide * 0.62, y = top;
        for (int i = 0; i < parts; i++) {
            double t = (i + 1.0) / parts;
            double flicker = 1 + 0.16 * Math.sin(time * 1.9 + i * 2.3 + seed) + 0.1 * Math.sin(time * 3.7 + i * 5.1 + seed);
            double w = wide * (0.62 + 0.75 * Math.sin(Math.PI * Math.min(1, t * 0.9 + 0.1)) * spread) * (1 - t * t * 0.85) * flicker;
            double next = top - length * t * (0.94 + 0.06 * Math.sin(time * 2.7 + seed));
            float a0 = alpha * (float) Math.pow(1 - i / (double) parts, 1.4), a1 = alpha * (float) Math.pow(1 - t, 1.4);
            sides(entry, buffer, before, y, w, next, r, g, b, a0, a1);
            before = w;
            y = next;
        }
    }

    private static void sides(PoseStack.Pose entry, VertexConsumer buffer, double w0, double y0, double w1, double y1, float r, float g, float b, float a0, float a1) {
        for (int k = 0; k < 4; k++) {
            float x0 = k < 2 ? 1 : -1, z0 = k == 0 || k == 3 ? 1 : -1, x1 = k == 0 || k == 3 ? 1 : -1, z1 = k < 2 ? -1 : 1;
            float p = (float) w0, q = (float) w1, s = (float) y0, t = (float) y1;
            buffer.addVertex(entry, x0 * p, s, z0 * p).setColor(r, g, b, a0);
            buffer.addVertex(entry, x0 * q, t, z0 * q).setColor(r, g, b, a1);
            buffer.addVertex(entry, x1 * q, t, z1 * q).setColor(r, g, b, a1);
            buffer.addVertex(entry, x1 * p, s, z1 * p).setColor(r, g, b, a0);
        }
    }
}
