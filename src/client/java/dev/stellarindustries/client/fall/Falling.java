package dev.stellarindustries.client.fall;

import dev.stellarindustries.client.anim.ClipFile;
import dev.stellarindustries.client.anim.Seen;
import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.client.flight.Voyage;
import dev.stellarindustries.core.anim.Clip;
import dev.stellarindustries.core.flight.Body;
import dev.stellarindustries.core.flight.Film;
import dev.stellarindustries.core.flight.FlightScript;
import dev.stellarindustries.core.flight.Light;
import dev.stellarindustries.core.flight.Plunge;
import dev.stellarindustries.core.flight.Plunge.Ending;
import dev.stellarindustries.core.flight.Plunge.Stage;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.core.math.Vec;
import dev.stellarindustries.fall.Fall;
import dev.stellarindustries.world.Places;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Everybody who falls from a station, as this computer sees them. What belongs to oneself goes on while one world is exchanged for the other. */
public final class Falling implements Voyage {
    private static final Map<UUID, Falling> ALL = new HashMap<>();
    /** Ticks for which a parachute is still seen after it has done its work. */
    public static final int LIES = 76;
    private static @Nullable CameraType before;

    private final boolean mine;
    private Fall fall;
    private int ticks, age, lost;
    /** Ticks since the landing, since death, and since the shield was thrown off. -1 before. */
    private int landed = -1, dead = -1, shed = -1;
    private int hover;
    private Player who;
    private Vec3 last = Vec3.ZERO, lay = Vec3.ZERO;
    private final Quaternionf was = new Quaternionf(), is = new Quaternionf();
    private final float yaw;
    private float departureSun;
    private ClientFlight.@Nullable Now now;
    private int nowAge = -1;
    private float nowPartial;

    private Falling(Player who, Fall fall, boolean mine) {
        this.who = who;
        this.fall = fall;
        this.mine = mine;
        ticks = fall.ticks();
        if (fall.stage() != Stage.SPACE && who.getY() < fall.y() + Plunge.SHED - 20) { // back in the game, and the shield is long gone
            shed = 999;
        }
        yaw = who.getYRot();
        upright(yaw, is);
        was.set(is);
    }

    // ---- who falls ---------------------------------------------------------------------------------------------

    /** The own fall, until the feet are on the ground again. */
    public static @Nullable Falling own() {
        Minecraft game = Minecraft.getInstance();
        Falling f = game.player == null ? null : ALL.get(game.player.getUUID());
        return f != null && f.mine && f.landed < 0 ? f : null;
    }

    public static @Nullable Falling of(Player p) {
        return ALL.get(p.getUUID());
    }

    public static Iterable<Falling> all() {
        return ALL.values();
    }

    public static int ticksOf(Player p) {
        Falling f = of(p);
        return f == null ? 0 : f.ticks;
    }

    /** The land around the place below is ready to be looked at. */
    public static boolean drawn(Fall f) {
        for (int i = -1; i <= 1; i++) {
            for (int k = -1; k <= 1; k++) {
                if (!Minecraft.getInstance().levelRenderer.isSectionCompiledAndVisible(new BlockPos(f.x() + i * 16, f.y() - 1, f.z() + k * 16), 0)) {
                    return false;
                }
            }
        }
        return true;
    }

    public static void forget() {
        ALL.clear();
        before = null;
    }

    public static void tick(Minecraft game) {
        if (game.level == null || game.isPaused()) {
            return;
        }
        for (Player p : game.level.players()) {
            Fall f = Fall.of(p);
            if (f != null && !ALL.containsKey(p.getUUID())) {
                boolean mine = p == game.player;
                ALL.put(p.getUUID(), new Falling(p, f, mine));
                if (mine && Seen.film() && game.options.getCameraType().isFirstPerson()) {
                    before = game.options.getCameraType();
                    game.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                }
            }
        }
        ALL.values().removeIf(f -> !f.step(game));
    }

