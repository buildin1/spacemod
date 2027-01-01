package dev.stellarindustries.client.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.stellarindustries.core.anim.Rig;
import dev.stellarindustries.core.anim.RigPose;
import dev.stellarindustries.core.flight.Light;
import dev.stellarindustries.core.math.Vec;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/** Hands a rig in a pose to the game, as one batch for the whole model. */
public final class RigDraw {
    private RigDraw() {
    }

    /**
     * Draws with the origin of the model at the origin of the pose stack. Its lengths are pixels, so 16 of them are a block. Bones
     * whose name begins with "glow_" shine by themselves.
     */
    public static void submit(PoseStack stack, SubmitNodeCollector out, RigPose pose, int light) {
        submit(stack, out, pose, light, OverlayTexture.NO_OVERLAY);
    }

    /** @param overlay see {@link OverlayTexture}, red for something that was just hurt */
    public static void submit(PoseStack stack, SubmitNodeCollector out, RigPose pose, int light, int overlay) {
        submit(stack, out, pose, light, overlay, -1);
    }

    /** @param tint what all its colours are multiplied with */
    public static void submit(PoseStack stack, SubmitNodeCollector out, RigPose pose, int light, int overlay, int tint) {
        Rig rig = pose.rig();
        Matrix4f[] at = place(pose);
        out.submitCustomGeometry(stack, RenderTypes.entityCutoutCull(Identifier.parse(rig.texture())), (entry, buffer) -> write(rig, at, entry, buffer, light, overlay, tint));
    }

    /**
     * Light that changes from side to side and is worked out here, for ships in flight.
     *
     * @param share  0 near the ground, where things look as they do in the rest of the world, up to 1
     * @param light  the light of the world near the ground
     * @param turn   from the axes of the model to those of the world
     * @param origin where the origin of the model is, from the middle of the ship
     * @param shine  light of its own
     * @param hot    0..1, how much the lower end glows
     * @param solid  below 1 it is falling apart into pixels
     */
    public record Lit(Light by, double share, int light, Quaternionf turn, Vec origin, double shine, double hot, double solid) {
    }

    public static void submit(PoseStack stack, SubmitNodeCollector out, RigPose pose, Lit lit) {
        Rig rig = pose.rig();
        Matrix4f[] at = place(pose);
        out.submitCustomGeometry(stack, Kinds.ship(Identifier.parse(rig.texture())), (entry, buffer) -> write(rig, at, entry, buffer, lit));
    }

    private static void write(Rig rig, Matrix4f[] at, PoseStack.Pose entry, VertexConsumer buffer, Lit lit) {
        Vector3f p = new Vector3f(), n = new Vector3f(), g = new Vector3f();
        double[] c = new double[3];
        double k = lit.share;
        int block = LightCoordsUtil.block(lit.light), sky = LightCoordsUtil.sky(lit.light), full = LightCoordsUtil.pack(15, 15);
        int light = LightCoordsUtil.pack((int) Math.round(block + (15 - block) * k), (int) Math.round(sky + (15 - sky) * k)), alpha = (int) Math.round(255 * lit.solid);
        List<Rig.Bone> bones = rig.bones();
        for (int i = 0; i < bones.size(); i++) {
            if (at[i].m00() == 0 && at[i].m01() == 0 && at[i].m02() == 0) {
                continue;
            }
            boolean glows = bones.get(i).name().startsWith("glow_");
            for (float[] q : bones.get(i).quads()) {
                at[i].transformDirection(n.set(q[20], q[21], q[22])).normalize();
                lit.turn.transform(n);
                // the same two lamps that shine on everything else in the world
                double usual = Math.min(1, 0.4 + 0.6 * (Math.max(0, (0.2 * n.x + n.y - 0.7 * n.z) / 1.2369) + Math.max(0, (-0.2 * n.x + n.y + 0.7 * n.z) / 1.2369)));
                for (int v = 0; v < 20; v += 5) {
                    at[i].transformPosition(p.set(q[v], q[v + 1], q[v + 2]));
                    lit.turn.transform(g.set(p));
                    if (glows) {
                        c[0] = c[1] = c[2] = 1;
                    } else {
                        lit.by.on(c, n.x, n.y, n.z, g.x + lit.origin.x(), g.y + lit.origin.y(), g.z + lit.origin.z());
                        double heat = Math.clamp((4.6 - p.y) * 0.26, 0, 1);
                        heat *= heat * lit.hot;
                        for (int j = 0; j < 3; j++) {
                            c[j] = (usual * (1 - k) + c[j] * k) + lit.shine * (0.35 + 0.65 * k) + heat * (j == 0 ? 1.5 : j == 1 ? 0.42 : 0.08);
                        }
                    }
                    buffer.addVertex(entry, p.x, p.y, p.z).setColor(half(c[0]), half(c[1]), half(c[2]), alpha).setUv(q[v + 3], q[v + 4]).setLight(glows ? full : light);
                }
            }
        }
    }

