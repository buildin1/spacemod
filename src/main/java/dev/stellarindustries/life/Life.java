package dev.stellarindustries.life;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.air.Air;
import dev.stellarindustries.core.life.Vitals;
import dev.stellarindustries.core.life.Vitals.Around;
import dev.stellarindustries.core.life.Vitals.Threat;
import dev.stellarindustries.fall.Falls;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.world.MoonGenerator;
import dev.stellarindustries.world.Places;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * How somebody is doing out there. Counted once a second on the server for everyone; the client only shows it.
 *
 * @param seconds how long one can stay like this, {@link Vitals#LONG} for ever
 * @param celsius how warm it is around
 * @param outside there is nothing to breathe but what one has brought
 * @param lit     the Sun shines on one
 */
public record Life(float breath, float warmth, int seconds, Threat threat, int celsius, boolean outside, boolean lit) {
    public static final Life FINE = new Life(1, 1, Vitals.LONG, Threat.NONE, 20, false, true);
    public static final ResourceKey<DamageType> SUFFOCATION = ResourceKey.create(Registries.DAMAGE_TYPE, StellarIndustries.id("suffocation")), COLD = ResourceKey.create(Registries.DAMAGE_TYPE, StellarIndustries.id("cold")), HEAT = ResourceKey.create(Registries.DAMAGE_TYPE, StellarIndustries.id("heat"));
    /** A cave is always the same, a shadow by day is cold, and what no light has reached for long is colder still. */
    public static final int IN_THE_SUN = 90, IN_A_CAVE = -20, IN_A_SHADOW = -90, IN_THE_DARK = -170;
    private static final Codec<Life> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.FLOAT.fieldOf("breath").forGetter(Life::breath), Codec.FLOAT.fieldOf("warmth").forGetter(Life::warmth)).apply(i, (b, w) -> new Life(b, w, Vitals.LONG, Threat.NONE, 20, false, true)));
    private static final StreamCodec<RegistryFriendlyByteBuf, Life> STREAM_CODEC = StreamCodec.of((b, l) -> {
        b.writeFloat(l.breath);
        b.writeFloat(l.warmth);
        b.writeVarInt(l.seconds);
        b.writeByte(l.threat.ordinal());
        ByteBufCodecs.VAR_INT.encode(b, l.celsius);
        b.writeBoolean(l.outside);
        b.writeBoolean(l.lit);
    }, b -> new Life(b.readFloat(), b.readFloat(), b.readVarInt(), Threat.values()[b.readByte()], ByteBufCodecs.VAR_INT.decode(b), b.readBoolean(), b.readBoolean()));
    public static final AttachmentType<Life> TYPE = AttachmentRegistry.create(StellarIndustries.id("life"), b -> b.persistent(CODEC).syncWith(STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

    /** Seconds in which nothing happens to somebody who has just come back to life: the air in their house may need a moment. */
    private static final Map<UUID, Integer> SPARED = new HashMap<>();

    private static void rest() {
        EntitySleepEvents.ALLOW_SLEEPING.register((p, pos) -> breathes(p, pos) ? null : new Player.BedSleepingProblem(Component.translatable("message.stellar_industries.sleep.no_air")));
        EntitySleepEvents.ALLOW_SETTING_SPAWN.register(Life::breathes);
        ServerPlayerEvents.AFTER_RESPAWN.register((old, p, alive) -> {
            if (Places.airless(p.level().dimension())) {
                SPARED.put(p.getUUID(), 15);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> SPARED.clear());
    }

    private static boolean breathes(Player p, BlockPos pos) {
        return !(p.level() instanceof ServerLevel level) || !Places.airless(level.dimension()) || p.isCreative() || Air.of(level).breathable(pos.above()) || Air.of(level).breathable(pos);
    }

    public static void init() {
        rest();
        Gear.init();
        Shells.init();
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            for (ServerPlayer p : level.players()) {
                if ((p.tickCount + p.getId()) % 20 == 0 && p.isAlive()) {
                    second(p, level);
                }
                Life now = of(p);
                if (now.threat == Threat.COLD && now.warmth < 0.5f && !p.isCreative() && !p.isSpectator()) { // the game makes one slow for this
                    p.setTicksFrozen((int) (138 * (1 - 2 * now.warmth)));
                }
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((who, source) -> {
            if (who instanceof ServerPlayer p) {
                p.removeAttached(TYPE);
                if (!p.level().getGameRules().get(GameRules.KEEP_INVENTORY)) {
                    Gear gear = Gear.of(p);
                    for (int i = 0; i < Gear.SLOTS; i++) {
                        if (!gear.get(i).isEmpty()) {
                            p.drop(gear.get(i).copy(), true, Prediction.SERVER_ONLY);
                        }
                    }
                    p.removeAttached(Gear.TYPE);
                }
            }
        });
    }

    public static Life of(Player p) {
        return p.getAttachedOrElse(TYPE, FINE);
    }

    private static void second(ServerPlayer p, ServerLevel level) {
        boolean cabin = p.getVehicle() instanceof RocketEntity, airless = Places.airless(level.dimension());
        boolean air = cabin || !airless || Air.of(level).breathable(BlockPos.containing(p.getEyePosition()));
        boolean lit = airless && !cabin && lit(level, p.getEyePosition().x, p.getEyeY(), p.getEyePosition().z);
        int celsius = air ? 20 : celsius(level, p.blockPosition(), lit);
        Gear gear = Gear.of(p);
        Life was = of(p);
        if (!airless && was == FINE) {
            return;
        }
        boolean spared = p.isCreative() || p.isSpectator() || Falls.falling(p);
        if (SPARED.containsKey(p.getUUID())) {
            spared = true;
            int left = SPARED.merge(p.getUUID(), -1, Integer::sum);
            if (air || !airless || gear.closed() || left <= 0) {
                SPARED.remove(p.getUUID());
                if (airless && !air && !gear.closed()) { // the house has no air any more: better to wake up on Earth
                    p.sendSystemMessage(Component.translatable("message.stellar_industries.seven.home").withStyle(ChatFormatting.AQUA));
                    ServerLevel home = level.getServer().overworld();
                    p.teleport(new TeleportTransition(home, Vec3.atBottomCenterOf(home.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, home.getRespawnData().pos())), Vec3.ZERO, 0, 0, TeleportTransition.DO_NOTHING));
                    return;
                }
            }
        }
        Around around = new Around(air, gear.closed(), gear.closed() ? gear.oxygen() : 0, celsius, gear.limit(), gear.most());
        boolean free = p.isCreative() || p.isSpectator();
        Vitals v = free ? new Vitals(1, 1) : new Vitals(was.breath, was.warmth);
        if (!spared) {
            v = v.after(around, 1);
            if (!air && gear.closed() && gear.oxygen() > 0) {
                gear.breathe(gear.has(Trait.ARMOR) && p.tickCount / 20 % 2 == 0 ? 2 : 1).on(p); // one works harder in armour
            }
            if (v.breath() <= 0) {
                p.hurtServer(level, new DamageSource(level.registryAccess().getOrThrow(SUFFOCATION)), 3);
            } else if (v.warmth() <= 0 && p.tickCount / 20 % 2 == 0) {
                p.hurtServer(level, new DamageSource(level.registryAccess().getOrThrow(celsius > gear.most() ? HEAT : COLD)), 2);
            }
            if (!p.isAlive()) {
                return;
            }
        }
        if (air && gear.emergency() && gear.oxygen() < gear.whole()) { // it is only good for once
            gear.with(Gear.SHELL, ItemStack.EMPTY).on(p);
            level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ITEM_BREAK.value(), SoundSource.PLAYERS, 0.6f, 0.7f);
        } else if (air && airless && gear.room() > 0) { // bottles fill up again from the air of the house or the ship
            gear.refill(10).on(p);
        }
        Life now = new Life((float) v.breath(), (float) v.warmth(), free ? Vitals.LONG : v.left(around), free ? Threat.NONE : v.threat(around), celsius, !air, lit);
        if (!airless && now.breath >= 1 && now.warmth >= 1) {
            p.removeAttached(TYPE);
        } else if (!now.equals(was)) {
            p.setAttached(TYPE, now);
        }
    }

    static int celsius(ServerLevel level, BlockPos pos, boolean lit) {
        if (lit) {
            return IN_THE_SUN;
        }
        if (level.dimension().equals(Places.MOON) && level.getChunkSource().getGenerator() instanceof MoonGenerator moon && moon.terrain().pit(pos.getX(), pos.getZ()) instanceof double[] pit && pos.getY() < pit[0] + 14) {
            return IN_THE_DARK; // no light has ever been down there
        }
        if (!level.canSeeSky(pos) && level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) > pos.getY() + 5) {
            return IN_A_CAVE;
        }
        return sunUp(level) > 0.02 && !level.dimension().equals(Places.SPACE) ? IN_A_SHADOW : IN_THE_DARK;
    }

    private static double sunUp(ServerLevel level) {
        return Math.cos(Math.toRadians(level.environmentAttributes().getDimensionValue(EnvironmentAttributes.SUN_ANGLE)));
    }

    /** Whether the Sun can be seen from there, with hills in the way and all. */
    public static boolean lit(ServerLevel level, double x, double y, double z) {
        if (level.dimension().equals(Places.SPACE)) {
            return true;
        }
        double angle = Math.toRadians(level.environmentAttributes().getDimensionValue(EnvironmentAttributes.SUN_ANGLE)), up = Math.cos(angle), west = -Math.sin(angle);
        if (up <= 0.02 || !level.canSeeSky(BlockPos.containing(x, y, z))) {
            return false;
        }
        double flat = Math.max(0.02, Math.abs(west));
        for (double way = 1; way < 128; way += 1 + way * 0.04) { // along the ground towards the Sun
            double px = x + Math.signum(west) * way, py = y + up / flat * way;
            if (py > level.getMaxY()) {
                return true;
            }
            BlockPos there = BlockPos.containing(px, py, z);
            if (!level.hasChunk(there.getX() >> 4, there.getZ() >> 4)) {
                return true;
            }
            if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, there.getX(), there.getZ()) > py) {
                return false;
            }
        }
        return true;
    }
}
