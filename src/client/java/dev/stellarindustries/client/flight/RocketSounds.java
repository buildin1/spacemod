package dev.stellarindustries.client.flight;

import dev.stellarindustries.core.flight.Body;
import dev.stellarindustries.client.fall.Falling;
import dev.stellarindustries.core.flight.Film;
import dev.stellarindustries.core.flight.Plunge;
import dev.stellarindustries.core.flight.FlightPath;
import dev.stellarindustries.core.flight.FlightPhase;
import dev.stellarindustries.core.flight.FlightScript;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.core.math.Vec;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.registry.SISounds;
import dev.stellarindustries.world.Places;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What one hears of a rocket. Several layers sound at the same time and the engine only makes them louder, never faster. Outside it
 * depends on the air and on how far away the ship is; in the cabin on what comes through the hull; in space nearly nothing is left.
 */
public final class RocketSounds {
    private enum Layer {
        RUMBLE(SISounds.RUMBLE), ROAR(SISounds.ROAR), CRACKLE(SISounds.CRACKLE), JET(SISounds.JET), RATTLE(SISounds.RATTLE), CABIN(SISounds.CABIN), WIND(SISounds.WIND);

        final SoundEvent[] sounds;
        final @Nullable Hum[] playing;
        float want;

        Layer(SoundEvent[] sounds) {
            this.sounds = sounds;
            playing = new Hum[sounds.length];
        }
    }

    /** Blocks that sound goes in a tick. */
    private static final double SPEED = 17;
    private static final RandomSource RANDOM = SoundInstance.createUnseededRandom();
    private static final double[] PAST = new double[80];
    private static int age, quiet = 100, sinceTouch = 1000, breath;
    private static double lastSecond = -1, lastThrust;
    private static boolean lastPuff;
    private static int lastJets;
    /** What is still to come: puffs of the jets, and ticks until the next of them. */
    private static int puffs, nextPuff, puffGap;

    private RocketSounds() {
    }

    static void tick(Minecraft game) {
        if (game.isPaused()) {
            return;
        }
        for (Layer layer : Layer.values()) {
            layer.want = 0;
        }
        age++;
        sinceTouch++;
        ClientFlight own = ClientFlight.get();
        if (own != null && own.path() != null && game.level != null && game.player != null) {
            aboard(game, own);
        } else {
            lastSecond = -1;
            quiet = 100;
            Falling fall = Falling.own();
            if (fall != null && game.level != null) {
                falls(game, fall);
            } else {
                others(game);
            }
        }
        if (sinceTouch < 300 && sinceTouch > 40 && RANDOM.nextInt(6 + sinceTouch / 6) == 0) { // metal that cools down
            play(game, SISounds.TICK, 0.35f * (1 - sinceTouch / 320f), null);
        }
        for (Layer layer : Layer.values()) {
            for (int i = 0; i < layer.sounds.length; i++) {
                if (layer.want > 0.003f && (layer.playing[i] == null || !game.getSoundManager().isActive(layer.playing[i]))) {
                    game.getSoundManager().play(layer.playing[i] = new Hum(layer, layer.sounds[i]));
                }
            }
        }
    }

    // ---- on board ---------------------------------------------------------------------------------------------

    private static void aboard(Minecraft game, ClientFlight flight) {
        ClientFlight.Now now = flight.now(0);
        FlightScript.Moment m = now.moment();
        Film.Frame f = now.frame();
        double in = ShipCamera.inside(), out = 1 - in, t = now.t();
        boolean earth = m.nearEarth;
        double air = earth ? 1 - Ease.smooth(Ease.ramp(9000, 75000, m.height)) : 0;
        double thrust = flight.phase().flying() || flight.phase() == FlightPhase.IGNITION ? m.thrust : 0;
        // the strongest wind is met a few kilometres up
        double press = earth && !(f.script.hop && t > 40 && f.script.up) ? f.script.out ? Math.exp(-m.height / 9000) * Ease.ramp(200, 5000, m.height) : Math.exp(-m.height / 16000) * Ease.ramp(30, 1500, m.height) * (t > 90 ? 1 : 0) : 0;
        layers(thrust, air, in, out, press, m.fire, 1);
        quiet = thrust > 0.02 ? 0 : quiet + 1;
        boolean wasHard = quiet < 28 && air < 0.5;
        Layer.CABIN.want = (float) (in * (wasHard ? 0 : 0.22) * Ease.ramp(0, 1, (quiet > 28 ? quiet - 28 : 20) / 30.0));
        if (thrust > 0.02) {
            Layer.CABIN.want = (float) (in * 0.12);
        }
        // his own breath, when nothing else can be heard
        if (in > 0.5 && air < 0.3 && quiet > 24 && flight.phase().flying()) {
            if (--breath <= 0) {
                breath = 74;
                play(game, SISounds.BREATH, 0.4f, null);
            }
        } else {
            breath = 0;
        }
        if (lastSecond >= 0 && t >= lastSecond && t - lastSecond < 2) {
            once(game, flight, f, t, thrust, air, in, out);
        }
        lastSecond = t;
        lastThrust = thrust;
        if (m.fire > 0.15 && RANDOM.nextInt(34) == 0) {
            play(game, SISounds.CREAK, (float) (0.25 + 0.45 * m.fire) * (float) (0.35 + 0.65 * in), null);
        } else if (in > 0.5 && quiet > 100 && flight.phase() == FlightPhase.CRUISE && RANDOM.nextInt(170) == 0) { // the hull in the cold
            play(game, SISounds.TICK, 0.3f, null);
        }
    }

