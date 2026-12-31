package dev.stellarindustries.creature;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A suit nobody is in, still on its round. A hole in its tank sends it off like a balloon. */
public final class HollowSuit extends Monster {
    private static final EntityDataAccessor<Integer> LOOSE = SynchedEntityData.defineId(HollowSuit.class, EntityDataSerializers.INT);
    public static final int FLIGHT = 74;
    private Vec3 push = Vec3.ZERO;
    /** Belongs to the client. */
    public @Nullable Object looks;

    public HollowSuit(EntityType<? extends HollowSuit> type, Level level) {
        super(type, level);
        xpReward = 6;
    }

    public static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.ARMOR, 2).add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.MOVEMENT_SPEED, 0.22).add(Attributes.FOLLOW_RANGE, 24)
                .add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.FALL_DAMAGE_MULTIPLIER, 0);
    }

    public static boolean canStart(EntityType<HollowSuit> type, ServerLevelAccessor level, EntitySpawnReason why, BlockPos pos, RandomSource random) {
        return EntitySpawnReason.isSpawner(why) || GlassCrab.dark(level, pos) && random.nextInt(4) == 0;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new Frozen(this, () -> loose() > 0));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, false));
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.8, 60));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(LOOSE, 0);
    }

    /** How long it has been flying about, 0 while it still walks. */
    public int loose() {
        return entityData.get(LOOSE);
    }

    private void burst(@Nullable Vec3 from) {
        entityData.set(LOOSE, 1);
        push = from == null ? Vec3.directionFromRotation(0, getYRot()) : position().subtract(from).multiply(1, 0, 1).normalize();
        setNoGravity(true);
        setDeltaMovement(push.x * 0.3, 0.4, push.z * 0.3);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (loose() > 0 && source.getEntity() != null) {
            amount *= 2;
        }
        Vec3 from = source.getSourcePosition();
        boolean behind = from != null && from.subtract(position()).multiply(1, 0, 1).normalize().dot(Vec3.directionFromRotation(0, yBodyRot)) < -0.45, shot = source.is(DamageTypeTags.IS_PROJECTILE);
        float left = getHealth() - amount;
        if (loose() == 0 && isAlive() && source.getEntity() != null && (behind && (shot || random.nextInt(3) == 0) || left < getMaxHealth() * 0.4f)) {
            boolean hit = super.hurtServer(level, source, Math.min(amount, Math.max(0, getHealth() - 1)));
            burst(from);
            return hit;
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        int t = loose();
        if (t == 0) {
            return;
        }
        if (t >= FLIGHT) {
            level.explode(this, getX(), getY() + 1, getZ(), 1.6f, Level.ExplosionInteraction.NONE);
            hurtServer(level, damageSources().generic(), 1000);
            return;
        }
        entityData.set(LOOSE, t + 1);
        if (t % 9 == 0 || horizontalCollision || verticalCollision) { // a balloon has no plan
            double a = random.nextDouble() * Math.PI * 2;
            push = new Vec3(Math.cos(a), getY() > level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, getBlockX(), getBlockZ()) + 7 ? -0.5 : random.nextDouble() * 0.9 - 0.3, Math.sin(a));
        }
        setDeltaMovement(getDeltaMovement().scale(0.86).add(push.scale(0.12)));
        setYRot(getYRot() + 31);
        for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(0.3))) {
            doHurtTarget(level, p);
        }
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WOLF_ARMOR_DAMAGE;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WOLF_ARMOR_BREAK.value();
    }
}
