package dev.symo.actualgenerators.registry;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.hole.ContainmentCellItem;
import dev.symo.actualgenerators.hole.SlingshotItem;
import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.item.FluxCouplerItem;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.item.HammerItem;
import dev.symo.actualgenerators.item.HintItem;
import dev.symo.actualgenerators.item.ItemEnergyStorage;
import dev.symo.actualgenerators.item.LinkUpgradeItem;
import dev.symo.actualgenerators.item.LinkingToolItem;
import dev.symo.actualgenerators.item.OreMapItem;
import dev.symo.actualgenerators.item.ThermalProbeItem;
import dev.symo.actualgenerators.item.TierUpgradeItem;
import dev.symo.actualgenerators.item.UpgradeItem;
import dev.symo.actualgenerators.item.WrenchItem;
import dev.symo.actualgenerators.item.gear.ArcCasterItem;
import dev.symo.actualgenerators.item.gear.ArcCutterItem;
import dev.symo.actualgenerators.item.gear.ArcSuitItem;
import dev.symo.actualgenerators.item.gear.Gear;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.GearModuleItem;
import dev.symo.actualgenerators.item.gear.GearPower;
import dev.symo.actualgenerators.item.gear.TuningDrillItem;
import dev.symo.actualgenerators.logistics.LogicPadItem;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.HatchBlock;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockItem;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StorageRingItem;
import dev.symo.actualgenerators.storage.StoreAddOn;
import dev.symo.actualgenerators.storage.StoreAddOnItem;
import dev.symo.actualgenerators.storage.StoreItem;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.DispenserBlock;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.DispenseFluidContainer;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ActualGenerators.MODID);

    /** Raises FE throughput and buffer size. */
    public static final DeferredItem<UpgradeItem> ENERGY_UPGRADE =
            ITEMS.registerItem("energy_upgrade", properties -> new UpgradeItem(UpgradeType.ENERGY, properties));

    /** Raises base speed, up to the ceiling. */
    public static final DeferredItem<UpgradeItem> SPEED_UPGRADE =
            ITEMS.registerItem("speed_upgrade", properties -> new UpgradeItem(UpgradeType.SPEED, properties));

    /** Lets a working machine ramp past the speed ceiling. */
    public static final DeferredItem<UpgradeItem> OVERCLOCK_UPGRADE =
            ITEMS.registerItem("overclock_upgrade", properties -> new UpgradeItem(UpgradeType.OVERCLOCK, properties));

    /** Processes more items per operation rather than more often. */
    public static final DeferredItem<UpgradeItem> STACK_UPGRADE =
            ITEMS.registerItem("stack_upgrade", properties -> new UpgradeItem(UpgradeType.STACK, properties));

    /** The grades of a block itself, one per machine or pad; see {@link TierUpgradeItem}. */
    public static final DeferredItem<TierUpgradeItem> IRON_TIER_UPGRADE =
            ITEMS.registerItem("iron_tier_upgrade", properties -> new TierUpgradeItem(MachineTier.IRON, properties));
    public static final DeferredItem<TierUpgradeItem> GOLD_TIER_UPGRADE =
            ITEMS.registerItem("gold_tier_upgrade", properties -> new TierUpgradeItem(MachineTier.GOLD, properties));
    public static final DeferredItem<TierUpgradeItem> DIAMOND_TIER_UPGRADE =
            ITEMS.registerItem("diamond_tier_upgrade", properties -> new TierUpgradeItem(MachineTier.DIAMOND, properties));
    public static final DeferredItem<TierUpgradeItem> NETHERITE_TIER_UPGRADE =
            ITEMS.registerItem("netherite_tier_upgrade", properties -> new TierUpgradeItem(MachineTier.NETHERITE, properties));
    public static final DeferredItem<TierUpgradeItem> ULTIMATE_TIER_UPGRADE =
            ITEMS.registerItem("ultimate_tier_upgrade", properties -> new TierUpgradeItem(MachineTier.ULTIMATE, properties));

    /** Copies a machine's whole configuration onto another machine. */
    public static final DeferredItem<ConfigCardItem> CONFIG_CARD =
            ITEMS.registerItem("config_card", properties -> new ConfigCardItem(properties.stacksTo(1)));

    /** Reads the heat pocket under the chunk the player stands in, before a tap is built. */
    public static final DeferredItem<ThermalProbeItem> THERMAL_PROBE =
            ITEMS.registerItem("thermal_probe", properties -> new ThermalProbeItem(properties.stacksTo(1)));

    /** One map for each ore a Drilling Rig brings up: which one is on the stack ({@link OreMapItem}). */
    public static final DeferredItem<OreMapItem> ORE_MAP = ITEMS.registerItem("ore_map", OreMapItem::new);

    /**
     * Crushed metal, one step short of an ingot.
     *
     * <p>The dust tier is what lets the crusher pay out on raw ore without minting metal: raw iron
     * cannot crush into more raw iron, so it crushes into something that smelts back into one.
     * Registered under {@code c:dusts/<metal>}, so another mod's dust smelts the same way.
     */
    public static final DeferredItem<Item> IRON_DUST = ITEMS.registerSimpleItem("iron_dust");
    public static final DeferredItem<Item> COPPER_DUST = ITEMS.registerSimpleItem("copper_dust");
    public static final DeferredItem<Item> GOLD_DUST = ITEMS.registerSimpleItem("gold_dust");
    /** Ground coal and ground calcite, and the flux they make together: what turns iron dust into steel. */
    public static final DeferredItem<Item> COAL_DUST = ITEMS.registerSimpleItem("coal_dust");
    public static final DeferredItem<Item> CALCITE_DUST = ITEMS.registerSimpleItem("calcite_dust");
    public static final DeferredItem<Item> CALCITE_BLEND = ITEMS.registerSimpleItem("calcite_blend");

    /** What the blast furnace is for. Under {@code c:ingots/steel}, so another mod's steel is steel. */
    public static final DeferredItem<Item> STEEL_INGOT = ITEMS.registerSimpleItem("steel_ingot");

    /** Sintered in the blast furnace from iron dust and redstone: the part a generator's coil turns past. */
    public static final DeferredItem<Item> MAGNET = ITEMS.registerSimpleItem("magnet");

    /** Ingots, ore and coal into dust by hand, one at a time, until there is a crusher. */
    public static final DeferredItem<HammerItem> HAMMER = ITEMS.registerItem("hammer", HammerItem::new);

    /** Crouch-click a hatch face: that face moves things itself, or stops. */
    public static final DeferredItem<WrenchItem> WRENCH = ITEMS.registerItem("wrench", WrenchItem::new);

    /** Puts pads and injectors on networks, and shows every network in view while held. */
    public static final DeferredItem<LinkingToolItem> LINKING_TOOL =
            ITEMS.registerItem("linking_tool", LinkingToolItem::new);

    /** Two lists of what a pad lets through on a channel. Opens on use; copies and clears in a crafting grid. */
    public static final DeferredItem<FilterItem> FILTER =
            ITEMS.registerItem("filter", FilterItem::new);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> CORROSION_CELL =
            ITEMS.registerSimpleBlockItem(ModBlocks.CORROSION_CELL);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> HYDROSTATIC_GENERATOR =
            ITEMS.registerSimpleBlockItem(ModBlocks.HYDROSTATIC_GENERATOR);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> GEOTHERMAL_TAP =
            ITEMS.registerSimpleBlockItem(ModBlocks.GEOTHERMAL_TAP);

    /** A bucket of Corium: filled from the Reactor's output hatch, emptied onto a furnace floor. Never crafted. */
    public static final DeferredItem<BucketItem> CORIUM_BUCKET = ITEMS.registerItem("corium_bucket",
            properties -> new BucketItem(ModFluids.CORIUM.get(), properties.craftRemainder(Items.BUCKET).stacksTo(1)));

    /** The chemicals' buckets, filled from a hatch like Corium's. */
    public static final DeferredItem<BucketItem> ETHANOL_BUCKET = bucket(ModFluids.ETHANOL);
    public static final DeferredItem<BucketItem> ETHYLENE_BUCKET = bucket(ModFluids.ETHYLENE);
    public static final DeferredItem<BucketItem> THERMAL_BRINE_BUCKET = bucket(ModFluids.THERMAL_BRINE);
    public static final DeferredItem<BucketItem> THERMAL_SLUDGE_BUCKET = bucket(ModFluids.THERMAL_SLUDGE);
    public static final DeferredItem<BucketItem> DRILLING_MUD_BUCKET = bucket(ModFluids.DRILLING_MUD);
    public static final DeferredItem<BucketItem> LIQUID_EXPERIENCE_BUCKET = bucket(ModFluids.LIQUID_EXPERIENCE);

    /** A dispenser pours our buckets as it pours water and lava. It knows only the game's own, and would throw ours out as an item. */
    public static void pourFromDispensers() {
        ITEMS.getEntries().stream().map(DeferredHolder::get).filter(BucketItem.class::isInstance)
                .forEach(bucket -> DispenserBlock.registerBehavior(bucket, DispenseFluidContainer.getInstance()));
    }

    private static DeferredItem<BucketItem> bucket(ModFluids.Chemical chemical) {
        return ITEMS.registerItem(chemical.name() + "_bucket",
                properties -> new BucketItem(chemical.source().get(), properties.craftRemainder(Items.BUCKET).stacksTo(1)));
    }

    public static final DeferredItem<net.minecraft.world.item.BlockItem> PHOTOVORE =
            ITEMS.registerSimpleBlockItem(ModBlocks.PHOTOVORE);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> IMPACT_DYNAMO =
            ITEMS.registerSimpleBlockItem(ModBlocks.IMPACT_DYNAMO);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> SPAWNER_SIPHON =
            ITEMS.registerSimpleBlockItem(ModBlocks.SPAWNER_SIPHON);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> ENCHANTMENT_COMBUSTOR =
            ITEMS.registerSimpleBlockItem(ModBlocks.ENCHANTMENT_COMBUSTOR);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> ENERGY_INJECTOR =
            ITEMS.registerSimpleBlockItem(ModBlocks.ENERGY_INJECTOR);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> SURGE_BANK =
            ITEMS.registerSimpleBlockItem(ModBlocks.SURGE_BANK);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> RESONANCE_CRUSHER =
            ITEMS.registerSimpleBlockItem(ModBlocks.RESONANCE_CRUSHER);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> CRYSTAL_CHARGER =
            ITEMS.registerSimpleBlockItem(ModBlocks.CRYSTAL_CHARGER);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> BLOCK_SHIFTER =
            ITEMS.registerSimpleBlockItem(ModBlocks.BLOCK_SHIFTER);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> HARVESTER =
            ITEMS.registerSimpleBlockItem(ModBlocks.HARVESTER);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> PUMP =
            ITEMS.registerSimpleBlockItem(ModBlocks.PUMP);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> ARC_PYLON =
            ITEMS.registerSimpleBlockItem(ModBlocks.ARC_PYLON);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> LOGIC_PAD =
            ITEMS.register("logic_pad", () -> new LogicPadItem(ModBlocks.LOGIC_PAD.get(), new Item.Properties()));

    public static final DeferredItem<net.minecraft.world.item.BlockItem> MACHINE_CASING =
            ITEMS.registerSimpleBlockItem(ModBlocks.MACHINE_CASING);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> GEOTHERMAL_CASING =
            ITEMS.registerSimpleBlockItem(ModBlocks.GEOTHERMAL_CASING);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> EXTREME_TEMPERATURE_CASING =
            ITEMS.registerSimpleBlockItem(ModBlocks.EXTREME_TEMPERATURE_CASING);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> POLYMER_DECKING =
            ITEMS.registerSimpleBlockItem(ModBlocks.POLYMER_DECKING);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> TESLA_COIL =
            ITEMS.registerSimpleBlockItem(ModBlocks.TESLA_COIL);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> CAPACITANCE_CAGE =
            ITEMS.registerSimpleBlockItem(ModBlocks.CAPACITANCE_CAGE);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> TESLA_ARRAY =
            ITEMS.registerSimpleBlockItem(ModBlocks.TESLA_ARRAY);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> REDSTONE_HATCH =
            ITEMS.registerItem("redstone_hatch", properties -> new HatchBlockItem(ModBlocks.REDSTONE_HATCH.get(), properties));

    /** Let into a wall as a hatch is. */
    public static final DeferredItem<net.minecraft.world.item.BlockItem> COLLISION_TIMER =
            ITEMS.registerItem("collision_timer", properties -> new HatchBlockItem(ModBlocks.COLLISION_TIMER.get(), properties));

    /** Every directional hatch's item, by kind, direction and grade, mirroring {@link ModBlocks#HATCHES}. */
    public static final Map<HatchKind, Map<HatchDirection, Map<MachineTier, DeferredItem<net.minecraft.world.item.BlockItem>>>> HATCH_ITEMS = hatchItems();

    public static final DeferredItem<net.minecraft.world.item.BlockItem> ITEM_INPUT_HATCH = hatchItem(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NONE);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ITEM_OUTPUT_HATCH = hatchItem(HatchKind.ITEM, HatchDirection.OUTPUT, MachineTier.NONE);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ENERGY_INPUT_HATCH = hatchItem(HatchKind.ENERGY, HatchDirection.INPUT, MachineTier.NONE);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ENERGY_OUTPUT_HATCH = hatchItem(HatchKind.ENERGY, HatchDirection.OUTPUT, MachineTier.NONE);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> FLUID_INPUT_HATCH = hatchItem(HatchKind.FLUID, HatchDirection.INPUT, MachineTier.NONE);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> FLUID_OUTPUT_HATCH = hatchItem(HatchKind.FLUID, HatchDirection.OUTPUT, MachineTier.NONE);

    private static Map<HatchKind, Map<HatchDirection, Map<MachineTier, DeferredItem<net.minecraft.world.item.BlockItem>>>> hatchItems() {
        Map<HatchKind, Map<HatchDirection, Map<MachineTier, DeferredItem<net.minecraft.world.item.BlockItem>>>> all = new EnumMap<>(HatchKind.class);
        for (var kind : ModBlocks.HATCHES.entrySet()) {
            Map<HatchDirection, Map<MachineTier, DeferredItem<net.minecraft.world.item.BlockItem>>> byDirection = new EnumMap<>(HatchDirection.class);
            for (var direction : kind.getValue().entrySet()) {
                Map<MachineTier, DeferredItem<net.minecraft.world.item.BlockItem>> byTier = new EnumMap<>(MachineTier.class);
                for (var tier : direction.getValue().entrySet()) {
                    DeferredBlock<HatchBlock> block = tier.getValue();
                    byTier.put(tier.getKey(), ITEMS.registerItem(block.getId().getPath(),
                            properties -> new HatchBlockItem(block.get(), properties)));
                }
                byDirection.put(direction.getKey(), byTier);
            }
            all.put(kind.getKey(), byDirection);
        }
        return all;
    }

    /** The item of the hatch of a kind, direction and grade. */
    public static DeferredItem<net.minecraft.world.item.BlockItem> hatchItem(HatchKind kind, HatchDirection direction, MachineTier tier) {
        return HATCH_ITEMS.get(kind).get(direction).get(tier);
    }

    /** All thirty-six, in {@link ModBlocks#allHatches()}'s order. */
    public static List<DeferredItem<net.minecraft.world.item.BlockItem>> allHatchItems() {
        List<DeferredItem<net.minecraft.world.item.BlockItem>> items = new ArrayList<>();
        for (MachineTier tier : MachineTier.values()) {
            for (HatchKind kind : List.of(HatchKind.ITEM, HatchKind.ENERGY, HatchKind.FLUID)) {
                for (HatchDirection direction : HatchDirection.values()) {
                    items.add(hatchItem(kind, direction, tier));
                }
            }
        }
        return items;
    }

    public static final DeferredItem<net.minecraft.world.item.BlockItem> REFRACTORY_BRICKS =
            ITEMS.registerSimpleBlockItem(ModBlocks.REFRACTORY_BRICKS);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> CRUDE_BLAST_FURNACE =
            ITEMS.registerSimpleBlockItem(ModBlocks.CRUDE_BLAST_FURNACE);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> ELECTRIC_BLAST_FURNACE =
            ITEMS.registerSimpleBlockItem(ModBlocks.ELECTRIC_BLAST_FURNACE);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> REFINERY =
            ITEMS.registerSimpleBlockItem(ModBlocks.REFINERY);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> DISTILLATION_TRAY =
            ITEMS.registerSimpleBlockItem(ModBlocks.DISTILLATION_TRAY);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> CHEMICAL_REACTOR =
            ITEMS.registerSimpleBlockItem(ModBlocks.CHEMICAL_REACTOR);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> REACTOR_GLASS =
            ITEMS.registerSimpleBlockItem(ModBlocks.REACTOR_GLASS);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> GROWTH_CHAMBER =
            ITEMS.registerSimpleBlockItem(ModBlocks.GROWTH_CHAMBER);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> PRESSURE_CASING =
            ITEMS.registerSimpleBlockItem(ModBlocks.PRESSURE_CASING);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> DRILLING_RIG =
            ITEMS.registerSimpleBlockItem(ModBlocks.DRILLING_RIG);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> DERRICK_FRAME =
            ITEMS.registerSimpleBlockItem(ModBlocks.DERRICK_FRAME);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> DRILL_PIPE =
            ITEMS.registerSimpleBlockItem(ModBlocks.DRILL_PIPE);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> STRATUM_TANK =
            store("stratum_tank", ModBlocks.STRATUM_TANK);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> FLUX_VAULT =
            ITEMS.registerSimpleBlockItem(ModBlocks.FLUX_VAULT);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> FLUX_RACK =
            store("flux_rack", ModBlocks.FLUX_RACK);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> DEPOT =
            ITEMS.registerSimpleBlockItem(ModBlocks.DEPOT);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> CRATE =
            store("crate", ModBlocks.CRATE);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> FLUX_GLASS =
            ITEMS.registerSimpleBlockItem(ModBlocks.FLUX_GLASS);

    public static final Map<StorageRing, DeferredItem<StorageRingItem>> STORAGE_RINGS = storageRings();

    private static Map<StorageRing, DeferredItem<StorageRingItem>> storageRings() {
        Map<StorageRing, DeferredItem<StorageRingItem>> all = new EnumMap<>(StorageRing.class);
        ModBlocks.STORAGE_RINGS.forEach((ring, block) ->
                all.put(ring, ITEMS.registerItem(block.getId().getPath(), properties -> new StorageRingItem(block.get(), properties))));
        return Collections.unmodifiableMap(all);
    }

    public static final Map<StoreAddOn, DeferredItem<StoreAddOnItem>> STORE_ADD_ONS = storeAddOns();

    private static Map<StoreAddOn, DeferredItem<StoreAddOnItem>> storeAddOns() {
        Map<StoreAddOn, DeferredItem<StoreAddOnItem>> all = new EnumMap<>(StoreAddOn.class);
        ModBlocks.STORE_ADD_ONS.forEach((kind, block) ->
                all.put(kind, ITEMS.registerItem(block.getId().getPath(), properties -> new StoreAddOnItem(block.get(), properties))));
        return Collections.unmodifiableMap(all);
    }

    public static final DeferredItem<net.minecraft.world.item.BlockItem> PARTICLE_COLLIDER =
            ITEMS.registerSimpleBlockItem(ModBlocks.PARTICLE_COLLIDER);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> BEAM_MAGNET =
            ITEMS.registerSimpleBlockItem(ModBlocks.BEAM_MAGNET);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> BEAM_TUBE =
            ITEMS.registerSimpleBlockItem(ModBlocks.BEAM_TUBE);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> DETECTOR =
            ITEMS.registerSimpleBlockItem(ModBlocks.DETECTOR);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> COPPER_HEATING_COIL =
            ITEMS.registerSimpleBlockItem(ModBlocks.COPPER_HEATING_COIL);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> CONSTANTAN_HEATING_COIL =
            ITEMS.registerSimpleBlockItem(ModBlocks.CONSTANTAN_HEATING_COIL);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> MAGNET_COIL =
            ITEMS.registerSimpleBlockItem(ModBlocks.MAGNET_COIL);

    /** Lead tungstate, grown in the Growth Chamber: it lights up where a particle goes through it, and the Detector is full of it. */
    public static final DeferredItem<Item> SCINTILLATOR_CRYSTAL = ITEMS.registerSimpleItem("scintillator_crystal");

    /** Element 110, lead and nickel run into each other in the Particle Collider. Under {@code c:ingots/darmstadtium}. */
    public static final DeferredItem<Item> DARMSTADTIUM_INGOT = ITEMS.registerSimpleItem("darmstadtium_ingot");

    /** Nine to an ingot. Under {@code c:nuggets/darmstadtium}. */
    public static final DeferredItem<Item> DARMSTADTIUM_NUGGET = ITEMS.registerSimpleItem("darmstadtium_nugget");

    public static final DeferredItem<net.minecraft.world.item.BlockItem> DARMSTADTIUM_BLOCK = ITEMS.registerSimpleBlockItem(ModBlocks.DARMSTADTIUM_BLOCK);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> COMPRESSED_DIAMOND = ITEMS.registerSimpleBlockItem(ModBlocks.COMPRESSED_DIAMOND);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> DOUBLE_COMPRESSED_DIAMOND =
            ITEMS.registerSimpleBlockItem(ModBlocks.DOUBLE_COMPRESSED_DIAMOND);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> TRIPLE_COMPRESSED_DIAMOND =
            ITEMS.registerSimpleBlockItem(ModBlocks.TRIPLE_COMPRESSED_DIAMOND);

    /** Diamond with its layers stacked in a hexagon, grown in the Growth Chamber. Under {@code c:gems/lonsdaleite}. */
    public static final DeferredItem<Item> LONSDALEITE = ITEMS.registerSimpleItem("lonsdaleite");

    /** Nine to a gem. Under {@code c:nuggets/lonsdaleite}. */
    public static final DeferredItem<Item> LONSDALEITE_NUGGET = ITEMS.registerSimpleItem("lonsdaleite_nugget");

    public static final DeferredItem<net.minecraft.world.item.BlockItem> LONSDALEITE_BLOCK = ITEMS.registerSimpleBlockItem(ModBlocks.LONSDALEITE_BLOCK);

    /** What is left of two things that collide far faster than they hold together. */
    public static final DeferredItem<Item> QUARK_GLUE = ITEMS.registerSimpleItem("quark_glue");

    /**
     * What is left of a pebble whose other half fell into a black hole: matter with negative mass. Nothing that holds a hole open may
     * burn up in a puddle of lava, so it does not burn, and no hole eats it ({@link dev.symo.actualgenerators.hole.HoleFare}).
     */
    public static final DeferredItem<HintItem> EXOTIC_MATTER =
            ITEMS.registerItem("exotic_matter", HintItem::new, new Item.Properties().fireResistant().rarity(Rarity.EPIC));

    /** One half of it falls into a black hole and the other one gets away, where it passes just right. */
    public static final DeferredItem<HintItem> COMPOUND_PEBBLE = ITEMS.registerItem("compound_pebble", HintItem::new);

    public static final DeferredItem<SlingshotItem> SLINGSHOT = ITEMS.registerItem("slingshot", SlingshotItem::new, new Item.Properties().stacksTo(1));

    /**
     * What a Containment Cell is crafted of: two of its corners for each side of its base, and the three hatches of that side in it. Steps of a
     * recipe and nothing to place; the cell lays its blocks by itself.
     */
    public static final DeferredItem<Item> CONTAINMENT_PROJECTOR = ITEMS.registerSimpleItem("containment_projector");
    public static final DeferredItem<Item> CONTAINMENT_BASE = ITEMS.registerSimpleItem("containment_base");

    /** Used while looking at a loose black hole: closes round it. Comes back when the cell is empty and taken down. */
    public static final DeferredItem<ContainmentCellItem> CONTAINMENT_CELL = ITEMS.registerItem("containment_cell",
            properties -> new ContainmentCellItem(ModBlocks.CONTAINMENT_CELL.get(), properties), new Item.Properties().stacksTo(16).fireResistant());

    /** Quartz reduced with carbon in the Electric Blast Furnace. Under {@code c:silicon}. */
    public static final DeferredItem<Item> SILICON = ITEMS.registerSimpleItem("silicon");

    /** The Reactor's plastic, pressed from ethylene: what Polymer Decking and circuit boards are made of. */
    public static final DeferredItem<Item> POLYMER = ITEMS.registerSimpleItem("polymer");

    /** What the Refinery takes out of thermal brine beside the salt; lithium has no ore. */
    public static final DeferredItem<Item> LITHIUM_CARBONATE = ITEMS.registerSimpleItem("lithium_carbonate");

    /** Polymer, glass and copper, in the Reactor. */
    public static final DeferredItem<Item> CIRCUIT_BOARD = ITEMS.registerSimpleItem("circuit_board");

    /** Copper and nickel alloyed in the Electric Blast Furnace: the second coil's wire. */
    public static final DeferredItem<Item> CONSTANTAN_INGOT = ITEMS.registerSimpleItem("constantan_ingot");

    /** Reach, one tier at a time. The last one a pad will hold also reaches into other dimensions. */
    public static final DeferredItem<LinkUpgradeItem> LINK_RANGE_UPGRADE =
            ITEMS.registerItem("link_range_upgrade", LinkUpgradeItem::new);

    /**
     * Unlimited reach inside one dimension, and a network tolerates exactly one.
     *
     * <p>That is the trade the card exists for: enormous power for a hard constraint, rather than
     * one more tier of the same thing.
     */
    public static final DeferredItem<LinkUpgradeItem> UNBOUND_LINK_CARD =
            ITEMS.registerItem("unbound_link_card", properties -> new LinkUpgradeItem(properties.stacksTo(1)));

    /**
     * Energy as an item: a standard FE battery that stacks. Five of them, each crafted out of two
     * of the one before and four times its size and rate.
     */
    public static final DeferredItem<FluxCrystalItem> LEAD_FLUX_CRYSTAL =
            ITEMS.registerItem("lead_flux_crystal", properties -> new FluxCrystalItem(properties,
                    () -> ServerConfig.valueOr(ServerConfig.LEAD_FLUX_CRYSTAL_CAPACITY, 2_000_000L),
                    () -> ServerConfig.valueOr(ServerConfig.LEAD_FLUX_CRYSTAL_TRANSFER, 20_000)));
    public static final DeferredItem<FluxCrystalItem> NICKEL_FLUX_CRYSTAL =
            ITEMS.registerItem("nickel_flux_crystal", properties -> new FluxCrystalItem(properties,
                    () -> ServerConfig.valueOr(ServerConfig.NICKEL_FLUX_CRYSTAL_CAPACITY, 8_000_000L),
                    () -> ServerConfig.valueOr(ServerConfig.NICKEL_FLUX_CRYSTAL_TRANSFER, 80_000)));
    public static final DeferredItem<FluxCrystalItem> SILVER_FLUX_CRYSTAL =
            ITEMS.registerItem("silver_flux_crystal", properties -> new FluxCrystalItem(properties,
                    () -> ServerConfig.valueOr(ServerConfig.SILVER_FLUX_CRYSTAL_CAPACITY, 32_000_000L),
                    () -> ServerConfig.valueOr(ServerConfig.SILVER_FLUX_CRYSTAL_TRANSFER, 320_000)));
    public static final DeferredItem<FluxCrystalItem> LITHIUM_FLUX_CRYSTAL =
            ITEMS.registerItem("lithium_flux_crystal", properties -> new FluxCrystalItem(properties,
                    () -> ServerConfig.valueOr(ServerConfig.LITHIUM_FLUX_CRYSTAL_CAPACITY, 128_000_000L),
                    () -> ServerConfig.valueOr(ServerConfig.LITHIUM_FLUX_CRYSTAL_TRANSFER, 1_280_000)));
    public static final DeferredItem<FluxCrystalItem> DARMSTADTIUM_FLUX_CRYSTAL =
            ITEMS.registerItem("darmstadtium_flux_crystal", properties -> new FluxCrystalItem(properties,
                    () -> ServerConfig.valueOr(ServerConfig.DARMSTADTIUM_FLUX_CRYSTAL_CAPACITY, 512_000_000L),
                    () -> ServerConfig.valueOr(ServerConfig.DARMSTADTIUM_FLUX_CRYSTAL_TRANSFER, 5_120_000)));

    /** Every Flux Crystal, the smallest first. */
    public static List<DeferredItem<FluxCrystalItem>> fluxCrystals() {
        return List.of(LEAD_FLUX_CRYSTAL, NICKEL_FLUX_CRYSTAL, SILVER_FLUX_CRYSTAL, LITHIUM_FLUX_CRYSTAL,
                DARMSTADTIUM_FLUX_CRYSTAL);
    }

    /** Carries crystals and keeps the rest of the inventory charged from them. */
    public static final DeferredItem<FluxCouplerItem> FLUX_COUPLER =
            ITEMS.registerItem("flux_coupler", FluxCouplerItem::new);

    /** The tools that live off a Flux Crystal. */
    public static final DeferredItem<TuningDrillItem> TUNING_DRILL = ITEMS.registerItem("tuning_drill", TuningDrillItem::new);
    public static final DeferredItem<ArcCutterItem> ARC_CUTTER = ITEMS.registerItem("arc_cutter", ArcCutterItem::new);
    public static final DeferredItem<ArcCasterItem> ARC_CASTER = ITEMS.registerItem("arc_caster", ArcCasterItem::new);

    public static final DeferredItem<ArcSuitItem> ARC_HELMET = suitPiece("arc_helmet", ArmorItem.Type.HELMET);
    public static final DeferredItem<ArcSuitItem> ARC_CHESTPLATE = suitPiece("arc_chestplate", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<ArcSuitItem> ARC_LEGGINGS = suitPiece("arc_leggings", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<ArcSuitItem> ARC_BOOTS = suitPiece("arc_boots", ArmorItem.Type.BOOTS);

    private static final Map<GearModule, DeferredItem<GearModuleItem>> GEAR_MODULES = new EnumMap<>(GearModule.class);

    static {
        for (GearModule module : GearModule.values()) {
            GEAR_MODULES.put(module, ITEMS.registerItem(module.id() + "_module", properties -> new GearModuleItem(module, properties)));
        }
    }

    /** A block that keeps what is in it on its item. */
    private static DeferredItem<net.minecraft.world.item.BlockItem> store(String id, java.util.function.Supplier<? extends net.minecraft.world.level.block.Block> block) {
        return ITEMS.register(id, () -> new StoreItem(block.get(), new Item.Properties()));
    }

    private static DeferredItem<ArcSuitItem> suitPiece(String id, ArmorItem.Type type) {
        return ITEMS.registerItem(id, properties -> new ArcSuitItem(ModArmorMaterials.ARC_SUIT, type, properties));
    }

    public static DeferredItem<GearModuleItem> gearModule(GearModule module) {
        return GEAR_MODULES.get(module);
    }

    /** The four pieces of the Arc Suit, from the head down. */
    public static List<DeferredItem<ArcSuitItem>> arcSuit() {
        return List.of(ARC_HELMET, ARC_CHESTPLATE, ARC_LEGGINGS, ARC_BOOTS);
    }

    /** Every tool and every piece of the suit. */
    public static List<DeferredItem<? extends Item>> gear() {
        return List.of(TUNING_DRILL, ARC_CUTTER, ARC_CASTER, ARC_HELMET, ARC_CHESTPLATE, ARC_LEGGINGS, ARC_BOOTS);
    }

    /** The item that installs a given upgrade type, so screens can name a slot's contents. */
    public static DeferredItem<UpgradeItem> upgradeItem(UpgradeType type) {
        return switch (type) {
            case ENERGY -> ENERGY_UPGRADE;
            case SPEED -> SPEED_UPGRADE;
            case OVERCLOCK -> OVERCLOCK_UPGRADE;
            case STACK -> STACK_UPGRADE;
        };
    }

    /**
     * Exposes a flux crystal's charge through the standard FE item capability.
     *
     * <p>Only at a stack size of one. That is the convention every battery item follows, and it is
     * what stops a charger from treating a stack of sixty-four as a single cell — the whole stack
     * shares one set of components, so filling "the stack" would fill all of them for the price of
     * one. The {@code Crystal Charger} is the block that does stacks, and it does the arithmetic
     * properly.
     */
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerItem(
                Capabilities.EnergyStorage.ITEM,
                (stack, context) -> stack.getCount() != 1
                        ? null
                        : new ItemEnergyStorage(stack, FluxCrystalItem.capacity(stack),
                                FluxCrystalItem.transferRate(stack)),
                fluxCrystals().stream().map(DeferredItem::get).toArray(Item[]::new));
        event.registerItem(Capabilities.EnergyStorage.ITEM, (stack, context) -> GearPower.door(stack),
                gear().stream().map(DeferredItem::get).filter(item -> ((Gear) item).takesCrystal()).toArray(Item[]::new));
    }

    private ModItems() {
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}
