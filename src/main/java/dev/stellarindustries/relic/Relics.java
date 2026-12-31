package dev.stellarindustries.relic;

import dev.stellarindustries.registry.SIItems;
import dev.stellarindustries.registry.SITags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** What bosses leave to choose from. Each of these changes how one moves, not how hard one hits. */
public final class Relics {
    private Relics() {
    }

    // ---- magnetic boots: up metal walls, and along metal ceilings ----

    private static boolean wears(LivingEntity e) {
        return e instanceof Player p && !p.isSpectator() && !p.getAbilities().flying && e.getItemBySlot(EquipmentSlot.FEET).is(SIItems.MAGNETIC_BOOTS);
    }

    public static boolean climbs(LivingEntity e) {
        if (!wears(e)) {
            return false;
        }
        AABB box = e.getBoundingBox();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos p = BlockPos.containing(e.getX() + d.getStepX() * (box.getXsize() / 2 + 0.1), e.getY() + 0.2, e.getZ() + d.getStepZ() * (box.getZsize() / 2 + 0.1));
            if (e.level().getBlockState(p).is(SITags.MAGNETIC)) {
                return true;
            }
        }
        return false;
    }

    /** Whether somebody walks under a ceiling. Sneaking lets go. */
    public static boolean hangs(LivingEntity e) {
        if (!wears(e) || e.isShiftKeyDown() || e.onGround()) {
            return false;
        }
        AABB box = e.getBoundingBox();
        return e.level().getBlockState(BlockPos.containing(e.getX(), box.maxY + 0.45, e.getZ())).is(SITags.MAGNETIC);
    }

    // ---- blink thruster: eight blocks through the air, once a jump ----

    public static final class Blink extends Item {
        private static final double FAR = 8;
        /** Who has blinked and not landed since. Each side keeps its own. */
        private static final Map<Player, Boolean> SPENT = new WeakHashMap<>();

        public Blink(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer p)) {
                return InteractionResult.SUCCESS;
            }
            if (p.onGround() || SPENT.containsKey(p)) {
                p.sendOverlayMessage(Component.translatable(p.onGround() ? "message.stellar_industries.blink.jump" : "message.stellar_industries.blink.land"));
                return InteractionResult.FAIL;
            }
            Vec3 way = p.getLookAngle(), from = p.position();
            double far = 0;
            for (double d = 0.5; d <= FAR; d += 0.25) { // it does not go through walls
                if (!level.noCollision(p, p.getBoundingBox().move(way.scale(d)).deflate(0.02))) {
                    break;
                }
                far = d;
            }
            if (far < 1) {
                return InteractionResult.FAIL;
            }
            Vec3 speed = p.getDeltaMovement(), to = from.add(way.scale(far));
            for (double d = 0; d < far; d += 0.4) {
                server.sendParticles(ParticleTypes.REVERSE_PORTAL, from.x + way.x * d, from.y + 0.9 + way.y * d, from.z + way.z * d, 3, 0.12, 0.3, 0.12, 0.02);
            }
            p.teleportTo(to.x, to.y, to.z);
            p.setDeltaMovement(way.scale(0.35).add(0, Math.max(0, speed.y) + 0.05, 0));
            p.syncVelocity = true;
            p.resetFallDistance();
            SPENT.put(p, true);
            server.playSound(null, to.x, to.y, to.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7f, 1.7f);
            p.getCooldowns().addCooldown(p.getItemInHand(hand), 8);
            return InteractionResult.SUCCESS;
        }

        @Override
        public void inventoryTick(ItemStack stack, ServerLevel level, Entity who, EquipmentSlot slot) {
            if (who instanceof Player p && (p.onGround() || p.onClimbable() || p.isPassenger())) {
                SPENT.remove(p);
            }
        }
    }

    // ---- static gloves: things come, small creatures go ----

    public static final class Gloves extends Item {
        public Gloves(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }

        @Override
        public int getUseDuration(ItemStack stack, LivingEntity who) {
            return 72000;
        }

        @Override
        public ItemUseAnimation getUseAnimation(ItemStack stack) {
            return ItemUseAnimation.BOW;
        }

        @Override
        public void onUseTick(Level level, LivingEntity who, ItemStack stack, int left) {
            if (!(level instanceof ServerLevel server)) {
                return;
            }
            Vec3 eye = who.getEyePosition(), look = who.getLookAngle();
            List<Entity> near = level.getEntities(who, who.getBoundingBox().inflate(14), e -> e instanceof ItemEntity || e instanceof Mob m && m.getBbWidth() < 1.1f);
            for (Entity e : near) {
                Vec3 to = e.position().add(0, e.getBbHeight() / 2, 0).subtract(eye);
                double far = to.length();
                if (far < 0.3 || to.scale(1 / far).dot(look) < 0.86 && far > 2.5) {
                    continue;
                }
                if (e instanceof ItemEntity) {
                    Vec3 want = to.scale(-Math.min(0.75, 0.25 + far * 0.06) / far);
                    e.setDeltaMovement(e.getDeltaMovement().scale(0.5).add(want.scale(0.5)).add(0, 0.03, 0));
                    e.needsSync = true;
                } else if (far < 6 && left % 4 == 0) {
                    e.push(look.x * 0.35, 0.09, look.z * 0.35);
                    e.syncVelocity = true;
                }
                if (left % 3 == 0) {
                    server.sendParticles(ParticleTypes.ELECTRIC_SPARK, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 2, 0.15, 0.15, 0.15, 0.05);
                }
            }
            if (left % 12 == 0) {
                level.playSound(null, who.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.35f, 1.8f);
            }
        }
    }
}
