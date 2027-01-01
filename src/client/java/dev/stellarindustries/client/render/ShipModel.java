package dev.stellarindustries.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.client.flight.ShipCamera;
import dev.stellarindustries.client.flight.ShipMotion;
import dev.stellarindustries.core.anim.RigPose;
import dev.stellarindustries.core.flight.Assembly;
import dev.stellarindustries.core.flight.Film;
import dev.stellarindustries.core.flight.FlightScript;
import dev.stellarindustries.core.flight.Light;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.core.math.Vec;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.resources.Identifier;
import org.joml.Quaternionf;

/** The rocket with everything on it that moves. Used for one's own ship in flight and for everybody else's. */
public final class ShipModel {
    private static final Identifier ROCKET = StellarIndustries.id("rocket_t1");
    private static final Identifier CABIN = StellarIndustries.id("cabin_t1");
    private static final Identifier GANTRY = StellarIndustries.id("gantry_t1");
    /** Blocks from the middle of the ship to the eyes of the person in the seat. */
    public static final double EYE = 1.6;
    private static final Quaternionf STRAIGHT = new Quaternionf(), ROUND = new Quaternionf().rotationY((float) Math.PI);

    /** What belongs to each piece of {@link Assembly}. */
    private static final String[][] PIECES = {{"engine", "leg_1", "leg_2", "leg_3", "leg_4"}, {"hull"}, {"fin_1", "fin_2", "fin_3", "fin_4", "hatch"}, {"nose"}};

    private ShipModel() {
    }

    /** Near the ground a ship is lit like everything around it. */
    static double share(FlightScript.Moment m) {
        return Ease.smooth(Ease.ramp(25, 380, m.height));
    }

    /**
     * The origin of the stack is the middle of the ship.
     *
     * @param time  ticks, for everything that flickers
     * @param built below 1 it is still being put together
     * @param solid below 1 the hull opens up for the camera
     */
    public static void submit(PoseStack stack, SubmitNodeCollector out, Film.Frame f, Light by, double time, int light, ShipMotion motion, float partial, double built, double solid) {
        FlightScript.Moment m = f.now;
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
        float press = (float) m.squat;
        for (int i = 1; i <= 4; i++) {
            float deployed = (float) f.script.leg(i - 1, m.t);
            pose.turn("leg_" + i, 0, 0, 26 * deployed + 5 * press);
            pose.turn("foot_" + i, 0, 0, -26 * deployed - 5 * press - 78 * (1 - deployed));
        }
        pose.shift("root", 0, -2.4f * press, 0);
        float wobble = (float) (m.thrust * 1.6);
        pose.turn("engine", wobble * (float) Math.sin(time * 0.37), 0, wobble * (float) Math.cos(time * 0.29));
        float blink = (time % 30) < 4 ? 1.25f : 1;
        pose.size("lamp", blink, blink, blink);
        Quaternionf turn = ShipCamera.hull(f);
        stack.pushPose();
        stack.rotate(turn);
        stack.translate(0, -Film.Frame.MIDDLE, 0);
        RigDraw.submit(stack, out, pose, new RigDraw.Lit(by, share(m), light, turn, f.game(f.nose).scale(-Film.Frame.MIDDLE), 0, m.glow, solid));
        stack.popPose();
    }

    /** What the person in the seat sees of the ship. */
    public static void submitCabin(PoseStack stack, SubmitNodeCollector out, Film.Frame f, Light by, int light, ShipMotion motion, float partial) {
        RigPose pose = new RigPose(RigFile.get(CABIN));
        motion.poseCabin(pose, partial);
        Quaternionf turn = ShipCamera.hull(f);
        stack.pushPose();
        stack.rotate(turn);
        stack.translate(0, EYE, 0);
        RigDraw.submit(stack, out, pose, new RigDraw.Lit(by, share(f.now), light, turn, f.game(f.nose).scale(EYE), 0.26 + 0.3 * (1 - by.lit), 0, 1));
        stack.popPose();
    }

    /** The mast on the pad. The origin of the stack is the ground under the ship. The hatch is on the other side on the Moon, and so is the mast. */
    public static void submitGantry(PoseStack stack, SubmitNodeCollector out, Film.Frame f, Light by, int light, ShipMotion motion, float partial) {
        RigPose pose = new RigPose(RigFile.get(GANTRY));
        if (motion.poseGantry(pose, partial)) {
            Quaternionf turn = f.now.nearEarth ? STRAIGHT : ROUND;
            Vec ground = f.game(f.ground);
            stack.pushPose();
            stack.rotate(turn);
            RigDraw.submit(stack, out, pose, new RigDraw.Lit(by, share(f.now) * 0.5, light, turn, ground, 0, 0, 1));
            stack.popPose();
        }
    }
}
