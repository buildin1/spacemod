package dev.stellarindustries.client.life;

import dev.stellarindustries.life.Gear;
import dev.stellarindustries.life.Trait;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The lamps on a helmet. Where they shine, an invisible light stands in the air of this computer's picture of the world and moves
 * along. Nobody else has it, and the server never hears of it.
 */
public final class Lamp {
    private static final Map<BlockPos, BlockState> PUT = new HashMap<>();
    private static ClientLevel in;
    private static int age;

    private Lamp() {
    }

    public static void tick(Minecraft game) {
        ClientLevel level = game.level;
        if (level != in) {
            PUT.clear();
            in = level;
        }
        if (level == null || ++age % 2 != 0) {
            return;
        }
        List<BlockPos> want = new ArrayList<>();
        for (Player p : level.players()) {
            if (Gear.of(p).has(Trait.LAMP) && !p.isSpectator() && p.isAlive()) {
                Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
                HitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(11)), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p));
                double far = hit.getType() == HitResult.Type.MISS ? 11 : hit.getLocation().distanceTo(eye) - 0.6;
                add(want, level, BlockPos.containing(eye));
                add(want, level, BlockPos.containing(eye.add(look.scale(Math.max(0, far)))));
                if (far > 6) {
                    add(want, level, BlockPos.containing(eye.add(look.scale(far / 2))));
                }
            }
        }
        PUT.entrySet().removeIf(e -> {
            if (want.contains(e.getKey())) {
                return false;
            }
            if (level.getBlockState(e.getKey()).is(Blocks.LIGHT)) {
                level.setBlock(e.getKey(), e.getValue(), Block.UPDATE_CLIENTS);
            }
            return true;
        });
        for (BlockPos at : want) {
            if (!PUT.containsKey(at)) {
                PUT.put(at, level.getBlockState(at));
                level.setBlock(at, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 14), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static void add(List<BlockPos> to, ClientLevel level, BlockPos at) {
        if (!to.contains(at) && (PUT.containsKey(at) || level.getBlockState(at).isAir())) {
            to.add(at);
        }
    }
}
