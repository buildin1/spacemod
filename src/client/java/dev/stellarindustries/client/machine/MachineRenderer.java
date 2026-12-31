package dev.stellarindustries.client.machine;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.client.render.RigDraw;
import dev.stellarindustries.client.render.RigFile;
import dev.stellarindustries.core.anim.Rig;
import dev.stellarindustries.core.anim.RigPose;
import dev.stellarindustries.machine.MachineEntity;
import dev.stellarindustries.machine.MachineType;
import dev.stellarindustries.machine.Tank;
import dev.stellarindustries.registry.SIFluids;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Draws what moves in a machine, and the things it has in hand. The housing is an ordinary block. */
public final class MachineRenderer implements BlockEntityRenderer<MachineEntity, MachineRenderer.State> {
    private static final Identifier SHEET = StellarIndustries.id("textures/block/machines.png");
    private static final float U = 1 / 128f;
    /** Where the tile called "liquid" and the one called "rubber" begin on the sheet, see tools/art/machines.py. */
    private static final int LIQUID_U = 80, LIQUID_V = 48, RUBBER_U = 32, RUBBER_V = 16;

    public static final class State extends BlockEntityRenderState {
        @Nullable RigPose pose;
        final ItemStackRenderState in = new ItemStackRenderState(), out = new ItemStackRenderState();
        float turn, jolt;
        double level, bubble, time;
        int colour;
        boolean tank;
        @Nullable Vec3 hose;
    }

    private final ItemModelResolver items;

