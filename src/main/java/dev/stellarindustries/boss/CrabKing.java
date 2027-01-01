package dev.stellarindustries.boss;

import dev.stellarindustries.core.world.BasePlan;
import dev.stellarindustries.creature.HollowSuit;
import dev.stellarindustries.registry.SIBlocks;
import dev.stellarindustries.registry.SIEntities;
import dev.stellarindustries.registry.SIItems;
import dev.stellarindustries.world.CrumblingRock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The Lunar Mech-Crab King: the mining machine of the old base. Nothing gets through its shell. But it is heavy, and the ground of its
 * cave is hollow in places: whoever makes it jump there sees it lie on its back, with the hatch in its belly open.
 */
public final class CrabKing extends Boss {
    public static final Move SLEEP = new Move("sleep", 200), WAKE = new Move("wake", 70), WALK = new Move("walk", 44), SLAM = new Move("slam", 74), SWEEP = new Move("sweep", 62), LAMPS = new Move("lamps", 150),
            CALL = new Move("call", 60), STUN = new Move("stun", 190), CLIMB = new Move("climb", 46), BREAK = new Move("break", 70), MEND = new Move("mend", 340);
    private static final List<Move> MOVES = List.of(SLEEP, WAKE, WALK, SLAM, SWEEP, LAMPS, CALL, STUN, CLIMB, BREAK, MEND);
    /** Ticks of a slam: up from, down at. Of a sweep: from, to. */
    public static final int UP = 22, DOWN = 48, SWEEP_FROM = 26, SWEEP_TO = 42, LIGHT_FROM = 22, CLIMB_UP = 12, CLIMB_DOWN = 38;
    /** How fast the ring of dust runs, in blocks a tick, and how far. */
    public static final double RING_SPEED = 0.55, RING_FAR = 13;
    public static final double REACH = 8.5;

    private static final EntityDataAccessor<Vector3fc> SPOT = SynchedEntityData.defineId(CrabKing.class, EntityDataSerializers.VECTOR3);
    /** For a slam and a climb: where it goes up, where it comes down. */
    private Vec3 from = Vec3.ZERO, to = Vec3.ZERO;
    private boolean falls;
    private int slams, seen, last = -1, before = -1;
    private final Set<UUID> hit = new HashSet<>();

    public CrabKing(EntityType<? extends CrabKing> type, Level level) {
        super(type, level, BossEvent.BossBarColor.YELLOW);
    }

