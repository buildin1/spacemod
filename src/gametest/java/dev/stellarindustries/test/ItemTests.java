package dev.stellarindustries.test;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.air.BottleItem;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

import java.util.Set;

/** Everything solid one can hold, in the slots, on a wall, on the ground and in the hand, to look at. */
public final class ItemTests implements FabricClientGameTest {
    private static final List<String> SOLID = List.of("rocket_t1", "rocket_nose_t1", "rocket_hull_t1", "rocket_engine_t1", "basic_fins", "landing_legs", "small_rocket_tube", "oxygen_tank_small", "oxygen_tank_medium", "oxygen_tank_large", "battery",
            "motor", "valve", "filter", "sensor", "orbital_suit", "magnetic_boots", "blink_thruster", "static_gloves", "rescue_beacon", "satellite_carrier", "station_kit", "crab_bearing", "crab_relic_case");

    private static ItemStack stack(String name) {
        Item item = BuiltInRegistries.ITEM.getValue(StellarIndustries.id(name));
        ItemStack s = item instanceof BottleItem bottle ? bottle.full() : new ItemStack(item);
        return s;
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        if (Set.of("machines", "base", "sky", "orbit").contains(String.valueOf(System.getenv("STELLAR_TESTS")))) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(server -> {
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                ServerLevel level = p.level();
                p.setGameMode(GameType.CREATIVE);
                p.getInventory().clearContent();
                BlockPos at = p.blockPosition().offset(-4, 0, 6);
                for (int i = 0; i < SOLID.size(); i++) {
                    p.getInventory().setItem(i + 9, stack(SOLID.get(i)));
                    BlockPos wall = at.offset(i % 8, 2 - i / 8, 0);
                    level.setBlockAndUpdate(wall, Blocks.SMOOTH_STONE.defaultBlockState());
                    ItemFrame frame = new ItemFrame(level, wall.relative(Direction.NORTH), Direction.NORTH);
                    frame.setItem(stack(SOLID.get(i)), false);
                    level.addFreshEntity(frame);
                    ItemEntity lying = new ItemEntity(level, wall.getX() + 0.5, at.getY() + 0.1, at.getZ() - 1.2 - i / 8 * 0.9, stack(SOLID.get(i)), 0, 0, 0);
                    lying.setNeverPickUp();
                    level.addFreshEntity(lying);
                }
            });
            context.getInput().lookAt(0, 12);
            context.waitTicks(30);
            context.takeScreenshot("items_wall");
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().setGameMode(GameType.SURVIVAL)); // in creative mode it is another screen
            context.waitTicks(3);
            context.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
            context.waitTicks(10);
            context.takeScreenshot("items_slots");
            context.setScreen(() -> null);
            context.getInput().lookAt(180, 5);
            for (String name : List.of("rocket_t1", "oxygen_tank_large", "motor", "orbital_suit", "crab_bearing", "static_gloves")) {
                world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().getInventory().setItem(0, stack(name)));
                context.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
                context.waitTicks(16);
                context.takeScreenshot("hand_" + name);
                context.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
                context.waitTicks(4);
                context.takeScreenshot("body_" + name);
                if (name.equals("rocket_t1")) { // over the head, and in every direction one may look
                    context.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
                    context.getInput().lookAt(180, -45);
                    context.waitTicks(8);
                    context.takeScreenshot("lift_up");
                    context.getInput().lookAt(180, 50);
                    context.waitTicks(8);
                    context.takeScreenshot("lift_down");
                    context.getInput().lookAt(180, 5);
                    context.getInput().holdKey(o -> o.keyUp);
                    context.waitTicks(9);
                    context.takeScreenshot("lift_walk_1");
                    context.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                    context.waitTicks(5);
                    context.takeScreenshot("lift_walk_2");
                    context.waitTicks(4);
                    context.takeScreenshot("lift_walk_3");
                    context.getInput().releaseKey(o -> o.keyUp);
                    context.waitTicks(4);
                }
            }
            context.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
        }
    }
}
