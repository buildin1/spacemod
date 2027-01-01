package dev.stellarindustries.client.anim;

import dev.stellarindustries.core.anim.Playhead;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.flight.ShipMark;
import dev.stellarindustries.world.Places;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The first time somebody climbs out on the Moon: the camera waits at the foot of the ladder for the boot. Walking off ends it at once. */
public final class FirstStep {
    private static final String CLIP = "player/first_step";
    private static @Nullable Player who;
    private static @Nullable Playhead head;
    private static CameraType before = CameraType.FIRST_PERSON;
    /** Ticks since leaving the seat, which is how long the new place takes to arrive. */
    private static int out = 99;
    private static float yaw;
    private static int age;

    private FirstStep() {
    }

    static void tick(Minecraft game) {
        Player p = game.player;
        boolean rides = p != null && p.getVehicle() instanceof RocketEntity;
        if (head != null) {
            age++;
            if (p != who || head.done() || p.isDeadOrDying() || p.isPassenger() || p.hurtTime > 0 || age > 6 && walks(game.options)) {
                game.options.setCameraType(before);
                head = null;
                who = null;
            }
        } else if (out == 3 && p != null && p.isAlive() && p.level().dimension().equals(Places.MOON) && Seen.never(CLIP)) {
            ShipMark ship = ShipMark.of(p);
            Vec3 away = ship == null ? Vec3.ZERO : p.position().subtract(Vec3.atBottomCenterOf(ship.at()));
            yaw = away.horizontalDistance() < 1 ? p.getYRot() : Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-away.x, away.z)));
            for (int i = 0; i < 2; i++) { // now, and a tick ago
                p.setYRot(yaw);
                p.setXRot(0);
                p.setYBodyRot(yaw);
                p.setYHeadRot(yaw);
                p.setOldPosAndRot();
            }
            Seen.speed(CLIP);
            who = p;
            age = 0;
            before = game.options.getCameraType();
            game.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            Body.mixerOf(p).play(ClipFile.get(CLIP), 1);
            head = Body.mixerOf(p).now();
        }
        out = rides ? 0 : Math.min(out + 1, 99);
    }

    private static boolean walks(Options o) {
        for (KeyMapping key : new KeyMapping[]{o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump, o.keyAttack, o.keyUse, o.keyInventory}) {
            if (key.isDown()) {
                return true;
            }
        }
        return false;
    }

    public static boolean playing() {
        return head != null;
    }

    static boolean moves(Player p) {
        return head != null && p == who;
    }

    private static float value(String name, float partial, float otherwise) {
        return head.clip().value(name, head.time(partial), otherwise);
    }

    public static DeathScene.@Nullable View view(float partial) {
        if (head == null || who == null) {
            return null;
        }
        return new DeathScene.View(who.getPosition(partial).add(0, value("camera_height", partial, 1), 0), yaw + value("camera_yaw", partial, 180), value("camera_pitch", partial, 10), value("camera_distance", partial, 3));
    }

    public static void draw(GuiGraphicsExtractor g) {
        if (head != null) {
            int w = g.guiWidth(), h = g.guiHeight(), bar = Math.round(h * 0.09f * value("bars", g.deltaTracker().getGameTimeDeltaPartialTick(false), 0));
            if (bar > 0) {
                g.fill(0, 0, w, bar, 0xFF000000);
                g.fill(0, h - bar, w, h, 0xFF000000);
            }
        }
    }
}
