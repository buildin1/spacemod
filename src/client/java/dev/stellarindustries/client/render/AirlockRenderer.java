package dev.stellarindustries.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.air.Airlock;
import dev.stellarindustries.core.anim.RigPose;
import dev.stellarindustries.core.math.Ease;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The door of an airlock: two halves of narrow leaves that slide over one another into the frame. */
public final class AirlockRenderer implements BlockEntityRenderer<Airlock.Entity, AirlockRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        boolean there, alongX;
        int x, y, z, wide, high;
        double apart;
    }

    public AirlockRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public void extractRenderState(Airlock.Entity e, State state, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(e, state, partial, camera, breaking);
        BlockPos low = e.low(), high = e.high(), own = e.getBlockPos();
        state.there = low != null && high != null;
        if (state.there) {
            state.alongX = e.axis() == Direction.Axis.X;
            state.x = low.getX() - own.getX();
            state.y = low.getY() - own.getY();
            state.z = low.getZ() - own.getZ();
            state.wide = 1 + (state.alongX ? high.getX() - low.getX() : high.getZ() - low.getZ());
            state.high = 1 + high.getY() - low.getY();
            state.apart = Ease.smoother(Ease.lerp(e.apartBefore, e.apart, partial));
            if (e.getLevel() != null) {
                state.lightCoords = LightCoordsUtil.getLightCoords(e.getLevel(), low);
            }
        }
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector out, CameraRenderState camera) {
        if (!state.there) {
            return;
        }
        RigPose leaf = new RigPose(RigFile.get(StellarIndustries.id("airlock"))), edge = new RigPose(RigFile.get(StellarIndustries.id("airlock_edge")));
        stack.pushPose();
        stack.translate(state.x + 0.5, state.y, state.z + 0.5);
        if (!state.alongX) {
            stack.rotateDegrees(Axis.YP, -90);
        }
        for (int half = 0; half < 2; half++) {
            for (int i = 0; i < state.wide; i++) { // from the frame to the middle, half a block each
                double shut = i * 0.5 + 0.25, open = -0.3 + i * 0.01, from = Ease.lerp(shut, open, state.apart);
                for (int y = 0; y < state.high; y++) {
                    stack.pushPose();
                    stack.translate((half == 0 ? from : state.wide - from) - 0.5, y, (i % 2 == 0 ? 0.012 : -0.012) * (1 + i));
                    if (half == 1) {
                        stack.rotateDegrees(Axis.YP, 180);
                    }
                    RigDraw.submit(stack, out, i == state.wide - 1 ? edge : leaf, state.lightCoords);
                    stack.popPose();
                }
            }
        }
        stack.popPose();
    }
}
