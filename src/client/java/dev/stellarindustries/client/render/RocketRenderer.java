package dev.stellarindustries.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.client.flight.ShipCamera;
import dev.stellarindustries.client.flight.ShipMotion;
import dev.stellarindustries.core.flight.Film;
import dev.stellarindustries.core.flight.FlightPath;
import dev.stellarindustries.core.flight.FlightPhase;
import dev.stellarindustries.core.flight.Light;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.core.math.Vec;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.world.Places;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

/**
 * Draws rockets. The one the player sits in is drawn straight from {@link ClientFlight}, because its entity is gone for a moment
 * whenever the ship passes from one world to the next. All of them follow the same script.
 */
public final class RocketRenderer extends EntityRenderer<RocketEntity, RocketRenderer.State> {
    public static final class State extends EntityRenderState {
        double time, built;
        boolean own;
        float partial;
        ShipMotion motion;
        int groundLight;
        Film.Frame frame;
        Light by;
        /** From where the game thinks the ship is to its middle, and to the ground below it. */
        Vec3 middle, ground;
    }

    public RocketRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 1.2f;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected boolean affectedByCulling(RocketEntity rocket) {
        return false; // its flame reaches far below its box
    }

    @Override
    public void extractRenderState(RocketEntity rocket, State state, float partial) {
        super.extractRenderState(rocket, state, partial);
        ClientFlight flight = ClientFlight.get();
        state.own = flight != null && flight.ship() == rocket.getId() && rocket.hasPassenger(Minecraft.getInstance().player);
        if (state.own) {
            return;
        }
        FlightPhase phase = rocket.phase();
        FlightPath path = rocket.path();
        double t = path.second(phase, phase == FlightPhase.BOARDING ? 0 : Math.min(rocket.clock().ticks() + partial, path.times().of(phase)));
        Film.Frame f = new Film.Frame(path.script(), t);
        ClientLevel level = Minecraft.getInstance().level;
        Vec3 at = new Vec3(state.x, state.y, state.z);
        state.frame = f;
        state.time = state.ageInTicks;
        state.by = new Light(f, f.now.site - Math.toRadians(ClientFlight.sunIn(level)), f.now.height + 5, state.time / 20);
        state.middle = ClientFlight.drawn(f, rocket.base()).subtract(at);
        state.ground = rocket.base().subtract(at);
        state.groundLight = light(level, rocket.base());
        state.built = rocket.built();
        state.partial = partial;
        state.motion = ShipMotion.of(rocket);
    }

    /** Light at the pad. */
    static int light(Level level, Vec3 base) {
        if (level.dimension().equals(Places.SPACE)) {
            return LightCoordsUtil.pack(9, 15);
        }
        BlockPos p = BlockPos.containing(base.x + 1.6, base.y + 2, base.z);
        return LightCoordsUtil.pack(level.getBrightness(LightLayer.BLOCK, p), level.getBrightness(LightLayer.SKY, p));
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector out, CameraRenderState camera) {
        if (!state.own && state.frame != null) {
            stack.pushPose();
            stack.translate(state.middle);
            ShipModel.submit(stack, out, state.frame, state.by, state.time, state.groundLight, state.motion, state.partial, state.built, 1);
            stack.popPose();
            if (state.built >= 1) {
                Effects.submit(out, state.frame, state.by, new Vec3(state.x, state.y, state.z).add(state.middle).subtract(camera.pos), 0);
            }
            if (!state.frame.now.atStation) {
                stack.pushPose();
                stack.translate(state.ground);
                ShipModel.submitGantry(stack, out, state.frame, state.by, state.groundLight, state.motion, state.partial);
                stack.popPose();
            }
        }
        super.submit(state, stack, out, camera);
    }

    /** The own ship, in every frame of a flight, whatever the worlds are doing. */
    public static void submitOwn(LevelSubmitContext context) {
        Minecraft game = Minecraft.getInstance();
        ClientFlight flight = ClientFlight.get();
        ShipCamera.Shot shot = ShipCamera.shot();
        if (flight == null || flight.path() == null || game.level == null || shot == null) {
            return;
        }
        float partial = game.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        CameraRenderState camera = context.levelState().cameraRenderState;
        SubmitNodeCollector out = context.submitNodeCollector();
        ClientFlight.Now now = flight.now(partial);
        Film.Frame f = now.frame();
        Vec3 at = now.middle().subtract(camera.pos);
        int light = light(game.level, flight.placed() ? flight.base() : now.middle());
        PoseStack stack = context.poseStack();
        stack.pushPose();
        stack.translate(at.x, at.y, at.z);
        if (shot.inside() > 0) {
            ShipModel.submitCabin(stack, out, f, now.light(), light, flight.motion(), partial);
        }
        if (shot.inside() < 1) {
            ShipModel.submit(stack, out, f, now.light(), flight.age() + partial, light, flight.motion(), partial, 1, 1 - shot.inside());
        }
        stack.popPose();
        Effects.submit(out, f, now.light(), at, shot.inside());
        if (flight.placed() && !f.now.atStation && flight.height(partial) < 400) {
            Vec ground = now.ground();
            stack.pushPose();
            stack.translate(at.x + ground.x(), at.y + ground.y(), at.z + ground.z());
            ShipModel.submitGantry(stack, out, f, now.light(), light, flight.motion(), partial);
            stack.popPose();
        }
        Clouds.submit(out, now, camera.pos);
    }

}
