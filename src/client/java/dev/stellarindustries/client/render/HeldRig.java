package dev.stellarindustries.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.air.BottleItem;
import dev.stellarindustries.core.anim.Rig;
import dev.stellarindustries.core.anim.RigPose;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * A model with bones as an item. It is made so small, or so large, that its longest side is one block; how long it is in the hand or in
 * a slot is said by the base model. In an item file: {@code {"type": "stellar_industries:rig", "rig": "<namespace>:<path>"}}.
 */
public final class HeldRig implements SpecialModelRenderer<Integer> {
    private static final int STEPS = 5;
    private final Identifier name;
    /** Worked out when it is first drawn: the files are not there yet while the models are being made. */
    private @Nullable Rig rig;
    private final Vector3f low = new Vector3f(), high = new Vector3f(), middle = new Vector3f();
    private float scale = 1;

    private HeldRig(Identifier name) {
        this.name = name;
    }

    public static void init() {
        Registry.register(BuiltInClientRegistries.SPECIAL_MODEL_RENDERER_TYPE, StellarIndustries.id("rig"), Unbaked.CODEC);
    }

    private Rig rig() {
        Rig now = RigFile.get(name);
        if (now != rig) {
            rig = now;
            low.set(Float.MAX_VALUE);
            high.set(-Float.MAX_VALUE);
            var at = RigDraw.place(new RigPose(now));
            Vector3f p = new Vector3f();
            for (int i = 0; i < at.length; i++) {
                for (float[] q : now.bones().get(i).quads()) {
                    for (int k = 0; k < 20; k += 5) {
                        at[i].transformPosition(p.set(q[k], q[k + 1], q[k + 2]));
                        low.min(p);
                        high.max(p);
                    }
                }
            }
            if (low.x > high.x) {
                low.set(0);
                high.set(1);
            }
            low.add(high, middle).mul(0.5f);
            scale = 1 / Math.max(high.x - low.x, Math.max(high.y - low.y, high.z - low.z));
        }
        return now;
    }

    /** How full a bottle is, in the lamps of its gauge. */
    @Override
    public @Nullable Integer extractArgument(ItemStack stack) {
        return stack.getItem() instanceof BottleItem bottle ? (int) Math.ceil(STEPS * Math.min(1.0, (double) BottleItem.level(stack) / bottle.size())) : null;
    }

    @Override
    public void submit(@Nullable Integer full, PoseStack stack, SubmitNodeCollector out, int light, int overlay, boolean foil, int outline) {
        RigPose pose = new RigPose(rig());
        if (full != null) {
            for (int k = full + 1; k <= STEPS; k++) {
                pose.size("glow_level_" + k, 0, 0, 0);
            }
        }
        stack.pushPose();
        stack.translate(0.5f, 0.5f, 0.5f);
        stack.scale(scale, scale, scale);
        stack.translate(-middle.x, -middle.y, -middle.z);
        RigDraw.submit(stack, out, pose, light, overlay);
        stack.popPose();
    }

    @Override
    public void getExtents(Consumer<Vector3fc> out) {
        rig();
        for (int i = 0; i < 8; i++) {
            out.accept(new Vector3f((i & 1) == 0 ? low.x : high.x, (i & 2) == 0 ? low.y : high.y, (i & 4) == 0 ? low.z : high.z).sub(middle).mul(scale).add(0.5f, 0.5f, 0.5f));
        }
    }

    public record Unbaked(Identifier rig) implements SpecialModelRenderer.Unbaked<Integer> {
        static final MapCodec<Unbaked> CODEC = Identifier.CODEC.fieldOf("rig").xmap(Unbaked::new, Unbaked::rig);

        @Override
        public SpecialModelRenderer<Integer> bake(BakingContext context) {
            return new HeldRig(rig);
        }

        @Override
        public MapCodec<Unbaked> type() {
            return CODEC;
        }
    }
}
