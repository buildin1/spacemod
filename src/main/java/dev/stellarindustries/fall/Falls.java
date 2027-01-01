package dev.stellarindustries.fall;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.core.flight.Body;
import dev.stellarindustries.core.flight.Plunge;
import dev.stellarindustries.core.flight.Plunge.Ending;
import dev.stellarindustries.core.flight.Plunge.Stage;
import dev.stellarindustries.core.flight.Stop;
import dev.stellarindustries.flight.Flights;
import dev.stellarindustries.life.Gear;
import dev.stellarindustries.life.Trait;
import dev.stellarindustries.registry.SIBlocks;
import dev.stellarindustries.world.GroundChart;
import dev.stellarindustries.world.MoonGenerator;
import dev.stellarindustries.world.Places;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * What goes up with a station can fall off it. The person who falls moves by themselves, as always; the server says which part of the
 * fall it is, has the land below made in time, and decides how it ends.
 */
public final class Falls {
    public static final ResourceKey<DamageType> REENTRY = damage("reentry"), ORBITAL_FALL = damage("orbital_fall"), MOON_FALL = damage("moon_fall");
    private static final int AROUND = 4, PATIENCE = 400;
    private static final Map<Player, Integer> TICKS = new WeakHashMap<>();
    /** Ticks into the stage as the person's own computer counts them. */
    public static ToIntFunction<Player> clock = p -> TICKS.getOrDefault(p, 0);
    /** Whether the land below can already be seen on that computer. */
    public static Predicate<Fall> drawn = f -> true;

    private Falls() {
    }

