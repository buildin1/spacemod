package dev.stellarindustries.test;

import dev.stellarindustries.creature.GlassCrab;
import dev.stellarindustries.creature.HollowSuit;
import dev.stellarindustries.creature.MoonHare;
import dev.stellarindustries.registry.SIEntities;
import dev.stellarindustries.registry.SIItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** What the creatures do, without their looks. */
public final class CreatureTests {
    private static void floor(GameTestHelper h) {
        BlockPos.betweenClosed(0, 1, 0, 7, 1, 7).forEach(p -> h.setBlock(p.immutable(), Blocks.STONE));
    }

    @GameTest(maxTicks = 200)
    public void hareLikesCarrots(GameTestHelper h) {
        floor(h);
        MoonHare hare = h.spawn(SIEntities.MOON_HARE, 3, 2, 3);
        hare.hide(true);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CARROT, 64));
        h.assertTrue(hare.hidden(), "it hides");
        for (int i = 0; i < 60 && !hare.isTame(); i++) {
            hare.mobInteract(p, InteractionHand.MAIN_HAND);
        }
        h.assertTrue(hare.isTame() && hare.isOwnedBy(p) && !hare.hidden(), "sixty carrots and still wild");
        h.assertTrue(hare.getBreedOffspring(h.getLevel(), hare) instanceof MoonHare young && young.isTame(), "its young are tame too");
        h.succeed();
    }

    @GameTest(maxTicks = 200)
    public void suitWithAHole(GameTestHelper h) {
        floor(h);
        HollowSuit suit = h.spawn(SIEntities.HOLLOW_SUIT, 3, 2, 3);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        suit.hurtServer(h.getLevel(), h.getLevel().damageSources().playerAttack(p), 19);
        h.assertTrue(suit.isAlive() && suit.loose() > 0, "it flies about instead of falling over");
        h.succeedWhen(() -> {
            h.assertTrue(!suit.isAlive(), "in the end it bursts, " + suit.loose());
            h.assertTrue(!h.getLevel().getEntitiesOfClass(ItemEntity.class, suit.getBoundingBox().inflate(14), i -> i.getItem().is(BuiltInRegistries.ITEM.getValue(dev.stellarindustries.StellarIndustries.id("suit_scrap")))).isEmpty(), "and leaves scraps");
        });
    }

    @GameTest(maxTicks = 100)
    public void crabIsTough(GameTestHelper h) {
        floor(h);
        GlassCrab crab = h.spawn(SIEntities.GLASS_CRAB, 3, 2, 3);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        crab.hurtServer(h.getLevel(), h.getLevel().damageSources().playerAttack(p), 6);
        h.assertTrue(crab.getHealth() > 10.5f && crab.getHealth() < 16, "the shell takes some of it: " + crab.getHealth());
        h.assertTrue(SIItems.ALL.stream().filter(i -> BuiltInRegistries.ITEM.getKey(i).getPath().endsWith("_spawn_egg")).count() >= 3, "an egg for each");
        h.succeed();
    }
}
