package dev.stellarindustries.client.creature;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.core.anim.RigPose;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.creature.GlassCrab;
import dev.stellarindustries.creature.HollowSuit;
import dev.stellarindustries.creature.MoonHare;
import dev.stellarindustries.registry.SIEntities;
import dev.stellarindustries.world.Places;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.world.entity.LivingEntity;

/** How the creatures of the Moon move. */
public final class Creatures {
    private static final float DEG = (float) (180 / Math.PI);

    private Creatures() {
    }

    public static void init() {
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, SIEntities.MOON_HARE, c -> new CreatureRenderer<>(c, new Hare(), 0.3f));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, SIEntities.GLASS_CRAB, c -> new CreatureRenderer<>(c, new Crab(), 0.5f));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, SIEntities.HOLLOW_SUIT, c -> new CreatureRenderer<>(c, new Suit(), 0.4f));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, SIEntities.CRAB_KING, c -> new CreatureRenderer<>(c, new CrabKingLooks(), 2.6f));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, SIEntities.DRILL_BOLT, BoltRenderer::new);
    }

    private static float sin(double x) {
        return (float) Math.sin(x);
    }

    static final class Hare implements CreatureRenderer.Kind<MoonHare> {
        @Override
        public Looks looks(MoonHare e) {
            return e.looks instanceof Looks l ? l : (Looks) (e.looks = new Looks(StellarIndustries.id("creature/moondust_hare")));
        }

        @Override
        public void tick(MoonHare e, Looks l) {
            boolean air = !e.onGround() && !e.isPassenger();
            double up = e.getY() - e.yo;
            l.keep[0] += ((e.hidden() ? 1 : 0) - l.keep[0]) * (e.hidden() ? 0.12 : 0.6); // sinks into the dust slowly, comes out at once
            l.keep[1] += ((air ? 1 : 0) - l.keep[1]) * 0.45;
            l.keep[2] += (up - l.keep[2]) * 0.5;
            l.keep[3] += ((e.isInSittingPose() ? 1 : 0) - l.keep[3]) * 0.25;
            l.sway.tick(up * 70 + e.walkAnimation.speed() * 14, Places.gravity(e.level().dimension()));
            if (l.kept[0] > 0.9 && !e.hidden()) {
                dust(e, 16, 0.16);
                l.bob.push(9);
            }
            if (air && l.kept[1] < 0.05 || !air && l.kept[1] > 0.95) {
                dust(e, 5, 0.06);
            }
            l.bob.tick(0);
            if (e.hurtTime > 0) {
                l.play("hare_flinch", 1);
            } else if (l.done() || !l.plays("hare_flinch") && !l.plays("hare_wash")) {
                l.play(e.isInSittingPose() || !air && e.walkAnimation.speed() < 0.05 && (e.getId() * 37 + e.tickCount) % 260 < 60 ? "hare_wash" : "hare_idle", 5);
            }
        }

        @Override
        public void pose(MoonHare e, Looks l, RigPose p, CreatureRenderer.Seen s) {
            float hide = (float) Ease.smooth(l.kept(0, s.partial())), air = (float) l.kept(1, s.partial()), up = (float) l.kept(2, s.partial()), sit = (float) l.kept(3, s.partial()), ears = (float) l.sway.at(s.partial()), hop = (float) l.bob.at(s.partial());
            float stride = sin(s.walk() * 1.1) * s.speed() * (1 - air), awake = 1 - hide;
            p.size("mound", hide, hide, hide);
            p.size("root", 1 + 0.25f * hide, Math.max(0.12f, 1 - 0.8f * hide), 1 + 0.25f * hide).shift("root", 0, -2.4f * hide + hop * 0.35f, 0);
            p.shift("body", 0, Math.abs(stride) * 1.6f * awake, 0).turn("body", (stride * 14 + up * 95 * air + 12 * sit) * awake, 0, 0);
            p.turn("chest", stride * -10 * awake + 16 * sit, 0, 0);
            p.turn("head", (-s.nod() + stride * 6 - up * 45 * air - 20 * sit) * awake, -s.look() * 0.7f * awake, 0);
            float lean = Math.clamp(ears, -40, 75) + 85 * hide;
            p.turn("ear_right", lean, 0, 7 * awake).turn("ear_left", lean, 0, -7 * awake).turn("ear_tip_right", lean * 0.55f, 0, 0).turn("ear_tip_left", lean * 0.55f, 0, 0);
            float kick = (stride * 48 - 62 * air * Math.clamp(0.4f + up * 3, 0, 1)) * awake;
            for (String side : new String[]{"right", "left"}) {
                p.turn("leg_" + side, kick, 0, 0).turn("foot_" + side, -kick * 0.7f, 0, 0);
                p.turn("arm_" + side, (-stride * 42 + 50 * air * Math.clamp(0.5f - up * 3, 0, 1)) * awake, 0, 0);
            }
            if (s.dying() > 0) {
                s.whole(0, 0, 90 * (float) Ease.out(Ease.clamp01(s.dying() / 14)), 0.12f * (float) Ease.clamp01(s.dying() / 14));
            }
        }
    }

    static final class Crab implements CreatureRenderer.Kind<GlassCrab> {
        @Override
        public Looks looks(GlassCrab e) {
            return e.looks instanceof Looks l ? l : (Looks) (e.looks = new Looks(StellarIndustries.id("creature/glass_crab")));
        }

        @Override
        public void tick(GlassCrab e, Looks l) {
            double go = e.walkAnimation.speed(), dx = e.getX() - e.xo, dz = e.getZ() - e.zo;
            // which way it goes, seen from itself: a crab goes sideways, so its face stays on whoever it is after
            double face = Math.toRadians(e.getYHeadRot()), side = dx * Math.cos(face) + dz * Math.sin(face);
            l.keep[0] += ((go > 0.05 ? 1 : 0) - l.keep[0]) * 0.3;
            l.keep[1] += (Math.signum(Math.abs(side) < 0.01 ? 0 : side) - l.keep[1]) * 0.3;
            double wrap = ((e.getYHeadRot() - l.keep[2]) % 360 + 540) % 360 - 180;
            l.keep[2] += wrap * 0.35;
            l.kept[2] = l.keep[2] - wrap * 0.35;
            l.sway.tick(side * 60);
            if (e.hurtTime == 9) {
                l.play("crab_flinch", 1);
            } else if (e.isSwinging() && !l.plays("crab_pinch")) {
                l.play("crab_pinch", 1);
            } else if (l.done() || l.plays("crab_idle") || l.mixer.now() == null) {
                l.play("crab_idle", 4);
            }
        }

        @Override
        public void pose(GlassCrab e, Looks l, RigPose p, CreatureRenderer.Seen s) {
            float go = (float) l.kept(0, s.partial()) * (0.4f + 0.6f * s.speed()), way = (float) l.kept(1, s.partial()), sway = (float) l.sway.at(s.partial());
            s.whole(180 - (float) l.kept(2, s.partial()) - s.state().turn, 0, 0, 0); // looks where its head does, whatever the body wants
            double step = s.walk() * 1.7;
            p.shift("body", 0, Math.abs(sin(step)) * 0.7f * go, 0).turn("body", s.nod() * 0.2f, 0, sway * 0.4f + 3 * sin(step) * go);
            for (int i = 0; i < 3; i++) {
                for (int k = -1; k <= 1; k += 2) {
                    String side = k > 0 ? "right_" + i : "left_" + i;
                    double at = step + i * 2.1 + (k > 0 ? 0 : Math.PI);
                    float lift = Math.max(0, sin(at)) * go, reach = (float) Math.cos(at) * go * Math.copySign(1, way == 0 ? 1 : way);
                    p.turn("leg_" + side, 0, (i - 1) * -16 * k, (lift * 32 + reach * 13 * k) * k).turn("shin_" + side, 0, 0, (-lift * 22 + reach * 14 * k) * k);
                }
            }
            p.turn("stalk_right", 4 * sin(s.age() * 0.11), 0, -8 - sway).turn("stalk_left", 4 * sin(s.age() * 0.13 + 1), 0, 8 - sway);
            float since = e.sinceFlash + s.partial(), flash = since < 12 ? (float) (Math.sin(Math.PI * since / 12) * (1.3 + 0.3 * Math.sin(since * 2.4))) : 0;
            p.size("glow_flash", flash, flash, flash).turn("glow_flash", 0, 0, since * 9);
            if (s.dying() > 0) {
                float t = (float) Ease.bounce(Ease.clamp01(s.dying() / 16));
                s.whole(0, 0, 180 * t, 0.55f * t);
                for (int i = 0; i < 3; i++) {
                    p.turn("leg_right_" + i, 0, 0, 55 * t).turn("leg_left_" + i, 0, 0, -55 * t).turn("shin_right_" + i, 0, 0, -70 * t).turn("shin_left_" + i, 0, 0, 70 * t);
                }
            }
        }
    }

    static final class Suit implements CreatureRenderer.Kind<HollowSuit> {
        @Override
        public Looks looks(HollowSuit e) {
            return e.looks instanceof Looks l ? l : (Looks) (e.looks = new Looks(StellarIndustries.id("creature/hollow_suit")));
        }

        @Override
        public void tick(HollowSuit e, Looks l) {
            boolean loose = e.loose() > 0;
            l.keep[0] += ((loose ? 1 : 0) - l.keep[0]) * 0.35;
            l.keep[1] += ((e.isAggressive() ? 1 : 0) - l.keep[1]) * 0.15;
            l.sway.tick(e.walkAnimation.speed() * 12, Places.gravity(e.level().dimension()));
            if (loose) {
                l.play("suit_loose", 2);
                for (int i = 0; i < 3; i++) { // what is left of its air
                    double a = e.getRandom().nextDouble() * Math.PI * 2;
                    e.level().addParticle(ParticleTypes.CLOUD, e.getX(), e.getY() + 0.8, e.getZ(), Math.cos(a) * 0.12 - e.getDeltaMovement().x * 0.6, -0.1, Math.sin(a) * 0.12 - e.getDeltaMovement().z * 0.6);
                }
            } else if (e.hurtTime == 9) {
                l.play("suit_flinch", 1);
            } else if (e.isSwinging() && !l.plays("suit_swing")) {
                l.play("suit_swing", 2);
            } else if (l.done() || l.plays("suit_idle") || l.mixer.now() == null) {
                l.play("suit_idle", 6);
            }
        }

        @Override
        public void pose(HollowSuit e, Looks l, RigPose p, CreatureRenderer.Seen s) {
            float loose = (float) l.kept(0, s.partial()), angry = (float) l.kept(1, s.partial()) * (1 - loose), on = 1 - loose, sway = (float) l.sway.at(s.partial());
            float step = sin(s.walk() * 0.55), other = sin(s.walk() * 0.55 + 1.2), go = s.speed() * on;
            p.shift("root", 0, -Math.abs(step) * 0.8f * go, 0).turn("body", -5 - 7 * angry - 2 * go, 6 * step * go, 4 * step * go);
            p.turn("head", (-s.nod() * 0.8f - 7 + 15 * angry) * on, -s.look() * on, 5 * sin(s.age() * 0.045) * on);
            p.turn("leg_right", step * 34 * go, 0, 0).turn("leg_left", -step * 34 * go, 0, 0);
            p.turn("shin_right", -Math.max(0, other) * 40 * go, 0, 0).turn("shin_left", -Math.max(0, -other) * 40 * go, 0, 0);
            p.turn("arm_right", -step * 22 * go + 62 * angry, 0, 4).turn("arm_left", step * 22 * go + 58 * angry, 0, -4).turn("hand_right", 14 + 12 * angry + sway, 0, 0).turn("hand_left", 14 + 12 * angry + sway, 0, 0);
            float jet = loose * (0.8f + 0.35f * sin(s.age() * 2.7));
            p.size("glow_jet", jet, jet * 1.2f, jet);
            if (loose > 0) {
                s.whole(0, loose * 38 * sin(s.age() * 0.31), loose * 46 * sin(s.age() * 0.23), 0);
            }
            if (s.dying() > 0) { // nobody is in it, so it folds up
                float t = (float) Ease.bounce(Ease.clamp01(s.dying() / 18));
                p.shift("root", 0, -10.5f * t, 0).turn("body", -80 * t, 0, 0).turn("leg_right", -8 * t, 0, 12 * t).turn("leg_left", -6 * t, 0, -14 * t).turn("arm_right", 140 * t, 0, 24 * t).turn("arm_left", 40 * t, 0, -28 * t).turn("head", -6 * t, 34 * t, 0);
            }
        }
    }

    private static void dust(LivingEntity e, int n, double fast) {
        BlockParticleOption kind = new BlockParticleOption(ParticleTypes.BLOCK, e.level().getBlockState(e.getOnPos()));
        for (int i = 0; i < n; i++) {
            double a = e.getRandom().nextDouble() * Math.PI * 2;
            e.level().addParticle(kind, e.getX() + Math.cos(a) * 0.25, e.getY() + 0.05, e.getZ() + Math.sin(a) * 0.25, Math.cos(a) * fast, fast * 1.4, Math.sin(a) * fast);
        }
    }
}
