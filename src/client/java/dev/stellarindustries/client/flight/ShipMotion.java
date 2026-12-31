package dev.stellarindustries.client.flight;

import dev.stellarindustries.client.anim.ClipFile;
import dev.stellarindustries.client.anim.Cues;
import dev.stellarindustries.core.anim.Playhead;
import dev.stellarindustries.core.anim.RigPose;
import dev.stellarindustries.core.anim.Spring;
import dev.stellarindustries.core.flight.FlightPhase;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.registry.SIBlocks;
import dev.stellarindustries.world.Places;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Everything on a ship that has a will of its own: hatch, mast, aerial, and in the cabin levers, dials and the chick on a string. */
public final class ShipMotion {
    private static final Map<UUID, ShipMotion> ALL = new HashMap<>();

    private final Playhead hatch = new Playhead(ClipFile.get("rocket/hatch")).speed(-1);
    private final Playhead arms = new Playhead(ClipFile.get("rocket/gantry_arms"));
    private final Playhead mast = new Playhead(ClipFile.get("rocket/gantry_rise"));
    private final Spring aerialX = new Spring(2.6, 0.06), aerialZ = new Spring(2.3, 0.06);
    private final Spring lever = new Spring(2.2, 0.55), thrustDial = new Spring(1.8, 0.35), fuelDial = new Spring(1.1, 0.5);
    private final Spring stringX = new Spring(0.75, 0.05), stringZ = new Spring(0.7, 0.05), spin = new Spring(0.3, 0.1);
    private FlightPhase last = FlightPhase.BOARDING;
    private boolean pad;
    private int age;
    private int idle;

    private ShipMotion() {
    }

    public static ShipMotion of(Entity ship) {
        return ALL.computeIfAbsent(ship.getUUID(), id -> new ShipMotion());
    }

    public static void forgetAll() {
        ALL.clear();
    }

    /** Once a tick for every ship in sight, whoever flies it. */
    public static void tick(RocketEntity ship) {
        ClientFlight flight = ClientFlight.get();
        boolean own = flight != null && flight.ship() == ship.getId();
        of(ship).step(ship, own ? flight.thrust(0) : ship.phase() == FlightPhase.ASCENT || ship.phase() == FlightPhase.LANDING ? 0.8 : 0, own ? flight.shake(0) : 0.4, own ? flight.fuel() : 1);
    }

    /** Between two worlds the own ship has no entity for a moment. Its parts go on moving all the same. */
    public void step(Entity ship, double thrust, double shake, double fuel) {
        age++;
        idle = 0;
        FlightPhase phase = ship instanceof RocketEntity r ? r.phase() : last;
        boolean near = false;
        if (phase == FlightPhase.BOARDING) {
            for (Player p : ship.level().players()) {
                near |= !p.isPassenger() && !p.isSpectator() && p.distanceToSqr(ship) < 30;
            }
        }
        hatch.speed(near ? 1 : -1.4);
        hatch.advance(1, cue -> Cues.play(cue, ship));
        if (ship instanceof RocketEntity r) {
            pad = r.built() >= 1 && ship.level().getBlockState(BlockPos.containing(r.base().subtract(0, 0.05, 0))).is(SIBlocks.LAUNCH_PAD);
            double up = ship.getY() - r.base().y;
            boolean away = phase.ordinal() > FlightPhase.ASCENT.ordinal() && phase != FlightPhase.ARRIVAL || phase == FlightPhase.ASCENT && up > 60;
            if (age == 1 && (phase != FlightPhase.BOARDING || ship.tickCount > 40)) { // has been standing here before one came
                mast.seek(away ? 0 : mast.clip().length());
            }
            mast.speed(away ? -0.7 : 1);
        }
        arms.speed(phase == FlightPhase.BOARDING || phase == FlightPhase.ARRIVAL ? -1 : 1);
        if (pad) {
            mast.advance(1, cue -> Cues.play(cue, ship));
            if (mast.done()) {
                arms.advance(1, cue -> Cues.play(cue, ship));
            }
        }
        if (phase != last) {
            aerialX.push(phase == FlightPhase.ARRIVAL ? 260 : phase == FlightPhase.ASCENT ? -140 : 40);
            aerialZ.push(phase == FlightPhase.ARRIVAL ? -160 : 50);
            if (phase == FlightPhase.ARRIVAL) {
                stringX.push(240);
            }
            last = phase;
        }
        double t = age;
        aerialX.tick(shake * 5 * Math.sin(t * 1.9) + shake * 3 * Math.sin(t * 3.1));
        aerialZ.tick(shake * 5 * Math.cos(t * 2.3));
        lever.tick(thrust);
        thrustDial.tick(thrust + 0.03 * shake * Math.sin(t * 2.7));
        fuelDial.tick(fuel);
        boolean ground = !phase.flying(), space = phase.where() == FlightPhase.Where.SPACE || phase == FlightPhase.APPROACH;
        double gravity = thrust > 0.04 ? Math.max(thrust * 1.3, space ? 0 : 0.17) : space ? 0 : ship.level().dimension().equals(Places.MOON) ? 0.17 : 1;
        if (gravity > 0) {
            stringX.tick(ground ? 1.2 * Math.sin(t * 0.05) : shake * 16 * Math.sin(t * 0.7), gravity);
            stringZ.tick(shake * 12 * Math.cos(t * 0.53), gravity);
            spin.tick(0, gravity);
        } else { // nothing pulls at it: it drifts wherever it likes
            stringX.tick(95 + 38 * Math.sin(t * 0.021), 0.12);
            stringZ.tick(34 * Math.sin(t * 0.017 + 1), 0.12);
            spin.tick(120 * Math.sin(t * 0.011), 0.12);
        }
    }

    public void poseShip(RigPose pose, float partial) {
        hatch.clip().apply(pose, hatch.time(partial), 1);
        pose.turn("aerial", (float) aerialX.at(partial), 0, (float) aerialZ.at(partial));
    }

    /** @return false when there is no mast to be seen */
    public boolean poseGantry(RigPose pose, float partial) {
        if (!pad || mast.time(partial) <= 0) {
            return false;
        }
        mast.clip().apply(pose, mast.time(partial), 1);
        arms.clip().apply(pose, arms.time(partial), 1);
        return true;
    }

    public void poseCabin(RigPose pose, float partial) {
        float pull = (float) (38 - 76 * lever.at(partial));
        for (int i = 1; i <= 4; i++) {
            pose.turn("lever_" + i, pull, 0, 0);
            double shown = i % 2 == 0 ? fuelDial.at(partial) : thrustDial.at(partial);
            pose.turn("needle_" + i, 0, (float) (120 - 240 * Math.clamp(shown, -0.02, 1.04)), 0);
        }
        for (int i = 1; i <= 2; i++) {
            float side = i == 1 ? 1 : -1;
            float x = (float) stringX.at(partial), z = (float) stringZ.at(partial) * side;
            pose.turn("string_" + i, x, 0, z);
            pose.turn("chick_" + i, x * 0.25f, (float) spin.at(partial) * side, z * 0.35f);
        }
    }

    /** Ships that nobody has seen for a while are let go. */
    public static void cleanUp() {
        ALL.values().removeIf(m -> ++m.idle > 600);
    }
}