    private static void layers(double thrust, double air, double in, double out, double press, double fire, double loud) {
        double hull = Ease.lerp(0.34, 0.62, air);
        Layer.RUMBLE.want = (float) (loud * (Math.pow(thrust, 0.6) * (out * Ease.lerp(0.28, 1, air) + in * hull) + fire * (0.55 * in + 0.4 * out) + press * 0.15));
        Layer.ROAR.want = (float) (loud * Math.pow(thrust, 1.2) * air * (out * 0.62 + in * 0.16));
        Layer.CRACKLE.want = (float) (loud * Math.pow(thrust, 2) * air * (out * 0.8 + in * 0.05));
        Layer.JET.want = (float) (loud * thrust * air * air * out * 0.3);
        Layer.RATTLE.want = (float) (loud * in * Math.min(1, thrust * (0.1 + 0.16 * air) + press * 0.42 * Math.min(1, thrust + 0.3) + fire * 0.5));
        Layer.WIND.want = (float) (loud * Math.min(1, press * (out * 0.7 + in * 0.45) + fire * (out * 0.9 + in * 0.7)));
    }

    /** Sounds that belong to one moment. */
    private static void once(Minecraft game, ClientFlight flight, Film.Frame f, double t, double thrust, double air, double in, double out) {
        FlightScript.Moment m = f.now;
        double through = out * Ease.lerp(0.25, 1, air) + in * 0.6;
        if (flight.phase() == FlightPhase.IGNITION && passed(f.script.start + 0.15, t)) {
            play(game, SISounds.VALVES, 0.9f, null);
        }
        if (thrust > 0.03 && lastThrust <= 0.03) {
            play(game, SISounds.LIGHT, (float) Ease.lerp(0.3, 1, air) * (float) (out + in * 0.7), null);
        }
        if (m.jets != lastJets) {
            if (m.jets != 0) {
                puffs = m.jets > 0 ? 4 : 2;
                puffGap = m.jets > 0 ? 7 : 10;
                nextPuff = 0;
            }
            lastJets = m.jets;
        }
        if (puffs > 0 && --nextPuff <= 0) {
            puffs--;
            nextPuff = puffGap;
            Vec to = f.game(f.nose.cross(new Vec(0, 0, -1))).scale((m.jets == 0 ? 1 : m.jets) * f.script.sense * (puffs % 2 == 0 ? 1 : -1));
            play(game, SISounds.PUFF_HULL, (float) (0.45 * out + 0.4 * in), to);
            play(game, SISounds.PUFF, (float) (Math.max(air, in * 0.55) * 0.6), to);
        }
        boolean puff = m.puff > 0.2;
        if (puff && !lastPuff) {
            play(game, SISounds.PUFF_HULL, (float) (0.5 * out + 0.45 * in), null);
            play(game, SISounds.PUFF, (float) (in * 0.3), null);
        }
        lastPuff = puff;
        for (int leg = 0; leg < 4; leg++) {
            if (f.script.leg(leg, t) > 0.35 != f.script.leg(leg, lastSecond) > 0.35) {
                play(game, SISounds.LEG, (float) (0.3 + 0.35 * through), f.game(f.left).scale(leg % 2 == 0 ? 1 : -1));
            }
        }
        if (passed(f.script.touch(), t)) {
            play(game, SISounds.THUD, 1, null);
            sinceTouch = f.script.out || f.script.up ? 1000 : 0;
        } else if (f.script.hop && !f.script.up && passed(f.script.start + 4, t)) { // the clamps let go
            play(game, SISounds.THUD, 0.55f, null);
        }
    }

    private static boolean passed(double second, double t) {
        return lastSecond < second && t >= second;
    }

    // ---- without a ship -----------------------------------------------------------------------------------------

