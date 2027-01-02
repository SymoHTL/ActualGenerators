package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Structure;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.processing.CrudeBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.HeatingCoilBlock;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.recipe.BlastSmeltingRecipe;
import dev.symo.actualgenerators.recipe.BreakUp;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.CrushingRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModOres;
import dev.symo.actualgenerators.registry.ModTags;
import dev.symo.actualgenerators.storage.StorageRing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * What every machine costs at its largest and fully fitted, down to what a player gathers, and
 * how long the machines take to make it.
 *
 * <p>A machine's parts are the machine itself, a full slot of every upgrade it takes and the
 * best tier when it takes one; a multiblock adds every block Build lays for its largest box
 * ({@link MultiblockControllerBlockEntity#previewBounds}, {@link
 * MultiblockControllerBlockEntity#wantedAt}), its coils the hottest, one plain hatch of every
 * kind and way it takes in place of a casing (a redstone hatch is never needed), and a furnace's
 * floor a bucket of Corium a block. Each part is then made by the recipe of ours or vanilla that
 * takes the fewest gathered things, down to what has no recipe: ores and their drops, mob drops,
 * logs, water, lava and the tap's brine. A tool that comes back worn is not counted, and neither
 * is fuel or FE.
 *
 * <p>The time is the machines' own figures for every step, each kind of machine one of them,
 * one after the other: once on the smallest bare machine that runs the step, once on the largest
 * fully fitted one. Crafting by hand is free, and a vanilla furnace's smelts are counted, not
 * timed. The crusher's bonus and its first-run calibration are left out.
 *
 * <p>The assertion is the walk's: no item of ours stays a "gathered" thing unless the overworld
 * lays the block it comes from, so a part no recipe makes is red. The numbers are logged as
 * {@code [bill]} rows, never asserted, as the {@code [balance]} rows are.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class BillTests {
    private static final String PLATFORM = "platform";
    private static final BlockPos PART = new BlockPos(2, 1, 2);
    private static final BlockPos CRUSHER_BARE = new BlockPos(0, 1, 0);
    private static final BlockPos CRUSHER_MAXED = new BlockPos(2, 1, 0);
    private static final BlockPos EBF_BARE = new BlockPos(4, 1, 0);
    private static final BlockPos EBF_MAXED = new BlockPos(0, 1, 4);
    private static final BlockPos REFINERY_BARE = new BlockPos(2, 1, 4);
    private static final BlockPos REFINERY_MAXED = new BlockPos(4, 1, 4);
    private static final BlockPos REACTOR_BARE = new BlockPos(0, 1, 2);
    private static final BlockPos REACTOR_MAXED = new BlockPos(4, 1, 2);
    private static final BlockPos CRUDE = new BlockPos(2, 3, 2);
    private static final BlockPos CHAMBER_BARE = new BlockPos(0, 3, 0);
    private static final BlockPos CHAMBER_MAXED = new BlockPos(4, 3, 0);
    private static final BlockPos COLLIDER_BARE = new BlockPos(0, 3, 4);
    private static final BlockPos COLLIDER_MAXED = new BlockPos(4, 3, 4);

    /** A millibucket counts as a thousandth of a gathered thing when the walk picks a route. */
    private static final double PER_MILLIBUCKET = 1 / 1000.0;

    /**
     * Gathered as they are, though a recipe makes them too: a bill that turned leather into
     * rabbit hide or a magma block into slime and blaze powder would describe nobody's route,
     * and water and lava come out of the world, never out of a plant. Clay and calcite are dug:
     * the Reactor's clay and the chamber's calcite come long after the first furnace's bricks, and
     * are for who builds by the thousand.
     */
    private static final Set<Object> GATHERED = Set.of(Items.LEATHER, Items.MAGMA_BLOCK, Items.CLAY_BALL, Items.CALCITE,
            Fluids.WATER, Fluids.LAVA);

    /**
     * What a thing made only out of itself counts as when it is taken as gathered (a honey
     * bottle, a smithing template): dearer than a thing nothing makes, so the walk takes it only
     * where there is no other way.
     */
    private static final double IN_A_CIRCLE = 4;

    /**
     * The cost tier of every machine, and of the Flux Coupler, which is carried rather than
     * placed: the tier whose gate opens it. The cost climbs exponentially, by about five times a
     * tier. 1 is what comes before the Electric Blast Furnace, 2 the furnace and the plants, 3 what
     * the plants' products open, 4 the Drilling Rig, 5 the Tesla Array.
     */
    private static final Map<String, Integer> COST_TIER = Map.ofEntries(
            Map.entry("crude_blast_furnace", 1),
            Map.entry("corrosion_cell", 1), Map.entry("hydrostatic_generator", 1),
            Map.entry("impact_dynamo", 1), Map.entry("spawner_siphon", 1),
            Map.entry("enchantment_combustor", 1), Map.entry("crystal_charger", 1),
            Map.entry("energy_injector", 1),
            Map.entry("block_shifter", 1), Map.entry("harvester", 1), Map.entry("pump", 1),
            Map.entry("arc_pylon", 3),
            Map.entry("resonance_crusher", 2),
            Map.entry("electric_blast_furnace", 2), Map.entry("refinery", 2), Map.entry("chemical_reactor", 2),
            // The chamber grows in the tap's brine, the rig stands on Extreme Temperature Casing, and
            // the ring takes what both of them bring.
            Map.entry("growth_chamber", 3), Map.entry("drilling_rig", 4), Map.entry("particle_collider", 5),
            Map.entry("geothermal_tap", 3), Map.entry("surge_bank", 3), Map.entry("photovore", 3),
            Map.entry("flux_coupler", 3),
            // One item with all its hatches in it, so its price is all there is to pay. The collider that makes the hole for it is a hurdle two tiers higher.
            Map.entry("containment_cell", 3),
            Map.entry("tesla_array", 5),
            Map.entry("stratum_tank", 2), Map.entry("flux_vault", 3), Map.entry("depot", 2));

    /**
     * Every machine of a cost tier costs at least this many times the dearest of the tier below
     * it, and the dearest of a tier at most {@link #LADDER_CEILING} times: the ladder aims at five
     * times, and the two bounds are half and twice that.
     */
    private static final double LADDER_FLOOR = 2.5;
    private static final double LADDER_CEILING = 10;
    /**
     * A machine that stands lower than its tier: most of a Growth Chamber is Polymer, which is sugar cane, and a crusher gets two
     * sugar out of one. The Resonance Crusher is a small fork of plain casing, which the first steel has to reach. Each floor is just under
     * what the machine costs, so that it falls no further unseen.
     */
    private static final Map<String, Double> LOWER_FLOOR = Map.of("growth_chamber", 2.3, "resonance_crusher", 2.15);
    /** How many of a small machine the ladder has made at once, so that nothing is left over of what comes by the eight. */
    private static final long IN_A_ROW = 64;

    /** What the first Storage Ring costs at most, and how many times the one below each further one. */
    private static final double FIRST_RING = 15;
    private static final double RING_FLOOR = 5;
    private static final double RING_CEILING = 20;
    /** The last grade costs more than things: a black hole to shoot past, and a shot that hits for every Exotic Matter. */
    private static final double LAST_RING_FLOOR = 3;

    @GameTest(template = PLATFORM, timeoutTicks = 100)
    public static void everyMachinesBillComesDownToWhatTheGroundGives(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Ways ways = new Ways(level);
        Makers bare = Makers.place(helper, false);
        Makers maxed = Makers.place(helper, true);
        Set<Item> ground = new HashSet<>();
        for (Block block : OreTests.laidInTheOverworld(level)) {
            ground.add(block.asItem());
            for (ItemStack drop : CraftingTests.drops(level, block)) {
                ground.add(drop.getItem());
            }
        }

        List<String> wrong = new ArrayList<>();
        int machines = 0;
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            if (!(entry.get() instanceof MachineBlock)) {
                continue;
            }
            machines++;
            String name = entry.getId().getPath();
            Parts parts = parts(helper, entry.get());
            Expansion bill = ways.expand(parts.demand());
            for (Object node : bill.gathered().keySet()) {
                if (node instanceof Item item && ours(BuiltInRegistries.ITEM.getKey(item).getNamespace())
                        && !ground.contains(item)) {
                    wrong.add(name + " needs " + BuiltInRegistries.ITEM.getKey(item)
                            + ", which nothing makes out of what the ground gives");
                }
                if (node instanceof Fluid fluid && ours(BuiltInRegistries.FLUID.getKey(fluid).getNamespace())
                        && !fluid.isSame(ModFluids.THERMAL_BRINE.source().get())) {
                    wrong.add(name + " needs " + BuiltInRegistries.FLUID.getKey(fluid)
                            + ", which nothing makes out of what the ground gives");
                }
            }
            Time slow = bill.time(bare);
            Time fast = bill.time(maxed);
            ActualGenerators.LOGGER.info(String.format(Locale.ROOT,
                    "[bill] %s | %s | parts %s | gathered %s | bare %d ticks | maxed %d ticks | smelts %d | waits %s",
                    name, parts.size(), described(parts.demand()), described(bill.gathered()),
                    slow.ticks(), fast.ticks(), slow.smelts(), String.join("; ", slow.cannot())));
            ActualGenerators.LOGGER.info(String.format(Locale.ROOT, "[bill-steps] %s | %s", name,
                    String.join("; ", bill.steps(bare, maxed))));
        }
        ActualGenerators.LOGGER.info(String.format(Locale.ROOT, "[bill-circles] %s",
                ways.onlyInCircles.stream().map(BillTests::nameOf).toList()));
        // What one of each thing of ours costs by the cheapest way, a bucket counted as one thing:
        // the figures a recipe is tuned with.
        for (var entry : ModItems.ITEMS.getEntries()) {
            double each = ways.costOf(entry.get());
            if (Double.isFinite(each)) {
                ActualGenerators.LOGGER.info(String.format(Locale.ROOT, "[bill-unit] %s | %.2f",
                        entry.getId().getPath(), each));
            }
        }
        if (machines == 0) {
            throw new GameTestAssertException("no machine found to bill");
        }
        if (!wrong.isEmpty()) {
            throw new GameTestAssertException(String.join("\n", wrong));
        }
        helper.succeed();
    }

    /**
     * The cost ladder: a multiblock at its largest and fully fitted, a one-block machine alone
     * (its upgrades are the same for every machine and would flatten the ladder), each in items
     * gathered, fluids left out; a carried thing {@link #COST_TIER} names is priced alone with
     * the one-block machines. A small machine is priced as one of {@link #IN_A_ROW}: a recipe gives its
     * bricks by the eight, and what one machine leaves over of them is not its price.
     * Within each of the two, every machine of a cost tier costs at
     * least {@link #LADDER_FLOOR} times the dearest machine of the nearest tier below that has
     * one ({@link #LOWER_FLOOR} for those it names), and the dearest at most {@link #LADDER_CEILING} times; a machine with no tier is red.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 100)
    public static void everyCostTierCostsSeveralTimesTheOneBelow(GameTestHelper helper) {
        Ways ways = new Ways(helper.getLevel());
        List<String> wrong = new ArrayList<>();
        Map<Boolean, java.util.TreeMap<Integer, List<Priced>>> ladders = new HashMap<>();
        Set<String> machines = new HashSet<>();
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            if (!(entry.get() instanceof MachineBlock)) {
                continue;
            }
            String name = entry.getId().getPath();
            machines.add(name);
            Parts parts = parts(helper, entry.get());
            long items = parts.multiblock() ? gatheredItems(ways, parts.demand()) : gatheredForOne(ways, entry.get().asItem());
            Integer tier = COST_TIER.get(name);
            ActualGenerators.LOGGER.info(String.format(Locale.ROOT, "[ladder] %s | tier %s | %s | %d items",
                    name, tier == null ? "none" : tier, parts.multiblock() ? "multiblock" : "one block", items));
            if (tier == null) {
                wrong.add(name + " has no cost tier in BillTests.COST_TIER");
                continue;
            }
            ladders.computeIfAbsent(parts.multiblock(), key -> new java.util.TreeMap<>())
                    .computeIfAbsent(tier, key -> new ArrayList<>()).add(new Priced(name, tier, items));
        }
        for (var named : COST_TIER.entrySet()) {
            String name = named.getKey();
            if (machines.contains(name)) {
                continue;
            }
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, name);
            if (!BuiltInRegistries.ITEM.containsKey(id)) {
                wrong.add("BillTests.COST_TIER names " + name + ", which is nothing of ours");
                continue;
            }
            long items = gatheredForOne(ways, BuiltInRegistries.ITEM.get(id));
            ActualGenerators.LOGGER.info(String.format(Locale.ROOT, "[ladder] %s | tier %d | carried | %d items",
                    name, named.getValue(), items));
            ladders.computeIfAbsent(false, key -> new java.util.TreeMap<>())
                    .computeIfAbsent(named.getValue(), key -> new ArrayList<>())
                    .add(new Priced(name, named.getValue(), items));
        }
        for (var ladder : ladders.values()) {
            Priced below = null;
            for (List<Priced> tier : ladder.values()) {
                Priced dearest = tier.stream().max(Comparator.comparingLong(Priced::items)).orElseThrow();
                if (below != null) {
                    for (Priced machine : tier) {
                        double floor = LOWER_FLOOR.getOrDefault(machine.name(), LADDER_FLOOR);
                        if (machine.items() < floor * below.items()) {
                            wrong.add(String.format(Locale.ROOT, "%s costs under %s times %s", machine, floor, below));
                        } else if (floor < LADDER_FLOOR && machine.items() >= LADDER_FLOOR * below.items()) {
                            wrong.add(machine + " is high enough for its tier: take it out of BillTests.LOWER_FLOOR");
                        }
                    }
                    if (dearest.items() > LADDER_CEILING * below.items()) {
                        wrong.add(String.format(Locale.ROOT, "%s costs over %s times %s", dearest, LADDER_CEILING, below));
                    }
                }
                below = dearest;
            }
        }
        if (!wrong.isEmpty()) {
            throw new GameTestAssertException(String.join("\n", wrong));
        }
        helper.succeed();
    }

    /** What one of these costs when {@link #IN_A_ROW} are made. */
    private static long gatheredForOne(Ways ways, Item item) {
        return Math.round(gatheredItems(ways, Map.of(item, IN_A_ROW)) / (double) IN_A_ROW);
    }

    /**
     * A Depot can be a base's first store: the controller, a Crate, its casing, its glass and its hatches are made of
     * nothing that only comes after steel. Mutation: Polymer in the recipe of the Crate, with {@code runData}.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 100)
    public static void aFirstDepotNeedsNothingThatComesAfterSteel(GameTestHelper helper) {
        Ways ways = new Ways(helper.getLevel());
        Map<Object, Long> demand = new LinkedHashMap<>();
        for (Block part : List.of(ModBlocks.DEPOT.get(), ModBlocks.CRATE.get(), ModBlocks.MACHINE_CASING.get(), ModBlocks.FLUX_GLASS.get(),
                ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NONE).get(), ModBlocks.hatch(HatchKind.ITEM, HatchDirection.OUTPUT, MachineTier.NONE).get())) {
            demand.put(part.asItem(), 1L);
        }
        Expansion bill = ways.expand(demand);
        Set<Object> used = new HashSet<>(bill.gathered().keySet());
        bill.runs().keySet().forEach(way -> used.addAll(way.outputs().keySet()));
        helper.assertTrue(used.stream().anyMatch(node -> node instanceof Item item && new ItemStack(item).is(ModTags.Items.INGOTS_STEEL)),
                "steel is in it, or the bill was not read: " + used);
        List<String> late = used.stream().filter(node -> node instanceof Item item && (item == ModItems.POLYMER.get() || item == ModItems.POLYMER_DECKING.get()
                || new ItemStack(item).is(ModOres.WOLFRAMITE.ingots()) || new ItemStack(item).is(ModOres.BAUXITE.ingots()))).map(BillTests::nameOf).sorted().toList();
        helper.assertTrue(late.isEmpty(), "a first Depot is made of " + late);
        helper.succeed();
    }

    /**
     * The ladder of the Storage Rings: each costs {@link #RING_FLOOR} to {@link #RING_CEILING} times the one
     * below it, the first no more than {@link #FIRST_RING} things gathered. Logs what the band of every size costs.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 100)
    public static void everyStorageRingCostsSeveralTimesTheOneBelow(GameTestHelper helper) {
        Ways ways = new Ways(helper.getLevel());
        List<String> wrong = new ArrayList<>();
        double below = 0;
        for (StorageRing ring : StorageRing.values()) {
            Item item = ModItems.STORAGE_RINGS.get(ring).get();
            double each = ways.costOf(item);
            if (!ways.byOutput.containsKey(item)) {
                wrong.add(ring + " is made by nothing");
                continue;
            }
            StringBuilder bands = new StringBuilder();
            for (int size = 3; size <= 9; size += 2) {
                long rings = 4L * (size - 1);
                bands.append(String.format(Locale.ROOT, " | %d wide, %d rings: %d items", size, rings,
                        gatheredItems(ways, Map.of(item, rings))));
            }
            StringBuilder made = new StringBuilder();
            Object part = item;
            for (int step = 0; step < 6 && ways.chosen.get(part) != null; step++) {
                Object dearest = null;
                for (Input input : ways.chosen.get(part).inputs()) {
                    Object pick = ways.pick(input);
                    made.append(String.format(Locale.ROOT, " %dx %s %.2f,", input.amount(), nameOf(pick), ways.costOf(pick)));
                    dearest = dearest == null || ways.costOf(pick) > ways.costOf(dearest) ? pick : dearest;
                }
                made.append(" |");
                part = dearest;
            }
            ActualGenerators.LOGGER.info(String.format(Locale.ROOT, "[band] %s | each %.2f%s | of%s", ring, each, bands, made));
            double floor = ring == StorageRing.EXOTIC_MATTER ? LAST_RING_FLOOR : RING_FLOOR;
            if (below == 0 ? each > FIRST_RING : each < floor * below || each > RING_CEILING * below) {
                wrong.add(String.format(Locale.ROOT, "a %s ring costs %.2f things gathered, the one below %.2f", ring, each, below));
            }
            below = each;
        }
        if (!wrong.isEmpty()) {
            throw new GameTestAssertException(String.join("\n", wrong));
        }
        helper.succeed();
    }

    /** What a player gathers for {@code demand}, in items: fluids left out. */
    private static long gatheredItems(Ways ways, Map<Object, Long> demand) {
        long items = 0;
        for (var gathered : ways.expand(demand).gathered().entrySet()) {
            if (gathered.getKey() instanceof Item) {
                items += gathered.getValue();
            }
        }
        return items;
    }

    private record Priced(String name, int tier, long items) {
        @Override
        public String toString() {
            return String.format(Locale.ROOT, "%s (cost tier %d, %d items)", name, tier, items);
        }
    }

    // ------------------------------------------------------------------ parts

    private record Parts(String size, Map<Object, Long> demand, boolean multiblock) {
    }

    /** The machine at its largest and fully fitted, part by part. */
    private static Parts parts(GameTestHelper helper, Block block) {
        helper.setBlock(PART, Blocks.AIR);
        helper.setBlock(PART, block);
        MachineBlockEntity machine = (MachineBlockEntity) helper.getBlockEntity(PART);
        Map<Object, Long> demand = new LinkedHashMap<>();
        demand.put(block.asItem(), 1L);
        for (UpgradeType type : UpgradeType.all()) {
            int most = machine.maxUpgrades(type);
            if (most > 0) {
                demand.merge(ModItems.upgradeItem(type).get(), (long) most, Long::sum);
            }
        }
        if (machine.acceptsTier()) {
            demand.merge(ModItems.ULTIMATE_TIER_UPGRADE.get(), 1L, Long::sum);
        }
        if (!(machine instanceof MultiblockControllerBlockEntity controller)) {
            return new Parts("one block", demand, false);
        }
        if (!controller.isBuiltOfBlocks()) {
            return new Parts("as one item", demand, true);
        }
        for (Extent extent : controller.sliders()) {
            controller.setPreviewSize(extent, controller.sliderMax(extent));
        }
        BlockPos[] box = controller.previewBounds();
        HeatingCoilBlock hottest = hottestCoil();
        Map<Block, Long> blocks = new LinkedHashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(box[0], box[1])) {
            if (pos.equals(controller.getBlockPos())) {
                continue;
            }
            Block wanted = controller.wantedAt(box[0], box[1], pos);
            if (wanted instanceof HeatingCoilBlock) {
                wanted = hottest;
            }
            if (wanted != null) {
                blocks.merge(wanted, 1L, Long::sum);
            }
        }
        long hatches = 0;
        for (HatchKind kind : List.of(HatchKind.ITEM, HatchKind.FLUID, HatchKind.ENERGY)) {
            for (HatchDirection direction : HatchDirection.values()) {
                if (controller.acceptsHatch(kind, direction)) {
                    demand.merge(ModItems.HATCH_ITEMS.get(kind).get(direction).get(MachineTier.NONE).get(), 1L, Long::sum);
                    hatches++;
                }
            }
        }
        // A hatch takes a casing's place in the wall.
        long casings = blocks.getOrDefault(controller.shellCasing(), 0L);
        if (casings > 0) {
            blocks.put(controller.shellCasing(), Math.max(0, casings - hatches));
        }
        blocks.forEach((wanted, count) -> demand.merge(wanted.asItem(), count, Long::sum));
        String size = controller.sizeName(controller.previewSize(Extent.WIDTH), controller.previewSize(Extent.HEIGHT),
                controller.previewSize(Extent.DEPTH)).getString();
        return new Parts(size, demand, true);
    }

    private static HeatingCoilBlock hottestCoil() {
        return coils().getLast();
    }

    /** Every grade of coil, coolest first. */
    private static List<HeatingCoilBlock> coils() {
        List<HeatingCoilBlock> coils = new ArrayList<>();
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            if (entry.get() instanceof HeatingCoilBlock coil) {
                coils.add(coil);
            }
        }
        coils.sort(Comparator.comparingInt(HeatingCoilBlock::heat));
        return coils;
    }

    // ------------------------------------------------------------------ the machines that make it

    /** One column's machines: the smallest bare ones, or the largest fully fitted. */
    private record Makers(boolean maxed, ResonanceCrusherBlockEntity crusher, ElectricBlastFurnaceBlockEntity furnace,
                          int furnaceInterior, Map<Kind, ChemicalPlantBlockEntity> plants, int crudeInterior, int crudeHeight) {

        static Makers place(GameTestHelper helper, boolean maxed) {
            ResonanceCrusherBlockEntity crusher = (ResonanceCrusherBlockEntity) machine(helper, maxed ? CRUSHER_MAXED : CRUSHER_BARE,
                    ModBlocks.RESONANCE_CRUSHER.get(), maxed);
            ElectricBlastFurnaceBlockEntity furnace = (ElectricBlastFurnaceBlockEntity) machine(helper,
                    maxed ? EBF_MAXED : EBF_BARE, ModBlocks.ELECTRIC_BLAST_FURNACE.get(), maxed);
            Map<Kind, ChemicalPlantBlockEntity> plants = Map.of(
                    Kind.REFINE, (ChemicalPlantBlockEntity) machine(helper,
                            maxed ? REFINERY_MAXED : REFINERY_BARE, ModBlocks.REFINERY.get(), maxed),
                    Kind.REACT, (ChemicalPlantBlockEntity) machine(helper,
                            maxed ? REACTOR_MAXED : REACTOR_BARE, ModBlocks.CHEMICAL_REACTOR.get(), maxed),
                    Kind.GROW, (ChemicalPlantBlockEntity) machine(helper,
                            maxed ? CHAMBER_MAXED : CHAMBER_BARE, ModBlocks.GROWTH_CHAMBER.get(), maxed),
                    Kind.COLLIDE, (ChemicalPlantBlockEntity) machine(helper,
                            maxed ? COLLIDER_MAXED : COLLIDER_BARE, ModBlocks.PARTICLE_COLLIDER.get(), maxed));
            CrudeBlastFurnaceBlockEntity crude = (CrudeBlastFurnaceBlockEntity) machine(helper, CRUDE,
                    ModBlocks.CRUDE_BLAST_FURNACE.get(), false);
            Structure crudeBox = box(crude, false);
            return new Makers(maxed, crusher, furnace, box(furnace, maxed).interior(), plants,
                    crudeBox.interior(), crudeBox.sizeY());
        }

        private static MachineBlockEntity machine(GameTestHelper helper, BlockPos pos, Block block, boolean maxed) {
            helper.setBlock(pos, Blocks.AIR);
            helper.setBlock(pos, block);
            MachineBlockEntity machine = (MachineBlockEntity) helper.getBlockEntity(pos);
            EnergyBalanceTests.fit(machine, maxed);
            // Running without a break, as a machine making a long bill does: the ramp at its top.
            EnergyBalanceTests.prime(machine);
            return machine;
        }

        /** The controller's box at its smallest or largest, as Build would lay it. */
        private static Structure box(MultiblockControllerBlockEntity controller, boolean largest) {
            for (Extent extent : controller.sliders()) {
                controller.setPreviewSize(extent, largest ? controller.sliderMax(extent) : controller.sliderMin(extent));
            }
            BlockPos[] box = controller.previewBounds();
            return new Structure(box[0], box[1], List.of(), List.of());
        }

        /** Operations a lot and ticks an operation for one run of a step, or null where no machine of the column runs it. */
        long[] rate(Way way) {
            Recipe<?> recipe = way.holder().value();
            return switch (way.kind()) {
                case CRUSH -> new long[]{crusher.batchFor(crusher.operationsAt(
                        maxed ? ResonanceCrusherBlockEntity.MAX_STOP : ResonanceCrusherBlockEntity.MIN_STOP)),
                        crusher.ticksForOperation(ResonanceCrusherBlockEntity.knownTicks((CrushingRecipe) recipe))};
                case BLAST -> blast((BlastSmeltingRecipe) recipe);
                case REFINE, REACT, GROW, COLLIDE -> plant(plants.get(way.kind()), (ChemicalRecipe) recipe);
                case CRAFT, SMELT -> new long[]{1, 0};
            };
        }

        /** The smallest box that runs it bare, the largest fitted: a small ring is too slow for some of a collider's recipes. */
        private long[] plant(ChemicalPlantBlockEntity plant, ChemicalRecipe recipe) {
            int stop = maxed ? ChemicalPlantBlockEntity.MAX_STOP : ChemicalPlantBlockEntity.MIN_STOP;
            plant.setPreviewSize(Extent.WIDTH, stop);
            while (!plant.reaches(recipe.beam())) {
                if (stop == ChemicalPlantBlockEntity.MAX_STOP) {
                    return null;
                }
                plant.setPreviewSize(Extent.WIDTH, ++stop);
            }
            int[] pace = plant.rateFor(recipe.beam());
            return new long[]{plant.batchFor(plant.operationsAt(stop)), plant.ticksForOperation(
                    ChemicalPlantBlockEntity.ticksAt(ChemicalPlantBlockEntity.lotTicksFor(recipe), pace[0], pace[1]))};
        }

        /**
         * A blast recipe bare runs in the Crude Blast Furnace when it needs no more heat than that
         * gives, else in the smallest Electric Blast Furnace on the first coil hot enough; fitted,
         * every one runs in the largest on the hottest coil.
         */
        private long[] blast(BlastSmeltingRecipe recipe) {
            if (!maxed && recipe.heat() <= 1) {
                return new long[]{CrudeBlastFurnaceBlockEntity.batchFor(crudeInterior),
                        CrudeBlastFurnaceBlockEntity.ticksAtHeight(recipe.ticks(), crudeHeight)};
            }
            HeatingCoilBlock coil = null;
            for (HeatingCoilBlock grade : coils()) {
                if (grade.heat() >= recipe.heat()) {
                    coil = grade;
                    if (!maxed) {
                        break;
                    }
                }
            }
            if (coil == null) {
                return null;
            }
            return new long[]{furnace.batchFor(furnaceInterior), furnace.ticksForOperation(
                    ElectricBlastFurnaceBlockEntity.ticksAtHeat(recipe.ticks(), recipe.heat(), coil.heat()))};
        }
    }

    private record Time(long ticks, long smelts, List<String> cannot) {
    }

    // ------------------------------------------------------------------ the recipes

    private enum Kind {
        CRAFT, SMELT, CRUSH, BLAST, REFINE, REACT, GROW, COLLIDE
    }

    /** One choice among options (a tag, or a fluid tag), so many of it a run. */
    private record Input(List<Object> options, long amount) {
    }

    private record Way(Kind kind, RecipeHolder<?> holder, List<Input> inputs, Map<Object, Long> outputs) {
    }

    /** Every recipe of a kind a player runs without another mod's machine, by what it makes. */
    private static final class Ways {
        private final Map<Object, List<Way>> byOutput = new HashMap<>();
        private final Map<Object, Double> cost = new HashMap<>();
        private final Map<Object, Way> chosen = new HashMap<>();
        /** Things a recipe makes only out of themselves, taken as gathered. */
        final Set<Object> onlyInCircles = new java.util.TreeSet<>(Comparator.comparing(BillTests::nameOf));

        Ways(ServerLevel level) {
            List<Way> all = new ArrayList<>();
            for (RecipeHolder<?> holder : level.getRecipeManager().getRecipes()) {
                String namespace = holder.id().getNamespace();
                if (!namespace.equals("minecraft") && !ours(namespace)) {
                    continue;
                }
                Way way = way(level, holder);
                if (way != null) {
                    all.add(way);
                }
            }
            // No recipe makes Exotic Matter: a pebble shot past a black hole does, one of it where the shot is right.
            level.getRecipeManager().byKey(BuiltInRegistries.ITEM.getKey(ModItems.COMPOUND_PEBBLE.get())).ifPresent(pebble ->
                    all.add(new Way(Kind.CRAFT, pebble, List.of(new Input(List.of(ModItems.COMPOUND_PEBBLE.get()), 1)), Map.of(ModItems.EXOTIC_MATTER.get(), 1L))));
            for (Way way : all) {
                if (unpacks(way, all)) {
                    continue;
                }
                for (Object output : way.outputs().keySet()) {
                    byOutput.computeIfAbsent(output, key -> new ArrayList<>()).add(way);
                }
            }
            GATHERED.forEach(byOutput::remove);
            // A circle of vanilla things is let go first: a thing of ours caught only behind one
            // gets its way then, and one of ours still in a circle after is the test's red.
            while (true) {
                cheapest();
                List<Object> stuck = new ArrayList<>();
                for (Object node : byOutput.keySet()) {
                    if (!cost.containsKey(node)) {
                        stuck.add(node);
                    }
                }
                List<Object> vanilla = stuck.stream().filter(node -> !ours(namespaceOf(node))).toList();
                List<Object> letGo = vanilla.isEmpty() ? stuck : vanilla;
                if (letGo.isEmpty()) {
                    break;
                }
                for (Object node : letGo) {
                    byOutput.remove(node);
                    onlyInCircles.add(node);
                }
            }
        }

        /**
         * A block or a lump undone into its nine: the packing has a recipe back, and a bill that
         * mined raw iron blocks to undo them would describe nobody's route. An ingot is made by more than its
         * nuggets, so a nugget costs its ninth.
         */
        private static boolean unpacks(Way way, List<Way> all) {
            if (way.kind() != Kind.CRAFT || way.inputs().size() != 1 || way.inputs().getFirst().amount() != 1
                    || way.outputs().size() != 1 || way.outputs().values().iterator().next() < 2) {
                return false;
            }
            Object made = way.outputs().keySet().iterator().next();
            boolean packed = false;
            for (Way back : all) {
                if (back.outputs().keySet().stream().noneMatch(way.inputs().getFirst().options()::contains)) {
                    continue;
                }
                if (back.kind() != Kind.CRAFT || !back.inputs().stream().allMatch(input -> input.options().contains(made))) {
                    return false;
                }
                packed = true;
            }
            return packed;
        }

        /** The cheapest way to each thing, in gathered things, until nothing gets cheaper. */
        private void cheapest() {
            boolean cheaper = true;
            for (int pass = 0; cheaper && pass < 64; pass++) {
                cheaper = false;
                for (var entry : byOutput.entrySet()) {
                    for (Way way : entry.getValue()) {
                        double total = 0;
                        for (Input input : way.inputs()) {
                            total += input.amount() * costOf(pick(input));
                        }
                        double each = total / way.outputs().get(entry.getKey());
                        Object node = entry.getKey();
                        if (each < costOf(node) * (1 - 1e-9) && !reaches(way, node, new HashSet<>())) {
                            cost.put(node, each);
                            chosen.put(node, way);
                            cheaper = true;
                        }
                    }
                }
            }
        }

        private static Way way(ServerLevel level, RecipeHolder<?> holder) {
            Recipe<?> recipe = holder.value();
            RecipeType<?> type = recipe.getType();
            List<Input> inputs = new ArrayList<>();
            Map<Object, Long> outputs = new LinkedHashMap<>();
            Kind kind;
            if (type == RecipeType.CRAFTING) {
                if (recipe.isSpecial() || !(recipe instanceof CraftingRecipe)) {
                    return null;
                }
                kind = Kind.CRAFT;
                for (Ingredient ingredient : recipe.getIngredients()) {
                    addItem(inputs, ingredient, 1);
                }
            } else if (type == RecipeType.SMELTING) {
                kind = Kind.SMELT;
                addItem(inputs, recipe.getIngredients().getFirst(), 1);
            } else if (recipe instanceof CrushingRecipe crushing) {
                kind = Kind.CRUSH;
                addItem(inputs, crushing.input(), crushing.inputCount());
            } else if (recipe instanceof BlastSmeltingRecipe blast) {
                kind = Kind.BLAST;
                sized(inputs, blast.ingredients(), blast.fluidIngredients());
                blast.results().forEach(result -> outputs.merge(result.getItem(), (long) result.getCount(), Long::sum));
                blast.fluidResults().forEach(result -> outputs.merge(result.getFluid(), (long) result.getAmount(), Long::sum));
            } else if (recipe instanceof ChemicalRecipe chemical) {
                if (chemical.outcome() == ChemicalRecipe.Outcome.BREAK_UP) {
                    // It names nothing it takes: any pair of a slower recipe is broken up by it.
                    chemical = BreakUp.shown(chemical, level.getRecipeManager());
                }
                switch (chemical.kind()) {
                    case REFINING -> kind = Kind.REFINE;
                    case REACTING -> kind = Kind.REACT;
                    case GROWING -> kind = Kind.GROW;
                    case COLLIDING -> kind = Kind.COLLIDE;
                    default -> {
                        // An ore out of the ground is gathered whoever brings it up: a rig that
                        // drills it for mud would make every bill nought.
                        return null;
                    }
                }
                sized(inputs, chemical.ingredients(), chemical.fluidIngredients());
                chemical.results().forEach(result -> outputs.merge(result.getItem(), (long) result.getCount(), Long::sum));
                chemical.fluidResults().forEach(result -> outputs.merge(result.getFluid(), (long) result.getAmount(), Long::sum));
            } else {
                return null;
            }
            if (outputs.isEmpty()) {
                ItemStack result = recipe.getResultItem(level.registryAccess());
                if (result.isEmpty()) {
                    return null;
                }
                outputs.put(result.getItem(), (long) result.getCount());
            }
            return new Way(kind, holder, inputs, outputs);
        }

        private static void sized(List<Input> inputs, List<SizedIngredient> items, List<SizedFluidIngredient> fluids) {
            for (SizedIngredient ingredient : items) {
                addItem(inputs, ingredient.ingredient(), ingredient.count());
            }
            for (SizedFluidIngredient ingredient : fluids) {
                List<Object> options = new ArrayList<>();
                for (FluidStack option : ingredient.getFluids()) {
                    Fluid fluid = still(option.getFluid());
                    if (!options.contains(fluid)) {
                        options.add(fluid);
                    }
                }
                preferOursAndVanilla(options);
                if (!options.isEmpty()) {
                    inputs.add(new Input(options, ingredient.amount()));
                }
            }
        }

        /**
         * An item ingredient: a tool that comes back worn is not counted, and a bucket of a fluid
         * is the fluid, the bucket coming back.
         */
        private static void addItem(List<Input> inputs, Ingredient ingredient, long count) {
            if (ingredient.isEmpty()) {
                return;
            }
            ItemStack[] options = ingredient.getItems();
            if (options.length > 0 && java.util.Arrays.stream(options).allMatch(ItemStack::isDamageableItem)) {
                return;
            }
            List<Object> picks = new ArrayList<>();
            long millibuckets = 0;
            for (ItemStack option : options) {
                FluidStack held = option.is(Items.BUCKET) ? FluidStack.EMPTY
                        : FluidUtil.getFluidContained(option).orElse(FluidStack.EMPTY);
                Object pick = held.isEmpty() ? option.getItem() : still(held.getFluid());
                if (!held.isEmpty()) {
                    millibuckets = held.getAmount();
                }
                if (!option.is(Items.BARRIER) && !picks.contains(pick)) {
                    picks.add(pick);
                }
            }
            preferOursAndVanilla(picks);
            if (!picks.isEmpty()) {
                inputs.add(new Input(picks, millibuckets > 0 ? count * millibuckets : count));
            }
        }

        private static Fluid still(Fluid fluid) {
            return fluid instanceof FlowingFluid flowing ? flowing.getSource() : fluid;
        }

        /** A tag's own and vanilla members when it has any: the bill is this mod's, not the pack's. */
        private static void preferOursAndVanilla(List<Object> options) {
            List<Object> home = options.stream().filter(option -> {
                String namespace = namespaceOf(option);
                return namespace.equals("minecraft") || ours(namespace);
            }).toList();
            if (!home.isEmpty()) {
                options.retainAll(home);
            }
        }

        /** Whether making the way's inputs comes round to the node again. */
        private boolean reaches(Way way, Object node, Set<Object> seen) {
            for (Input input : way.inputs()) {
                Object pick = pick(input);
                if (pick.equals(node)) {
                    return true;
                }
                Way next = chosen.get(pick);
                if (next != null && seen.add(pick) && reaches(next, node, seen)) {
                    return true;
                }
            }
            return false;
        }

        private double costOf(Object node) {
            Double known = cost.get(node);
            if (known != null) {
                return known;
            }
            if (byOutput.containsKey(node)) {
                return Double.POSITIVE_INFINITY;
            }
            double each = onlyInCircles.contains(node) ? IN_A_CIRCLE : 1;
            return node instanceof Fluid ? each * PER_MILLIBUCKET : each;
        }

        private Object pick(Input input) {
            Object best = input.options().getFirst();
            for (Object option : input.options()) {
                if (costOf(option) < costOf(best)) {
                    best = option;
                }
            }
            return best;
        }

        /** The parts made down to what is gathered: every recipe run so many times. */
        Expansion expand(Map<Object, Long> demand) {
            List<Object> order = new ArrayList<>();
            Set<Object> seen = new HashSet<>();
            for (Object node : demand.keySet()) {
                visit(node, seen, order);
            }
            Map<Object, Long> need = new HashMap<>(demand);
            Map<Object, Long> spare = new HashMap<>();
            Map<Object, Long> gathered = new LinkedHashMap<>();
            Map<Way, Long> runs = new LinkedHashMap<>();
            // Every user of a thing comes before it, so its whole need is known when it is made.
            for (Object node : order.reversed()) {
                long wanted = need.getOrDefault(node, 0L) - spare.getOrDefault(node, 0L);
                if (wanted <= 0) {
                    continue;
                }
                Way way = chosen.get(node);
                if (way == null) {
                    gathered.merge(node, wanted, Long::sum);
                    continue;
                }
                long times = Math.ceilDiv(wanted, way.outputs().get(node));
                runs.merge(way, times, Long::sum);
                for (Input input : way.inputs()) {
                    need.merge(pick(input), input.amount() * times, Long::sum);
                }
                for (var output : way.outputs().entrySet()) {
                    long made = output.getValue() * times;
                    spare.merge(output.getKey(), output.getKey().equals(node) ? made - wanted : made, Long::sum);
                }
            }
            return new Expansion(gathered, runs);
        }

        private void visit(Object node, Set<Object> seen, List<Object> order) {
            if (!seen.add(node)) {
                return;
            }
            Way way = chosen.get(node);
            if (way != null) {
                for (Input input : way.inputs()) {
                    visit(pick(input), seen, order);
                }
            }
            order.add(node);
        }
    }

    private record Expansion(Map<Object, Long> gathered, Map<Way, Long> runs) {

        /** Every step on this column's machines, one machine of a kind, one step after the other. */
        Time time(Makers makers) {
            long ticks = 0;
            long smelts = 0;
            List<String> cannot = new ArrayList<>();
            for (var step : runs.entrySet()) {
                Way way = step.getKey();
                if (way.kind() == Kind.SMELT) {
                    smelts += step.getValue();
                    continue;
                }
                long[] rate = makers.rate(way);
                if (rate == null) {
                    cannot.add(way.holder().id().toString());
                    continue;
                }
                ticks += Math.ceilDiv(step.getValue(), Math.max(1, rate[0])) * rate[1];
            }
            return new Time(ticks, smelts, cannot);
        }

        List<String> steps(Makers bare, Makers maxed) {
            List<String> out = new ArrayList<>();
            for (var step : runs.entrySet()) {
                Way way = step.getKey();
                long[] slow = bare.rate(way);
                long[] fast = maxed.rate(way);
                out.add(String.format(Locale.ROOT, "%s %s x%d (bare %s, maxed %s)", way.kind().name().toLowerCase(Locale.ROOT),
                        way.holder().id(), step.getValue(), ticksOf(step.getValue(), slow), ticksOf(step.getValue(), fast)));
            }
            return out;
        }

        private static String ticksOf(long runs, long[] rate) {
            return rate == null ? "none" : Math.ceilDiv(runs, Math.max(1, rate[0])) * rate[1] + "t";
        }
    }

    // ------------------------------------------------------------------ writing it down

    private static String described(Map<Object, Long> things) {
        List<String> out = new ArrayList<>();
        things.forEach((node, count) -> {
            if (count > 0) {
                out.add(nameOf(node) + (node instanceof Fluid ? " " + count + " mB" : " x" + count));
            }
        });
        return String.join(", ", out);
    }

    private static String namespaceOf(Object node) {
        return node instanceof Fluid fluid
                ? BuiltInRegistries.FLUID.getKey(fluid).getNamespace()
                : BuiltInRegistries.ITEM.getKey((Item) node).getNamespace();
    }

    private static String nameOf(Object node) {
        return node instanceof Fluid fluid
                ? BuiltInRegistries.FLUID.getKey(fluid).toString()
                : BuiltInRegistries.ITEM.getKey((Item) node).toString();
    }

    private static boolean ours(String namespace) {
        return namespace.equals(ActualGenerators.MODID);
    }
}
