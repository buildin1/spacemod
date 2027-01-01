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
import dev.stellarindustries.client.fall.Falling;
import dev.stellarindustries.client.flight.ShipCamera;
import dev.stellarindustries.client.flight.Voyage;
import dev.stellarindustries.client.ui.RouteMap;
import dev.stellarindustries.core.flight.Body;
import dev.stellarindustries.core.flight.Film;
import dev.stellarindustries.core.flight.FlightScript;
import dev.stellarindustries.core.flight.Light;
import dev.stellarindustries.core.flight.Plunge;
import dev.stellarindustries.core.flight.Sky;
import dev.stellarindustries.core.flight.Stop;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.core.math.Vec;
import dev.stellarindustries.world.GroundChart;
import dev.stellarindustries.world.Places;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/**
 * Stars, Sun, Earth and Moon, drawn in one pass over the game's own sky. Everything goes through the game's own render interface,
 * so the same code and the same shader run on Vulkan and on OpenGL.
 */
public final class SpaceSky {
    private static final BindGroupLayout LAYOUT = BindGroupLayout.builder().withUniform("SpaceSky", UniformType.UNIFORM_BUFFER)
            .withUniform("EarthMap", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("MoonMap", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("GroundMap", UniformType.COMBINED_IMAGE_SAMPLER).build();
    private static final Identifier EARTH_MAP = StellarIndustries.id("textures/environment/earth_map.png"), MOON_MAP = StellarIndustries.id("textures/environment/moon_map.png");
    private static @Nullable TextureHandle earth, moon, ground;
    private static final RenderPipeline FULL = pipeline("space_sky", false);
    private static final RenderPipeline LITE = pipeline("space_sky_lite", true);
    /** Blocks above the ground over which the real ground is not drawn any more: on Earth in the clouds, on the Moon where it is small. */
    private static final double CLOUDS = Clouds.DECK, DUST = 700, VEILED = 220;
    /** The Moon's dust as the game shows it in the middle of the day, and the same for fields and woods until one has seen where the pad stands. */
    private static final double[] MOON_GROUND = {0.615, 0.612, 0.603};

    private static @Nullable MappableRingBuffer buffer;
    private static boolean lite;
    private static boolean rehearsing;
    private static int rehearsals;
    private static final Sky sky = new Sky();
    private static float opacity;
    private static double seenHeight;
    private static int frames;
    /** Where the last ship of this player stood on the Moon. The grid on the far ground begins there. */
    private static Vec3 moonSite = Vec3.ZERO;
    /** Where the landing place on Earth is. */
    private static Vec3 earthSite = Vec3.ZERO;
    private static final double[] land = {.44, .575, .255, 1};
    private static @Nullable Vec3 landOf;
    /** The colours of the game's own sky when it was last seen. */
    private static final double[] ownSky = {.47, .65, 1}, ownHaze = {.75, .85, 1};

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
        Voyage flight = Voyage.under();
        if (flight != null) {
            double h = flight.height(partial());
            return h > 1e5 ? h : h + Film.Frame.MIDDLE + camera.y - flight.now(partial()).middle().y;
        }
        if (level.dimension().equals(Places.SPACE)) {
            return 1e6;
        }
        return level.dimension().equals(Places.MOON) ? Math.max(0, camera.y - Places.groundLevel(Places.MOON)) : -1;
    }

    private static float partial() {
        return ShipCamera.partial(); // the part of the tick that the camera stands at
    }

    private static boolean onMoon(ClientLevel level) {
        return level.dimension().equals(Places.MOON);
    }

    /** Above a certain height the ground is hidden, so nothing of it has to be drawn. Returns how far the camera has to see, or the given distance. */
    public static float farPlane(float usual) {
        Minecraft game = Minecraft.getInstance();
        Voyage flight = Voyage.under();
        if (flight == null || game.level == null || flight instanceof ClientFlight && ShipCamera.shot() == null) {
            return usual;
        }
        if (flight instanceof Falling f && f.fall().stage() == Plunge.Stage.SPACE) {
            return Math.max(usual, 1200); // the station that gets smaller and smaller
        }
        if (ClientFlight.showsStation(flight.now(partial()).frame()) && flight.placed()) {
            return Math.max(usual, 1200); // it can be seen as soon as its blocks are where they belong
        }
        double h = height(game.level, ShipCamera.shot() != null ? ShipCamera.shot().at() : game.gameRenderer.mainCamera().position());
        return h > (onMoon(game.level) ? DUST : CLOUDS) ? Math.min(usual, 400) : usual;
    }

    /** Up to the clouds over Earth, and up to where the real ground of the Moon is exchanged for its picture, the ground sinks into haze. */
    public static void fog(FogData fog, ClientLevel level, Vec3 camera, int chunks) {
        double h = height(level, camera);
        if (h < 0) {
            return;
        }
        boolean moon = onMoon(level);
        if (moon) { // the game mixes some of its sky into the haze, which is black here, but the plain behind the last chunk is as bright as the one in front
            float whole = (float) Math.pow(0.25 + 0.75 * chunks / 32.0, -0.25);
            fog.color.set(Math.min(1, fog.color.x * whole), Math.min(1, fog.color.y * whole), Math.min(1, fog.color.z * whole), fog.color.w);
        }
        double gone = moon ? DUST : CLOUDS;
        if (h < gone && Voyage.under() instanceof Falling) { // whoever falls wants to see where to, however few chunks there are
            float deep = (float) (h * 1.2 + 50);
            if (fog.renderDistanceEnd < deep) {
                fog.renderDistanceStart = deep * 0.7f;
                fog.renderDistanceEnd = deep;
            }
            fog.environmentalStart = Math.max(fog.environmentalStart, deep * 0.5f);
            fog.environmentalEnd = Math.max(fog.environmentalEnd, deep * 2.5f);
            fog.cloudEnd = (float) Ease.lerp(fog.cloudEnd, 40, Ease.ramp(170, 330, h));
            return;
        }
        if (h > gone + 10) {
            fog.environmentalStart = 1e5f;
            fog.environmentalEnd = 2e5f;
            fog.skyEnd = fog.cloudEnd = 0;
            return;
        }
        double t = Ease.smooth(Ease.ramp(moon ? 420 : 300, gone - 30, h));
        float usual = Math.min(fog.renderDistanceEnd, 512);
        fog.environmentalStart = (float) Ease.lerp(Math.min(fog.environmentalStart, moon ? 1200 : usual), 60, t);
        fog.environmentalEnd = (float) Ease.lerp(Math.min(fog.environmentalEnd, moon ? 2400 : Math.max(usual, 620)), gone - 60, t);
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
        boolean earthBelow = game.level.dimension().equals(Level.OVERWORLD);
        if (earthBelow && h < 150 && Voyage.any() != null) { // so that it is ready when the real ground goes out of sight
            Charts.of(true).texture(game.level, true);
        }
        opacity = earthBelow && h < 1e5 ? (float) Ease.smooth(Voyage.under() instanceof Falling ? Ease.ramp(40, 130, h) : Ease.ramp(150, 320, h)) : 1;
        // Drawn unseen a few times while one still sits on the pad, so that the graphics driver has it ready before the climb.
        rehearsing = opacity <= 0 && Voyage.any() != null && rehearsals < 4;
        if (opacity <= 0 && !rehearsing) {
            return;
        }
        rehearsals++;
        TextureManager textures = game.getTextureManager(); // the first time this reads the pictures, which cannot be done while drawing
        earth = textures.getTexture(EARTH_MAP);
        moon = textures.getTexture(MOON_MAP);
        float[] haze = {0, 0, 0};
        if (h < 1e5) {
            Vector4f c = game.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.fogData.color;
            haze[0] = c.x;
            haze[1] = c.y;
            haze[2] = c.z;
        }
        lite = game.options.graphicsPreset().get() == GraphicsPreset.FAST;
        fill(state, game.level, camera, h, haze);
        sky.screen(opacity, (game.level.getGameTime() % 240000 + partial()) / 20.0, pixel(game));
        if (buffer == null) {
            buffer = new MappableRingBuffer(() -> "Stellar Industries sky", 130, size());
        }
        buffer.rotate();
        try (GpuBufferSlice.MappedView view = buffer.currentBuffer().map(false, true)) {
            Std140Builder out = Std140Builder.intoBuffer(view.data());
            for (int i = 0; i < Sky.VECTORS; i++) {
                out.putVec4(sky.values[i * 4], sky.values[i * 4 + 1], sky.values[i * 4 + 2], sky.values[i * 4 + 3]);
            }
        }
    }

    private static int size() {
        Std140SizeCalculator size = new Std140SizeCalculator();
        for (int i = 0; i < Sky.VECTORS; i++) {
            size.putVec4();
        }
        return size.get();
    }

    private static float pixel(Minecraft game) {
        return (float) (2 * Math.tan(Math.toRadians(game.gameRenderer.mainCamera().getFov()) / 2) / Math.max(1, game.getWindow().getHeight()));
    }

    private static void fill(SkyRenderState state, ClientLevel level, Vec3 camera, double h, float[] haze) {
        Voyage flight = Voyage.any();
        boolean flies = flight != null && (flight instanceof Falling || ShipCamera.shot() != null);
        Film.Frame f;
        Light light;
        Vec eye;
        double larger;
        if (flies) {
            ClientFlight.Now now = flight.now(partial());
            f = now.frame();
            light = now.light();
            eye = new Vec(camera.x - now.middle().x, camera.y - now.middle().y, camera.z - now.middle().z);
            larger = f.script.earthLarger(now.t());
            if (flight.placed() && onMoon(level)) {
                moonSite = flight.base();
            } else if (flight.placed() && level.dimension().equals(Level.OVERWORLD)) {
                earthSite = flight.base();
            }
            if (flight.placed() && (onMoon(level) || flight.height(partial()) < 500)) {
                sample(level, flight.base());
            }
        } else { // somebody stands on the ground, or floats beside a station
            boolean ground = onMoon(level), moon = ground || Places.stop(level.dimension(), camera.z) == Stop.MOON_STATION;
            FlightScript s = ground ? FlightScript.OUT : FlightScript.up(moon ? Body.MOON : Body.EARTH);
            FlightScript.Moment m = s.sample(s.length);
            if (ground) {
                m.height = h - Film.Frame.MIDDLE;
                m.along = m.over = camera.x - moonSite.x;
            } else {
                m.drift = ClientFlight.stationTurn(level, partial());
            }
            f = new Film.Frame(s, m);
            light = new Light(f, m.site - Math.toRadians(ClientFlight.sunIn(level)), m.height + 5, 0);
            eye = new Vec(0, 0, ground ? camera.z - moonSite.z : 0);
            larger = Body.EARTH_OVER_MOON;
        }
        sky.look(f, light, eye, larger);
        FlightScript.Moment m = f.now;
        Charts chart = Charts.of(m.nearEarth);
        Vec3 site = m.nearEarth ? earthSite : moonSite;
        ground = chart.texture(level, h < 500);
        sky.chart(ground != null && m.height < 1e5, chart.eastOf(site.x), chart.southOf(site.z));
        if (m.nearEarth) {
            sky.land(land[0], land[1], land[2], land[3]);
        } else {
            sky.land(MOON_GROUND[0], MOON_GROUND[1], MOON_GROUND[2], 0);
        }
        if (m.nearEarth && level.dimension().equals(Level.OVERWORLD) && h < 1e5) {
            ownSky[0] = state.skyColor.x();
            ownSky[1] = state.skyColor.y();
            ownSky[2] = state.skyColor.z();
            for (int i = 0; i < 3; i++) {
                ownHaze[i] = haze[i];
            }
        }
        if (flies && m.nearEarth && m.height < 1400) { // the game's own colours near the ground, and those of the flight higher up, also in the next world
            sky.air(ownSky, ownHaze, 1 - Ease.smooth(Ease.ramp(CLOUDS, 1400, m.height)));
        }
        if (h > 1e5 || !m.nearEarth && !onMoon(level) || m.nearEarth && !level.dimension().equals(Level.OVERWORLD)) {
            return;
        }
        double reach = Minecraft.getInstance().options.getEffectiveRenderDistance() * 16;
        if (m.nearEarth) {
            if (h < CLOUDS) {
                sky.cover(haze[0], haze[1], haze[2], flight instanceof Falling ? 0.25 : 1, 1e9);
            }
        } else {
            double plain = 1 - Ease.smooth(Ease.ramp(DUST - 60, DUST + 260, h));
            sky.cover(haze[0], haze[1], haze[2], flight instanceof Falling ? Math.min(plain, 1 - 0.9 * Ease.smooth(Ease.ramp(60, 190, h))) : plain,
                    // Near the ground nothing but the plain goes on behind the last chunk. What lies beyond comes up from the horizon as one climbs.
                    h < VEILED ? 1e9 : reach * Math.pow(2e4 / reach, 1 - Ease.ramp(VEILED, DUST - 60, h)));
        }
    }

    /** What the land around the pad looks like from above: the colours of the map, one block in every sixteen. */
    private static void sample(ClientLevel level, Vec3 base) {
        if (base.equals(landOf)) {
            return;
        }
        if (onMoon(level)) {
            return;
        }
        double r = 0, g = 0, b = 0, green = 0;
        int n = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = -96; x <= 96; x += 12) {
            for (int z = -96; z <= 96; z += 12) {
                int px = (int) base.x + x, pz = (int) base.z + z;
                if (!level.getChunkSource().hasChunk(px >> 4, pz >> 4)) {
                    return; // ask again when all of it is there
                }
                int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, px, pz) - 1;
                int c = level.getBlockState(p.set(px, y, pz)).getMapColor(level, p).col;
                double cr = (c >> 16 & 255) / 255.0, cg = (c >> 8 & 255) / 255.0, cb = (c & 255) / 255.0;
                if (cb > cr && cb > cg) {
                    continue; // water has its own colour in the picture
                }
                r += cr;
                g += cg;
                b += cb;
                green += cg > cr && cg > cb ? 1 : 0;
                n++;
            }
        }
        landOf = base;
        if (n > 20) {
            land[0] = r / n * 0.86;
            land[1] = g / n * 0.86;
            land[2] = b / n * 0.86;
            land[3] = green / n;
        }
    }

    /** True when the game's own sky cannot be seen any more, so that it need not be drawn. */
    public static boolean covers() {
        return opacity >= 1;
    }

    public static void draw(RenderPass pass) {
        if (opacity <= 0 && !rehearsing || buffer == null || earth == null) {
            return;
        }
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy());
        pass.pushDebugGroup(() -> "Space");
        pass.setPipeline(RenderSystem.getCompiledPipeline(lite ? LITE : FULL, pass.activeSubpass()));
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", transforms);
        pass.setUniform("SpaceSky", buffer.currentBuffer());
        pass.setUniform("EarthMap", earth.textureView(), earth.sampler());
        pass.setUniform("MoonMap", moon.textureView(), moon.sampler());
        TextureHandle land = ground != null ? ground : moon;
        pass.setUniform("GroundMap", land.textureView(), land.sampler());
        pass.draw(3, 1, 0, 0);
        pass.popDebugGroup();
    }

    /** The server has worked out what the land around a landing place looks like. */
    public static void land(GroundChart chart) {
        Charts.receive(chart);
    }

    /** One has left the game world. */
    public static void forget() {
        Charts.forget();
        landOf = null;
    }

    /** For tests. */
    public static String facts() {
        return "opacity " + opacity + ", height " + seenHeight + ", frames " + frames + ", light variant " + lite + ", " + Charts.facts();
    }

    /** 0..1, how much of the game's own sky is covered. */
    public static float opacity() {
        return opacity;
    }
}
