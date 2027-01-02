package dev.symo.actualgenerators.registry;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.hole.BlackHoleEntity;
import dev.symo.actualgenerators.hole.ShotPebble;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What of ours is in the world and is no block. */
public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, ActualGenerators.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<BlackHoleEntity>> BLACK_HOLE = ENTITY_TYPES.register("black_hole",
            () -> EntityType.Builder.<BlackHoleEntity>of(BlackHoleEntity::new, MobCategory.MISC)
                    .sized(1, 1)
                    .fireImmune()
                    .clientTrackingRange(16)
                    .updateInterval(20)
                    .setShouldReceiveVelocityUpdates(false)
                    .build("black_hole"));

    /** Moved by both sides alike, so a word about where it is comes seldom: each would be a jerk. */
    public static final DeferredHolder<EntityType<?>, EntityType<ShotPebble>> SHOT_PEBBLE = ENTITY_TYPES.register("shot_pebble",
            () -> EntityType.Builder.<ShotPebble>of(ShotPebble::new, MobCategory.MISC)
                    .sized(0.125F, 0.125F)
                    .clientTrackingRange(6)
                    .updateInterval(10)
                    .build("shot_pebble"));

    private ModEntities() {
    }

    public static void register(IEventBus modEventBus) {
        ENTITY_TYPES.register(modEventBus);
    }
}
