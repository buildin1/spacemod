package dev.stellarindustries.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.stellarindustries.core.world.ChartPlan;
import dev.stellarindustries.world.GroundChart;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/**
 * The pictures of the land around the two landing places, as the sky shader draws them under a ship that has left the real ground
 * below. What the client can see for itself is taken block by block; the rest comes from the server as {@link GroundChart}.
 * On Earth a cell holds a colour, and in the last part 0 for water, 0.2 for open land, up to 1 for dense woods. On the Moon it holds
 * the slopes to the east and the south and how bright the ground is.
 */
final class Charts {
    private static final int SIZE = ChartPlan.SIZE, LEVELS = ChartPlan.LEVELS, ROWS = 8;
    private static final Charts EARTH = new Charts(false), MOON = new Charts(true);
    private static final int OPEN = 51;

    private final boolean moon;
    private final @Nullable TextureResources[] texture = new TextureResources[1];
    private @Nullable GroundChart chart;
    /** What was seen with one's own eyes, for the finest level, or 0. */
    private final int[] seen = new int[SIZE * SIZE];
    private int row, counted, best, woods, land;
    private boolean fresh;

    private Charts(boolean moon) {
        this.moon = moon;
    }

    static Charts of(boolean earth) {
        return earth ? EARTH : MOON;
    }

    static void receive(GroundChart c) {
        Charts to = of(!c.moon());
        if (to.chart == null || to.chart.x() != c.x() || to.chart.z() != c.z()) {
            java.util.Arrays.fill(to.seen, 0);
            to.row = to.counted = to.best = 0;
        }
        to.chart = c;
        to.fresh = true;
    }

    static void forget() {
        for (Charts c : new Charts[]{EARTH, MOON}) {
            c.chart = null;
            c.fresh = false;
        }
    }

    /** Not while drawing: brings what has changed to the graphics card. Returns null as long as there is nothing to show. */
    @Nullable TextureResources texture(@Nullable ClientLevel level, boolean ground) {
        if (chart != null && !moon && ground && level != null) {
            look(level);
        }
        if (chart != null && fresh && Minecraft.getInstance().level != null) {
            fresh = false;
            upload(moon ? moonPicture() : earthPicture(Minecraft.getInstance().level));
        }
        return chart == null ? null : texture[0];
    }

    /** From the landing place to the middle of the picture. */
    double eastOf(double x) {
        return chart == null ? 0 : x - chart.x();
    }

    double southOf(double z) {
        return chart == null ? 0 : z - chart.z();
    }

