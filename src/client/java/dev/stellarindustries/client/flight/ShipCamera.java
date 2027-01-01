package dev.stellarindustries.client.flight;

import dev.stellarindustries.client.anim.Seen;
import dev.stellarindustries.client.fall.FallCamera;
import dev.stellarindustries.client.fall.Falling;
import dev.stellarindustries.core.flight.Film;
import dev.stellarindustries.core.flight.FlightPhase;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.core.math.Vec;
import dev.stellarindustries.flight.RocketEntity;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Three ways to watch a flight, and the usual key changes between them: from the seat, as a film, or from a place one chooses. One
 * passes into the other without a cut. All of them turn with the ship, for in space there is no up.
 */
public final class ShipCamera {
    private enum Mode { SEAT, FILM, CHASE, HELD }

    /** @param inside 0..1, how far the camera is inside the hull */
    public record Shot(Vec3 at, Quaternionf turn, float yaw, float pitch, double fov, double inside) {
    }

    private static final double CHANGE = 1.3;
    /** 0..1, whether what one sees and hears is that of somebody in the cabin. */
    public static double inside() {
        return shot == null ? 1 : shot.inside;
    }

    private static Mode mode = Mode.SEAT, from = Mode.SEAT;
    private static double change = 1;
    private static long last;
    /** Where the person looked in the cabin, and how far they have turned the camera of the film. */
    private static float seatYaw, seatPitch;
    private static double lookX, lookY, still, chaseYaw = 0.6, chasePitch = 0.25;
    private static double lift, pull = 1;
    private static @Nullable CameraType chosen;
    private static boolean aboard;
    private static @Nullable Shot shot;
    private static float partial;
    /** The last one, and the one in which the film of a flight ended. */
    private static Film.@Nullable View view, held;

    private ShipCamera() {
    }

    /** How much of the tick has passed in the picture that is being drawn. Ship and sky have to use the same as the camera. */
    public static float partial() {
        return partial;
    }

    /** What the picture that is being drawn is seen from, or null when the game's own camera has its way. */
    public static @Nullable Shot shot() {
        return shot;
    }

    /** At the start the camera goes outside by itself, and after the landing it comes back. Whoever wants it otherwise changes it once. */
    static void phase(FlightPhase was, FlightPhase is, boolean here) {
        Minecraft game = Minecraft.getInstance();
        CameraType now = game.options.getCameraType();
        if (!here) {
            return;
        }
        if (was == FlightPhase.BOARDING && is == FlightPhase.IGNITION) {
            begin(game);
        } else if (chosen != null && now != chosen && is != FlightPhase.BOARDING) {
            chosen = now;
            Seen.film(now == CameraType.THIRD_PERSON_BACK);
        }
    }

