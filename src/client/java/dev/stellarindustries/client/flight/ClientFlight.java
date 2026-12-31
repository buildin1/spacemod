package dev.stellarindustries.client.flight;

import dev.stellarindustries.client.anim.Seen;
import dev.stellarindustries.core.flight.FlightClock;
import dev.stellarindustries.core.flight.FlightPath;
import dev.stellarindustries.core.flight.FlightPhase;
import dev.stellarindustries.core.flight.FlightTimes;
import dev.stellarindustries.core.flight.Stop;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.network.FlightPayloads;
import dev.stellarindustries.world.Places;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The flight of the person at this computer. It is not kept in a world or an entity but here, so it goes on while the game swaps
 * one world for another: ship, camera and sky are all drawn from this one clock, and the change cannot be seen.
 */
public final class ClientFlight {
    private static @Nullable ClientFlight current;

    private final FlightClock clock = new FlightClock(FlightPhase.BOARDING, 0);
    private int ship;
    private FlightPath path;
    private int rate = 1;
    private float fuel;
    private int verdict, pace = -1;
    private boolean needsKit;
    /** Which part of the flight the base belongs to: a station and the way there are in the same world. */
    private FlightPhase.@Nullable Where placedFor;
    private boolean left, right;
    private boolean waiting;
    private Vec3 base = Vec3.ZERO;
    /** The base belongs to the world the player is in now. */
    private boolean placed;
    private @Nullable ClientLevel level;
    private Vec3 frozen = Vec3.ZERO;
    private float departureSun;
    private float arrivalSun;
    private float wantedArrivalSun;
    private boolean sawGround;
    private int alone;
    private int held;
    /** They have been told that something is missing, and the key has been let go since. */
    private boolean warned, letGo;
    private boolean hurrying;
    private boolean sneaking;
    private float shake;
    /** Just now another place was chosen, to one side or the other. */
    private float turned;
    private float shakeBefore;
    private int age;
    private @Nullable Entity seat;

    private ClientFlight() {
    }

    public static @Nullable ClientFlight get() {
        return current;
    }

    /** The flight, if the ship is off the ground. */
    public static @Nullable ClientFlight flying() {
        return current != null && current.clock.phase().flying() ? current : null;
    }

    public static @Nullable FlightClock clockOf(RocketEntity rocket) {
        return current != null && current.ship == rocket.getId() && current.level == rocket.level() ? current.clock : null;
    }

    public static void forget() {
        current = null;
    }

    // ---- what the server says --------------------------------------------------------------------------------

    public static void receive(FlightPayloads.State s) {
        if (current == null) {
            current = new ClientFlight();
        }
        current.take(s);
    }

    private void take(FlightPayloads.State s) {
        Minecraft game = Minecraft.getInstance();
        boolean fresh = path == null;
        ship = s.ship();
        if (path == null || !path.from().id().equals(s.origin()) || !path.to().id().equals(s.destination()) || pace != s.pace()) {
            path = new FlightPath(Stop.byId(s.origin()), Stop.byId(s.destination()), FlightTimes.pace(s.pace()));
            pace = s.pace();
        }
        FlightTimes times = path.times();
        needsKit = s.needsKit();
        FlightPhase phase = FlightPhase.values()[Math.clamp(s.phase(), 0, FlightPhase.values().length - 1)];
        int length = times.of(phase);
        boolean samePhase = phase == clock.phase();
        // Our own clock may be a little ahead or behind; only a real difference is worth a correction that one could see.
        boolean justAhead = clock.phase() == phase.next() && clock.ticks() < 12 && s.ticks() > length - 12;
        boolean justBehind = phase == clock.phase().next() && s.ticks() < 12;
        if (fresh || !(samePhase && Math.abs(clock.ticks() - s.ticks()) <= 6 * s.rate() || justAhead)) {
            if (justBehind) {
                clock.set(phase, 0);
            } else {
                clock.set(phase, s.ticks());
            }
        }
        rate = s.rate();
        fuel = s.fuel();
        verdict = s.verdict();
        waiting = s.waiting();
        wantedArrivalSun = s.sun();
        if (fresh || phase.ordinal() <= FlightPhase.ASCENT.ordinal()) {
            arrivalSun = wantedArrivalSun;
        }
        Vec3 at = new Vec3(s.x(), s.y(), s.z());
        level = game.level;
        placed = level != null && belongs(phase, level);
        if (placed) {
            base = at;
            placedFor = phase.where();
        }
        if (phase != FlightPhase.APPROACH) {
            sawGround = false;
        }
        alone = 0;
    }