    private boolean step(Minecraft game) {
        Player p = mine ? game.player : game.level.getPlayerByUUID(who.getUUID());
        age++;
        now = null;
        if (p == null) {
            return mine && ++lost < 200;
        }
        who = p;
        Fall f = Fall.of(p);
        if (landed >= 0) {
            if (++landed == 44 || p.isDeadOrDying()) {
                end(game);
            }
            return f == null && landed < LIES;
        }
        if (f == null) {
            if (dead >= 0 && p.isAlive()) { // back among the living, somewhere else
                end(game);
                return false;
            }
            if (mine && fall.stage() == Stage.SPACE && ticks > Plunge.arrives(fall.body()) - 30 && ++lost < 100) {
                ticks++;
                return true;
            }
            landed = 0;
            lay = p.position();
            boolean stays = fall.stage() == Stage.OPEN || !fall.ending().lives(); // one still sees the cloth come down, or the scene of the end
            if (!stays) {
                end(game);
            }
            return stays;
        }
        lost = 0;
        if (f != fall) {
            if (f.stage() != fall.stage()) {
                ticks = f.ticks();
                hover = 0;
            } else if (Math.abs(ticks - f.ticks()) > 8) {
                ticks = f.ticks();
            }
            fall = f;
        } else {
            ticks++;
        }
        dead = p.isDeadOrDying() ? dead + 1 : -1;
        if (shed >= 0 || fall.stage() != Stage.SPACE && blocks(1) < Plunge.SHED) {
            shed++;
        }
        if (fall.stage() == Stage.DROP && blocks(1) > 620) {
            hover = Math.min(hover + 1, 170);
        }
        if (game.level.dimension().equals(Places.SPACE)) {
            departureSun = ClientFlight.sunIn(game.level);
        }
        was.set(is);
        Quaternionf want = wanted();
        is.slerp(want, fall.stage() == Stage.OPEN ? 0.2f : fall.stage() == Stage.SPACE && ticks < 150 ? 1 : 0.1f);
        last = p.position();
        return true;
    }

    private void end(Minecraft game) {
        if (mine && before != null) {
            if (game.options.getCameraType() == CameraType.THIRD_PERSON_BACK) {
                game.options.setCameraType(before);
            }
            before = null;
        }
    }

    // ---- where they are ----------------------------------------------------------------------------------------

    public Fall fall() {
        return fall;
    }

    public Player who() {
        return who;
    }

    public double ticks(float partial) {
        return ticks + (Minecraft.getInstance().isPaused() ? 0 : partial);
    }

    public double time(float partial) {
        return (age + partial) / 20;
    }

    /** Ticks since the landing, or -1. */
    public double landed(float partial) {
        return landed < 0 ? -1 : landed + partial;
    }

    public double shed(float partial) {
        return shed < 0 ? -1 : shed + partial;
    }

    public Vec3 lay() {
        return lay;
    }

    /** Blocks above the ground below, for real. */
    private double blocks(float partial) {
        return placed() ? who.getPosition(partial).y - fall.y() : Plunge.TOP;
    }

    @Override
    public boolean placed() {
        ClientLevel level = Minecraft.getInstance().level;
        return level != null && level.dimension().equals(Places.level(fall.body())) && fall.stage() != Stage.SPACE && Math.abs(who.getX() - fall.x()) < 400 && Math.abs(who.getZ() - fall.z()) < 400
                && who.getY() > fall.y() - 30 && who.getY() < fall.y() + Plunge.TOP + 30;
    }

    @Override
    public Vec3 base() {
        return new Vec3(fall.x() + 0.5, fall.y(), fall.z() + 0.5);
    }

    @Override
    public double height(float partial) {
        return placed() ? now(partial).moment().height : 1e6;
    }

