package dev.stellarindustries.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.core.anim.RigPose;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.flight.CarrierEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.particles.ParticleTypes;

/** The small rocket on its way up, and its capsule on the way down. */
public final class CarrierRenderer extends EntityRenderer<CarrierEntity, CarrierRenderer.State> {
    public static final class State extends EntityRenderState {
        double age;
        boolean capsule, away;
    }

    public CarrierRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.4f;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected boolean affectedByCulling(CarrierEntity e) {
        return false;
    }

    @Override
    public void extractRenderState(CarrierEntity e, State state, float partial) {
        super.extractRenderState(e, state, partial);
        state.age = e.age() + partial;
        state.capsule = e.capsule();
        state.away = e.away();
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector out, CameraRenderState camera) {
        if (!state.away) {
            RigPose pose = new RigPose(RigFile.get(StellarIndustries.id("carrier")));
            double t = state.age - CarrierEntity.COUNTDOWN;
            stack.pushPose();
            if (state.capsule) {
                double since = t - CarrierEntity.CLIMB - CarrierEntity.AWAY;
                pose.size("stage", 0, 0, 0).size("glow_flame", 0, 0, 0);
                float open = (float) Ease.back(Ease.clamp01(since / 22)), breathe = 1 + 0.03f * (float) Math.sin(since * 0.22);
                pose.size("chute", open * breathe, (0.4f + 0.6f * open) / breathe, open * breathe);
                stack.translate(0, 2.6, 0); // swings from its parachute
                stack.rotateDegrees(Axis.ZP, (float) (7 * Math.sin(since * 0.06) * Math.exp(-since * 0.002)));
                stack.rotateDegrees(Axis.XP, (float) (5 * Math.sin(since * 0.047 + 1)));
                stack.translate(0, -2.6, 0);
                stack.rotateDegrees(Axis.YP, (float) since * 0.6f);
            } else {
                pose.size("capsule", 0, 0, 0).size("chute", 0, 0, 0);
                double burn = Ease.ramp(-14, 4, t), flicker = 0.85 + 0.15 * Math.sin(state.age * 2.3) + 0.1 * Math.sin(state.age * 3.7);
                pose.size("glow_flame", burn > 0 ? (float) (burn * (0.9 + 0.1 * flicker)) : 0, (float) (burn * flicker * 1.4), burn > 0 ? (float) (burn * (0.9 + 0.1 * flicker)) : 0);
                if (t < 12) {
                    stack.translate(Math.sin(state.age * 2.9) * 0.012 * burn, 0, Math.sin(state.age * 3.3) * 0.012 * burn);
                }
                stack.rotateDegrees(Axis.YP, (float) (Math.max(0, t) * Math.max(0, t) * 0.02));
            }
            RigDraw.submit(stack, out, pose, state.lightCoords);
            stack.popPose();
        }
        super.submit(state, stack, out, camera);
    }

    /** Smoke while it burns, once a tick. */
    public static void smoke(CarrierEntity e) {
        int t = e.age() - CarrierEntity.COUNTDOWN;
        if (t > -12 && t < CarrierEntity.CLIMB && Minecraft.getInstance().level != null) {
            for (int i = 0; i < (t < 20 ? 8 : 3); i++) {
                double a = e.getRandom().nextDouble() * Math.PI * 2, v = t < 20 ? 0.16 : 0.02;
                e.level().addParticle(t < 20 ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.LARGE_SMOKE, true, true, e.getX() + Math.cos(a) * 0.2, e.getY() - 0.1, e.getZ() + Math.sin(a) * 0.2, Math.cos(a) * v, t < 20 ? 0.01 : -0.1, Math.sin(a) * v);
            }
        }
    }
}
