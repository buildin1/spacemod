package dev.stellarindustries.boss;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A drill that flies after somebody. It cannot turn sharply, it breaks on a wall, and a blow brings it down. */
public final class DrillBolt extends Projectile {
    private static final int LIFE = 110;
    private @Nullable LivingEntity prey;

    public DrillBolt(EntityType<? extends DrillBolt> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    void after(Entity owner, LivingEntity prey, Vec3 way) {
        setOwner(owner);
        this.prey = prey;
        setDeltaMovement(way);
        look();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
    }

    private void look() {
        Vec3 v = getDeltaMovement();
        setYRot((float) Math.toDegrees(Math.atan2(-v.x, v.z)));
        setXRot((float) -Math.toDegrees(Math.atan2(v.y, Math.hypot(v.x, v.z))));
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server) {
            Vec3 v = getDeltaMovement();
            if (prey != null && prey.isAlive() && tickCount < LIFE - 30) {
                Vec3 want = prey.position().add(0, 1, 0).subtract(position()).normalize();
                double fast = Math.min(0.62, v.length() + 0.02);
                setDeltaMovement(v.normalize().scale(0.86).add(want.scale(0.14)).normalize().scale(fast));
            }
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() == HitResult.Type.ENTITY && hit instanceof net.minecraft.world.phys.EntityHitResult e) {
                e.getEntity().hurtServer(server, damageSources().mobProjectile(this, getOwner() instanceof LivingEntity l ? l : null), 5);
                burst(server);
                return;
            }
            if (hit.getType() != HitResult.Type.MISS || tickCount > LIFE) {
                burst(server);
                return;
            }
            look();
        } else if (tickCount % 2 == 0) {
            level().addParticle(ParticleTypes.SMOKE, getX(), getY() + 0.25, getZ(), 0, 0, 0);
        }
        setPos(position().add(getDeltaMovement()));
    }

    private void burst(ServerLevel level) {
        level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.2, getZ(), 1, 0, 0, 0, 0);
        level.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.7f, 1.5f);
        discard();
    }

    @Override
    protected boolean canHitEntity(Entity e) {
        return super.canHitEntity(e) && !(e instanceof Boss) && !(e instanceof DrillBolt);
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        burst(level);
        return true;
    }
}