    private FlightScript.Moment moment(float partial) {
        Body body = fall.body();
        if (fall.stage() == Stage.SPACE) {
            FlightScript.Moment m = Plunge.sky(body, ticks(partial));
            ClientLevel level = Minecraft.getInstance().level;
            if (level != null && level.dimension().equals(Places.SPACE)) {
                double turn = ClientFlight.stationTurn(level, partial);
                m.drift = (turn - 2 * Math.PI * Math.round(turn / (2 * Math.PI))) * FlightScript.down(body).drifting(m.t);
            }
            return m;
        }
        double h = blocks(partial);
        // while the new world is not there yet one seems to go on falling, and what was too much is caught up with in the clouds
        h -= Math.min(hover + (hover < 170 ? partial : 0), 170) * 1.1 * Ease.smooth(Ease.ramp(470, 720, h));
        return Plunge.above(body, h);
    }

    @Override
    public ClientFlight.Now now(float partial) {
        if (now == null || nowAge != age || nowPartial != partial) {
            FlightScript script = FlightScript.down(fall.body());
            FlightScript.Moment m = moment(partial);
            Film.Frame f = new Film.Frame(script, m);
            now = new ClientFlight.Now(m.t, f, new Light(f, sun(script, m), m.height + 2, time(partial)), who.getPosition(partial).add(0, Film.Frame.MIDDLE, 0));
            nowAge = age;
            nowPartial = partial;
        }
        return now;
    }

    private double sun(FlightScript s, FlightScript.Moment m) {
        ClientLevel level = Minecraft.getInstance().level;
        double from = s.firstSite() - Math.toRadians(departureSun), to = s.lastSite() - Math.toRadians(placed() && level != null ? ClientFlight.sunIn(level) : fall.sun()), turn = to - from;
        turn -= 2 * Math.PI * Math.round(turn / (2 * Math.PI));
        return from + turn * Ease.smoother(Ease.ramp(s.sunTurns()[0], s.sunTurns()[1], m.t));
    }

    /** Where the fall goes, which is where the air comes from. */
    public Vec way(float partial) {
        if (fall.stage() != Stage.SPACE) {
            return new Vec(0, -1, 0);
        }
        Film.Frame f = now(partial).frame();
        return f.game(f.forward);
    }

    // ---- what the fire does ------------------------------------------------------------------------------------

    /** 0..1, how much glows around them. */
    public double fire(float partial) {
        if (landed >= 0) {
            return 0;
        }
        double fire = fall.stage() == Stage.SPACE ? now(partial).moment().fire : 0;
        if (fall.ending() == Ending.METEOR) { // this one never stops burning
            fire = fall.stage() == Stage.SPACE ? ticks(partial) > 400 ? Math.max(fire, 0.5) : fire : 0.5;
        } else if (fall.ending() == Ending.ASH) { // thinner at the end, so that one sees what becomes of them
            fire *= 1 - 0.68 * Ease.smooth(Ease.ramp(312, 366, ticks(partial)));
        }
        return fire;
    }

    /** 0..1, how red they are. */
    public float glow(float partial) {
        if (fall.body().atmosphere() <= 0) {
            return 0;
        }
        return switch (fall.ending()) {
            case METEOR -> fall.stage() == Stage.SPACE ? (float) Ease.smooth(Ease.ramp(272, 335, ticks(partial))) : 0.92f;
            case ASH -> (float) (Ease.smooth(Ease.ramp(276, 322, ticks(partial))) * (1 - Ease.smooth(Ease.ramp(328, 372, ticks(partial)))));
            default -> 0;
        };
    }

    /** 0..1, how black. */
    public float burnt(float partial) {
        return fall.ending() == Ending.ASH && fall.stage() == Stage.SPACE ? (float) Ease.smooth(Ease.ramp(318, 366, ticks(partial))) : 0;
    }

    /** 0 whole, 1 all gone. */
    public float ash(float partial) {
        return fall.ending() == Ending.ASH && fall.stage() == Stage.SPACE ? (float) Ease.ramp(366, 452, ticks(partial)) : 0;
    }

    // ---- how they hold themselves --------------------------------------------------------------------------------

