package dev.symo.actualgenerators.datagen;

import net.neoforged.neoforge.client.model.generators.loaders.DynamicFluidContainerModelBuilder;
import net.minecraft.resources.ResourceLocation;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModOres;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public class ModItemModelProvider extends ItemModelProvider {

    public ModItemModelProvider(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, ActualGenerators.MODID, existingFileHelper);
    }

    @Override
    protected void registerModels() {
        basicItem(ModItems.ENERGY_UPGRADE.get());
        basicItem(ModItems.SPEED_UPGRADE.get());
        basicItem(ModItems.OVERCLOCK_UPGRADE.get());
        basicItem(ModItems.STACK_UPGRADE.get());
        basicItem(ModItems.IRON_TIER_UPGRADE.get());
        basicItem(ModItems.GOLD_TIER_UPGRADE.get());
        basicItem(ModItems.DIAMOND_TIER_UPGRADE.get());
        basicItem(ModItems.NETHERITE_TIER_UPGRADE.get());
        basicItem(ModItems.ULTIMATE_TIER_UPGRADE.get());
        basicItem(ModItems.THERMAL_PROBE.get());
        basicItem(ModItems.COAL_DUST.get());
        basicItem(ModItems.CALCITE_DUST.get());
        basicItem(ModItems.CALCITE_BLEND.get());
        basicItem(ModItems.STEEL_INGOT.get());
        basicItem(ModItems.SILICON.get());
        basicItem(ModItems.POLYMER.get());
        basicItem(ModItems.LITHIUM_CARBONATE.get());
        basicItem(ModItems.CIRCUIT_BOARD.get());
        basicItem(ModItems.CONSTANTAN_INGOT.get());
        basicItem(ModItems.MAGNET.get());
        basicItem(ModItems.HAMMER.get());
        basicItem(ModItems.WRENCH.get());
        basicItem(ModItems.IRON_DUST.get());
        basicItem(ModItems.COPPER_DUST.get());
        basicItem(ModItems.GOLD_DUST.get());
        basicItem(ModItems.LINKING_TOOL.get());
        basicItem(ModItems.FILTER.get());
        basicItem(ModItems.CONFIG_CARD.get());
        for (var crystal : ModItems.fluxCrystals()) {
            basicItem(crystal.get());
        }
        basicItem(ModItems.FLUX_COUPLER.get());
        basicItem(ModItems.LINK_RANGE_UPGRADE.get());
        basicItem(ModItems.UNBOUND_LINK_CARD.get());
        for (ModOres.Metal metal : ModOres.METALS) {
            basicItem(metal.raw().get());
            basicItem(metal.dust().get());
            basicItem(metal.ingot().get());
        }
        basicItem(ModOres.SALT.get());
        // The bucket draws its fluid through NeoForge's model: the vanilla bucket shape, the corium's sprite inside.
        withExistingParent("corium_bucket", ResourceLocation.fromNamespaceAndPath("neoforge", "item/bucket"))
                .customLoader(DynamicFluidContainerModelBuilder::begin)
                .fluid(ModFluids.CORIUM.get())
                .end();
        // The chemicals are water in their own colour: the tint is the fluid's, through the bucket's colour handler.
        for (ModFluids.Chemical chemical : ModFluids.CHEMICALS) {
            withExistingParent(chemical.name() + "_bucket", ResourceLocation.fromNamespaceAndPath("neoforge", "item/bucket"))
                    .customLoader(DynamicFluidContainerModelBuilder::begin)
                    .fluid(chemical.source().get())
                    .applyTint(true)
                    .end();
        }
    }
}
