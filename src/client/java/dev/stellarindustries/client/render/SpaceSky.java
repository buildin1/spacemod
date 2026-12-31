package dev.stellarindustries.client.render;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.UniformType;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.client.ui.RouteMap;
import dev.stellarindustries.core.flight.Body;
import dev.stellarindustries.core.flight.FlightPath;
import dev.stellarindustries.core.flight.Stop;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.core.math.Vec;
import dev.stellarindustries.world.Places;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/**
 * Stars, Sun, Earth and Moon, drawn in one pass over the game's own sky. Everything goes through the game's own render interface,
 * so the same code and the same shader run on Vulkan and on OpenGL.
 */
public final class SpaceSky {
    private static final BindGroupLayout LAYOUT = BindGroupLayout.builder().withUniform("SpaceSky", UniformType.UNIFORM_BUFFER).build();
    private static final RenderPipeline FULL = pipeline("space_sky", false);
    private static final RenderPipeline LITE = pipeline("space_sky_lite", true);
    private static final int VECTORS = 11;
    private static final float SUN_SIZE = 0.05f;
    /** Blocks above the ground between which clouds or dust close over the ground, and open again below the ship. */
    private static final double CLOSED = 440, OPEN = 760;

    /** Which side of a body lies under the pad: on Earth a coast, on the Moon the edge of a dark sea. */
    private static final Quaternionf EARTH_FACE = new Quaternionf(0.2f, -0.19f, -0.76f, -0.59f).normalize(), MOON_FACE = new Quaternionf(0.78f, 0, 0.1f, 0.62f).normalize();

    private static @Nullable MappableRingBuffer buffer;
    private static boolean lite;
    private static boolean rehearsing;
    private static int rehearsals;
    private static final Vector4f[] values = new Vector4f[VECTORS];
    private static float opacity;
    private static double seenHeight;
    private static int frames;

    static {
        for (int i = 0; i < VECTORS; i++) {
            values[i] = new Vector4f();
        }
    }

    private SpaceSky() {
    }

