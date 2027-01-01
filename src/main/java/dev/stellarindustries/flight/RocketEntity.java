package dev.stellarindustries.flight;

import com.mojang.serialization.Codec;
import dev.stellarindustries.core.flight.Body;
import dev.stellarindustries.core.flight.FlightClock;
import dev.stellarindustries.core.flight.FlightPath;
import dev.stellarindustries.core.flight.FlightPhase;
import dev.stellarindustries.core.flight.FlightTimes;
import dev.stellarindustries.core.flight.RocketSpec;
import dev.stellarindustries.core.flight.Stop;
import dev.stellarindustries.station.Stations;
import dev.stellarindustries.journal.Journal;
import dev.stellarindustries.fall.Pads;
import dev.stellarindustries.life.Gear;
import dev.stellarindustries.network.FlightPayloads;
import dev.stellarindustries.registry.SIItems;
import dev.stellarindustries.world.LaunchPadBlock;
import dev.stellarindustries.world.GroundChart;
import dev.stellarindustries.world.MoonGenerator;
import dev.stellarindustries.world.Places;
import dev.stellarindustries.world.Prints;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PositionPath;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * A rocket, and the flight it is on. The whole state of a flight is kept in the ship and saved with it. So a flight that is broken
 * off, by leaving the game or by a crash, simply goes on where it stopped when the ship is loaded again.
 */
