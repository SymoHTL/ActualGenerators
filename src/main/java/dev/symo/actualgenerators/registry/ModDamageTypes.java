package dev.symo.actualgenerators.registry;

import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;

/** What kills somebody in this mod and nowhere else. Written out as data by {@code ./gradlew runData}. */
public final class ModDamageTypes {
    public static final ResourceKey<DamageType> BLACK_HOLE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "black_hole"));

    private ModDamageTypes() {
    }

    /** The death message is {@code death.attack.actualgenerators.black_hole}. */
    public static void all(BootstrapContext<DamageType> context) {
        context.register(BLACK_HOLE, new DamageType(ActualGenerators.MODID + ".black_hole", 0.1F));
    }
}
