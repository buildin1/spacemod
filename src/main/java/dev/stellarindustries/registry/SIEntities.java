package dev.stellarindustries.registry;

import dev.stellarindustries.StellarIndustries;
import dev.stellarindustries.flight.CarrierEntity;
import dev.stellarindustries.flight.RocketEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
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

    private SIEntities() {
    }

    public static void init() {
    }
}
