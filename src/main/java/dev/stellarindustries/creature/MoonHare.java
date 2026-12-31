package dev.stellarindustries.creature;

import dev.stellarindustries.registry.SIEntities;
import dev.stellarindustries.registry.SITags;
import dev.stellarindustries.journal.Journal;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Lies in the dust and looks like it, until somebody comes too near. Likes carrots, which it has never seen before. */
public final class MoonHare extends TamableAnimal {
    private static final EntityDataAccessor<Boolean> HIDDEN = SynchedEntityData.defineId(MoonHare.class, EntityDataSerializers.BOOLEAN);
    private int calm;
    /** Belongs to the client: how it moves right now. */
    public @Nullable Object looks;

    public MoonHare(EntityType<? extends MoonHare> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return createAnimalAttributes().add(Attributes.MAX_HEALTH, 8).add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.JUMP_STRENGTH, 0.36).add(Attributes.FALL_DAMAGE_MULTIPLIER, 0);
    }

    public static boolean canStart(EntityType<MoonHare> type, ServerLevelAccessor level, EntitySpawnReason why, BlockPos pos, RandomSource random) {
        return level.getBlockState(pos.below()).is(SITags.MOON_GROUND);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new Frozen(this, this::hidden));
        goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        goalSelector.addGoal(2, new PanicGoal(this, 1.9));
        goalSelector.addGoal(3, new TemptGoal(this, 1.1, this::isFood, true));
        goalSelector.addGoal(4, new AvoidEntityGoal<>(this, Player.class, p -> !isTame() && !isFood(p.getMainHandItem()), 8, 1.3, 1.8, p -> true));
        goalSelector.addGoal(5, new BreedGoal(this, 1));
        goalSelector.addGoal(6, new FollowOwnerGoal(this, 1.3, 7, 2.5f));
        goalSelector.addGoal(7, new RandomStrollGoal(this, 1));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(HIDDEN, false);
    }

    public boolean hidden() {
        return entityData.get(HIDDEN);
    }

    public void hide(boolean hidden) {
        entityData.set(HIDDEN, hidden);
        calm = 0;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (isTame() || isBaby() || isInLove()) {
            if (hidden()) {
                hide(false);
            }
        } else if (hidden()) {
            Player near = level.getNearestPlayer(this, 4.2);
            boolean quiet = near == null || near.isSpectator() || near.isCrouching() && (isFood(near.getMainHandItem()) || distanceToSqr(near) > 3);
            if (!quiet || hurtTime > 0) {
                hide(false);
                Vec3 away = near == null ? Vec3.ZERO : position().subtract(near.position()).multiply(1, 0, 1).normalize();
                setDeltaMovement(away.x * 0.42, 0.42, away.z * 0.42);
                getNavigation().stop();
            } else if (++calm > 1600 && random.nextInt(400) == 0) {
                hide(false);
            }
        } else if (onGround() && level.getNearestPlayer(this, 11) == null) {
            if (++calm > 90 && random.nextInt(50) == 0) {
                hide(true);
            }
        } else {
            calm = 0;
        }
        if (!hidden() && onGround() && getNavigation().isInProgress() && random.nextInt(14) == 0) {
            getJumpControl().jump(); // it leaps rather than walks
        }
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(ItemTags.RABBIT_FOOD);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (isFood(held) && !isTame()) {
            usePlayerItem(player, hand, held);
            if (!level().isClientSide()) {
                hide(false);
                if (random.nextInt(3) == 0) {
                    tame(player);
                    if (player instanceof ServerPlayer p) {
                        Journal.happened(p, "tamed_hare");
                    }
                    getNavigation().stop();
                    level().broadcastEntityEvent(this, (byte) 7);
                } else {
                    level().broadcastEntityEvent(this, (byte) 6);
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (isFood(held) && getHealth() < getMaxHealth()) {
            usePlayerItem(player, hand, held);
            heal(4);
            return InteractionResult.SUCCESS;
        }
        InteractionResult usual = super.mobInteract(player, hand);
        if (!usual.consumesAction() && isTame() && isOwnedBy(player)) {
            if (!level().isClientSide()) {
                setOrderedToSit(!isOrderedToSit());
                getNavigation().stop();
            }
            return InteractionResult.SUCCESS;
        }
        return usual;
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        MoonHare young = SIEntities.MOON_HARE.create(level, EntitySpawnReason.BREEDING);
        if (young != null && isTame()) {
            young.setOwnerReference(getOwnerReference());
            young.setTame(true, true);
        }
        return young;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.RABBIT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.RABBIT_DEATH;
    }
}
