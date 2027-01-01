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
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.StructureSet;

import java.util.ArrayList;
import java.util.List;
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
        BlockState air = Blocks.AIR.defaultBlockState(), ilmenite = SIBlocks.ILMENITE_ORE.defaultBlockState(), rare = SIBlocks.RARE_EARTH_ORE.defaultBlockState();
        BlockState ice = SIBlocks.LUNAR_ICE_ORE.defaultBlockState(), helium = SIBlocks.HELIUM3_REGOLITH.defaultBlockState();
        List<MoonTerrain.Vein> veins = new ArrayList<>();
        for (int i = -1; i <= 1; i++) {
            for (int k = -1; k <= 1; k++) {
                veins.addAll(terrain.veins(chunk.getPos().x() + i, chunk.getPos().z() + k));
            }
        }
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int bx = x0 + x, bz = z0 + z, ground = terrain.surface(bx, bz), top = ground;
                double[] pit = terrain.pit(bx, bz);
                int[] tube = pit == null ? terrain.tube(bx, bz) : null;
                int from = pit != null ? (int) pit[0] + 1 : tube != null ? tube[0] : Integer.MAX_VALUE, to; // the part that is hollow
                if (pit != null) {
                    to = pit[1] < 1 ? ground : from + (int) Math.round(MoonTerrain.UNDER_HEIGHT * Math.sqrt(Math.max(0, (MoonTerrain.UNDER - pit[1]) / (MoonTerrain.UNDER - 1)))) - 1;
                } else {
                    to = tube == null ? 0 : terrain.skylight(bx, bz) ? ground : tube[1];
                }
                long h = terrain.hash(x0 + x, z0 + z, 9);
                boolean patch = terrain.helium(bx, bz);
                boolean sea = terrain.sea(x0 + x, z0 + z) > 0.47 + 0.06 * ((h & 255) / 255.0);
                int soft = 3 + (int) ((h >>> 9) & 1);
                for (int y = MoonTerrain.MIN_Y; y <= top; y++) {
                    int deep = top - y;
                    BlockState s = y < 1 + ((h >>> 14) & 3) ? bedrock : deep == 0 && !sea ? dust : deep < soft ? (sea && deep > 0 ? basalt : soil) : deep < 14 && sea ? basalt : rock;
                    if (y >= from && y <= to) {
                        s = air;
                    } else if (s != bedrock) {
                        double ragged = (terrain.hash(bx * 31 + y, bz, 10) & 255) / 255.0;
                        if (deep == 0 && patch) {
                            s = helium;
                        } else if (pit != null && y < from && y >= from - 2 && ragged < (pit[1] < 0.8 ? 0.12 : 0.42)) {
                            s = ice;
                        } else {
                            for (MoonTerrain.Vein v : veins) {
                                if (v.holds(bx, y, bz, ragged)) {
                                    s = v.ore() == MoonTerrain.Ore.ILMENITE ? ilmenite : rare;
                                    break;
                                }
                            }
                        }
                    }
                    if (s != air) {
                        chunk.setBlockState(at.set(bx, y, bz), s);
                    }
                }
                if (to >= ground) {
                    top = from - 1;
                } else {
                    int lies = terrain.boulder(bx, bz);
                    for (int y = top + 1; y <= top + lies; y++) {
                        chunk.setBlockState(at.set(bx, y, bz), sea ? basalt : rock);
                    }
                    if (lies > 0) { // no dust under a stone
                        chunk.setBlockState(at.set(bx, top, bz), soil);
                    }
                    top += lies;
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
        ChunkPos at = region.getCenter();
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(RandomSupport.generateUniqueSeed()));
        random.setDecorationSeed(region.getSeed(), at.getMinBlockX(), at.getMinBlockZ());
        NaturalSpawner.spawnMobsForChunkGeneration(region, at.getWorldPosition().atY(region.getMaxY()), at, random);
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