    private void upload(NativeImage image) {
        try (image) {
            if (texture[0] == null) {
                texture[0] = TextureResources.from2dImage(() -> "Stellar Industries land " + (moon ? "Moon" : "Earth"), image);
            } else {
                image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), texture[0].texture());
            }
        }
    }

    /** Any texture of the right kind will do while there is none of the land. */
    static String facts() {
        return "land of Earth " + (EARTH.chart == null ? "none" : EARTH.best + " cells seen, " + EARTH.chart.biomes().length + " biomes") + ", of the Moon " + (MOON.chart == null ? "none" : "there");
    }

    // ---- Earth -----------------------------------------------------------------------------------------------------

    /** A few rows at a time, over and over while one is near the ground, because chunks keep coming. */
    private void look(ClientLevel level) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int j = row; j < row + ROWS; j++) {
            for (int i = 0; i < SIZE; i++) {
                int x = ChartPlan.at(chart.x(), 0, i, false), z = ChartPlan.at(chart.z(), 0, j, false);
                if (!level.getChunkSource().hasChunk(x >> 4, z >> 4)) {
                    continue;
                }
                int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                int north = level.getChunkSource().hasChunk(x >> 4, z - 2 >> 4) ? level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z - 2) - 1 : y;
                seen[j * SIZE + i] = colour(level, p.set(x, y, z), y - north);
                counted++;
            }
        }
        row += ROWS;
        if (row >= SIZE) {
            if (counted > best + 200) {
                best = counted;
                fresh = true;
            }
            row = counted = 0;
        }
    }

    private static int colour(ClientLevel level, BlockPos.MutableBlockPos p, int rise) {
        BlockState s = level.getBlockState(p);
        for (int i = 0; i < 3 && s.getCollisionShape(level, p).isEmpty() && s.getFluidState().isEmpty(); i++) { // grass and flowers stand on something
            s = level.getBlockState(p.move(0, -1, 0));
        }
        if (s.getFluidState().is(FluidTags.WATER)) {
            return cell(level.getBlockTint(p, BiomeColors.WATER_COLOR_RESOLVER), 0.72, 0);
        }
        double shade = 1 + Math.clamp(rise * 0.045, -0.16, 0.12);
        if (s.is(BlockTags.LEAVES)) {
            return cell(level.getBlockTint(p, BiomeColors.FOLIAGE_COLOR_RESOLVER), 0.48 * shade, OPEN);
        }
        if (s.is(Blocks.GRASS_BLOCK)) {
            return cell(level.getBlockTint(p, BiomeColors.GRASS_COLOR_RESOLVER), 0.60 * shade, OPEN);
        }
        return cell(s.getMapColor(level, p).col, 0.90 * shade, OPEN);
    }

    private static int cell(int rgb, double k, int alpha) {
        int r = (int) Math.min(255, (rgb >> 16 & 255) * k), g = (int) Math.min(255, (rgb >> 8 & 255) * k), b = (int) Math.min(255, (rgb & 255) * k);
        return alpha << 24 | r << 16 | g << 8 | b;
    }

    /** What a biome looks like from above when nobody has been there yet. */
    private static int colour(Holder<Biome> h) {
        Biome b = h.value();
        String name = h.unwrapKey().map(k -> k.identifier().getPath()).orElse("");
        boolean cold = b.hasPrecipitation() && b.getBaseTemperature() < 0.15f, frozen = name.startsWith("frozen");
        if (h.is(BiomeTags.IS_OCEAN) || h.is(BiomeTags.IS_RIVER)) {
            return frozen ? cell(0xA6C4F0, 0.95, OPEN) : cell(b.getWaterColor(), 0.72 * (name.startsWith("deep") ? 0.8 : 1), 0);
        }
        int woods = h.is(BiomeTags.IS_JUNGLE) || name.contains("dark_forest") || name.contains("pale_garden") ? 250 : h.is(BiomeTags.IS_FOREST) || h.is(BiomeTags.IS_TAIGA) ? 205
                : name.contains("swamp") || name.contains("grove") ? 140 : h.is(BiomeTags.IS_SAVANNA) ? 85 : OPEN;
        if (name.contains("stony") || name.contains("windswept_gravelly") || name.contains("windswept_hills")) {
            return cell(0x8A8A86, 0.9, OPEN);
        }
        if (cold) {
            return cell(0xF4F8FC, 0.92, woods == OPEN ? OPEN : (woods + OPEN) / 2);
        }
        if (h.is(BiomeTags.IS_BADLANDS)) {
            return cell(0xBF6A30, 0.9, OPEN);
        }
        if (h.is(BiomeTags.IS_BEACH) || !b.hasPrecipitation() && !h.is(BiomeTags.IS_SAVANNA) && b.getBaseTemperature() > 1) {
            return cell(0xDBD3A0, 0.93, OPEN);
        }
        return cell(b.getGrassColor(0, 0), 0.60, woods);
    }

    private NativeImage earthPicture(ClientLevel level) {
        Registry<Biome> names = level.registryAccess().lookupOrThrow(Registries.BIOME);
        int n = chart.biomes().length;
        int[] colours = new int[Math.max(1, n)];
        long[][] sums = new long[Math.max(1, n)][4];
        byte[] data = chart.data();
        for (int i = 0; i < SIZE * SIZE; i++) { // open land has the colour in which it was really seen, whatever it is made of
            int c = seen[i];
            if (c >>> 24 == OPEN) {
                long[] s = sums[data[i] & 255];
                s[0] += c >> 16 & 255;
                s[1] += c >> 8 & 255;
                s[2] += c & 255;
                s[3]++;
            }
        }
        for (int i = 0; i < n; i++) {
            colours[i] = names.get(chart.biomes()[i]).map(Charts::colour).orElse(OPEN << 24 | 0x5A7A3A);
            long[] s = sums[i];
            if (s[3] > 150 && colours[i] >>> 24 == OPEN) {
                colours[i] = OPEN << 24 | (int) (s[0] / s[3]) << 16 | (int) (s[1] / s[3]) << 8 | (int) (s[2] / s[3]);
            }
        }
        NativeImage image = new NativeImage(SIZE * LEVELS, SIZE, false);
        for (int l = 0; l < LEVELS; l++) {
            for (int j = 0; j < SIZE; j++) {
                for (int i = 0; i < SIZE; i++) {
                    int cell = ChartPlan.cell(l, i, j), c = l == 0 ? seen[cell] : 0;
                    image.setPixel(l * SIZE + i, j, c != 0 ? c : colours[Math.min(data[cell] & 255, n - 1)]);
                }
            }
        }
        return image;
    }

    // ---- the Moon --------------------------------------------------------------------------------------------------

    private NativeImage moonPicture() {
        byte[] data = chart.data();
        NativeImage image = new NativeImage(SIZE * LEVELS, SIZE, false);
        for (int l = 0; l < LEVELS; l++) {
            double wide = 2.0 * ChartPlan.metres(l, true);
            for (int j = 0; j < SIZE; j++) {
                for (int i = 0; i < SIZE; i++) {
                    int w = at(data, l, i - 1, j), e = at(data, l, i + 1, j), n = at(data, l, i, j - 1), s = at(data, l, i, j + 1);
                    int sea = data[ChartPlan.CELLS + ChartPlan.cell(l, i, j)] & 255;
                    image.setPixel(l * SIZE + i, j, 255 << 24 | slope((e - w) / wide) << 16 | slope((s - n) / wide) << 8 | 255 - sea);
                }
            }
        }
        return image;
    }

    private static int slope(double s) {
        return (int) Math.round(Math.clamp(s / 1.5, -1, 1) * 127) + 128;
    }

    private static int at(byte[] data, int l, int i, int j) {
        return data[ChartPlan.cell(l, Math.clamp(i, 0, SIZE - 1), Math.clamp(j, 0, SIZE - 1))] & 255;
    }

    boolean there() {
        return chart != null && texture[0] != null;
    }
}