    public static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 220).add(Attributes.ARMOR, 6).add(Attributes.ATTACK_DAMAGE, 9).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.FOLLOW_RANGE, 40)
                .add(Attributes.STEP_HEIGHT, 1.6).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FALL_DAMAGE_MULTIPLIER, 0);
    }

    @Override
    protected double base() {
        return 220;
    }

    @Override
    protected List<Move> moves() {
        return MOVES;
    }

    @Override
    protected double range() {
        return 24;
    }

    @Override
    protected Move sleeping() {
        return SLEEP;
    }

    @Override
    protected Move waking() {
        return WAKE;
    }

    @Override
    protected void registerGoals() { // it does what its moves say
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(SPOT, new Vector3f());
    }

    /** Where the light of its lamps falls, while they search. */
    public Vec3 spot() {
        return new Vec3(new Vector3f(entityData.get(SPOT)));
    }

    // ---- what comes next ----

    @Override
    protected Move next(ServerLevel level, Move was) {
        if (was == SLAM && falls) {
            return STUN;
        }
        if (was == STUN) {
            return CLIMB;
        }
        if (was == MEND) {
            return SLEEP;
        }
        if (phase() == 0 && getHealth() <= getMaxHealth() * 0.5f) {
            phase(1);
            return BREAK;
        }
        if (was != WALK && !(was == CLIMB || was == WAKE || was == BREAK)) {
            return WALK;
        }
        List<ServerPlayer> people = people(level);
        if (people.isEmpty()) {
            return WALK;
        }
        double d = flat(people.getFirst().position().subtract(position()));
        // it never does the same thing three times, and it jumps often enough for whoever has understood
        int slam = 5, sweep = d < REACH + 1 ? 5 : 0, lamps = d > 6 ? 4 : 2, call = suits(level) == 0 && tickCount > 200 ? 3 : 0;
        for (int i = 0; i < 12; i++) {
            int n = random.nextInt(slam + sweep + lamps + call);
            int pick = n < slam ? 0 : n < slam + sweep ? 1 : n < slam + sweep + lamps ? 2 : 3;
            if (pick == last && (pick == before || pick != 0)) {
                continue;
            }
            before = last;
            last = pick;
            return pick == 0 ? SLAM : pick == 1 ? SWEEP : pick == 2 ? LAMPS : CALL;
        }
        before = last;
        last = 0;
        return SLAM;
    }

    private int suits(ServerLevel level) {
        return level.getEntitiesOfClass(HollowSuit.class, getBoundingBox().inflate(24, 10, 24), Entity::isAlive).size();
    }

    @Override
    protected void forget(ServerLevel level) {
        start(MEND);
        for (HollowSuit s : level.getEntitiesOfClass(HollowSuit.class, getBoundingBox().inflate(30, 12, 30), s -> s.entityTags().contains("called"))) {
            s.discard();
        }
    }

    // ---- what it does ----

    @Override
    protected void during(ServerLevel level, Move m, int t) {
        ServerPlayer near = people(level).stream().findFirst().orElse(null);
        setTarget(near);
        if (m != SLAM && m != CLIMB) {
            setNoGravity(false);
        }
        if (m != WALK && m != MEND) {
            setDeltaMovement(getDeltaMovement().multiply(0.6, 1, 0.6));
        }
        switch (m.name()) {
            case "sleep" -> {
                if (near != null && near.position().distanceTo(Vec3.atBottomCenterOf(home())) < 13) {
                    start(WAKE);
                    say(SoundEvents.IRON_GOLEM_REPAIR, 2, 0.5f);
                }
            }
            case "wake" -> {
                turnTo(near, 3);
                if (t == 34) {
                    say(SoundEvents.RAVAGER_ROAR, 2.4f, 0.55f);
                }
            }
            case "walk" -> walk(near);
            case "slam" -> slam(level, near, t);
            case "sweep" -> sweep(level, near, t);
            case "lamps" -> lamps(level, near, t);
            case "call" -> call(level, near, t);
            case "stun" -> {
                if (t == 0) {
                    say(SoundEvents.ANVIL_LAND, 1.6f, 0.5f);
                } else if (t == m.length() - 34) {
                    say(SoundEvents.IRON_GOLEM_REPAIR, 2, 0.8f);
                }
            }
            case "climb" -> {
                if (t == 0) {
                    from = position();
                    to = Vec3.atBottomCenterOf(home());
                }
                fly(t, CLIMB_UP, CLIMB_DOWN, 5);
                if (t == CLIMB_DOWN) {
                    land(level);
                }
            }
            case "break" -> {
                if (t == 26) {
                    level.explode(this, getX(), getY() + 3, getZ(), 2, Level.ExplosionInteraction.NONE);
                    level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 4, getZ(), 40, 1.6, 0.8, 1.6, 0.05);
                    say(SoundEvents.RAVAGER_ROAR, 2.4f, 0.45f);
                }
            }
            case "mend" -> mend(level, t);
            default -> throw new IllegalStateException(m.name());
        }
    }

    private static double flat(Vec3 v) {
        return Math.hypot(v.x, v.z);
    }

    private void say(SoundEvent what, float loud, float pitch) {
        level().playSound(null, getX(), getY() + 2, getZ(), what, SoundSource.HOSTILE, loud, pitch);
    }

    private void turnTo(@Nullable Entity who, float most) {
        if (who != null) {
            turnTo(who.position(), most);
        }
    }

    private void turnTo(Vec3 p, float most) {
        float want = (float) Math.toDegrees(Math.atan2(-(p.x - getX()), p.z - getZ()));
        setYRot(Mth.approachDegrees(getYRot(), want, most));
        yBodyRot = yHeadRot = getYRot();
    }

    /** Its yard ends where its body would stand in the wall. */
    private Vec3 inside(Vec3 p, double far) {
        Vec3 h = Vec3.atBottomCenterOf(home()), d = p.subtract(h).multiply(1, 0, 1);
        return h.add(d.lengthSqr() > far * far ? d.normalize().scale(far) : d);
    }

    private void walk(@Nullable ServerPlayer near) {
        Vec3 goal = near == null ? Vec3.atBottomCenterOf(home()) : inside(near.position(), 11.5);
        Vec3 way = goal.subtract(position()).multiply(1, 0, 1);
        turnTo(near == null ? goal : near.position(), 5);
        double fast = phase() > 0 ? 0.25 : 0.19, far = way.length(), want = near == null ? 1 : 5;
        Vec3 go = far > want ? way.scale(fast / far) : far < want - 2 && near != null ? way.scale(-0.1 / Math.max(far, 0.1)) : Vec3.ZERO;
        setDeltaMovement(go.x, getDeltaMovement().y - 0.04, go.z);
    }

    /** Along a bow from one place to another. */
    private void fly(int t, int up, int down, double high) {
        if (t < up || t > down) {
            return;
        }
        double s = (t - up + 1) / (double) (down - up + 1);
        setNoGravity(true);
        setDeltaMovement(Vec3.ZERO);
        Vec3 p = from.lerp(to, s);
        setPos(p.x, p.y + high * 4 * s * (1 - s), p.z);
        fallDistance = 0;
    }

    private void slam(ServerLevel level, @Nullable ServerPlayer near, int t) {
        if (t == 0) {
            hit.clear();
            falls = false;
            say(SoundEvents.PISTON_EXTEND, 2, 0.5f);
        }
        if (t < UP) {
            turnTo(near, 6);
        }
        if (t == UP) {
            from = position();
            Vec3 goal = inside(near == null ? from : near.position(), 12);
            BlockPos hollow = hollow(level, goal);
            falls = hollow != null;
            to = falls ? new Vec3(hollow.getX() + 0.5, home().getY(), hollow.getZ() + 0.5) : new Vec3(goal.x, home().getY(), goal.z);
            if (++slams % 4 == 0 && !falls && near != null) { // when nobody has understood yet, it shows them by itself
                BlockPos b = nearestHollow(level, goal);
                if (b != null) {
                    falls = true;
                    to = new Vec3(b.getX() + 0.5, home().getY(), b.getZ() + 0.5);
                }
            }
            say(SoundEvents.RAVAGER_ATTACK, 2, 0.5f);
        }
        fly(t, UP, DOWN, 7);
        if (t == DOWN) {
            land(level);
            if (falls) {
                CrumblingRock.crash(level, BlockPos.containing(to).below(), 4.7);
                setDeltaMovement(0, -0.55, 0);
                start(STUN);
            }
        }
        if (t >= DOWN) {
            ring(level, (t - DOWN) * RING_SPEED);
        }
    }

    /** All that happens where it comes down. */
    private void land(ServerLevel level) {
        setNoGravity(false);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1.4, 1, 1.4), e -> e != this && !(e instanceof HollowSuit))) {
            e.hurtServer(level, damageSources().mobAttack(this), 10);
            Vec3 away = e.position().subtract(position()).multiply(1, 0, 1);
            away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
            throwUp(e, away.scale(0.7), 0.3);
            hit.add(e.getUUID());
        }
        BlockState ground = level.getBlockState(home().below());
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground.isAir() ? SIBlocks.MOON_DUST.defaultBlockState() : ground), getX(), home().getY() + 0.2, getZ(), 160, 2.6, 0.2, 2.6, 0.3);
        say(SoundEvents.GENERIC_EXPLODE.value(), 2, 0.6f);
        say(SoundEvents.ANVIL_LAND, 1.4f, 0.4f);
    }

    private static void throwUp(LivingEntity e, Vec3 way, double up) {
        e.setDeltaMovement(way.x, up, way.z);
        e.syncVelocity = true;
    }

    /** The ring of dust that runs out from where it landed. Whoever is off the ground lets it pass below. */
    private void ring(ServerLevel level, double r) {
        if (r > RING_FAR) {
            return;
        }
        Vec3 c = new Vec3(to.x, home().getY(), to.z);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(RING_FAR, 3, RING_FAR), e -> e != this && !(e instanceof HollowSuit))) {
            double d = flat(e.position().subtract(c));
            if (Math.abs(d - r) < 0.9 && e.getY() - c.y < 0.7 && e.getY() - c.y > -1.5 && hit.add(e.getUUID())) {
                e.hurtServer(level, damageSources().mobAttack(this), 4);
                throwUp(e, e.position().subtract(c).multiply(1, 0, 1).normalize().scale(0.25), 0.44);
            }
        }
    }

    /** The middle of a hollow whose thin roof, or whose hole, is under most of its body when it lands there. */
    private @Nullable BlockPos hollow(ServerLevel level, Vec3 at) {
        int n = 0, all = 0;
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                all++;
                if (weak(level, BlockPos.containing(at.x + x, home().getY() - 1, at.z + z))) {
                    n++;
                }
            }
        }
        return n * 2 < all ? null : nearestHollow(level, at);
    }

    private static boolean weak(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.is(SIBlocks.CRUMBLING_ROCK) || s.isAir() && level.getBlockState(p.below(2)).isAir();
    }

    private @Nullable BlockPos nearestHollow(ServerLevel level, Vec3 at) {
        BlockPos best = null;
        for (double[] c : BasePlan.crusts()) {
            BlockPos p = new BlockPos(Mth.floor(home().getX() + c[0] - BasePlan.RING_X), home().getY(), Mth.floor(home().getZ() + c[1] - BasePlan.RING_Z));
            if (weak(level, p.below()) && (best == null || p.distToCenterSqr(at) < best.distToCenterSqr(at))) {
                best = p;
            }
        }
        return best;
    }

    private void sweep(ServerLevel level, @Nullable ServerPlayer near, int t) {
        if (t == 0) {
            hit.clear();
            say(SoundEvents.GRINDSTONE_USE, 2, 0.5f);
        }
        if (t < SWEEP_FROM - 4) {
            turnTo(near, 7);
        }
        if (t >= SWEEP_FROM && t <= SWEEP_TO) {
            double s = (t - SWEEP_FROM) / (double) (SWEEP_TO - SWEEP_FROM), a = sweepAngle(s);
            Vec3 way = Vec3.directionFromRotation(0, getYRot() + (float) a);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(REACH, 1, REACH), e -> e != this && !(e instanceof HollowSuit))) {
                Vec3 d = e.position().subtract(position());
                if (flat(d) < REACH && Math.abs(d.y) < 3 && d.multiply(1, 0, 1).normalize().dot(way) > 0.93 && hit.add(e.getUUID())) {
                    e.hurtServer(level, damageSources().mobAttack(this), 8);
                    throwUp(e, way.scale(0.5), 0.22);
                }
            }
            for (double r : phase() > 0 ? new double[]{5.2, 7.6} : new double[]{6.6}) {
                BlockPos p = BlockPos.containing(getX() + way.x * r, home().getY() - 1, getZ() + way.z * r);
                BlockState s0 = level.getBlockState(p);
                if (s0.is(SIBlocks.MOON_DUST) || s0.is(SIBlocks.MOON_BASALT) || s0.is(SIBlocks.MOON_ROCK)) {
                    level.setBlockAndUpdate(p, SIBlocks.HOT_GROOVE.defaultBlockState());
                }
                level.sendParticles(ParticleTypes.LAVA, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 2, 0.2, 0, 0.2, 0);
            }
            if (t % 5 == 0) {
                say(SoundEvents.GRINDSTONE_USE, 2, 1.3f);
            }
        }
    }

    /** From its right to its left, in degrees against its front. */
    public static double sweepAngle(double s) {
        return 75 - 150 * s;
    }

    private void lamps(ServerLevel level, @Nullable ServerPlayer near, int t) {
        if (t == 0) {
            seen = 0;
            Vec3 p = position().add(Vec3.directionFromRotation(0, getYRot()).scale(5));
            entityData.set(SPOT, new Vector3f((float) p.x, home().getY(), (float) p.z));
            say(SoundEvents.BEACON_ACTIVATE, 2, 0.7f);
        }
        turnTo(near, 2.4f);
        if (t < LIGHT_FROM || near == null) {
            return;
        }
        Vec3 spot = spot(), way = near.position().subtract(spot);
        double fast = Math.min(phase() > 0 ? 0.2 : 0.165, way.length());
        Vec3 now = way.lengthSqr() < 1e-4 ? spot : spot.add(way.normalize().scale(fast));
        entityData.set(SPOT, now.toVector3f());
        boolean lit = flat(way) < 1.7;
        seen = lit ? seen + 1 : Math.max(0, seen - 1);
        if (lit && seen % 5 == 1) {
            level.playSound(null, near.blockPosition(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.HOSTILE, 1, 0.8f + seen * 0.05f);
        }
        if (seen >= 18 && t < LAMPS.length() - 12) {
            seen = -14;
            for (int k = -1; k <= 1; k += 2) {
                if (k < 0 || phase() > 0) {
                    DrillBolt b = new DrillBolt(SIEntities.DRILL_BOLT, level);
                    Vec3 side = Vec3.directionFromRotation(0, getYRot() + 90 * k), front = Vec3.directionFromRotation(-20, getYRot() + 14 * k);
                    b.setPos(getX() + side.x * 1.6 + front.x * 4, getY() + 4.4, getZ() + side.z * 1.6 + front.z * 4);
                    b.after(this, near, front.scale(0.3));
                    level.addFreshEntity(b);
                }
            }
            say(SoundEvents.CROSSBOW_SHOOT, 2, 0.5f);
        }
    }

    private void call(ServerLevel level, @Nullable ServerPlayer near, int t) {
        turnTo(near, 3);
        if (t == 0) {
            say(SoundEvents.BELL_RESONATE, 2, 0.6f);
        }
        if (t == 34) {
            int n = met() == 1 ? 1 : 3;
            double a = random.nextDouble() * Math.PI * 2;
            for (int i = 0; i < n; i++) {
                double b = a + i * Math.PI * 2 / n;
                Vec3 p = inside(position().add(Math.cos(b) * 7, 0, Math.sin(b) * 7), 13);
                HollowSuit s = SIEntities.HOLLOW_SUIT.create(level, EntitySpawnReason.MOB_SUMMONED);
                if (s != null) {
                    s.snapTo(p.x, home().getY(), p.z, random.nextInt(360), 0);
                    s.addTag("called");
                    s.setTarget(near);
                    level.addFreshEntity(s);
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, SIBlocks.MOON_DUST.defaultBlockState()), p.x, p.y + 0.3, p.z, 50, 0.4, 0.5, 0.4, 0.08);
                }
            }
        }
    }

    /** Alone again, it goes back to its place and lays the stones of its yard where they belong. */
    private void mend(ServerLevel level, int t) {
        Vec3 h = Vec3.atBottomCenterOf(home());
        if (getY() < home().getY() - 1) {
            setPos(h.x, h.y, h.z);
        }
        Vec3 way = h.subtract(position()).multiply(1, 0, 1);
        setDeltaMovement(way.length() > 0.3 ? way.normalize().scale(0.14) : Vec3.ZERO);
        turnTo(h.add(Math.cos(t * 0.03) * 9, 0, Math.sin(t * 0.03) * 9), 3);
        double[][] all = BasePlan.crusts();
        int each = MEND.length() / all.length, which = Math.min(all.length - 1, t / each), step = t % each;
        double[] c = all[which];
        int r = (int) Math.ceil(c[2]), wide = 2 * r + 1, cells = wide * wide;
        for (int i = cells * step / each; i < cells * (step + 1) / each; i++) {
            double x = i % wide - r, z = i / wide - r;
            BlockPos top = BlockPos.containing(home().getX() + Math.floor(c[0]) + x - BasePlan.RING_X, home().getY() - 1, home().getZ() + Math.floor(c[1]) + z - BasePlan.RING_Z);
            for (int down = 1; down >= 0; down--) {
                BlockPos p = top.below(down);
                if (Math.hypot(Math.floor(c[0]) + x + 0.5 - c[0], Math.floor(c[1]) + z + 0.5 - c[1]) < c[2] && level.getBlockState(p).isAir()) {
                    level.setBlockAndUpdate(p, SIBlocks.CRUMBLING_ROCK.defaultBlockState());
                    if (i % 4 == 0) {
                        level.playSound(null, p, SoundEvents.DEEPSLATE.placeSound().orElseThrow().value(), SoundSource.BLOCKS, 0.7f, 0.8f);
                    }
                }
            }
        }
    }

    // ---- its shell ----

    /** Lying on its back with its hatch open. */
    public boolean open() {
        return move() == STUN && since() > 12;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurtServer(level, source, amount);
        }
        if (source.getEntity() == this || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypes.IN_WALL) || source.getEntity() instanceof HollowSuit || move() == WAKE || move() == BREAK || move() == MEND) {
            return false;
        }
        if (move() == SLEEP) {
            start(WAKE);
            return false;
        }
        if (!open()) {
            if (source.getEntity() != null) {
                say(SoundEvents.SHIELD_BLOCK.value(), 1.2f, 0.6f);
                Vec3 at = source.getSourcePosition() == null ? position() : position().add(source.getSourcePosition().subtract(position()).multiply(1, 0, 1).normalize().scale(2.4));
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, getY() + 2.6, at.z, 8, 0.3, 0.4, 0.3, 0.2);
            }
            amount *= 0.12f;
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    protected void tickDeath() {
        deathTime++;
        setDeltaMovement(0, getDeltaMovement().y, 0);
        if (level() instanceof ServerLevel level) {
            if (deathTime % 14 == 0 && deathTime < 90) {
                level.sendParticles(ParticleTypes.EXPLOSION, getRandomX(0.6), getY() + 1 + random.nextDouble() * 3, getRandomZ(0.6), 2, 0.3, 0.3, 0.3, 0);
                say(SoundEvents.ANVIL_LAND, 1, 0.5f + random.nextFloat() * 0.3f);
            }
            if (deathTime >= 100 && !isRemoved()) {
                level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.5, getZ(), 80, 1.8, 1, 1.8, 0.05);
                level.broadcastEntityEvent(this, (byte) 60);
                wayOut(level);
                remove(Entity.RemovalReason.KILLED);
            }
        }
    }

    /** Nothing guards the vault any more: its door opens, and so does the shaft that leads from it to the surface. */
    private void wayOut(ServerLevel level) {
        for (BlockPos p : BlockPos.betweenClosed(home().offset(-1, 0, 14), home().offset(1, 20, 34))) {
            if (level.getBlockState(p).is(SIBlocks.BASE_SEAL) && !level.getBlockTicks().hasScheduledTick(p, SIBlocks.BASE_SEAL)) {
                SIBlocks.BASE_SEAL.open(level, p.immutable());
            }
        }
    }

    @Override
    protected List<ItemStack> gifts() {
        return List.of(new ItemStack(SIItems.SEPARATION_BLUEPRINT), new ItemStack(SIItems.CRAB_BEARING), new ItemStack(SIItems.CRAB_RELIC_CASE));
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.RAVAGER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.6f;
    }
}
