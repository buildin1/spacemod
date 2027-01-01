package dev.stellarindustries.client.life;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.air.BottleItem;
import dev.stellarindustries.client.fall.FallBody;
import dev.stellarindustries.client.render.RigDraw;
import dev.stellarindustries.client.render.RigFile;
import dev.stellarindustries.core.anim.RigPose;
import dev.stellarindustries.core.anim.Spring;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.life.Gear;
import dev.stellarindustries.life.Life;
import dev.stellarindustries.world.Places;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/** Draws suits on players. The visor closes where there is nothing to breathe and folds up where there is. */
public final class Suits {
    private static final String[] PARTS = {"body", "head", "right_arm", "left_arm", "right_leg", "left_leg"}, SIZES = {"small", "medium", "large"};

    /** What the layer has to know. */
    public record Look(Identifier model, int left, int right, float visor, boolean pack) {
    }

    private static final Identifier BARE = StellarIndustries.id("suit/bare"), EMERGENCY = StellarIndustries.id("suit/emergency");

    /** One model for everything that is worn together: the suit's name without its "_suit", and that of the shell without its "_shell". */
    private static Identifier model(Gear gear) {
        if (!gear.suited()) {
            return gear.emergency() ? EMERGENCY : BARE;
        }
        String shell = gear.shell().isEmpty() ? "none" : name(gear.shell()).getPath().replace("_shell", "");
        return name(gear.suit()).withPath(p -> "suit/" + p.replace("_suit", "") + "_" + (shell.equals("emergency_suit") ? "none" : shell));
    }

    private static Identifier name(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem());
    }

    private static @Nullable Look look(Gear gear, float visor) {
        return gear.closed() || gear.falls() ? new Look(model(gear), size(gear.left()), size(gear.right()), visor, gear.falls()) : null;
    }

    public static final RenderStateDataKey<Look> LOOK = RenderStateDataKey.create(() -> "stellar_industries suit");
    private static final Map<Player, Spring> VISORS = new WeakHashMap<>();

    private Suits() {
    }

    private static boolean closed(Player p) {
        return p == Minecraft.getInstance().player ? Life.of(p).outside() : Places.airless(p.level().dimension()) && !(p.getVehicle() instanceof RocketEntity);
    }

    public static void tick(Minecraft game) {
        if (game.level != null && !game.isPaused()) {
            for (Player p : game.level.players()) {
                if (Gear.of(p).closed()) {
                    VISORS.computeIfAbsent(p, q -> new Spring(1.6, 0.55)).tick(closed(p) ? 0 : 1);
                }
            }
        }
    }

    /** 0 closed, 1 folded up. */
    public static double visor(Player p, float partial) {
        Spring s = VISORS.get(p);
        return s == null ? 0 : Math.clamp(s.at(partial), -0.05, 1.1);
    }

    public static void extract(Player p, AvatarRenderState state, float partial) {
        Gear gear = Gear.of(p);
        state.setData(LOOK, look(gear, (float) visor(p, partial)));
    }

    private static int size(ItemStack bottle) {
        return bottle.getItem() instanceof BottleItem b ? b.size() > 1200 ? 2 : b.size() > 600 ? 1 : 0 : -1;
    }

    private static RigPose pose(Look look) {
        RigPose pose = new RigPose(RigFile.get(look.model));
        if (!look.pack) {
            pose.size("reentry", 0, 0, 0);
        }
        pose.turn("visor", 88 * look.visor, 0, 0).shift("visor", 0, 1.6f * look.visor, 0.9f * look.visor);
        for (int i = 0; i < 3; i++) {
            if (look.left != i) {
                pose.size(SIZES[i] + "_left", 0, 0, 0);
            }
            if (look.right != i) {
                pose.size(SIZES[i] + "_right", 0, 0, 0);
            }
        }
        return pose;
    }

    /** The game's models hang upside down: x and y point the other way there. */
    private static void follow(RigPose pose, String bone, ModelPart part, float px, float py) {
        pose.turn(bone, (float) -Math.toDegrees(part.xRot), (float) -Math.toDegrees(part.yRot), (float) Math.toDegrees(part.zRot));
        pose.shift(bone, -(part.x - px), -(part.y - py), part.z);
    }

    /** The sleeve over the hand in front of one's eyes. */
    public static void hand(PoseStack stack, SubmitNodeCollector out, int light, ModelPart arm, boolean right) {
        Player me = Minecraft.getInstance().player;
        if (me == null || !Gear.of(me).closed()) {
            return;
        }
        RigPose pose = pose(new Look(model(Gear.of(me)), -1, -1, 0, false));
        String own = right ? "right_arm" : "left_arm";
        for (String part : PARTS) {
            if (!part.equals(own)) {
                pose.size(part, 0, 0, 0);
            }
        }
        follow(pose, own, arm, right ? -5 : 5, 2);
        submit(stack, out, pose, light, -1);
    }

    private static void submit(PoseStack stack, SubmitNodeCollector out, RigPose pose, int light, int tint) {
        stack.pushPose();
        stack.translate(0, 1.5, 0);
        stack.scale(-1, -1, 1);
        RigDraw.submit(stack, out, pose, light, OverlayTexture.NO_OVERLAY, tint);
        stack.popPose();
    }

    public static final class Layer extends RenderLayer<AvatarRenderState, PlayerModel> {
        public Layer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer) {
            super(renderer);
        }

        @Override
        public void submit(PoseStack stack, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
            @Nullable Look look = state.getData(LOOK);
            if (look == null || state.isInvisible) {
                return;
            }
            PlayerModel m = getParentModel();
            RigPose pose = pose(look);
            follow(pose, "body", m.body, 0, 0);
            follow(pose, "head", m.head, 0, 0);
            follow(pose, "right_arm", m.rightArm, -5, 2);
            follow(pose, "left_arm", m.leftArm, 5, 2);
            follow(pose, "right_leg", m.rightLeg, -1.9f, 12);
            follow(pose, "left_leg", m.leftLeg, 1.9f, 12);
            Suits.submit(stack, out, pose, light, FallBody.tint(state, -1));
        }
    }
}