    public @Nullable Clip clip() {
        if (landed >= 0) {
            return null;
        }
        String name = switch (fall.stage()) {
            case SPACE -> ticks < 190 ? "flail" : fall.ending() == Ending.CHUTE ? "shield" : fall.ending() == Ending.ASH ? ticks < 268 ? "brace" : ticks < 372 ? "burn" : "stiff" : fall.ending() == Ending.STONE ? "flail" : "brace";
            case DROP -> fall.ending() == Ending.CHUTE ? shed >= 0 ? "brace" : "shield" : fall.ending() == Ending.METEOR || fall.ending() == Ending.JETS ? "brace" : "flail";
            case OPEN -> ticks < 70 ? "open" : "hang";
            case BRAKE -> "jets";
        };
        return ClipFile.get("player/fall_" + name);
    }

    /** With the face looking this way and the head up. The model looks along -z. */
    private static void upright(float yaw, Quaternionf to) {
        to.rotationY((float) Math.toRadians(180 - yaw));
    }

    private static Quaternionf axes(Vec face, Vec head) {
        Vec z = face.scale(-1), x = head.cross(z).normalize();
        return new Matrix3f((float) x.x(), (float) x.y(), (float) x.z(), (float) head.x(), (float) head.y(), (float) head.z(), (float) z.x(), (float) z.y(), (float) z.z()).getNormalizedRotation(new Quaternionf()).normalize();
    }

    private Quaternionf wanted() {
        Quaternionf q = new Quaternionf();
        double t = ticks, s = age / 20.0;
        if (fall.stage() == Stage.OPEN) {
            upright(who.getYRot(), q);
            double swing = 0.55 * Math.exp(-Math.max(0, t - Plunge.FREED) / 55) * Math.sin(Math.max(0, t - Plunge.FREED) * 0.105) + 0.05 * Math.sin(s * 1.3);
            if (t < Plunge.OUT) { // still lying in the wind
                return new Quaternionf(is).slerp(q, 0.15f);
            }
            return q.rotateLocalX((float) swing).rotateLocalZ((float) (0.06 * Math.sin(s * 0.9)));
        }
        if (fall.stage() == Stage.BRAKE) {
            upright(who.getYRot(), q);
            return q.rotateLocalX((float) (0.05 * Math.sin(s * 1.7))).rotateLocalZ((float) (0.06 * Math.sin(s * 1.1)));
        }
        if (fall.stage() == Stage.SPACE && t < 150) { // slowly head over heels
            upright(yaw, q);
            double turn = 0.00022 * t * t + 0.004 * t;
            return q.premul(new Quaternionf().rotationAxis((float) turn, 0.78f, 0.28f, 0.56f));
        }
        Vec way = way(1), head = new Vec(0, 1, 0);
        double down = Math.asin(Math.clamp(-way.y(), -1, 1)), flat = way.x() < 0 ? -1 : 1;
        head = new Vec(Math.sin(down) * flat, Math.cos(down), 0);
        way = new Vec(Math.cos(down) * flat, -Math.sin(down), 0);
        boolean tumbles = fall.ending() == Ending.STONE || fall.ending() == Ending.ASH && ticks > 372;
        boolean back = fall.ending() == Ending.CHUTE && shed < 0;
        q = axes(back ? way.scale(-1) : way, head);
        if (tumbles) {
            q.premul(new Quaternionf().rotationAxis((float) (s * (fall.ending() == Ending.ASH ? 0.35 : 2.1)), 0.2f, 0.35f, 0.9f));
        } else {
            double shake = 0.03 + 0.10 * fire(1);
            q.rotateX((float) (shake * Math.sin(s * 7.3))).rotateZ((float) (shake * Math.sin(s * 9.1)));
            if (fall.stage() == Stage.DROP && !back) {
                q.rotateLocalY((float) (0.35 * Math.sin(s * 0.8)));
            }
        }
        return q;
    }

    public Quaternionf turn(float partial) {
        return new Quaternionf(was).slerp(is, partial);
    }

    /** The middle of the body, around which it turns. */
    public static final float MIDDLE = 0.95f;
}
