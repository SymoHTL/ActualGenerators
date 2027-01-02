package dev.symo.actualgenerators.registry;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.OreMapItem;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.processing.ChunkOres;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Set;

public final class ModCreativeTabs {
    /** The custom model data that turns an Overclock Upgrade into the mod's icon: a look the tab can show without an item of its own. */
    public static final int ICON_LOOK = 1;

    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ActualGenerators.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = CREATIVE_MODE_TABS.register(
            "main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + ActualGenerators.MODID + ".main"))
                    .withTabsBefore(CreativeModeTabs.COMBAT)
                    .icon(ModCreativeTabs::icon)
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.CORROSION_CELL.get());
                        output.accept(ModItems.HYDROSTATIC_GENERATOR.get());
                        output.accept(ModItems.GEOTHERMAL_TAP.get());
                        output.accept(ModItems.CORIUM_BUCKET.get());
                        output.accept(ModItems.THERMAL_PROBE.get());
                        output.accept(ModItems.PHOTOVORE.get());
                        output.accept(ModItems.IMPACT_DYNAMO.get());
                        output.accept(ModItems.SPAWNER_SIPHON.get());
                        output.accept(ModItems.ENCHANTMENT_COMBUSTOR.get());
                        output.accept(ModItems.CRUDE_BLAST_FURNACE.get());
                        output.accept(ModItems.REFRACTORY_BRICKS.get());
                        output.accept(ModItems.ELECTRIC_BLAST_FURNACE.get());
                        output.accept(ModItems.COPPER_HEATING_COIL.get());
                        output.accept(ModItems.CONSTANTAN_HEATING_COIL.get());
                        output.accept(ModItems.REFINERY.get());
                        output.accept(ModItems.DISTILLATION_TRAY.get());
                        output.accept(ModItems.CHEMICAL_REACTOR.get());
                        output.accept(ModItems.REACTOR_GLASS.get());
                        output.accept(ModItems.GROWTH_CHAMBER.get());
                        output.accept(ModItems.PRESSURE_CASING.get());
                        output.accept(ModItems.DRILLING_RIG.get());
                        output.accept(ModItems.DERRICK_FRAME.get());
                        output.accept(ModItems.DRILL_PIPE.get());
                        output.accept(ModItems.PARTICLE_COLLIDER.get());
                        output.accept(ModItems.BEAM_MAGNET.get());
                        output.accept(ModItems.BEAM_TUBE.get());
                        output.accept(ModItems.DETECTOR.get());
                        output.accept(ModItems.COLLISION_TIMER.get());
                        output.accept(ModItems.ETHANOL_BUCKET.get());
                        output.accept(ModItems.ETHYLENE_BUCKET.get());
                        output.accept(ModItems.THERMAL_BRINE_BUCKET.get());
                        output.accept(ModItems.THERMAL_SLUDGE_BUCKET.get());
                        output.accept(ModItems.DRILLING_MUD_BUCKET.get());
                        output.accept(ModItems.LIQUID_EXPERIENCE_BUCKET.get());
                        output.accept(ModItems.TESLA_ARRAY.get());
                        output.accept(ModItems.MACHINE_CASING.get());
                        output.accept(ModItems.POLYMER_DECKING.get());
                        output.accept(ModItems.TESLA_COIL.get());
                        output.accept(ModItems.CAPACITANCE_CAGE.get());
                        output.accept(ModItems.GEOTHERMAL_CASING.get());
                        output.accept(ModItems.EXTREME_TEMPERATURE_CASING.get());
                        output.accept(ModItems.REDSTONE_HATCH.get());
                        for (var hatch : ModItems.allHatchItems()) {
                            output.accept(hatch.get());
                        }
                        output.accept(ModItems.RESONANCE_CRUSHER.get());
                        output.accept(ModItems.MAGNET_COIL.get());
                        output.accept(ModItems.BLOCK_SHIFTER.get());
                        output.accept(ModItems.HARVESTER.get());
                        output.accept(ModItems.PUMP.get());
                        output.accept(ModItems.ARC_PYLON.get());
                        output.accept(ModItems.ENERGY_INJECTOR.get());
                        output.accept(ModItems.SURGE_BANK.get());
                        output.accept(ModItems.FLUX_VAULT.get());
                        output.accept(ModItems.FLUX_RACK.get());
                        output.accept(ModItems.STRATUM_TANK.get());
                        output.accept(ModItems.DEPOT.get());
                        output.accept(ModItems.CRATE.get());
                        output.accept(ModItems.FLUX_GLASS.get());
                        ModItems.STORAGE_RINGS.values().forEach(ring -> output.accept(ring.get()));
                        ModItems.STORE_ADD_ONS.values().forEach(addOn -> output.accept(addOn.get()));
                        output.accept(ModItems.CRYSTAL_CHARGER.get());
                        for (var crystal : ModItems.fluxCrystals()) {
                            output.accept(crystal.get());
                        }
                        output.accept(ModItems.FLUX_COUPLER.get());
                        for (var gear : ModItems.gear()) {
                            output.accept(gear.get());
                        }
                        for (GearModule module : GearModule.values()) {
                            output.accept(ModItems.gearModule(module).get());
                        }
                        output.accept(ModItems.IRON_DUST.get());
                        output.accept(ModItems.COAL_DUST.get());
                        output.accept(ModItems.CALCITE_DUST.get());
                        output.accept(ModItems.CALCITE_BLEND.get());
                        output.accept(ModItems.STEEL_INGOT.get());
                        output.accept(ModItems.SILICON.get());
                        output.accept(ModItems.POLYMER.get());
                        output.accept(ModItems.LITHIUM_CARBONATE.get());
                        output.accept(ModItems.CIRCUIT_BOARD.get());
                        output.accept(ModItems.CONSTANTAN_INGOT.get());
                        output.accept(ModItems.SCINTILLATOR_CRYSTAL.get());
                        output.accept(ModItems.DARMSTADTIUM_INGOT.get());
                        output.accept(ModItems.DARMSTADTIUM_NUGGET.get());
                        output.accept(ModItems.DARMSTADTIUM_BLOCK.get());
                        output.accept(ModItems.COMPRESSED_DIAMOND.get());
                        output.accept(ModItems.DOUBLE_COMPRESSED_DIAMOND.get());
                        output.accept(ModItems.TRIPLE_COMPRESSED_DIAMOND.get());
                        output.accept(ModItems.LONSDALEITE.get());
                        output.accept(ModItems.LONSDALEITE_NUGGET.get());
                        output.accept(ModItems.LONSDALEITE_BLOCK.get());
                        output.accept(ModItems.QUARK_GLUE.get());
                        output.accept(ModItems.CONTAINMENT_PROJECTOR.get());
                        output.accept(ModItems.CONTAINMENT_BASE.get());
                        output.accept(ModItems.CONTAINMENT_CELL.get());
                        output.accept(ModItems.SLINGSHOT.get());
                        output.accept(ModItems.COMPOUND_PEBBLE.get());
                        output.accept(ModItems.EXOTIC_MATTER.get());
                        output.accept(ModItems.MAGNET.get());
                        output.accept(ModItems.HAMMER.get());
                        output.accept(ModItems.WRENCH.get());
                        output.accept(ModItems.COPPER_DUST.get());
                        output.accept(ModItems.GOLD_DUST.get());
                        for (var ore : ModOres.everything()) {
                            output.accept(ore);
                        }
                        output.accept(ModItems.LOGIC_PAD.get());
                        output.accept(ModItems.LINK_RANGE_UPGRADE.get());
                        output.accept(ModItems.UNBOUND_LINK_CARD.get());
                        output.accept(ModItems.FILTER.get());
                        output.accept(ModItems.LINKING_TOOL.get());
                        output.accept(ModItems.CONFIG_CARD.get());
                        output.accept(ModItems.ENERGY_UPGRADE.get());
                        output.accept(ModItems.SPEED_UPGRADE.get());
                        output.accept(ModItems.OVERCLOCK_UPGRADE.get());
                        output.accept(ModItems.STACK_UPGRADE.get());
                        output.accept(ModItems.IRON_TIER_UPGRADE.get());
                        output.accept(ModItems.GOLD_TIER_UPGRADE.get());
                        output.accept(ModItems.DIAMOND_TIER_UPGRADE.get());
                        output.accept(ModItems.NETHERITE_TIER_UPGRADE.get());
                        output.accept(ModItems.ULTIMATE_TIER_UPGRADE.get());
                    })
                    .build());

    private ModCreativeTabs() {
    }

    private static ItemStack icon() {
        ItemStack icon = ModItems.OVERCLOCK_UPGRADE.toStack();
        icon.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(ICON_LOOK));
        return icon;
    }

    /**
     * A map for each ore the world's recipes bring up, after the rig's own blocks. In a tab without the Drill Pipe (a pack or
     * another mod may take anything out of it) they go to the end: the event throws for a neighbor that is not there, and
     * for a map that is there already, and that closed the game of whoever opened the creative inventory.
     */
    public static void addOreMaps(BuildCreativeModeTabContentsEvent event, RecipeManager recipes) {
        ItemStack before = ModItems.DRILL_PIPE.toStack();
        for (Item ore : ChunkOres.all(recipes)) {
            ItemStack map = OreMapItem.of(ore);
            put(event, event.getParentEntries(), before, map, CreativeModeTab.TabVisibility.PARENT_TAB_ONLY);
            put(event, event.getSearchEntries(), before, map, CreativeModeTab.TabVisibility.SEARCH_TAB_ONLY);
            before = map;
        }
    }

    private static void put(BuildCreativeModeTabContentsEvent event, Set<ItemStack> there, ItemStack before, ItemStack map,
                            CreativeModeTab.TabVisibility list) {
        if (there.contains(map)) {
            return;
        }
        if (there.contains(before)) {
            event.insertAfter(before, map, list);
        } else {
            event.accept(map, list);
        }
    }

    public static void register(IEventBus modEventBus) {
        CREATIVE_MODE_TABS.register(modEventBus);
    }
}
