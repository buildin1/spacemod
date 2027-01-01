package dev.stellarindustries.client.anim;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.stellarindustries.client.fall.Falling;
import dev.stellarindustries.core.anim.Clip;
import dev.stellarindustries.core.anim.Mixer;
import dev.stellarindustries.core.anim.Rig;
import dev.stellarindustries.core.anim.RigPose;
import dev.stellarindustries.registry.SIBlocks;
import dev.stellarindustries.world.Places;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Movements for the bodies of players, on top of what the game does by itself: long steps where things weigh little, floating where
 * they weigh nothing, and what becomes of somebody who dies. The names of the bones are those of a rig with no surface.
 * "root" turns and shifts the whole body around its feet: y is up and the face looks along -z.
 */
public final class Body {
    public static final RenderStateDataKey<RigPose> POSE = RenderStateDataKey.create(() -> "stellar_industries body");
    private static final String[] PARTS = {"root", "body", "head", "right_arm", "left_arm", "right_leg", "left_leg"};
    private static final Rig RIG = rig();
    private static final Map<Player, Body> ALL = new WeakHashMap<>();
    private static final float RAD = (float) (Math.PI / 180);

    private final Mixer mixer = new Mixer(RIG);
    private int inAir;
    private boolean dead;

    private static Rig rig() {
        List<Rig.Bone> bones = new ArrayList<>();
        for (String part : PARTS) {
            bones.add(new Rig.Bone(part, -1, new float[3], new float[3], new float[0][]));
        }
        return new Rig("none", bones);
    }

    /** One clip that fits the way somebody died. */
    public static String deathOf(Player player) {
        DamageSource source = player.getLastDamageSource();
        String type = source == null ? "" : source.getMsgId();
        return switch (type) {
            case "fall", "flyIntoWall", "stalagmite", "fallingBlock", "anvil" -> "death/fall";
            case "freeze", "stellar_industries.cold" -> "death/freeze";
            case "drown", "inWall", "outOfWorld", "stellar_industries.suffocation" -> "death/suffocate";
            case "stellar_industries.reentry" -> "death/ash";
            case "stellar_industries.orbital_fall", "stellar_industries.moon_fall" -> "death/crater";
            case "explosion", "explosion.player", "fireworks", "stellar_industries.crash" -> "death/blast";
            default -> "death/plain";
        };
    }

    public static void tickAll(Minecraft game) {
        if (game.level != null && !game.isPaused()) {
            FirstStep.tick(game);
            for (Player p : game.level.players()) {
                ALL.computeIfAbsent(p, q -> new Body()).tick(p);
            }
        }
    }

    public static Mixer mixerOf(Player p) {
        return ALL.computeIfAbsent(p, q -> new Body()).mixer;
    }

    private void tick(Player p) {
        if (p.isDeadOrDying()) {
            if (!dead) {
                dead = true;
                Clip clip = ClipFile.get(deathOf(p));
                boolean own = p == Minecraft.getInstance().player && DeathScene.wanted();
                mixer.play(clip, 2).speed(own ? Seen.speed(deathOf(p)) : 1);
                if (own) {
                    DeathScene.start(p, mixer.now());
                }
            }
        } else {
            dead = false;
            boolean moon = p.level().dimension().equals(Places.MOON), space = p.level().dimension().equals(Places.SPACE);
            boolean free = !p.isPassenger() && !p.getAbilities().flying && !p.isSwimming() && !p.isFallFlying() && !p.isSleeping();
            Falling falls = Falling.of(p);
            if (FirstStep.moves(p)) {
                inAir = 0; // its own clip runs already
            } else if (falls != null && falls.clip() != null) {
                inAir = 0;
                mixer.play(falls.clip(), 9);
            } else if (space && free) {
                mixer.play(ClipFile.get("player/float"), 14);
            } else if (moon && free && !p.onGround()) {
                if (++inAir > 3) {
                    mixer.play(ClipFile.get("player/low_gravity_air"), 9);
                }
            } else if (moon && free && inAir > 9) {
                mixer.play(ClipFile.get("player/low_gravity_land"), 2);
                dust(p);
                inAir = 0;
            } else {
                inAir = 0;
                if (mixer.now() != null && (mixer.now().clip().loop() || mixer.now().done())) {
                    mixer.play(Clip.NONE, 7);
                }
            }
        }
        mixer.tick(cue -> Cues.play(cue, p));
    }

    private static void dust(Player p) {
        BlockState ground = p.level().getBlockState(p.getOnPos());
        if (ground.is(SIBlocks.MOON_DUST) || ground.is(SIBlocks.MOON_SOIL)) {
            for (int i = 0; i < 14; i++) {
                double a = i * Math.PI / 7 + p.getRandom().nextDouble() * 0.4, v = 0.6 + p.getRandom().nextDouble();
                p.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), p.getX() + Math.cos(a) * 0.3, p.getY() + 0.1, p.getZ() + Math.sin(a) * 0.3, Math.cos(a) * v, 0.4 * v, Math.sin(a) * v);
            }
        }
    }

    // ---- drawing -----------------------------------------------------------------------------------------------

    public static void extract(Player p, AvatarRenderState state, float partial) {
        Body body = ALL.get(p);
        boolean moves = body != null && body.mixer.now() != null;
        state.setData(POSE, moves ? new RigPose(RIG).copy(body.mixer.pose(partial)) : null);
        if (p.level().dimension().equals(Places.MOON)) { // the legs keep pace with long, slow steps
            state.walkAnimationPos *= 0.55f;
            state.walkAnimationSpeed *= 0.8f;
        }
        if (body != null && body.dead) {
            state.deathTime = 0; // no falling over like a plank
            state.hasRedOverlay = p.deathTime < 6;
        }
    }

    public static void turnWhole(AvatarRenderState state, PoseStack stack) {
        RigPose pose = state.getData(POSE);
        if (pose != null) {
            stack.translate(pose.get(0, 3) / 16, pose.get(0, 4) / 16, pose.get(0, 5) / 16);
            stack.rotateDegrees(Axis.ZP, pose.get(0, 2));
            stack.rotateDegrees(Axis.YP, pose.get(0, 1));
            stack.rotateDegrees(Axis.XP, pose.get(0, 0));
        }
    }

    public static void pose(RigPose pose, HumanoidModel<?> model) {
        ModelPart[] parts = {model.body, model.head, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg};
        for (int i = 0; i < parts.length; i++) {
            ModelPart p = parts[i];
            p.xRot += pose.get(i + 1, 0) * RAD;
            p.yRot += pose.get(i + 1, 1) * RAD;
            p.zRot += pose.get(i + 1, 2) * RAD;
            p.x += pose.get(i + 1, 3);
            p.y -= pose.get(i + 1, 4);
            p.z += pose.get(i + 1, 5);
        }
    }
}
