package dev.stellarindustries.client.anim;

import dev.stellarindustries.core.anim.Clip;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/** Does what a clip asks for at one moment: "sound" with the name of a sound and if wanted its pitch, or "puff" with a kind and a number. */
public final class Cues {
    private Cues() {
    }

    public static void play(Clip.Cue cue, Entity at) {
        play(cue, at.level(), at.getX(), at.getY(), at.getZ(), at.getSoundSource(), 0.9f, at.getOnPos());
    }

    /** @param loud how loud its sounds are, 1 as usual */
    public static void play(Clip.Cue cue, Level level, double x, double y, double z, SoundSource source, float loud, BlockPos ground) {
        String[] words = cue.what().split(" ");
        if (cue.kind().equals("sound")) {
            BuiltInRegistries.SOUND_EVENT.getOptional(Identifier.parse(words[0])).ifPresent(sound ->
                    level.playLocalSound(x, y + 0.6, z, sound, source, loud, words.length > 1 ? Float.parseFloat(words[1]) : 1, false));
        } else if (cue.kind().equals("puff")) {
            ParticleOptions kind = switch (words[0]) {
                case "snow" -> ParticleTypes.SNOWFLAKE;
                case "smoke" -> ParticleTypes.LARGE_SMOKE;
                case "spark" -> ParticleTypes.LAVA;
                case "electric" -> ParticleTypes.ELECTRIC_SPARK;
                case "crit" -> ParticleTypes.CRIT;
                case "dust" -> new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(ground));
                default -> ParticleTypes.CLOUD;
            };
            RandomSource r = level.getRandom();
            for (int i = words.length > 1 ? Integer.parseInt(words[1]) : 8; i > 0; i--) {
                level.addParticle(kind, x + (r.nextDouble() - 0.5) * 0.9, y + r.nextDouble() * 0.9, z + (r.nextDouble() - 0.5) * 0.9,
                        (r.nextDouble() - 0.5) * 0.12, r.nextDouble() * 0.08, (r.nextDouble() - 0.5) * 0.12);
            }
        }
    }
}
