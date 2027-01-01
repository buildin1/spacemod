package dev.stellarindustries.boss;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * What every boss shares: it does one move after another, and everybody who watches knows which one and how long it has been going
 * on, so the server decides and each client draws by itself. A boss sleeps at its place until somebody comes, grows with the number
 * of people it meets, goes back to sleep unhurt when all of them are gone, and leaves something for each of them.
 */
public abstract class Boss extends Monster {
    /** One thing a boss does. Subclasses list theirs; the number of a move is its place in that list. */
    public record Move(String name, int length) {
    }

    private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(Boss.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SINCE = SynchedEntityData.defineId(Boss.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(Boss.class, EntityDataSerializers.INT);

    /** Those whose bar somebody sees. A boss that is not ticked any more, or whose chunk has gone, cannot look after its bar itself. */
    private static final Set<Boss> SHOWN = new HashSet<>();

    private final ServerBossEvent bar;
    private final Set<UUID> met = new HashSet<>();
    private @Nullable BlockPos home;
    private int alone, ticks;
    /** Belongs to the client. */
    public @Nullable Object looks;

    protected Boss(EntityType<? extends Boss> type, Level level, BossEvent.BossBarColor colour) {
        super(type, level);
        bar = new ServerBossEvent(Mth.createInsecureUUID(random), getDisplayName(), colour, BossEvent.BossBarOverlay.NOTCHED_10);
        bar.setVisible(false);
        setPersistenceRequired();
        xpReward = 120;
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> SHOWN.removeIf(Boss::nobodyWatches));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> SHOWN.clear());
    }

    /** Takes the bar from everybody who has left: for another world, for good, by dying, or only too far away. */
    private boolean nobodyWatches() {
        for (ServerPlayer p : List.copyOf(bar.getPlayers())) {
            if (isRemoved() || p.isRemoved() || p.hasDisconnected() || p.level() != level() || p.distanceToSqr(Vec3.atCenterOf(home())) > 70 * 70) {
                bar.removePlayer(p);
            }
        }
        return bar.getPlayers().isEmpty();
    }

    /** For tests. */
    public final boolean watchedBy(ServerPlayer p) {
        return bar.getPlayers().contains(p);
    }

    protected abstract List<Move> moves();

    /** How far from its home people count as being there. */
    protected abstract double range();

    /** Called every tick of a move, from 0. */
    protected abstract void during(ServerLevel level, Move move, int tick);

    /** What comes after a move. */
    protected abstract Move next(ServerLevel level, Move before);

    protected abstract Move sleeping();

    protected abstract Move waking();

    /** Everybody has gone. */
    protected abstract void forget(ServerLevel level);

    /** For each of those who fought it. */
    protected abstract List<ItemStack> gifts();

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(MOVE, 0).define(SINCE, 0).define(PHASE, 0);
    }

    public final Move move() {
        return moves().get(Math.clamp(entityData.get(MOVE), 0, moves().size() - 1));
    }

    /** How long this move has been going on, in ticks. */
    public final int since() {
        return Math.max(0, (int) level().getGameTime() - entityData.get(SINCE));
    }

    /** Fighting, or about to. */
    public final boolean awake() {
        return move() != sleeping() && !met.isEmpty();
    }

    public final int phase() {
        return entityData.get(PHASE);
    }

    protected final void phase(int phase) {
        entityData.set(PHASE, phase);
    }

    public final void start(Move move) {
        entityData.set(MOVE, moves().indexOf(move));
        entityData.set(SINCE, (int) level().getGameTime());
        ticks = 0;
    }

    public final BlockPos home() {
        if (home == null) {
            home = blockPosition();
        }
        return home;
    }

    public final void home(BlockPos at) {
        home = at.immutable();
    }

    /** People it can fight, the nearest first. */
    protected final List<ServerPlayer> people(ServerLevel level) {
        Vec3 h = Vec3.atBottomCenterOf(home());
        return level.getPlayers(p -> p.isAlive() && !p.isCreative() && !p.isSpectator() && p.position().subtract(h).multiply(1, 0.6, 1).lengthSqr() < range() * range()).stream()
                .sorted((a, b) -> Double.compare(a.distanceToSqr(this), b.distanceToSqr(this))).toList();
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        List<ServerPlayer> people = people(level);
        boolean asleep = move() == sleeping();
        bar.setProgress(getHealth() / getMaxHealth());
        bar.setVisible(!asleep);
        for (ServerPlayer p : level.getPlayers(p -> p.distanceToSqr(Vec3.atCenterOf(home())) < 50 * 50)) {
            bar.addPlayer(p);
            SHOWN.add(this);
        }
        if (!asleep) {
            for (ServerPlayer p : people) {
                if (met.add(p.getUUID()) && met.size() > 1) {
                    grow(0.5);
                }
            }
            alone = people.isEmpty() ? alone + 1 : 0;
            if (alone > 160) {
                alone = 0;
                met.clear();
                phase(0);
                AttributeInstance health = getAttribute(Attributes.MAX_HEALTH);
                health.setBaseValue(base());
                setHealth(getMaxHealth());
                forget(level);
            }
        }
        Move m = move();
        during(level, m, ticks);
        if (move() == m && ++ticks >= m.length() && isAlive()) {
            start(asleep ? m : next(level, m));
        }
    }

    /** Its health for one person. */
    protected abstract double base();

    private void grow(double share) {
        AttributeInstance health = getAttribute(Attributes.MAX_HEALTH);
        health.setBaseValue(health.getBaseValue() + base() * share);
        heal((float) (base() * share));
    }

    public final int met() {
        return Math.max(1, met.size());
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        bar.setProgress(0);
        if (level() instanceof ServerLevel level) {
            entityData.set(SINCE, (int) level.getGameTime());
            for (UUID id : met) {
                if (level.getPlayerByUUID(id) instanceof ServerPlayer p) {
                    for (ItemStack gift : gifts()) {
                        ItemEntity e = new ItemEntity(level, getX(), getY() + getBbHeight() * 0.6, getZ(), gift);
                        Vec3 to = p.position().subtract(position()).multiply(1, 0, 1);
                        e.setDeltaMovement(to.lengthSqr() < 1 ? new Vec3(0, 0.3, 0) : to.normalize().scale(0.16).add(0, 0.28, 0));
                        e.setTarget(id); // nobody can take it from them
                        e.setUnlimitedLifetime();
                        e.setGlowingTag(true);
                        e.setPickUpDelay(40);
                        level.addFreshEntity(e);
                    }
                }
            }
        }
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        super.remove(reason);
        bar.removeAllPlayers();
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason why, @Nullable SpawnGroupData group) {
        home();
        return super.finalizeSpawn(level, difficulty, why, group);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.store("home", BlockPos.CODEC, home());
        out.putInt("phase", phase());
        out.putBoolean("asleep", move() == sleeping());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        in.read("home", BlockPos.CODEC).ifPresent(this::home);
        phase(in.getIntOr("phase", 0));
        start(in.getBooleanOr("asleep", true) ? sleeping() : waking());
    }

    // ---- too heavy for all this ----

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity other) {
    }

    @Override
    public void knockback(double strength, double x, double z, DamageSource source, float damage, boolean always) {
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }
}
