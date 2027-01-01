package dev.stellarindustries.client.creature;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.boss.Boss;
import dev.stellarindustries.boss.CrabKing;
import dev.stellarindustries.core.anim.Leg;
import dev.stellarindustries.core.anim.RigPose;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.registry.SIBlocks;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * How the crab king moves. Its body follows from the move it makes; its six feet stand where they were put down in the world, and one
 * that is left too far behind is lifted and set down again, three at a time.
 */
final class CrabKingLooks implements CreatureRenderer.Kind<CrabKing> {
    /** As in tools/art/crab_king.py, in pixels. */
    private static final float HIP = 66, HIP_X = 32, OFFSET = 4, THIGH = 44, LOWER = 92;
    private static final float[] LEG_Z = {-22, 2, 26};
    private static final double REST_X = 6.3, STEP = 1.5;
    // what it keeps from tick to tick
    private static final int LIFT = 0, OPEN = 1, WHITE = 2, SPIN = 3, SPEED = 4, SAG = 5;

    private static final class Feet {
        final Vec3[] at = new Vec3[6], from = new Vec3[6], to = new Vec3[6];
        final int[] step = new int[6];
        Boss.Move seen;
        double shake;
    }

    @Override
    public Looks looks(CrabKing e) {
        if (e.looks instanceof Looks l) {
            return l;
        }
        Looks l = new Looks(StellarIndustries.id("creature/lunar_mech_crab_king"));
        l.own = new Feet();
        e.looks = l;
        return l;
    }

    @Override
    public double reach() {
        return 9;
    }

    /** 0 before, 1 after, softly between. */
    private static float part(double t, double from, double to) {
        return (float) Ease.smooth(Ease.clamp01((t - from) / (to - from)));
    }

    private static Vec3 rest(CrabKing e, int leg) {
        int k = leg < 3 ? 1 : -1;
        double x = REST_X * k, z = LEG_Z[leg % 3] * 1.9 / 16, a = Math.toRadians(180 - e.yBodyRot);
        return new Vec3(e.getX() + x * Math.cos(a) + z * Math.sin(a), e.getY(), e.getZ() - x * Math.sin(a) + z * Math.cos(a));
    }

