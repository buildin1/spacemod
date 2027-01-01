package dev.stellarindustries.world;

import dev.stellarindustries.registry.SIBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/** One plate of a launch pad. Nine in a square carry a rocket. */
public final class LaunchPadBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 4, 16);
    /** How high the plates are, in blocks. */
    public static final double THICKNESS = 0.25;

    /** Whether the pad goes on to that side. Only its outer edge is painted. */
    private static final Map<Direction, BooleanProperty> SIDES = Map.of(Direction.NORTH, BlockStateProperties.NORTH, Direction.EAST, BlockStateProperties.EAST, Direction.SOUTH, BlockStateProperties.SOUTH, Direction.WEST, BlockStateProperties.WEST);

    public LaunchPadBlock(BlockBehaviour.Properties properties) {
        super(properties);
        BlockState s = defaultBlockState();
        for (BooleanProperty side : SIDES.values()) {
            s = s.setValue(side, false);
        }
        registerDefaultState(s);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        SIDES.values().forEach(builder::add);
    }

    public static BlockState with(boolean north, boolean east, boolean south, boolean west) {
        return SIBlocks.LAUNCH_PAD.defaultBlockState().setValue(BlockStateProperties.NORTH, north).setValue(BlockStateProperties.EAST, east).setValue(BlockStateProperties.SOUTH, south).setValue(BlockStateProperties.WEST, west);
    }

    /** A plate that knows which of its neighbours are there already. */
    public static BlockState joined(BlockGetter level, BlockPos pos) {
        BlockState s = SIBlocks.LAUNCH_PAD.defaultBlockState();
        for (Map.Entry<Direction, BooleanProperty> side : SIDES.entrySet()) {
            s = s.setValue(side.getValue(), level.getBlockState(pos.relative(side.getKey())).is(SIBlocks.LAUNCH_PAD));
        }
        return s;
    }

    /** Also when a command or a machine puts it there. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
        BlockState right = joined(level, pos);
        if (right != state) {
            level.setBlock(pos, right, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return joined(context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction to, BlockPos neighbour, BlockState there, RandomSource random) {
        BooleanProperty side = SIDES.get(to);
        return side == null ? state : state.setValue(side, there.is(SIBlocks.LAUNCH_PAD));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** The middle of a complete pad that this plate belongs to, or null. */
    public static @Nullable BlockPos centre(LevelReader level, BlockPos plate) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                BlockPos middle = plate.offset(x, 0, z);
                if (complete(level, middle)) {
                    return middle;
                }
            }
        }
        return null;
    }

    public static boolean complete(LevelReader level, BlockPos middle) {
        for (BlockPos p : BlockPos.betweenClosed(middle.offset(-1, 0, -1), middle.offset(1, 0, 1))) {
            if (!level.getBlockState(p).is(SIBlocks.LAUNCH_PAD)) {
                return false;
            }
        }
        return true;
    }
}
