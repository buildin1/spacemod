package dev.stellarindustries.client.creature;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.boss.DrillBolt;
import dev.stellarindustries.client.render.RigDraw;
import dev.stellarindustries.client.render.RigFile;
import dev.stellarindustries.core.anim.RigPose;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;

/** A drill on its way, turning, with a flame behind it. */
final class BoltRenderer extends EntityRenderer<DrillBolt, BoltRenderer.State> {
    static final class State extends EntityRenderState {
        float turn, tilt, age;
    }

    BoltRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.25f;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(DrillBolt e, State state, float partial) {
        super.extractRenderState(e, state, partial);
        state.turn = e.getYRot(partial);
        state.tilt = e.getXRot(partial);
        state.age = e.tickCount + partial;
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector out, CameraRenderState camera) {
        RigPose pose = new RigPose(RigFile.get(StellarIndustries.id("creature/drill_bolt")));
        float flame = 0.8f + 0.4f * (float) Math.sin(state.age * 3.1);
        pose.size("glow_flame", 1, 1, flame);
        stack.pushPose();
        stack.translate(0, 0.25f, 0);
        stack.rotateDegrees(Axis.YP, 180 - state.turn);
        stack.rotateDegrees(Axis.XP, -state.tilt);
        stack.rotateDegrees(Axis.ZP, state.age * 40);
        stack.translate(0, -0.25f, 0);
        RigDraw.submit(stack, out, pose, state.lightCoords);
        stack.popPose();
        super.submit(state, stack, out, camera);
    }
}
