package dev.stellarindustries.client.fall;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.stellarindustries.client.render.Kinds;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.core.math.Vec;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** The body of somebody who falls: how it lies in the air, how red and how black it is, and how it goes to pieces. */
public final class FallBody {
    /** @param flow where the air goes past them, which takes the ashes with it */
    private record Look(Quaternionf turn, float glow, float burnt, float ash, Vector3f flow, double time) {
    }

    private static final RenderStateDataKey<Look> LOOK = RenderStateDataKey.create(() -> "stellar_industries fall");

    private FallBody() {
    }

    public static void extract(Player p, AvatarRenderState state, float partial) {
        Falling f = Falling.of(p);
        if (f == null || f.landed(partial) >= 0) {
            state.setData(LOOK, null);
            return;
        }
        Vec way = f.way(partial);
        Look look = new Look(f.turn(partial), f.glow(partial), f.burnt(partial), f.ash(partial), new Vector3f((float) -way.x(), (float) -way.y(), (float) -way.z()), f.time(partial));
        state.setData(LOOK, look);
        state.walkAnimationSpeed = 0;
        state.hasRedOverlay = false;
        if (f.fall().stage().ordinal() < 2) { // they look where the wind lets them
            state.yRot = state.xRot = 0;
        }
        if (look.glow > 0.02) {
            state.lightCoords = LightCoordsUtil.pack(15, 15);
        }
        if (look.burnt > 0.3) { // nothing of what they wear is to be seen any more
            state.headEquipment = state.chestEquipment = state.legsEquipment = state.feetEquipment = ItemStack.EMPTY;
            state.headItem.clear();
        }
        if (look.ash > 0) {
            state.isInvisible = state.isInvisibleToPlayer = true; // small cubes take the place of the body
        }
    }

    public static void turnWhole(AvatarRenderState state, PoseStack stack, float bodyRot) {
        Look look = state.getData(LOOK);
        if (look != null) {
            stack.rotateDegrees(Axis.YP, bodyRot - 180);
            stack.translate(0, Falling.MIDDLE, 0);
            stack.mulPose(new Matrix4f().rotation(look.turn));
            stack.translate(0, -Falling.MIDDLE, 0);
        }
    }

    /** What the colours of the skin and of the suit are multiplied with. */
    public static int tint(LivingEntityRenderState state, int usual) {
        Look look = state instanceof AvatarRenderState a ? a.getData(LOOK) : null;
        if (look == null || look.glow <= 0.01 && look.burnt <= 0.01) {
            return usual;
        }
        double pulse = 0.92 + 0.08 * Math.sin(look.time * 11), g = look.glow * pulse, b = look.burnt;
        double red = Ease.lerp(1, 0.16, b), green = Ease.lerp(Ease.lerp(1, 0.36, g), 0.13, b), blue = Ease.lerp(Ease.lerp(1, 0.13, g), 0.12, b);
        return ARGB.multiply(usual, ARGB.color(255, (int) (255 * red), (int) (255 * green), (int) (255 * blue)));
    }

    // ---- ashes ---------------------------------------------------------------------------------------------------

    /** One small cube of a burnt body, in pixels of the part it belongs to. */
    private record Crumb(int part, float x, float y, float z, float when, float a, float b, float c) {
    }

    /** From the hands and the feet to the heart, and the head last of all. */
    private static final List<Crumb> CRUMBS = crumbs();

    private static List<Crumb> crumbs() {
        java.util.Random r = new java.util.Random(7);
        List<Crumb> all = new ArrayList<>();
        // x0, y0, z0, size, and y at which it begins and ends to fall apart
        float[][] boxes = {{-4, -8, -4, 8, 8, 8, .62f, .96f}, {-4, 0, -2, 8, 12, 4, .44f, .86f}, {-3, -2, -2, 4, 12, 4, 0, .5f}, {-1, -2, -2, 4, 12, 4, .05f, .55f}, {-2, 0, -2, 4, 12, 4, .02f, .56f}, {-2, 0, -2, 4, 12, 4, 0, .5f}};
        for (int part = 0; part < boxes.length; part++) {
            float[] b = boxes[part];
            for (float x = 1; x < b[3]; x += 2) {
                for (float y = 1; y < b[4]; y += 2) {
                    for (float z = 1; z < b[5]; z += 2) {
                        if (part == 0 && x > 2 && x < 6 && y > 2 && y < 6 && z > 2 && z < 6) {
                            continue; // nobody sees the inside
                        }
                        float low = 1 - y / b[4], from = part == 0 ? 1 - low : low; // what is lowest goes first, but the head goes from its top
                        all.add(new Crumb(part, b[0] + x, b[1] + y, b[2] + z, Math.clamp(b[6] + (b[7] - b[6]) * from + (r.nextFloat() - 0.5f) * 0.14f, 0.005f, 0.97f), r.nextFloat(), r.nextFloat(), r.nextFloat()));
                    }
                }
            }
        }
        return all;
    }