    static void begin(Minecraft game) {
        if (Seen.film() && game.options.getCameraType().isFirstPerson()) {
            game.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
        chosen = game.options.getCameraType();
    }

    /** The flight is over, and the next one would begin with the ship turned the other way. Whoever sits in it must not notice. */
    static void end(Minecraft game, Film.Frame before) {
        LocalPlayer p = game.player;
        if (p != null) {
            Vector3f f = seat(before).transform(new Vector3f(0, 0, 1));
            float turn = (float) -Math.toDegrees(Math.atan2(f.x, f.z));
            seatYaw += turn;
            set(p, mode == Mode.SEAT ? p.getYRot() + turn : seatYaw, mode == Mode.SEAT ? p.getXRot() : seatPitch);
        }
        held = view;
        if (chosen != null) {
            game.options.setCameraType(CameraType.FIRST_PERSON);
            chosen = null;
            if (mode != Mode.SEAT) {
                mode = Mode.HELD;
            }
        }
    }

    private static void set(LocalPlayer p, float yaw, float pitch) {
        p.setYRot(yaw);
        p.setXRot(pitch);
        p.yRotO = yaw;
        p.xRotO = pitch;
    }

    private static Vec dir(float yaw, float pitch) {
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
        return new Vec(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
    }

    private static Vec turn(Quaternionf q, Vec v) {
        Vector3f r = q.transform(new Vector3f((float) v.x(), (float) v.y(), (float) v.z()));
        return new Vec(r.x, r.y, r.z);
    }

    /** From the axes of the ship as it stood before the launch to those it has now. */
    private static Quaternionf seat(Film.Frame f) {
        Film.Frame stood = new Film.Frame(f.script, 0);
        return hull(f).mul(hull(stood).conjugate());
    }

    /** From the axes of the model to those of the world. */
    public static Quaternionf hull(Film.Frame f) {
        return axes(f.game(f.left), f.game(f.nose), f.game(f.right));
    }

    private static Quaternionf axes(Vec x, Vec y, Vec z) {
        return new Matrix3f((float) x.x(), (float) x.y(), (float) x.z(), (float) y.x(), (float) y.y(), (float) y.z(), (float) z.x(), (float) z.y(), (float) z.z()).getNormalizedRotation(new Quaternionf()).normalize();
    }

    private static Film.View from(Mode m, ClientFlight.Now now, LocalPlayer p, float partial, double usual) {
        Film.Frame f = now.frame();
        if (m == Mode.SEAT) {
            boolean here = mode == Mode.SEAT;
            float yaw = here ? p.getViewYRot(partial) : seatYaw, pitch = here ? p.getViewXRot(partial) : seatPitch;
            Quaternionf q = seat(f);
            return new Film.View(f.game(f.nose).scale(1.6), turn(q, dir(yaw, pitch)), turn(q, dir(yaw, pitch - 90)), usual);
        }
        if (m == Mode.HELD && held != null) {
            return held;
        }
        Film.View v = m == Mode.FILM ? Film.film(f) : Film.chase(f, chaseYaw, chasePitch, 16);
        return new Film.View(f.game(v.at()), f.game(v.look()), f.game(v.up()), v.fov());
    }

    /** Called once for each picture, before anything else asks for it. */
    public static void prepare(@Nullable Entity eyes, float part, double usualFov) {
        partial = part;
        Minecraft game = Minecraft.getInstance();
        ClientFlight flight = ClientFlight.get();
        LocalPlayer p = game.player;
        if (Falling.own() != null && p != null && eyes == p) {
            shot = FallCamera.shot(part);
            aboard = false;
            return;
        }
        long time = System.nanoTime();
        double step = Math.min(0.1, (time - last) / 1e9);
        last = time;
        if (flight == null || flight.path() == null || p == null || eyes != p || !(flight.phase().flying() || p.getVehicle() instanceof RocketEntity)) {
            shot = null;
            aboard = false;
            return;
        }
        CameraType type = game.options.getCameraType();
        boolean under = flight.phase() != FlightPhase.BOARDING;
        Mode want = type.isFirstPerson() ? Mode.SEAT : type == CameraType.THIRD_PERSON_BACK && under ? Mode.FILM : Mode.CHASE;
        if (!aboard) { // just got in, or came back into the game
            aboard = true;
            mode = from = want;
            change = 1;
            lift = 0;
            pull = 1;
            lookX = lookY = 0;
            if (!under) {
                Film.Frame stands = new Film.Frame(flight.path().script(), 0);
                set(p, stands.game(stands.left).x() < 0 ? -90 : 90, 4); // out of the large window
            }
            seatYaw = p.getYRot();
            seatPitch = p.getXRot();
        }
        if (want != mode) {
            if (mode == Mode.SEAT) {
                seatYaw = p.getYRot();
                seatPitch = p.getXRot();
            } else if (want == Mode.SEAT && mode != Mode.HELD) {
                set(p, seatYaw, seatPitch);
            }
            from = mode;
            mode = want;
            change = 0;
        }
        change = Math.min(1, change + step / CHANGE);
        if (mode != Mode.SEAT) { // the mouse turns the camera and not the person
            double dx = p.getYRot() - seatYaw, dy = p.getXRot() - seatPitch;
            set(p, seatYaw, seatPitch);
            if (mode == Mode.FILM) {
                still = dx != 0 || dy != 0 ? 0 : still + step;
                lookX = Math.clamp(lookX + dx, -60, 60);
                lookY = Math.clamp(lookY + dy, -60, 60);
                if (still > 2) {
                    double k = Math.exp(-step * 2.2);
                    lookX *= k;
                    lookY *= k;
                }
            } else {
                chaseYaw -= Math.toRadians(dx);
                chasePitch = Math.clamp(chasePitch + Math.toRadians(dy), -1.35, 1.35);
            }
        }
        ClientFlight.Now now = flight.now(partial);
        if (flight.phase() == FlightPhase.IGNITION && mode == Mode.FILM && from == Mode.SEAT) { // on a slow computer too one is outside before the engine is lit
            change = Math.max(change, Math.min(1, (now.moment().t - now.frame().script.start) / CHANGE));
        }
        Film.View v = from(mode, now, p, partial, usualFov);
        if (change < 1) {
            v = Film.blend(from(from, now, p, partial, usualFov), v, Ease.smoother(change));
        }
        view = v;
        // the harder the engine pushes, the more it shakes
        var m = now.moment();
        double s = (m.thrust * (m.nearEarth ? 0.018 : 0.006) * (m.height < 90000 ? 1 : 0.35) + m.fire * 0.03) * game.options.screenEffectScale().get() * 0.28, t = (flight.age() + partial) / 20;
        Vec look = s < 1e-5 ? v.look() : v.look().add(new Vec(Math.sin(t * 43) + Math.sin(t * 71.3), Math.sin(t * 51) + Math.sin(t * 67), Math.sin(t * 47) + Math.sin(t * 63)).scale(s)).normalize();
        Vec right = look.cross(v.up()).normalize(), up = right.cross(look);
        double turned = mode == Mode.FILM ? Ease.smoother(change) : from == Mode.FILM ? 1 - Ease.smoother(change) : 0;
        if (turned > 0 && (lookX != 0 || lookY != 0)) {
            look = look.rotate(up, -Math.toRadians(lookX) * turned);
            right = look.cross(up).normalize();
            look = look.rotate(right, -Math.toRadians(lookY) * turned);
            up = right.cross(look);
        }
        Vec nose = now.frame().game(now.frame().nose);
        double deep = v.at().add(nose.scale(-1.6)).length(), inside = 1 - Ease.smooth(Ease.ramp(1.75, 2.5, deep));
        Vec3 at = now.middle().add(v.at().x(), v.at().y(), v.at().z());
        at = inside > 0 ? at : clear(game, p, now.middle(), at, flight.height(partial), step);
        Quaternionf q = axes(right, up, look.scale(-1));
        shot = new Shot(at, q, (float) Math.toDegrees(Math.atan2(-look.x(), look.z())), (float) -Math.toDegrees(Math.asin(Math.clamp(look.y(), -1, 1))), v.fov(), inside);
    }

    /** For another film than that of a flight. */
    public static Shot shoot(Vec3 at, Vec look, Vec up, double fov) {
        Vec right = look.cross(up).normalize();
        return new Shot(at, axes(right, right.cross(look), look.scale(-1)), (float) Math.toDegrees(Math.atan2(-look.x(), look.z())), (float) -Math.toDegrees(Math.asin(Math.clamp(look.y(), -1, 1))), fov, 0);
    }

    /** Near the ground there can be a hill or a tree where the camera wants to be. */
    public static Vec3 clear(Minecraft game, LocalPlayer p, Vec3 ship, Vec3 at, double height, double step) {
        double up = 0, near = 1;
        if (height < 120 && game.level != null) {
            int ground = game.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(at.x), (int) Math.floor(at.z));
            if (ground > game.level.getMinY()) {
                up = Math.max(0, ground + 0.6 - at.y);
            }
            Vec3 high = at.add(0, up, 0);
            HitResult hit = game.level.clip(new ClipContext(ship, high, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p));
            if (hit.getType() != HitResult.Type.MISS) {
                near = Math.max(0.3, (hit.getLocation().distanceTo(ship) - 0.4) / high.distanceTo(ship));
            }
        }
        double k = 1 - Math.exp(-step * 4);
        lift = step >= 0.1 ? up : lift + (up - lift) * k;
        pull = step >= 0.1 ? near : pull + (near - pull) * (near < pull ? 1 - Math.exp(-step * 9) : k);
        return ship.add(at.add(0, lift, 0).subtract(ship).scale(pull));
    }
}
