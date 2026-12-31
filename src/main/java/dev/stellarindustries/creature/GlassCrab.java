package dev.stellarindustries.creature;

import dev.stellarindustries.registry.SITags;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/** Goes sideways around whoever it has seen, to pinch from behind. Its shell flashes in the light, which gives it away. */
public final class GlassCrab extends Monster {
    private static final byte FLASH = 101;
    /** Belongs to the client. */
    public @Nullable Object looks;
    /** Ticks since the last flash, on the client. */
    public int sinceFlash = 100;

    public GlassCrab(EntityType<? extends GlassCrab> type, Level level) {
        super(type, level);
        xpReward = 5;
    }

    public static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 16).add(Attributes.ARMOR, 6).add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 20)
                .add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.FALL_DAMAGE_MULTIPLIER, 0);
    }

    /** In tunnels and pits at any time, outside only by night. */
    static boolean dark(ServerLevelAccessor level, BlockPos pos) {
        return level.getDifficulty() != Difficulty.PEACEFUL && level.getBlockState(pos.below()).is(SITags.MOON_GROUND)
                && (level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ()) > pos.getY() + 3 || level.getLevel().isDarkOutside()) && level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos) == 0;
    }

    public static boolean canStart(EntityType<GlassCrab> type, ServerLevelAccessor level, EntitySpawnReason why, BlockPos pos, RandomSource random) {
        return EntitySpawnReason.isSpawner(why) || dark(level, pos) && random.nextInt(3) == 0;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new Circle());
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.7));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private final class Circle extends Goal {
        private int wait, flash = 30;

        Circle() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return getTarget() != null && getTarget().isAlive();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity to = getTarget();
            if (to == null) {
                return;
            }
            getLookControl().setLookAt(to, 60, 30);
            Vec3 way = position().subtract(to.position()).multiply(1, 0, 1), look = Vec3.directionFromRotation(0, to.getYRot());
            double far = way.length(), seen = far < 0.1 ? 0 : way.normalize().dot(look); // 1 when looked at, -1 behind the back
            wait--;
            flash--;
            if (seen > 0.7 && far < 14 && flash <= 0 && hasLineOfSight(to)) {
                flash = 50 + random.nextInt(50);
                level().broadcastEntityEvent(GlassCrab.this, FLASH);
            }
            if (far < 1.9 && wait <= 0 && Math.abs(to.getY() - getY()) < 1.6) {
                wait = 24;
                swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
                doHurtTarget((ServerLevel) level(), to);
                Vec3 back = way.normalize().scale(0.35);
                setDeltaMovement(back.x, 0.12, back.z);
                return;
            }
            if (tickCount % 4 == 0) {
                double now = Math.atan2(way.z, way.x), behind = Math.atan2(-look.z, -look.x), turn = Math.atan2(Math.sin(behind - now), Math.cos(behind - now));
                double radius = seen > 0.2 ? Math.max(4.2, far * 0.85) : seen > -0.5 ? 2.8 : 0.6, next = now + Math.clamp(turn, -0.8, 0.8);
                getNavigation().moveTo(to.getX() + Math.cos(next) * radius, to.getY(), to.getZ() + Math.sin(next) * radius, wait > 8 ? 0.8 : seen < -0.4 ? 1.35 : 1.15);
            }
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == FLASH) {
            sinceFlash = 0;
        } else {
            super.handleEntityEvent(id);
        }
    }

    @Override
    public void tick() {
        super.tick();
        sinceFlash++;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.GLASS.hitSound().orElseThrow().value();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.GLASS.breakSound().orElseThrow().value();
    }
}