    private boolean belongs(FlightPhase phase, ClientLevel level) {
        return level.dimension().equals(switch (phase.where()) {
            case ORIGIN -> Places.level(path.from());
            case SPACE -> Places.SPACE;
            case DESTINATION -> Places.level(path.to());
        });
    }

    // ---- every tick ------------------------------------------------------------------------------------------

    public static void tick(Minecraft game) {
        if (current != null && !game.isPaused() && !current.step(game)) {
            current = null;
        }
    }

    private boolean step(Minecraft game) {
        if (game.level == null || game.player == null || path == null) {
            return game.getConnection() != null && ++alone < 200;
        }
        age++;
        if (game.level != level) { // a new world, and the server has not said yet where the ship is in it
            level = game.level;
            placed = false;
        }
        boolean aboard = game.player.getVehicle() instanceof RocketEntity;
        if (aboard) {
            alone = 0;
        } else if (++alone > (clock.phase().flying() ? 100 : 2)) {
            return false;
        }
        for (int i = 0; i < rate; i++) {
            // The next world follows by itself after the climb. Before the last leg the ship waits for the server.
            if (clock.phase() != FlightPhase.BOARDING && clock.tick(path.times(), clock.phase() != FlightPhase.CRUISE && clock.phase() != FlightPhase.APPROACH)) {
                break;
            }
        }
        if (placed && (!belongs(clock.phase(), level) || clock.phase().where() != placedFor)) {
            placed = false;
        }
        if (placed) {
            frozen = position(1);
        }
        float turn = net.minecraft.util.Mth.wrapDegrees(wantedArrivalSun - arrivalSun);
        arrivalSun += turn * 0.05f;
        if (belongs(FlightPhase.BOARDING, level) && clock.phase().where() == FlightPhase.Where.ORIGIN) {
            departureSun = sunIn(level);
        }
        shakeBefore = shake;
        shake = (float) shakeNow();
        input(game, aboard);
        if (clock.phase() == FlightPhase.APPROACH && placed && !sawGround && aboard && groundIsThere(game)) {
            sawGround = true;
            send(FlightPayloads.Act.SEES_GROUND);
        }
        Exhaust.tick(this, game);
        if (aboard) {
            seat = game.player.getVehicle();
        } else if (seat != null) { // between two worlds
            motion().step(seat, thrust(0), shake, fuel);
        }
        return true;
    }

    private static boolean groundIsThere(Minecraft game) {
        int x = game.player.getBlockX() >> 4, z = game.player.getBlockZ() >> 4, r = Math.min(4, game.options.getEffectiveRenderDistance() - 1);
        for (int i = -r; i <= r; i++) {
            for (int j = -r; j <= r; j++) {
                if (!game.level.getChunkSource().hasChunk(x + i, z + j)) {
                    return false;
                }
            }
        }
        return true;
    }

