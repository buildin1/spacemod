package dev.stellarindustries.world;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.core.world.ChartPlan;
import dev.stellarindustries.core.world.MoonTerrain;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * What the land around a landing place looks like, far beyond the chunks that are loaded, so that somebody who climbs out of the world
 * goes on seeing that very world below. Nothing is generated for it: the seed already knows which biome lies where, and how high the
 * Moon's ground is. Worked out away from the server's thread, once for each place, and sent to those who fly.
 */
public record GroundChart(boolean moon, int x, int z, int[] biomes, byte[] data) implements CustomPacketPayload {
    public static final Type<GroundChart> TYPE = new Type<>(StellarIndustries.id("ground_chart"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GroundChart> CODEC = StreamCodec.of((b, c) -> {
        b.writeBoolean(c.moon);
        b.writeInt(c.x);
        b.writeInt(c.z);
        b.writeVarIntArray(c.biomes);
        b.writeByteArray(c.data);
    }, b -> new GroundChart(b.readBoolean(), b.readInt(), b.readInt(), b.readVarIntArray(256), b.readByteArray(ChartPlan.CELLS * 2)));

    private record Key(boolean moon, int x, int z) {
    }

    private static final int KEPT = 12;
    /** Somebody who stands higher than this on the Moon sees more than the loaded chunks. */
    private static final int HIGH = MoonTerrain.LEVEL + 130;
    private static final Map<Key, CompletableFuture<GroundChart>> MADE = new LinkedHashMap<>();
    private static final Map<UUID, Key[]> HAVE = new HashMap<>();

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().registerLarge(TYPE, CODEC, 1 << 20);
        ServerPlayConnectionEvents.DISCONNECT.register((connection, server) -> HAVE.remove(connection.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            MADE.clear();
            HAVE.clear();
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            ServerLevel moon = server.getTickCount() % 40 == 7 ? server.getLevel(Places.MOON) : null;
            if (moon != null) {
                for (ServerPlayer p : moon.players()) {
                    if (p.getY() > HIGH && !p.isPassenger()) {
                        need(p, moon, p.getBlockX(), p.getBlockZ());
                    }
                }
            }
        });
    }

    /** Makes sure that this person has a picture of the land around this place. Does nothing when they do. */
    public static void need(ServerPlayer player, ServerLevel level, int x, int z) {
        boolean moon = level.dimension().equals(Places.MOON);
        if (!moon && !level.dimension().equals(Level.OVERWORLD) || player.connection == null || !ServerPlayNetworking.canSend(player, TYPE)) {
            return;
        }
        int step = 64; // the same picture does for all places close to each other
        Key key = new Key(moon, Math.floorDiv(x, step) * step + step / 2, Math.floorDiv(z, step) * step + step / 2);
        Key[] have = HAVE.computeIfAbsent(player.getUUID(), id -> new Key[2]);
        Key old = have[moon ? 1 : 0];
        if (key.equals(old) || old != null && moon && !player.isPassenger() && Math.hypot(old.x - x, old.z - z) < 1500) {
            return;
        }
        have[moon ? 1 : 0] = key;
        UUID id = player.getUUID();
        make(level, key).whenComplete((chart, failed) -> level.getServer().execute(() -> {
            if (chart == null) {
                StellarIndustries.LOGGER.warn("No picture of the land around {} {}", key.x, key.z, failed);
                return;
            }
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (p != null && HAVE.get(id) != null && key.equals(HAVE.get(id)[moon ? 1 : 0])) {
                ServerPlayNetworking.send(p, chart);
            }
        }));
    }

    private static CompletableFuture<GroundChart> make(ServerLevel level, Key key) {
        CompletableFuture<GroundChart> made = MADE.get(key);
        if (made == null) {
            ChunkGenerator generator = level.getChunkSource().getGenerator();
            if (key.moon) {
                made = CompletableFuture.supplyAsync(() -> moon(generator instanceof MoonGenerator m ? m.terrain() : new MoonTerrain(0), key), Util.backgroundExecutor());
            } else {
                RandomState random = level.getChunkSource().randomState();
                Registry<Biome> names = level.registryAccess().lookupOrThrow(Registries.BIOME);
                made = CompletableFuture.supplyAsync(() -> earth(generator.getBiomeSource().createCachingResolver(random), names, key), Util.backgroundExecutor());
            }
            MADE.put(key, made);
            if (MADE.size() > KEPT) {
                MADE.remove(MADE.keySet().iterator().next());
            }
        }
        return made;
    }

    private static GroundChart earth(NoiseBiomeResolver resolver, Registry<Biome> names, Key key) {
        byte[] data = new byte[ChartPlan.CELLS];
        Int2IntOpenHashMap places = new Int2IntOpenHashMap();
        IntArrayList biomes = new IntArrayList();
        places.defaultReturnValue(-1);
        for (int level = 0; level < ChartPlan.LEVELS; level++) {
            for (int j = 0; j < ChartPlan.SIZE; j++) {
                for (int i = 0; i < ChartPlan.SIZE; i++) {
                    // well above the ground, where no cave has a biome of its own
                    Biome b = resolver.getNoiseBiome(ChartPlan.at(key.x, level, i, false) >> 2, 50, ChartPlan.at(key.z, level, j, false) >> 2).value();
                    int id = names.getId(b), place = places.get(id);
                    if (place < 0) {
                        place = Math.min(biomes.size(), 255);
                        if (place == biomes.size()) {
                            biomes.add(id);
                        }
                        places.put(id, place);
                    }
                    data[ChartPlan.cell(level, i, j)] = (byte) place;
                }
            }
        }
        return new GroundChart(false, key.x, key.z, biomes.toIntArray(), data);
    }

    private static GroundChart moon(MoonTerrain terrain, Key key) {
        byte[] data = new byte[ChartPlan.CELLS * 2];
        for (int level = 0; level < ChartPlan.LEVELS; level++) {
            for (int j = 0; j < ChartPlan.SIZE; j++) {
                for (int i = 0; i < ChartPlan.SIZE; i++) {
                    int x = ChartPlan.at(key.x, level, i, true), z = ChartPlan.at(key.z, level, j, true), cell = ChartPlan.cell(level, i, j);
                    data[cell] = (byte) terrain.roughly(x, z, ChartPlan.metres(level, true));
                    data[ChartPlan.CELLS + cell] = (byte) (255 * terrain.sea(x, z));
                }
            }
        }
        return new GroundChart(true, key.x, key.z, new int[0], data);
    }

    @Override
    public Type<GroundChart> type() {
        return TYPE;
    }
}
