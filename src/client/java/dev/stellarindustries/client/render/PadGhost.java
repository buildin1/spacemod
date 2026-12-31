package dev.stellarindustries.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.stellarindustries.registry.SIBlocks;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** With a plate in the hand one sees where the other eight have to go. */
public final class PadGhost {
    private static @Nullable BlockPos middle;
    private static int told = -1;

    private PadGhost() {
    }

    private static boolean plate(Level level, BlockPos p) {
        return level.getBlockState(p).is(SIBlocks.LAUNCH_PAD);
    }

    public static void tick(Minecraft game) {
        middle = null;
        if (game.level == null || game.player == null || !game.player.isHolding(SIBlocks.LAUNCH_PAD.asItem()) || !(game.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            told = -1;
            return;
        }
        BlockPos at = plate(game.level, hit.getBlockPos()) ? hit.getBlockPos() : hit.getBlockPos().relative(hit.getDirection());
        int most = -1;
        for (int[] d : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
            BlockPos m = at.offset(d[0], 0, d[1]);
            int n = 0;
            for (BlockPos p : BlockPos.betweenClosed(m.offset(-1, 0, -1), m.offset(1, 0, 1))) {
                n += plate(game.level, p) ? 1 : game.level.getBlockState(p).canBeReplaced() ? 0 : -3;
            }
            if (n > most) {
                most = n;
                middle = m;
            }
        }
        if (most != told && middle != null) {
            told = most;
            game.player.sendOverlayMessage(Component.translatable("gui.stellar_industries.pad", most));
        }
    }

    public static void submit(LevelSubmitContext context) {
        Minecraft game = Minecraft.getInstance();
        BlockPos m = middle;
        if (m == null || game.level == null) {
            return;
        }
        Vec3 camera = context.levelState().cameraRenderState.pos;
        PoseStack stack = context.poseStack();
        float glow = 0.2f + 0.08f * (float) Math.sin(net.minecraft.util.Util.getMillis() * 0.004);
        for (BlockPos p : BlockPos.betweenClosed(m.offset(-1, 0, -1), m.offset(1, 0, 1))) {
            if (plate(game.level, p)) {
                continue;
            }
            boolean free = game.level.getBlockState(p).canBeReplaced();
            stack.pushPose();
            stack.translate(p.getX() - camera.x, p.getY() - camera.y, p.getZ() - camera.z);
            context.submitNodeCollector().submitCustomGeometry(stack, RenderTypes.lightning(), (entry, buffer) -> cube(entry, buffer, 0.06f, 0.01f, 0.06f, 0.94f, 0.25f, 0.94f, free ? 0.3f : 1, free ? 0.8f : 0.3f, free ? 1 : 0.2f, glow));
            stack.popPose();
        }
    }

    private static void cube(PoseStack.Pose e, VertexConsumer b, float x0, float y0, float z0, float x1, float y1, float z1, float r, float g, float bl, float a) {
        float[][] f = {{x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0}, {x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1}, {x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0},
                {x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0}, {x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1}};
        for (float[] q : f) {
            for (int k = 0; k < 12; k += 3) {
                b.addVertex(e, q[k], q[k + 1], q[k + 2]).setColor(r, g, bl, a);
            }
        }
    }
}
