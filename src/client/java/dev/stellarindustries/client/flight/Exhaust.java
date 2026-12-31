package dev.stellarindustries.client.flight;

import dev.stellarindustries.core.flight.Body;
import dev.stellarindustries.core.flight.FlightPhase;
import dev.stellarindustries.registry.SIBlocks;
import dev.stellarindustries.world.Places;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Smoke or dust around the pad, and the noise of the engine. */
final class Exhaust {
    private static @Nullable Hum roar;
    private static @Nullable Hum wind;

    private Exhaust() {
    }

    static void tick(ClientFlight flight, Minecraft game) {
        double thrust = flight.thrust(0);
        double height = flight.height(0);
        Body here = Places.body(game.level.dimension());
        if (thrust > 0.05 && height < 60 && here != null) {
            smoke(flight, game, thrust, height, here);
        }
        if (roar == null || !game.getSoundManager().isActive(roar)) {
            if (thrust > 0.02) {
                roar = new Hum(SoundEvents.MINECART_INSIDE, 0.55f, true);
                game.getSoundManager().play(roar);
            }
        }
        boolean air = here == Body.EARTH && flight.phase().flying();
        if (air && (wind == null || !game.getSoundManager().isActive(wind))) {
            wind = new Hum(SoundEvents.ELYTRA_FLYING, 0.7f, false);
            game.getSoundManager().play(wind);
        }
        if (flight.phase() == FlightPhase.ASCENT && flight.ticks(0) == 1) {
            game.getSoundManager().play(new net.minecraft.client.resources.sounds.SimpleSoundInstance(SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 0.9f, 0.55f,
                    SoundInstance.createUnseededRandom(), game.player.getX(), game.player.getY(), game.player.getZ()));
        }
    }

    private static void smoke(ClientFlight flight, Minecraft game, double thrust, double height, Body here) {
        RandomSource r = game.level.getRandom();
        Vec3 pad = flight.base();
        double near = 1 - height / 60;
        int n = (int) Math.ceil(14 * thrust * near);
        ParticleOptions what = here == Body.MOON ? new BlockParticleOption(ParticleTypes.BLOCK, SIBlocks.MOON_DUST.defaultBlockState()) : null;
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Math.PI * 2, out = 0.6 + r.nextDouble() * 1.6, fast = (0.18 + 0.3 * r.nextDouble()) * thrust * (0.4 + 0.6 * near);
            double x = pad.x + Math.sin(a) * out, z = pad.z + Math.cos(a) * out, y = pad.y + 0.1 + r.nextDouble() * 0.3;
            if (what != null) {
                game.level.addAlwaysVisibleParticle(what, true, x, y, z, Math.sin(a) * fast * 12, 0.6 + r.nextDouble(), Math.cos(a) * fast * 12);
            } else {
                game.level.addAlwaysVisibleParticle(r.nextInt(3) == 0 ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.CLOUD, true, x, y, z, Math.sin(a) * fast, 0.01 + 0.03 * r.nextDouble(), Math.cos(a) * fast);
                if (height < 8 && r.nextInt(4) == 0) {
                    game.level.addAlwaysVisibleParticle(ParticleTypes.FLAME, true, x, y, z, Math.sin(a) * fast * 0.6, 0.02, Math.cos(a) * fast * 0.6);
                }
            }
        }
    }

    /** A sound without an end, as loud as the flight asks for. In space one hears the engine only through the hull. */
    private static final class Hum extends AbstractTickableSoundInstance {
        private final boolean engine;
        private final float base;

        Hum(SoundEvent sound, float pitch, boolean engine) {
            super(sound, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.engine = engine;
            this.base = pitch;
            this.pitch = pitch;
            this.volume = 0.01f;
            this.looping = true;
            this.delay = 0;
            this.relative = true;
            this.attenuation = Attenuation.NONE;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            ClientFlight flight = ClientFlight.get();
            float want = 0;
            if (flight != null) {
                if (engine) {
                    want = (float) flight.thrust(0) * (flight.height(0) > 1e5 ? 0.45f : 1);
                    pitch = base * (0.8f + 0.35f * (float) flight.thrust(0));
                } else if (flight.phase().flying() && flight.height(0) < 1e5) {
                    double h = flight.height(0) / 900;
                    want = (float) (Math.min(1, h * 6) * Math.max(0, 1 - h * 1.3)) * 0.7f;
                }
            }
            volume += (want - volume) * 0.15f;
            if (volume < 0.004f && want == 0) {
                stop();
            }
        }
    }
}
