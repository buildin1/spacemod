package dev.stellarindustries.client.machine;

import dev.stellarindustries.client.anim.ClipFile;
import dev.stellarindustries.client.anim.Cues;
import dev.stellarindustries.core.anim.Clip;
import dev.stellarindustries.core.anim.Playhead;
import dev.stellarindustries.core.anim.RigPose;
import dev.stellarindustries.core.anim.Spring;
import dev.stellarindustries.core.flight.Assembly;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.machine.MachineEntity;
import dev.stellarindustries.machine.MachineLogic.State;
import dev.stellarindustries.machine.MachineType;
import dev.stellarindustries.machine.Machines;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * How the parts of one machine move. A clip called like the machine goes round while it works, and one with "_work" at the end follows
 * the piece of work it has in hand. It starts up, runs down and jams by itself.
 */
public final class MachineMotion {
    private final Playhead loop;
    private final Clip work;
    /** 0 standing, 1 at full speed; and how warm it is, for everything that shines. */
    private double speed, speedBefore, warm, warmBefore;
    private final Spring jolt = new Spring(5, 0.18), level = new Spring(1.4, 0.55), needle = new Spring(1.8, 0.4), jib = new Spring(0.55, 0.75), up = new Spring(0.5, 0.95);
    private double progress, progressBefore;
    private State last = State.IDLE;
    private int age;
    /** How far the ship on the pad is built, now and a tick ago. */
    private double ship, shipBefore;
    @Nullable RocketEntity rocket;

    private MachineMotion(MachineType type) {
        loop = new Playhead(ClipFile.ifThere("machine/" + type.id));
        work = ClipFile.ifThere("machine/" + type.id + "_work");
    }

    public static MachineMotion of(MachineEntity m) {
        if (m.motion instanceof MachineMotion known) {
            return known;
        }
        MachineMotion fresh = new MachineMotion(m.type);
        m.motion = fresh;
        return fresh;
    }

    /** Once a tick for every machine in sight. */
    public static void tick(MachineEntity m) {
        of(m).step(m);
    }

    private void step(MachineEntity m) {
        Level world = m.getLevel();
        if (world == null || Minecraft.getInstance().player == null) {
            return;
        }
        State state = m.state();
        boolean runs = state == State.RUNNING;
        speedBefore = speed;
        warmBefore = warm;
        speed += ((runs ? 1 : 0) - speed) * (runs ? 0.12 : 0.07);
        warm += ((runs ? 1 : 0) - warm) * (runs ? 0.09 : 0.035);
        if (!runs && speed < 0.02) {
            speed = 0;
        }
        BlockPos p = m.getBlockPos();
        boolean near = Minecraft.getInstance().player.distanceToSqr(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5) < 20 * 20;
        loop.speed(speed);
        loop.advance(1, cue -> {
            if (near && speed > 0.4) {
                boolean high = cue.kind().equals("puff_high");
                Cues.play(high ? new Clip.Cue(cue.at(), "puff", cue.what()) : cue, world, p.getX() + 0.5, p.getY() + (high ? 1.2 : 0.4), p.getZ() + 0.5, SoundSource.BLOCKS, 0.28f, p);
            }
        });
        if (state != last) { // it goes into every joint when a machine is stopped by something
            if (age > 2 && (state == State.FULL || state == State.TROUBLE || state == State.NO_POWER && last == State.RUNNING)) {
                jolt.push(state == State.NO_POWER ? 60 : 170);
            }
            last = state;
        }
        jolt.tick(state == State.TROUBLE && age % 50 < 3 ? 1.5 : 0);
        progressBefore = progress;
        double now = m.total > 0 ? Math.min(1, m.progress / (double) m.total) : 0;
        progress = m.total > 0 ? now : 0;
        if (progress < progressBefore) {
            progressBefore = progress;
        }
        if (runs && m.total > 0 && m.progress < m.total) { // between two messages from the server it counts by itself
            m.progress++;
        }
        double full = !m.tanks.isEmpty() ? m.tanks.getFirst().level() / (double) m.tanks.getFirst().size() : m.type.capacity > 0 ? m.a / 16.0 : 0;
        switch (m.type.id) {
            case "fuel_pump" -> {
                if (age % 10 == 0) {
                    rocket = Machines.nearestRocket(world, p);
                }
                needle.tick(m.b > 0 ? m.a / (double) m.b : 0);
            }
            case "oxygen_compressor" -> needle.tick(m.b > 0 ? m.a / (double) m.b : 0);
            case "assembly_gantry" -> crane(m, world, p);
            default -> {
            }
        }
        if (age == 0) {
            level.put(full);
        }
        level.tick(full);
        age++;
    }

