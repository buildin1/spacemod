package dev.stellarindustries.world;

import dev.stellarindustries.registry.SIBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** One plate of a launch pad. Nine in a square carry a rocket. */
public final class LaunchPadBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 4, 16);
    /** How high the plates are, in blocks. */
    public static final double THICKNESS = 0.25;

    public LaunchPadBlock(BlockBehaviour.Properties properties) {
        super(properties);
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