    private static int half(double light) {
        return (int) Math.clamp(Math.round(light * 127.5), 0, 255);
    }

    /** For tests: all the work for one model but handing it to the graphics card. */
    public static void measure(Identifier model) {
        RigPose pose = new RigPose(RigFile.get(model));
        for (Rig.Bone bone : pose.rig().bones()) {
            pose.turn(bone.name(), 5, 3, 1);
        }
        try (ByteBufferBuilder memory = ByteBufferBuilder.exactlySized(1 << 20)) {
            write(pose.rig(), place(pose), new PoseStack().last(), new BufferBuilder(memory, PrimitiveTopology.QUADS, DefaultVertexFormat.ENTITY), 0, OverlayTexture.NO_OVERLAY, -1);
        }
    }

    private static void write(Rig rig, Matrix4f[] at, PoseStack.Pose entry, VertexConsumer buffer, int light, int overlay, int tint) {
        Vector3f p = new Vector3f(), n = new Vector3f();
        List<Rig.Bone> bones = rig.bones();
        for (int i = 0; i < bones.size(); i++) {
            if (at[i].m00() == 0 && at[i].m01() == 0 && at[i].m02() == 0) { // made as small as nothing: not there
                continue;
            }
            int own = bones.get(i).name().startsWith("glow_") ? LightCoordsUtil.pack(15, 15) : light;
            for (float[] q : bones.get(i).quads()) {
                at[i].transformDirection(n.set(q[20], q[21], q[22])).normalize();
                for (int k = 0; k < 20; k += 5) {
                    at[i].transformPosition(p.set(q[k], q[k + 1], q[k + 2]));
                    vertex(entry, buffer, p, q[k + 3], q[k + 4], own, overlay, n, tint);
                }
            }
        }
    }

    private static void vertex(PoseStack.Pose entry, VertexConsumer buffer, Vector3f p, float u, float v, int light, int overlay, Vector3f n, int tint) {
        buffer.addVertex(entry, p.x, p.y, p.z).setColor(tint).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(entry, n.x, n.y, n.z);
    }

    /** One matrix for each bone, from pixels of the model to blocks. */
    static Matrix4f[] place(RigPose pose) {
        List<Rig.Bone> bones = pose.rig().bones();
        Matrix4f[] at = new Matrix4f[bones.size()];
        for (int i = 0; i < at.length; i++) {
            Rig.Bone b = bones.get(i);
            Matrix4f m = b.parent() < 0 ? new Matrix4f().scaling(1 / 16f) : new Matrix4f(at[b.parent()]);
            m.translate(b.pivot()[0] + pose.get(i, 3), b.pivot()[1] + pose.get(i, 4), b.pivot()[2] + pose.get(i, 5));
            turn(m, b.turn()[0], b.turn()[1], b.turn()[2]);
            turn(m, pose.get(i, 0), pose.get(i, 1), pose.get(i, 2));
            m.scale(pose.get(i, 6), pose.get(i, 7), pose.get(i, 8));
            m.translate(-b.pivot()[0], -b.pivot()[1], -b.pivot()[2]);
            at[i] = m;
        }
        return at;
    }

    private static void turn(Matrix4f m, float x, float y, float z) {
        if (x != 0 || y != 0 || z != 0) {
            m.rotateZYX((float) Math.toRadians(z), (float) Math.toRadians(y), (float) Math.toRadians(x));
        }
    }
}
