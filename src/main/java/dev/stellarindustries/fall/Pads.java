package dev.stellarindustries.fall;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.core.flight.Body;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/** Where somebody's ship last stood on each body, so that whoever falls from a station comes down near home. */
public record Pads(Optional<BlockPos> earth, Optional<BlockPos> moon) {
    private static final Pads NONE = new Pads(Optional.empty(), Optional.empty());
    private static final Codec<Pads> CODEC = RecordCodecBuilder.create(i -> i.group(BlockPos.CODEC.optionalFieldOf("earth").forGetter(Pads::earth), BlockPos.CODEC.optionalFieldOf("moon").forGetter(Pads::moon)).apply(i, Pads::new));
    private static final AttachmentType<Pads> TYPE = AttachmentRegistry.create(StellarIndustries.id("pads"), b -> b.persistent(CODEC).copyOnDeath());

    static void init() {
    }

    public static @Nullable BlockPos of(ServerPlayer p, Body body) {
        Pads all = p.getAttachedOrElse(TYPE, NONE);
        return (body == Body.MOON ? all.moon : all.earth).orElse(null);
    }

    public static void remember(ServerPlayer p, Body body, BlockPos at) {
        Pads all = p.getAttachedOrElse(TYPE, NONE), now = body == Body.MOON ? new Pads(all.earth, Optional.of(at)) : new Pads(Optional.of(at), all.moon);
        if (!now.equals(all)) {
            p.setAttached(TYPE, now);
        }
    }
}
