package dev.stellarindustries.machine;

import com.mojang.serialization.MapCodec;
import dev.stellarindustries.registry.SIMachines;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorageUtil;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** The block of every machine. */
public final class MachineBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

    private final MachineType machine;
    private final VoxelShape shape;

    /** @param height in pixels, 16 for a whole block */
    public MachineBlock(MachineType machine, int height, BlockBehaviour.Properties properties) {
        super(properties);
        this.machine = machine;
        shape = Block.box(0, 0, 0, 16, height, 16);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public MachineType machine() {
        return machine;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof MachineEntity m) {
            Storage<FluidVariant> tanks = m.fluids(null);
            if (tanks != null && FluidStorageUtil.interactWithFluidStorage(tanks, player, hand)) {
                return InteractionResult.SUCCESS;
            }
            if (!machine.window && m.getContainerSize() > 0 && HandPress.give(m, player, stack)) {
                return InteractionResult.SUCCESS;
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof MachineEntity m)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            if (machine.window) {
                player.openMenu(m);
            } else if (m.getContainerSize() > 0) {
                HandPress.crank(m, player);
            } else if (!m.tanks.isEmpty()) {
                Tank t = m.tanks.getFirst();
                player.sendOverlayMessage(t.amount == 0 ? Component.translatable("gui.stellar_industries.empty")
                        : Component.translatable("gui.stellar_industries.tank", SIMachines.name(t.fluid()), t.level(), t.size()));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        Containers.updateNeighboursAfterDestroy(state, level, pos);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        if (level.getBlockEntity(pos) instanceof MachineEntity m && m.getContainerSize() == 0) { // tank or battery
            double full = !m.tanks.isEmpty() ? m.tanks.getFirst().level() / (double) m.tanks.getFirst().size() : m.power.capacity() > 0 ? m.power.stored() / (double) m.power.capacity() : 0;
            return full <= 0 ? 0 : 1 + (int) (full * 14);
        }
        return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MachineEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level instanceof ServerLevel server ? createTickerHelper(type, SIMachines.ENTITY, (l, pos, s, m) -> m.serverTick(server))
                : createTickerHelper(type, SIMachines.ENTITY, (l, pos, s, m) -> MachineEntity.clientTick.accept(m));
    }
}
