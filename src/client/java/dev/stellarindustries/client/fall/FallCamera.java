package dev.stellarindustries.client.fall;

import dev.stellarindustries.client.flight.ShipCamera;
import dev.stellarindustries.core.flight.Body;
import dev.stellarindustries.core.flight.Plunge;
import dev.stellarindustries.core.math.Curve;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.core.math.Vec;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.function.DoubleUnaryOperator;

/**
 * Watches somebody fall, in one shot without a cut. It is always told from where to look as an angle around them, an angle above the
 * horizon, a distance, and how far over their head to aim; under the parachute it goes behind them, so that they can steer.
 */
public final class FallCamera {
    /** From one setting to the next: {tick, around, above, distance, aim}. Around is 0 ahead of the fall and grows to the right of it. */
    private static final double[][] SPACE = {{0, 150, -16, 4.2, .2}, {70, 138, -30, 5.5, .6}, {140, 110, 4, 7, 0}, {205, 84, 46, 6.6, 0}, {265, 62, 14, 7.2, 0}, {325, 74, 5, 5.6, 0}, {395, 104, 9, 4.9, 0}, {450, 142, 26, 7, 0}, {520, 166, 42, 8.4, 0}},
            DROP = {{0, 166, 42, 8.4, 0}, {90, 186, 54, 8.4, 0}, {170, 222, 50, 9, 0}, {330, 262, 58, 9.5, 0}}, SHED = {{0, 120, 24, 7.4, .4}, {40, 104, 8, 8, 1}},
            OPEN = {{0, 104, 6, 8, 1.2}, {26, 96, -8, 12.5, 4}, {62, 84, -5, 17.5, 4.8}, {130, 62, 7, 18, 4.4}}, BRAKE = {{0, 262, 30, 8, 0}, {50, 250, 8, 6.5, .3}};
    private static final DoubleUnaryOperator[] IN_SPACE = curves(SPACE), IN_DROP = curves(DROP), WHEN_SHED = curves(SHED), WHEN_OPEN = curves(OPEN), WHEN_BRAKING = curves(BRAKE);
    private static final double FOV = 62;
    private static final double[] now = new double[5];
    private static @Nullable Falling last;
    private static long time;

    private FallCamera() {
    }

    private static DoubleUnaryOperator[] curves(double[][] keys) {
        DoubleUnaryOperator[] all = new DoubleUnaryOperator[4];
        for (int i = 0; i < 4; i++) {
            double[][] k = new double[keys.length][];
            for (int j = 0; j < keys.length; j++) {
                k[j] = new double[]{keys[j][0], i == 2 ? Math.log(keys[j][3]) : keys[j][i + 1]};
            }
            all[i] = Curve.resting(k);
        }
        return all;
    }

    /** Null when the game's own camera has its way. */
    public static ShipCamera.@Nullable Shot shot(float partial) {
        Falling f = Falling.own();
        Minecraft game = Minecraft.getInstance();
        LocalPlayer p = game.player;
        if (f == null || p == null || game.options.getCameraType() != CameraType.THIRD_PERSON_BACK) {
            last = null;
            return null;
        }
        long clock = System.nanoTime();
        double step = Math.min(0.1, (clock - time) / 1e9), t = f.ticks(partial);
        time = clock;
        Plunge.Stage stage = f.fall().stage();
        if (stage == Plunge.Stage.SPACE && f.fall().body() == Body.MOON) {
            t *= (double) Plunge.arrives(Body.EARTH) / Plunge.arrives(Body.MOON);
        }
        DoubleUnaryOperator[] by = switch (stage) {
            case SPACE -> IN_SPACE;
            case DROP -> f.shed(partial) >= 0 && f.fall().ending() == Plunge.Ending.CHUTE ? WHEN_SHED : IN_DROP;
            case OPEN -> WHEN_OPEN;
            case BRAKE -> WHEN_BRAKING;
        };
        if (by == WHEN_SHED) {
            t = f.shed(partial);
        }
        double[] want = {by[0].applyAsDouble(t), by[1].applyAsDouble(t), by[2].applyAsDouble(t), by[3].applyAsDouble(t)};
        double behind = stage == Plunge.Stage.OPEN ? Ease.smoother(Ease.ramp(120, 210, t)) : stage == Plunge.Stage.BRAKE ? Ease.smoother(Ease.ramp(45, 110, t)) : 0;
        if (behind > 0) { // opposite to where they look, which is where they steer
            double around = p.getViewYRot(partial) - 90 - 0, turn = around - want[0];
            turn -= 360 * Math.round(turn / 360);
            want[0] += turn * behind;
            want[1] = Ease.lerp(want[1], Math.clamp(p.getViewXRot(partial) + (stage == Plunge.Stage.OPEN ? 4 : 10), -50, 80), behind);
            want[2] = Ease.lerp(want[2], Math.log(stage == Plunge.Stage.OPEN ? 16 : 7), behind);
            want[3] = Ease.lerp(want[3], stage == Plunge.Stage.OPEN ? 3.6 : 0.6, behind);
        }
        double k = last != f ? 1 : 1 - Math.exp(-step * (behind >= 1 ? 9 : 3.4));
        last = f;
        for (int i = 0; i < 4; i++) {
            double by1 = want[i] - now[i];
            if (i == 0) {
                by1 -= 360 * Math.round(by1 / 360);
            }
            now[i] += by1 * k;
        }
        double a = Math.toRadians(now[0]), e = Math.toRadians(now[1]), far = Math.exp(now[2]);
        Vec from = new Vec(Math.cos(a) * Math.cos(e), Math.sin(e), Math.sin(a) * Math.cos(e));
        Vec3 middle = p.getPosition(partial).add(0, Falling.MIDDLE, 0), aim = middle.add(0, now[3], 0), at = aim.add(from.x() * far, from.y() * far, from.z() * far);
        double near = f.height(partial);
        if (near < 120) {
            Vec3 clear = ShipCamera.clear(game, p, middle, at, near, step);
            at = clear;
            from = new Vec(at.x - aim.x, at.y - aim.y, at.z - aim.z).normalize();
        }
        // the air shakes what flies through it, and so does a parachute that opens
        double jolt = stage == Plunge.Stage.OPEN ? Math.exp(-Math.pow((t - 46) / 9, 2)) : 0;
        double s = (0.006 * (stage == Plunge.Stage.DROP ? 1 : 0) + 0.02 * f.fire(partial) + 0.03 * jolt) * game.options.screenEffectScale().get(), q = f.time(partial);
        Vec look = from.scale(-1).add(new Vec(Math.sin(q * 43) + Math.sin(q * 71.3), Math.sin(q * 51) + Math.sin(q * 67), Math.sin(q * 47) + Math.sin(q * 63)).scale(s * 0.5)).normalize();
        return ShipCamera.shoot(at, look, new Vec(0, 1, 0), FOV);
    }
}
