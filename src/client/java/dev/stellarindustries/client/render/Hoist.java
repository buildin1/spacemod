package dev.stellarindustries.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.core.anim.RigPose;
import dev.stellarindustries.flight.RocketItem;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A rocket is nothing for one hand. Whoever holds one lifts it over their head with both arms, lying across, the nose to the right, as
 * it has always been done. It rocks with every step, because it is heavy.
 */
public final class Hoist {
    /** Blocks from nose to engine, and from the middle line to the hull. */
    private static final float LENGTH = 4.2f, SCALE = LENGTH / 9.5f, HULL = 17 / 16f * SCALE;
    private static final Identifier RIG = StellarIndustries.id("item/rocket_t1");
    /** How far into a step, and how hard they walk. */
    private record Lift(float step, float pace, float age) {
        float roll() {
            return (float) (Math.sin(step * 0.6662) * 5 * pace + Math.sin(age * 0.09) * 0.8);
        }

        float dip() {
            return (float) (Math.abs(Math.cos(step * 0.6662)) * 0.05 * pace + Math.sin(age * 0.13) * 0.006);
        }
    }

    private static final RenderStateDataKey<Lift> LIFT = RenderStateDataKey.create(() -> "stellar_industries hoist");

    private Hoist() {
    }

    public static boolean lifts(Player p) {
        return (p.getMainHandItem().getItem() instanceof RocketItem || p.getOffhandItem().getItem() instanceof RocketItem) && !p.isPassenger() && !p.isSleeping() && !p.isDeadOrDying()
                && !p.isVisuallySwimming() && !p.isFallFlying();
    }

    public static void extract(Player p, AvatarRenderState state) {
        state.setData(LIFT, lifts(p) ? new Lift(state.walkAnimationPos, Math.min(1, state.walkAnimationSpeed), state.ageInTicks) : null);
    }

    /** Both arms up, after everything else has had its say about them. */
    public static void pose(net.minecraft.client.renderer.entity.state.HumanoidRenderState state, HumanoidModel<?> model) {
        Lift lift = state.getData(LIFT);
        if (lift == null) {
            return;
        }
        float strain = (float) Math.sin(lift.age * 0.9) * 0.008f, lean = lift.roll() * (float) (Math.PI / 180);
        model.rightArm.xRot = (float) Math.PI + 0.3f + strain;
        model.leftArm.xRot = (float) Math.PI + 0.3f - strain;
        model.rightArm.yRot = model.leftArm.yRot = 0;
        model.rightArm.zRot = (float) -Math.PI / 10 + lean;
        model.leftArm.zRot = (float) Math.PI / 10 + lean;
        model.rightLeg.zRot += 0.07f; // the feet a little apart
        model.leftLeg.zRot -= 0.07f;
    }

    public static boolean lifted(Object state) {
        return state instanceof AvatarRenderState a && a.getData(LIFT) != null;
    }

    /** x to the right of whoever looks, y up, the middle of the ship at the origin. */
    private static void ship(PoseStack stack, SubmitNodeCollector out, int light, float roll) {
        stack.rotateDegrees(Axis.ZP, -90 + roll);
        stack.rotateDegrees(Axis.YP, 22);
        stack.scale(SCALE, SCALE, SCALE);
        stack.translate(0, -4.75f, 0);
        RigDraw.submit(stack, out, new RigPose(RigFile.get(RIG)), light, OverlayTexture.NO_OVERLAY);
    }

    /** What one sees oneself: the hull above, and both hands that hold it up. */
    public static void firstPerson(PoseStack stack, SubmitNodeCollector out, int light, float pitch, float down, AvatarRenderState me, Hand hand) {
        stack.pushPose();
        float step = me.walkAnimationPos, pace = Math.min(1, me.walkAnimationSpeed);
        Lift lift = new Lift(step, pace * 0.6f, me.ageInTicks);
        stack.rotateDegrees(Axis.XP, Math.clamp(pitch, -60, 60) * 0.25f);
        stack.translate(0, 0.95f - lift.dip() - 1.5f * down, -1.05f + 0.25f * down);
        stack.rotateDegrees(Axis.ZP, lift.roll() * 0.5f);
        stack.pushPose();
        ship(stack, out, light, 0);
        stack.popPose();
        for (int side = -1; side <= 1; side += 2) {
            Vector3f grip = new Vector3f(0.5f * side, -HULL + 0.03f, 0.05f), elbow = new Vector3f(0.62f * side, -HULL - 0.62f, 0.42f), up = new Vector3f(grip).sub(elbow).normalize();
            stack.pushPose();
            stack.translate(grip.x - up.x * 0.625f, grip.y - up.y * 0.625f, grip.z - up.z * 0.625f);
            stack.mulPose(new Matrix4f().rotation(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), up)));
            stack.translate(5 / 16f * side, -2 / 16f, 0);
            hand.draw(side > 0);
            stack.popPose();
        }
        stack.popPose();
    }

    public interface Hand {
        void draw(boolean right);
    }

    public static final class Layer extends RenderLayer<AvatarRenderState, PlayerModel> {
        public Layer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer) {
            super(renderer);
        }

        @Override
        public void submit(PoseStack stack, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
            Lift lift = state.getData(LIFT);
            if (lift == null) {
                return;
            }
            stack.pushPose();
            stack.translate(0, 1.5f, 0);
            stack.scale(-1, -1, 1);
            stack.translate(0, 1.98f + HULL - lift.dip(), -0.18f);
            ship(stack, out, light, lift.roll());
            stack.popPose();
        }
    }
}