    private static double ground(Level level, Vec3 p) {
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int y = Mth.floor(p.y) + 3; y > p.y - 4; y--) {
            q.set(Mth.floor(p.x), y, Mth.floor(p.z));
            var shape = level.getBlockState(q).getCollisionShape(level, q);
            if (!shape.isEmpty()) {
                return y + shape.max(net.minecraft.core.Direction.Axis.Y);
            }
        }
        return p.y - 2.2; // nothing there: it feels for the ground
    }

    /** Whether its feet have nothing to stand on, or nothing to stand for. */
    private static boolean loose(CrabKing e, int t) {
        Boss.Move m = e.move();
        return m == CrabKing.STUN || m == CrabKing.SLAM && t >= CrabKing.UP && t < CrabKing.DOWN || m == CrabKing.CLIMB && t < CrabKing.CLIMB_DOWN || e.deathTime > 0;
    }

    @Override
    public void tick(CrabKing e, Looks l) {
        Feet f = (Feet) l.own;
        Boss.Move m = e.move();
        int t = e.since();
        double[] k = l.keep;
        double lift = m == CrabKing.SLEEP ? -46 : m == CrabKing.WAKE ? -46 * (1 - part(t, 8, 30)) : m == CrabKing.MEND ? -8 : m == CrabKing.SLAM ? t < CrabKing.UP ? -14 * part(t, 0, 10) : t < CrabKing.DOWN ? 0 : -30 * (1 - part(t, CrabKing.DOWN + 3, CrabKing.DOWN + 20))
                : m == CrabKing.CALL ? 10 * part(t, 0, 14) * (1 - part(t, 46, 58)) : m == CrabKing.CLIMB && t > CrabKing.CLIMB_DOWN ? -20 * (1 - part(t, CrabKing.CLIMB_DOWN + 1, CrabKing.CLIMB.length())) : 0;
        k[LIFT] += (lift - k[LIFT]) * (m == CrabKing.SLAM && t >= CrabKing.DOWN ? 0.8 : 0.35);
        k[OPEN] += ((e.open() ? 1 : m == CrabKing.CALL && t > 12 && t < 48 ? 0.25 : 0) - k[OPEN]) * (e.open() ? 0.5 : 0.2);
        k[WHITE] += ((m == CrabKing.LAMPS ? 1 : 0) - k[WHITE]) * 0.2;
        double spin = m == CrabKing.SWEEP ? t < CrabKing.SWEEP_TO + 4 ? 46 : 8 : m == CrabKing.WAKE && t > 30 ? 30 : m == CrabKing.STUN || e.deathTime > 0 || m == CrabKing.SLEEP ? 0 : 4;
        k[SPEED] += (spin - k[SPEED]) * 0.15;
        k[SPIN] += k[SPEED];
        k[SAG] += ((e.phase() > 0 ? 1 : 0) - k[SAG]) * 0.1;
        if (f.seen != m) {
            f.seen = m;
        }
        if (m == CrabKing.SLAM && t == CrabKing.DOWN || m == CrabKing.CLIMB && t == CrabKing.CLIMB_DOWN) {
            l.bob.push(-16);
        }
        l.bob.tick(0);
        l.sway.tick((e.getX() - e.xo) * 20);
        // feet
        boolean loose = loose(e, t);
        int moving = -1;
        for (int i = 0; i < 6; i++) {
            if (f.step[i] > 0) {
                moving = i % 2;
            }
        }
        for (int i = 0; i < 6; i++) {
            Vec3 rest = rest(e, i);
            if (f.at[i] == null || loose || f.at[i].distanceToSqr(rest) > 90) {
                f.at[i] = f.from[i] = f.to[i] = new Vec3(rest.x, ground(e.level(), rest), rest.z);
                f.step[i] = 0;
                continue;
            }
            if (f.step[i] > 0) {
                f.step[i]--;
                double s = 1 - f.step[i] / 6.0;
                f.at[i] = f.from[i].lerp(f.to[i], Ease.smooth(s)).add(0, 1.3 * Math.sin(Math.PI * s), 0);
                if (f.step[i] == 0 && m != CrabKing.SLEEP) {
                    f.at[i] = f.to[i];
                    e.level().playLocalSound(f.at[i].x, f.at[i].y, f.at[i].z, SoundEvents.IRON_GOLEM_STEP, SoundSource.HOSTILE, 1.1f, 0.55f + e.getRandom().nextFloat() * 0.15f, false);
                    dust(e, f.at[i], 5, 0.08);
                }
            } else if ((moving < 0 || moving == i % 2) && Math.hypot(rest.x - f.at[i].x, rest.z - f.at[i].z) > (moving < 0 ? STEP : STEP * 0.45)) {
                Vec3 ahead = rest.add(rest.subtract(f.at[i]).multiply(0.45, 0, 0.45));
                f.from[i] = f.at[i];
                f.to[i] = new Vec3(ahead.x, ground(e.level(), ahead), ahead.z);
                f.step[i] = 6;
                moving = i % 2;
            }
        }
        effects(e, m, t);
    }

    private static void dust(CrabKing e, Vec3 at, int n, double fast) {
        BlockParticleOption kind = new BlockParticleOption(ParticleTypes.BLOCK, SIBlocks.MOON_DUST.defaultBlockState());
        for (int i = 0; i < n; i++) {
            double a = e.getRandom().nextDouble() * Math.PI * 2;
            e.level().addParticle(kind, at.x + Math.cos(a) * 0.3, at.y + 0.1, at.z + Math.sin(a) * 0.3, Math.cos(a) * fast, fast, Math.sin(a) * fast);
        }
    }

    /** Dust and sparks that belong to a move, so that nobody has to send them. */
    private static void effects(CrabKing e, Boss.Move m, int t) {
        Level level = e.level();
        var r = e.getRandom();
        if (m == CrabKing.SLAM && t >= CrabKing.DOWN || m == CrabKing.CLIMB && t >= CrabKing.CLIMB_DOWN) { // a ring that runs out and comes down slowly
            double far = (t - (m == CrabKing.SLAM ? CrabKing.DOWN : CrabKing.CLIMB_DOWN)) * CrabKing.RING_SPEED + 2;
            if (far < CrabKing.RING_FAR && m == CrabKing.SLAM) {
                int n = (int) (far * 5);
                BlockParticleOption kind = new BlockParticleOption(ParticleTypes.BLOCK, SIBlocks.MOON_DUST.defaultBlockState());
                for (int i = 0; i < n; i++) {
                    double a = Math.PI * 2 * (i + r.nextDouble()) / n;
                    level.addAlwaysVisibleParticle(i % 6 == 0 ? ParticleTypes.CLOUD : kind, true, e.getX() + Math.cos(a) * far, e.home().getY() + 0.15, e.getZ() + Math.sin(a) * far, Math.cos(a) * (i % 6 == 0 ? 0.12 : 2), i % 6 == 0 ? 0.1 : 2.4, Math.sin(a) * (i % 6 == 0 ? 0.12 : 2));
                }
            }
        }
        if (m == CrabKing.SWEEP && t > 4 && t < CrabKing.SWEEP_TO + 4) {
            for (int k = -1; k <= 1; k += 2) {
                Vec3 p = e.position().add(Vec3.directionFromRotation(0, e.yBodyRot + 24 * k + (t >= CrabKing.SWEEP_FROM ? (float) CrabKing.sweepAngle(Ease.clamp01((t - CrabKing.SWEEP_FROM) / (double) (CrabKing.SWEEP_TO - CrabKing.SWEEP_FROM))) * 0.6f : 0)).scale(6.4));
                level.addParticle(ParticleTypes.ELECTRIC_SPARK, p.x, p.y + (t < CrabKing.SWEEP_FROM ? 3.6 : 0.6), p.z, r.nextGaussian() * 0.2, 0.15, r.nextGaussian() * 0.2);
            }
        }
        if (e.open() || m == CrabKing.BREAK || e.phase() > 0 && r.nextInt(3) == 0 || e.deathTime > 0) {
            level.addParticle(r.nextBoolean() ? ParticleTypes.SMOKE : ParticleTypes.ELECTRIC_SPARK, e.getRandomX(0.5), e.getY() + 2 + r.nextDouble() * 3, e.getRandomZ(0.5), 0, 0.08, 0);
        }
        if (m != CrabKing.SLEEP && m != CrabKing.STUN && e.deathTime == 0 && r.nextInt(4) == 0) { // its chimney
            Vec3 p = e.position().add(new Vec3(-23 / 16.0, 0, 21 / 16.0).yRot((float) Math.toRadians(180 - e.yBodyRot)));
            level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, p.x, p.y + 8, p.z, 0, 0.03, 0);
        }
    }

    @Override
    public void pose(CrabKing e, Looks l, RigPose p, CreatureRenderer.Seen s) {
        Feet f = (Feet) l.own;
        Boss.Move m = e.move();
        float partial = s.partial(), t = e.since() + partial, age = s.age();
        float lift = (float) (l.kept(LIFT, partial) + l.bob.at(partial)), open = (float) l.kept(OPEN, partial), white = (float) l.kept(WHITE, partial), sag = (float) l.kept(SAG, partial), spin = (float) l.kept(SPIN, partial);
        boolean asleep = m == CrabKing.SLEEP;
        float on = asleep ? 0 : m == CrabKing.WAKE ? part(t, 14, 26) : 1;
        // the body
        float tilt = 0, roll = 0, turn = 0;
        lift += 1.6f * on * (float) Math.sin(age * 0.11) + (m == CrabKing.WAKE && t > 30 && t < 56 ? (float) Math.sin(age * 2.6) * 1.2f : 0);
        roll += -11 * sag;
        lift -= 9 * sag;
        if (m == CrabKing.SLAM) {
            float up = part(t, 0, CrabKing.UP - 4) * (1 - part(t, CrabKing.UP, CrabKing.UP + 6)), air = part(t, CrabKing.UP, CrabKing.UP + 5) * (1 - part(t, CrabKing.DOWN - 7, CrabKing.DOWN));
            tilt += 17 * up + 8 * air - 9 * part(t, CrabKing.DOWN - 8, CrabKing.DOWN) * (1 - part(t, CrabKing.DOWN, CrabKing.DOWN + 8));
        } else if (m == CrabKing.CLIMB) {
            float over = part(t, CrabKing.CLIMB_UP - 6, CrabKing.CLIMB_UP + 12); // from its back onto its feet
            roll += 180 * (1 - over);
            lift += 26 * (1 - over);
        } else if (m == CrabKing.STUN) {
            float over = (float) Ease.bounce(Ease.clamp01(t / 26));
            roll += 180 * over + 5 * (float) Math.sin(age * 0.5) * over;
            lift += 26 * over;
        } else if (m == CrabKing.SWEEP) {
            turn += t < CrabKing.SWEEP_FROM ? -26 * part(t, 6, CrabKing.SWEEP_FROM) : -26 + 52 * part(t, CrabKing.SWEEP_FROM, CrabKing.SWEEP_TO) - 26 * part(t, CrabKing.SWEEP_TO + 4, CrabKing.SWEEP.length());
            tilt -= 6 * part(t, 8, CrabKing.SWEEP_FROM) * (1 - part(t, CrabKing.SWEEP_TO, CrabKing.SWEEP.length()));
        } else if (m == CrabKing.BREAK) {
            roll += 4 * (float) Math.sin(age * 1.9) * (1 - part(t, 26, 60));
        }
        float dead = s.dying();
        if (dead > 0) {
            float down = (float) Ease.bounce(Ease.clamp01((dead - 6) / 40));
            lift -= 34 * down;
            roll += 14 * part(dead, 0, 30);
            tilt -= 6 * down;
        }
        p.shift("body", 0, lift, 0).turn("body", tilt, turn, roll);
        // lamps
        for (int i = 0; i < 3; i++) {
            String n = i == 0 ? "left" : i == 1 ? "middle" : "right";
            float shine = dead > 0 ? dead < 22 + 22 * i && Math.sin(dead * 1.7 + i) > -0.3 ? 1 : 0 : on * (e.open() && Math.sin(age * 0.8 + i * 2) > 0.4 ? 0 : 1);
            p.size("glow_eye_" + n, shine, shine, 1 + 0.6f * white * shine);
            p.turn("stalk_" + n, 3 * (float) Math.sin(age * 0.09 + i) + (asleep ? -34 : 0) - 14 * white, 0, (i - 1) * -(3 + 2 * (float) Math.sin(age * 0.07 + i * 2)));
            p.turn("eye_" + n, asleep ? -20 : Math.clamp(-s.nod(), -20, 20) - 22 * white, (i - 1) * 9 * (1 - white), 0);
        }
        // the hatch and what is behind it
        for (int i = 0; i < 4; i++) {
            float o = 118 * open, sx = i % 2 == 0 ? -1 : 1;
            p.turn("hatch_" + (i + 1), 0, 0, o * sx);
            float lamp = m == CrabKing.CALL ? part(t, 5 + 6 * i, 9 + 6 * i) * (1 - part(t, 46, 56)) : 0;
            p.size("glow_lamp_" + (i + 1), lamp, 1 + lamp, lamp);
        }
        float beat = 1 + 0.06f * (float) Math.sin(age * (e.open() ? 0.9 : 0.25));
        p.size("glow_core", dead > 60 ? 0 : beat, beat, beat);
        p.turn("skirt_front", -6 * Math.abs((float) l.sway.at(partial)) * 0.2f - 5 * open, 0, 0).turn("skirt_left", 0, 0, 14 * open + 26 * sag).turn("skirt_right", 0, 0, -14 * open);
        // arms
        float reach = 0, wide = 0, low = 0;
        if (m == CrabKing.SWEEP) {
            low = part(t, 14, CrabKing.SWEEP_FROM) * (1 - part(t, CrabKing.SWEEP_TO + 2, CrabKing.SWEEP.length()));
            wide = 1;
            reach = t < CrabKing.SWEEP_FROM ? part(t, 4, CrabKing.SWEEP_FROM) * 44 : 44 - 88 * part(t, CrabKing.SWEEP_FROM, CrabKing.SWEEP_TO);
            reach *= 1 - part(t, CrabKing.SWEEP_TO + 4, CrabKing.SWEEP.length());
        }
        for (int k = -1; k <= 1; k += 2) {
            String n = k > 0 ? "right" : "left";
            float idle = 5 * (float) Math.sin(age * 0.1 + k);
            p.turn("arm_" + n, asleep ? -24 : idle - 24 * low + (m == CrabKing.SLAM ? 30 * part(t, 0, CrabKing.UP) * (1 - part(t, CrabKing.DOWN - 8, CrabKing.DOWN)) : 0) + (dead > 0 ? -34 * part(dead, 4, 26) : 0), wide * -reach - k * 7, 0);
            p.turn("fore_" + n, asleep ? -14 : -idle - 12 * low, k * 5 * (1 - wide), 0);
            p.turn("drill_" + n, 0, 0, spin * k);
            p.turn("jaw_" + n, 0, asleep ? 0 : k * (14 + 9 * (float) Math.sin(age * 0.3)) * (dead > 0 ? 0.3f : on), 0);
        }
        // legs
        boolean loose = loose(e, e.since());
        Matrix4f body = new Matrix4f().translate(0, HIP + lift, 0).rotateZYX((float) Math.toRadians(roll), (float) Math.toRadians(turn), (float) Math.toRadians(tilt)).translate(0, -HIP, 0).invert();
        double yaw = Math.toRadians(s.state().turn), cx = Mth.lerp(partial, e.xo, e.getX()), cy = Mth.lerp(partial, e.yo, e.getY()), cz = Mth.lerp(partial, e.zo, e.getZ());
        for (int i = 0; i < 6; i++) {
            int k = i < 3 ? 1 : -1;
            String n = (k > 0 ? "right_" : "left_") + (i % 3 + 1);
            float[] turns;
            if (loose) { // in the air, on its back or dead
                float wave = (float) Math.sin(age * 0.45 + i * 1.9), curl = m == CrabKing.STUN || m == CrabKing.CLIMB ? 1 : 0, limp = dead > 0 ? part(dead, 6 * i, 6 * i + 14) : 0;
                turns = new float[]{(i % 3 - 1) * -24 * k, (38 + wave * (6 + 9 * curl) - 26 * limp) * k, (-84 - 26 * curl + wave * 12 * (1 - limp) + 30 * limp) * k};
            } else {
                Vec3 w = f.at[i] == null ? rest(e, i) : f.at[i];
                double dx = (w.x - cx) * 16, dy = (w.y - cy) * 16, dz = (w.z - cz) * 16;
                Vector3f q = body.transformPosition(new Vector3f((float) (dx * Math.cos(yaw) - dz * Math.sin(yaw)), (float) dy, (float) (dx * Math.sin(yaw) + dz * Math.cos(yaw))));
                float front = m == CrabKing.SLAM && i % 3 == 0 ? part(t, 0, CrabKing.UP - 6) : 0;
                turns = Leg.reach(k, q.x - HIP_X * k, q.y - HIP + 34 * front, q.z - LEG_Z[i % 3] - 20 * front, OFFSET, THIGH, LOWER);
                if (sag > 0.02f && k < 0) { // three of them do not hold any more
                    turns[1] += -10 * sag * (float) Math.abs(Math.sin(age * 0.2 + i));
                }
            }
            p.turn("hip_" + n, 0, turns[0], 0).turn("thigh_" + n, 0, 0, turns[1]).turn("shin_" + n, 0, 0, turns[2]);
        }
        s.state().draw = m == CrabKing.LAMPS && t >= CrabKing.LIGHT_FROM - 8 && dead == 0 ? beam(e, lift, white, t, s) : null;
    }

    /** The light of its lamps: a cone from each to the spot on the ground, and a bright disc there. */
    private static CreatureRenderer.Extra beam(CrabKing e, float lift, float white, float t, CreatureRenderer.Seen s) {
        double yaw = Math.toRadians(s.state().turn);
        Vec3 spot = e.spot().subtract(e.getPosition(s.partial()));
        float on = part(t, CrabKing.LIGHT_FROM - 8, CrabKing.LIGHT_FROM + 4) * (1 - part(t, CrabKing.LAMPS.length() - 12, CrabKing.LAMPS.length())), wide = 4.2f - 2.6f * part(t, CrabKing.LIGHT_FROM - 4, CrabKing.LIGHT_FROM + 24);
        Vector3f[] lamps = new Vector3f[3];
        for (int i = 0; i < 3; i++) {
            double x = (i - 1) * 13 / 16.0, y = ((i == 1 ? 115 : 107) + lift) / 16.0, z = -27 / 16.0;
            lamps[i] = new Vector3f((float) (x * Math.cos(yaw) + z * Math.sin(yaw)), (float) y, (float) (-x * Math.sin(yaw) + z * Math.cos(yaw)));
        }
        return (stack, out) -> light(stack, out, lamps, spot, wide, on);
    }

    private static void light(PoseStack stack, SubmitNodeCollector out, Vector3f[] lamps, Vec3 spot, float wide, float on) {
        out.submitCustomGeometry(stack, RenderTypes.lightning(), (at, b) -> {
            int n = 14;
            float x = (float) spot.x, y = (float) spot.y + 0.06f, z = (float) spot.z;
            for (int i = 0; i < n; i++) {
                double a0 = Math.PI * 2 * i / n, a1 = Math.PI * 2 * (i + 1) / n;
                float x0 = x + wide * (float) Math.cos(a0), z0 = z + wide * (float) Math.sin(a0), x1 = x + wide * (float) Math.cos(a1), z1 = z + wide * (float) Math.sin(a1);
                for (Vector3f l : lamps) {
                    float r = 0.18f;
                    for (int side = 0; side < 2; side++) { // seen from both sides
                        point(b, at, l.x + r * (float) Math.cos(side == 0 ? a0 : a1), l.y + r * (float) Math.sin(side == 0 ? a0 : a1), l.z, 0.17f * on);
                        point(b, at, side == 0 ? x0 : x1, y, side == 0 ? z0 : z1, 0.03f * on);
                        point(b, at, side == 0 ? x1 : x0, y, side == 0 ? z1 : z0, 0.03f * on);
                        point(b, at, l.x + r * (float) Math.cos(side == 0 ? a1 : a0), l.y + r * (float) Math.sin(side == 0 ? a1 : a0), l.z, 0.17f * on);
                    }
                }
                point(b, at, x, y, z, 0.55f * on);
                point(b, at, x1, y, z1, 0.22f * on);
                point(b, at, x0, y, z0, 0.22f * on);
                point(b, at, x, y, z, 0.55f * on);
            }
        });
    }

    private static void point(VertexConsumer b, PoseStack.Pose at, float x, float y, float z, float a) {
        b.addVertex(at, x, y, z).setColor(1f, 0.97f, 0.88f, a);
    }
}
