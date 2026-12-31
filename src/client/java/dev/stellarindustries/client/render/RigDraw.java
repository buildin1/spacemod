package dev.stellarindustries.client.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.stellarindustries.core.anim.Rig;
import dev.stellarindustries.core.anim.RigPose;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Matrix4f;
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
        Rig rig = pose.rig();
        Matrix4f[] at = place(pose);
        out.submitCustomGeometry(stack, RenderTypes.entityCutoutCull(Identifier.parse(rig.texture())), (entry, buffer) -> write(rig, at, entry, buffer, light, overlay));
    }

    /** For tests: all the work for one model but handing it to the graphics card. */
    public static void measure(Identifier model) {
        RigPose pose = new RigPose(RigFile.get(model));
        for (Rig.Bone bone : pose.rig().bones()) {
            pose.turn(bone.name(), 5, 3, 1);
        }
        try (ByteBufferBuilder memory = ByteBufferBuilder.exactlySized(1 << 20)) {
            write(pose.rig(), place(pose), new PoseStack().last(), new BufferBuilder(memory, PrimitiveTopology.QUADS, DefaultVertexFormat.ENTITY), 0, OverlayTexture.NO_OVERLAY);
        }
    }

    private static void write(Rig rig, Matrix4f[] at, PoseStack.Pose entry, VertexConsumer buffer, int light, int overlay) {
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
                    vertex(entry, buffer, p, q[k + 3], q[k + 4], own, overlay, n);
                }
            }
        }
    }

    private static void vertex(PoseStack.Pose entry, VertexConsumer buffer, Vector3f p, float u, float v, int light, int overlay, Vector3f n) {
        buffer.addVertex(entry, p.x, p.y, p.z).setColor(-1).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(entry, n.x, n.y, n.z);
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
