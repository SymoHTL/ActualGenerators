package dev.symo.actualgenerators.registry;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.generator.CorrosionCellBlockEntity;
import dev.symo.actualgenerators.generator.EnchantmentCombustorBlockEntity;
import dev.symo.actualgenerators.generator.GeothermalTapBlockEntity;
import dev.symo.actualgenerators.generator.HydrostaticGeneratorBlockEntity;
import dev.symo.actualgenerators.generator.ImpactDynamoBlockEntity;
import dev.symo.actualgenerators.generator.PhotovoreBlockEntity;
import dev.symo.actualgenerators.generator.SpawnerSiphonBlockEntity;
import dev.symo.actualgenerators.generator.TeslaArrayBlockEntity;
import dev.symo.actualgenerators.hole.ContainmentCellBlockEntity;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.processing.ChemicalReactorBlockEntity;
import dev.symo.actualgenerators.processing.CrudeBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.DrillingRigBlockEntity;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.GrowthChamberBlockEntity;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.processing.RefineryBlockEntity;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.storage.CrateBlock;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import dev.symo.actualgenerators.storage.CrystalChargerBlockEntity;
import dev.symo.actualgenerators.storage.DepotBlockEntity;
import dev.symo.actualgenerators.storage.FluxRackBlock;
import dev.symo.actualgenerators.storage.FluxRackBlockEntity;
import dev.symo.actualgenerators.storage.FluxVaultBlockEntity;
import dev.symo.actualgenerators.storage.StoreAddOnBlockEntity;
import dev.symo.actualgenerators.storage.StratumTankBlockEntity;
import dev.symo.actualgenerators.storage.SurgeBankBlockEntity;
import dev.symo.actualgenerators.world.ArcPylonBlockEntity;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.HarvesterBlockEntity;
import dev.symo.actualgenerators.world.PumpBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Block entity registration.
 *
 * <p>Machines are registered through {@link #registerMachine} rather than directly, so that
 * every machine automatically gets its energy capability wired to its per-face configuration
 * without each one repeating the boilerplate.
 */
public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ActualGenerators.MODID);

    private static final List<Supplier<? extends BlockEntityType<? extends MachineBlockEntity>>> MACHINE_TYPES =
            new ArrayList<>();

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CorrosionCellBlockEntity>> CORROSION_CELL =
            registerMachine("corrosion_cell", CorrosionCellBlockEntity::new, ModBlocks.CORROSION_CELL);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HydrostaticGeneratorBlockEntity>>
            HYDROSTATIC_GENERATOR = registerMachine(
                    "hydrostatic_generator", HydrostaticGeneratorBlockEntity::new, ModBlocks.HYDROSTATIC_GENERATOR);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GeothermalTapBlockEntity>> GEOTHERMAL_TAP =
            registerMachine("geothermal_tap", GeothermalTapBlockEntity::new, ModBlocks.GEOTHERMAL_TAP);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PhotovoreBlockEntity>> PHOTOVORE =
            registerMachine("photovore", PhotovoreBlockEntity::new, ModBlocks.PHOTOVORE);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ImpactDynamoBlockEntity>> IMPACT_DYNAMO =
            registerMachine("impact_dynamo", ImpactDynamoBlockEntity::new, ModBlocks.IMPACT_DYNAMO);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SpawnerSiphonBlockEntity>> SPAWNER_SIPHON =
            registerMachine("spawner_siphon", SpawnerSiphonBlockEntity::new, ModBlocks.SPAWNER_SIPHON);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EnchantmentCombustorBlockEntity>>
            ENCHANTMENT_COMBUSTOR = registerMachine(
                    "enchantment_combustor", EnchantmentCombustorBlockEntity::new, ModBlocks.ENCHANTMENT_COMBUSTOR);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EnergyInjectorBlockEntity>>
            ENERGY_INJECTOR = registerMachine("energy_injector", EnergyInjectorBlockEntity::new,
            ModBlocks.ENERGY_INJECTOR);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SurgeBankBlockEntity>> SURGE_BANK =
            registerMachine("surge_bank", SurgeBankBlockEntity::new, ModBlocks.SURGE_BANK);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrystalChargerBlockEntity>>
            CRYSTAL_CHARGER = registerMachine(
                    "crystal_charger", CrystalChargerBlockEntity::new, ModBlocks.CRYSTAL_CHARGER);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ResonanceCrusherBlockEntity>>
            RESONANCE_CRUSHER = registerMachine(
                    "resonance_crusher", ResonanceCrusherBlockEntity::new, ModBlocks.RESONANCE_CRUSHER);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlockShifterBlockEntity>> BLOCK_SHIFTER =
            registerMachine("block_shifter", BlockShifterBlockEntity::new, ModBlocks.BLOCK_SHIFTER);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HarvesterBlockEntity>> HARVESTER =
            registerMachine("harvester", HarvesterBlockEntity::new, ModBlocks.HARVESTER);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PumpBlockEntity>> PUMP =
            registerMachine("pump", PumpBlockEntity::new, ModBlocks.PUMP);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ArcPylonBlockEntity>> ARC_PYLON =
            registerMachine("arc_pylon", ArcPylonBlockEntity::new, ModBlocks.ARC_PYLON);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrudeBlastFurnaceBlockEntity>>
            CRUDE_BLAST_FURNACE = registerMachine(
                    "crude_blast_furnace", CrudeBlastFurnaceBlockEntity::new, ModBlocks.CRUDE_BLAST_FURNACE);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ElectricBlastFurnaceBlockEntity>>
            ELECTRIC_BLAST_FURNACE = registerMachine(
                    "electric_blast_furnace", ElectricBlastFurnaceBlockEntity::new, ModBlocks.ELECTRIC_BLAST_FURNACE);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RefineryBlockEntity>>
            REFINERY = registerMachine("refinery", RefineryBlockEntity::new, ModBlocks.REFINERY);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChemicalReactorBlockEntity>>
            CHEMICAL_REACTOR = registerMachine("chemical_reactor", ChemicalReactorBlockEntity::new, ModBlocks.CHEMICAL_REACTOR);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GrowthChamberBlockEntity>>
            GROWTH_CHAMBER = registerMachine("growth_chamber", GrowthChamberBlockEntity::new, ModBlocks.GROWTH_CHAMBER);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DrillingRigBlockEntity>>
            DRILLING_RIG = registerMachine("drilling_rig", DrillingRigBlockEntity::new, ModBlocks.DRILLING_RIG);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ParticleColliderBlockEntity>>
            PARTICLE_COLLIDER = registerMachine("particle_collider", ParticleColliderBlockEntity::new, ModBlocks.PARTICLE_COLLIDER);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StratumTankBlockEntity>>
            STRATUM_TANK = registerMachine("stratum_tank", StratumTankBlockEntity::new, ModBlocks.STRATUM_TANK);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluxVaultBlockEntity>>
            FLUX_VAULT = registerMachine("flux_vault", FluxVaultBlockEntity::new, ModBlocks.FLUX_VAULT);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DepotBlockEntity>>
            DEPOT = registerMachine("depot", DepotBlockEntity::new, ModBlocks.DEPOT);

    /** What stands in a vault and in a Depot: no machine either, a rack holds crystals and a Crate items. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluxRackBlockEntity>> FLUX_RACK =
            BLOCK_ENTITIES.register(FluxRackBlock.SURFACE,
                    () -> BlockEntityType.Builder.of(FluxRackBlockEntity::new, ModBlocks.FLUX_RACK.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrateBlockEntity>> CRATE =
            BLOCK_ENTITIES.register(CrateBlock.SURFACE,
                    () -> BlockEntityType.Builder.of(CrateBlockEntity::new, ModBlocks.CRATE.get()).build(null));

    /** One type for the add-ons of a store, as for the hatches: the block says which. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StoreAddOnBlockEntity>> STORE_ADD_ON =
            BLOCK_ENTITIES.register("store_add_on",
                    () -> BlockEntityType.Builder.of(StoreAddOnBlockEntity::new,
                            ModBlocks.STORE_ADD_ONS.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    /** One type for every hatch: the block says what kind, the entity only remembers its controller. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TeslaArrayBlockEntity>>
            TESLA_ARRAY = registerMachine("tesla_array", TeslaArrayBlockEntity::new, ModBlocks.TESLA_ARRAY);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ContainmentCellBlockEntity>>
            CONTAINMENT_CELL = registerMachine("containment_cell", ContainmentCellBlockEntity::new, ModBlocks.CONTAINMENT_CELL);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HatchBlockEntity>> HATCH =
            BLOCK_ENTITIES.register("hatch",
                    () -> BlockEntityType.Builder.of(HatchBlockEntity::new,
                            Stream.concat(Stream.of(ModBlocks.REDSTONE_HATCH), ModBlocks.allHatches().stream())
                                    .map(DeferredBlock::get).toArray(Block[]::new))
                            .build(null));

    /**
     * The Logic Pad is not a machine: it has no buffer, no upgrades of the machine kind and no
     * tick, so it is registered plainly rather than through {@link #registerMachine}.
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LogicPadBlockEntity>> LOGIC_PAD =
            BLOCK_ENTITIES.register("logic_pad",
                    () -> BlockEntityType.Builder.of(LogicPadBlockEntity::new, ModBlocks.LOGIC_PAD.get()).build(null));

    private ModBlockEntities() {
    }

    /** Registers a machine block entity and remembers it for capability registration. */
    public static <T extends MachineBlockEntity> DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> registerMachine(
            String name,
            BlockEntityType.BlockEntitySupplier<T> factory,
            Supplier<? extends Block> block) {
        DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> holder = BLOCK_ENTITIES.register(
                name, () -> BlockEntityType.Builder.of(factory, block.get()).build(null));
        MACHINE_TYPES.add(holder);
        return holder;
    }

    public static void register(IEventBus modEventBus) {
        BLOCK_ENTITIES.register(modEventBus);
    }

    /** Exposes every machine's energy and inventory, filtered by each face's configured mode. */
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        for (Supplier<? extends BlockEntityType<? extends MachineBlockEntity>> type : MACHINE_TYPES) {
            registerMachineCapabilities(event, type.get());
        }
        // A pad is a door for whatever the block behind it pushes: no inventory, straight onto the network.
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, LOGIC_PAD.get(), LogicPadBlockEntity::passthroughForThings);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, LOGIC_PAD.get(), LogicPadBlockEntity::passthroughForThings);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, LOGIC_PAD.get(), LogicPadBlockEntity::passthrough);
        // A hatch is a machine: its own slots or tank through its faces, or for an energy hatch a
        // proxy for its controller's buffer that is right whether the box stands or not.
        registerMachineCapabilities(event, HATCH.get());
        // A Crate on its own is a drawer; inside a Depot it has no door.
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, CRATE.get(), (crate, side) -> crate.drawer());
    }

    private static <T extends MachineBlockEntity> void registerMachineCapabilities(RegisterCapabilitiesEvent event,
                                                                                   BlockEntityType<T> type) {
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                type,
                (machine, side) -> machine.energyForSide(side));
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                type,
                (machine, side) -> machine.fluidsForSide(side));
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                type,
                (machine, side) -> machine.itemsForSide(side));
    }
}
