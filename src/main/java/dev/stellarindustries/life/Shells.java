package dev.stellarindustries.life;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.registry.SIItems;
import dev.stellarindustries.world.Places;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/** What shells do beyond keeping somebody alive: armour, heavy feet, and that fire does not get through. */
public final class Shells {
    private static final Identifier ID = StellarIndustries.id("shell");

    private Shells() {
    }

    static void init() {
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            for (ServerPlayer p : level.players()) {
                if ((p.tickCount + p.getId()) % 5 == 0) {
                    wear(p);
                }
            }
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((who, source, amount) -> {
            if (who instanceof Player p && source.is(DamageTypeTags.IS_FIRE) && Gear.of(p).has(Trait.HEAT)) {
                p.clearFire();
                return source.is(DamageTypes.LAVA) && p.tickCount % 80 < 10; // lava finds a way in, only slowly
            }
            return true;
        });
    }

    private static void wear(ServerPlayer p) {
        Gear gear = Gear.of(p);
        boolean armor = gear.has(Trait.ARMOR), heavy = gear.suited() && !Places.weightless(p.level().dimension());
        set(p, Attributes.ARMOR, armor ? 10 : 0, AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.ARMOR_TOUGHNESS, armor ? 4 : 0, AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.KNOCKBACK_RESISTANCE, armor ? 0.5 : 0, AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.MOVEMENT_SPEED, heavy && gear.shell().is(SIItems.EVA_SHELL) ? -0.15 : heavy && gear.shell().is(SIItems.LAVA_SHELL) ? -0.2 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }

    private static void set(Player p, Holder<Attribute> what, double by, AttributeModifier.Operation how) {
        AttributeInstance a = p.getAttribute(what);
        if (a == null) {
            return;
        }
        AttributeModifier now = a.getModifier(ID);
        if (now == null ? by == 0 : now.amount() == by) {
            return;
        }
        a.removeModifier(ID);
        if (by != 0) {
            a.addTransientModifier(new AttributeModifier(ID, by, how));
        }
    }
}
