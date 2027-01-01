package dev.stellarindustries.station;

import dev.stellarindustries.core.flight.Body;
import dev.stellarindustries.core.flight.Stop;
import dev.stellarindustries.fall.Falls;
import dev.stellarindustries.life.Gear;
import dev.stellarindustries.life.Trait;
import dev.stellarindustries.world.Places;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Moving without weight. One pushes off and goes on drifting; near walls hands and feet help, outside only the small jets of the suit
 * do. Looking up and moving forward goes up, and there is no floor to fall on.
 */
public final class Drift {
    /** How far from a station somebody may drift before a line pulls them back. */
    private static final double LINE = 90;

    private Drift() {
    }

    /** @return whether this was all the movement there is to do */
    public static boolean travel(Player p, Vec3 input) {
        if (!Places.weightless(p.level().dimension()) || p.isPassenger() || p.getAbilities().flying || p.isSpectator() || p.isSleeping()) {
            return false;
        }
        boolean near = !p.level().noCollision(p, p.getBoundingBox().inflate(0.9)); // something to push against
        double push = near ? 0.021 : Gear.of(p).has(Trait.JETS) ? 0.018 : 0.009, keep = near ? 0.93 : 0.985;
        Vec3 look = p.getLookAngle(), side = Vec3.directionFromRotation(0, p.getYRot() - 90);
        Vec3 want = look.scale(input.z).add(side.scale(input.x)).add(0, (p.isJumping() ? 1 : 0) - (p.isShiftKeyDown() ? 1 : 0), 0);
        Vec3 v = p.getDeltaMovement();
        if (want.lengthSqr() > 1e-6) {
            v = v.add(want.normalize().scale(push));
        }
        v = v.add(0, -Falls.pull(p), 0);
        Stop here = Places.stop(p.level().dimension(), p.getZ());
        int[] pad = Stations.near(p.getX(), here == null ? Body.EARTH : here.body());
        Vec3 home = new Vec3(pad[0], 65, pad[1]);
        double far = p.position().distanceTo(home);
        if (far > LINE && far < LINE * 6) { // the line is tight
            v = v.scale(0.97).add(home.subtract(p.position()).scale(Math.min(0.03, (far - LINE) * 0.002) / far));
        }
        p.setDeltaMovement(v);
        p.move(MoverType.SELF, v);
        Vec3 after = p.getDeltaMovement(); // off a wall it goes back a little
        p.setDeltaMovement(new Vec3(bounce(v.x, after.x), bounce(v.y, after.y), bounce(v.z, after.z)).scale(keep));
        p.resetFallDistance();
        return true;
    }

    private static double bounce(double before, double after) {
        return Math.abs(before) > 0.03 && Math.abs(after) < 1e-7 ? -0.25 * before : after;
    }
}
