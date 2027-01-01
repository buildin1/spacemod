package dev.stellarindustries.client.map;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.stellarindustries.StellarIndustries;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;

/**
 * What the star map is painted on. Bodies and sky are worked out for every pixel of the screen by the graphics card, lines and marks
 * are small squares and dots. All of it goes into the game's own interface, so it runs on Vulkan and on OpenGL.
 */
final class Canvas {
    private static final GuiPipeline SKY = pipeline("star_sky"), BALL = pipeline("star_ball"), DOT = pipeline("star_dot");
    static final int SQUARE = 0, ROUND = 1, GLOW = 2;

    private final GuiGraphicsExtractor g;
    private final float pixels;
    private float[] dots = new float[4 * 2048];
    private int[] colours = new int[2048];
    private int n;

    /** @param pixels real pixels to one unit of the map */
    Canvas(GuiGraphicsExtractor g, float pixels) {
        this.g = g;
        this.pixels = pixels;
    }

    private static GuiPipeline pipeline(String name) {
        return GuiPipeline.of(() -> RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET).withLocation(StellarIndustries.id("pipeline/" + name))
                .withBindGroupLayout(BindGroupLayouts.PROJECTION).withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                .withVertexShader(StellarIndustries.id("core/" + name)).withFragmentShader(StellarIndustries.id("core/" + name))
                .withVertexBinding(0, DefaultVertexFormat.ENTITY).withPrimitiveTopology(PrimitiveTopology.QUADS)
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)).withCull(false).build());
    }

    private interface Corners {
        void put(VertexConsumer out, Matrix3x2f pose);
    }

    private record Painted(GuiPipeline pipeline, Matrix3x2f pose, Corners corners, @Nullable ScreenRectangle scissorArea, @Nullable ScreenRectangle bounds) implements GuiElementRenderState {
        @Override
        public void buildVertices(VertexConsumer out) {
            corners.put(out, pose);
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.noTexture();
        }
    }

    private void add(GuiPipeline pipeline, Corners corners) {
        ScreenRectangle all = new ScreenRectangle(0, 0, g.guiWidth(), g.guiHeight()); // everything lies over everything, in the order of drawing
        g.guiRenderState.addGuiElement(new Painted(pipeline, new Matrix3x2f(g.pose()), corners, g.scissorStack.peek(), all));
    }

    private static final float[][] SIDES = {{-1, -1}, {-1, 1}, {1, 1}, {1, -1}};

    void sky(double w, double h, double camX, double camY) {
        float aspect = (float) (w / h);
        int u = (int) Math.round(Math.clamp(camX * 64, -32000, 32000)), v = (int) Math.round(Math.clamp(camY * 64, -32000, 32000));
        add(SKY, (out, pose) -> {
            for (float[] s : SIDES) {
                out.addVertexWith2DPose(pose, (float) (w * (s[0] + 1) / 2), (float) (h * (s[1] + 1) / 2)).setColor(-1).setUv(s[0] * aspect, s[1]).setUv1(u, v).setUv2(0, 0).setNormal(0, 0, 1);
            }
        });
    }

    /** @param turned whole turns about its axis */
    void ball(BodyLook look, double x, double y, double r, double turned, double[] light, double a) {
        if (r < 0.3 || a <= 0.004) {
            return;
        }
        flush();
        double reach = look.star() || look.ring() > 0 ? 2.4 : look.swell();
        float e = (float) (r * reach), q = (float) reach;
        double whole = Math.floor(turned);
        int alpha = (int) Math.round(255 * Math.min(1, a)) << 24 | 0xFFFFFF, size = (int) Math.min(32000, Math.round(r * pixels * 16)), part = (int) Math.round((turned - whole) * 32767), turns = (int) Math.floorMod((long) whole, 32000L);
        add(BALL, (out, pose) -> {
            for (float[] s : SIDES) {
                out.addVertexWith2DPose(pose, (float) x + s[0] * e, (float) y + s[1] * e).setColor(alpha).setUv(s[0] * q, s[1] * q).setUv1(look.number(), size).setUv2(part, turns).setNormal((float) light[0], (float) light[1], (float) light[2]);
            }
        });
    }

    private void point(double x, double y, double size, int kind, int rgb, double a) {
        if (a <= 0.004) {
            return;
        }
        if (n == colours.length) {
            dots = Arrays.copyOf(dots, dots.length * 2);
            colours = Arrays.copyOf(colours, n * 2);
        }
        int i = n * 4;
        dots[i] = (float) x;
        dots[i + 1] = (float) y;
        dots[i + 2] = (float) size / 2;
        dots[i + 3] = kind;
        colours[n++] = (int) Math.round(Math.min(1, a) * 255) << 24 | rgb & 0xFFFFFF;
    }

    /** A square of one unit, on the grid. */
    void put(double x, double y, int rgb, double a) {
        point(Math.floor(x) + 0.5, Math.floor(y) + 0.5, 1.02, SQUARE, rgb, a);
    }

    void dot(double x, double y, int rgb, double a) {
        point(x, y, 1.3, ROUND, rgb, a * 1.55);
    }

    void glow(double x, double y, double r, int rgb, double a) {
        point(x, y, r * 2, GLOW, rgb, a * 1.3);
    }

    void line(double x0, double y0, double x1, double y1, int rgb, double a) {
        int m = Math.max(1, (int) Math.ceil(Math.hypot(x1 - x0, y1 - y0) * 1.5));
        for (int i = 0; i <= m; i++) {
            point(x0 + (x1 - x0) * i / m, y0 + (y1 - y0) * i / m, 0.8, ROUND, rgb, a * 1.55);
        }
    }

    /** What comes next lies over the dots so far. */
    void flush() {
        if (n == 0) {
            return;
        }
        float[] all = Arrays.copyOf(dots, n * 4);
        int[] tint = Arrays.copyOf(colours, n);
        n = 0;
        add(DOT, (out, pose) -> {
            for (int k = 0; k < tint.length; k++) {
                int i = k * 4;
                for (float[] s : SIDES) {
                    out.addVertexWith2DPose(pose, all[i] + s[0] * all[i + 2], all[i + 1] + s[1] * all[i + 2]).setColor(tint[k]).setUv(s[0], s[1]).setUv1((int) all[i + 3], 0).setUv2(0, 0).setNormal(0, 0, 1);
                }
            }
        });
    }
}
