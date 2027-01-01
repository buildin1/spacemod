package dev.stellarindustries.fall;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.core.flight.Body;
import dev.stellarindustries.core.flight.Plunge;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * Somebody is on their way down from a station. Kept with the person, so that it goes on where it was when they come back, and sent to
 * everybody near, who see it too.
 *
 * @param ticks since the stage began
 * @param x     the place below; y is the height of its ground
 * @param sun   where the Sun stands down there
 */
public record Fall(Body body, Plunge.Stage stage, int ticks, Plunge.Ending ending, int x, int y, int z, float sun) {
    private static final Codec<Fall> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.STRING.xmap(Body::byId, Body::id).fieldOf("body").forGetter(Fall::body),
            Codec.STRING.xmap(Plunge.Stage::valueOf, Enum::name).fieldOf("stage").forGetter(Fall::stage), Codec.INT.fieldOf("ticks").forGetter(Fall::ticks),
            Codec.STRING.xmap(Plunge.Ending::valueOf, Enum::name).fieldOf("ending").forGetter(Fall::ending), Codec.INT.fieldOf("x").forGetter(Fall::x), Codec.INT.fieldOf("y").forGetter(Fall::y),
            Codec.INT.fieldOf("z").forGetter(Fall::z), Codec.FLOAT.fieldOf("sun").forGetter(Fall::sun)).apply(i, Fall::new));
    private static final StreamCodec<RegistryFriendlyByteBuf, Fall> STREAM_CODEC = StreamCodec.of((b, f) -> {
        b.writeUtf(f.body.id());
        b.writeEnum(f.stage);
        b.writeVarInt(f.ticks);
        b.writeEnum(f.ending);
        b.writeInt(f.x);
        b.writeInt(f.y);
        b.writeInt(f.z);
        b.writeFloat(f.sun);
    }, b -> new Fall(Body.byId(b.readUtf()), b.readEnum(Plunge.Stage.class), b.readVarInt(), b.readEnum(Plunge.Ending.class), b.readInt(), b.readInt(), b.readInt(), b.readFloat()));
    public static final AttachmentType<Fall> TYPE = AttachmentRegistry.create(StellarIndustries.id("fall"), b -> b.persistent(CODEC).syncWith(STREAM_CODEC, AttachmentSyncPredicate.all()));

    static void init() {
    }

    public static @Nullable Fall of(Player p) {
        return p.getAttached(TYPE);
    }

    Fall at(int tick) {
        return new Fall(body, stage, tick, ending, x, y, z, sun);
    }

    Fall next(Plunge.Stage now) {
        return new Fall(body, now, 0, ending, x, y, z, sun);
    }

    Fall ends(Plunge.Ending how) {
        return new Fall(body, stage, ticks, how, x, y, z, sun);
    }

    Fall on(int px, int py, int pz, float light) {
        return new Fall(body, stage, ticks, ending, px, py, pz, light);
    }
}
