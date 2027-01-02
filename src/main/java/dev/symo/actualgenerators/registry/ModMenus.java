package dev.symo.actualgenerators.registry;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.menu.ArcPylonMenu;
import dev.symo.actualgenerators.menu.BlockShifterMenu;
import dev.symo.actualgenerators.menu.ChemicalPlantMenu;
import dev.symo.actualgenerators.menu.ContainmentCellMenu;
import dev.symo.actualgenerators.menu.CompressionAddOnMenu;
import dev.symo.actualgenerators.menu.CorrosionCellMenu;
import dev.symo.actualgenerators.menu.CraftingAddOnMenu;
import dev.symo.actualgenerators.menu.CrudeBlastFurnaceMenu;
import dev.symo.actualgenerators.menu.CrystalChargerMenu;
import dev.symo.actualgenerators.menu.DepotMenu;
import dev.symo.actualgenerators.menu.ElectricBlastFurnaceMenu;
import dev.symo.actualgenerators.menu.DrillingRigMenu;
import dev.symo.actualgenerators.menu.EnchantmentCombustorMenu;
import dev.symo.actualgenerators.menu.EnergyInjectorMenu;
import dev.symo.actualgenerators.menu.FilterMenu;
import dev.symo.actualgenerators.menu.FluxCouplerMenu;
import dev.symo.actualgenerators.menu.FluxVaultMenu;
import dev.symo.actualgenerators.menu.GearMenu;
import dev.symo.actualgenerators.menu.GeothermalTapMenu;
import dev.symo.actualgenerators.menu.HarvesterMenu;
import dev.symo.actualgenerators.menu.HatchMenu;
import dev.symo.actualgenerators.menu.HydrostaticGeneratorMenu;
import dev.symo.actualgenerators.menu.ImpactDynamoMenu;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.MachineCardMenu;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu;
import dev.symo.actualgenerators.menu.NetworkPickerMenu;
import dev.symo.actualgenerators.menu.PadAreaMenu;
import dev.symo.actualgenerators.menu.ParticleColliderMenu;
import dev.symo.actualgenerators.menu.PhotovoreMenu;
import dev.symo.actualgenerators.menu.PumpMenu;
import dev.symo.actualgenerators.menu.RedstoneHatchMenu;
import dev.symo.actualgenerators.menu.ResonanceCrusherMenu;
import dev.symo.actualgenerators.menu.SpawnerSiphonMenu;
import dev.symo.actualgenerators.menu.StatisticsMenu;
import dev.symo.actualgenerators.menu.StratumTankMenu;
import dev.symo.actualgenerators.menu.SurgeBankMenu;
import dev.symo.actualgenerators.menu.TeslaArrayMenu;
import dev.symo.actualgenerators.menu.VoidAddOnMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, ActualGenerators.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<CorrosionCellMenu>> CORROSION_CELL =
            MENUS.register("corrosion_cell", () -> IMenuTypeExtension.create(CorrosionCellMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<HydrostaticGeneratorMenu>> HYDROSTATIC_GENERATOR =
            MENUS.register("hydrostatic_generator", () -> IMenuTypeExtension.create(HydrostaticGeneratorMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<GeothermalTapMenu>> GEOTHERMAL_TAP =
            MENUS.register("geothermal_tap", () -> IMenuTypeExtension.create(GeothermalTapMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<ContainmentCellMenu>> CONTAINMENT_CELL =
            MENUS.register("containment_cell", () -> IMenuTypeExtension.create(ContainmentCellMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<RedstoneHatchMenu>> REDSTONE_HATCH =
            MENUS.register("redstone_hatch", () -> IMenuTypeExtension.create(RedstoneHatchMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<HatchMenu>> HATCH =
            MENUS.register("hatch", () -> IMenuTypeExtension.create(HatchMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<PhotovoreMenu>> PHOTOVORE =
            MENUS.register("photovore", () -> IMenuTypeExtension.create(PhotovoreMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<ImpactDynamoMenu>> IMPACT_DYNAMO =
            MENUS.register("impact_dynamo", () -> IMenuTypeExtension.create(ImpactDynamoMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<SpawnerSiphonMenu>> SPAWNER_SIPHON =
            MENUS.register("spawner_siphon", () -> IMenuTypeExtension.create(SpawnerSiphonMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<EnchantmentCombustorMenu>> ENCHANTMENT_COMBUSTOR =
            MENUS.register("enchantment_combustor", () -> IMenuTypeExtension.create(EnchantmentCombustorMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<TeslaArrayMenu>> TESLA_ARRAY =
            MENUS.register("tesla_array", () -> IMenuTypeExtension.create(TeslaArrayMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<CrudeBlastFurnaceMenu>> CRUDE_BLAST_FURNACE =
            MENUS.register("crude_blast_furnace", () -> IMenuTypeExtension.create(CrudeBlastFurnaceMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<ElectricBlastFurnaceMenu>> ELECTRIC_BLAST_FURNACE =
            MENUS.register("electric_blast_furnace", () -> IMenuTypeExtension.create(ElectricBlastFurnaceMenu::new));

    /** One window for all five: the type says which machine it is. */
    public static final DeferredHolder<MenuType<?>, MenuType<ChemicalPlantMenu>> REFINERY =
            MENUS.register("refinery", () -> IMenuTypeExtension.create(
                    (id, inventory, data) -> new ChemicalPlantMenu(ModMenus.REFINERY.get(), id, inventory, data)));

    public static final DeferredHolder<MenuType<?>, MenuType<ChemicalPlantMenu>> CHEMICAL_REACTOR =
            MENUS.register("chemical_reactor", () -> IMenuTypeExtension.create(
                    (id, inventory, data) -> new ChemicalPlantMenu(ModMenus.CHEMICAL_REACTOR.get(), id, inventory, data)));

    public static final DeferredHolder<MenuType<?>, MenuType<ChemicalPlantMenu>> GROWTH_CHAMBER =
            MENUS.register("growth_chamber", () -> IMenuTypeExtension.create(
                    (id, inventory, data) -> new ChemicalPlantMenu(ModMenus.GROWTH_CHAMBER.get(), id, inventory, data)));

    public static final DeferredHolder<MenuType<?>, MenuType<DrillingRigMenu>> DRILLING_RIG =
            MENUS.register("drilling_rig", () -> IMenuTypeExtension.create(DrillingRigMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<ParticleColliderMenu>> PARTICLE_COLLIDER =
            MENUS.register("particle_collider", () -> IMenuTypeExtension.create(ParticleColliderMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<StratumTankMenu>> STRATUM_TANK =
            MENUS.register("stratum_tank", () -> IMenuTypeExtension.create(StratumTankMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<FluxVaultMenu>> FLUX_VAULT =
            MENUS.register("flux_vault", () -> IMenuTypeExtension.create(FluxVaultMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<DepotMenu>> DEPOT =
            MENUS.register("depot", () -> IMenuTypeExtension.create(DepotMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<CompressionAddOnMenu>> COMPRESSION_ADD_ON =
            MENUS.register("compression_add_on", () -> IMenuTypeExtension.create(CompressionAddOnMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<VoidAddOnMenu>> VOID_ADD_ON =
            MENUS.register("void_add_on", () -> IMenuTypeExtension.create(VoidAddOnMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<CraftingAddOnMenu>> CRAFTING_ADD_ON =
            MENUS.register("crafting_add_on", () -> IMenuTypeExtension.create(CraftingAddOnMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<EnergyInjectorMenu>> ENERGY_INJECTOR =
            MENUS.register("energy_injector",
                    () -> IMenuTypeExtension.create(EnergyInjectorMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<SurgeBankMenu>> SURGE_BANK =
            MENUS.register("surge_bank", () -> IMenuTypeExtension.create(SurgeBankMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<CrystalChargerMenu>> CRYSTAL_CHARGER =
            MENUS.register("crystal_charger", () -> IMenuTypeExtension.create(CrystalChargerMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<FluxCouplerMenu>> FLUX_COUPLER =
            MENUS.register("flux_coupler", () -> IMenuTypeExtension.create(FluxCouplerMenu::new));

    /** The window of every tool that lives off a Flux Crystal, and of each piece of the Arc Suit. */
    public static final DeferredHolder<MenuType<?>, MenuType<GearMenu>> GEAR =
            MENUS.register("gear", () -> IMenuTypeExtension.create(GearMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<ResonanceCrusherMenu>> RESONANCE_CRUSHER =
            MENUS.register("resonance_crusher", () -> IMenuTypeExtension.create(ResonanceCrusherMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<BlockShifterMenu>> BLOCK_SHIFTER =
            MENUS.register("block_shifter", () -> IMenuTypeExtension.create(BlockShifterMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<HarvesterMenu>> HARVESTER =
            MENUS.register("harvester", () -> IMenuTypeExtension.create(HarvesterMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<PumpMenu>> PUMP =
            MENUS.register("pump", () -> IMenuTypeExtension.create(PumpMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<ArcPylonMenu>> ARC_PYLON =
            MENUS.register("arc_pylon", () -> IMenuTypeExtension.create(ArcPylonMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<LogicPadMenu>> LOGIC_PAD =
            MENUS.register("logic_pad", () -> IMenuTypeExtension.create(LogicPadMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<FilterMenu>> FILTER =
            MENUS.register("filter", () -> IMenuTypeExtension.create(FilterMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<PadAreaMenu>> PAD_AREA =
            MENUS.register("pad_area", () -> IMenuTypeExtension.create(PadAreaMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<MachineCardMenu>> MACHINE_CARD =
            MENUS.register("machine_card", () -> IMenuTypeExtension.create(MachineCardMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<NetworkPickerMenu>> NETWORK_PICKER =
            MENUS.register("network_picker", () -> IMenuTypeExtension.create(NetworkPickerMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<NetworkOverviewMenu>> NETWORK_OVERVIEW =
            MENUS.register("network_overview", () -> IMenuTypeExtension.create(NetworkOverviewMenu::new));

    /** One window for every source: a network, an Energy Injector, the three stores. */
    public static final DeferredHolder<MenuType<?>, MenuType<StatisticsMenu>> STATISTICS =
            MENUS.register("statistics", () -> IMenuTypeExtension.create(StatisticsMenu::new));

    private ModMenus() {
    }

    public static void register(IEventBus modEventBus) {
        MENUS.register(modEventBus);
    }
}
