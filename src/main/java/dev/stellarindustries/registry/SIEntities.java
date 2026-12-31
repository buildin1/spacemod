package dev.stellarindustries.registry;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.boss.CrabKing;
import dev.stellarindustries.boss.DrillBolt;
import dev.stellarindustries.creature.GlassCrab;
import dev.stellarindustries.creature.HollowSuit;
import dev.stellarindustries.creature.MoonHare;
import dev.stellarindustries.flight.CarrierEntity;
import dev.stellarindustries.flight.RocketEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

public final class SIEntities {
    private static final ResourceKey<EntityType<?>> ROCKET_KEY = ResourceKey.create(Registries.ENTITY_TYPE, StellarIndustries.id("rocket"));

    /** Its place follows from the flight, so the server never has to send one. */
    public static final EntityType<RocketEntity> ROCKET = Registry.register(BuiltInRegistries.ENTITY_TYPE, ROCKET_KEY,
            EntityType.Builder.<RocketEntity>of(RocketEntity::new, MobCategory.MISC).sized(2.2f, 8.6f).eyeHeight(5.6f).fireImmune().noLootTable()
                    .passengerAttachments(new Vec3(0, 4.7, 0)).clientTrackingRange(16).noUpdateInterval().dontTrackDeltas().build(ROCKET_KEY));

    private static final ResourceKey<EntityType<?>> CARRIER_KEY = ResourceKey.create(Registries.ENTITY_TYPE, StellarIndustries.id("satellite_carrier"));
    public static final EntityType<CarrierEntity> CARRIER = Registry.register(BuiltInRegistries.ENTITY_TYPE, CARRIER_KEY,
            EntityType.Builder.<CarrierEntity>of(CarrierEntity::new, MobCategory.MISC).sized(0.7f, 2.6f).fireImmune().noLootTable().clientTrackingRange(16).updateInterval(2).build(CARRIER_KEY));

    public static final EntityType<MoonHare> MOON_HARE = mob("moondust_hare", FabricEntityType.Builder.<MoonHare>createMob(MoonHare::new, MobCategory.CREATURE,
            b -> b.defaultAttributes(MoonHare::attributes).spawnPlacement(SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, MoonHare::canStart)).sized(0.45f, 0.6f).eyeHeight(0.5f).clientTrackingRange(8));
    public static final EntityType<GlassCrab> GLASS_CRAB = mob("glass_crab", FabricEntityType.Builder.<GlassCrab>createMob(GlassCrab::new, MobCategory.MONSTER,
            b -> b.defaultAttributes(GlassCrab::attributes).spawnPlacement(SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, GlassCrab::canStart)).sized(0.95f, 0.65f).eyeHeight(0.6f).clientTrackingRange(8));
    public static final EntityType<HollowSuit> HOLLOW_SUIT = mob("hollow_suit", FabricEntityType.Builder.<HollowSuit>createMob(HollowSuit::new, MobCategory.MONSTER,
            b -> b.defaultAttributes(HollowSuit::attributes).spawnPlacement(SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, HollowSuit::canStart)).sized(0.65f, 2).eyeHeight(1.75f).clientTrackingRange(8));

    public static final EntityType<CrabKing> CRAB_KING = mob("lunar_mech_crab_king", FabricEntityType.Builder.<CrabKing>createMob(CrabKing::new, MobCategory.MONSTER, b -> b.defaultAttributes(CrabKing::attributes))
            .sized(4.4f, 5).eyeHeight(5.6f).fireImmune().clientTrackingRange(10).updateInterval(1).noLootTable());
    public static final EntityType<DrillBolt> DRILL_BOLT = mob("drill_bolt", EntityType.Builder.<DrillBolt>of(DrillBolt::new, MobCategory.MISC).sized(0.6f, 0.6f).fireImmune().noLootTable().noSave().clientTrackingRange(8).updateInterval(1));

    private static <T extends Entity> EntityType<T> mob(String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, StellarIndustries.id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    private SIEntities() {
    }

    public static void init() {
    }
}
