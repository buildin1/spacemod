package dev.stellarindustries.client.flight;

import dev.stellarindustries.client.anim.Seen;
import dev.stellarindustries.core.flight.Film;
import dev.stellarindustries.core.flight.FlightClock;
import dev.stellarindustries.core.flight.FlightPath;
import dev.stellarindustries.core.flight.FlightPhase;
import dev.stellarindustries.core.flight.FlightScript;
import dev.stellarindustries.core.flight.FlightTimes;
import dev.stellarindustries.core.flight.Light;
import dev.stellarindustries.core.flight.Stop;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.core.math.Vec;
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
public final class ClientFlight implements Voyage {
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
    /** Ticks that the ship has gone around in orbit because the landing place was not ready. */
    private int circled;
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

    /** From the first moment of the countdown on nothing but the flight should be on the screen. */
    public static boolean underway() {
        return current != null && current.clock.phase() != FlightPhase.BOARDING;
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
        boolean fresh = path == null, aboard = game.player != null && game.player.getVehicle() instanceof RocketEntity;
        FlightPhase was = clock.phase();
        ship = s.ship();
        if (!fresh && was == FlightPhase.ARRIVAL && s.phase() == FlightPhase.BOARDING.ordinal() && aboard) {
            ShipCamera.end(game, now(1).frame);
        }
        if (path == null || !path.from().id().equals(s.origin()) || !path.to().id().equals(s.destination()) || pace != s.pace()) {
            path = new FlightPath(Stop.byId(s.origin()), Stop.byId(s.destination()), s.pace());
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
        waiting = phase == FlightPhase.APPROACH && !s.ready();
        if (phase == FlightPhase.APPROACH && s.waited() > 0 && Math.abs(circled - s.waited()) > 10) {
            circled = s.waited();
        }
        wantedArrivalSun = s.sun();
        if (fresh || phase.ordinal() <= FlightPhase.ASCENT.ordinal()) {
            arrivalSun = wantedArrivalSun;
            circled = 0;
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
        now = null;
        ShipCamera.phase(was, clock.phase(), aboard);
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
        RocketSounds.tick(game);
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
        FlightPhase was = clock.phase();
        for (int i = 0; i < rate; i++) {
            // One phase follows the other by itself. Only before the last leg the ship waits for the server, and goes around until then.
            if (clock.phase() != FlightPhase.BOARDING && clock.tick(path.times(), clock.phase() != FlightPhase.APPROACH)) {
                break;
            }
        }
        if (clock.phase() == FlightPhase.APPROACH && clock.ticks() >= path.times().of(FlightPhase.APPROACH)) {
            circled++;
        }
        ShipCamera.phase(was, clock.phase(), aboard);
        if (placed && (!belongs(clock.phase(), level) || clock.phase().where() != placedFor)) {
            placed = false;
        }
        if (placed) {
            now = null;
            frozen = now(1).middle;
            now = null;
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
            } else if (++held == HOLD && !warned && Checklist.risky(game.player, this, false)) {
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
        boolean hurry = phase == FlightPhase.CRUISE && jump && path.times().mayHurry(path.second(phase, clock.ticks()));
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

    /**
     * One moment of the flight as it is drawn.
     *
     * @param t      the second of the script
     * @param middle where the middle of the ship is in the world that is being drawn
     */
    public record Now(double t, Film.Frame frame, Light light, Vec3 middle) {
        public FlightScript.Moment moment() {
            return frame.now;
        }

        /** Where the landing place is, seen from the middle of the ship. */
        public Vec ground() {
            return frame.game(frame.ground);
        }
    }

    private @Nullable Now now;
    private int nowAge = -1;
    private float nowPartial;

    /** Worked out once for each picture, so that ship, sky and camera cannot disagree. */
    @Override
    public Now now(float partial) {
        if (now == null || nowAge != age || nowPartial != partial) {
            double t = path.second(clock.phase(), ticks(partial));
            Film.Frame f = new Film.Frame(path.script(), path.script().sample(t, circling(partial)));
            if (path.script().hop && level != null) {
                double turn = stationTurn(level, partial) - groundTurn;
                groundTurn += turn - 2 * Math.PI * Math.round(turn / (2 * Math.PI)); // the shorter way, and never with a jump
                f.now.drift = groundTurn * path.script().drifting(t);
            }
            Vec3 middle = !placed ? frozen : clock.phase().where() == FlightPhase.Where.SPACE ? base.add(0, Film.Frame.MIDDLE, 0) : drawn(f, base);
            double eye = f.now.height + Film.Frame.MIDDLE;
            now = new Now(t, f, new Light(f, sunAngle(t), eye, (age + partial) / 20.0), middle);
            nowAge = age;
            nowPartial = partial;
        }
        return now;
    }

    private static final double BESIDE = 240;

    /** Whether the blocks of a station stand where the ship really sees them. From further away it is only a point of light. */
    public static boolean showsStation(Film.Frame f) {
        return f.now.atStation && f.now.rise > -1 && f.now.rise < FlightPath.TOP && Math.abs(f.now.along) < BESIDE;
    }

    /** Blocks between the ship and its station, or a very large number. */
    public double toStation(float partial) {
        FlightScript.Moment m = now(partial).moment();
        return m.atStation ? Math.hypot(m.along, m.rise) : 1e9;
    }

    /** A station goes around once in an hour and a half, and the ground below it turns away. */
    public static double stationTurn(ClientLevel level, float partial) {
        return 2 * Math.PI * ((level.getGameTime() + partial) % STATION_ROUND) / STATION_ROUND;
    }

    private static final int STATION_ROUND = 92 * 60 * 20;
    private double groundTurn;

    /** Near the ground the ship is where it is. High up only the sky shows how high, and the world stays where it is. */
    public static Vec3 drawn(Film.Frame f, Vec3 base) {
        return base.add(Math.clamp(f.now.along, -BESIDE, BESIDE), FlightPath.rise(f.now) + Film.Frame.MIDDLE, 0);
    }

    /** How far it has gone around while it waited. What is left of a round when the landing begins is flown a little faster or slower. */
    private double circling(float partial) {
        if (circled == 0) {
            return 0;
        }
        double turn = (circled + (clock.phase() == FlightPhase.APPROACH ? partial : 0)) * path.times().circling();
        if (clock.phase() == FlightPhase.APPROACH) {
            return turn;
        }
        turn -= 2 * Math.PI * Math.round(turn / (2 * Math.PI));
        return clock.phase() == FlightPhase.LANDING ? turn * (1 - Ease.smoother(Ease.ramp(0, 60, ticks(partial)))) : 0;
    }

    /** The direction to the Sun in the plane of the flight. On the way it moves from where it stood at the start to where it stands at the other end. */
    private double sunAngle(double t) {
        FlightScript s = path.script();
        double from = s.firstSite() - Math.toRadians(departureSun);
        boolean there = clock.phase().where() == FlightPhase.Where.DESTINATION && placed && level != null;
        double to = s.lastSite() - Math.toRadians(there ? sunIn(level) : arrivalSun), turn = to - from;
        turn -= 2 * Math.PI * Math.round(turn / (2 * Math.PI));
        return from + turn * Ease.smoother(Ease.ramp(s.sunTurns()[0], s.sunTurns()[1], t));
    }

    /** Blocks above the ground, or a very large number when no ground can be drawn. */
    @Override
    public double height(float partial) {
        return clock.phase().where() == FlightPhase.Where.SPACE || !placed ? 1e6 : now(partial).moment().height;
    }

    public ShipMotion motion() {
        return ShipMotion.of(seat != null ? seat : Minecraft.getInstance().player);
    }

    @Override
    public boolean placed() {
        return placed;
    }

    @Override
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

    public boolean mayHurry() {
        return clock.phase() == FlightPhase.CRUISE && path.times().mayHurry(path.second(clock.phase(), clock.ticks()));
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

    /** 0..1, how hard the engine burns. */
    public double thrust(float partial) {
        return now(partial).moment().thrust;
    }

    private double shakeNow() {
        FlightScript.Moment m = now(0).moment();
        return m.thrust * (m.nearEarth ? 0.9 : 0.35) * (m.height < 90000 ? 1 : 0.35) + m.fire * 1.2 + (clock.phase() == FlightPhase.ARRIVAL ? m.squat : 0);
    }

    public float shake(float partial) {
        return shakeBefore + (shake - shakeBefore) * partial;
    }
}