    private void input(Minecraft game, boolean aboard) {
        boolean free = aboard && game.gui.screen() == null;
        boolean jump = free && game.options.keyJump.isDown(), sneak = free && game.options.keyShift.isDown();
        FlightPhase phase = clock.phase();
        if (phase == FlightPhase.BOARDING && jump) {
            if (warned && !letGo) {
                held = 0;
            } else if (++held == HOLD && !warned && Checklist.risky(game.player, this)) {
                warned = true;
                letGo = false;
                held = 0;
            } else if (held == HOLD) {
                send(Seen.shortens() ? FlightPayloads.Act.LAUNCH : FlightPayloads.Act.LAUNCH_IN_FULL);
            }
        } else {
            held = 0;
            letGo = true;
            warned &= phase == FlightPhase.BOARDING;
        }
        boolean toLeft = free && phase == FlightPhase.BOARDING && game.options.keyLeft.isDown(), toRight = free && phase == FlightPhase.BOARDING && game.options.keyRight.isDown();
        if (toLeft && !left || toRight && !right) {
            send(toRight ? FlightPayloads.Act.NEXT_STOP : FlightPayloads.Act.LAST_STOP);
            warned = false;
            turned = toRight ? 1 : -1;
        }
        left = toLeft;
        right = toRight;
        turned *= 0.75f;
        if (phase == FlightPhase.IGNITION && sneak && !sneaking) {
            send(FlightPayloads.Act.ABORT);
        }
        sneaking = sneak;
        boolean hurry = phase == FlightPhase.CRUISE && jump;
        if (hurry != hurrying) {
            hurrying = hurry;
            send(hurry ? FlightPayloads.Act.HURRY : FlightPayloads.Act.NO_HURRY);
        }
    }

    private static void send(int what) {
        if (ClientPlayNetworking.canSend(FlightPayloads.Act.TYPE)) {
            ClientPlayNetworking.send(new FlightPayloads.Act(what));
        }
    }

    // ---- what is to be drawn ----------------------------------------------------------------------------------

    /** Ticks one has to hold the key to launch. */
    public static final int HOLD = 24;

    public FlightPhase phase() {
        return clock.phase();
    }

    /** Ticks into the phase, with the part of the tick that has passed. */
    public double ticks(float partial) {
        if (clock.phase() == FlightPhase.BOARDING) {
            return 0;
        }
        return Math.min(clock.ticks() + (Minecraft.getInstance().isPaused() ? 0 : partial * rate), path.times().of(clock.phase()));
    }

    public FlightPath path() {
        return path;
    }

    public FlightPath.Sky sky(float partial) {
        return path.sky(clock.phase(), ticks(partial));
    }

    /** Where the ship is in the world that is being drawn. Between two worlds it stays where it was. */
    public Vec3 position(float partial) {
        return placed ? base.add(0, path.climb(clock.phase(), ticks(partial)), 0) : frozen;
    }

    /** Blocks above the ground, or a very large number when no ground can be drawn. */
    public double height(float partial) {
        if (clock.phase().where() == FlightPhase.Where.SPACE || !placed || path.docking(clock.phase())) {
            return 1e6;
        }
        return path.climb(clock.phase(), ticks(partial));
    }

    public ShipMotion motion() {
        return ShipMotion.of(seat != null ? seat : Minecraft.getInstance().player);
    }

    public boolean placed() {
        return placed;
    }

    public Vec3 base() {
        return base;
    }

    public int ship() {
        return ship;
    }

    public float fuel() {
        return fuel;
    }

    public boolean needsKit() {
        return needsKit;
    }

    /** 1 just after one went on to the next place, -1 after going back. */
    public float turned() {
        return turned;
    }

    public int verdict() {
        return verdict;
    }

    public boolean waiting() {
        return waiting;
    }

    public int rate() {
        return rate;
    }

    /** Something is missing, and they still have to say that they want to go. */
    public boolean warned() {
        return warned;
    }

    public int age() {
        return age;
    }

    /** 0..1 while the launch key is being held. */
    public float held(float partial) {
        return held == 0 ? 0 : Math.min(1, (held + partial) / HOLD);
    }

    public static float sunIn(ClientLevel level) {
        return level.environmentAttributes().getDimensionValue(EnvironmentAttributes.SUN_ANGLE);
    }

