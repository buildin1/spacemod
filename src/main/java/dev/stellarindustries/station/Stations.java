package dev.stellarindustries.station;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.core.flight.Body;
import dev.stellarindustries.core.world.StationPlan;
import dev.stellarindustries.machine.MachineEntity;
import dev.stellarindustries.registry.SIBlocks;
import dev.stellarindustries.registry.SIFluids;
import dev.stellarindustries.registry.SIMachines;
import dev.stellarindustries.world.Places;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Who has a station where. They all float in the world of space, far apart from each other and in a row for each body, so a station
 * nobody is at costs nothing. Everybody may have one around each body.
 */
public final class Stations extends SavedData {
    /** Blocks between two stations, and the height of their decks. */
    private static final int APART = 2048, HEIGHT = 64;

    private record Station(UUID owner, String body, int number, boolean built) {
        static final Codec<Station> CODEC = RecordCodecBuilder.create(i -> i.group(UUIDUtil.STRING_CODEC.fieldOf("owner").forGetter(Station::owner), Codec.STRING.fieldOf("body").forGetter(Station::body),
                Codec.INT.fieldOf("number").forGetter(Station::number), Codec.BOOL.fieldOf("built").forGetter(Station::built)).apply(i, Station::new));
    }

    private static final Codec<Stations> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.INT.fieldOf("format_version").forGetter(s -> 1), Station.CODEC.listOf().fieldOf("stations").forGetter(s -> List.copyOf(s.all))).apply(i, (v, all) -> new Stations(all)));
    private static final SavedDataType<Stations> TYPE = new SavedDataType<>(StellarIndustries.id("stations"), () -> new Stations(List.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
    private final List<Station> all;

    private Stations(List<Station> all) {
        this.all = new ArrayList<>(all);
    }

    public static Stations of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    private int find(UUID owner, Body body) {
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).owner.equals(owner) && all.get(i).body.equals(body.id())) {
                return i;
            }
        }
        return -1;
    }

    /** The plate in the middle of the pad of somebody's station, or null when they have none there. */
    public @Nullable BlockPos dock(UUID owner, Body body) {
        int i = find(owner, body);
        return i < 0 ? null : place(body, all.get(i).number);
    }

    private static BlockPos place(Body body, int number) {
        return new BlockPos(number * APART + 8, HEIGHT, (body == Body.MOON ? Places.MOON_STATIONS : Places.EARTH_STATIONS) + 8);
    }

    /** Where the pad of the station next to this place is. */
    public static int[] near(double x, Body body) {
        BlockPos at = place(body, (int) Math.round((x - 8) / APART));
        return new int[]{at.getX(), at.getZ()};
    }

    public BlockPos found(UUID owner, Body body) {
        BlockPos there = dock(owner, body);
        if (there != null) {
            return there;
        }
        int number = (int) all.stream().filter(s -> s.body.equals(body.id())).count();
        all.add(new Station(owner, body.id(), number, false));
        setDirty();
        return place(body, number);
    }

    /** Sets the first part up where it was founded, once. */
    public void build(ServerLevel space, BlockPos dock) {
        for (int i = 0; i < all.size(); i++) {
            Station s = all.get(i);
            if (!s.built && place(s.body.equals("moon") ? Body.MOON : Body.EARTH, s.number).equals(dock)) {
                unfold(space, dock);
                all.set(i, new Station(s.owner, s.body, s.number, true));
                setDirty();
                return;
            }
        }
    }

    public static void unfold(ServerLevel level, BlockPos dock) {
        for (StationPlan.Piece p : StationPlan.pieces()) {
            BlockPos at = dock.offset(p.x(), p.y(), p.z());
            BlockState state = state(p);
            level.setBlock(at, state, Block.UPDATE_CLIENTS);
            if (level.getBlockEntity(at) instanceof MachineEntity m) {
                if (m.type.capacity > 0) {
                    m.power.set(m.power.capacity());
                }
                if (p.what() == StationPlan.Stuff.SEALER || p.what() == StationPlan.Stuff.TANK) {
                    m.tanks.getFirst().put(SIFluids.LIQUID_OXYGEN, m.tanks.getFirst().size());
                }
            } else if (p.what() == StationPlan.Stuff.CHEST) {
                RandomizableContainer.setBlockEntityLootTable(level, level.getRandom(), at, ResourceKey.create(Registries.LOOT_TABLE, StellarIndustries.id("chests/station_supplies")));
            }
        }
    }

    private static BlockState state(StationPlan.Piece p) {
        Direction inwards = p.x() > 0 ? Direction.WEST : Direction.EAST;
        return switch (p.what()) {
            case AIR -> Blocks.AIR.defaultBlockState();
            case WALL -> SIBlocks.ALUMINUM_BLOCK.defaultBlockState();
            case TRIM -> Blocks.CONCRETE.pick(DyeColor.ORANGE).defaultBlockState();
            case FLOOR -> Blocks.CONCRETE.pick(DyeColor.WHITE).defaultBlockState();
            case GLASS -> Blocks.GLASS.defaultBlockState();
            case FRAME -> SIBlocks.AIRLOCK_FRAME.defaultBlockState();
            case CONTROLLER -> SIBlocks.AIRLOCK_CONTROLLER.defaultBlockState();
            case PAD -> SIBlocks.LAUNCH_PAD.defaultBlockState();
            case LAMP -> Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
            case WIRE -> SIBlocks.ALUMINUM_WIRE.defaultBlockState();
            case PANEL -> SIMachines.SOLAR_PANEL.defaultBlockState();
            case BATTERY -> SIMachines.BATTERY_BOX.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, inwards);
            case SEALER -> SIMachines.OXYGEN_SEALER.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, inwards);
            case TANK -> SIMachines.FLUID_TANK.defaultBlockState();
            case PUMP -> SIMachines.FUEL_PUMP.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, inwards);
            case CHEST -> Blocks.CHEST.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, inwards);
            case BENCH -> Blocks.CRAFTING_TABLE.defaultBlockState();
            case BED_FOOT -> Blocks.BED.pick(DyeColor.LIGHT_BLUE).defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT);
            case BED_HEAD -> Blocks.BED.pick(DyeColor.LIGHT_BLUE).defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD);
        };
    }
}
