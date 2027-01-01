package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.PipeBenchmark.Clock;
import dev.symo.actualgenerators.gametest.PipeBenchmark.Samples;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Future;

/**
 * A factory somebody would build: Applied Energistics 2 crafts a thousand 256k ME Item Storage Cells on 250 Circuit Slicers
 * and 250 Crystal Assemblers of Extended AE, {@code ./gradlew runGameTestServer -Pbench=cells:pads}. What is compared is what
 * stands between the ME system and those five hundred machines: our Logic Pads, Logistics Network's nodes, and, to tell what
 * AE2 and the machines cost by themselves, the harness, which carries between two ticks and costs none.
 *
 * <p>Everything raw is in the system before the order. The slicers print circuits, the assemblers make processors of them,
 * and what a crafting table does goes to Extended Molecular Assemblers, the same for every mover. The machines are on the ME
 * network by cable, which is what gives them power and their ticks. The prints and the processors are carried by the mover,
 * to the machines and back into the system through one ME Interface.
 *
 * <p>Every mover is built by the clicks a player makes and set as its own guide says; {@code knowledge/pipe-benchmark.md} has
 * the settings and what is not equal. Somebody stands near the whole time and is sent what a game is sent.
 *
 * <p>Nothing here asserts a time. A run fails when it is no measurement: an order that is not finished says where it stuck,
 * and one that is finished is weighed, the system before and after against the crafts AE2 planned, item by item.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class CellsBenchmark {
    /** The scenario's name, in {@code -Pbench=cells} and in every row. */
    static final String CELLS = "cells";
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final int ORDER = 1_000;
    /** The order nobody times, so that every piece of code has run before one is timed. */
    private static final int PRACTICE = 100;
    /**
     * Ticks into the practice at which the factory is saved once. What AE2 writes of a CPU at work is code that nobody has run before,
     * and the game saves a factory in the very tick it starts in: loading that code stood with 5.6 ms in the longest tick of an order, once
     * in the life of a server and whatever moved the items (2027-01-01).
     */
    private static final int SAVED_AFTER = 20;
    /** Of either machine: walls of twenty-five by ten. */
    private static final int WIDE = 25;
    private static final int HIGH = 10;
    /** Acceleration Cards a machine has: a craft takes it 41 ticks. */
    private static final int CARDS = 2;
    private static final int ASSEMBLER_CARDS = 5;

    private static final int WARMUP = 300;
    private static final int TICKS = 400;
    /** Ticks after an order before the system is weighed. */
    private static final int REST = 100;
    /** An order that has not got on for so many ticks is stuck. */
    private static final int STUCK = 1_000;
    private static final int LONGEST_ORDER = 14_000;
    /** AE2 works an order out on a thread of its own and a little of every tick, and the ticks do not wait for the clock then. */
    private static final int LONGEST_PLAN = 20_000;
    private static final int LOOK_EVERY = 10;
    private static final int TELL_EVERY = 500;
    private static final int NO_AUTOSAVE = 100_000;
    private static final int TIMEOUT = 200_000;
    private static final int MESSAGE = 900;

    private static final String EXTENDED = "com.glodblock.github.extendedae.common.tileentities.";
    private static final String SLICER = EXTENDED + "TileCircuitCutter";
    private static final String CRYSTAL_ASSEMBLER = EXTENDED + "TileCrystalAssembler";
    private static final String CRAFTER = EXTENDED + "TileExMolecularAssembler";
    private static final String CPU_CLUSTER = "appeng.me.cluster.implementations.CraftingCPUCluster";
    private static final String CPU_LOGIC = "appeng.crafting.execution.CraftingCpuLogic";
    private static final String CPU_PROGRESS = "appeng.crafting.execution.ElapsedTimeTracker";

    private static final String PRINTED_LOGIC = "ae2:printed_logic_processor";
    private static final String PRINTED_CALCULATION = "ae2:printed_calculation_processor";
    private static final String PRINTED_SILICON = "ae2:printed_silicon";
    private static final String LOGIC = "ae2:logic_processor";
    private static final String CALCULATION = "ae2:calculation_processor";
    private static final String QUARTZ_BLOCK = "ae2:quartz_block";
    private static final String SILICON_BLOCK = "extendedae:silicon_block";
    private static final String CELL = "ae2:item_storage_cell_256k";
    /** What a crafting table does for a cell, by recipe. */
    private static final List<String> CRAFTS = List.of("item_storage_components_cell_1k_part", "item_storage_components_cell_4k_part",
            "item_storage_components_cell_16k_part", "item_storage_components_cell_64k_part", "item_storage_components_cell_256k_part",
            "item_storage_cell_256k");
    /** What is raw in all of this and how much of it a cell takes, rounded up. */
    private static final Map<String, Integer> RAW = raw();

    private CellsBenchmark() {
    }

    private static Map<String, Integer> raw() {
        Map<String, Integer> raw = new LinkedHashMap<>();
        raw.put("minecraft:gold_block", 9);
        raw.put(QUARTZ_BLOCK, 10);
        raw.put(SILICON_BLOCK, 14);
        raw.put("minecraft:redstone", 556);
        raw.put("ae2:certus_quartz_crystal", 324);
        raw.put("ae2:quartz_glass", 42);
        raw.put("minecraft:glowstone_dust", 48);
        raw.put("ae2:sky_dust", 4);
        raw.put("minecraft:iron_ingot", 2);
        raw.put("minecraft:copper_ingot", 1);
        return raw;
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        // Not with -Pbench=all: Extended AE is there for this scenario alone.
        String wanted = PipeBenchmark.wanted();
        for (Method test : CellsBenchmark.class.getDeclaredMethods()) {
            if (test.isAnnotationPresent(GameTest.class) && (wanted.equals(CELLS)
                    || wanted.equalsIgnoreCase(CELLS + ":" + test.getName().substring(CELLS.length())))) {
                event.register(test);
            }
        }
    }

    // The name after the word is the one -Pbench=cells:<name> runs alone. A batch each: no two factories stand at once.

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, batch = "cellsPads", timeoutTicks = TIMEOUT)
    public static void cellsPads(GameTestHelper helper) {
        PipeBenchmark.drive(helper, new Run(new Factory(helper), new Pads(false)));
    }

    /** With an Iron Tier Upgrade in the pad of every machine. */
    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, batch = "cellsPadsIron", timeoutTicks = TIMEOUT)
    public static void cellsPadsIron(GameTestHelper helper) {
        PipeBenchmark.drive(helper, new Run(new Factory(helper), new Pads(true)));
    }

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, batch = "cellsLogisticsNetwork", timeoutTicks = TIMEOUT)
    public static void cellsLogisticsNetwork(GameTestHelper helper) {
        PipeBenchmark.drive(helper, new Run(new Factory(helper), new LogisticsNetwork(false)));
    }

    /** With an Iron Upgrade in the node of every machine. */
    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, batch = "cellsLogisticsNetworkIron", timeoutTicks = TIMEOUT)
    public static void cellsLogisticsNetworkIron(GameTestHelper helper) {
        PipeBenchmark.drive(helper, new Run(new Factory(helper), new LogisticsNetwork(true)));
    }

    /** The harness carries, between two ticks: what is timed is AE2 and the machines. */
    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, batch = "cellsByHand", timeoutTicks = TIMEOUT)
    public static void cellsByHand(GameTestHelper helper) {
        PipeBenchmark.drive(helper, new Run(new Factory(helper), new ByHand()));
    }

    // ------------------------------------------------------------------ the factory

    /** What a machine does with a pattern: what goes in and what comes out. */
    private record Making(List<ItemStack> in, ItemStack out) {
        static Making of(String out, int made, Object... in) {
            List<ItemStack> takes = new ArrayList<>();
            for (int index = 0; index < in.length; index += 2) {
                takes.add(new ItemStack(CompatTests.item((String) in[index]), (Integer) in[index + 1]));
            }
            return new Making(takes, new ItemStack(CompatTests.item(out), made));
        }

        static List<Making> slicing() {
            return List.of(of(PRINTED_LOGIC, 9, "minecraft:gold_block", 1), of(PRINTED_CALCULATION, 4, QUARTZ_BLOCK, 1),
                    of(PRINTED_SILICON, 9, SILICON_BLOCK, 1));
        }

        static Making logic() {
            return of(LOGIC, 4, PRINTED_LOGIC, 4, PRINTED_SILICON, 4, "minecraft:redstone", 4);
        }

        static Making calculation() {
            return of(CALCULATION, 4, PRINTED_CALCULATION, 4, PRINTED_SILICON, 4, "minecraft:redstone", 4);
        }
    }

    /**
     * The ME system and its machines, without the providers that feed the machines: those come with the mover.
     * A wall of slicers and, behind it, a wall of assemblers, their backs to each other with room for a mover between them,
     * and east of them the controllers with everything that needs a channel on them.
     */
    private static final class Factory {
        private static final int CHUNK = 39;
        private static final int HELD = 8;
        private static final int CONTROLLERS = 28;
        private static final int CONTROLLERS_TO = 34;
        private static final int CPU = 37;
        /** A cube of it. With five blocks a side the CPU hands out 30 patterns a tick at most, and the machines wait for that. */
        private static final int CPU_SIZE = 7;
        /** Of the 256k kind, as many as the order takes; the other 336 blocks of the CPU are co-processors. */
        private static final int CPU_STORAGES = 7;
        private static final int CELLS_IN_THE_DRIVE = 10;

        final GameTestHelper helper;
        final ServerLevel level;
        final ServerPlayer player;
        private final HeldChunks held;
        private final BlockPos origin;
        private final BlockPos corner;
        final List<BlockPos> slicers = new ArrayList<>();
        final List<BlockPos> assemblers = new ArrayList<>();
        final List<BlockPos> placed = new ArrayList<>();
        final BlockPos meInterface;
        private final BlockPos crafting;

        Factory(GameTestHelper helper) {
            this.helper = helper;
            level = helper.getLevel();
            origin = helper.absolutePos(BlockPos.ZERO);
            held = new HeldChunks(helper, CHUNK, CHUNK);
            held.hold(HELD);
            CompatTests.aProfileCacheAsOnARealServer(level.getServer());
            player = CompatTests.aPlayerWhoCanBeToldThings(helper);
            BlockPos centre = new ChunkPos(CHUNK, CHUNK).getMiddleBlockPosition(0);
            corner = new BlockPos(centre.getX() - 20, level.getHeight(Heightmap.Types.MOTION_BLOCKING, centre.getX(), centre.getZ()), centre.getZ());
            meInterface = at(CONTROLLERS + 2, 0, -2);
            crafting = at(CONTROLLERS, 1, -3);
            core();
            for (int y = 0; y < HIGH; y++) {
                for (int x = 0; x < WIDE; x++) {
                    slicers.add(put(at(x, y, 0), "extendedae:circuit_cutter", Direction.SOUTH));
                    assemblers.add(put(at(x, y, -4), "extendedae:crystal_assembler", Direction.NORTH));
                }
                cable(at(WIDE - 1, y, -4), Direction.EAST);
            }
            // The slicers are one network by touching each other, the assemblers only side by side: their tops take no cable.
            for (int z = -4; z < 0; z++) {
                cable(at(WIDE, 0, z), Direction.SOUTH);
            }
            cable(at(WIDE, 0, -2), Direction.UP);
            cable(at(WIDE, 1, -2), Direction.EAST);
            cable(at(WIDE + 1, 1, -2), Direction.EAST);
            slicers.forEach(slicer -> speedUp(slicer, SLICER, CARDS));
            assemblers.forEach(assembler -> speedUp(assembler, CRYSTAL_ASSEMBLER, CARDS));
            LOGGER.info("[bench] rig cells: {} blocks from {} on", placed.size(), corner);
        }

        /** Seven controllers in a line with room between any two things on them, so that nobody pushes into a neighbour. */
        private void core() {
            for (int x = CONTROLLERS; x <= CONTROLLERS_TO; x++) {
                put(at(x, 1, -2), "ae2:controller", Direction.SOUTH);
            }
            put(at(CONTROLLERS, 0, -2), "ae2:creative_energy_cell", Direction.SOUTH);
            put(meInterface, "ae2:interface", Direction.SOUTH);
            BlockPos drive = put(at(CONTROLLERS_TO, 0, -2), "ae2:drive", Direction.SOUTH);
            Object inside = CompatTests.call(CompatTests.AE2_DRIVE, level.getBlockEntity(drive), "getInternalInventory");
            for (int cell = 0; cell < CELLS_IN_THE_DRIVE; cell++) {
                add(inside, new ItemStack(CompatTests.item(CELL)));
            }
            cable(at(CONTROLLERS_TO, 1, -2), Direction.EAST);
            cable(at(CONTROLLERS_TO + 1, 1, -2), Direction.EAST);
            for (int block = 0; block < CPU_SIZE * CPU_SIZE * CPU_SIZE; block++) {
                put(at(CPU + block % CPU_SIZE, block / (CPU_SIZE * CPU_SIZE), -5 + block / CPU_SIZE % CPU_SIZE),
                        block < CPU_STORAGES ? "ae2:256k_crafting_storage" : "ae2:crafting_accelerator", Direction.SOUTH);
            }
            List<ItemStack> crafts = CRAFTS.stream().map(this::craft).toList();
            for (int x : new int[]{CONTROLLERS, CONTROLLERS + 4}) {
                for (Direction side : List.of(Direction.NORTH, Direction.SOUTH)) {
                    BlockPos provider = at(x, 1, -2).relative(side);
                    provider(provider, crafts);
                    for (Direction to : List.of(Direction.WEST, Direction.EAST, side, Direction.DOWN)) {
                        speedUp(put(provider.relative(to), "extendedae:ex_molecular_assembler", Direction.SOUTH), CRAFTER, ASSEMBLER_CARDS);
                    }
                }
            }
        }

        /** So far east, up and south of the corner. */
        BlockPos at(int x, int y, int z) {
            return corner.offset(x, y, z);
        }

        /** That place as the helpers of the other suites count it. */
        BlockPos of(BlockPos place) {
            return place.subtract(origin);
        }

        /** The place above the controllers for a provider that feeds machines, and nothing beside it. */
        BlockPos feeding(int number) {
            return at(CONTROLLERS_TO - 2 * number, 2, -2);
        }

        Vec3 middle() {
            return at(20, 4, -2).getCenter();
        }

        List<ChunkPos> chunks() {
            return placed.stream().map(ChunkPos::new).distinct().toList();
        }

        BlockPos put(BlockPos at, String id, Direction front) {
            CompatTests.place(helper, player, of(at), id, front);
            placed.add(at);
            return at;
        }

        /** A click with a cable on that side of a block. */
        private void cable(BlockPos on, Direction side) {
            CompatTests.click(helper, player, new ItemStack(CompatTests.item("ae2:fluix_glass_cable")), of(on), side, true);
            BlockPos at = on.relative(side);
            if (!level.getBlockState(at).is(CompatTests.block("ae2:cable_bus"))) {
                throw new GameTestAssertException("the rig: no cable at " + at + " but " + level.getBlockState(at));
            }
            placed.add(at);
        }

        static void add(@Nullable Object inventory, ItemStack stack) {
            ItemStack left = (ItemStack) CompatTests.call(CompatTests.AE2_INVENTORY, inventory, "addItems", stack);
            if (left == null || !left.isEmpty()) {
                throw new GameTestAssertException("the rig: " + left + " did not fit");
            }
        }

        private void speedUp(BlockPos machine, String type, int cards) {
            add(CompatTests.call(type, level.getBlockEntity(machine), "getUpgrades"), new ItemStack(CompatTests.item("ae2:speed_card"), cards));
        }

        /** A Pattern Provider with these patterns in it. */
        void provider(BlockPos at, List<ItemStack> patterns) {
            put(at, "ae2:pattern_provider", Direction.SOUTH);
            Object logic = CompatTests.providerAt(helper, of(at));
            Object inside = CompatTests.call(CompatTests.AE2_PROVIDER_LOGIC, logic, "getPatternInv");
            for (int slot = 0; slot < patterns.size(); slot++) {
                CompatTests.call(CompatTests.AE2_INVENTORY, inside, "setItemDirect", slot, patterns.get(slot));
            }
            CompatTests.call(CompatTests.AE2_PROVIDER_LOGIC, logic, "updatePatterns");
            int known = ((List<?>) CompatTests.call(CompatTests.AE2_PROVIDER_LOGIC, logic, "getAvailablePatterns")).size();
            if (known != patterns.size()) {
                throw new GameTestAssertException("the rig: the provider at " + at + " knows " + known + " of " + patterns.size() + " patterns");
            }
        }

        static ItemStack processing(Making making) {
            return (ItemStack) CompatTests.call(CompatTests.AE2_PATTERNS, null, "encodeProcessingPattern",
                    CompatTests.ae2Stacks(making.in()), CompatTests.ae2Stacks(List.of(making.out())));
        }

        /** The recipe as the terminal writes it into a pattern, laid with what this factory has or makes. */
        @SuppressWarnings("unchecked")
        private ItemStack craft(String recipe) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("ae2", "network/cells/" + recipe);
            RecipeHolder<CraftingRecipe> holder = (RecipeHolder<CraftingRecipe>) level.getRecipeManager().byKey(id)
                    .orElseThrow(() -> new GameTestAssertException("the rig: no recipe " + id));
            List<Ingredient> wanted = holder.value().getIngredients();
            ItemStack[] laid = new ItemStack[9];
            for (int slot = 0; slot < laid.length; slot++) {
                laid[slot] = slot < wanted.size() && !wanted.get(slot).isEmpty() ? had(wanted.get(slot)) : ItemStack.EMPTY;
            }
            return (ItemStack) CompatTests.call(CompatTests.AE2_PATTERNS, null, "encodeCraftingPattern", holder, laid,
                    holder.value().getResultItem(level.registryAccess()).copy(), false, false);
        }

        private static ItemStack had(Ingredient wanted) {
            List<String> had = new ArrayList<>(RAW.keySet());
            had.addAll(List.of(LOGIC, CALCULATION, "ae2:cell_component_1k", "ae2:cell_component_4k", "ae2:cell_component_16k",
                    "ae2:cell_component_64k", "ae2:cell_component_256k"));
            return had.stream().map(id -> new ItemStack(CompatTests.item(id))).filter(wanted).findFirst()
                    .orElseThrow(() -> new GameTestAssertException("the rig: nobody makes " + List.of(wanted.getItems())));
        }

        Object grid() {
            return CompatTests.gridAt(helper, of(crafting));
        }

        /** Everything the order and the practice before it take, and a tenth more. */
        void stock() {
            RAW.forEach((id, each) -> {
                long amount = (long) each * (ORDER + PRACTICE) * 11 / 10;
                long taken = CompatTests.intoTheNetwork(grid(), CompatTests.item(id), amount);
                if (taken != amount) {
                    throw new GameTestAssertException("the rig: the drive takes " + taken + " of " + amount + " " + id);
                }
            });
        }

        /** What the ME system holds. */
        Map<Object, Long> held() {
            Map<Object, Long> held = new HashMap<>();
            for (Object entry : (Iterable<?>) CompatTests.call(CompatTests.AE2_ME_STORAGE, CompatTests.storageOf(grid()), "getAvailableStacks")) {
                Object2LongMap.Entry<?> one = (Object2LongMap.Entry<?>) entry;
                held.merge(one.getKey(), one.getLongValue(), Long::sum);
            }
            return held;
        }

        IItemHandler store(BlockPos at) {
            IItemHandler store = level.getCapability(Capabilities.ItemHandler.BLOCK, at, Direction.UP);
            if (store == null) {
                throw new GameTestAssertException("the rig: nothing holds items at " + at);
            }
            return store;
        }

        void clear() {
            for (BlockPos at : placed) {
                level.removeBlock(at, false);
            }
            PipeBenchmark.Watch.sweep(level);
            held.letGo();
        }
    }

    // ------------------------------------------------------------------ the order

    /** AE2's CPU at work on an order, read as its status window reads it. */
    private static final class Job {
        private final Factory factory;
        final int cells;
        private final Future<?> planning;
        private Map<Object, Long> before = Map.of();
        /** What the crafts of the plan take away and make, by AE2's key: below nought is used up. */
        private final Map<Object, Long> makes = new HashMap<>();
        private final Map<Object, Long> planned = new HashMap<>();
        long pushes;
        private @Nullable Object cpu;
        private long left = Long.MAX_VALUE;
        private int since;

        Job(Factory factory, int cells) {
            this.factory = factory;
            this.cells = cells;
            Object crafting = CompatTests.call(CompatTests.AE2_GRID, factory.grid(), "getCraftingService");
            planning = (Future<?>) CompatTests.call(CompatTests.AE2_CRAFTING, crafting, "beginCraftingCalculation", factory.level,
                    CompatTests.aTerminalsRequest(factory.helper, factory.of(factory.crafting)), CompatTests.key(CompatTests.item(CELL)), (long) cells,
                    CompatTests.ae2Enum(CompatTests.AE2_STRATEGY, "REPORT_MISSING_ITEMS"));
        }

        boolean planned() {
            return planning.isDone();
        }

        /** Hands the plan to the CPU, as Start in the terminal does. */
        void start() {
            Object plan = CompatTests.resultOf(planning);
            Object missing = CompatTests.call(CompatTests.AE2_PLAN, plan, "missingItems");
            if (!(Boolean) CompatTests.call(CompatTests.AE2_COUNTER, missing, "isEmpty")) {
                throw new GameTestAssertException("the rig: the plan misses " + CompatTests.listed(missing));
            }
            for (Map.Entry<?, ?> craft : ((Map<?, ?>) CompatTests.call(CompatTests.AE2_PLAN, plan, "patternTimes")).entrySet()) {
                long times = (Long) craft.getValue();
                pushes += times;
                for (Object input : (Object[]) CompatTests.call(CompatTests.AE2_PATTERN, craft.getKey(), "getInputs")) {
                    Object one = ((Object[]) CompatTests.call(CompatTests.AE2_PATTERN_INPUT, input, "getPossibleInputs"))[0];
                    count(makes, one, -times * (Long) CompatTests.call(CompatTests.AE2_PATTERN_INPUT, input, "getMultiplier"));
                }
                for (Object output : (List<?>) CompatTests.call(CompatTests.AE2_PATTERN, craft.getKey(), "getOutputs")) {
                    count(makes, output, times);
                    count(planned, output, times);
                }
            }
            before = factory.held();
            Object crafting = CompatTests.call(CompatTests.AE2_GRID, factory.grid(), "getCraftingService");
            Object submitted = CompatTests.call(CompatTests.AE2_CRAFTING, crafting, "submitJob", plan, null, null, true, CompatTests.nobody());
            if (!(Boolean) CompatTests.call(CompatTests.AE2_SUBMITTED, submitted, "successful")) {
                throw new GameTestAssertException("the rig: the order is refused: " + CompatTests.call(CompatTests.AE2_SUBMITTED, submitted, "errorCode")
                        + " " + CompatTests.call(CompatTests.AE2_SUBMITTED, submitted, "errorDetail") + ", it takes "
                        + CompatTests.call(CompatTests.AE2_PLAN, plan, "bytes") + " bytes");
            }
            for (Object each : (Iterable<?>) CompatTests.call(CompatTests.AE2_CRAFTING, crafting, "getCpus")) {
                try {
                    cpu = CompatTests.foreign(CPU_CLUSTER).getField("craftingLogic").get(each);
                } catch (ReflectiveOperationException thrown) {
                    throw new GameTestAssertException("no " + CPU_CLUSTER + ".craftingLogic: another version of AE2? " + thrown);
                }
            }
            LOGGER.info("[bench-step] cells: an order of {} is {} pushes and takes {} bytes", cells, pushes, CompatTests.call(CompatTests.AE2_PLAN, plan, "bytes"));
        }

        private static void count(Map<Object, Long> into, Object stack, long times) {
            into.merge(CompatTests.call(CompatTests.AE2_STACK, stack, "what"),
                    times * (Long) CompatTests.call(CompatTests.AE2_STACK, stack, "amount"), Long::sum);
        }

        boolean running() {
            return Boolean.TRUE.equals(CompatTests.call(CPU_LOGIC, cpu, "hasJob"));
        }

        /** Whether nothing has come back for {@link #STUCK} ticks. */
        boolean stuck() {
            long now = (Long) CompatTests.call(CPU_PROGRESS, CompatTests.call(CPU_LOGIC, cpu, "getElapsedTimeTracker"), "getRemainingItemCount");
            since = now == left ? since + 1 : 0;
            left = now;
            return since >= STUCK;
        }

        /** Of everything that is made: how much was ordered, how much of that pushed, and how much has come back. */
        String state() {
            StringBuilder text = new StringBuilder();
            planned.forEach((key, ordered) -> {
                long pushed = ordered - (Long) CompatTests.call(CPU_LOGIC, cpu, "getPendingOutputs", key);
                long back = pushed - (Long) CompatTests.call(CPU_LOGIC, cpu, "getWaitingFor", key);
                text.append(text.isEmpty() ? "" : ", ").append(name(key)).append(' ').append(ordered).append('/').append(pushed).append('/').append(back);
            });
            return "ordered/pushed/back " + text;
        }

        /** What the system holds now and what it should hold after these crafts, where the two are not the same. */
        List<String> lost() {
            Map<Object, Long> now = factory.held();
            List<String> lost = new ArrayList<>();
            java.util.Set<Object> keys = new java.util.HashSet<>(before.keySet());
            keys.addAll(now.keySet());
            keys.addAll(makes.keySet());
            for (Object key : keys) {
                long should = before.getOrDefault(key, 0L) + makes.getOrDefault(key, 0L);
                if (now.getOrDefault(key, 0L) != should) {
                    lost.add(name(key) + ": " + now.getOrDefault(key, 0L) + " and should be " + should);
                }
            }
            Object cell = CompatTests.key(CompatTests.item(CELL));
            long out = now.getOrDefault(cell, 0L) - before.getOrDefault(cell, 0L);
            if (out != cells) {
                lost.add(out + " cells came out of an order of " + cells);
            }
            return lost;
        }

        private static String name(Object key) {
            return String.valueOf(CompatTests.call("appeng.api.stacks.AEKey", key, "getId"));
        }
    }

    // ------------------------------------------------------------------ the run

    private enum Phase {
        /** The factory without a mover, before the first timed tick of a server. */
        SETTLE("settle", 0),
        BARE("without_a_mover", TICKS),
        /** The mover is built, and a small order nobody times goes through it. */
        PRACTICE("practice", 0),
        IDLE("idle", TICKS),
        THE_ORDER("order", LONGEST_ORDER),
        IDLE_AFTER("idle_after", TICKS),
        BARE_AFTER("without_a_mover_after", TICKS);

        final String word;
        /** Timed ticks: all of them, or the most an order may take. */
        final int ticks;

        Phase(String word, int ticks) {
            this.word = word;
            this.ticks = ticks;
        }

        boolean orders() {
            return this == PRACTICE || this == THE_ORDER;
        }

        boolean bare() {
            return this == SETTLE || this == BARE || this == BARE_AFTER;
        }
    }

    /** One wall of machines, looked at while an order runs: how many work, and how many have what they need and do not. */
    private static final class Wall {
        private final Method works;
        private final List<BlockEntity> machines;
        private final List<IItemHandler> stores;
        private long looks;
        private long working;
        /** The product of the craft before is still in the machine and in the way of the next. */
        private long heldUp;
        private long stepLooks;
        private long stepWorking;

        Wall(Factory factory, List<BlockPos> places, String type) {
            machines = places.stream().map(factory.level::getBlockEntity).toList();
            stores = places.stream().map(factory::store).toList();
            try {
                works = CompatTests.foreign(type).getMethod("isWorking");
            } catch (ReflectiveOperationException thrown) {
                throw new GameTestAssertException("no " + type + ".isWorking: another version of the mod?");
            }
        }

        void begin() {
            looks = 0;
            working = 0;
            heldUp = 0;
            step();
        }

        void look() throws ReflectiveOperationException {
            looks++;
            for (int number = 0; number < stores.size(); number++) {
                if (Boolean.TRUE.equals(works.invoke(machines.get(number)))) {
                    working++;
                } else if (isHeldUp(stores.get(number))) {
                    heldUp++;
                }
            }
        }

        /** The product is in a machine's last slot. */
        private static boolean isHeldUp(IItemHandler store) {
            int last = store.getSlots() - 1;
            boolean fed = false;
            for (int slot = 0; slot < last; slot++) {
                fed |= !store.getStackInSlot(slot).isEmpty();
            }
            return fed && !store.getStackInSlot(last).isEmpty();
        }

        /** Percent of them that worked since the last {@link #step}. */
        double lately() {
            return share(working - stepWorking, looks - stepLooks);
        }

        void step() {
            stepLooks = looks;
            stepWorking = working;
        }

        private double share(long seen, long of) {
            return of == 0 ? 0 : 100.0 * seen / of / machines.size();
        }

        String columns(String name) {
            return String.format(Locale.ROOT, " %s_working=%.0f%% %s_held_up=%.0f%%", name, share(working, looks), name, share(heldUp, looks));
        }
    }

    private static final class Run implements PipeBenchmark.Timed {
        private static final Phase[] PHASES = Phase.values();
        private final Factory factory;
        private final Mover mover;
        private final Clock clock = new Clock();
        private final PipeBenchmark.Watch watch;
        private final PairsBenchmark.Watcher near;
        private final List<String> rows = new ArrayList<>();
        private final List<String> wrong = new ArrayList<>();
        private final Field autosave;
        private final int settle;
        private final Wall slicers;
        private final Wall assemblers;
        private int phase;
        private int calls;
        private Samples samples = new Samples(1);
        private @Nullable Job job;
        private boolean ordered;
        /** The tick of the phase its order was finished in. */
        private int finished = -1;
        private int began;
        private boolean stands;
        private final List<String> bySteps = new ArrayList<>();
        private long packetsBefore;
        private long paidBefore;
        private boolean over;
        private boolean written;

        Run(Factory factory, Mover mover) {
            this.factory = factory;
            this.mover = mover;
            settle = PipeBenchmark.settle(WARMUP);
            watch = new PipeBenchmark.Watch(factory.level);
            near = new PairsBenchmark.Watcher(factory.level, factory.middle(), false);
            slicers = new Wall(factory, factory.slicers, SLICER);
            assemblers = new Wall(factory, factory.assemblers, CRYSTAL_ASSEMBLER);
            try {
                autosave = MinecraftServer.class.getDeclaredField("ticksUntilAutosave");
                autosave.setAccessible(true);
            } catch (ReflectiveOperationException | RuntimeException thrown) {
                throw new GameTestAssertException("the rig: no MinecraftServer.ticksUntilAutosave: " + thrown);
            }
        }

        @Override
        public String mover() {
            return mover.name();
        }

        @Override
        public int length() {
            return settle + (PHASES.length - 1) * (WARMUP + TICKS) + 2 * (LONGEST_PLAN + LONGEST_ORDER + REST) + 10;
        }

        @Override
        public boolean over() {
            return over;
        }

        /** Cut short: the log has all of it, and a server ends on a failure of more than 1,024 letters. */
        @Override
        public List<String> wrong() {
            String all = String.join("; ", wrong);
            return all.length() <= MESSAGE ? wrong : List.of(all.substring(0, MESSAGE) + " ...");
        }

        @Override
        public void tick() {
            if (over) {
                return;
            }
            Clock.Reading now = clock.read();
            try {
                advance(now);
            } catch (Throwable thrown) {
                // An exception out of a tick event takes the server down, and the rows with it.
                LOGGER.error("[bench] {} stopped", mover(), thrown);
                wrong.add("stopped at " + PHASES[phase].word + " tick " + calls + ": " + thrown);
                finish();
            }
        }

        private void advance(Clock.Reading now) throws ReflectiveOperationException {
            Phase at = PHASES[phase];
            clock.close(now, samples);
            boolean done = at.orders() ? orderIsDone(at) : calls == (at == Phase.SETTLE ? settle : WARMUP) + at.ticks;
            if (done) {
                close(at);
                if (over || ++phase == PHASES.length) {
                    finish();
                    return;
                }
                at = PHASES[phase];
                calls = 0;
                samples = new Samples(Math.max(1, at.ticks));
                if (at == Phase.PRACTICE) {
                    factory.stock();
                    stands = true;
                    mover.build(factory);
                }
                if (at == Phase.BARE_AFTER) {
                    takeDown();
                }
            }
            autosave.setInt(factory.level.getServer(), NO_AUTOSAVE);
            near.tick();
            if (stands) {
                mover.between(factory, calls);
            }
            boolean submit = false;
            boolean timed = false;
            if (at.orders()) {
                if (job == null && calls == WARMUP) {
                    job = new Job(factory, at == Phase.PRACTICE ? PRACTICE : ORDER);
                } else if (job != null && !ordered && job.planned()) {
                    submit = true;
                    ordered = true;
                    began = calls;
                    begin(at);
                }
                if (at == Phase.PRACTICE && ordered && calls == began + SAVED_AFTER) {
                    // With "flush": without it a chunk saved less than ten seconds ago is passed over, and the order before began that long ago.
                    factory.level.getChunkSource().save(true);
                }
                timed = at == Phase.THE_ORDER && ordered && finished < 0;
            } else if (at != Phase.SETTLE) {
                if (calls == WARMUP) {
                    begin(at);
                }
                timed = calls >= WARMUP;
            }
            calls++;
            clock.open(timed);
            if (submit) {
                job.start();
            }
        }

        private void begin(Phase at) {
            watch.look(at.word, at.bare(), wrong);
            if (!near.sees(factory.chunks())) {
                wrong.add(at.word + ": whoever stands in the middle does not see all of the factory");
            }
            slicers.begin();
            assemblers.begin();
            bySteps.clear();
            packetsBefore = near.packets();
            paidBefore = mover.paid();
            clock.begin();
        }

        /** Looks after a running order between two ticks. */
        private boolean orderIsDone(Phase at) throws ReflectiveOperationException {
            if (!ordered) {
                if (calls > LONGEST_PLAN) {
                    wrong.add(at.word + ": AE2 has not worked the order out in " + LONGEST_PLAN + " ticks");
                    over = true;
                }
                return over;
            }
            int took = calls - began;
            if (finished >= 0) {
                return calls == finished + REST;
            }
            if (!job.running()) {
                finished = calls;
                clock.end(samples);
                tell(at, took);
                return false;
            }
            if (took % LOOK_EVERY == 0) {
                slicers.look();
                assemblers.look();
            }
            if (took % TELL_EVERY == 0) {
                tell(at, took);
            }
            if (job.stuck() || took >= LONGEST_ORDER) {
                wrong.add(at.word + ": not finished after " + took + " ticks, " + job.state() + "; " + mover.holds(factory));
                over = true;
                return true;
            }
            return false;
        }

        /** What the last {@link #TELL_EVERY} ticks were like, for the row and for whoever reads along. */
        private void tell(Phase at, int took) {
            int from = Math.max(0, samples.count - (took % TELL_EVERY == 0 ? TELL_EVERY : took % TELL_EVERY));
            double sum = 0;
            for (int tick = from; tick < samples.count; tick++) {
                sum += samples.nanos[tick];
            }
            String step = String.format(Locale.ROOT, "%.0f/%.0f%%/%.0f%%", samples.count == from ? 0 : sum / (samples.count - from) / 1_000,
                    slicers.lately(), assemblers.lately());
            bySteps.add(step);
            slicers.step();
            assemblers.step();
            LOGGER.info("[bench-step] cells {} {} after {} ticks: us a tick/slicers/assemblers {}; {}", mover(), at.word, took, step, job.state());
        }

        private void close(Phase at) {
            if (at.orders()) {
                if (over || job == null) {
                    return;
                }
                List<String> lost = job.lost();
                if (!lost.isEmpty()) {
                    wrong.add(at.word + ": what the system holds does not match the crafts: " + String.join(", ", lost));
                }
                if (at == Phase.THE_ORDER) {
                    rows.add(row(at) + String.format(Locale.ROOT, " cells=%d took_ticks=%d pushes=%d pushes_per_tick=%.1f longest_at=%d",
                            job.cells, finished - began, job.pushes, job.pushes / (double) samples.count, longest())
                            + slicers.columns("slicers") + assemblers.columns("assemblers")
                            + String.format(Locale.ROOT, " paid_fe=%d by_%d_ticks_us/slicers/assemblers=\"%s\" set=\"%s\"", mover.paid() - paidBefore,
                            TELL_EVERY, String.join(" ", bySteps), mover.settings(factory)));
                } else {
                    LOGGER.info("[bench-step] cells {}: the practice took {} ticks", mover(), finished - began);
                }
                job = null;
                ordered = false;
                finished = -1;
            } else if (at.ticks > 0) {
                clock.end(samples);
                rows.add(row(at));
            }
            if (!rows.isEmpty()) {
                LOGGER.info("[bench-step] {}", rows.getLast());
            }
        }

        /** Which tick of the order was the longest. */
        private int longest() {
            int longest = 0;
            for (int tick = 1; tick < samples.count; tick++) {
                longest = samples.nanos[tick] > samples.nanos[longest] ? tick : longest;
            }
            return longest;
        }

        private String row(Phase at) {
            return "[bench] scenario=" + CELLS + " mover=" + mover() + " step=" + at.word + " " + clock.columns(samples)
                    + String.format(Locale.ROOT, " packets_per_tick=%.1f", (near.packets() - packetsBefore) / (double) samples.count);
        }

        private void takeDown() {
            if (stands) {
                stands = false;
                mover.remove(factory);
                PipeBenchmark.Watch.sweep(factory.level);
            }
        }

        private void finish() {
            over = true;
            try {
                near.leave();
                takeDown();
                factory.clear();
            } catch (Throwable thrown) {
                LOGGER.error("[bench] {} could not be taken down", mover(), thrown);
                wrong.add("the rig could not be taken down: " + thrown);
            }
            wrong.forEach(each -> LOGGER.error("[bench] {} is no measurement: {}", mover(), each));
            write();
        }

        private void write() {
            if (!written) {
                written = true;
                rows.forEach(row -> LOGGER.info("{}", row));
            }
        }

        @Override
        public void report() {
            write();
            PipeBenchmark.keep(CELLS + "-" + mover(), rows);
        }
    }

    // ------------------------------------------------------------------ the movers

    /** What stands between the ME system and the machines, its Pattern Providers with it. */
    private interface Mover {
        String name();

        void build(Factory factory);

        /** What the harness does for it between two ticks. */
        void between(Factory factory, int call);

        /** What it is set to, read off it while it stands. */
        String settings(Factory factory);

        /** What lies in it and in the machines, for an order that is stuck. */
        default String holds(Factory factory) {
            return "slicers hold " + sum(factory, factory.slicers) + ", assemblers hold " + sum(factory, factory.assemblers);
        }

        /** FE it has paid since it was built. */
        default long paid() {
            return 0;
        }

        void remove(Factory factory);

        static Map<String, Integer> sum(Factory factory, List<BlockPos> stores) {
            Map<String, Integer> held = new java.util.TreeMap<>();
            for (BlockPos at : stores) {
                IItemHandler store = factory.store(at);
                for (int slot = 0; slot < store.getSlots(); slot++) {
                    ItemStack stack = store.getStackInSlot(slot);
                    if (!stack.isEmpty()) {
                        held.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath(), stack.getCount(), Integer::sum);
                    }
                }
            }
            return held;
        }
    }

    /**
     * Ours, as the guide says it: a pad with Push on each of two providers with AE2's blocking mode on, a pad on every machine
     * that takes in on one channel and gives out on another, and one on the ME Interface that takes it all back. As placed, or
     * with an Iron Tier Upgrade in the pads of the machines, which then send the nine prints of a craft at once and not eight and
     * one. One Energy Injector with a Link Range Upgrade, since the far providers are beyond the sixteen blocks without.
     */
    private static final class Pads implements Mover {
        private static final int SLICING = 0;
        private static final int ASSEMBLING = 1;
        private static final int BACK = 2;
        private static final int CHARGE_EVERY = 10;
        private final boolean iron;
        private final List<BlockPos> pads = new ArrayList<>();
        private final List<BlockPos> providers = new ArrayList<>();
        private @Nullable UUID network;
        private @Nullable EnergyInjectorBlockEntity injector;
        private long paid;

        Pads(boolean iron) {
            this.iron = iron;
        }

        @Override
        public String name() {
            return iron ? "pads_iron" : "pads";
        }

        @Override
        public void build(Factory factory) {
            List<List<Making>> patterns = List.of(Making.slicing(), List.of(Making.logic(), Making.calculation()));
            for (int number = 0; number < patterns.size(); number++) {
                BlockPos provider = factory.feeding(number);
                factory.provider(provider, patterns.get(number).stream().map(Factory::processing).toList());
                providers.add(provider);
                Object logic = CompatTests.providerAt(factory.helper, factory.of(provider));
                CompatTests.call(CompatTests.AE2_CONFIG, CompatTests.call(CompatTests.AE2_PROVIDER_LOGIC, logic, "getConfigManager"), "putSetting",
                        CompatTests.ae2Field(CompatTests.AE2_SETTINGS, "BLOCKING_MODE"), CompatTests.ae2Enum(CompatTests.AE2_YES_NO, "YES"));
                PadChannel door = pad(factory, provider, Direction.UP).link(number == 0 ? SLICING : ASSEMBLING, TransferKind.ITEM);
                door.setRole(false, false);
                door.setPush(true);
            }
            factory.slicers.forEach(slicer -> machine(pad(factory, slicer, Direction.NORTH), SLICING));
            factory.assemblers.forEach(assembler -> machine(pad(factory, assembler, Direction.SOUTH), ASSEMBLING));
            pad(factory, factory.meInterface, Direction.NORTH).link(BACK, TransferKind.ITEM).setRole(true, false);
            BlockPos ground = factory.at(12, 0, -2);
            CompatTests.click(factory.helper, factory.player, new ItemStack(ModBlocks.ENERGY_INJECTOR.get()), factory.of(ground.below()), Direction.UP, true);
            if (!(factory.level.getBlockEntity(ground) instanceof EnergyInjectorBlockEntity placed)) {
                throw new GameTestAssertException("the rig: no injector at " + ground);
            }
            injector = placed;
            LinkNetworkManager manager = LogicPadTests.manager(factory.helper);
            manager.joinInjector(placed, network, factory.player);
            placed.linkUpgrades().insertItem(EnergyInjectorBlockEntity.SLOT_RANGE, ModItems.LINK_RANGE_UPGRADE.toStack(), false);
            charge();
            paid = 0;
        }

        private void machine(PadFace pad, int channel) {
            if (iron && !pad.upgradeHandler().insertItem(PadFace.SLOT_TIER, ModItems.IRON_TIER_UPGRADE.toStack(), false).isEmpty()) {
                throw new GameTestAssertException("the rig: a pad does not take the upgrade");
            }
            pad.link(channel, TransferKind.ITEM).setRole(true, false);
            pad.link(BACK, TransferKind.ITEM).setRole(false, true);
            pad.link(BACK, TransferKind.ITEM).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        }

        private PadFace pad(Factory factory, BlockPos on, Direction side) {
            LogicPadTests.placePad(factory.helper, factory.player, factory.of(on), side);
            BlockPos at = on.relative(side);
            PadFace face = factory.level.getBlockEntity(at) instanceof LogicPadBlockEntity block ? block.face(side.getOpposite()) : null;
            if (face == null) {
                throw new GameTestAssertException("the rig: no pad at " + at);
            }
            pads.add(at);
            UUID joined = LogicPadTests.manager(factory.helper).join(face, network, factory.player);
            if (joined == null || network != null && !network.equals(joined)) {
                throw new GameTestAssertException("the rig: the pad at " + at + " is not on the network");
            }
            network = joined;
            return face;
        }

        /** What the pads pay comes from the player's power, which stays full. What is pushed is free. */
        private void charge() {
            if (injector != null) {
                paid += injector.energyStorage().capacity() - injector.energyStorage().stored();
                injector.energyStorage().setEnergy(injector.energyStorage().capacity());
            }
        }

        @Override
        public void between(Factory factory, int call) {
            if (call % CHARGE_EVERY == 0) {
                charge();
            }
        }

        @Override
        public String settings(Factory factory) {
            BlockPos at = factory.slicers.getFirst().relative(Direction.NORTH);
            PadFace face = factory.level.getBlockEntity(at) instanceof LogicPadBlockEntity block ? block.face(Direction.SOUTH) : null;
            PadChannel back = face == null ? null : face.link(BACK, TransferKind.ITEM);
            return pads.size() + " pads on one network, back " + (back == null ? "?" : back.amount() + " a send, a send every " + back.delayTicks() + " ticks")
                    + ", providers blocking/spread " + providers.stream().map(provider -> said(factory, provider)).toList();
        }

        private static String said(Factory factory, BlockPos provider) {
            PadFace door = factory.level.getBlockEntity(provider.above()) instanceof LogicPadBlockEntity block ? block.face(Direction.DOWN) : null;
            List<String> spread = new ArrayList<>();
            for (int channel = 0; door != null && channel < BACK; channel++) {
                PadChannel link = door.link(channel, TransferKind.ITEM);
                if (link.pushEnabled()) {
                    spread.add(link.distribution(PadAction.PUSH).name().toLowerCase(Locale.ROOT));
                }
            }
            return CompatTests.call(CompatTests.AE2_PROVIDER_LOGIC, CompatTests.providerAt(factory.helper, factory.of(provider)), "isBlocking") + "/"
                    + String.join("+", spread);
        }

        @Override
        public long paid() {
            return paid;
        }

        @Override
        public void remove(Factory factory) {
            pads.forEach(at -> factory.level.removeBlock(at, false));
            providers.forEach(at -> factory.level.removeBlock(at, false));
            factory.placed.removeAll(providers);
            if (injector != null) {
                factory.level.removeBlock(injector.getBlockPos(), false);
            }
            if (!LogicPadTests.manager(factory.helper).delete(network, factory.player)) {
                throw new GameTestAssertException("the rig: the network of the pads is still there");
            }
        }
    }

    /**
     * A provider knows nothing of a mover that takes out of a store, so each has a barrel on it, and the two processors a
     * provider and a barrel each: out of one barrel an assembler would be handed the printed circuit of one and the silicon
     * meant for the other. Two thirds of the assemblers make logic processors, of which a cell takes 81 to 40.
     */
    private abstract static class OutOfBarrels implements Mover {
        private static final int MAKING_LOGIC = 167;
        /** What a machine is given ahead: four times what it uses at once. */
        static final int AHEAD = 4;

        /** One barrel, the machines it feeds, and what goes into them, each with the most a machine is to hold of it. */
        record Line(BlockPos provider, BlockPos barrel, List<BlockPos> machines, Map<Item, Integer> most) {
        }

        final List<Line> lines = new ArrayList<>();

        void providers(Factory factory) {
            line(factory, Making.slicing(), factory.slicers);
            line(factory, List.of(Making.logic()), factory.assemblers.subList(0, MAKING_LOGIC));
            line(factory, List.of(Making.calculation()), factory.assemblers.subList(MAKING_LOGIC, factory.assemblers.size()));
        }

        private void line(Factory factory, List<Making> makings, List<BlockPos> machines) {
            BlockPos provider = factory.feeding(lines.size());
            factory.provider(provider, makings.stream().map(Factory::processing).toList());
            Map<Item, Integer> most = new LinkedHashMap<>();
            makings.forEach(making -> making.in().forEach(stack -> most.put(stack.getItem(), AHEAD * stack.getCount())));
            lines.add(new Line(provider, factory.put(provider.above(), "minecraft:barrel", Direction.SOUTH), machines, most));
        }

        @Override
        public String holds(Factory factory) {
            return Mover.super.holds(factory) + ", barrels hold " + lines.stream().map(line -> Mover.sum(factory, List.of(line.barrel()))).toList();
        }

        @Override
        public void remove(Factory factory) {
            for (Line line : lines) {
                for (BlockPos at : List.of(line.barrel(), line.provider())) {
                    factory.level.removeBlock(at, false);
                    factory.placed.remove(at);
                }
            }
        }
    }

    /** Nobody: the harness fills and empties the machines between two ticks, every tick, by the same rules as the nodes. */
    private static final class ByHand extends OutOfBarrels {
        @Override
        public String name() {
            return "by_hand";
        }

        @Override
        public void build(Factory factory) {
            providers(factory);
        }

        @Override
        public void between(Factory factory, int call) {
            Object grid = null;
            for (List<BlockPos> machines : List.of(factory.slicers, factory.assemblers)) {
                for (BlockPos at : machines) {
                    IItemHandler machine = factory.store(at);
                    ItemStack made = machine.extractItem(machine.getSlots() - 1, Integer.MAX_VALUE, false);
                    if (!made.isEmpty()) {
                        grid = grid == null ? factory.grid() : grid;
                        long taken = CompatTests.intoTheNetwork(grid, made.getItem(), made.getCount());
                        if (taken != made.getCount()) {
                            throw new GameTestAssertException("the rig: the system takes " + taken + " of " + made);
                        }
                    }
                }
            }
            for (Line line : lines) {
                IItemHandler barrel = factory.store(line.barrel());
                for (BlockPos at : line.machines()) {
                    if (!fill(barrel, factory.store(at), line.most())) {
                        break;
                    }
                }
            }
        }

        /** False once the barrel is empty. */
        private static boolean fill(IItemHandler barrel, IItemHandler machine, Map<Item, Integer> most) {
            boolean any = false;
            for (int slot = 0; slot < barrel.getSlots(); slot++) {
                ItemStack there = barrel.getStackInSlot(slot);
                if (there.isEmpty()) {
                    continue;
                }
                any = true;
                int room = most.get(there.getItem());
                for (int held = 0; held < machine.getSlots(); held++) {
                    ItemStack stack = machine.getStackInSlot(held);
                    room -= stack.is(there.getItem()) ? stack.getCount() : 0;
                }
                if (room > 0) {
                    ItemStack given = there.copyWithCount(Math.min(room, there.getCount()));
                    int left = ItemHandlerHelper.insertItem(machine, given, false).getCount();
                    barrel.extractItem(slot, given.getCount() - left, false);
                }
            }
            return any;
        }

        @Override
        public String settings(Factory factory) {
            return "every machine filled and emptied between two ticks";
        }
    }

    /**
     * Logistics Network. A node on every barrel sends with a Netherite Upgrade, its guide's word for a chest everything goes
     * through, spread by Round Robin: only so is a machine handed a whole set at once, and only with a Stock on every entry of
     * the receivers' filters does the next one get one too. A node on every machine receives on one channel and sends on
     * another to a node on the ME Interface, as it is placed or with an Iron Upgrade.
     */
    private static final class LogisticsNetwork extends OutOfBarrels {
        private static final String FILTERS = "me.almana.logisticsnetworks.filter.FilterItemData";
        private static final int BACK = 3;
        private final boolean iron;
        private final List<Entity> nodes = new ArrayList<>();
        private @Nullable UUID network;
        private @Nullable Entity hub;
        private @Nullable Entity slicer;

        LogisticsNetwork(boolean iron) {
            this.iron = iron;
        }

        @Override
        public String name() {
            return iron ? "logisticsnetworks_iron" : "logisticsnetworks";
        }

        @Override
        public void build(Factory factory) {
            providers(factory);
            for (int number = 0; number < lines.size(); number++) {
                Line line = lines.get(number);
                Entity sender = node(factory, line.barrel(), Direction.UP);
                hub = number == 0 ? sender : hub;
                CompatTests.call(PipeBenchmark.LogisticsNetwork.NODE, sender, "setUpgradeItem", 0,
                        new ItemStack(CompatTests.item("logisticsnetworks:netherite_upgrade")));
                Object sends = channel(sender, number, "EXPORT");
                set(sends, "setBatchSize", CompatTests.call(PipeBenchmark.LogisticsNetwork.UPGRADES, null, "getItemOperationCap", sender));
                set(sends, "setTickDelay", 1);
                set(sends, "setDistributionMode", PipeBenchmark.LogisticsNetwork.constant("data.DistributionMode", "ROUND_ROBIN"));
                ItemStack filter = new ItemStack(CompatTests.item("logisticsnetworks:small_filter"));
                int entry = 0;
                for (Map.Entry<Item, Integer> most : line.most().entrySet()) {
                    if (!Boolean.TRUE.equals(CompatTests.call(FILTERS, null, "addItem", filter, new ItemStack(most.getKey()), factory.level.registryAccess()))) {
                        throw new GameTestAssertException("the rig: a filter of Logistics Network does not take " + most.getKey());
                    }
                    CompatTests.call(FILTERS, null, "setEntryStock", filter, entry++, most.getValue());
                }
                for (BlockPos machine : line.machines()) {
                    Entity node = node(factory, machine, factory.slicers.contains(machine) ? Direction.NORTH : Direction.SOUTH);
                    slicer = slicer == null ? node : slicer;
                    if (iron) {
                        CompatTests.call(PipeBenchmark.LogisticsNetwork.NODE, node, "setUpgradeItem", 0,
                                new ItemStack(CompatTests.item("logisticsnetworks:iron_upgrade")));
                    }
                    set(channel(node, number, "IMPORT"), "setFilterItem", 0, filter.copy());
                    channel(node, BACK, "EXPORT");
                }
            }
            channel(node(factory, factory.meInterface, Direction.NORTH), BACK, "IMPORT");
            network = PipeBenchmark.LogisticsNetwork.join(factory.level, factory.player.getUUID(), nodes);
            PipeBenchmark.LogisticsNetwork.changed(factory.level, network);
        }

        private Entity node(Factory factory, BlockPos on, Direction side) {
            Entity node = PipeBenchmark.LogisticsNetwork.node(factory.helper, factory.player, factory.of(on), side);
            nodes.add(node);
            return node;
        }

        /** One of a node's channels, switched on for items; everything else of it stays as it is placed. */
        private static Object channel(Entity node, int number, String mode) {
            Object channel = CompatTests.call(PipeBenchmark.LogisticsNetwork.NODE, node, "getChannel", number);
            set(channel, "setType", PipeBenchmark.LogisticsNetwork.constant("data.ChannelType", "ITEM"));
            set(channel, "setMode", PipeBenchmark.LogisticsNetwork.constant("data.ChannelMode", mode));
            set(channel, "setEnabled", true);
            return channel;
        }

        private static @Nullable Object set(@Nullable Object channel, String name, Object... arguments) {
            return CompatTests.call(PipeBenchmark.LogisticsNetwork.CHANNEL, channel, name, arguments);
        }

        @Override
        public void between(Factory factory, int call) {
        }

        private static String said(@Nullable Entity node, int number) {
            Object channel = CompatTests.call(PipeBenchmark.LogisticsNetwork.NODE, node, "getChannel", number);
            return set(channel, "getBatchSize") + " a send, a send every " + set(channel, "getTickDelay") + " ticks, "
                    + String.valueOf(set(channel, "getDistributionMode")).toLowerCase(Locale.ROOT) + ", upgrade tier "
                    + CompatTests.call(PipeBenchmark.LogisticsNetwork.UPGRADES, null, "getUpgradeTier", node);
        }

        @Override
        public String settings(Factory factory) {
            return nodes.size() + " nodes on one network, barrels " + said(hub, 0) + ", back " + said(slicer, BACK) + ", stock for " + AHEAD + " crafts";
        }

        @Override
        public void remove(Factory factory) {
            PipeBenchmark.LogisticsNetwork.takeDown(factory.level, network, nodes);
            super.remove(factory);
        }
    }
}
