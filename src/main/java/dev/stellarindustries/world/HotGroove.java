package dev.stellarindustries.world;

import dev.stellarindustries.boss.Boss;
import dev.stellarindustries.registry.SIBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What the drills of a boss leave in the ground. It glows until the fight is over, and then it is dust again. */
public final class HotGroove extends Block {
    private static final int LOOK = 60;

    public HotGroove(Properties properties) {
        super(properties);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        level.scheduleTick(pos, this, LOOK);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getEntitiesOfClass(Boss.class, AABB.ofSize(Vec3.atCenterOf(pos), 60, 30, 60), b -> b.isAlive() && b.awake()).isEmpty()) {
            level.setBlockAndUpdate(pos, SIBlocks.MOON_DUST.defaultBlockState());
        } else {
            level.scheduleTick(pos, this, LOOK + random.nextInt(20));
        }
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity who) {
        if (level instanceof ServerLevel server && who instanceof LivingEntity && !(who instanceof Boss) && !who.isSteppingCarefully()) {
            who.hurtServer(server, level.damageSources().hotFloor(), 2);
        }
        super.stepOn(level, pos, state, who);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(6) == 0) {
            level.addParticle(ParticleTypes.LAVA, pos.getX() + random.nextDouble(), pos.getY() + 1, pos.getZ() + random.nextDouble(), 0, 0, 0);
        }
    }
}