    /** The wind grows from nothing to a roar, and under the parachute it is suddenly quiet. */
    private static void falls(Minecraft game, Falling f) {
        double t = f.ticks(0), fire = f.fire(0);
        Plunge.Ending ending = f.fall().ending();
        boolean air = f.fall().body().atmosphere() > 0;
        switch (f.fall().stage()) {
            case SPACE -> {
                Layer.RUMBLE.want = (float) (0.75 * fire);
                Layer.WIND.want = (float) (0.95 * Math.max(fire, air ? Ease.ramp(430, 500, t) : 0));
                Layer.CRACKLE.want = (float) ((ending == Plunge.Ending.CHUTE ? 0.3 : 0.75) * fire);
                if (ending == Plunge.Ending.CHUTE && t == 200) {
                    play(game, SISounds.HISS, 0.8f, null);
                }
                if (fire > 0.3 && RANDOM.nextInt(26) == 0) {
                    play(game, SISounds.CREAK, 0.45f, null);
                }
            }
            case DROP -> {
                Layer.WIND.want = air ? ending == Plunge.Ending.METEOR ? 1 : 0.8f : 0;
                Layer.RUMBLE.want = (float) (0.5 * fire);
                Layer.CRACKLE.want = (float) (0.7 * fire);
                if (f.shed(0) == 1 && ending == Plunge.Ending.CHUTE) {
                    play(game, SISounds.LEG, 0.7f, null);
                    play(game, SISounds.PUFF, 0.6f, null);
                }
            }
            case OPEN -> {
                double open = Math.clamp(Plunge.open(t), 0, 1);
                Layer.WIND.want = (float) Ease.lerp(0.85, 0.10, open);
                if (t == Plunge.PILOT) {
                    play(game, SISounds.PUFF, 0.8f, null);
                } else if (t == Plunge.OUT) {
                    play(game, SISounds.CLOTH, 0.6f, null);
                } else if (t == Plunge.FREED + 2) {
                    play(game, SISounds.CANOPY, 1, null);
                } else if (t > 90 && RANDOM.nextInt(55) == 0) {
                    play(game, SISounds.CLOTH, 0.18f, null);
                }
            }
            case BRAKE -> {
                Layer.JET.want = 0.25f;
                Layer.RUMBLE.want = 0.22f;
                if (t % 9 == 1) {
                    play(game, SISounds.PUFF_HULL, 0.35f, null);
                }
            }
        }
    }

    // ---- somebody else's ---------------------------------------------------------------------------------------

    /** First one sees it, then one hears it. */
    private static void others(Minecraft game) {
        if (game.level == null || game.player == null) {
            return;
        }
        RocketEntity loudest = null;
        double near = 1200 * 1200;
        for (RocketEntity r : game.level.getEntitiesOfClass(RocketEntity.class, game.player.getBoundingBox().inflate(1200))) {
            double d = r.distanceToSqr(game.player);
            if (r.phase() != FlightPhase.BOARDING && d < near) {
                near = d;
                loudest = r;
            }
        }
        double thrust = 0;
        if (loudest != null) {
            FlightPath path = loudest.path();
            thrust = path.script().sample(path.second(loudest.phase(), loudest.clock().ticks())).thrust;
        }
        PAST[age % PAST.length] = thrust;
        double distance = Math.sqrt(near), heard = PAST[Math.floorMod(age - Math.min(PAST.length - 1, (int) (distance / SPEED)), PAST.length)];
        if (heard <= 0.01 || Places.body(game.level.dimension()) != Body.EARTH) {
            return;
        }
        double far = 1 / (1 + distance / 90);
        layers(heard, 1, 0, 1, 0, 0, far);
        Layer.RUMBLE.want = (float) Math.min(1, heard * Math.sqrt(far)); // the deep part carries furthest
        Layer.CRACKLE.want *= (float) (1 - Ease.smooth(Ease.ramp(70, 160, distance)));
        Layer.JET.want *= (float) (1 - Ease.smooth(Ease.ramp(20, 45, distance)));
    }

    // ---- playing ----------------------------------------------------------------------------------------------

    /** @param from the side it comes from, or null for a sound that is all around */
    private static void play(Minecraft game, SoundEvent sound, float volume, @Nullable Vec from) {
        if (volume < 0.01f || game.player == null) {
            return;
        }
        Vec3 ear = game.gameRenderer.mainCamera().position();
        game.getSoundManager().play(new SimpleSoundInstance(sound.location(), SoundSource.NEUTRAL, volume, 1 + (RANDOM.nextFloat() - 0.5f) * 0.05f, RANDOM, false, 0, SoundInstance.Attenuation.NONE,
                from == null ? 0 : ear.x + from.x() * 3, from == null ? 0 : ear.y + from.y() * 3, from == null ? 0 : ear.z + from.z() * 3, from == null));
    }

    /** One layer, as loud as it is wanted. */
    private static final class Hum extends AbstractTickableSoundInstance {
        private final Layer layer;
        private int silent;

        Hum(Layer layer, SoundEvent sound) {
            super(sound, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.layer = layer;
            volume = 0.001f;
            pitch = 0.985f + RANDOM.nextFloat() * 0.03f;
            looping = true;
            delay = 0;
            relative = true;
            attenuation = Attenuation.NONE;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            float want = layer.want / (layer.sounds.length == 2 ? 1.5f : 1); // two that differ are not twice as loud
            volume += (want - volume) * (want > volume ? 0.22f : 0.38f);
            silent = volume < 0.003f && want == 0 ? silent + 1 : 0;
            if (silent > 40) {
                stop();
            }
        }
    }
}
