package dev.stellarindustries.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.core.world.MoonTerrain;
import dev.stellarindustries.registry.SIBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Util;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.StructureSet;

import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;

/** Builds the Moon from {@link MoonTerrain}, on the game's worker threads. */
public final class MoonGenerator extends ChunkGenerator {
    public static final MapCodec<MoonGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Biome.CODEC.fieldOf("biome").forGetter(g -> g.biome),
            com.mojang.serialization.Codec.LONG.optionalFieldOf("seed", 0L).forGetter(g -> g.seed)).apply(i, MoonGenerator::new));

    private final Holder<Biome> biome;
    private final long seed;
    private volatile MoonTerrain terrain;

    public MoonGenerator(Holder<Biome> biome, long seed) {
        super(new FixedBiomeSource(biome));
        this.biome = biome;
        this.seed = seed;
        this.terrain = new MoonTerrain(seed);
    }

    public static void register() {
        Registry.register(BuiltInRegistries.CHUNK_GENERATOR, StellarIndustries.id("moon"), CODEC);
    }

    public MoonTerrain terrain() {
        return terrain;
    }

    /** The game calls this once per world, with its seed, before the first chunk is made. */
    @Override
    public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> sets, RandomState random, long worldSeed) {
        terrain = new MoonTerrain(seed ^ worldSeed);
        return super.createState(sets, random, worldSeed);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState random, StructureManager structures, WorldGenRegion region, Set<Holder<Biome>> biomes) {
        return CompletableFuture.supplyAsync(() -> {
            build(chunk);
            return chunk;
        }, Util.backgroundExecutor());
    }

    private void build(ChunkAccess chunk) {
        BlockState dust = SIBlocks.MOON_DUST.defaultBlockState(), soil = SIBlocks.MOON_SOIL.defaultBlockState();
        BlockState rock = SIBlocks.MOON_ROCK.defaultBlockState(), basalt = SIBlocks.MOON_BASALT.defaultBlockState(), bedrock = Blocks.BEDROCK.defaultBlockState();
        Heightmap floor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG), surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int top = terrain.height(x0 + x, z0 + z);
                long h = terrain.hash(x0 + x, z0 + z, 9);
                boolean sea = terrain.sea(x0 + x, z0 + z) > 0.47 + 0.06 * ((h & 255) / 255.0);
                int soft = 3 + (int) ((h >>> 9) & 1);
                for (int y = MoonTerrain.MIN_Y; y <= top; y++) {
                    int deep = top - y;
                    BlockState s = y < 1 + ((h >>> 14) & 3) ? bedrock : deep == 0 && !sea ? dust : deep < soft ? (sea && deep > 0 ? basalt : soil) : deep < 14 && sea ? basalt : rock;
                    chunk.setBlockState(at.set(x0 + x, y, z0 + z), s);
                }
                BlockState last = chunk.getBlockState(at.set(x0 + x, top, z0 + z));
                floor.update(x, top, z, last);
                surface.update(x, top, z, last);
            }
        }
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor heights, RandomState random) {
        NoiseColumn column = new NoiseColumn(heights.getMinY(), heights.getHeight());
        for (int y = heights.getMinY(); y <= terrain.height(x, z); y++) {
            column.setSolid(y);
        }
        return column;
    }

    @Override
    public void addDebugScreenInfo(BiConsumer<String, String> facts, RandomState random, BlockPos feet, SamplerContext context) {
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
    }

    @Override
    public int getGenDepth() {
        return MoonTerrain.HEIGHT;
    }

    @Override
    public int getSeaLevel() {
        return MoonTerrain.MIN_Y - 1;
    }

    @Override
    public int getMinY() {
        return MoonTerrain.MIN_Y;
    }
}