public final class RocketEntity extends Entity {
    /** Phase and ticks in one number, set when a phase begins. Onlookers count on from there by themselves. */
    private static final EntityDataAccessor<Integer> STAMP = SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ROUTE = SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PACE = SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockPos> BASE = SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Float> BUILT = SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> BASE_LIFT = SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.FLOAT);

    public static final int SEATS = 4;
    /** What the tank holds, in thousandths of a bucket. */
    public static final int TANK = 8000;
    /** Chunks around the landing place that must be there before the ship comes down. */
    private static final int LANDING_CHUNKS = 3;
    private static final int LONGEST_WAIT = 1200;
    private static final Codec<List<UUID>> CREW = UUIDUtil.CODEC.listOf();

    /** Set by the client: the clock of the flight the player is on, so that ship, sky and camera never disagree. */
    public static Function<RocketEntity, @Nullable FlightClock> clientClock = rocket -> null;

    private final FlightClock clock = new FlightClock(FlightPhase.BOARDING, 0);
    private RocketSpec spec = RocketSpec.TIER_1;
    private float fuel = 1;
    private int rate = 1;
    private int waited;
    /** The ground at the landing place is there, and everybody on board can see it. */
    private boolean landingReady;
    private double baseX, baseY, baseZ;
    /** Where the ship last stood on each body, so that it comes back to the same pad. */
    private @Nullable BlockPos padEarth, padMoon;
    /** Whose stations it flies to: whoever sat in front when it was launched. */
    private @Nullable UUID pilot;
    private float arrivalSun;
    private final Set<UUID> crew = new LinkedHashSet<>();
    private final Set<UUID> seesGround = new HashSet<>();
    private int hits;
    private int abandoned;
    /** Sent by Number Seven to fetch somebody. It flies away again by itself once it has brought them home. */
    private boolean rescue;
    /** The emergency suit under the seat has not been used yet. */
    private boolean spareSuit = true;

    public RocketEntity(EntityType<? extends RocketEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    // ---- what others ask ------------------------------------------------------------------------------------

    public FlightPhase phase() {
        return clock().phase();
    }

    public FlightClock clock() {
        FlightClock shared = level().isClientSide() ? clientClock.apply(this) : null;
        return shared != null ? shared : clock;
    }

    public boolean flying() {
        return phase().flying();
    }

    public float fuel() {
        return fuel;
    }

    public int fuelLevel() {
        return Math.round(fuel * TANK);
    }

    /** What the tank must hold to get to the other body and home again. */
    public int fuelForReturn() {
        return (int) Math.min(TANK, Math.ceil(2 * spec.burn(cost(), 0) * TANK));
    }

    /** @return how much of it went in */
    public int refuel(int mb) {
        int n = Math.min(mb, TANK - fuelLevel());
        fuel = (fuelLevel() + n) / (float) TANK;
        tell();
        return n;
    }

    /** How far it is put together, 1 for a whole ship. */
    public float built() {
        return entityData.get(BUILT);
    }

    /** One that is being put together stays only while somebody works on it. */
    public void build(float part) {
        if (part == 0) {
            fuel = 0;
        }
        abandoned = 0;
        entityData.set(BUILT, part);
    }

    public FlightTimes times() {
        return path().times();
    }

    public Stop from() {
        return Stop.byNumber(entityData.get(ROUTE) & 15);
    }

    public Stop to() {
        return Stop.byNumber(entityData.get(ROUTE) >> 4);
    }

    private void route(Stop from, Stop to) {
        entityData.set(ROUTE, from.number() | to.number() << 4);
        path = null;
    }

    /** Puts it where it is at this moment of the flight. */
    private void place() {
        FlightPath path = path();
        setPos(baseX + path.beside(clock.phase(), clock.ticks()), baseY + path.climb(clock.phase(), clock.ticks()), baseZ);
    }

    private double cost() {
        return from().costTo(to());
    }

    private @Nullable FlightPath path;
    private int pathOf = -1;

    public FlightPath path() {
        int key = entityData.get(ROUTE) << 4 | entityData.get(PACE);
        if (path == null || pathOf != key) {
            path = new FlightPath(from(), to(), entityData.get(PACE));
            pathOf = key;
        }
        return path;
    }

    public Vec3 base() {
        return new Vec3(baseX, baseY, baseZ);
    }

    // ---- server ---------------------------------------------------------------------------------------------

    /** Puts the ship on the ground, ready for boarding. */
    public void standOn(double x, double y, double z) {
        setBase(x, y, z);
        setPos(x, y, z);
        Stop here = here();
        route(here, elsewhere(here));
        rememberPad(here);
        begin(FlightPhase.BOARDING, 0);
    }

    private Stop here() {
        Stop here = Places.stop(level().dimension(), baseZ);
        return here == null ? Stop.EARTH : here;
    }

    /** Where most people want to go from there. */
    private static Stop elsewhere(Stop here) {
        return here == Stop.EARTH ? Stop.MOON : here == Stop.MOON_STATION ? Stop.MOON : Stop.EARTH;
    }

    /** Comes down out of the sky to somebody who is stuck, with just enough in the tank to go home. */
    public void fetch(double x, double z) {
        ServerLevel level = (ServerLevel) level();
        rescue = true;
        setBase(x, ground(level, Mth.floor(x), Mth.floor(z)), z);
        Stop here = here();
        route(elsewhere(here), here);
        setPace(1);
        fuel = (float) Math.min(1, spec.burn(cost(), 0) * 1.1);
        begin(FlightPhase.LANDING, times().ticksAt(FlightPhase.LANDING, path().script().out ? 132.5 : 101.5));
        place();
    }

    public boolean isRescue() {
        return rescue;
    }

    /** See {@link FlightTimes#pace}. */
    public void setPace(int pace) {
        entityData.set(PACE, pace);
    }

    private void rememberPad(Stop here) {
        BlockPos at = BlockPos.containing(baseX, baseY + 0.01, baseZ);
        if (here == Stop.EARTH) {
            padEarth = at;
        } else if (here == Stop.MOON) {
            padMoon = at;
        }
    }

    private void setBase(double x, double y, double z) {
        baseX = x;
        baseY = y;
        baseZ = z;
        entityData.set(BASE, new BlockPos(Mth.floor(x), Mth.floor(y), Mth.floor(z)));
        entityData.set(BASE_LIFT, (float) (y - Math.floor(y)));
    }

    private void begin(FlightPhase phase, int ticks) {
        quietly(phase, ticks);
        tell();
    }

    private void quietly(FlightPhase phase, int ticks) {
        clock.set(phase, ticks);
        entityData.set(STAMP, phase.ordinal() << 20 | ticks);
        waited = 0;
    }

    public RocketSpec.Verdict check() {
        return spec.check(1, cost(), 0, fuel);
    }

    /** Something a person on board asked for. */
    public void act(ServerPlayer who, int what) {
        switch (what) {
            case FlightPayloads.Act.LAUNCH, FlightPayloads.Act.LAUNCH_IN_FULL -> launch(who, what == FlightPayloads.Act.LAUNCH_IN_FULL);
            case FlightPayloads.Act.ABORT -> {
                if (clock.phase() == FlightPhase.IGNITION) {
                    begin(FlightPhase.BOARDING, 0);
                }
            }
            case FlightPayloads.Act.NEXT_STOP, FlightPayloads.Act.LAST_STOP -> {
                if (clock.phase() == FlightPhase.BOARDING) {
                    int n = Stop.ALL.size(), step = what == FlightPayloads.Act.NEXT_STOP ? 1 : n - 1, at = Stop.ALL.indexOf(to());
                    do {
                        at = (at + step) % n;
                    } while (!Stop.leads(from(), Stop.ALL.get(at)));
                    route(from(), Stop.ALL.get(at));
                    tell();
                }
            }
            case FlightPayloads.Act.SEES_GROUND -> seesGround.add(who.getUUID());
            case FlightPayloads.Act.HURRY, FlightPayloads.Act.NO_HURRY -> {
                boolean hurry = what == FlightPayloads.Act.HURRY && clock.phase() == FlightPhase.CRUISE && times().mayHurry(path().second(clock.phase(), clock.ticks()));
                if (hurry != rate > 1) {
                    rate = hurry ? 4 : 1;
                    tell();
                }
            }
            default -> {
                if (what >= FlightPayloads.Act.CHOOSE && what < FlightPayloads.Act.CHOOSE + Stop.ALL.size() && clock.phase() == FlightPhase.BOARDING) {
                    Stop to = Stop.byNumber(what - FlightPayloads.Act.CHOOSE);
                    if (Stop.ALL.contains(to) && Stop.leads(from(), to)) {
                        route(from(), to);
                        tell();
                    }
                }
            }
        }
    }

    public boolean launch(@Nullable ServerPlayer who, boolean inFull) {
        if (clock.phase() != FlightPhase.BOARDING || !(level() instanceof ServerLevel level) || Places.stop(level.dimension(), baseZ) == null) {
            return false;
        }
        if (who != null && who.hasInfiniteMaterials()) {
            fuel = 1;
        }
        pilot = who != null ? who.getUUID() : pilot;
        if (to().station() && (who == null || lacksKit(who)) || !check().canGo() || !level.canSeeSky(BlockPos.containing(baseX, baseY + 9, baseZ))) {
            tell();
            return false;
        }
        ServerLevel there = destination(level);
        arrivalSun = there == null ? 0 : there.environmentAttributes().getDimensionValue(EnvironmentAttributes.SUN_ANGLE);
        if (entityData.get(PACE) != 2) {
            Flights flights = Flights.of(level.getServer());
            boolean known = !inFull && !getPassengers().isEmpty();
            for (Entity e : getPassengers()) {
                known &= !(e instanceof ServerPlayer p) || flights.hasFlown(p.getUUID(), to());
            }
            setPace(known ? 1 : 0);
        }
        begin(FlightPhase.IGNITION, 0);
        return true;
    }

    private @Nullable ServerLevel destination(ServerLevel from) {
        return from.getServer().getLevel(Places.level(to()));
    }

    /** Whoever wants to go to a station has to have one there, or bring one. */
    private boolean lacksKit(ServerPlayer who) {
        return Stations.of(who.level().getServer()).dock(who.getUUID(), to().body()) == null && !who.hasInfiniteMaterials() && who.getInventory().countItem(SIItems.STATION_KIT) == 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            clientTick();
            return;
        }
        if (hits > 0 && tickCount % 40 == 0) {
            hits--;
        }
        if (built() < 1 && ++abandoned > 200) {
            discard();
            return;
        }
        if (clock.phase() == FlightPhase.BOARDING) {
            if (rescue && from() == Stop.EARTH && getPassengers().isEmpty() && ++waited > 100) {
                fuel = 1;
                route(Stop.EARTH, Stop.MOON);
                launch(null, false);
            }
            return;
        }
        boolean ready = true;
        if (clock.phase().ordinal() >= FlightPhase.ASCENT.ordinal() && clock.phase().ordinal() < FlightPhase.LANDING.ordinal()) {
            boolean ground = prepareLanding(level);
            if (ground != landingReady) {
                landingReady = ground;
                tell();
            }
            ready = ground && (clock.phase() != FlightPhase.APPROACH || waited % times().round() == 0);
            if (rate > 1 && !times().mayHurry(path().second(clock.phase(), clock.ticks()))) {
                rate = 1;
                tell();
            }
        }
        for (int i = 0; i < rate; i++) {
            if (clock.tick(times(), ready)) {
                if (phaseBegins(level)) {
                    return; // this ship went on in another world
                }
                break;
            }
        }
        if (clock.ticks() >= times().of(clock.phase())) {
            waited++;
        }
        place();
        if (clock.over(times())) {
            arrive();
        } else if (tickCount % 20 == 0) {
            tell();
        }
    }

    /** Has the landing place made while the ship is still far away. True when the next phase may begin as far as the ground is concerned. */
    private boolean prepareLanding(ServerLevel level) {
        ServerLevel there = clock.phase() == FlightPhase.APPROACH ? level : destination(level);
        if (there == null) {
            return true;
        }
        int[] site = landingSite(there);
        ChunkPos middle = new ChunkPos(site[0] >> 4, site[1] >> 4);
        if (tickCount % 20 == 0 || clock.ticks() == 0) {
            there.getChunkSource().addTicketWithRadius(Flights.LANDING_TICKET, middle, LANDING_CHUNKS + 2);
        }
        FlightPhase phase = clock.phase();
        if (phase == FlightPhase.ASCENT && clock.ticks() % 40 == 0) { // and the piece of space it passes through
            ServerLevel space = level.getServer().getLevel(Places.SPACE);
            if (space != null) {
                Vec3 slot = slot();
                space.getChunkSource().addTicketWithRadius(Flights.LANDING_TICKET, new ChunkPos(Mth.floor(slot.x) >> 4, Mth.floor(slot.z) >> 4), 3);
            }
        }
        if (phase != FlightPhase.APPROACH) { // in orbit around the other body there is time to wait
            return true;
        }
        for (int x = -LANDING_CHUNKS; x <= LANDING_CHUNKS; x++) {
            for (int z = -LANDING_CHUNKS; z <= LANDING_CHUNKS; z++) {
                if (!there.getChunkSource().hasChunk(middle.x() + x, middle.z() + z)) {
                    return false;
                }
            }
        }
        if (phase == FlightPhase.APPROACH && waited < LONGEST_WAIT) {
            for (Entity e : getPassengers()) {
                if (e instanceof ServerPlayer p && !seesGround.contains(p.getUUID())) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Every ship has a place of its own in space, far from all others. */
    private Vec3 slot() {
        long h = getUUID().getLeastSignificantBits();
        return new Vec3(((h & 1023) - 512) * 256 + 0.5, 128, ((h >>> 10 & 1023) - 512) * 256 + 0.5);
    }

    private int[] landingSite(ServerLevel there) {
        if (to().station()) {
            BlockPos dock = Stations.of(there.getServer()).found(pilot == null ? getUUID() : pilot, to().body());
            return new int[]{dock.getX(), dock.getZ()};
        }
        Body to = to().body();
        BlockPos known = to == Body.MOON ? padMoon : padEarth;
        if (known == null) {
            BlockPos from = to == Body.MOON ? padEarth : padMoon;
            int x = from == null ? 0 : from.getX(), z = from == null ? 0 : from.getZ();
            if (to == Body.MOON && there.getChunkSource().getGenerator() instanceof MoonGenerator moon) {
                int[] flat = moon.terrain().landingSite(x / 4, z / 4);
                known = new BlockPos(flat[0], 0, flat[1]);
                padMoon = known;
            } else {
                known = new BlockPos(x * 4, 0, z * 4);
                padEarth = known;
            }
        }
        return new int[]{known.getX(), known.getZ()};
    }

    /** Only bare ground is marked by the jet, not a pad or a floor. */
    private void scour(ServerLevel level, boolean feet) {
        if (Places.airless(level.dimension())) {
            Prints.ship(level, baseX, baseY, baseZ, feet);
        }
    }

    /** @return true when the ship left this world, so that this object is no longer the ship */
    private boolean phaseBegins(ServerLevel level) {
        FlightPhase phase = clock.phase();
        rate = 1;
        boolean moves = phase == FlightPhase.ORBIT || phase == FlightPhase.APPROACH; // then it speaks up from there
        if (moves) {
            quietly(phase, clock.ticks());
        } else {
            begin(phase, clock.ticks());
        }
        switch (phase) {
            case ARRIVAL -> scour(level, true);
            case ASCENT -> {
                scour(level, false);
                ShipMark.lose(this);
                RocketSpec.Verdict verdict = check();
                if (verdict.canGo()) {
                    fuel = (float) Math.max(0, fuel - spec.burn(cost(), 0));
                }
                for (Entity e : getPassengers()) {
                    if (e instanceof ServerPlayer p) {
                        remember(p);
                    }
                    crew.add(e.getUUID());
                }
                if (to().station() && level.getServer().getPlayerList().getPlayer(pilot == null ? getUUID() : pilot) instanceof ServerPlayer p && Stations.of(level.getServer()).dock(p.getUUID(), to().body()) == null) {
                    if (!p.hasInfiniteMaterials()) {
                        p.getInventory().clearOrCountMatchingItems(s -> s.is(SIItems.STATION_KIT), false, 1, p.inventoryMenu.getCraftSlots());
                    }
                    Stations.of(level.getServer()).found(p.getUUID(), to().body());
                }
            }
            case ORBIT -> {
                if (rescue && getPassengers().isEmpty()) {
                    discard();
                    return true;
                }
                ServerLevel space = level.getServer().getLevel(Places.SPACE);
                if (space != null) {
                    Vec3 slot = slot();
                    return moveTo(space, slot.x, slot.y, slot.z);
                }
            }
            case APPROACH -> {
                ServerLevel there = destination(level);
                if (there != null) {
                    int[] site = landingSite(there);
                    seesGround.clear();
                    if (to().station() && Stations.of(level.getServer()).dock(pilot == null ? getUUID() : pilot, to().body()) instanceof BlockPos dock) {
                        Stations.of(level.getServer()).build(there, dock);
                        return moveTo(there, site[0] + 0.5, dock.getY() + LaunchPadBlock.THICKNESS, site[1] + 0.5);
                    }
                    return moveTo(there, site[0] + 0.5, ground(there, site[0], site[1]), site[1] + 0.5);
                }
            }
            default -> {
            }
        }
        return false;
    }

    /** The height the legs will stand on. */
    private static double ground(ServerLevel level, int x, int z) {
        int top = Integer.MIN_VALUE;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                top = Math.max(top, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + i, z + j));
            }
        }
        BlockPos plate = new BlockPos(x, top - 1, z);
        return LaunchPadBlock.complete(level, plate) ? plate.getY() + LaunchPadBlock.THICKNESS : top;
    }

    private boolean moveTo(ServerLevel to, double x, double y, double z) {
        setBase(x, y, z);
        Vec3 at = new Vec3(x + path().beside(clock.phase(), clock.ticks()), y + path().climb(clock.phase(), clock.ticks()), z);
        Entity moved = teleport(new TeleportTransition(to, at, Vec3.ZERO, 0, 0, Relative.ROTATION, TeleportTransition.DO_NOTHING));
        if (moved instanceof RocketEntity ship) {
            ship.tell();
        }
        return moved != this;
    }

    private void arrive() {
        Stop here = to();
        setPos(baseX, baseY, baseZ);
        if (level() instanceof ServerLevel level) {
            Set<UUID> aboard = new HashSet<>();
            getPassengers().forEach(e -> {
                aboard.add(e.getUUID());
                if (e instanceof ServerPlayer p && here == Stop.EARTH && from().body() == Body.MOON) {
                    Journal.happened(p, "back_from_moon");
                }
            });
            crew.removeAll(aboard);
            aboard.forEach(id -> Flights.of(level.getServer()).hasLanded(id, here));
            Flights.of(level.getServer()).landedWithout(crew, level.dimension(), position().add(beside(0)));
            crew.clear();
        }
        route(here, elsewhere(here));
        rememberPad(here);
        begin(FlightPhase.BOARDING, 0);
    }

    /** Tells everybody on board how the flight stands. */
    private void tell() {
        if (level().isClientSide()) {
            return;
        }
        for (Entity e : getPassengers()) {
            if (e instanceof ServerPlayer p) {
                tell(p);
            }
        }
    }

    private void tell(ServerPlayer p) {
        if (p.connection == null || !ServerPlayNetworking.canSend(p, FlightPayloads.State.TYPE)) {
            return;
        }
        FlightPath path = path();
        if (clock.phase().ordinal() < FlightPhase.APPROACH.ordinal() && clock.phase() != FlightPhase.BOARDING && level() instanceof ServerLevel here && destination(here) instanceof ServerLevel there) {
            arrivalSun = there.environmentAttributes().getDimensionValue(EnvironmentAttributes.SUN_ANGLE); // it moves on while one flies
        }
        if (clock.phase() != FlightPhase.BOARDING && level() instanceof ServerLevel here) { // so that the land below stays this land when it is out of reach
            if (clock.phase().ordinal() <= FlightPhase.ASCENT.ordinal() && !from().station()) {
                GroundChart.need(p, here, Mth.floor(baseX), Mth.floor(baseZ));
            } else if (!to().station() && clock.phase() != FlightPhase.IGNITION) {
                ServerLevel there = clock.phase().ordinal() >= FlightPhase.APPROACH.ordinal() ? here : destination(here);
                if (there != null) {
                    int[] site = landingSite(there);
                    GroundChart.need(p, there, site[0], site[1]);
                }
            }
        }
        ServerPlayNetworking.send(p, new FlightPayloads.State(getId(), path.from().id(), path.to().id(), clock.phase().ordinal(), clock.ticks(), rate,
                entityData.get(PACE), baseX, baseY, baseZ, fuel, check().ordinal(), arrivalSun, waited, landingReady, to().station() && lacksKit(p)));
    }

    public boolean isCrew(UUID player) {
        return crew.contains(player);
    }

    // ---- getting in and out ---------------------------------------------------------------------------------

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (player.isSecondaryUseActive() || flying() || built() < 1) {
            return InteractionResult.PASS;
        }
        if (!level().isClientSide()) {
            return player.startRiding(this) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < SEATS && passenger instanceof Player;
    }

    @Override
    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        if (passenger instanceof ServerPlayer p) {
            tell(p);
        }
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (passenger instanceof ServerPlayer p && clock.phase() == FlightPhase.BOARDING) {
            ShipMark.leave(p, this);
            remember(p);
            Gear gear = Gear.of(p);
            if (spareSuit && Places.airless(level().dimension()) && !gear.closed() && gear.shell().isEmpty() && !p.hasInfiniteMaterials()) { // every ship carries one
                spareSuit = false;
                gear.with(Gear.SHELL, new ItemStack(SIItems.EMERGENCY_SUIT)).on(p);
                p.sendOverlayMessage(Component.translatable("message.stellar_industries.emergency"));
            }
        }
    }

    @Override
    public void onRemoval(RemovalReason reason) {
        super.onRemoval(reason);
        if (reason.shouldDestroy() && !level().isClientSide()) {
            ShipMark.lose(this);
        }
    }

    private void remember(ServerPlayer p) {
        Body here = Places.body(level().dimension());
        if (here != null) {
            Pads.remember(p, here, BlockPos.containing(baseX, baseY, baseZ));
        }
    }

    /** Clear of the legs and of the bell of the engine. */
    private static Vec3 beside(int k) {
        return new Vec3(k == 0 ? 4.2 : k == 1 ? -4.2 : 0, 0, k == 2 ? 4.2 : k == 3 ? -4.2 : 0);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        for (int k = 0; k < 4; k++) {
            Vec3 at = new Vec3(baseX, baseY, baseZ).add(beside(k));
            for (double up = 0; up <= 1.5; up += 0.5) {
                Vec3 to = at.add(0, up, 0);
                if (level().noCollision(passenger, passenger.getDimensions(passenger.getPose()).makeBoundingBox(to))) {
                    return to;
                }
            }
        }
        return super.getDismountLocationForPassenger(passenger);
    }

    // ---- the ship as a thing in the world -------------------------------------------------------------------

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (isRemoved() || built() < 1 || clock.phase() != FlightPhase.BOARDING || !(source.getEntity() instanceof Player player) || isVehicle()) {
            return false;
        }
        if (!player.hasInfiniteMaterials() && ++hits < 4) {
            return true;
        }
        if (!player.hasInfiniteMaterials() && !rescue) {
            spawnAtLocation(level, new ItemStack(SIItems.ROCKET_T1));
        }
        discard();
        return true;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return !flying() && (other == null || !hasPassenger(other));
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 1200 * 1200;
    }

    /** The place always follows from the flight, so whatever a packet says about it is ignored. */
    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return new InterpolationHandler.NoOpInterpolationHandler() {
            @Override
            public boolean interpolateTo(@Nullable PositionPath position, float yRot, float xRot, boolean hasRotation) {
                return true;
            }
        };
    }

    private void clientTick() {
        FlightClock now = clock();
        if (now == clock && clock.phase() != FlightPhase.BOARDING) {
            clock.tick(times(), false);
        }
        FlightPath path = path();
        FlightPhase phase = now.phase();
        Stop here = Places.stop(level().dimension(), baseZ);
        boolean right = here == switch (phase.where()) {
            case ORIGIN -> path.from();
            case SPACE -> null;
            case DESTINATION -> path.to();
        };
        if (right) {
            setPos(baseX + path.beside(phase, now.ticks()), baseY + path.climb(phase, now.ticks()), baseZ);
        }
    }

    // ---- data -----------------------------------------------------------------------------------------------

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        data.define(STAMP, 0);
        data.define(ROUTE, Stop.EARTH.number() | Stop.MOON.number() << 4);
        data.define(PACE, 0);
        data.define(BASE, BlockPos.ZERO);
        data.define(BASE_LIFT, 0f);
        data.define(BUILT, 1f);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> what) {
        super.onSyncedDataUpdated(what);
        if (!level().isClientSide()) {
            return;
        }
        if (what.equals(STAMP)) {
            int stamp = entityData.get(STAMP);
            clock.set(FlightPhase.values()[stamp >> 20], stamp & 0xFFFFF);
        } else if (what.equals(BASE) || what.equals(BASE_LIFT)) {
            BlockPos b = entityData.get(BASE);
            baseX = b.getX() + 0.5;
            baseY = b.getY() + entityData.get(BASE_LIFT);
            baseZ = b.getZ() + 0.5;
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        boolean toMoon = in.getBooleanOr("to_moon", true); // until 0.1.0-beta.2
        route(Stop.byId(in.getStringOr("from", toMoon ? "earth" : "moon")), Stop.byId(in.getStringOr("to", toMoon ? "moon" : "earth")));
        pilot = in.read("pilot", UUIDUtil.CODEC).orElse(null);
        entityData.set(PACE, in.getIntOr("pace", 0));
        setBase(in.getDoubleOr("base_x", getX()), in.getDoubleOr("base_y", getY()), in.getDoubleOr("base_z", getZ()));
        fuel = in.getFloatOr("fuel", 1);
        entityData.set(BUILT, in.getFloatOr("built", 1));
        rescue = in.getBooleanOr("rescue", false);
        spareSuit = in.getBooleanOr("spare_suit", true);
        arrivalSun = in.getFloatOr("arrival_sun", 0);
        padEarth = in.read("pad_earth", BlockPos.CODEC).orElse(null);
        padMoon = in.read("pad_moon", BlockPos.CODEC).orElse(null);
        crew.clear();
        crew.addAll(in.read("crew", CREW).orElse(List.of()));
        FlightPhase phase = FlightPhase.byId(in.getStringOr("phase", "boarding"));
        int ticks = in.getIntOr("ticks", 0);
        clock.set(phase, ticks);
        entityData.set(STAMP, phase.ordinal() << 20 | ticks);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        out.putInt("format_version", 1);
        out.putString("phase", clock.phase().id());
        out.putInt("ticks", clock.ticks());
        out.putString("from", from().id());
        out.putString("to", to().id());
        out.storeNullable("pilot", UUIDUtil.CODEC, pilot);
        out.putInt("pace", entityData.get(PACE));
        out.putDouble("base_x", baseX);
        out.putDouble("base_y", baseY);
        out.putDouble("base_z", baseZ);
        out.putFloat("fuel", fuel);
        out.putFloat("built", built());
        out.putBoolean("rescue", rescue);
        out.putBoolean("spare_suit", spareSuit);
        out.putFloat("arrival_sun", arrivalSun);
        out.storeNullable("pad_earth", BlockPos.CODEC, padEarth);
        out.storeNullable("pad_moon", BlockPos.CODEC, padMoon);
        out.store("crew", CREW, new ArrayList<>(crew));
    }
}