    /** Angle of the Sun, in degrees, turning from the sky of the origin to that of the destination during the cruise. */
    public float sun(float partial) {
        FlightPath.Sky sky = sky(partial);
        double t = clock.phase() == FlightPhase.CRUISE ? Ease.smoother(Ease.ramp(0.1, 0.9, sky.way())) : clock.phase().ordinal() < FlightPhase.CRUISE.ordinal() ? 0 : 1;
        float to = clock.phase().where() == FlightPhase.Where.DESTINATION && placed && level != null ? sunIn(level) : arrivalSun;
        return departureSun + net.minecraft.util.Mth.wrapDegrees(to - departureSun) * (float) t;
    }

    /** 0..1, how hard the engine burns. */
    public double thrust(float partial) {
        double n = ticks(partial), t = n / path.times().of(clock.phase());
        return switch (clock.phase()) {
            case IGNITION -> path.from().station() ? 0.1 * Ease.smooth(Ease.ramp(0.5, 1, t)) : 0.85 * Ease.smooth(Ease.ramp(0.45, 1, t));
            case ASCENT -> path.from().station() ? 0.1 * Ease.ramp(0, 0.1, t) + 0.75 * Ease.smooth(Ease.ramp(0.75, 1, t)) : 0.85 + 0.15 * Ease.ramp(0, 0.2, t);
            case ORBIT -> 1 - Ease.smooth(Ease.ramp(0, 0.35, t));
            case CRUISE -> 0.7 * (Ease.smooth(Ease.ramp(0.02, 0.05, t)) * (1 - Ease.smooth(Ease.ramp(0.16, 0.2, t))) + Ease.smooth(Ease.ramp(0.8, 0.84, t)) * (1 - Ease.smooth(Ease.ramp(0.93, 0.97, t))));
            case LANDING -> path.to().station() ? 0.45 * (1 - Ease.smooth(Ease.ramp(0, 0.5, t))) + 0.18 * Math.max(0, Math.sin(n * 0.35)) * (1 - Ease.ramp(0.9, 1, t)) : 0.25 * Ease.smooth(Ease.ramp(0.02, 0.1, t)) + 0.55 * Ease.smooth(Ease.ramp(0.3, 0.6, t)) - 0.25 * Ease.smooth(Ease.ramp(0.8, 0.95, t));
            case ARRIVAL -> path.to().station() ? 0 : 0.5 * (1 - Ease.smooth(Ease.ramp(0, 0.2, t)));
            default -> 0;
        };
    }

    /** 0 with the legs folded, 1 with the legs out. */
    public double legs(float partial) {
        double t = ticks(partial) / path.times().of(clock.phase());
        return switch (clock.phase()) {
            case BOARDING, IGNITION, ARRIVAL -> 1;
            case ASCENT -> 1 - Ease.smoother(Ease.ramp(0.12, 0.32, t));
            case LANDING -> Ease.smoother(Ease.ramp(0.45, 0.68, t));
            default -> 0;
        };
    }

    /** How far the shock absorbers are pressed in, 0..1, with a small bounce after touching down. */
    public double squat(float partial) {
        double n = ticks(partial);
        return clock.phase() == FlightPhase.ARRIVAL ? Math.exp(-n / 9) * Math.max(0, Math.cos(n * 0.32)) * Ease.ramp(0, 3, n) : 0;
    }

    private double shakeNow() {
        double thrust = thrust(0);
        return switch (clock.phase()) {
            case IGNITION -> thrust;
            case ASCENT -> thrust * (1 - 0.8 * Ease.ramp(200, 700, path.climb(clock.phase(), clock.ticks())));
            case LANDING -> thrust * (0.15 + 0.6 * (1 - Ease.ramp(0, 120, path.climb(clock.phase(), clock.ticks()))));
            case ARRIVAL -> squat(0) * 1.6;
            default -> 0;
        };
    }

    public float shake(float partial) {
        return shakeBefore + (shake - shakeBefore) * partial;
    }
}
