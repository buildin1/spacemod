package dev.stellarindustries.air;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.registry.SIBlocks;
import dev.stellarindustries.registry.SISounds;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/**
 * A door that closes tightly. A ring of frame blocks with one controller in it gets a door in two halves, which open for whoever comes
 * near and close behind them. A redstone signal at the controller keeps them shut. Two of these with a small room between let one
 * through without losing any air.
 */
public final class Airlock {
    public static final int LARGEST = 5;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final BlockEntityType<Entity> ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, StellarIndustries.id("airlock"),
            FabricBlockEntityTypeBuilder.<Entity>create(Entity::new, SIBlocks.AIRLOCK_CONTROLLER).build());

    private Airlock() {
    }

    public static void init() {
    }

    public static boolean isOpen(BlockState state) {
        return state.is(SIBlocks.AIRLOCK_DOOR) && state.getValue(OPEN);
    }

    /** One piece of the door. The halves are drawn by the controller, so this has no picture of its own. */
    public static final class Door extends Block {
        public Door(BlockBehaviour.Properties properties) {
            super(properties);
            registerDefaultState(defaultBlockState().setValue(OPEN, false).setValue(AXIS, Direction.Axis.X));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(OPEN, AXIS);
        }

        @Override
        protected RenderShape getRenderShape(BlockState state) {
            return RenderShape.INVISIBLE;
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return state.getValue(OPEN) ? Shapes.empty() : state.getValue(AXIS) == Direction.Axis.X ? box(0, 0, 5, 16, 16, 11) : box(5, 0, 0, 11, 16, 16);
        }
    }

    public static final class Controller extends BaseEntityBlock {
        public Controller(BlockBehaviour.Properties properties) {
            super(properties);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new Entity(pos, state);
        }

        @Override
        public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            return createTickerHelper(type, ENTITY, (l, pos, s, e) -> e.tick());
        }

        @Override
        protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved) {
            super.affectNeighborsAfterRemoval(state, level, pos, moved);
            for (Direction d : Direction.values()) {
                clear(level, pos.relative(d));
            }
        }
    }

    /** Takes a door away that has lost its frame. */
    private static void clear(ServerLevel level, BlockPos from) {
        ArrayDeque<BlockPos> open = new ArrayDeque<>(Set.of(from));
        while (!open.isEmpty()) {
            BlockPos p = open.poll();
            if (level.getBlockState(p).is(SIBlocks.AIRLOCK_DOOR)) {
                level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
                for (Direction d : Direction.values()) {
                    open.add(p.relative(d));
                }
            }
        }
    }

    public static final class Entity extends BlockEntity {
        /** The hole in the ring, from the lower corner to the upper one, or null when the ring is not whole. */
        private @Nullable BlockPos low, high;
        private Direction.Axis axis = Direction.Axis.X;
        private boolean open;
        private int age, wait;
        /** Client: how far the halves have moved apart, now and a tick ago. */
        public double apart, apartBefore;

        public Entity(BlockPos pos, BlockState state) {
            super(ENTITY, pos, state);
        }

        public @Nullable BlockPos low() {
            return low;
        }

        public @Nullable BlockPos high() {
            return high;
        }

        public Direction.Axis axis() {
            return axis;
        }

        public boolean open() {
            return open;
        }

        private void tick() {
            if (!(level instanceof ServerLevel server)) {
                apartBefore = apart;
                apart = Math.clamp(apart + (open ? 0.14 : -0.12), 0, 1);
                return;
            }
            if (age++ % 5 != 0) {
                return;
            }
            if (!find(server)) {
                if (low != null) {
                    BlockPos was = low;
                    low = high = null;
                    open = false;
                    clear(server, was);
                    say(server);
                }
                return;
            }
            AABB near = AABB.encapsulatingFullBlocks(low, high), hole = near.inflate(axis == Direction.Axis.X ? 0 : 0.9, 0, axis == Direction.Axis.X ? 0.9 : 0);
            boolean inside = !server.getEntitiesOfClass(LivingEntity.class, hole, LivingEntity::isAlive).isEmpty();
            boolean wanted = !server.hasNeighborSignal(worldPosition) && !server.getEntitiesOfClass(net.minecraft.world.entity.player.Player.class, near.inflate(1.7, 0.5, 1.7), p -> !p.isSpectator()).isEmpty();
            wait = wanted || inside && open ? 2 : Math.max(0, wait - 1);
            boolean now = wait > 0;
            BlockState piece = SIBlocks.AIRLOCK_DOOR.defaultBlockState().setValue(OPEN, now).setValue(AXIS, axis);
            boolean changed = now != open;
            for (BlockPos p : BlockPos.betweenClosed(low, high)) {
                if (server.getBlockState(p) != piece) {
                    server.setBlock(p, piece, Block.UPDATE_CLIENTS);
                    changed = true;
                }
            }
            if (changed) {
                if (now != open) {
                    server.playSound(null, worldPosition, SISounds.HISS, SoundSource.BLOCKS, 0.5f, now ? 1 : 1.25f);
                    server.playSound(null, worldPosition, now ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.4f, now ? 1.5f : 1.3f);
                }
                open = now;
                BlockPos.betweenClosed(low, high).forEach(p -> Air.of(server).changed(p.immutable()));
                say(server);
            }
        }

        private void say(ServerLevel server) {
            setChanged();
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        /** Looks for a hole with frame all around it, next to the controller. */
        private boolean find(ServerLevel server) {
            for (Direction.Axis a : new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Z}) {
                Direction side = a == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
                for (Direction d : new Direction[]{Direction.UP, Direction.DOWN, side, side.getOpposite()}) {
                    if (ring(server, worldPosition.relative(d), a, side)) {
                        return true;
                    }
                }
            }
            return false;
        }

        private static boolean free(ServerLevel server, BlockPos p) {
            BlockState s = server.getBlockState(p);
            return s.isAir() || s.is(SIBlocks.AIRLOCK_DOOR);
        }

        private boolean ring(ServerLevel server, BlockPos start, Direction.Axis a, Direction side) {
            if (!free(server, start)) {
                return false;
            }
            Set<BlockPos> hole = new HashSet<>(Set.of(start));
            ArrayDeque<BlockPos> left = new ArrayDeque<>(hole);
            BlockPos lo = start, hi = start;
            while (!left.isEmpty()) {
                BlockPos p = left.poll();
                lo = BlockPos.min(lo, p);
                hi = BlockPos.max(hi, p);
                if (hi.getX() - lo.getX() >= LARGEST || hi.getY() - lo.getY() >= LARGEST || hi.getZ() - lo.getZ() >= LARGEST) {
                    return false;
                }
                for (Direction d : new Direction[]{Direction.UP, Direction.DOWN, side, side.getOpposite()}) {
                    BlockPos next = p.relative(d);
                    if (free(server, next)) {
                        if (hole.add(next)) {
                            left.add(next);
                        }
                    } else if (!server.getBlockState(next).is(SIBlocks.AIRLOCK_FRAME) && !(server.getBlockState(next).getBlock() instanceof Controller)) {
                        return false;
                    }
                }
            }
            BlockPos size = hi.subtract(lo);
            if (hole.size() != (size.getX() + 1) * (size.getY() + 1) * (size.getZ() + 1)) {
                return false;
            }
            low = lo;
            high = hi;
            axis = a;
            return true;
        }

        @Override
        protected void loadAdditional(ValueInput in) {
            super.loadAdditional(in);
            low = in.read("low", BlockPos.CODEC).orElse(null);
            high = in.read("high", BlockPos.CODEC).orElse(null);
            axis = in.getBooleanOr("along_x", true) ? Direction.Axis.X : Direction.Axis.Z;
            open = in.getBooleanOr("open", false);
        }

        @Override
        protected void saveAdditional(ValueOutput out) {
            super.saveAdditional(out);
            out.storeNullable("low", BlockPos.CODEC, low);
            out.storeNullable("high", BlockPos.CODEC, high);
            out.putBoolean("along_x", axis == Direction.Axis.X);
            out.putBoolean("open", open);
        }

        @Override
        public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider registries) {
            return saveCustomOnly(registries);
        }

        @Override
        public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
            return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