    private static ResourceKey<DamageType> damage(String id) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, StellarIndustries.id(id));
    }

    public static void init() {
        Fall.init();
        Pads.init();
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                Fall f = Fall.of(p);
                if (f != null) {
                    step(p, f);
                } else if (p.level().dimension().equals(Places.SPACE) && p.getY() < Plunge.GONE && p.tickCount % 4 == 0 && p.isAlive() && free(p)) {
                    start(p);
                }
            }
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((who, source, amount) -> {
            if (!(who instanceof ServerPlayer p) || Fall.of(p) == null || source.is(REENTRY) || source.is(ORBITAL_FALL) || source.is(MOON_FALL)) {
                return true;
            }
            if (source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
                return false;
            }
            return Fall.of(p).stage() != Stage.SPACE || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY); // one thing at a time
        });
    }

    public static boolean falling(Player p) {
        return Fall.of(p) != null;
    }

    /** Nothing to hold on to, and nothing that carries them. */
    private static boolean free(Player p) {
        return !p.isPassenger() && !p.getAbilities().flying && !p.isSpectator() && !p.isSleeping() && p.level().noCollision(p, p.getBoundingBox().inflate(5, 12, 5))
                && Places.stop(p.level().dimension(), p.getZ()) != null;
    }

    /** How hard the body below pulls somebody who is this low beside a station. */
    public static double pull(Player p) {
        return p.getY() >= Plunge.PULL || !free(p) ? 0 : 0.0036 + 0.0044 * Math.min(1, (Plunge.PULL - p.getY()) / (Plunge.PULL - Plunge.GONE)); // the game forgets speeds below 0.003
    }

    // ---- the way down ------------------------------------------------------------------------------------------

    private static void start(ServerPlayer p) {
        Body body = Places.stop(Places.SPACE, p.getZ()) == Stop.MOON_STATION ? Body.MOON : Body.EARTH;
        ServerLevel there = there(p, body);
        if (there == null) {
            return;
        }
        BlockPos pad = Pads.of(p, body);
        double angle = p.getRandom().nextDouble() * Math.PI * 2, far = 16 + p.getRandom().nextDouble() * 10;
        if (pad == null && body == Body.MOON && there.getChunkSource().getGenerator() instanceof MoonGenerator moon) {
            int[] flat = moon.terrain().landingSite(0, 0);
            pad = new BlockPos(flat[0], 0, flat[1]);
        } else if (pad == null) {
            var home = p.getRespawnConfig();
            pad = home != null && home.respawnData().dimension().equals(Level.OVERWORLD) ? home.respawnData().pos() : there.getRespawnData().pos();
        }
        int x = pad.getX() + (int) Math.round(Math.cos(angle) * far), z = pad.getZ() + (int) Math.round(Math.sin(angle) * far);
        Gear gear = Gear.of(p);
        TICKS.put(p, 0);
        p.setAttached(Fall.TYPE, new Fall(body, Stage.SPACE, 0, ending(p, gear, body), x, Places.groundLevel(there.dimension()), z, sun(there)));
        GroundChart.need(p, there, x, z);
        ticket(there, x, z);
    }

    private static Ending ending(ServerPlayer p, Gear gear, Body body) {
        return Ending.of(body.atmosphere() > 0, gear.falls(), gear.has(Trait.HEAT), gear.suited(), p.hasInfiniteMaterials());
    }

    private static ServerLevel there(ServerPlayer p, Body body) {
        return p.level().getServer().getLevel(Places.level(body));
    }

    private static float sun(ServerLevel level) {
        return level.environmentAttributes().getDimensionValue(EnvironmentAttributes.SUN_ANGLE);
    }

    private static void ticket(ServerLevel there, int x, int z) {
        there.getChunkSource().addTicketWithRadius(Flights.LANDING_TICKET, new ChunkPos(x >> 4, z >> 4), AROUND + 2);
    }

    private static boolean made(ServerLevel there, int x, int z) {
        for (int i = -1; i <= 1; i++) {
            for (int k = -1; k <= 1; k++) {
                if (!there.getChunkSource().hasChunk((x >> 4) + i, (z >> 4) + k)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void stop(ServerPlayer p) {
        TICKS.remove(p);
        p.removeAttached(Fall.TYPE);
        p.resetFallDistance();
    }

    private static void step(ServerPlayer p, Fall f) {
        if (!p.isAlive()) {
            return; // what is left of them goes on being seen until they come back
        }
        ServerLevel there = there(p, f.body()), here = p.level();
        boolean space = f.stage() == Stage.SPACE;
        if (there == null || p.isPassenger() || p.getAbilities().flying || p.isSpectator() || !here.dimension().equals(space ? Places.SPACE : there.dimension())) {
            stop(p);
            return;
        }
        int t = TICKS.merge(p, 1, (old, one) -> Math.max(old + one, 1));
        if (t < f.ticks()) { // just back in the game
            TICKS.put(p, t = f.ticks() + 1);
        }
        p.resetFallDistance();
        p.connection.resetFlyingTicks();
        if (space) {
            inSpace(p, f, there, t);
        } else {
            inAir(p, f, here, t);
        }
    }

    private static void inSpace(ServerPlayer p, Fall f, ServerLevel there, int t) {
        if (t % 20 == 0) {
            ticket(there, f.x(), f.z());
            Fall now = f.at(t).on(f.x(), f.y(), f.z(), sun(there));
            p.setAttached(Fall.TYPE, t < Plunge.DECIDED ? now.ends(ending(p, Gear.of(p), f.body())) : now);
            return;
        }
        if (f.ending() == Ending.ASH && t >= Plunge.ASHES) {
            ground(there, f, t > Plunge.ASHES + 100, (spot, y) -> burn(p, there, new Vec3(spot.getX() + 0.5, y + 0.5, spot.getZ() + 0.5)));
        } else if (t >= Plunge.arrives(f.body())) {
            ground(there, f, t > Plunge.arrives(f.body()) + PATIENCE, (spot, y) -> {
                TICKS.put(p, 0);
                p.setAttached(Fall.TYPE, f.next(Stage.DROP).on(spot.getX(), y, spot.getZ(), sun(there)));
                p.teleport(new TeleportTransition(there, new Vec3(spot.getX() + 0.5, y + Plunge.TOP, spot.getZ() + 0.5), new Vec3(0, -2.4, 0), p.getYRot(), p.getXRot(), TeleportTransition.DO_NOTHING));
            });
        }
    }

    private interface Landing {
        void at(BlockPos spot, int y);
    }

    /** Looks for a place near the wanted one where somebody can stand, as soon as the land is there. */
    private static void ground(ServerLevel there, Fall f, boolean now, Landing then) {
        if (!now && !made(there, f.x(), f.z())) {
            return;
        }
        BlockPos best = null;
        double least = 1e9;
        for (int i = -2; i <= 2; i++) {
            for (int k = -2; k <= 2; k++) {
                int x = f.x() + i * 5, z = f.z() + k * 5, y = there.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                int soil = there.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                BlockState on = there.getBlockState(new BlockPos(x, y - 1, z));
                double bad = (i * i + k * k) * 0.5 + (y - soil) * 3 + (on.getFluidState().isEmpty() ? 0 : 60) + (natural(on) ? 0 : 25);
                for (int s = 0; s < 4; s++) {
                    bad += 2 * Math.abs(there.getHeight(Heightmap.Types.MOTION_BLOCKING, x + (s == 0 ? 2 : s == 1 ? -2 : 0), z + (s == 2 ? 2 : s == 3 ? -2 : 0)) - y);
                }
                if (bad < least) {
                    least = bad;
                    best = new BlockPos(x, y, z);
                }
            }
        }
        then.at(best, best.getY());
    }

    private static void inAir(ServerPlayer p, Fall f, ServerLevel here, int t) {
        double h = p.getY() - f.y();
        if (p.onGround() && t > 2 || p.isInWater()) {
            land(p, f, here);
        } else if (f.stage() == Stage.DROP && f.ending() == Ending.CHUTE && h < Plunge.OPENS || f.stage() == Stage.DROP && f.ending() == Ending.JETS && h < Plunge.BRAKES) {
            TICKS.put(p, 0);
            p.setAttached(Fall.TYPE, f.next(f.ending() == Ending.CHUTE ? Stage.OPEN : Stage.BRAKE));
        } else if (t % 20 == 0) {
            p.setAttached(Fall.TYPE, f.at(t));
        }
    }

    // ---- how it ends -------------------------------------------------------------------------------------------

    /** Nothing burns but the person: what they carried lies near the place where they would have come down. */
    private static void burn(ServerPlayer p, ServerLevel there, Vec3 at) {
        if (!there.getGameRules().get(GameRules.KEEP_INVENTORY)) {
            Gear gear = Gear.of(p);
            for (int i = 0; i < Gear.SLOTS; i++) {
                lay(there, at, gear.get(i));
            }
            Gear.NONE.on(p);
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                lay(there, at, p.getInventory().removeItemNoUpdate(i));
            }
            ExperienceOrb.award(there, at, Math.min(p.experienceLevel * 7, 100));
            p.skipDropExperience();
            p.sendSystemMessage(Component.translatable("message.stellar_industries.scattered", (int) Math.floor(at.x), (int) Math.floor(at.z)));
        }
        p.setAttached(Fall.TYPE, Fall.of(p).at(TICKS.getOrDefault(p, Plunge.ASHES)));
        p.hurtServer(p.level(), source(p.level(), REENTRY), Float.MAX_VALUE);
    }

    private static void lay(ServerLevel level, Vec3 at, ItemStack stack) {
        if (!stack.isEmpty() && !net.minecraft.world.item.enchantment.EnchantmentHelper.has(stack, net.minecraft.world.item.enchantment.EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
            var r = level.getRandom();
            ItemEntity e = new ItemEntity(level, at.x + (r.nextDouble() - 0.5) * 5, at.y + 0.5, at.z + (r.nextDouble() - 0.5) * 5, stack.copy());
            e.setDefaultPickUpDelay();
            level.addFreshEntity(e);
        }
    }

    private static DamageSource source(ServerLevel level, ResourceKey<DamageType> type) {
        return new DamageSource(level.registryAccess().getOrThrow(type));
    }

    private static void land(ServerPlayer p, Fall f, ServerLevel level) {
        stop(p);
        if (f.ending().lives() && f.stage() != Stage.DROP || p.hasInfiniteMaterials()) {
            if (f.ending() == Ending.CHUTE) {
                level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_SMALL_FALL, SoundSource.PLAYERS, 1, 0.7f);
                Gear gear = Gear.of(p);
                if (gear.falls() && !p.hasInfiniteMaterials()) { // good for once, but the cloth can be used again
                    gear.with(Gear.PACK, ItemStack.EMPTY).on(p);
                    ItemEntity cloth = new ItemEntity(level, p.getX() + 1, p.getY() + 0.5, p.getZ() + 1, new ItemStack(BuiltInRegistries.ITEM.getValue(StellarIndustries.id("sealed_fabric")), 4));
                    cloth.setDefaultPickUpDelay();
                    level.addFreshEntity(cloth);
                }
            }
            dust(level, p.position(), 24, 0.25);
            return;
        }
        crater(level, p.blockPosition());
        dust(level, p.position(), 160, 0.9);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.getX(), p.getY() + 0.5, p.getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, p.getX(), p.getY() + 0.5, p.getZ(), 24, 1.2, 0.3, 1.2, 0.02);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 3, 0.6f);
        p.hurtServer(level, source(level, f.body().atmosphere() > 0 ? ORBITAL_FALL : MOON_FALL), Float.MAX_VALUE);
    }

    private static void dust(ServerLevel level, Vec3 at, int n, double fast) {
        BlockState ground = level.getBlockState(BlockPos.containing(at.x, at.y - 0.3, at.z));
        if (!ground.isAir() && ground.getFluidState().isEmpty()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.2, at.z, n, 0.8, 0.2, 0.8, fast);
        }
    }

    private static boolean natural(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.SNOW) || s.is(BlockTags.TERRACOTTA) || s.is(BlockTags.LEAVES) || s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.GRAVEL)
                || s.is(Blocks.SANDSTONE) || s.is(Blocks.RED_SANDSTONE) || s.is(SIBlocks.MOON_DUST) || s.is(SIBlocks.MOON_SOIL) || s.is(SIBlocks.MOON_ROCK) || s.is(SIBlocks.MOON_BASALT);
    }

    /** A bowl in the ground with scorched earth at its bottom. Where anything was built, and where creatures may not change the world, there is none. */
    private static void crater(ServerLevel level, BlockPos feet) {
        if (!level.getGameRules().get(GameRules.MOB_GRIEFING)) {
            return;
        }
        for (BlockPos p : BlockPos.betweenClosed(feet.offset(-4, -3, -4), feet.offset(4, 3, 4))) {
            BlockState s = level.getBlockState(p);
            if (!s.isAir() && !natural(s) && !s.canBeReplaced() && !s.is(BlockTags.LOGS) || level.getBlockEntity(p) != null) {
                return;
            }
        }
        boolean moon = level.dimension().equals(Places.MOON);
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                double r = Math.sqrt(x * x + z * z) + level.getRandom().nextDouble() * 0.5;
                int deep = r < 1.6 ? 2 : r < 2.9 ? 1 : 0;
                if (r > 3.4) {
                    continue;
                }
                for (int y = 3; y >= -deep; y--) {
                    BlockPos p = feet.offset(x, y, z);
                    BlockState s = level.getBlockState(p);
                    if (!s.isAir() && s.getFluidState().isEmpty() && !s.is(BlockTags.LOGS) && (y >= 0 && (s.canBeReplaced() || s.is(BlockTags.LEAVES)) || y < 0)) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
                BlockPos floor = feet.offset(x, -deep - 1, z);
                if (!moon && natural(level.getBlockState(floor)) && !level.getBlockState(floor).is(BlockTags.LEAVES)) {
                    level.setBlock(floor, (r < 1.2 ? Blocks.BLACKSTONE : r < 2.2 ? Blocks.BASALT : Blocks.COARSE_DIRT).defaultBlockState(), 3);
                }
            }
        }
    }

    // ---- moving ------------------------------------------------------------------------------------------------

    /** @return whether this was all the movement there is to do */
    public static boolean travel(Player p, Vec3 input) {
        Fall f = Fall.of(p);
        if (f == null || p.isPassenger() || p.getAbilities().flying || p.isSpectator()) {
            return false;
        }
        if (!p.level().isClientSide()) {
            return true; // the person's own computer moves them
        }
        int t = clock.applyAsInt(p);
        Level level = p.level();
        boolean space = level.dimension().equals(Places.SPACE);
        Vec3 v = p.getDeltaMovement();
        double down = Math.max(0, -v.y), x = v.x * 0.97, z = v.z * 0.97, h = p.getY() - f.y(), steer = 0;
        switch (f.stage()) {
            case SPACE -> down = space ? Plunge.away(t) : 0;
            case DROP -> {
                down = space ? 0 : Plunge.drop(f.ending(), Math.max(down, 2));
                x *= 0.9;
                z *= 0.9;
                if (h < 640 && h > 300 && (!land(level, p) || t < 320 && f.body().atmosphere() > 0 && !drawn.test(f))) { // the clouds are a good place to wait
                    down = Math.min(down, Math.max(0.02, (h - 480) * 0.02));
                }
            }
            case OPEN -> {
                down = Plunge.hang(down, t);
                steer = 0.24 * Math.clamp(Plunge.open(t), 0, 1);
            }
            case BRAKE -> {
                down = Math.min(Plunge.brake(h), Math.max(down + 0.02, 0.1));
                steer = 0.2;
            }
        }
        if (steer > 0) {
            Vec3 ahead = Vec3.directionFromRotation(0, p.getYRot()), side = Vec3.directionFromRotation(0, p.getYRot() - 90), want = ahead.scale(input.z).add(side.scale(input.x));
            want = want.lengthSqr() > 1e-4 ? want.normalize().scale(steer) : Vec3.ZERO;
            x = v.x + (want.x - v.x) * 0.06;
            z = v.z + (want.z - v.z) * 0.06;
        }
        p.setDeltaMovement(x, -down, z);
        p.move(MoverType.SELF, p.getDeltaMovement());
        p.resetFallDistance();
        return true;
    }

    private static boolean land(Level level, Player p) {
        int x = p.getBlockX() >> 4, z = p.getBlockZ() >> 4;
        for (int i = -2; i <= 2; i++) {
            for (int k = -2; k <= 2; k++) {
                if (!level.getChunkSource().hasChunk(x + i, z + k)) {
                    return false;
                }
            }
        }
        return true;
    }
}