    public MachineRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true; // a crane, a hose and a bubble reach far out of their block
    }

    @Override
    public void extractRenderState(MachineEntity m, State state, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(m, state, partial, camera, breaking);
        MachineMotion motion = MachineMotion.of(m);
        state.pose = new RigPose(RigFile.get(StellarIndustries.id("machine/" + m.type.id)));
        motion.pose(m, state.pose, partial);
        state.turn = -MachineMotion.turn(m);
        state.jolt = motion.jolt(partial);
        state.time = m.getLevel() == null ? 0 : m.getLevel().getGameTime() % 24000 + partial;
        show(m, state.in, MachineType.Role.INPUT);
        show(m, state.out, MachineType.Role.OUTPUT);
        state.tank = m.type.id.equals("fluid_tank");
        if (state.tank) {
            state.level = motion.level(partial);
            Fluid f = m.tanks.getFirst().fluid();
            if (f != Fluids.EMPTY || state.level < 0.002) {
                state.colour = colour(f);
            }
        }
        state.bubble = m.type.id.equals("oxygen_bubbler") ? Math.max(0, m.a / 10.0) : 0;
        state.hose = null;
        if (m.type.id.equals("fuel_pump") && motion.rocket != null && !motion.rocket.isRemoved()) {
            Vec3 ship = motion.rocket.position(), here = Vec3.atBottomCenterOf(m.getBlockPos());
            Vec3 flat = here.subtract(ship).multiply(1, 0, 1).normalize();
            state.hose = ship.add(flat.scale(1.04)).add(0, 1.7, 0).subtract(here);
        }
    }

    private void show(MachineEntity m, ItemStackRenderState to, MachineType.Role role) {
        to.clear();
        for (ItemStack s : m.in(role)) {
            if (!s.isEmpty()) {
                items.updateForTopItem(to, s, ItemDisplayContext.FIXED, m.getLevel(), null, (int) m.getBlockPos().asLong());
                return;
            }
        }
    }

    /** What a fluid looks like in a tank, 0xRRGGBB. */
    public static int colour(Fluid fluid) {
        return fluid == Fluids.WATER ? 0x3F76E4 : fluid == Fluids.LAVA ? 0xE8641B : SIFluids.COLOURS.getOrDefault(fluid, 0xB0B8C0);
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector out, CameraRenderState camera) {
        if (state.pose == null) {
            return;
        }
        int light = state.lightCoords;
        stack.pushPose();
        stack.translate(0.5, 0, 0.5);
        if (state.hose != null) {
            hose(stack, out, state.hose, light);
        }
        if (state.bubble > 0.2) {
            bubble(stack, out, state.bubble, state.time);
        }
        stack.rotateDegrees(Axis.YP, state.turn);
        if (state.tank) {
            liquid(stack, out, state.level, state.colour, light);
        }
        if (Math.abs(state.jolt) > 0.01) {
            stack.rotateDegrees(Axis.ZP, state.jolt * 0.5f);
        }
        if (!state.pose.rig().bones().isEmpty()) {
            RigDraw.submit(stack, out, state.pose, light);
            things(state, stack, out, light);
        }
        stack.popPose();
    }

    /** What is being worked on lies where the bone called "work" is, and what is done beside it. */
    private static void things(State state, PoseStack stack, SubmitNodeCollector out, int light) {
        Rig rig = state.pose.rig();
        for (int i = 0; i < rig.bones().size(); i++) {
            Rig.Bone b = rig.bones().get(i);
            if (!b.name().equals("work")) {
                continue;
            }
            RigPose p = state.pose;
            if (!state.in.isEmpty()) {
                stack.pushPose();
                stack.translate((b.pivot()[0] + p.get(i, 3)) / 16, (b.pivot()[1] + p.get(i, 4)) / 16, (b.pivot()[2] + p.get(i, 5)) / 16);
                stack.rotateDegrees(Axis.ZP, p.get(i, 2));
                stack.rotateDegrees(Axis.YP, p.get(i, 1));
                stack.rotateDegrees(Axis.XP, 90 + p.get(i, 0));
                stack.scale(0.42f * p.get(i, 6), 0.42f * p.get(i, 8), 0.42f * p.get(i, 7));
                state.in.submit(stack, out, light, OverlayTexture.NO_OVERLAY, 0);
                stack.popPose();
            } else if (!state.out.isEmpty()) {
                stack.pushPose();
                stack.translate(b.pivot()[0] / 16, b.pivot()[1] / 16, b.pivot()[2] / 16);
                stack.rotateDegrees(Axis.YP, 18);
                stack.rotateDegrees(Axis.XP, 90);
                stack.scale(0.42f, 0.42f, 0.42f);
                state.out.submit(stack, out, light, OverlayTexture.NO_OVERLAY, 0);
                stack.popPose();
            }
        }
    }

    private static void liquid(PoseStack stack, SubmitNodeCollector out, double level, int colour, int light) {
        if (level < 0.002) {
            return;
        }
        float a = 6.8f / 16, y0 = 2.02f / 16, y1 = (float) (2.02 + 11.9 * level) / 16;
        out.submitCustomGeometry(stack, RenderTypes.entityCutoutCull(SHEET), (entry, buffer) -> {
            int c = 0xFF000000 | colour;
            float u0 = LIQUID_U * U + 0.001f, u1 = (LIQUID_U + 14) * U, v0 = LIQUID_V * U + 0.001f, v1 = (LIQUID_V + 14 * (float) level + 0.5f) * U, v2 = (LIQUID_V + 14) * U;
            quad(entry, buffer, c, light, 0, 1, 0, -a, y1, -a, u0, v0, -a, y1, a, u0, v2, a, y1, a, u1, v2, a, y1, -a, u1, v0);
            quad(entry, buffer, c, light, 0, 0, 1, -a, y1, a, u0, v0, -a, y0, a, u0, v1, a, y0, a, u1, v1, a, y1, a, u1, v0);
            quad(entry, buffer, c, light, 0, 0, -1, a, y1, -a, u0, v0, a, y0, -a, u0, v1, -a, y0, -a, u1, v1, -a, y1, -a, u1, v0);
            quad(entry, buffer, c, light, 1, 0, 0, a, y1, a, u0, v0, a, y0, a, u0, v1, a, y0, -a, u1, v1, a, y1, -a, u1, v0);
            quad(entry, buffer, c, light, -1, 0, 0, -a, y1, -a, u0, v0, -a, y0, -a, u0, v1, -a, y0, a, u1, v1, -a, y1, a, u1, v0);
        });
    }

    /** From the reel to the ship, hanging through a little. */
    private static void hose(PoseStack stack, SubmitNodeCollector out, Vec3 to, int light) {
        Vec3 from = to.multiply(1, 0, 1).normalize().scale(0.52).add(0, 0.62, 0);
        int parts = 14;
        out.submitCustomGeometry(stack, RenderTypes.entityCutoutCull(SHEET), (entry, buffer) -> {
            Vec3 before = from;
            for (int i = 1; i <= parts; i++) {
                double t = i / (double) parts, sag = 4 * t * (1 - t) * 0.35;
                Vec3 next = from.lerp(to, t).add(0, -sag, 0);
                rod(entry, buffer, before, next, 0.055, light);
                before = next;
            }
        });
    }

    private static void rod(PoseStack.Pose entry, VertexConsumer buffer, Vec3 a, Vec3 b, double r, int light) {
        Vec3 along = b.subtract(a), side = along.cross(new Vec3(0, 1, 0)).normalize().scale(r), up = side.cross(along).normalize().scale(r);
        float u0 = (RUBBER_U + 1) * U, u1 = (RUBBER_U + 4) * U, v0 = (RUBBER_V + 1) * U, v1 = (RUBBER_V + 9) * U;
        Vec3[] ring = {side.add(up), up.subtract(side), side.add(up).scale(-1), side.subtract(up)};
        for (int k = 0; k < 4; k++) {
            Vec3 p = ring[k], q = ring[(k + 1) % 4], n = p.add(q).normalize(), a0 = a.add(p), a1 = a.add(q), b0 = b.add(p), b1 = b.add(q);
            quad(entry, buffer, -1, light, (float) n.x, (float) n.y, (float) n.z, (float) a0.x, (float) a0.y, (float) a0.z, u0, v0, (float) b0.x, (float) b0.y, (float) b0.z, u0, v1,
                    (float) b1.x, (float) b1.y, (float) b1.z, u1, v1, (float) a1.x, (float) a1.y, (float) a1.z, u1, v0);
        }
    }

    /** A skin of light around the air, brighter where a wave runs over it. */
    private static void bubble(PoseStack stack, SubmitNodeCollector out, double radius, double time) {
        out.submitCustomGeometry(stack, RenderTypes.lightning(), (entry, buffer) -> {
            int rows = 12, round = 24;
            for (int i = 0; i < rows; i++) {
                for (int k = 0; k < round; k++) {
                    for (int turn = 0; turn < 2; turn++) { // from outside and from inside
                        for (int c = 0; c < 4; c++) {
                            int j = turn == 0 ? c : 3 - c;
                            double lat = Math.PI * (i + (j == 1 || j == 2 ? 1 : 0)) / rows, lon = 2 * Math.PI * (k + (j > 1 ? 1 : 0)) / round;
                            double y = Math.cos(lat), flat = Math.sin(lat), x = flat * Math.sin(lon), z = flat * Math.cos(lon);
                            double wave = Math.pow(0.5 + 0.5 * Math.sin(y * 7 - time * 0.06 + Math.sin(lon * 3) * 0.6), 6);
                            double r = radius * (1 + 0.006 * Math.sin(time * 0.09 + lon * 4 + lat * 5));
                            buffer.addVertex(entry, (float) (x * r), (float) (0.6 + y * r), (float) (z * r)).setColor(0.45f, 0.8f, 1f, (float) (0.045 + 0.13 * wave));
                        }
                    }
                }
            }
        });
    }

    private static void quad(PoseStack.Pose entry, VertexConsumer buffer, int colour, int light, float nx, float ny, float nz, float... p) {
        for (int k = 0; k < 20; k += 5) {
            buffer.addVertex(entry, p[k], p[k + 1], p[k + 2]).setColor(colour).setUv(p[k + 3], p[k + 4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(entry, nx, ny, nz);
        }
    }
}
