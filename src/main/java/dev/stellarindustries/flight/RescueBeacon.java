package dev.stellarindustries.flight;

import dev.stellarindustries.core.flight.Stop;
import dev.stellarindustries.registry.SIEntities;
import dev.stellarindustries.station.Stations;
import dev.stellarindustries.world.MoonGenerator;
import dev.stellarindustries.world.Places;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/** For whoever cannot get home: Number Seven sends a ship that lands nearby, with air on board and fuel for the way back. */
public final class RescueBeacon extends Item {
    public RescueBeacon(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer p)) {
            return InteractionResult.SUCCESS;
        }
        Stop here = Places.stop(level.dimension(), p.getZ());
        if (here == null || here == Stop.EARTH) {
            p.sendOverlayMessage(Component.translatable("message.stellar_industries.beacon.not_here"));
            return InteractionResult.FAIL;
        }
        if (!server.getEntitiesOfClass(RocketEntity.class, p.getBoundingBox().inflate(160, 1200, 160), RocketEntity::isRescue).isEmpty()) {
            p.sendOverlayMessage(Component.translatable("message.stellar_industries.beacon.coming"));
            return InteractionResult.FAIL;
        }
        int[] site = here.station() ? Stations.near(p.getX(), here.body()) : site(server, p.getBlockX(), p.getBlockZ());
        RocketEntity ship = SIEntities.ROCKET.create(server, EntitySpawnReason.EVENT);
        if (ship == null) {
            return InteractionResult.FAIL;
        }
        ship.fetch(site[0] + 0.5, site[1] + 0.5);
        server.addFreshEntity(ship);
        server.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1, 1.4f);
        p.sendSystemMessage(Component.translatable("message.stellar_industries.beacon.sent", (int) Math.hypot(site[0] - p.getX(), site[1] - p.getZ())).withStyle(ChatFormatting.AQUA));
        player.getItemInHand(hand).consume(1, player);
        return InteractionResult.SUCCESS;
    }

    /** The flattest place in sight that is not on top of anybody. */
    private static int[] site(ServerLevel level, int x, int z) {
        int[] best = null;
        double least = Double.MAX_VALUE;
        for (int ring = 10; ring <= 30; ring += 5) {
            for (int k = 0; k < 12; k++) {
                int px = x + (int) Math.round(ring * Math.cos(k * Math.PI / 6)), pz = z + (int) Math.round(ring * Math.sin(k * Math.PI / 6));
                int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
                for (int i = -2; i <= 2; i++) {
                    for (int j = -2; j <= 2; j++) {
                        int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, px + i, pz + j);
                        low = Math.min(low, h);
                        high = Math.max(high, h);
                    }
                }
                double bad = (high - low) * 10 + ring * 0.2 + (level.getChunkSource().getGenerator() instanceof MoonGenerator m && m.terrain().hollow(px, pz) ? 500 : 0);
                if (bad < least) {
                    least = bad;
                    best = new int[]{px, pz};
                }
            }
        }
        return best;
    }
}
