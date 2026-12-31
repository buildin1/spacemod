package dev.stellarindustries.flight;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.world.Places;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Nobody gets lost. A person who flies alone is saved together with the ship. This class looks after those who left while others flew
 * on: when they come back they sit in their ship again, or stand beside it if it has landed.
 */
public final class Flights extends SavedData {
    public static final TicketType LANDING_TICKET = Registry.register(BuiltInRegistries.TICKET_TYPE, StellarIndustries.id("landing"),
            new TicketType(200, TicketType.FLAG_LOADING | TicketType.FLAG_KEEP_DIMENSION_ACTIVE));

    private record Spot(ResourceKey<Level> level, Vec3 at) {
        static final Codec<Spot> CODEC = RecordCodecBuilder.create(i -> i.group(
                Level.RESOURCE_KEY_CODEC.fieldOf("level").forGetter(Spot::level), Vec3.CODEC.fieldOf("at").forGetter(Spot::at)).apply(i, Spot::new));
    }

    private static final Codec<Flights> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Spot.CODEC).xmap(Flights::new, f -> Map.copyOf(f.left));
    private static final SavedDataType<Flights> TYPE = new SavedDataType<>(StellarIndustries.id("flights"), () -> new Flights(Map.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private static final Map<UUID, Integer> JOINED = new HashMap<>();
    private final Map<UUID, Spot> left;

    private Flights(Map<UUID, Spot> left) {
        this.left = new HashMap<>(left);
    }

    public static void init() {
        // One tick after joining, because a ship that was saved with its only passenger comes back a moment after the player.
        ServerPlayerEvents.JOIN.register(player -> JOINED.put(player.getUUID(), 0));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (!JOINED.isEmpty()) {
                JOINED.replaceAll((id, ticks) -> ticks + 1);
                JOINED.entrySet().removeIf(e -> {
                    ServerPlayer player = e.getValue() > 2 ? server.getPlayerList().getPlayer(e.getKey()) : null;
                    if (player != null) {
                        cameBack(player);
                    }
                    return e.getValue() > 2;
                });
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> JOINED.clear());
    }

    public static Flights of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /** The ship has landed and these people were not on board any more. */
    void landedWithout(Collection<UUID> people, ResourceKey<Level> level, Vec3 at) {
        for (UUID id : people) {
            left.put(id, new Spot(level, at));
        }
        if (!people.isEmpty()) {
            setDirty();
        }
    }

    private static void cameBack(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        if (player.getVehicle() instanceof RocketEntity) {
            return;
        }
        Flights flights = of(server);
        Spot spot = flights.left.remove(player.getUUID());
        if (spot != null) {
            flights.setDirty();
            ServerLevel level = server.getLevel(spot.level);
            if (level != null) {
                move(player, level, spot.at);
                return;
            }
        }
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity e : level.getAllEntities()) {
                if (e instanceof RocketEntity ship && ship.flying() && ship.isCrew(player.getUUID())) {
                    move(player, level, ship.position());
                    player.startRiding(ship, true, false);
                    return;
                }
            }
        }
        if (player.level().dimension().equals(Places.SPACE)) { // no ship and no ground: home
            player.teleport(TeleportTransition.createDefault(player, TeleportTransition.DO_NOTHING));
        }
    }

    private static void move(ServerPlayer player, ServerLevel level, Vec3 at) {
        player.teleport(new TeleportTransition(level, at, Vec3.ZERO, player.getYRot(), player.getXRot(), TeleportTransition.DO_NOTHING));
    }
}
