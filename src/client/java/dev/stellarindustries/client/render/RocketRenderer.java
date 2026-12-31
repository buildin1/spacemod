package dev.stellarindustries.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.client.flight.ShipMotion;
import dev.stellarindustries.core.flight.FlightPhase;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.world.Places;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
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
 * whenever the ship passes from one world to the next.
 */
public final class RocketRenderer extends EntityRenderer<RocketEntity, RocketRenderer.State> {
    public static final class State extends EntityRenderState {
        double legs, squat, thrust, air, time, height, built;
        boolean own;
        float partial;
        ShipMotion motion;
        int groundLight;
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
        FlightPhase phase = rocket.phase();
        double t = Math.min(1, (rocket.clock().ticks() + partial) / rocket.times().of(phase));
        double height = state.y - rocket.base().y;
        state.legs = phase == FlightPhase.ASCENT ? 1 - Ease.smoother(Ease.ramp(0.12, 0.32, t)) : phase == FlightPhase.LANDING ? Ease.smoother(Ease.ramp(0.45, 0.68, t)) : phase == FlightPhase.APPROACH ? 0 : 1;
        state.thrust = switch (phase) {
            case IGNITION -> 0.85 * Ease.smooth(Ease.ramp(0.45, 1, t));
            case ASCENT -> 1;
            case LANDING -> 0.25 + 0.55 * Ease.smooth(Ease.ramp(0.3, 0.6, t));
            default -> 0;
        };
        state.squat = 0;
        state.time = state.ageInTicks;
        state.air = air(rocket.level(), height);
        state.lightCoords = light(rocket.level(), rocket.base(), height);
        state.groundLight = light(rocket.level(), rocket.base(), 0);
        state.height = height;
        state.built = rocket.built();
        state.partial = partial;
        state.motion = ShipMotion.of(rocket);
    }

    static double air(Level level, double height) {
        return level.dimension().equals(Level.OVERWORLD) ? 1 - Ease.ramp(100, 800, height) : 0;
    }

    /** Light at the pad while the ship is near it, full daylight up in the sky. */
    static int light(Level level, Vec3 base, double height) {
        if (level.dimension().equals(Places.SPACE) || height > 1e5) {
            return LightCoordsUtil.pack(9, 15);
        }
        BlockPos p = BlockPos.containing(base.x + 1.6, base.y + 2, base.z);
        double up = Ease.smooth(Ease.ramp(20, 160, height));
        return LightCoordsUtil.pack((int) Math.round(Ease.lerp(level.getBrightness(LightLayer.BLOCK, p), 9, up)), (int) Math.round(Ease.lerp(level.getBrightness(LightLayer.SKY, p), 15, up)));
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector out, CameraRenderState camera) {
        if (!state.own) {
            ShipModel.submit(stack, out, state.legs, state.squat, state.thrust, state.air, state.time, state.lightCoords, state.motion, state.partial, state.built);
            stack.pushPose();
            stack.translate(0, -state.height, 0);
            ShipModel.submitGantry(stack, out, state.groundLight, state.motion, state.partial);
            stack.popPose();
        }
        super.submit(state, stack, out, camera);
    }

    /** The own ship, in every frame of a flight, whatever the worlds are doing. */
    public static void submitOwn(LevelSubmitContext context) {
        Minecraft game = Minecraft.getInstance();
        ClientFlight flight = ClientFlight.get();
        if (flight == null || flight.path() == null || game.level == null || !(flight.phase().flying() || game.player.getVehicle() instanceof RocketEntity)) {
            return;
        }
        float partial = game.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        CameraRenderState camera = context.levelState().cameraRenderState;
        Vec3 at = flight.position(partial).subtract(camera.pos);
        double height = flight.height(partial);
        int light = light(game.level, flight.base(), flight.placed() ? height : 1e6);
        PoseStack stack = context.poseStack();
        stack.pushPose();
        stack.translate(at.x, at.y, at.z);
        if (camera.isFirstPerson) {
            stack.translate(0, ShipModel.EYE, 0);
            ShipModel.submitCabin(stack, context.submitNodeCollector(), light, flight.motion(), partial);
        } else {
            ShipModel.submit(stack, context.submitNodeCollector(), flight.legs(partial), flight.squat(partial), flight.thrust(partial), height > 1e5 ? 0 : air(game.level, height), flight.age() + partial, light, flight.motion(), partial, 1);
        }
        stack.popPose();
        if (flight.placed() && height < 400) {
            Vec3 ground = flight.base().subtract(camera.pos);
            stack.pushPose();
            stack.translate(ground.x, ground.y, ground.z);
            ShipModel.submitGantry(stack, context.submitNodeCollector(), light(game.level, flight.base(), 0), flight.motion(), partial);
            stack.popPose();
        }
    }
}
