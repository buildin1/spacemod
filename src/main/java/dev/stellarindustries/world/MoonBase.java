package dev.stellarindustries.world;

import com.mojang.serialization.MapCodec;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.boss.CrabKing;
import dev.stellarindustries.core.world.BasePlan;
import dev.stellarindustries.core.world.MoonTerrain;
import dev.stellarindustries.machine.MachineEntity;
import dev.stellarindustries.registry.SIBlocks;
import dev.stellarindustries.registry.SIEntities;
import dev.stellarindustries.registry.SIFluids;
import dev.stellarindustries.registry.SIMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.Optional;

/**
 * What the people of an earlier mission left on the Moon: some rooms still have air, some have a hole, and behind the last door their
 * mining machine keeps watch. Where everything stands is in {@link BasePlan}.
 */
public final class MoonBase extends Structure {
    public static final MapCodec<MoonBase> CODEC = simpleCodec(MoonBase::new);
    public static final StructureType<MoonBase> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, StellarIndustries.id("moon_base"), () -> CODEC);
    public static final StructurePieceType PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, StellarIndustries.id("moon_base"), (StructurePieceType.ContextlessType) Piece::new);
    public static final ResourceKey<Structure> KEY = ResourceKey.create(Registries.STRUCTURE, StellarIndustries.id("moon_base"));

    public MoonBase(StructureSettings settings) {
        super(settings);
    }

    public static void init() {
    }

    @Override
    public StructureType<?> type() {
        return TYPE;
    }

    /** On ground that is level enough, and with nothing hollow under it. */
    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (!(context.chunkGenerator() instanceof MoonGenerator moon)) {
            return Optional.empty();
        }
        MoonTerrain t = moon.terrain();
        int x0 = context.chunkPos().getMinBlockX(), z0 = context.chunkPos().getMinBlockZ(), best = Integer.MAX_VALUE, level = 0;
        int[] place = null;
        for (int dx = -48; dx <= 48; dx += 16) {
            for (int dz = -48; dz <= 48; dz += 16) {
                int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE, sum = 0, n = 0;
                boolean hollow = false;
                for (int x = 0; x <= BasePlan.WIDTH && !hollow; x += 8) {
                    for (int z = 0; z <= BasePlan.DEPTH && !hollow; z += 9) {
                        int y = t.surface(x0 + dx + x, z0 + dz + z);
                        low = Math.min(low, y);
                        high = Math.max(high, y);
                        sum += y;
                        n++;
                        hollow = t.hollow(x0 + dx + x, z0 + dz + z);
                    }
                }
                if (!hollow && high - low < best) {
                    best = high - low;
                    level = Math.round(sum / (float) n);
                    place = new int[]{x0 + dx, z0 + dz};
                }
            }
        }
        if (place == null || best > 11) {
            return Optional.empty();
        }
        BlockPos at = new BlockPos(place[0], level, place[1]);
        return Optional.of(new GenerationStub(at, pieces -> pieces.addPiece(new Piece(at))));
    }

    public static final class Piece extends StructurePiece {
        private final BlockPos at;

        Piece(BlockPos at) {
            super(PIECE, 0, new BoundingBox(at.getX(), at.getY() - BasePlan.DOWN, at.getZ(), at.getX() + BasePlan.WIDTH - 1, at.getY() + BasePlan.UP, at.getZ() + BasePlan.DEPTH - 1));
            this.at = at;
        }

        public Piece(CompoundTag tag) {
            super(PIECE, tag);
            at = new BlockPos(boundingBox.minX(), boundingBox.minY() + BasePlan.DOWN, boundingBox.minZ());
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk, ChunkPos chunkPos, BlockPos reference) {
            BasePlan plan = new BasePlan(at.getX() * 341873128712L ^ at.getZ() * 132897987541L);
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int x = Math.max(at.getX(), chunk.minX()); x <= Math.min(boundingBox.maxX(), chunk.maxX()); x++) {
                for (int z = Math.max(at.getZ(), chunk.minZ()); z <= Math.min(boundingBox.maxZ(), chunk.maxZ()); z++) {
                    for (int y = -BasePlan.DOWN; y <= BasePlan.UP; y++) {
                        BasePlan.Stuff s = plan.at(x - at.getX(), y, z - at.getZ());
                        if (s != BasePlan.Stuff.KEEP) {
                            p.set(x, at.getY() + y, z);
                            if (s == BasePlan.Stuff.FILL && !level.getBlockState(p).isAir()) {
                                continue;
                            }
                            BlockState block = state(s);
                            if (s == BasePlan.Stuff.PAD) {
                                int px = x - at.getX(), pz = z - at.getZ();
                                block = LaunchPadBlock.with(plan.at(px, y, pz - 1) == s, plan.at(px + 1, y, pz) == s, plan.at(px, y, pz + 1) == s, plan.at(px - 1, y, pz) == s);
                            }
                            level.setBlock(p, block, 2);
                        }
                    }
                }
            }
            for (BasePlan.Thing t : plan.things()) {
                p.set(at.getX() + t.x(), at.getY() + t.y(), at.getZ() + t.z());
                if (chunk.isInside(p)) {
                    put(level, chunk, random, p.immutable(), t.what(), t.facing());
                }
            }
        }

        private static BlockState state(BasePlan.Stuff s) {
            return switch (s) {
                case KEEP, AIR -> Blocks.AIR.defaultBlockState();
                case FILL, ROCK -> SIBlocks.MOON_ROCK.defaultBlockState();
                case DUST -> SIBlocks.MOON_DUST.defaultBlockState();
                case BASALT -> SIBlocks.MOON_BASALT.defaultBlockState();
                case CRUST -> SIBlocks.CRUMBLING_ROCK.defaultBlockState();
                case WALL -> SIBlocks.ALUMINUM_BLOCK.defaultBlockState();
                case FLOOR -> Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY).defaultBlockState();
                case TRIM -> Blocks.CONCRETE.pick(DyeColor.ORANGE).defaultBlockState();
                case GLASS -> Blocks.GLASS.defaultBlockState();
                case FRAME -> SIBlocks.AIRLOCK_FRAME.defaultBlockState();
                case CONTROLLER -> SIBlocks.AIRLOCK_CONTROLLER.defaultBlockState();
                case BARS -> Blocks.IRON_BARS.defaultBlockState();
                case SOIL -> Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7);
                case WATER -> Blocks.WATER.defaultBlockState();
                case CROP -> ((CropBlock) Blocks.CARROTS).getStateForAge(7);
                case DEAD_BUSH -> Blocks.COARSE_DIRT.defaultBlockState();
                case PAD -> SIBlocks.LAUNCH_PAD.defaultBlockState();
                case DESK -> Blocks.SMOOTH_QUARTZ.defaultBlockState();
                case SCREEN -> Blocks.STAINED_GLASS.pick(DyeColor.BLACK).defaultBlockState();
                case LAMP -> Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
                case DIM_LAMP -> Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
            };
        }

        private void put(WorldGenLevel level, BoundingBox chunk, RandomSource random, BlockPos p, String what, int facing) {
            Direction d = Direction.from2DDataValue(facing);
            String[] w = what.split(" ");
            switch (w[0]) {
                case "chest" -> createChest(level, chunk, random, p, ResourceKey.create(Registries.LOOT_TABLE, StellarIndustries.id("chests/" + w[1])), Blocks.CHEST.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, d));
                case "bed" -> {
                    BlockState bed = Blocks.BED.pick(DyeColor.ORANGE).defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, d);
                    level.setBlock(p, bed.setValue(BedBlock.PART, BedPart.FOOT), 2);
                    level.setBlock(p.relative(d), bed.setValue(BedBlock.PART, BedPart.HEAD), 2);
                }
                case "machine" -> {
                    level.setBlock(p, BuiltInRegistries.BLOCK.getValue(StellarIndustries.id(w[1])).defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, d), 2);
                    if (level.getBlockEntity(p) instanceof MachineEntity m) {
                        if (m.type.capacity > 0 && !w[w.length - 1].equals("empty")) {
                            m.power.set(m.power.capacity());
                        }
                        if (w[1].equals("oxygen_sealer") || w[1].equals("fluid_tank")) {
                            m.tanks.getFirst().put(SIFluids.LIQUID_OXYGEN, m.tanks.getFirst().size());
                        }
                    }
                }
                case "king" -> {
                    CrabKing king = SIEntities.CRAB_KING.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
                    if (king != null) {
                        king.snapTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0, 0);
                        king.home(p);
                        level.addFreshEntity(king);
                    }
                }
                case "mob" -> {
                    EntityType<?> type = w[1].equals("hollow_suit") ? SIEntities.HOLLOW_SUIT : SIEntities.GLASS_CRAB;
                    if (type.create(level.getLevel(), EntitySpawnReason.STRUCTURE) instanceof Mob e) {
                        e.snapTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, random.nextInt(360), 0);
                        e.setPersistenceRequired();
                        level.addFreshEntity(e);
                    }
                }
                default -> throw new IllegalStateException(what);
            }
        }
    }
}
