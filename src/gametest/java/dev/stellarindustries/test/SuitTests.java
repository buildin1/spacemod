package dev.stellarindustries.test;

import dev.stellarindustries.life.Gear;
import dev.stellarindustries.life.Trait;
import dev.stellarindustries.registry.SIItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/** What each suit and each shell can do, and that it is the same for whoever carries the tag. */
public final class SuitTests {
    private static ItemStack of(Item i) {
        return i == null ? ItemStack.EMPTY : new ItemStack(i);
    }

    private static Gear wear(Item suit, Item shell) {
        return new Gear(of(suit), SIItems.OXYGEN_TANK_SMALL.full(), ItemStack.EMPTY, of(shell), ItemStack.EMPTY);
    }

    @GameTest
    public void traits(GameTestHelper h) {
        Gear orbit = wear(SIItems.ORBITAL_SUIT, null), moon = wear(SIItems.LUNAR_SUIT, null), alone = wear(null, SIItems.EMERGENCY_SUIT), nothing = wear(null, SIItems.LAVA_SHELL);
        h.assertTrue(orbit.closed() && !orbit.has(Trait.NIGHT) && !orbit.has(Trait.HEAT) && orbit.limit() > -90, "the orbital suit: " + orbit.limit());
        h.assertTrue(moon.closed() && moon.has(Trait.NIGHT) && moon.has(Trait.RADIATION) && moon.limit() <= -180, "the lunar suit: " + moon.limit());
        h.assertTrue(alone.closed() && alone.emergency() && alone.oxygen() == 180 && alone.room() == 0, "the emergency suit: " + alone.oxygen());
        h.assertTrue(!nothing.closed() && !nothing.has(Trait.HEAT), "a shell over nothing protects");
        h.assertTrue(wear(SIItems.ORBITAL_SUIT, SIItems.LAVA_SHELL).has(Trait.HEAT), "the lava shell lets heat in");
        h.assertTrue(wear(SIItems.LUNAR_SUIT, SIItems.EVA_SHELL).has(Trait.JETS), "the work suit has no jets");
        h.assertTrue(wear(SIItems.LUNAR_SUIT, SIItems.ASSAULT_SHELL).has(Trait.ARMOR), "the assault suit has no armour");
        h.assertTrue(wear(SIItems.LUNAR_SUIT, SIItems.CAVE_SHELL).has(Trait.LAMP), "the cave suit has no lamp");
        h.succeed();
    }

    @GameTest
    public void breathing(GameTestHelper h) {
        Gear g = wear(null, SIItems.EMERGENCY_SUIT).breathe(30);
        h.assertTrue(g.oxygen() == 150 && g.breathe(400).oxygen() == 0, "the emergency suit has " + g.oxygen());
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        wear(SIItems.LUNAR_SUIT, SIItems.LAVA_SHELL).on(p);
        h.assertFalse(p.hurtServer(h.getLevel(), h.getLevel().damageSources().inFire(), 4), "fire gets through the lava shell");
        wear(SIItems.LUNAR_SUIT, null).on(p);
        h.assertTrue(p.hurtServer(h.getLevel(), h.getLevel().damageSources().inFire(), 4), "fire does nothing at all");
        h.succeed();
    }
}
