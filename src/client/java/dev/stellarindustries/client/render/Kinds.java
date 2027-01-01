package dev.stellarindustries.client.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.stellarindustries.StellarIndustries;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

/** The ways in which ships, flames and smoke are drawn. All of them go through the game's own pipelines, on Vulkan and on OpenGL. */
public final class Kinds {
    /** Small solid cubes: smoke, dust, clouds. */
    public static final RenderType CUBES = RenderType.create("stellar_industries_cubes", RenderSetup.nonOitBuilder(plain("cubes")
            .withColorTargetState(ColorTargetState.DEFAULT).withDepthStencilState(DepthStencilState.DEFAULT).build()).createRenderSetup());
    private static final RenderPipeline ADDED = plain("glow").withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false)).withCull(false).build();
    /** Light that is added to what is behind it. */
    public static final RenderType GLOW = RenderType.create("stellar_industries_glow", RenderSetup.builder(stage -> stage == null ? ADDED
            : RenderPipelines.additiveVisualEffect(new RenderPipelines.AdditiveVisualEffectParameters(PrimitiveTopology.QUADS, stage))).createRenderSetup());
    private static final RenderPipeline SHIP = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
            .withLocation(StellarIndustries.id("pipeline/ship"))
            .withVertexShader(StellarIndustries.id("core/ship")).withFragmentShader(StellarIndustries.id("core/ship"))
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER2)
            .withVertexBinding(0, DefaultVertexFormat.BLOCK).withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(ColorTargetState.DEFAULT).withDepthStencilState(DepthStencilState.DEFAULT).build();
    private static final Map<Identifier, RenderType> SHIPS = new HashMap<>();

    private Kinds() {
    }

    /** Cubes one can see through. */
    public static RenderType vapour() {
        return RenderTypes.debugQuads();
    }

    /** See ship.vsh. */
    public static RenderType ship(Identifier texture) {
        return SHIPS.computeIfAbsent(texture, t -> RenderType.create("stellar_industries_ship", RenderSetup.nonOitBuilder(SHIP).withTexture("Sampler0", t).useLightmap().createRenderSetup()));
    }

    private static RenderPipeline.Builder plain(String name) {
        return RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
                .withLocation(StellarIndustries.id("pipeline/" + name))
                .withVertexShader("core/position_color").withFragmentShader("core/position_color")
                .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR).withPrimitiveTopology(PrimitiveTopology.QUADS);
    }
}
