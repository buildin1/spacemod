package dev.stellarindustries.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.core.world.Mark;
import dev.stellarindustries.world.Prints;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** Draws what is left in the dust: each mark is one flat picture just above the ground, with a dark hollow and a bright rim. */
public final class GroundMarks {
    private static final Identifier SHEET = StellarIndustries.id("textures/misc/prints.png");
    private static final float SIZE = 64;
    private static final int REACH = 5;
    private static final Map<Long, Patch> PATCHES = new HashMap<>();
    private static ClientLevel of;

    /** The marks of a chunk that can be seen, as corners: x y z u v, 20 numbers each, from the corner of the chunk; then light and depth. */
    private static final class Patch {
        long[] from;
        float[] corners = new float[0];
        int[] light = new int[0];
        int[] shade = new int[0];
        int n;
        long until;
    }

    private GroundMarks() {
    }

    public static void receive(Prints.Fresh fresh) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !level.getChunkSource().hasChunk(fresh.chunkX(), fresh.chunkZ())) {
            return;
        }
        LevelChunk chunk = level.getChunk(fresh.chunkX(), fresh.chunkZ());
        Prints.Marks marks = chunk.getAttached(Prints.TYPE);
        if (marks == null) {
            chunk.setAttached(Prints.TYPE, marks = new Prints.Marks(new long[0]));
        }
        marks.add(fresh.mark());
        Motes.print(level, fresh.chunkX() * 16 + Mark.x(fresh.mark()), Mark.y(fresh.mark()), fresh.chunkZ() * 16 + Mark.z(fresh.mark()), Mark.kind(fresh.mark()), Mark.turn(fresh.mark()), fresh.hard());
    }

    public static void submit(LevelSubmitContext context) {
        Minecraft game = Minecraft.getInstance();
        ClientLevel level = game.level;
        if (level != of) {
            of = level;
            PATCHES.clear();
        }
        if (level == null) {
            return;
        }
        Vec3 camera = context.levelState().cameraRenderState.pos;
        int cx = (int) Math.floor(camera.x) >> 4, cz = (int) Math.floor(camera.z) >> 4;
        long now = level.getGameTime();
        for (int i = -REACH; i <= REACH; i++) {
            for (int k = -REACH; k <= REACH; k++) {
                if (i * i + k * k > REACH * REACH + 1 || !level.getChunkSource().hasChunk(cx + i, cz + k)) {
                    continue;
                }
                LevelChunk chunk = level.getChunk(cx + i, cz + k);
                Prints.Marks marks = chunk.getAttached(Prints.TYPE);
                if (marks == null || marks.all().length == 0) {
                    continue;
                }
                Patch p = PATCHES.computeIfAbsent((long) (cx + i) << 32 | cz + k & 0xFFFFFFFFL, x -> new Patch());
                if (p.from != marks.all() || now >= p.until || now < p.until - 100) {
                    build(level, p, marks.all(), (cx + i) * 16, (cz + k) * 16);
                    p.until = now + 20 + (i * 7 + k * 3 & 15); // the ground may have been dug away since, or a lamp put up
                }
                if (p.n == 0) {
                    continue;
                }
                PoseStack stack = context.poseStack();
                stack.pushPose();
                stack.translate((cx + i) * 16 - camera.x, -camera.y, (cz + k) * 16 - camera.z);
                context.submitNodeCollector().submitCustomGeometry(stack, RenderTypes.entityTranslucentCull(SHEET), (entry, buffer) -> write(p, entry, buffer));
                stack.popPose();
            }
        }
        if (PATCHES.size() > 300) {
            for (Iterator<Patch> it = PATCHES.values().iterator(); it.hasNext(); ) {
                if (it.next().until < now - 200) {
                    it.remove();
                }
            }
        }
    }

    private static void write(Patch p, PoseStack.Pose entry, VertexConsumer buffer) {
        float[] c = p.corners;
        for (int i = 0; i < p.n; i++) {
            for (int j = i * 20; j < i * 20 + 20; j += 5) {
                buffer.addVertex(entry, c[j], c[j + 1], c[j + 2]).setColor(p.shade[i]).setUv(c[j + 3], c[j + 4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(p.light[i]).setNormal(entry, 0, 1, 0);
            }
        }
    }

    private static void build(ClientLevel level, Patch p, long[] all, int x0, int z0) {
        p.from = all;
        p.n = 0;
        if (p.corners.length < all.length * 20) {
            p.corners = new float[all.length * 24 + 80];
            p.light = new int[p.corners.length / 20];
            p.shade = new int[p.corners.length / 20];
        }
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int m = 0; m < all.length; m++) {
            long mark = all[m];
            double x = Mark.x(mark), y = Mark.y(mark), z = Mark.z(mark);
            if (!Prints.keeps(level, at, x0 + x, y, z0 + z)) {
                continue;
            }
            Mark.Kind kind = Mark.kind(mark);
            p.light[p.n] = LightCoordsUtil.getLightCoords(level, at);
            p.shade[p.n] = 0x00FFFFFF | (Mark.deep(mark) == 0 ? 120 : Mark.deep(mark) == 1 ? 190 : 255) << 24;
            double a = Math.toRadians(Mark.turn(mark)), s = Math.sin(a), c = Math.cos(a), w = kind.wide / 32.0, l = kind.longways / 32.0;
            float high = (float) y + 0.004f + (m & 15) * 0.0006f; // where two lie on each other, the later one wins
            int i = p.n++ * 20;
            for (int k = 0; k < 4; k++) { // the picture stands upright on the sheet with the toes on top
                double right = k == 0 || k == 1 ? -w : w, on = k == 0 || k == 3 ? l : -l;
                p.corners[i++] = (float) (x - s * on - c * right);
                p.corners[i++] = high;
                p.corners[i++] = (float) (z + c * on - s * right);
                p.corners[i++] = (kind.u + (k == 0 || k == 1 ? 0 : kind.wide)) / SIZE;
                p.corners[i++] = (kind.v + (k == 0 || k == 3 ? 0 : kind.longways)) / SIZE;
            }
        }
    }
}
