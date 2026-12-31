package dev.stellarindustries.client.life;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.life.Gear;
import dev.stellarindustries.life.Life;
import dev.stellarindustries.registry.SISounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/** Nothing carries sound in empty space. What one touches comes through the boots, and one's own breath is always there. */
public final class Quiet {
    private static int breath;

    private Quiet() {
    }

    public static boolean silent(SoundInstance sound) {
        Player me = Minecraft.getInstance().player;
        if (me == null || !Life.of(me).outside() || ClientFlight.flying() != null) {
            return false;
        }
        SoundSource source = sound.getSource();
        if (sound.isRelative() || source == SoundSource.MUSIC || source == SoundSource.UI || source == SoundSource.MASTER || source == SoundSource.VOICE) {
            return false;
        }
        double dx = sound.getX() - me.getX(), dy = sound.getY() - me.getY(), dz = sound.getZ() - me.getZ();
        return dx * dx + dy * dy + dz * dz > 5.5 * 5.5 || sound.getIdentifier().getNamespace().equals(StellarIndustries.ID) && dx * dx + dy * dy + dz * dz > 4;
    }

    /** Slowly in and out, quicker when the end is near. */
    public static void tick(Minecraft game) {
        Player me = game.player;
        if (me == null || game.isPaused() || me.isDeadOrDying() || !Life.of(me).outside() || !Gear.of(me).closed() || ClientFlight.flying() != null) {
            breath = 10;
            return;
        }
        Life life = Life.of(me);
        boolean hurry = life.seconds() < 60 || me.isSprinting();
        if (--breath <= 0) {
            breath = hurry ? 44 : 70;
            game.getSoundManager().play(SimpleSoundInstance.forUI(Holder.direct(SISounds.BREATH), hurry ? 1.45f : 1, 0.35f));
        }
        if (life.seconds() < 60 && me.tickCount % (life.seconds() < 20 ? 10 : 30) == 0) {
            game.getSoundManager().play(SimpleSoundInstance.forUI(Holder.direct(SISounds.WARNING), life.seconds() < 20 ? 1.3f : 1, 0.3f));
        }
    }
}
