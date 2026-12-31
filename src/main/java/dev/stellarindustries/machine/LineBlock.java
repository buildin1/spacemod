package dev.stellarindustries.machine;

import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** A piece of wire or pipe. It has no memory of its own: what flows is the business of the whole line, see {@link Lines}. */
public final class LineBlock extends PipeBlock {
    public enum Kind {
        POWER, FLUID
    }

    private final Kind kind;

    /** @param size how thick, in pixels */
    public LineBlock(Kind kind, float size, BlockBehaviour.Properties properties) {
        super(size, properties);
        this.kind = kind;
        BlockState plain = stateDefinition.any();
        for (Direction d : Direction.values()) {
            plain = plain.setValue(PROPERTY_BY_DIRECTION.get(d), false);
        }
        registerDefaultState(plain);
    }

    public Kind kind() {
        return kind;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN);
    }

    private boolean joins(LevelReader level, BlockPos next, Direction side) {
        BlockState state = level.getBlockState(next);
        if (state.getBlock() instanceof LineBlock line) {
            return line.kind == kind;
        }
        if (state.getBlock() instanceof MachineBlock block) {
            MachineType m = block.machine();
            return kind == Kind.POWER ? m.powerIn + m.powerOut > 0 : !m.tanks.isEmpty();
        }
        if (state.isAir() || !(level instanceof Level l)) {
            return false;
        }
        return kind == Kind.POWER ? Power.SIDED.find(l, next, side) != null : FluidStorage.SIDED.find(l, next, side) != null;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        for (Direction d : Direction.values()) {
            state = state.setValue(PROPERTY_BY_DIRECTION.get(d), joins(context.getLevel(), context.getClickedPos().relative(d), d.getOpposite()));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction to, BlockPos next, BlockState nextState, RandomSource random) {
        if (level instanceof ServerLevel server) {
            Lines.of(server).changed(pos);
        }
        return state.setValue(PROPERTY_BY_DIRECTION.get(to), joins(level, next, to.getOpposite()));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean movedByPiston) {
        if (level instanceof ServerLevel server && !old.is(this)) {
            Lines.of(server).changed(pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        Lines.of(level).changed(pos);
    }
}
