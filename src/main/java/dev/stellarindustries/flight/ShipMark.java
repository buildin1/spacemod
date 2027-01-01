package dev.stellarindustries.flight;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.stellarindustries.StellarIndustries;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/** Where somebody's ship stands, so that they find back to it. */
public record ShipMark(UUID ship, ResourceKey<Level> level, BlockPos at) {
    private static final Codec<ShipMark> CODEC = RecordCodecBuilder.create(i -> i.group(UUIDUtil.STRING_CODEC.fieldOf("ship").forGetter(ShipMark::ship),
            Level.RESOURCE_KEY_CODEC.fieldOf("level").forGetter(ShipMark::level), BlockPos.CODEC.fieldOf("at").forGetter(ShipMark::at)).apply(i, ShipMark::new));
    private static final StreamCodec<ByteBuf, ShipMark> STREAM_CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, ShipMark::ship, ResourceKey.streamCodec(Registries.DIMENSION), ShipMark::level, BlockPos.STREAM_CODEC, ShipMark::at, ShipMark::new);
    public static final AttachmentType<ShipMark> TYPE = AttachmentRegistry.create(StellarIndustries.id("ship"), b -> b.persistent(CODEC).copyOnDeath().syncWith(STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

    public static void init() {
    }

    public static @Nullable ShipMark of(Player p) {
        return p.getAttached(TYPE);
    }

    static void leave(ServerPlayer p, RocketEntity ship) {
        ShipMark now = new ShipMark(ship.getUUID(), ship.level().dimension(), ship.blockPosition());
        if (!now.equals(of(p))) {
            p.setAttached(TYPE, now);
        }
    }

    /** The ship is no more, or has gone without them. */
    static void lose(RocketEntity ship) {
        if (ship.level().getServer() != null) {
            for (ServerPlayer p : ship.level().getServer().getPlayerList().getPlayers()) {
                ShipMark m = of(p);
                if (m != null && m.ship.equals(ship.getUUID())) {
                    p.removeAttached(TYPE);
                }
            }
        }
    }
}
