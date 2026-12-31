package dev.stellarindustries.flight;

import dev.stellarindustries.registry.SIBlocks;
import dev.stellarindustries.registry.SIEntities;
import dev.stellarindustries.world.LaunchPadBlock;
import dev.stellarindustries.world.Places;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.AABB;

/** Sets a rocket on a finished launch pad. */
public final class RocketItem extends Item {
    public RocketItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        BlockPos clicked = context.getClickedPos();
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        if (Places.body(level.dimension()) == null) {
            return refuse(context, "message.stellar_industries.rocket.no_place");
        }
        BlockPos middle = level.getBlockState(clicked).is(SIBlocks.LAUNCH_PAD) ? LaunchPadBlock.centre(level, clicked) : null;
        if (middle == null) {
            return refuse(context, "message.stellar_industries.rocket.needs_pad");
        }
        AABB room = new AABB(middle).inflate(0.8, 0, 0.8).expandTowards(0, 9, 0).move(0, LaunchPadBlock.THICKNESS, 0);
        if (!level.getEntitiesOfClass(RocketEntity.class, room).isEmpty()) {
            return refuse(context, "message.stellar_industries.rocket.pad_taken");
        }
        if (!level.canSeeSky(middle.above())) {
            return refuse(context, "message.stellar_industries.rocket.no_sky");
        }
        RocketEntity rocket = SIEntities.ROCKET.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        if (rocket == null) {
            return InteractionResult.FAIL;
        }
        rocket.standOn(middle.getX() + 0.5, middle.getY() + LaunchPadBlock.THICKNESS, middle.getZ() + 0.5);
        level.addFreshEntity(rocket);
        if (context.getPlayer() == null || !context.getPlayer().hasInfiniteMaterials()) {
            context.getItemInHand().shrink(1);
        }
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult refuse(UseOnContext context, String why) {
        if (context.getPlayer() instanceof ServerPlayer player) {
            player.sendOverlayMessage(Component.translatable(why));
        }
        return InteractionResult.FAIL;
    }
}
