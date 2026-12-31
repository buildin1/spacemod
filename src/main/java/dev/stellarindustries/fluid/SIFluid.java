package dev.stellarindustries.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

import java.util.function.Supplier;

/** A liquid that lies about in the world. */
public final class SIFluid extends FlowingFluid {
    private final Supplier<Block> block;
    private final int thickness;

    /** @param thickness ticks for each step it flows, 5 like water, 30 like lava */
    public SIFluid(Supplier<Block> block, int thickness, Fluid.Properties properties) {
        super(properties);
        this.block = block;
        this.thickness = thickness;
    }

    @Override
    protected boolean canConvertToSource(ServerLevel level) {
        return false; // oil does not multiply
    }

    @Override
    public double getFlowScale(Level level) {
        return 0.06 / thickness;
    }

    @Override
    protected int getSlopeFindDistance(LevelReader level) {
        return thickness > 10 ? 2 : 4;
    }

    @Override
    protected int getDropOff(LevelReader level) {
        return thickness > 10 ? 2 : 1;
    }

    @Override
    public int getTickDelay(LevelReader level) {
        return thickness;
    }

    @Override
    protected BlockState createLegacyBlock(FluidState state) {
        return block.get().defaultBlockState().setValue(LiquidBlock.LEVEL, getLegacyLevel(state));
    }

    @Override
    protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, FluidState other, Direction direction) {
        return direction == Direction.DOWN && !other.is(this);
    }
}