    private static RenderPipeline pipeline(String name, boolean lite) {
        RenderPipeline.Builder b = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
                .withLocation(StellarIndustries.id("pipeline/" + name))
                .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                .withBindGroupLayout(LAYOUT)
                .withVertexShader(StellarIndustries.id("core/space_sky"))
                .withFragmentShader(StellarIndustries.id("core/space_sky"))
                .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT));
        return (lite ? b.withShaderDefine("LITE") : b).build();
    }

    // ---- height above the ground --------------------------------------------------------------------------------

    /** Blocks between the camera and the ground, or a very large number in space; -1 where this mod has no say. */
    static double height(ClientLevel level, Vec3 camera) {
        ClientFlight flight = ClientFlight.flying();
        if (flight != null) {
            return flight.height(partial()) + (flight.placed() ? camera.y - flight.position(partial()).y : 0);
        }
        if (level.dimension().equals(Places.SPACE)) {
            return 1e6;
        }
        return level.dimension().equals(Places.MOON) ? Math.max(0, camera.y - Places.groundLevel(Places.MOON)) : -1;
    }

    private static float partial() {
        return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
    }

    /** Above this height the ground is hidden, so nothing of it has to be drawn. Returns how far the camera has to see, or the given distance. */
    public static float farPlane(float usual) {
        Minecraft game = Minecraft.getInstance();
        ClientFlight flight = ClientFlight.flying();
        if (flight == null || game.level == null) {
            return usual;
        }
        double h = flight.height(partial());
        return h > CLOSED + 20 ? Math.min(usual, (float) CLOSED - 40) : usual;
    }

    /** Clouds over Earth, dust over the Moon: up to where it closes, the ground sinks into the colour of the horizon. */
    public static void fog(FogData fog, ClientLevel level, Vec3 camera) {
        double h = height(level, camera);
        if (h < 0) {
            return;
        }
        if (h > 1e5) {
            fog.environmentalStart = 1e5f;
            fog.environmentalEnd = 2e5f;
            fog.color.set(0, 0, 0, 1);
            return;
        }
        boolean moon = level.dimension().equals(Places.MOON);
        float usual = Math.min(fog.renderDistanceEnd, 512);
        double t = Ease.smooth(Ease.ramp(moon ? 60 : 20, CLOSED - 40, h));
        fog.environmentalStart = (float) Ease.lerp(Math.min(fog.environmentalStart, moon ? 600 : usual), 60, t);
        fog.environmentalEnd = (float) Ease.lerp(Math.min(fog.environmentalEnd, moon ? 1200 : Math.max(usual, 500)), CLOSED - 45, t);
        fog.skyEnd = Math.min(fog.skyEnd, Math.max(usual, 200));
        fog.cloudEnd = (float) Ease.lerp(fog.cloudEnd, 40, Ease.ramp(170, 330, h));
    }

    // ---- the sky itself --------------------------------------------------------------------------------------------

    /** Runs before the render pass begins, because buffers cannot be written inside one. */
    public static void prepare(SkyRenderState state) {
        Minecraft game = Minecraft.getInstance();
        opacity = 0;
        rehearsing = false;
        frames++;
        if (game.level == null || state.skyColor == null || RouteMap.covers()) {
            return;
        }
        Vec3 camera = game.gameRenderer.mainCamera().position();
        double h = height(game.level, camera);
        seenHeight = h;
        if (h < 0) {
            return;
        }
        ClientFlight flight = ClientFlight.flying();
        boolean earthBelow = game.level.dimension().equals(Level.OVERWORLD);
        opacity = earthBelow && h < 1e5 ? (float) Ease.smooth(Ease.ramp(150, 320, h)) : 1;
        // Drawn unseen a few times while one still sits on the pad, so that the graphics driver has it ready before the climb.
        rehearsing = opacity <= 0 && ClientFlight.get() != null && rehearsals < 4;
        if (opacity <= 0 && !rehearsing) {
            return;
        }
        rehearsals++;
        float[] haze = {0, 0, 0};
        if (h < 1e5) {
            Vector4f c = game.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.fogData.color;
            haze[0] = c.x;
            haze[1] = c.y;
            haze[2] = c.z;
        }
        lite = game.options.graphicsPreset().get() == GraphicsPreset.FAST;
        fill(state, flight, game.level, h, haze);
        values[10].set(opacity, (float) ((game.level.getGameTime() % 240000 + partial()) / 20.0), pixel(game), SUN_SIZE);
        if (buffer == null) {
            buffer = new MappableRingBuffer(() -> "Stellar Industries sky", 130, size());
        }
        buffer.rotate();
        try (GpuBufferSlice.MappedView view = buffer.currentBuffer().map(false, true)) {
            Std140Builder out = Std140Builder.intoBuffer(view.data());
            for (Vector4f v : values) {
                out.putVec4(v);
            }
        }
    }

    private static int size() {
        Std140SizeCalculator size = new Std140SizeCalculator();
        for (int i = 0; i < VECTORS; i++) {
            size.putVec4();
        }
        return size.get();
    }

    private static float pixel(Minecraft game) {
        return (float) (2 * Math.tan(Math.toRadians(game.gameRenderer.mainCamera().getFov()) / 2) / Math.max(1, game.getWindow().getHeight()));
    }

    private static void fill(SkyRenderState state, @Nullable ClientFlight flight, ClientLevel level, double h, float[] haze) {
        Body near, far;
        Vec nearDir, farDir;
        double nearKm, farKm, stars, sun;
        if (flight != null) {
            FlightPath path = flight.path();
            FlightPath.Sky sky = flight.sky(partial());
            // what counts is which one looks larger
            boolean originFirst = path.origin().seen(sky.toOrigin())[0] >= path.other().seen(sky.toDestination())[0];
            near = originFirst ? path.origin() : path.other();
            far = originFirst ? path.other() : path.origin();
            nearDir = originFirst ? sky.originDir() : sky.destinationDir();
            farDir = originFirst ? sky.destinationDir() : sky.originDir();
            nearKm = originFirst ? sky.toOrigin() : sky.toDestination();
            farKm = originFirst ? sky.toDestination() : sky.toOrigin();
            stars = Math.PI * sky.flip() + home(path.origin());
            sun = flight.sun(partial());
        } else {
            boolean ground = level.dimension().equals(Places.MOON), moon = ground || Places.stop(level.dimension(), Minecraft.getInstance().gameRenderer.mainCamera().position().z) == Stop.MOON_STATION;
            near = moon ? Body.MOON : Body.EARTH;
            far = moon ? Body.EARTH : Body.MOON;
            nearDir = Vec.DOWN;
            farDir = near.otherInSky();
            nearKm = ground ? h / 1000 : near.orbit();
            farKm = Body.EARTH_MOON - near.radius() - far.radius();
            stars = home(near);
            sun = ClientFlight.sunIn(level);
        }
        body(0, near, nearDir, nearKm, stars - home(near));
        body(3, far, farDir, farKm, stars - home(far));
        double ground = h > CLOSED + 20 ? 0 : Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 / 1000.0;
        values[4].w = (float) ground;
        double a = Math.toRadians(sun);
        values[6].set((float) -Math.sin(a), (float) Math.cos(a), 0, 1);
        Quaternionf q = turned(stars);
        values[7].set(q.x, q.y, q.z, q.w);
        double density = near == Body.EARTH ? Math.exp(-nearKm / 9) : 0;
        values[8].set(state.skyColor.x(), state.skyColor.y(), state.skyColor.z(), (float) (level.dimension().equals(Level.OVERWORLD) ? density : 0));
        double cover = h > 1e5 ? 0 : 1 - Ease.smooth(Ease.ramp(CLOSED + 20, OPEN, h));
        values[9].set(haze[0], haze[1], haze[2], (float) cover);
    }

    /** The sky over the Moon is the sky over Earth turned upside down, as it is at the end of a flight. */
    private static double home(Body body) {
        return body == Body.MOON ? Math.PI : 0;
    }

    private static void body(int at, Body body, Vec dir, double km, double turned) {
        double[] seen = body.seen(km);
        values[at].set((float) dir.x(), (float) dir.y(), (float) dir.z(), (float) seen[0]);
        values[at + 1].set((float) seen[1], (float) body.atmosphere(), body == Body.MOON ? 1 : 0, (float) km);
        Quaternionf q = turned(turned);
        (body == Body.MOON ? MOON_FACE : EARTH_FACE).mul(q, q);
        values[at + 2].set(q.x, q.y, q.z, q.w);
    }

    /** The rotation from the world back to something that has been turned around the axis of the flip. */
    private static Quaternionf turned(double angle) {
        Vec axis = FlightPath.flipAxis();
        return new Quaternionf().rotationAxis((float) -angle, (float) axis.x(), (float) axis.y(), (float) axis.z());
    }

    /** True when the game's own sky cannot be seen any more, so that it need not be drawn. */
    public static boolean covers() {
        return opacity >= 1;
    }

    public static void draw(RenderPass pass) {
        if (opacity <= 0 && !rehearsing || buffer == null) {
            return;
        }
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy());
        pass.pushDebugGroup(() -> "Space");
        pass.setPipeline(RenderSystem.getCompiledPipeline(lite ? LITE : FULL, pass.activeSubpass()));
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", transforms);
        pass.setUniform("SpaceSky", buffer.currentBuffer());
        pass.draw(3, 1, 0, 0);
        pass.popDebugGroup();
    }

    /** For tests. */
    public static String facts() {
        return "opacity " + opacity + ", height " + seenHeight + ", frames " + frames + ", light variant " + lite;
    }

    /** 0..1, how much of the game's own sky is covered. */
    public static float opacity() {
        return opacity;
    }
}