    /** The jib swings over the ship that is being built. */
    private void crane(MachineEntity m, Level world, BlockPos p) {
        if (age % 5 == 0) {
            rocket = null;
            for (RocketEntity r : world.getEntitiesOfClass(RocketEntity.class, new AABB(p).inflate(3, 2, 3))) {
                rocket = r.built() < 1 ? r : rocket;
            }
        }
        up.tick(rocket != null ? 1 : 0);
        shipBefore = ship;
        ship = rocket != null ? rocket.built() : 0;
        if (rocket == null || ship < shipBefore) {
            shipBefore = ship;
        }
        double set = Assembly.SET_DOWN / Assembly.PIECES, stage = ship * Assembly.PIECES % 1;
        if (rocket != null && (int) ((ship - set) * Assembly.PIECES + 1) != (int) ((shipBefore - set) * Assembly.PIECES + 1) && stage < 0.7) { // a piece touches down
            for (String cue : new String[]{"sound minecraft:block.anvil.land 1.2", "puff crit 14", "puff spark 3"}) {
                String[] w = cue.split(" ", 2);
                Cues.play(new Clip.Cue(0, w[0], w[1]), world, rocket.getX(), rocket.getY() + (int) (ship * Assembly.PIECES) * 1.6, rocket.getZ(), SoundSource.BLOCKS, 0.5f, p);
            }
        }
        if (rocket != null) {
            double angle = Math.toDegrees(Math.atan2(rocket.getX() - p.getX() - 0.5, -(rocket.getZ() - p.getZ() - 0.5))) - turn(m);
            jib.tick(-(Math.toDegrees(Math.IEEEremainder(Math.toRadians(angle), 2 * Math.PI))) * Ease.smooth(Ease.ramp(0.5, 0.95, up.at(1))));
        } else {
            jib.tick(0);
        }
    }

    /** Degrees to the right that the front looks away from north. */
    static float turn(MachineEntity m) {
        return switch (m.getBlockState().getValue(HorizontalDirectionalBlock.FACING)) {
            case EAST -> 90;
            case SOUTH -> 180;
            case WEST -> 270;
            default -> 0;
        };
    }

    double level(float partial) {
        return Math.clamp(level.at(partial), 0, 1);
    }

    double speed(float partial) {
        return Ease.lerp(speedBefore, speed, partial);
    }

    float jolt(float partial) {
        return (float) jolt.at(partial);
    }

    void pose(MachineEntity m, RigPose pose, float partial) {
        loop.clip().apply(pose, loop.time(partial), 1);
        double t = Ease.lerp(progressBefore, progress, partial);
        work.apply(pose, t * work.length(), 1);
        float heat = (float) Ease.lerp(warmBefore, warm, partial);
        boolean blink = age % 20 < 12;
        String lamp = switch (m.state()) {
            case RUNNING -> "glow_lamp_run";
            case NO_POWER, FULL -> blink ? "glow_lamp_halt" : "";
            case TROUBLE -> blink ? "glow_lamp_wait" : "";
            case IDLE -> "";
        };
        for (int i = 0; i < pose.rig().bones().size(); i++) {
            String name = pose.rig().bones().get(i).name();
            if (name.startsWith("glow_lamp_")) {
                float s = name.equals(lamp) ? 1 : 0;
                pose.size(name, s, s, s);
            } else if (name.startsWith("glow_bar_")) {
                float s = (float) Math.clamp(level(partial) * 4 - (name.charAt(9) - '1'), 0, 1);
                pose.size(name, s > 0 ? 1 : 0, s, s > 0 ? 1 : 0);
            } else if (name.startsWith("glow_")) { // dies down and flares up with the machine
                float s = heat < 0.04 ? 0 : heat;
                boolean flame = name.contains("fire") || name.contains("flare");
                pose.size(name, pose.get(i, 6) * (flame && s > 0 ? 1 : s), pose.get(i, 7) * s, pose.get(i, 8) * (flame && s > 0 ? 1 : s));
            }
        }
        switch (m.type.id) {
            case "fuel_pump", "oxygen_compressor" -> pose.turn("needle", 0, 0, (float) (125 - 250 * Math.clamp(needle.at(partial), -0.03, 1.05)));
            case "assembly_gantry" -> {
                float high = (float) Math.clamp(up.at(partial), 0, 1.05);
                for (int k = 1; k <= 11; k++) {
                    pose.shift("mast_" + k, 0, -(16 * (k - 1)) * (1 - high), 0);
                    pose.size("mast_" + k, high > 0.02 || k == 1 ? 1 : 0, 1, high > 0.02 || k == 1 ? 1 : 0);
                }
                float s = (float) Ease.smooth(Ease.ramp(0.1, 0.5, high));
                pose.shift("jib", 0, -176 * (1 - high), 0).turn("jib", 0, (float) jib.at(partial), 0).size("jib", s, s, s);
                double drop = rocket == null ? 0 : Assembly.hook(shipBefore + (ship - shipBefore) * partial);
                pose.size("cable", 1, 1 + (float) drop / 16, 1);
                pose.shift("hook", 0, -(float) drop, 0);
            }
            default -> {
            }
        }
    }
}
