package dev.symo.actualgenerators.registry;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.generator.CoriumBlock;
import dev.symo.actualgenerators.generator.CorrosionCellBlock;
import dev.symo.actualgenerators.generator.EnchantmentCombustorBlock;
import dev.symo.actualgenerators.generator.GeothermalTapBlock;
import dev.symo.actualgenerators.generator.HydrostaticGeneratorBlock;
import dev.symo.actualgenerators.generator.ImpactDynamoBlock;
import dev.symo.actualgenerators.generator.PhotovoreBlock;
import dev.symo.actualgenerators.generator.SpawnerSiphonBlock;
import dev.symo.actualgenerators.generator.TeslaArrayBlock;
import dev.symo.actualgenerators.hole.ContainmentBaseBlock;
import dev.symo.actualgenerators.hole.ContainmentCellBlock;
import dev.symo.actualgenerators.hole.ContainmentFieldBlock;
import dev.symo.actualgenerators.hole.ContainmentProjectorBlock;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlock;
import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.multiblock.AddOnBlock;
import dev.symo.actualgenerators.machine.multiblock.DrillPipeBlock;
import dev.symo.actualgenerators.machine.multiblock.FluxGlassBlock;
import dev.symo.actualgenerators.machine.multiblock.HatchBlock;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.LatticeBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;
import dev.symo.actualgenerators.machine.multiblock.RingCasingBlock;
import dev.symo.actualgenerators.processing.ChemicalReactorBlock;
import dev.symo.actualgenerators.processing.CrudeBlastFurnaceBlock;
import dev.symo.actualgenerators.processing.DrillingRigBlock;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlock;
import dev.symo.actualgenerators.processing.GrowthChamberBlock;
import dev.symo.actualgenerators.processing.HeatingCoilBlock;
import dev.symo.actualgenerators.processing.ParticleColliderBlock;
import dev.symo.actualgenerators.processing.RefineryBlock;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlock;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.storage.CrateBlock;
import dev.symo.actualgenerators.storage.CrystalChargerBlock;
import dev.symo.actualgenerators.storage.DepotBlock;
import dev.symo.actualgenerators.storage.FluxRackBlock;
import dev.symo.actualgenerators.storage.FluxVaultBlock;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StorageRingBlock;
import dev.symo.actualgenerators.storage.StoreAddOn;
import dev.symo.actualgenerators.storage.StoreAddOnBlock;
import dev.symo.actualgenerators.storage.StratumTankBlock;
import dev.symo.actualgenerators.storage.SurgeBankBlock;
import dev.symo.actualgenerators.world.ArcPylonBlock;
import dev.symo.actualgenerators.world.BlockShifterBlock;
import dev.symo.actualgenerators.world.HarvesterBlock;
import dev.symo.actualgenerators.world.PumpBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.DeferredSoundType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ActualGenerators.MODID);

    /** Oxidises copper for FE. */
    public static final DeferredBlock<CorrosionCellBlock> CORROSION_CELL = BLOCKS.registerBlock(
            "corrosion_cell",
            CorrosionCellBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(3.5F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.COPPER));

    /** Turns the pressure of a flooded shaft into FE. */
    public static final DeferredBlock<HydrostaticGeneratorBlock> HYDROSTATIC_GENERATOR = BLOCKS.registerBlock(
            "hydrostatic_generator",
            HydrostaticGeneratorBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLUE)
                    .strength(3.5F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    /** The wellhead on a plate of Geothermal Casing over the heat pocket under its chunk; leaves Corium behind. */
    public static final DeferredBlock<GeothermalTapBlock> GEOTHERMAL_TAP = BLOCKS.registerBlock(
            "geothermal_tap",
            GeothermalTapBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(3.5F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    /** The Refinery's and the Reactor's fluids in the world, poured from their buckets; none makes new sources. */
    public static final DeferredBlock<LiquidBlock> ETHANOL = chemical(ModFluids.ETHANOL, MapColor.SAND);
    public static final DeferredBlock<LiquidBlock> ETHYLENE = chemical(ModFluids.ETHYLENE, MapColor.ICE);
    public static final DeferredBlock<LiquidBlock> THERMAL_BRINE = chemical(ModFluids.THERMAL_BRINE, MapColor.TERRACOTTA_BROWN);
    public static final DeferredBlock<LiquidBlock> THERMAL_SLUDGE = chemical(ModFluids.THERMAL_SLUDGE, MapColor.COLOR_BLACK);
    public static final DeferredBlock<LiquidBlock> DRILLING_MUD = chemical(ModFluids.DRILLING_MUD, MapColor.CLAY);
    public static final DeferredBlock<LiquidBlock> LIQUID_EXPERIENCE = chemical(ModFluids.LIQUID_EXPERIENCE, MapColor.COLOR_LIGHT_GREEN);

    private static DeferredBlock<LiquidBlock> chemical(ModFluids.Chemical chemical, MapColor colour) {
        return BLOCKS.registerBlock(chemical.name(),
                properties -> new LiquidBlock(chemical.source().get(), properties),
                BlockBehaviour.Properties.of()
                        .mapColor(colour)
                        .replaceable()
                        .noCollission()
                        .strength(100.0F)
                        .pushReaction(PushReaction.DESTROY)
                        .noLootTable()
                        .liquid()
                        .sound(SoundType.EMPTY));
    }

    /**
     * Corium in the world: lava that never spreads its source, with the furnace as its only use,
     * and ten times lava's burn for what stands in it ({@link CoriumBlock}).
     */
    public static final DeferredBlock<LiquidBlock> CORIUM = BLOCKS.registerBlock(
            "corium",
            properties -> new CoriumBlock(ModFluids.CORIUM.get(), properties),
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .replaceable()
                    .noCollission()
                    .randomTicks()
                    .strength(100.0F)
                    .lightLevel(state -> 12)
                    .pushReaction(PushReaction.DESTROY)
                    .noLootTable()
                    .liquid()
                    .sound(SoundType.EMPTY));

    /** Eats the lighting around it. */
    public static final DeferredBlock<PhotovoreBlock> PHOTOVORE = BLOCKS.registerBlock(
            "photovore",
            PhotovoreBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GREEN)
                    .strength(2.5F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    /** Catches falling blocks and keeps both the impact and the block. */
    public static final DeferredBlock<ImpactDynamoBlock> IMPACT_DYNAMO = BLOCKS.registerBlock(
            "impact_dynamo",
            ImpactDynamoBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BROWN)
                    .strength(3.5F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.ANVIL));

    /** Holds a mob spawner shut and banks what it would have spawned. */
    public static final DeferredBlock<SpawnerSiphonBlock> SPAWNER_SIPHON = BLOCKS.registerBlock(
            "spawner_siphon",
            SpawnerSiphonBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .strength(4.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    /** Burns the enchantments off gear and hands the gear back. */
    public static final DeferredBlock<EnchantmentCombustorBlock> ENCHANTMENT_COMBUSTOR = BLOCKS.registerBlock(
            "enchantment_combustor",
            EnchantmentCombustorBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_MAGENTA)
                    .strength(3.5F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    /** Holds a very large charge, hands it back very fast, and bleeds it if left alone. */
    public static final DeferredBlock<SurgeBankBlock> SURGE_BANK = BLOCKS.registerBlock(
            "surge_bank",
            SurgeBankBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_CYAN)
                    .strength(4.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    /** Charges and discharges flux crystals a whole stack at a time. */
    public static final DeferredBlock<CrystalChargerBlock> CRYSTAL_CHARGER = BLOCKS.registerBlock(
            "crystal_charger",
            CrystalChargerBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_BLUE)
                    .strength(3.5F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    /** Breaks, sets or changes the blocks of the area in front of it. */
    public static final DeferredBlock<BlockShifterBlock> BLOCK_SHIFTER = BLOCKS.registerBlock(
            "block_shifter", BlockShifterBlock::new, worldMachine(MapColor.COLOR_LIGHT_BLUE));

    /** Cuts what is ripe in its area and plants it again. */
    public static final DeferredBlock<HarvesterBlock> HARVESTER = BLOCKS.registerBlock(
            "harvester", HarvesterBlock::new, worldMachine(MapColor.COLOR_GREEN));

    /** Draws from a pool that does not run dry, or takes the pool away. */
    public static final DeferredBlock<PumpBlock> PUMP = BLOCKS.registerBlock(
            "pump", PumpBlock::new, worldMachine(MapColor.COLOR_BLUE));

    /** Two blocks tall; throws arcs at the mobs in its area. */
    public static final DeferredBlock<ArcPylonBlock> ARC_PYLON = BLOCKS.registerBlock(
            "arc_pylon", ArcPylonBlock::new, worldMachine(MapColor.COLOR_ORANGE).noOcclusion().pushReaction(PushReaction.BLOCK));

    private static BlockBehaviour.Properties worldMachine(MapColor colour) {
        return BlockBehaviour.Properties.of()
                .mapColor(colour)
                .strength(3.5F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.METAL);
    }

    /** Shakes ore apart at the frequency it rings at, once it has worked out what that is: the controller of a tuning fork. */
    public static final DeferredBlock<ResonanceCrusherBlock> RESONANCE_CRUSHER = BLOCKS.registerBlock(
            "resonance_crusher",
            ResonanceCrusherBlock::new,
            shell());

    /** One end of a wireless network, stuck flat to the face of whatever it moves things for. */
    public static final DeferredBlock<LogicPadBlock> LOGIC_PAD = BLOCKS.registerBlock(
            "logic_pad",
            LogicPadBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_BLUE)
                    .strength(1.5F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .pushReaction(PushReaction.DESTROY));

    /** What pays for a wireless network: link one on, keep it fed, and the pads work. */
    public static final DeferredBlock<EnergyInjectorBlock> ENERGY_INJECTOR = BLOCKS.registerBlock(
            "energy_injector",
            EnergyInjectorBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_BLUE)
                    .strength(3.5F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    // ---------------------------------------------------------------- materials, nine in a block

    public static final DeferredBlock<Block> DARMSTADTIUM_BLOCK = BLOCKS.registerSimpleBlock("darmstadtium_block",
            packed(MapColor.METAL, NoteBlockInstrument.IRON_XYLOPHONE));

    /** Nine blocks of diamond in one, and nine of those, and nine of those: what Lonsdaleite grows out of. */
    public static final DeferredBlock<Block> COMPRESSED_DIAMOND = BLOCKS.registerSimpleBlock("compressed_diamond",
            packed(MapColor.DIAMOND, NoteBlockInstrument.BASEDRUM));
    public static final DeferredBlock<Block> DOUBLE_COMPRESSED_DIAMOND = BLOCKS.registerSimpleBlock("double_compressed_diamond",
            packed(MapColor.DIAMOND, NoteBlockInstrument.BASEDRUM));
    public static final DeferredBlock<Block> TRIPLE_COMPRESSED_DIAMOND = BLOCKS.registerSimpleBlock("triple_compressed_diamond",
            packed(MapColor.DIAMOND, NoteBlockInstrument.BASEDRUM));

    public static final DeferredBlock<Block> LONSDALEITE_BLOCK = BLOCKS.registerSimpleBlock("lonsdaleite_block",
            packed(MapColor.SAND, NoteBlockInstrument.BASEDRUM));

    /** Every block above, in the order the creative tab shows them. */
    public static List<DeferredBlock<Block>> packedMaterials() {
        return List.of(DARMSTADTIUM_BLOCK, COMPRESSED_DIAMOND, DOUBLE_COMPRESSED_DIAMOND, TRIPLE_COMPRESSED_DIAMOND, LONSDALEITE_BLOCK);
    }

    /** As the game's own block of diamond or of iron. */
    private static BlockBehaviour.Properties packed(MapColor colour, NoteBlockInstrument instrument) {
        return BlockBehaviour.Properties.of()
                .mapColor(colour)
                .instrument(instrument)
                .requiresCorrectToolForDrops()
                .strength(5.0F, 6.0F)
                .sound(SoundType.METAL);
    }

    // ---------------------------------------------------------------- multiblocks

    /** The wall block of every multiblock. No block entity, no tick. */
    public static final DeferredBlock<MultiblockCasingBlock> MACHINE_CASING = BLOCKS.registerBlock(
            "machine_casing",
            properties -> new MultiblockCasingBlock(properties, "machine_casing"),
            shell());

    /** The plate under a Geothermal Fissure Tap: the bore, laid on the ground. Same block, different look. */
    public static final DeferredBlock<RingCasingBlock> GEOTHERMAL_CASING = BLOCKS.registerBlock(
            "geothermal_casing",
            RingCasingBlock::new,
            shell());

    /**
     * The wall of the Drilling Rig and the Particle Collider: the fourth tier of the cost ladder, made
     * out of Geothermal Casing. Its own surface, so a hatch let into it is rimmed with its plate.
     */
    public static final DeferredBlock<MultiblockCasingBlock> EXTREME_TEMPERATURE_CASING = BLOCKS.registerBlock(
            "extreme_temperature_casing",
            properties -> new MultiblockCasingBlock(properties, "extreme_temperature_casing"),
            shell());

    /** In the wall of a Particle Collider: sets the speed the particles collide at by what lies in the input hatches. */
    public static final DeferredBlock<AddOnBlock> COLLISION_TIMER = BLOCKS.registerBlock(
            "collision_timer",
            AddOnBlock::new,
            shell());

    /** A redstone signal for the controller, read where the hatch is. */
    public static final DeferredBlock<HatchBlock> REDSTONE_HATCH = BLOCKS.registerBlock(
            "redstone_hatch",
            properties -> new HatchBlock(HatchKind.REDSTONE, properties),
            shell());

    /**
     * Every item, energy and fluid hatch, by kind, direction and grade. A hatch goes one way --
     * an input hatch's faces let things in, an output hatch's out -- so a wall of hatches shows
     * from across the room which is input and which is output, and the two are crafted into each
     * other. A graded one is the same door with a bigger buffer, slot or tank lent to the
     * controller behind it, Modular Machinery's ladder. The redstone hatch has neither direction
     * nor grade.
     */
    public static final Map<HatchKind, Map<HatchDirection, Map<MachineTier, DeferredBlock<HatchBlock>>>> HATCHES = hatches();

    public static final DeferredBlock<HatchBlock> ITEM_INPUT_HATCH = hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NONE);
    public static final DeferredBlock<HatchBlock> ITEM_OUTPUT_HATCH = hatch(HatchKind.ITEM, HatchDirection.OUTPUT, MachineTier.NONE);
    public static final DeferredBlock<HatchBlock> ENERGY_INPUT_HATCH = hatch(HatchKind.ENERGY, HatchDirection.INPUT, MachineTier.NONE);
    public static final DeferredBlock<HatchBlock> ENERGY_OUTPUT_HATCH = hatch(HatchKind.ENERGY, HatchDirection.OUTPUT, MachineTier.NONE);
    public static final DeferredBlock<HatchBlock> FLUID_INPUT_HATCH = hatch(HatchKind.FLUID, HatchDirection.INPUT, MachineTier.NONE);
    public static final DeferredBlock<HatchBlock> FLUID_OUTPUT_HATCH = hatch(HatchKind.FLUID, HatchDirection.OUTPUT, MachineTier.NONE);

    private static Map<HatchKind, Map<HatchDirection, Map<MachineTier, DeferredBlock<HatchBlock>>>> hatches() {
        Map<HatchKind, Map<HatchDirection, Map<MachineTier, DeferredBlock<HatchBlock>>>> all = new EnumMap<>(HatchKind.class);
        for (HatchKind kind : List.of(HatchKind.ITEM, HatchKind.ENERGY, HatchKind.FLUID)) {
            Map<HatchDirection, Map<MachineTier, DeferredBlock<HatchBlock>>> byDirection = new EnumMap<>(HatchDirection.class);
            for (HatchDirection direction : HatchDirection.values()) {
                Map<MachineTier, DeferredBlock<HatchBlock>> byTier = new EnumMap<>(MachineTier.class);
                for (MachineTier tier : MachineTier.values()) {
                    byTier.put(tier, BLOCKS.registerBlock(hatchId(kind, direction, tier),
                            properties -> new HatchBlock(kind, direction, tier, properties), shell()));
                }
                byDirection.put(direction, byTier);
            }
            all.put(kind, byDirection);
        }
        return all;
    }

    /** {@code [grade_]kind_direction_hatch}: {@code item_input_hatch}, {@code netherite_fluid_output_hatch}. */
    public static String hatchId(HatchKind kind, HatchDirection direction, MachineTier tier) {
        String grade = tier == MachineTier.NONE ? "" : tier.name().toLowerCase(Locale.ROOT) + "_";
        return grade + kind.name().toLowerCase(Locale.ROOT) + "_" + direction.id() + "_hatch";
    }

    /** The hatch of a kind, direction and grade. */
    public static DeferredBlock<HatchBlock> hatch(HatchKind kind, HatchDirection direction, MachineTier tier) {
        return HATCHES.get(kind).get(direction).get(tier);
    }

    /** All thirty-six item, energy and fluid hatches: plain first, then grade by grade; item, energy, fluid; input before output. */
    public static List<DeferredBlock<HatchBlock>> allHatches() {
        List<DeferredBlock<HatchBlock>> hatches = new ArrayList<>();
        for (MachineTier tier : MachineTier.values()) {
            for (HatchKind kind : List.of(HatchKind.ITEM, HatchKind.ENERGY, HatchKind.FLUID)) {
                for (HatchDirection direction : HatchDirection.values()) {
                    hatches.add(hatch(kind, direction, tier));
                }
            }
        }
        return hatches;
    }

    /** The Crude Blast Furnace's wall: fire brick, crafted, so the first furnace needs nothing a furnace makes. */
    public static final DeferredBlock<MultiblockCasingBlock> REFRACTORY_BRICKS = BLOCKS.registerBlock(
            "refractory_bricks",
            properties -> new MultiblockCasingBlock(properties, "refractory_bricks"),
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.NETHER_BRICKS)
                    .pushReaction(PushReaction.BLOCK));

    /** Coal-fired steel, magnets and machine parts: the controller of a 3x3 box of refractory bricks. */
    public static final DeferredBlock<CrudeBlastFurnaceBlock> CRUDE_BLAST_FURNACE = BLOCKS.registerBlock(
            "crude_blast_furnace",
            CrudeBlastFurnaceBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.NETHER_BRICKS)
                    .pushReaction(PushReaction.BLOCK));

    /** One of each grade round a store's walls at half their height makes it hold many times as much. */
    public static final Map<StorageRing, DeferredBlock<StorageRingBlock>> STORAGE_RINGS = storageRings();

    private static Map<StorageRing, DeferredBlock<StorageRingBlock>> storageRings() {
        Map<StorageRing, DeferredBlock<StorageRingBlock>> all = new EnumMap<>(StorageRing.class);
        for (StorageRing ring : StorageRing.values()) {
            all.put(ring, BLOCKS.registerBlock(ring.getSerializedName() + "_storage_ring", properties -> new StorageRingBlock(properties, ring), shell()));
        }
        return Collections.unmodifiableMap(all);
    }

    /** What a store is taught: one connected block of each kind in its floor or its crown. */
    public static final Map<StoreAddOn, DeferredBlock<StoreAddOnBlock>> STORE_ADD_ONS = storeAddOns();

    private static Map<StoreAddOn, DeferredBlock<StoreAddOnBlock>> storeAddOns() {
        Map<StoreAddOn, DeferredBlock<StoreAddOnBlock>> all = new EnumMap<>(StoreAddOn.class);
        for (StoreAddOn kind : StoreAddOn.values()) {
            all.put(kind, BLOCKS.registerBlock(kind.id(), properties -> new StoreAddOnBlock(properties, kind), shell()));
        }
        return Collections.unmodifiableMap(all);
    }

    public static List<Block> storageRingsBestFirst() {
        return STORAGE_RINGS.values().stream().<Block>map(DeferredBlock::get).toList().reversed();
    }

    /** The Electric Blast Furnace's element, first grade: copper wound on refractory formers. */
    public static final DeferredBlock<HeatingCoilBlock> COPPER_HEATING_COIL = BLOCKS.registerBlock(
            "copper_heating_coil",
            properties -> new HeatingCoilBlock(properties,
                    () -> ServerConfig.valueOr(ServerConfig.EBF_COPPER_COIL_HEAT, 2)),
            shell());

    /** The second grade: constantan, alloyed in a furnace on copper coils. */
    public static final DeferredBlock<HeatingCoilBlock> CONSTANTAN_HEATING_COIL = BLOCKS.registerBlock(
            "constantan_heating_coil",
            properties -> new HeatingCoilBlock(properties,
                    () -> ServerConfig.valueOr(ServerConfig.EBF_CONSTANTAN_COIL_HEAT, 3)),
            shell());

    /** What keeps a Resonance Crusher's fork swinging: an electromagnet, copper wound round an iron core. It has no heat and is no heating coil. */
    public static final DeferredBlock<MultiblockCasingBlock> MAGNET_COIL = BLOCKS.registerBlock(
            "magnet_coil",
            MultiblockCasingBlock::new,
            shell());

    /** Steel, silicon, aluminium and tungsten on FE: the controller of casing, brick and heating coils. */
    public static final DeferredBlock<ElectricBlastFurnaceBlock> ELECTRIC_BLAST_FURNACE = BLOCKS.registerBlock(
            "electric_blast_furnace",
            ElectricBlastFurnaceBlock::new,
            shell());

    /** The Refinery's own course: a sight-glass band round the column, casing above and below it. */
    public static final DeferredBlock<MultiblockCasingBlock> DISTILLATION_TRAY = BLOCKS.registerBlock(
            "distillation_tray",
            properties -> new MultiblockCasingBlock(properties, "distillation_tray"),
            shell());

    /**
     * The windows of the Chemical Reactor and the Growth Chamber: clear panes in one steel frame a
     * window (solid until 2026-12-23).
     */
    public static final DeferredBlock<LatticeBlock> REACTOR_GLASS = BLOCKS.registerBlock(
            "reactor_glass",
            properties -> new LatticeBlock(properties, "reactor_glass"),
            seenThrough(shell()).sound(SoundType.GLASS));

    /** Sugar to ethanol to ethylene, brine to salt and lithium: the controller of a column of casing and trays. */
    public static final DeferredBlock<RefineryBlock> REFINERY = BLOCKS.registerBlock(
            "refinery",
            RefineryBlock::new,
            shell());

    /** Ethylene to Polymer, sludge to Corium, circuit boards: the controller of a cube of casing and glass. */
    public static final DeferredBlock<ChemicalReactorBlock> CHEMICAL_REACTOR = BLOCKS.registerBlock(
            "chemical_reactor",
            ChemicalReactorBlock::new,
            shell());

    /**
     * The Growth Chamber's wall, the third tier of the cost ladder beside the Geothermal Casing:
     * bolted flanges.
     */
    public static final DeferredBlock<MultiblockCasingBlock> PRESSURE_CASING = BLOCKS.registerBlock(
            "pressure_casing",
            properties -> new MultiblockCasingBlock(properties, "pressure_casing"),
            shell());

    /** Crystals grown round a seed in hot brine: the controller of a vessel of Pressure Casing. */
    public static final DeferredBlock<GrowthChamberBlock> GROWTH_CHAMBER = BLOCKS.registerBlock(
            "growth_chamber",
            GrowthChamberBlock::new,
            shell());

    /** The Drilling Rig's legs and beams: an open lattice, orange. */
    public static final DeferredBlock<LatticeBlock> DERRICK_FRAME = BLOCKS.registerBlock(
            "derrick_frame",
            LatticeBlock::new,
            seenThrough(shell()));

    /** The string of pipe down the middle of the derrick, and a pipe wherever else it is laid. */
    public static final DeferredBlock<DrillPipeBlock> DRILL_PIPE = BLOCKS.registerBlock(
            "drill_pipe",
            DrillPipeBlock::new,
            // Too thin for the game to call it solid by itself, and what is not solid goes with the first water that runs over it.
            seenThrough(shell().forceSolidOn()));

    /** Raw ore from under the bedrock: the controller of a derrick. */
    public static final DeferredBlock<DrillingRigBlock> DRILLING_RIG = BLOCKS.registerBlock(
            "drilling_rig",
            DrillingRigBlock::new,
            shell());

    /** The windows of the three stores: a pane in a steel frame. */
    public static final DeferredBlock<FluxGlassBlock> FLUX_GLASS = BLOCKS.registerBlock(
            FluxGlassBlock.SURFACE,
            FluxGlassBlock::new,
            seenThrough(shell()).sound(SoundType.GLASS));

    /** Eight fluids in layers behind glass: the controller of a cube of Machine Casing. */
    public static final DeferredBlock<StratumTankBlock> STRATUM_TANK = BLOCKS.registerBlock(
            "stratum_tank",
            StratumTankBlock::new,
            shell());

    /** A room of racks as one battery: the controller of a cube of Pressure Casing. */
    public static final DeferredBlock<FluxVaultBlock> FLUX_VAULT = BLOCKS.registerBlock(
            "flux_vault",
            FluxVaultBlock::new,
            shell());

    /** Four Flux Crystals of any kind; what a vault is filled with. */
    public static final DeferredBlock<FluxRackBlock> FLUX_RACK = BLOCKS.registerBlock(
            FluxRackBlock.SURFACE,
            FluxRackBlock::new,
            shell());

    /** A room of Crates as one inventory: the controller of a cube of Polymer Decking. */
    public static final DeferredBlock<DepotBlock> DEPOT = BLOCKS.registerBlock(
            "depot",
            DepotBlock::new,
            shell());

    /** One kind of item: 65,536 of it as a drawer by itself, more as a Depot's shelf inside one. */
    public static final DeferredBlock<CrateBlock> CRATE = BLOCKS.registerBlock(
            CrateBlock.SURFACE,
            CrateBlock::new,
            shell());

    /** The Particle Collider's arches: a magnet in a blue cryostat. */
    public static final DeferredBlock<MultiblockCasingBlock> BEAM_MAGNET = BLOCKS.registerBlock(
            "beam_magnet",
            MultiblockCasingBlock::new,
            shell());

    /** What the beam goes through; while the ring stands it shows the beam, straight or round a bend. */
    public static final DeferredBlock<RingCasingBlock> BEAM_TUBE = BLOCKS.registerBlock(
            "beam_tube",
            RingCasingBlock::new,
            shell().sound(SoundType.GLASS));

    /** The faces of the box the beams meet in. */
    public static final DeferredBlock<MultiblockCasingBlock> DETECTOR = BLOCKS.registerBlock(
            "detector",
            MultiblockCasingBlock::new,
            shell());

    /** One thing into another at close to the speed of light: the controller of a ring. */
    public static final DeferredBlock<ParticleColliderBlock> PARTICLE_COLLIDER = BLOCKS.registerBlock(
            "particle_collider",
            ParticleColliderBlock::new,
            shell());

    /** The controller of the plant that runs a kind of recipe. */
    public static net.minecraft.world.level.block.Block plant(ChemicalRecipe.Kind kind) {
        return switch (kind) {
            case REFINING -> REFINERY.get();
            case REACTING -> CHEMICAL_REACTOR.get();
            case GROWING -> GROWTH_CHAMBER.get();
            case DRILLING -> DRILLING_RIG.get();
            case COLLIDING -> PARTICLE_COLLIDER.get();
        };
    }

    /**
     * The floor a Tesla Array stands on: an insulating polymer plate, wall to wall under the
     * whole hexagon. Uncraftable on purpose for now — the plastic it is pressed from does not
     * exist yet, and {@code everythingTheModAddsCanBeMade} lets it through by name until it does.
     */
    public static final DeferredBlock<MultiblockCasingBlock> POLYMER_DECKING = BLOCKS.registerBlock(
            "polymer_decking",
            properties -> new MultiblockCasingBlock(properties, "polymer_decking"),
            shell());

    /** A tower segment of a Tesla Array: the winding the charge runs down. */
    public static final DeferredBlock<MultiblockCasingBlock> TESLA_COIL = BLOCKS.registerBlock(
            "tesla_coil",
            MultiblockCasingBlock::new,
            shell());

    /** What a tower ends in: the top load that faces the sky. */
    public static final DeferredBlock<MultiblockCasingBlock> CAPACITANCE_CAGE = BLOCKS.registerBlock(
            "capacitance_cage",
            MultiblockCasingBlock::new,
            shell());

    /** The ground-to-ionosphere gradient: the controller of a field of coil towers. */
    public static final DeferredBlock<TeslaArrayBlock> TESLA_ARRAY = BLOCKS.registerBlock(
            "tesla_array",
            TeslaArrayBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_BLUE)
                    .strength(5.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.COPPER)
                    .pushReaction(PushReaction.BLOCK));

    /** What holds a black hole, and the front of it. One item puts all of it there, and none of it drops. */
    public static final DeferredBlock<ContainmentCellBlock> CONTAINMENT_CELL = BLOCKS.registerBlock(
            "containment_cell",
            ContainmentCellBlock::new,
            shell().noLootTable());
    public static final DeferredBlock<ContainmentBaseBlock> CONTAINMENT_BASE = BLOCKS.registerBlock(
            "containment_base",
            ContainmentBaseBlock::new,
            shell().noLootTable());
    public static final DeferredBlock<ContainmentProjectorBlock> CONTAINMENT_PROJECTOR = BLOCKS.registerBlock(
            "containment_projector",
            ContainmentProjectorBlock::new,
            shell().noLootTable());
    /** A wall that only whoever lives finds there. Solid by word, or the first water that runs over it takes it away. */
    public static final DeferredBlock<ContainmentFieldBlock> CONTAINMENT_FIELD = BLOCKS.registerBlock(
            "containment_field",
            ContainmentFieldBlock::new,
            seenThrough(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.NONE)
                    .strength(-1.0F, 3_600_000.0F)
                    .noLootTable()
                    .sound(new DeferredSoundType(0.4F, 1.0F, ModSounds.CELL_PASSES, ModSounds.CELL_PASSES, ModSounds.CELL_PASSES,
                            ModSounds.CELL_PASSES, ModSounds.CELL_PASSES))
                    .lightLevel(state -> 8)
                    .forceSolidOn()
                    .dynamicShape()
                    .randomTicks()
                    .pushReaction(PushReaction.BLOCK)));

    /**
     * Shell blocks: heavy, and never moved by a piston. A piston that could push a casing out of
     * a wall would be a way to put a block inside a sealed box without the controller hearing.
     */
    private static BlockBehaviour.Properties shell() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_GRAY)
                .strength(4.0F, 6.0F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.METAL)
                .pushReaction(PushReaction.BLOCK);
    }

    /** What the game's own glass has besides being see-through: nothing hatches on it, and it cuts no redstone and shuts no chest under it. */
    private static BlockBehaviour.Properties seenThrough(BlockBehaviour.Properties of) {
        return of.noOcclusion()
                .isViewBlocking((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false)
                .isRedstoneConductor((state, level, pos) -> false)
                .isValidSpawn((state, level, pos, mob) -> false);
    }

    private ModBlocks() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
    }
}
