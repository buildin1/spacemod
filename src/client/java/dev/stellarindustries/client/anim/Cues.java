package dev.stellarindustries.client.anim;

import dev.stellarindustries.core.anim.Clip;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;

/** Does what a clip asks for at one moment: "sound" with the name of a sound and if wanted its pitch, or "puff" with a kind and a number. */
public final class Cues {
    private Cues() {
    }

    public static void play(Clip.Cue cue, Entity at) {
        String[] words = cue.what().split(" ");
        if (cue.kind().equals("sound")) {
            BuiltInRegistries.SOUND_EVENT.getOptional(Identifier.parse(words[0])).ifPresent(sound ->
                    at.level().playLocalSound(at.getX(), at.getY() + 0.6, at.getZ(), sound, at.getSoundSource(), 0.9f, words.length > 1 ? Float.parseFloat(words[1]) : 1, false));
        } else if (cue.kind().equals("puff")) {
            ParticleOptions kind = switch (words[0]) {
                case "snow" -> ParticleTypes.SNOWFLAKE;
                case "smoke" -> ParticleTypes.LARGE_SMOKE;
                case "spark" -> ParticleTypes.LAVA;
                case "dust" -> new BlockParticleOption(ParticleTypes.BLOCK, at.level().getBlockState(at.getOnPos()));
                default -> ParticleTypes.CLOUD;
            };
            RandomSource r = at.getRandom();
            for (int i = words.length > 1 ? Integer.parseInt(words[1]) : 8; i > 0; i--) {
                at.level().addParticle(kind, at.getX() + (r.nextDouble() - 0.5) * 0.9, at.getY() + r.nextDouble() * 0.9, at.getZ() + (r.nextDouble() - 0.5) * 0.9,
                        (r.nextDouble() - 0.5) * 0.12, r.nextDouble() * 0.08, (r.nextDouble() - 0.5) * 0.12);
            }
        }
    }
}
