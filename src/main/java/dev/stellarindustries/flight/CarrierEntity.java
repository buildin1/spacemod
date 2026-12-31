package dev.stellarindustries.flight;

import dev.stellarindustries.registry.SIEntities;
import dev.stellarindustries.registry.SIItems;
import dev.stellarindustries.registry.SIBlocks;
import dev.stellarindustries.world.LaunchPadBlock;
import dev.stellarindustries.world.Places;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

/**
 * The small rocket that brings Number Seven back into orbit. It counts down, climbs out of sight, and some time later a capsule with
 * what the satellite has measured comes down on a parachute.
 */
public final class CarrierEntity extends Entity {
    public static final int COUNTDOWN = 80, CLIMB = 150, AWAY = 60;
    private static final double TOP = 260, FALL = 0.32;
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(CarrierEntity.class, EntityDataSerializers.INT);
    private int age;
    private double ground;

    public CarrierEntity(EntityType<? extends CarrierEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    /** Ticks since it was lit. */
    public int age() {
        return age;
    }

    public boolean capsule() {
        return age >= COUNTDOWN + CLIMB + AWAY;
    }

    public boolean away() {
        return age >= COUNTDOWN + CLIMB && !capsule();
    }

    /** How high the rocket is after so many ticks of its climb. */
    private static double height(int ticks) {
        double t = Math.clamp((ticks - COUNTDOWN) / (double) CLIMB, 0, 1);
        return TOP * t * t * t * (1.6 - 0.6 * t);
    }

    @Override
    public void tick() {
        super.tick();
        if (age == 0) {
            ground = getY();
        }
        age++;
        if (!capsule()) {
            setPos(getX(), ground + height(age), getZ());
        }
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (age % 20 == 0) {
            entityData.set(AGE, age);
        }
        if (age < COUNTDOWN && age % 20 == 0) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.BLOCKS, 1, age == COUNTDOWN - 20 ? 1.4f : 1);
        } else if (age == COUNTDOWN) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.BLOCKS, 3, 0.5f);
        } else if (age == COUNTDOWN + CLIMB) {
            for (ServerPlayer p : level.players()) {
                if (p.distanceToSqr(getX(), p.getY(), getZ()) < 100 * 100) {
                    p.sendSystemMessage(Component.translatable("message.stellar_industries.seven.orbit").withStyle(ChatFormatting.AQUA));
                }
            }
        } else if (capsule()) {
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, getBlockX(), getBlockZ());
            if (age == COUNTDOWN + CLIMB + AWAY) {
                setPos(getX(), Math.max(top, ground) + 70, getZ());
                entityData.set(AGE, age);
            }
            if (getY() - FALL <= top + 0.05) {
                setPos(getX(), top, getZ());
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 1, 0.8f);
                spawnAtLocation(level, new ItemStack(item("flight_data")));
                discard();
            } else {
                setPos(getX(), getY() - FALL, getZ());
            }
        }
    }

    private static net.minecraft.world.item.Item item(String name) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(dev.stellarindustries.StellarIndustries.id(name));
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 400 * 400;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (age < COUNTDOWN && !isRemoved() && source.getEntity() instanceof net.minecraft.world.entity.player.Player) { // still on the ground: taken back
            spawnAtLocation(level, new ItemStack(SIItems.SATELLITE_CARRIER));
            discard();
            return true;
        }
        return false;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        data.define(AGE, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> what) {
        super.onSyncedDataUpdated(what);
        if (what.equals(AGE) && level().isClientSide() && Math.abs(entityData.get(AGE) - age) > 5) {
            ground = age == 0 ? getY() - height(entityData.get(AGE)) : ground;
            age = entityData.get(AGE);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        age = in.getIntOr("age", 0);
        ground = in.getDoubleOr("ground", getY());
        entityData.set(AGE, age);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        out.putInt("age", age);
        out.putDouble("ground", ground);
    }

    /** Set up in the middle of a launch pad, it is lit at once. */
    public static final class Item extends net.minecraft.world.item.Item {
        public Item(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            if (!(context.getLevel() instanceof ServerLevel level)) {
                return InteractionResult.SUCCESS;
            }
            BlockPos clicked = context.getClickedPos(), middle = level.getBlockState(clicked).is(SIBlocks.LAUNCH_PAD) ? LaunchPadBlock.centre(level, clicked) : null;
            String why = !level.dimension().equals(Level.OVERWORLD) || Places.airless(level.dimension()) ? "rocket.no_place" : middle == null ? "rocket.needs_pad" : !level.canSeeSky(middle.above()) ? "rocket.no_sky"
                    : !level.getEntitiesOfClass(Entity.class, new AABB(middle).inflate(0.8, 2, 0.8), e -> e instanceof RocketEntity || e instanceof CarrierEntity).isEmpty() ? "rocket.pad_taken" : null;
            CarrierEntity carrier = why == null ? SIEntities.CARRIER.create(level, EntitySpawnReason.SPAWN_ITEM_USE) : null;
            if (carrier == null) {
                if (context.getPlayer() instanceof ServerPlayer p && why != null) {
                    p.sendOverlayMessage(Component.translatable("message.stellar_industries." + why));
                }
                return InteractionResult.FAIL;
            }
            carrier.setPos(middle.getX() + 0.5, middle.getY() + LaunchPadBlock.THICKNESS, middle.getZ() + 0.5);
            level.addFreshEntity(carrier);
            context.getItemInHand().consume(1, context.getPlayer());
            return InteractionResult.SUCCESS;
        }
    }
}