    /** What is left while it is being blown away. */
    public static final class Ashes extends RenderLayer<AvatarRenderState, PlayerModel> {
        public Ashes(RenderLayerParent<AvatarRenderState, PlayerModel> renderer) {
            super(renderer);
        }

        @Override
        public void submit(PoseStack stack, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
            Look look = state.getData(LOOK);
            if (look == null || look.ash <= 0) {
                return;
            }
            PlayerModel m = getParentModel();
            ModelPart[] parts = {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
            Matrix4f[] at = new Matrix4f[parts.length];
            for (int i = 0; i < parts.length; i++) {
                PoseStack s = new PoseStack();
                s.mulPose(new Matrix4f(stack.last().pose()));
                parts[i].translateAndRotate(s);
                at[i] = new Matrix4f(s.last().pose());
            }
            out.submitCustomGeometry(new PoseStack(), Kinds.CUBES, (entry, buffer) -> write(look, at, entry, buffer, false));
            out.submitCustomGeometry(new PoseStack(), Kinds.GLOW, (entry, buffer) -> write(look, at, entry, buffer, true));
        }
    }

    private static void write(Look look, Matrix4f[] at, PoseStack.Pose entry, VertexConsumer buffer, boolean bright) {
        double all = look.ash * 1.55; // the last ones need time to fly away too
        Vector3f p = new Vector3f();
        for (Crumb c : CRUMBS) {
            double gone = all - c.when;
            p.set(c.x / 16, c.y / 16, c.z / 16);
            at[c.part].transformPosition(p);
            double size = 2.06 / 16, turned = 0;
            if (gone > 0) { // in pixels, upwards, each a little different, until there is nothing of it
                double far = gone * gone * 34 * (0.55 + 0.9 * c.a) + gone * 1.5, aside = gone * 2.6;
                p.add((float) (look.flow.x * far + (c.b - 0.5) * aside + 0.25 * gone * Math.sin(look.time * 9 + c.a * 9)), (float) (look.flow.y * far + (c.c - 0.5) * aside + gone * gone * 5), (float) (look.flow.z * far + (c.a - 0.5) * aside));
                size *= Math.max(0, 1 - gone / (0.42 + 0.25 * c.b));
                turned = gone * (c.b - 0.5) * 16;
            }
            if (size < 0.004) {
                continue;
            }
            double near = Math.max(0, 1 - Math.abs(gone + 0.015) / 0.075), ember = near * (0.75 + 0.25 * Math.sin(look.time * 23 + c.a * 20)), grey = 0.07 + 0.10 * c.c + (gone > 0 ? Math.min(0.30, gone * 1.2) : 0);
            if (bright) {
                if (ember > 0.04) {
                    cube(entry, buffer, p, size * 1.12, turned, ember, ember * 0.42, ember * 0.08, 0.95, false);
                }
            } else {
                cube(entry, buffer, p, size, turned, grey + 0.5 * ember, grey + 0.14 * ember, grey, 1, true);
            }
        }
    }

    private static void cube(PoseStack.Pose entry, VertexConsumer buffer, Vector3f at, double size, double turned, double r, double g, double b, double solid, boolean shaded) {
        Matrix4f q = new Matrix4f().rotationYXZ((float) turned, (float) (turned * 0.7), (float) (turned * 0.4));
        float h = (float) size / 2;
        Vector3f n = new Vector3f(), u = new Vector3f(), w = new Vector3f();
        for (int axis = 0; axis < 3; axis++) {
            q.getColumn(axis, n4).xyz(n);
            q.getColumn((axis + 1) % 3, n4).xyz(u);
            q.getColumn((axis + 2) % 3, n4).xyz(w);
            float d = n.dot(at), sign = d > 0 ? -1 : 1;
            if (Math.abs(d) <= h) {
                continue;
            }
            double k = shaded ? 0.78 + 0.30 * n.y * sign + 0.08 * n.x * sign : 1;
            for (int c = 0; c < 4; c++) {
                float a = (c == 0 || c == 3 ? -h : h), e = (c < 2 ? -h : h) * sign;
                buffer.addVertex(entry, at.x + n.x * h * sign + u.x * a + w.x * e, at.y + n.y * h * sign + u.y * a + w.y * e, at.z + n.z * h * sign + u.z * a + w.z * e)
                        .setColor((float) Math.min(1, r * k), (float) Math.min(1, g * k), (float) Math.min(1, b * k), (float) solid);
            }
        }
    }

    private static final org.joml.Vector4f n4 = new org.joml.Vector4f();
}
