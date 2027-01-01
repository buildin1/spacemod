package dev.stellarindustries.world;

import dev.stellarindustries.life.Gear;
import dev.stellarindustries.registry.SIBlocks;
import dev.stellarindustries.registry.SIItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/** The blocks of the halls under the old base that do something. */
public final class BaseParts {
    private BaseParts() {
    }

    private static void say(Level level, BlockPos at, SoundEvent what, float loud, float pitch) {
        level.playSound(null, at, what, SoundSource.BLOCKS, loud, pitch);
    }

    /** A wall of steel that goes up row by row and does not come down again. */
    public static final class Gate extends Block {
        private final boolean card;

        /** @param card whether the card opens it, or only the end of the machine */
        public Gate(boolean card, BlockBehaviour.Properties properties) {
            super(properties);
            this.card = card;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (level instanceof ServerLevel server) {
                if (card && player.getInventory().countItem(SIItems.GATE_CARD) > 0) {
                    say(level, pos, SoundEvents.NOTE_BLOCK_BIT.value(), 1, 1.6f);
                    open(server, pos);
                } else {
                    say(level, pos, SoundEvents.NOTE_BLOCK_BIT.value(), 1, 0.6f);
                    player.sendOverlayMessage(Component.translatable("message.stellar_industries." + (card ? "gate" : "seal")));
                }
            }
            return InteractionResult.SUCCESS;
        }

        /** Everything of its kind that touches it goes up, the lowest row first. */
        public void open(ServerLevel level, BlockPos from) {
            Set<BlockPos> all = new HashSet<>();
            ArrayDeque<BlockPos> look = new ArrayDeque<>();
            look.add(from.immutable());
            int low = from.getY();
            while (!look.isEmpty() && all.size() < 100) {
                BlockPos p = look.poll();
                if (level.getBlockState(p).is(this) && all.add(p)) {
                    low = Math.min(low, p.getY());
                    for (Direction d : Direction.values()) {
                        look.add(p.relative(d));
                    }
                }
            }
            for (BlockPos p : all) {
                level.scheduleTick(p, this, 8 + 7 * (p.getY() - low));
            }
            if (!all.isEmpty()) {
                say(level, from, SoundEvents.PISTON_EXTEND, 2, 0.5f);
                say(level, from, SoundEvents.IRON_GOLEM_REPAIR, 2, 0.5f);
            }
        }

        @Override
        protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            BlockState ladder = level.getBlockState(pos.below());
            level.setBlockAndUpdate(pos, ladder.is(Blocks.LADDER) ? ladder : Blocks.AIR.defaultBlockState());
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 5, 0.4, 0.05, 0.4, 0.02);
            if (random.nextInt(3) == 0) {
                say(level, pos, SoundEvents.PISTON_CONTRACT, 1, 0.6f);
            }
        }
    }

    /** The desk of whoever was on watch. The card that lies on it is for everybody who comes without one. */
    public static final class CardDesk extends Block {
        public CardDesk(BlockBehaviour.Properties properties) {
            super(properties);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!level.isClientSide() && player.getInventory().countItem(SIItems.GATE_CARD) == 0) {
                say(level, pos, SoundEvents.ITEM_PICKUP, 0.8f, 0.8f);
                say(level, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), 1, 1.4f);
                player.getInventory().placeItemBackInInventory(new ItemStack(SIItems.GATE_CARD), Prediction.SERVER_ONLY);
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Opens once and fills both bottles of whoever stands before it. */
    public static final class Valve extends Block {
        public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
        private static final int GIVES = 300;

        public Valve(BlockBehaviour.Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(OPEN, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(OPEN);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            Gear gear = Gear.of(player);
            if (state.getValue(OPEN)) {
                return InteractionResult.PASS;
            }
            if (level instanceof ServerLevel server) {
                if (gear.room() <= 0) {
                    player.sendOverlayMessage(Component.translatable("message.stellar_industries.valve"));
                    return InteractionResult.SUCCESS;
                }
                gear.refill(GIVES).on(player);
                server.setBlockAndUpdate(pos, state.setValue(OPEN, true));
                say(level, pos, SoundEvents.IRON_TRAPDOOR_OPEN, 1, 0.7f);
                say(level, pos, SoundEvents.FIRE_EXTINGUISH, 0.6f, 1.5f);
                server.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5 + hit.getDirection().getStepX() * 0.7, pos.getY() + 0.5, pos.getZ() + 0.5 + hit.getDirection().getStepZ() * 0.7, 24, 0.2, 0.2, 0.2, 0.06);
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** A post that is thinner than a block. */
    public static final class Beam extends Block {
        private static final VoxelShape SHAPE = Block.column(6, 0, 16);

        public Beam(BlockBehaviour.Properties properties) {
            super(properties);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }
    }

    /** A lamp that has nearly given up. */
    public static final class DeadLamp extends Block {
        public DeadLamp(BlockBehaviour.Properties properties) {
            super(properties);
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextInt(24) == 0) {
                for (int i = 0; i < 4; i++) {
                    level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + random.nextDouble(), pos.getY() - 0.05, pos.getZ() + random.nextDouble(), random.nextGaussian() * 0.1, -0.1, random.nextGaussian() * 0.1);
                }
                level.playLocalSound(pos, SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, 0.15f, 1.6f, false);
            }
        }
    }
}
