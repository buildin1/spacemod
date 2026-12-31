package dev.stellarindustries.world;

import dev.stellarindustries.registry.SIBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** The thin roof over a hollow. A person can walk on it; a hard landing or something heavy breaks a whole piece of it. */
public final class CrumblingRock extends Block {
    public CrumblingRock(Properties properties) {
        super(properties);
    }

    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity who, double distance) {
        super.fallOn(level, state, pos, who, distance);
        if (level instanceof ServerLevel server && distance > 5) {
            crash(server, pos, 2.3);
        }
    }

    /** Breaks what is within some blocks, and lets part of it fall as whole blocks. @return how many blocks broke */
    public static int crash(ServerLevel level, BlockPos middle, double radius) {
        int broken = 0, r = (int) Math.ceil(radius);
        for (BlockPos p : BlockPos.betweenClosed(middle.offset(-r, -3, -r), middle.offset(r, 2, r))) {
            double dx = p.getX() - middle.getX(), dz = p.getZ() - middle.getZ();
            if (dx * dx + dz * dz > radius * radius || !level.getBlockState(p).is(SIBlocks.CRUMBLING_ROCK)) {
                continue;
            }
            BlockState was = level.getBlockState(p);
            if (broken % 5 == 0 && level.getBlockState(p.below()).isAir()) {
                FallingBlockEntity.fall(level, p.immutable(), was).disableDrop();
            } else {
                level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
                if (broken % 3 == 0) {
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, was), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, 0.4, 0.3, 0.4, 0.05);
                }
            }
            broken++;
        }
        if (broken > 0) {
            level.playSound(null, middle, SoundEvents.DEEPSLATE.breakSound().orElseThrow().value(), SoundSource.BLOCKS, 1.4f, 0.6f);
        }
        return broken;
    }
}
