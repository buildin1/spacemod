package dev.stellarindustries.client.creature;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.stellarindustries.client.render.RigDraw;
import dev.stellarindustries.core.anim.RigPose;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

/** Draws a creature of ours. What it looks like at a moment comes from a {@link Kind}. */
public final class CreatureRenderer<T extends LivingEntity> extends EntityRenderer<T, CreatureRenderer.State> {
    public static final class State extends EntityRenderState {
        RigPose pose;
        float turn, tilt, roll, lift, size;
        boolean red;
        /** Drawn in the world's directions around its feet, or null. */
        Extra draw;
    }

    public interface Extra {
        void submit(PoseStack stack, SubmitNodeCollector out);
    }

    /** The movements of one kind of creature. */
    public interface Kind<T extends LivingEntity> {
        Looks looks(T e);

        /** Once a tick: which clip should play, and what the loose parts do. */
        void tick(T e, Looks looks);

        /** Every frame: everything that depends on where it looks and how fast it goes. */
        void pose(T e, Looks looks, RigPose pose, Seen seen);

        /** How many blocks it sticks out of its box, so that it is still drawn when only a leg is in sight. */
        default double reach() {
            return 0;
        }
    }

    /** @param walk how far along in its steps, @param speed how fast, 0 to 1, @param look left and right, @param nod up and down, both against the body in degrees */
    public record Seen(float partial, float walk, float speed, float look, float nod, float age, float dying, State state) {
        /** Turns the whole creature, in degrees around the middle of its feet, or lifts it in blocks. */
        public void whole(float turn, float tilt, float roll, float lift) {
            state.turn += turn;
            state.tilt += tilt;
            state.roll += roll;
            state.lift += lift;
        }
    }

    private final Kind<T> kind;

    public CreatureRenderer(EntityRendererProvider.Context context, Kind<T> kind, float shadow) {
        super(context);
        this.kind = kind;
        shadowRadius = shadow;
    }

    @Override
    protected AABB getBoundingBoxForCulling(T e, float partial) {
        return super.getBoundingBoxForCulling(e, partial).inflate(kind.reach());
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(T e, State state, float partial) {
        super.extractRenderState(e, state, partial);
        Looks looks = kind.looks(e);
        looks.ticks(e, () -> kind.tick(e, looks));
        float body = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot);
        state.turn = 180 - body;
        state.tilt = state.roll = state.lift = 0;
        state.size = e.getScale() * (e.isBaby() ? 0.55f : 1);
        state.red = e.hurtTime > 0 || e.deathTime > 0;
        state.pose = looks.pose(partial);
        kind.pose(e, looks, state.pose, new Seen(partial, e.walkAnimation.position(partial), Math.min(1, e.walkAnimation.speed(partial)), Mth.wrapDegrees(e.getYHeadRot() - body), e.getXRot(partial), e.tickCount + partial,
                e.deathTime > 0 ? e.deathTime + partial : 0, state));
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector out, CameraRenderState camera) {
        if (!state.isInvisible && state.pose != null) {
            stack.pushPose();
            stack.translate(0, state.lift, 0);
            stack.rotateDegrees(Axis.YP, state.turn);
            stack.rotateDegrees(Axis.XP, state.tilt);
            stack.rotateDegrees(Axis.ZP, state.roll);
            stack.scale(state.size, state.size, state.size);
            RigDraw.submit(stack, out, state.pose, state.lightCoords, OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(state.red)));
            stack.popPose();
            if (state.draw != null) {
                state.draw.submit(stack, out);
            }
        }
        super.submit(state, stack, out, camera);
    }
}
