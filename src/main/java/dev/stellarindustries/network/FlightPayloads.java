package dev.stellarindustries.network;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.life.GearMenu;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** What the server and the people on board tell each other. The server decides; a client only asks. */
public final class FlightPayloads {
    private FlightPayloads() {
    }

    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(State.TYPE, State.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Act.TYPE, Act.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Act.TYPE, (payload, context) -> {
            if (payload.what() == Act.GEAR) {
                GearMenu.open(context.player());
            } else if (context.player().getVehicle() instanceof RocketEntity rocket) {
                rocket.act(context.player(), payload.what());
            }
        });
    }

    /**
     * Everything a client needs to draw a flight by itself. Sent when somebody gets in, when a phase begins, and now and then to
     * keep the clocks together.
     *
     * @param ship     entity id of the rocket in the world it is in now
     * @param phase    ordinal of the phase
     * @param ticks    ticks into it
     * @param rate     how many ticks pass at once
     * @param pace     see {@link dev.stellarindustries.core.flight.FlightTimes#pace}
     * @param x        the place on the ground (or in space) that the climb counts from
     * @param fuel     0..1
     * @param verdict  ordinal of the answer of the check before launch
     * @param sun      where the Sun will stand on arrival, in degrees
     * @param needsKit there is no station yet, and nothing on board to make one of
     * @param waited   ticks that the ship has circled because the landing place was not ready
     * @param ready    the landing place is ready
     */
    public record State(int ship, String origin, String destination, int phase, int ticks, int rate, int pace, double x, double y, double z,
                        float fuel, int verdict, float sun, int waited, boolean ready, boolean needsKit) implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(StellarIndustries.id("flight_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.of(State::write, State::read);

        private static void write(RegistryFriendlyByteBuf b, State s) {
            b.writeVarInt(s.ship);
            b.writeUtf(s.origin, 64);
            b.writeUtf(s.destination, 64);
            b.writeByte(s.phase);
            b.writeVarInt(s.ticks);
            b.writeByte(s.rate);
            b.writeByte(s.pace);
            b.writeDouble(s.x);
            b.writeDouble(s.y);
            b.writeDouble(s.z);
            b.writeFloat(s.fuel);
            b.writeByte(s.verdict);
            b.writeFloat(s.sun);
            b.writeVarInt(s.waited);
            b.writeBoolean(s.ready);
            b.writeBoolean(s.needsKit);
        }

        private static State read(RegistryFriendlyByteBuf b) {
            return new State(b.readVarInt(), b.readUtf(64), b.readUtf(64), b.readByte(), b.readVarInt(), b.readByte(), b.readByte(),
                    b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat(), b.readByte(), b.readFloat(), b.readVarInt(), b.readBoolean(), b.readBoolean());
        }

        @Override
        public Type<State> type() {
            return TYPE;
        }
    }

    public record Act(int what) implements CustomPacketPayload {
        public static final int LAUNCH = 0;
        public static final int ABORT = 1;
        /** Sent once the ground at the landing place can be drawn. */
        public static final int SEES_GROUND = 2;
        public static final int HURRY = 3;
        public static final int NO_HURRY = 4;
        /** Like LAUNCH, but the whole flight, please, even if one has seen it before. */
        public static final int LAUNCH_IN_FULL = 5;
        /** Not about a flight: open the window for the suit. */
        public static final int GEAR = 6;
        /** Where to go, while the ship still stands. */
        public static final int NEXT_STOP = 7, LAST_STOP = 8;
        public static final Type<Act> TYPE = new Type<>(StellarIndustries.id("flight_act"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Act> CODEC = StreamCodec.of((b, a) -> b.writeByte(a.what), b -> new Act(b.readByte()));

        @Override
        public Type<Act> type() {
            return TYPE;
        }
    }
}
