package dev.stellarindustries.world;

import com.mojang.serialization.MapCodec;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.boss.CrabKing;
import dev.stellarindustries.core.world.BasePlan;
import dev.stellarindustries.core.world.DungeonPlan;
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

import java.util.List;
import java.util.Optional;

/**
 * What the people of an earlier mission left on the Moon: some rooms still have air, some have a hole, and a shaft in the yard
 * leads down to halls where their mining machine keeps watch. Where everything stands is in {@link BasePlan} and {@link DungeonPlan}.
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

    /** How far the halls below may lie from the chunk that owns them, or the game would leave parts of them out. */
    private static final int REACH = 127;

    /** On ground that is level enough, with nothing hollow under it, and deep enough for the cave below. */
    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (!(context.chunkGenerator() instanceof MoonGenerator moon)) {
            return Optional.empty();
        }
        MoonTerrain t = moon.terrain();
        int x0 = context.chunkPos().getMinBlockX(), z0 = context.chunkPos().getMinBlockZ(), best = 12, level = 0;
        int[] place = null;
        for (int dx = -REACH - DungeonPlan.MIN_X; dx + DungeonPlan.MAX_X <= REACH; dx += 16) {
            for (int dz = -REACH - DungeonPlan.MIN_Z; dz + DungeonPlan.MAX_Z <= REACH; dz += 16) {
                int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE, sum = 0, n = 0;
                boolean good = true;
                for (int x = 0; x <= BasePlan.WIDTH && good; x += 8) {
                    for (int z = 0; z <= BasePlan.DEPTH && good; z += 9) {
                        int y = t.surface(x0 + dx + x, z0 + dz + z);
                        low = Math.min(low, y);
                        high = Math.max(high, y);
                        sum += y;
                        n++;
                        good = high - low < best && !t.hollow(x0 + dx + x, z0 + dz + z);
                    }
                }
                int middle = good ? Math.round(sum / (float) n) : 0;
                if (good && middle + DungeonPlan.LOW > 4 && roof(t, x0 + dx, middle, z0 + dz)) {
                    best = high - low;
                    level = middle;
                    place = new int[]{x0 + dx, z0 + dz};
                }
            }
        }
        if (place == null) {
            return Optional.empty();
        }
        BlockPos at = new BlockPos(place[0], level, place[1]);
        return Optional.of(new GenerationStub(at, pieces -> pieces.addPiece(new Piece(at))));
    }

    /** Whether there is rock enough over the cave, and no pit that would open it. */
    private static boolean roof(MoonTerrain t, int x, int level, int z) {
        for (int i = -2; i <= 2; i++) {
            for (int k = -2; k <= 2; k++) {
                int px = x + DungeonPlan.KING_X + i * 8, pz = z + DungeonPlan.KING_Z + k * 8;
                if (t.surface(px, pz) - level < DungeonPlan.FLOOR + DungeonPlan.CAVE_HIGH + 3 || t.pit(px, pz) != null) {
                    return false;
                }
            }
        }
        return Math.abs(t.surface(x + DungeonPlan.KING_X, z + DungeonPlan.VAULT_Z) - level) < 40;
    }

    public static final class Piece extends StructurePiece {
        private final BlockPos at;
        /** Bases from before there were halls below keep what they have. */
        private final boolean deep;

        Piece(BlockPos at) {
            super(PIECE, 0, new BoundingBox(at.getX() + DungeonPlan.MIN_X, at.getY() + DungeonPlan.LOW, at.getZ() + DungeonPlan.MIN_Z, at.getX() + DungeonPlan.MAX_X, at.getY() + BasePlan.UP, at.getZ() + DungeonPlan.MAX_Z));
            this.at = at;
            deep = true;
        }

        public Piece(CompoundTag tag) {
            super(PIECE, tag);
            deep = tag.getBooleanOr("deep", false);
            at = deep ? new BlockPos(boundingBox.minX() - DungeonPlan.MIN_X, boundingBox.minY() - DungeonPlan.LOW, boundingBox.minZ() - DungeonPlan.MIN_Z) : new BlockPos(boundingBox.minX(), boundingBox.minY() + BasePlan.DOWN, boundingBox.minZ());
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            tag.putBoolean("deep", deep);
        }

        /** The corner that both plans count from. */
        public BlockPos corner() {
            return at;
        }

        public DungeonPlan halls() {
            return new DungeonPlan(seed());
        }

        private long seed() {
            return at.getX() * 341873128712L ^ at.getZ() * 132897987541L;
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk, ChunkPos chunkPos, BlockPos reference) {
            if (deep) {
                below(level, generator, random, chunk);
            }
            BasePlan plan = new BasePlan(seed());
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int x = Math.max(at.getX(), chunk.minX()); x <= Math.min(at.getX() + BasePlan.WIDTH - 1, chunk.maxX()); x++) {
                for (int z = Math.max(at.getZ(), chunk.minZ()); z <= Math.min(at.getZ() + BasePlan.DEPTH - 1, chunk.maxZ()); z++) {
                    boolean shaft = deep && Math.abs(x - at.getX() - DungeonPlan.SHAFT_X) <= 2 && Math.abs(z - at.getZ() - DungeonPlan.SHAFT_Z) <= 2;
                    for (int y = shaft ? 1 : -BasePlan.DOWN; y <= BasePlan.UP; y++) {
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
            put(level, chunk, random, plan.things());
        }

        /** The shafts, the halls, the cave and the vault. */
        private void below(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BoundingBox chunk) {
            DungeonPlan plan = halls();
            MoonTerrain land = generator instanceof MoonGenerator moon ? moon.terrain() : null;
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int x = Math.max(boundingBox.minX(), chunk.minX()); x <= Math.min(boundingBox.maxX(), chunk.maxX()); x++) {
                for (int z = Math.max(boundingBox.minZ(), chunk.minZ()); z <= Math.min(boundingBox.maxZ(), chunk.maxZ()); z++) {
                    int dx = x - at.getX(), dz = z - at.getZ();
                    for (int y = DungeonPlan.LOW; y <= 0; y++) {
                        set(level, p.set(x, at.getY() + y, z), plan.at(dx, y, dz));
                    }
                    boolean hole = Math.hypot(dx - DungeonPlan.KING_X, dz - DungeonPlan.KING_Z) < 4, vault = Math.abs(dx - DungeonPlan.KING_X) <= 2 && Math.abs(dz - DungeonPlan.VAULT_Z) <= 2;
                    if (land != null && (hole || vault)) {
                        int ground = land.surface(x, z) - at.getY();
                        for (int y = vault ? 1 : Math.min(ground, 1); y <= Math.max(ground, 0) + 3; y++) {
                            set(level, p.set(x, at.getY() + y, z), plan.above(dx, y, dz, ground));
                        }
                    }
                }
            }
            put(level, chunk, random, plan.things());
        }

        private static void set(WorldGenLevel level, BlockPos p, DungeonPlan.Stuff s) {
            if (s != DungeonPlan.Stuff.KEEP) {
                level.setBlock(p, state(s), 2);
            }
        }

        private void put(WorldGenLevel level, BoundingBox chunk, RandomSource random, List<BasePlan.Thing> things) {
            for (BasePlan.Thing t : things) {
                BlockPos p = at.offset(t.x(), t.y(), t.z());
                if (chunk.isInside(p)) {
                    put(level, chunk, random, p, t.what(), t.facing());
                }
            }
        }

        private static BlockState state(DungeonPlan.Stuff s) {
            return switch (s) {
                case KEEP, AIR -> Blocks.AIR.defaultBlockState();
                case ROCK -> SIBlocks.MOON_ROCK.defaultBlockState();
                case DUST -> SIBlocks.MOON_DUST.defaultBlockState();
                case BASALT -> SIBlocks.MOON_BASALT.defaultBlockState();
                case CRUST -> SIBlocks.CRUMBLING_ROCK.defaultBlockState();
                case ICE -> SIBlocks.LUNAR_ICE_ORE.defaultBlockState();
                case PLATE -> SIBlocks.BASE_PLATING.defaultBlockState();
                case RIB -> SIBlocks.BASE_RIB.defaultBlockState();
                case FLOOR -> SIBlocks.BASE_FLOOR.defaultBlockState();
                case GRATE -> SIBlocks.BASE_GRATE.defaultBlockState();
                case STRIPE -> SIBlocks.BASE_STRIPES.defaultBlockState();
                case CABLE -> SIBlocks.BASE_CABLE.defaultBlockState();
                case GLASS -> Blocks.GLASS.defaultBlockState();
                case FRAME -> SIBlocks.AIRLOCK_FRAME.defaultBlockState();
                case CONTROLLER -> SIBlocks.AIRLOCK_CONTROLLER.defaultBlockState();
                case GATE -> SIBlocks.BASE_GATE.defaultBlockState();
                case SEAL -> SIBlocks.BASE_SEAL.defaultBlockState();
                case LADDER -> Blocks.LADDER.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);
                case BEAM -> SIBlocks.BASE_BEAM.defaultBlockState();
                case RAIL, PIPE -> SIBlocks.BASE_BEAM.defaultBlockState();
                case CRATE -> SIBlocks.SUPPLY_CRATE.defaultBlockState();
                case SHELF -> SIBlocks.SUPPLY_SHELF.defaultBlockState();
                case CONSOLE -> SIBlocks.BASE_CONSOLE.defaultBlockState();
                case SCREEN -> SIBlocks.BASE_SCREEN.defaultBlockState();
                case TANK -> SIBlocks.BASE_TANK.defaultBlockState();
                case VALVE -> SIBlocks.BASE_VALVE.defaultBlockState();
                case SOIL -> Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7);
                case WATER -> Blocks.WATER.defaultBlockState();
                case CROP -> ((CropBlock) Blocks.CARROTS).getStateForAge(7);
                case LAMP -> SIBlocks.BASE_LAMP.defaultBlockState();
                case RED_LAMP -> SIBlocks.RED_BASE_LAMP.defaultBlockState();
                case GREEN_LAMP -> SIBlocks.GREEN_BASE_LAMP.defaultBlockState();
                case DEAD_LAMP -> SIBlocks.DEAD_BASE_LAMP.defaultBlockState();
            };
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
                case BEAM -> SIBlocks.BASE_BEAM.defaultBlockState();
                case GRATE -> SIBlocks.BASE_GRATE.defaultBlockState();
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
                case "card" -> level.setBlock(p, SIBlocks.CARD_DESK.defaultBlockState(), 2);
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
