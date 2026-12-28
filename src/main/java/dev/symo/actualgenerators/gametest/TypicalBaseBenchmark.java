package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.PipeBenchmark.Clock;
import dev.symo.actualgenerators.gametest.PipeBenchmark.Samples;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What the three movers of {@link PipeBenchmark} cost in a base somebody plays in:
 * {@code ./gradlew runGameTestServer -Pbench=typical}. Forty vanilla machines that really smelt,
 * each fed from the top, fuelled from a side and emptied from below; two double chests with
 * twenty-eight kinds of items the raw materials and the fuel are picked out of by filter; four
 * barrels that take only the products they are for; and a barrel where new things arrive, sorted
 * into two filtered barrels and a double chest for the rest. No block of ours is in it.
 *
 * <p>Three phases: the machines at work, everything backed up, and nothing to do. Each has its own
 * baseline, the same base in the same state without a mover. For the baseline of the first phase the
 * harness feeds the machines itself, so that what smelting costs is in both. Baseline and mover take
 * turns for {@link #ROUNDS} rounds, the mover built anew in each, after a round of practice nobody
 * times; what the mover adds is read once a round against the baseline before and after it, and half
 * of how far the rounds lie apart is the row's noise. {@link Nobody} is the control: nothing is built
 * and its rows have to say nought. The clock and the file of the rows are {@link PipeBenchmark}'s.
 * {@code knowledge/pipe-benchmark.md} says what the rows do not say.
 *
 * <p>The numbers here are small, and a mover that left half the work undone would look best: every
 * row says what arrived, and one whose machines ran short fails.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class TypicalBaseBenchmark {
    /** The scenario's name, in {@code -Pbench=typical} and in every row. */
    static final String TYPICAL = "typical";
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final int STACK = 64;
    /** The mover finds every machine empty and has this long to fill them; nobody times it. */
    private static final int FILL = 2_500;
    /** Longer than a coal burns, so that a machine that has stopped is cold before it is timed. */
    private static final int COOL = 1_700;
    private static final int WARMUP = 200;
    /**
     * Rounds of a baseline and the mover, one after the other, with the baseline once more at the end: a
     * computer that gets slower or faster while this runs does it to both.
     */
    private static final int ROUNDS = 3;
    /** The round before the first, at full speed and not timed: the code of the base and of the mover is compiled in it. */
    private static final int PRACTICE_ROUND = 0;
    private static final int PRACTICE = 3_000;
    /** Of each phase, in each round. */
    private static final int BASELINE_TICKS = 200;
    /** Whole smelts of every machine, so what can come out in them is one number. */
    private static final int WORKING_TICKS = 400;
    /** Five rounds of the longest wait of ours and of Logistics Network, which is forty ticks. */
    private static final int RESTING_TICKS = 200;
    /** Rounds that lie further apart than twice this share of the baseline say nothing, unless the mover stands out of them anyway. */
    private static final double RESTLESS = 0.15;
    /** What the run with nobody in the mover's place may read, and any mover's row at or under it is no number. */
    private static final double MADE_UP = 0.05;
    private static final double TICK_US = 50_000;
    /** What a quarry or a farm brings: so many of the next kind in line, that often. */
    private static final int DELIVERY = 8;
    private static final int DELIVERED_EVERY = 20;
    /**
     * A mover kept up when this share of what the machines can do came in and went out, and of what was
     * delivered was put away. Not all of it: a mover that looks every forty ticks has about twelve items
     * outstanding at either end of a window in which a hundred and eighteen are smelted.
     */
    private static final double KEPT_UP = 0.8;
    private static final int TIMEOUT = 60_000;

    private TypicalBaseBenchmark() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        for (Method test : TypicalBaseBenchmark.class.getDeclaredMethods()) {
            if (test.isAnnotationPresent(GameTest.class) && PipeBenchmark.runs(TYPICAL, test.getName().substring(TYPICAL.length()))) {
                event.register(test);
            }
        }
    }

    // A batch each, as in PipeBenchmark: no mover is ever timed beside another. The name after the word is
    // the one -Pbench=typical:<name> runs alone.

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, batch = "benchTypicalPads",
            timeoutTicks = TIMEOUT)
    public static void typicalPads(GameTestHelper helper) {
        PipeBenchmark.drive(helper, new Run(Base.raise(helper), Pads::new));
    }

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, batch = "benchTypicalPipez",
            timeoutTicks = TIMEOUT)
    public static void typicalPipez(GameTestHelper helper) {
        PipeBenchmark.drive(helper, new Run(Base.raise(helper), Pipez::new));
    }

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, batch = "benchTypicalLogisticsNetwork",
            timeoutTicks = TIMEOUT)
    public static void typicalLogisticsNetwork(GameTestHelper helper) {
        PipeBenchmark.drive(helper, new Run(Base.raise(helper), LogisticsNetwork::new));
    }

    /** The same rounds with nothing built: what the rows of this run say is what the method makes up. */
    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, batch = "benchTypicalNobody",
            timeoutTicks = TIMEOUT)
    public static void typicalNobody(GameTestHelper helper) {
        PipeBenchmark.drive(helper, new Run(Base.raise(helper), Nobody::new));
    }

    // ------------------------------------------------------------------ the base

    /** What the base is doing while a row is timed. */
    private enum Phase {
        /** The chests hold raw material, the products are used up, and something new arrives every second. */
        WORKING,
        /** Every store is full, and so is every machine: nothing can go anywhere, though everything has something to send. */
        BACKED_UP,
        /** No raw material and no arrivals: the machines are empty but for their fuel, and the stores are half full. */
        IDLE;

        String word() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Machines that are given the same raw material, by one filter. */
    private enum Group {
        FURNACES(Blocks.FURNACE, 200, List.of(Items.SAND, Items.COBBLESTONE, Items.CLAY_BALL, Items.CACTUS)),
        BLAST_FURNACES(Blocks.BLAST_FURNACE, 100, List.of(Items.RAW_IRON, Items.RAW_GOLD, Items.RAW_COPPER)),
        SMOKERS(Blocks.SMOKER, 100, List.of(Items.BEEF, Items.PORKCHOP, Items.POTATO));

        private final Block block;
        /** How long one smelt takes. */
        private final int ticks;
        private final List<Item> raw;

        Group(Block block, int ticks, List<Item> raw) {
            this.block = block;
            this.ticks = ticks;
            this.raw = raw;
        }

        List<Item> products() {
            return raw.stream().map(PRODUCT::get).toList();
        }
    }

    private static final Map<Item, Item> PRODUCT = Map.of(
            Items.SAND, Items.GLASS, Items.COBBLESTONE, Items.STONE, Items.CLAY_BALL, Items.BRICK, Items.CACTUS, Items.GREEN_DYE,
            Items.RAW_IRON, Items.IRON_INGOT, Items.RAW_GOLD, Items.GOLD_INGOT, Items.RAW_COPPER, Items.COPPER_INGOT,
            Items.BEEF, Items.COOKED_BEEF, Items.PORKCHOP, Items.COOKED_PORKCHOP, Items.POTATO, Items.BAKED_POTATO);
    private static final List<Item> FUEL = List.of(Items.COAL, Items.CHARCOAL);

    // The two chests somebody has thrown everything into. What is wanted lies between what is not, and
    // some of what is not would smelt or burn too: without a filter it ends in the furnaces.
    private static final List<Item> MINE = List.of(Items.WHEAT, Items.RAW_IRON, Items.LEATHER, Items.COAL, Items.BEEF,
            Items.FEATHER, Items.RAW_COPPER, Items.IRON_ORE, Items.POTATO, Items.CHICKEN, Items.CHARCOAL, Items.RAW_GOLD,
            Items.OAK_LOG, Items.PORKCHOP);
    private static final List<Item> QUARRY = List.of(Items.DIRT, Items.COBBLESTONE, Items.GRAVEL, Items.ANDESITE, Items.SAND,
            Items.DIORITE, Items.COBBLED_DEEPSLATE, Items.CLAY_BALL, Items.GRANITE, Items.NETHERRACK, Items.CACTUS,
            Items.TUFF, Items.OAK_PLANKS, Items.BASALT);

    private static final List<Item> GEMS = List.of(Items.DIAMOND, Items.EMERALD, Items.LAPIS_LAZULI, Items.QUARTZ);
    private static final List<Item> REDSTONE = List.of(Items.REDSTONE, Items.REPEATER, Items.COMPARATOR, Items.REDSTONE_TORCH);
    /** What arrives and no filter names. */
    private static final List<Item> REST = List.of(Items.STRING, Items.GUNPOWDER, Items.BONE, Items.FLINT);
    /** One of each in turn, so that no store waits long. */
    private static final List<Item> ARRIVING = List.of(Items.DIAMOND, Items.REDSTONE, Items.STRING, Items.EMERALD, Items.REPEATER,
            Items.GUNPOWDER, Items.LAPIS_LAZULI, Items.COMPARATOR, Items.BONE, Items.QUARTZ, Items.REDSTONE_TORCH, Items.FLINT);

    // Two rows of machines on one level. A line above each row brings the raw material, a line between
    // the rows the fuel, and a line below each row takes the products away; the lines touch each other
    // only at an edge, so the pipes of one never join those of another.
    private static final int FLOOR = 4;
    private static final int BACK_ROW = 1;
    private static final int BETWEEN = 2;
    private static final int FRONT_ROW = 3;

    /** @param raw what the harness puts in when it feeds the machine itself; a mover puts in what it likes of its group's */
    private record Machine(Group group, BlockPos at, Item raw, AbstractFurnaceBlockEntity entity, NonNullList<ItemStack> items) {
        private static final int INPUT = 0;
        private static final int FUEL_SLOT = 1;
        private static final int OUTPUT = 2;

        /** The side with the fuel line on it. */
        Direction fuelSide() {
            return at.getZ() == BACK_ROW ? Direction.SOUTH : Direction.NORTH;
        }

        void put(boolean input, boolean fuel, boolean output) {
            items.set(INPUT, input ? new ItemStack(raw, STACK) : ItemStack.EMPTY);
            items.set(FUEL_SLOT, fuel ? new ItemStack(Items.COAL, STACK) : ItemStack.EMPTY);
            items.set(OUTPUT, output ? new ItemStack(PRODUCT.get(raw), STACK) : ItemStack.EMPTY);
        }

        int count(int slot) {
            return items.get(slot).getCount();
        }
    }

    /**
     * A chest or a barrel. The mover stands at {@code spot} and has the store on its {@code toStore} side.
     *
     * @param takes what may end up in it: what its filter names, or for the last one what no filter names
     */
    private record Store(String name, BlockPos at, BlockPos spot, Direction toStore, List<Item> takes,
                         List<BlockEntity> blocks, List<NonNullList<ItemStack>> halves) {
        int size() {
            return halves.size() * halves.getFirst().size();
        }

        ItemStack get(int slot) {
            NonNullList<ItemStack> half = halves.get(slot / halves.getFirst().size());
            return half.get(slot % half.size());
        }

        void set(int slot, ItemStack stack) {
            NonNullList<ItemStack> half = halves.get(slot / halves.getFirst().size());
            half.set(slot % half.size(), stack);
        }

        long held() {
            long held = 0;
            for (int slot = 0; slot < size(); slot++) {
                held += get(slot).getCount();
            }
            return held;
        }
    }

    /** What went where in the ticks of a row, as the harness finds it between two ticks. */
    private static final class Tally {
        /** Raw material that left the chests. */
        long rawDrawn;
        /** What the machines hold in their inputs and outputs, against the start of the row. */
        long heldMore;
        /** What they hold in their outputs alone, against the start of the row. */
        long finishedMore;
        long fuelDrawn;
        long delivered;
        /** What left the barrel things arrive in. */
        long sorted;
        /** Anything where it does not belong, or gone from where nothing may be taken. */
        long strays;
        final Map<String, Long> arrived = new LinkedHashMap<>();

        void add(Tally more) {
            rawDrawn += more.rawDrawn;
            heldMore += more.heldMore;
            finishedMore += more.finishedMore;
            fuelDrawn += more.fuelDrawn;
            delivered += more.delivered;
            sorted += more.sorted;
            strays += more.strays;
            more.arrived.forEach((store, count) -> arrived.merge(store, count, Long::sum));
        }

        long into(List<Store> stores) {
            long sum = 0;
            for (Store store : stores) {
                sum += arrived.getOrDefault(store.name(), 0L);
            }
            return sum;
        }
    }

    private static final class Base {
        final GameTestHelper helper;
        final List<Machine> machines = new ArrayList<>();
        /** Ores, food and fuel. */
        final Store mine;
        /** Stone, sand and everything else that is dug. */
        final Store quarry;
        /** Where the products go, each by a filter of one to three items. */
        final List<Store> products;
        final Store arrivals;
        /** Where the arrivals go: two by a filter of four items, and {@link #rest}, which takes what those do not. */
        final List<Store> sorted;
        final Store rest;
        final List<Store> all;
        private final Field furnaceItems = reach(AbstractFurnaceBlockEntity.class);
        private final Field barrelItems = reach(BarrelBlockEntity.class);
        private final Field chestItems = reach(ChestBlockEntity.class);
        private long heldBefore;
        private long finishedBefore;
        private long waiting;
        private int next;

        private Base(GameTestHelper helper) {
            this.helper = helper;
            row(Group.FURNACES, 1, 21, BACK_ROW);
            // A place is left free between these two, so that the pipes above them are two lines.
            row(Group.BLAST_FURNACES, 2, 12, FRONT_ROW);
            row(Group.SMOKERS, 14, 21, FRONT_ROW);
            quarry = chest("quarry", new BlockPos(0, 5, 0), Direction.EAST, new BlockPos(1, 5, 1), Direction.WEST, List.of());
            mine = chest("mine", new BlockPos(12, 5, 5), Direction.NORTH, new BlockPos(12, 5, 4), Direction.SOUTH, List.of());
            products = List.of(
                    barrel("metals", new BlockPos(21, 3, 6), Group.BLAST_FURNACES.products()),
                    barrel("building", new BlockPos(19, 3, 6), List.of(Items.GLASS, Items.STONE, Items.BRICK)),
                    barrel("food", new BlockPos(17, 3, 6), Group.SMOKERS.products()),
                    barrel("dye", new BlockPos(15, 3, 6), List.of(Items.GREEN_DYE)));
            arrivals = barrel("arrivals", new BlockPos(2, 2, 7), List.of());
            rest = chest("rest", new BlockPos(9, 2, 7), Direction.NORTH, new BlockPos(9, 2, 6), Direction.SOUTH, REST);
            sorted = List.of(barrel("gems", new BlockPos(4, 2, 7), GEMS), barrel("redstone", new BlockPos(6, 2, 7), REDSTONE), rest);
            all = Stream.of(List.of(quarry, mine, arrivals), products, sorted).flatMap(List::stream).toList();
        }

        static Base raise(GameTestHelper helper) {
            Base base = new Base(helper);
            for (Group group : Group.values()) {
                for (Item item : group.raw) {
                    if (!(group == Group.FURNACES ? QUARRY : MINE).contains(item)) {
                        throw new GameTestAssertException("the rig: nobody has any " + item + " for the " + group);
                    }
                }
            }
            LOGGER.info("[bench] rig typical base: {} machines, {} stores", base.machines.size(), base.all.size());
            return base;
        }

        /** The list itself, as in {@link PipeBenchmark.Hall}: the harness changes a store without telling anyone. */
        private static Field reach(Class<?> type) {
            try {
                Field items = type.getDeclaredField("items");
                items.setAccessible(true);
                return items;
            } catch (ReflectiveOperationException | RuntimeException thrown) {
                throw new GameTestAssertException("the rig: the item list of a " + type.getSimpleName() + " cannot be reached: " + thrown);
            }
        }

        private <T extends BlockEntity> T standing(BlockPos at, Class<T> type) {
            BlockEntity there = helper.getBlockEntity(at);
            if (!type.isInstance(there)) {
                throw new GameTestAssertException("the rig: no " + type.getSimpleName() + " at " + at + ", there is " + there);
            }
            return type.cast(there);
        }

        @SuppressWarnings("unchecked")
        private static NonNullList<ItemStack> list(Field items, BlockEntity of) {
            try {
                return (NonNullList<ItemStack>) items.get(of);
            } catch (IllegalAccessException thrown) {
                throw new GameTestAssertException("the rig: the item list of " + of + " cannot be read: " + thrown);
            }
        }

        private void row(Group group, int fromX, int toX, int z) {
            for (int x = fromX; x <= toX; x++) {
                BlockPos at = new BlockPos(x, FLOOR, z);
                helper.setBlock(at, group.block);
                AbstractFurnaceBlockEntity entity = standing(at, AbstractFurnaceBlockEntity.class);
                machines.add(new Machine(group, at, group.raw.get((x - fromX) % group.raw.size()), entity, list(furnaceItems, entity)));
            }
        }

        /** A barrel with the mover's place north of it. */
        private Store barrel(String name, BlockPos at, List<Item> takes) {
            helper.setBlock(at, Blocks.BARREL);
            BarrelBlockEntity entity = standing(at, BarrelBlockEntity.class);
            return new Store(name, at, at.north(), Direction.SOUTH, takes, List.of(entity), List.of(list(barrelItems, entity)));
        }

        /** A double chest: its second half is on the first one's right hand as it faces the player. */
        private Store chest(String name, BlockPos first, Direction front, BlockPos spot, Direction toStore, List<Item> takes) {
            BlockPos second = first.relative(front.getClockWise());
            BlockState state = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, front);
            helper.setBlock(first, state.setValue(ChestBlock.TYPE, ChestType.LEFT));
            helper.setBlock(second, state.setValue(ChestBlock.TYPE, ChestType.RIGHT));
            for (BlockPos half : List.of(first, second)) {
                if (helper.getBlockState(half).getValue(ChestBlock.TYPE) == ChestType.SINGLE) {
                    throw new GameTestAssertException("the rig: the " + name + " chest at " + half + " is a single one");
                }
            }
            ChestBlockEntity one = standing(first, ChestBlockEntity.class);
            ChestBlockEntity other = standing(second, ChestBlockEntity.class);
            BlockPos at = spot.relative(toStore);
            return new Store(name, at, spot, toStore, takes, List.of(one, other), List.of(list(chestItems, one), list(chestItems, other)));
        }

        Store giverOf(Group group) {
            return group == Group.FURNACES ? quarry : mine;
        }

        /** What a slot of a store holds in that phase when nobody touches it, always a full stack; null for an empty slot. */
        private @Nullable Item kept(Store store, int slot, Phase phase) {
            if (store == mine || store == quarry) {
                List<Item> holds = store == mine ? MINE : QUARRY;
                Item item = holds.get(slot % holds.size());
                return phase == Phase.IDLE && PRODUCT.containsKey(item) ? null : item;
            }
            if (store == arrivals) {
                return phase == Phase.BACKED_UP ? ARRIVING.get(slot % ARRIVING.size()) : null;
            }
            return phase == Phase.BACKED_UP || slot < store.size() / 2 ? store.takes().get(slot % store.takes().size()) : null;
        }

        /** The base as that phase begins, and everything in it told once that it changed. */
        void begin(Phase phase, boolean byTheMover) {
            for (Store store : all) {
                for (int slot = 0; slot < store.size(); slot++) {
                    Item item = kept(store, slot, phase);
                    store.set(slot, item == null ? ItemStack.EMPTY : new ItemStack(item, STACK));
                }
                store.blocks().forEach(BlockEntity::setChanged);
            }
            for (Machine machine : machines) {
                switch (phase) {
                    // A mover starts from nothing: that it fills a base at all is part of what the row says.
                    case WORKING -> machine.put(!byTheMover, !byTheMover, false);
                    case BACKED_UP -> machine.put(true, true, true);
                    case IDLE -> machine.put(false, true, false);
                }
                machine.entity().setChanged();
            }
            settleUp(phase, new Tally());
        }

        /**
         * Writes down what moved since the last call and puts the stores back to what the phase says they
         * hold, telling nobody. What the machines hold is left alone, and so is what still waits in the
         * arrivals while the base works.
         */
        void settleUp(Phase phase, Tally tally) {
            for (Store store : all) {
                if (store == arrivals && phase == Phase.WORKING) {
                    long held = store.held();
                    tally.sorted += waiting - held;
                    waiting = held;
                    continue;
                }
                for (int slot = 0; slot < store.size(); slot++) {
                    Item item = kept(store, slot, phase);
                    ItemStack there = store.get(slot);
                    if (item == null ? there.isEmpty() : there.is(item) && there.getCount() == STACK) {
                        continue;
                    }
                    if (item != null) {
                        gone(store, item, STACK - (there.is(item) ? there.getCount() : 0), tally);
                    }
                    if (item == null || !there.is(item)) {
                        came(store, there, tally);
                    }
                    store.set(slot, item == null ? ItemStack.EMPTY : new ItemStack(item, STACK));
                }
            }
            if (phase != Phase.WORKING) {
                waiting = arrivals.held();
            }
            long held = 0;
            long finished = 0;
            for (Machine machine : machines) {
                finished += machine.count(Machine.OUTPUT);
                held += machine.count(Machine.INPUT) + machine.count(Machine.OUTPUT);
            }
            tally.heldMore += held - heldBefore;
            tally.finishedMore += finished - finishedBefore;
            heldBefore = held;
            finishedBefore = finished;
        }

        private void gone(Store store, Item item, int count, Tally tally) {
            if (store == arrivals) {
                tally.sorted += count;
            } else if (store == mine && FUEL.contains(item)) {
                tally.fuelDrawn += count;
            } else if (PRODUCT.containsKey(item)) {
                tally.rawDrawn += count;
            } else {
                tally.strays += count;
            }
        }

        private static void came(Store store, ItemStack stack, Tally tally) {
            if (stack.isEmpty()) {
                return;
            }
            if (store.takes().contains(stack.getItem())) {
                tally.arrived.merge(store.name(), (long) stack.getCount(), Long::sum);
            } else {
                tally.strays += stack.getCount();
            }
        }

        /** The harness in the mover's place, for a baseline of machines at work: fed, fuelled, emptied, and the arrivals gone. */
        void feedByHand() {
            for (Machine machine : machines) {
                machine.put(true, true, false);
            }
            for (int slot = 0; slot < arrivals.size(); slot++) {
                arrivals.set(slot, ItemStack.EMPTY);
            }
            settleUp(Phase.WORKING, new Tally());
        }

        /** The next kind in line lies in the arrivals; whoever brought it says so inside the window ({@link #tellArrivals}). */
        void deliver(Tally tally) {
            for (int slot = 0; slot < arrivals.size(); slot++) {
                if (arrivals.get(slot).isEmpty()) {
                    arrivals.set(slot, new ItemStack(ARRIVING.get(next++ % ARRIVING.size()), DELIVERY));
                    tally.delivered += DELIVERY;
                    waiting += DELIVERY;
                    return;
                }
            }
            throw new GameTestAssertException("the arrivals are full: what lies there is not put away");
        }

        void tellArrivals() {
            arrivals.blocks().forEach(BlockEntity::setChanged);
        }

        /** Machines with something to smelt and something to burn. */
        long supplied() {
            return machines.stream().filter(machine -> machine.count(Machine.INPUT) > 0
                    && (machine.count(Machine.FUEL_SLOT) > 0
                    || helper.getBlockState(machine.at()).getValue(AbstractFurnaceBlock.LIT))).count();
        }

        /** What all machines together can finish in that many ticks. */
        double possible(int ticks) {
            return machines.stream().mapToDouble(machine -> ticks / (double) machine.group().ticks).sum();
        }

        void clear() {
            for (Store store : all) {
                for (int slot = 0; slot < store.size(); slot++) {
                    store.set(slot, ItemStack.EMPTY);
                }
                for (BlockEntity block : store.blocks()) {
                    helper.getLevel().removeBlock(block.getBlockPos(), false);
                }
            }
            for (Machine machine : machines) {
                machine.put(false, false, false);
                helper.setBlock(machine.at(), Blocks.AIR);
            }
            PipeBenchmark.Watch.sweep(helper.getLevel());
        }
    }

    // ------------------------------------------------------------------ the run

    /**
     * @param round which time round, and {@link #PRACTICE_ROUND} for the one nobody times
     * @param ticks how many of its ticks are timed, after the warm-up
     */
    private record Step(int round, Phase phase, Part part, int warmup, int ticks, @Nullable Runnable before) {
        boolean byTheMover() {
            return part == Part.MOVER;
        }

        String named() {
            return phase.word() + (byTheMover() ? "" : " without a mover") + ", round " + round;
        }
    }

    private enum Part {
        BASELINE,
        MOVER
    }

    /** A step that has run. It becomes part of a row at the end, when the baseline is known from both sides. */
    private record Closed(Step step, Samples samples, Tally tally, long supplied) {
    }

    /**
     * What the mover adds, once a round: the round's ticks with it against the middle of the baseline before
     * it and the one after it. The rounds are as many readings of one thing, so half of how far they lie
     * apart is how well it is known.
     */
    private record Added(List<Double> rounds) {
        double middle() {
            return rounds.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        }

        double noise() {
            return (rounds.stream().mapToDouble(Double::doubleValue).max().orElse(0)
                    - rounds.stream().mapToDouble(Double::doubleValue).min().orElse(0)) / 2;
        }

        /** Whether it stands out of the rounds' own spread and of what the method makes up for no mover at all. */
        boolean told(double baseline) {
            return Math.abs(middle()) >= Math.max(PipeBenchmark.STANDS_OUT * noise(), MADE_UP * baseline);
        }

        String each() {
            return each(rounds);
        }

        static String each(List<Double> values) {
            return String.join(" ", values.stream().map(value -> String.format(Locale.ROOT, "%.1f", value)).toList());
        }
    }

    private static final class Run implements PipeBenchmark.Timed {
        private final Base base;
        private final Supplier<Mover> movers;
        private final Clock clock = new Clock();
        private final PipeBenchmark.Watch watch;
        private final List<Step> steps = new ArrayList<>();
        private final List<Closed> closed = new ArrayList<>();
        private final List<String> rows = new ArrayList<>();
        private final List<String> wrong = new ArrayList<>();
        /** The one that stands, or the last that did: a new one is built every round. */
        private Mover mover;
        private int index;
        private int calls;
        private Samples samples;
        private Tally tally = new Tally();
        private long supplied;
        private String rate = "";
        private boolean stands;
        private boolean over;
        private boolean written;

        Run(Base base, Supplier<Mover> movers) {
            this.base = base;
            this.movers = movers;
            mover = movers.get();
            watch = new PipeBenchmark.Watch(base.helper.getLevel());
            steps.add(new Step(PRACTICE_ROUND, Phase.WORKING, Part.BASELINE, PipeBenchmark.settle(PRACTICE), 0, null));
            steps.add(new Step(PRACTICE_ROUND, Phase.BACKED_UP, Part.BASELINE, PRACTICE, 0, null));
            steps.add(new Step(PRACTICE_ROUND, Phase.IDLE, Part.BASELINE, PRACTICE, 0, null));
            steps.add(new Step(PRACTICE_ROUND, Phase.WORKING, Part.MOVER, FILL + PRACTICE, 0, this::putUp));
            steps.add(new Step(PRACTICE_ROUND, Phase.BACKED_UP, Part.MOVER, PRACTICE, 0, null));
            steps.add(new Step(PRACTICE_ROUND, Phase.IDLE, Part.MOVER, PRACTICE, 0, null));
            for (int round = 1; round <= ROUNDS; round++) {
                baseline(round);
                steps.add(new Step(round, Phase.WORKING, Part.MOVER, FILL, WORKING_TICKS, this::putUp));
                steps.add(new Step(round, Phase.BACKED_UP, Part.MOVER, COOL, RESTING_TICKS, null));
                steps.add(new Step(round, Phase.IDLE, Part.MOVER, WARMUP, RESTING_TICKS, null));
            }
            baseline(ROUNDS + 1);
            samples = new Samples(steps.getFirst().ticks());
        }

        /** The base alone, which ends the round before and begins that one. */
        private void baseline(int round) {
            steps.add(new Step(round, Phase.WORKING, Part.BASELINE, WARMUP, BASELINE_TICKS, this::takeDown));
            steps.add(new Step(round, Phase.BACKED_UP, Part.BASELINE, COOL, BASELINE_TICKS, null));
            steps.add(new Step(round, Phase.IDLE, Part.BASELINE, WARMUP, BASELINE_TICKS, null));
        }

        @Override
        public String mover() {
            return mover.name() + " in a typical base";
        }

        @Override
        public int length() {
            return 2 + steps.stream().mapToInt(step -> step.warmup() + step.ticks()).sum();
        }

        @Override
        public boolean over() {
            return over;
        }

        @Override
        public List<String> wrong() {
            return wrong;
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
                wrong.add("stopped at " + steps.get(Math.min(index, steps.size() - 1)).named() + ": " + thrown);
                finish();
            }
        }

        private void advance(Clock.Reading now) {
            Step step = steps.get(index);
            if (clock.close(now, samples)) {
                base.settleUp(step.phase(), tally);
                if (calls == step.warmup() + step.ticks()) {
                    close(step);
                    if (++index == steps.size()) {
                        finish();
                        return;
                    }
                    calls = 0;
                    step = steps.get(index);
                    samples = new Samples(step.ticks());
                }
            }
            if (calls == 0 && step.before() != null) {
                step.before().run();
            }
            boolean byHand = !step.byTheMover() || !mover.works();
            if (calls == 0) {
                base.begin(step.phase(), !byHand);
            }
            if (calls == 0 || calls == step.warmup()) {
                tally = new Tally();
                supplied = base.supplied();
            }
            if (calls == step.warmup() - 1) {
                // In the practice round too: its baseline is the only one no mover has stood before.
                watch.look(step.named(), !step.byTheMover(), wrong);
            }
            if (calls == step.warmup()) {
                clock.begin();
            }
            if (step.phase() == Phase.WORKING && byHand) {
                base.feedByHand();
            }
            boolean delivery = step.phase() == Phase.WORKING && calls % DELIVERED_EVERY == 0;
            if (delivery) {
                base.deliver(tally);
            }
            if (stands) {
                mover.feed();
            }
            boolean timed = calls >= step.warmup();
            calls++;
            clock.open(timed);
            if (delivery) {
                base.tellArrivals();
            }
        }

        private void close(Step step) {
            if (step.ticks() == 0) {
                return;
            }
            clock.end(samples);
            if (step.byTheMover()) {
                if (rate.isEmpty()) {
                    // What it is set to is read while it stands; the rows are written after it is gone.
                    rate = mover.rate();
                }
                if (mover.works()) {
                    judge(step);
                }
            }
            closed.add(new Closed(step, samples, tally, supplied));
            LOGGER.info("[bench-step] {} {} {}: {} ticks, {} us a tick", mover.name(), step.part(), step.named(), samples.count,
                    String.format(Locale.ROOT, "%.1f", samples.mean(samples.nanos) / 1_000));
        }

        /** Whether the step just closed is a measurement of what its row is named for. */
        private void judge(Step step) {
            String row = step.named();
            long out = tally.into(base.products);
            long in = tally.heldMore + out;
            long put = tally.into(base.sorted);
            if (tally.strays > 0) {
                wrong.add(row + ": " + tally.strays + " items went where they do not belong");
            }
            if (step.phase() != Phase.WORKING) {
                if (tally.rawDrawn != 0 || tally.fuelDrawn != 0 || tally.sorted != 0 || tally.heldMore != 0 || out != 0 || put != 0) {
                    wrong.add(row + ": something moved, so this is not a base at rest: " + moved(tally));
                }
                return;
            }
            double possible = base.possible(samples.count);
            if (supplied < base.machines.size()) {
                wrong.add(row + ": " + supplied + " of " + base.machines.size() + " machines had raw material and fuel after "
                        + step.warmup() + " ticks");
            }
            if (in < KEPT_UP * possible || out < KEPT_UP * possible || put < KEPT_UP * tally.delivered) {
                wrong.add(String.format(Locale.ROOT, "%s: the mover did not keep up with %.0f smelts and %d arrivals: %s", row,
                        possible, tally.delivered, moved(tally)));
            }
            if (in * KEPT_UP > possible) {
                wrong.add(String.format(Locale.ROOT, "%s: %d raw items went in where %.0f can be smelted, so the machines were "
                        + "still being filled", row, in, possible));
            }
            if (mover.conserves() && (in != tally.rawDrawn || put != tally.sorted)) {
                wrong.add(row + ": what left the stores is not what arrived: " + moved(tally));
            }
        }

        /** What went from where to where, for a row and for what is wrong with it. */
        private String moved(Tally tally) {
            long out = tally.into(base.products);
            StringBuilder arrived = new StringBuilder();
            for (Store store : Stream.concat(base.products.stream(), base.sorted.stream()).toList()) {
                arrived.append(arrived.isEmpty() ? "" : " ").append(store.name()).append(' ')
                        .append(tally.arrived.getOrDefault(store.name(), 0L));
            }
            return String.format(Locale.ROOT, "raw_drawn=%d raw_arrived=%d fuel_drawn=%d products_made=%d products_arrived=%d "
                            + "delivered=%d sorted_drawn=%d sorted_arrived=%d strays=%d stores=\"%s\"", tally.rawDrawn,
                    tally.heldMore + out, tally.fuelDrawn, tally.finishedMore + out, out, tally.delivered, tally.sorted,
                    tally.into(base.sorted), tally.strays, arrived);
        }

        private void write() {
            if (written) {
                return;
            }
            written = true;
            for (Phase phase : Phase.values()) {
                List<Closed> without = closed(phase, Part.BASELINE);
                List<Closed> with = closed(phase, Part.MOVER);
                if (!without.isEmpty()) {
                    rows.add(begun(without) + " each_round_us=\""
                            + Added.each(without.stream().map(step -> mean(step.samples())).toList()) + '"');
                }
                if (!with.isEmpty()) {
                    rows.add(row(phase, without, with));
                }
            }
            rows.forEach(LOGGER::info);
        }

        private List<Closed> closed(Phase phase, Part part) {
            return closed.stream().filter(step -> step.step().phase() == phase && step.step().part() == part).toList();
        }

        private static double mean(Samples samples) {
            return samples.mean(samples.nanos) / 1_000;
        }

        private static double middle(Samples samples) {
            return samples.at(0.5) / 1_000.0;
        }

        private String begun(List<Closed> rounds) {
            Step step = rounds.getFirst().step();
            return String.format(Locale.ROOT, "[bench] mover=%s scenario=%s step=%s phase=%s ", mover.name(), TYPICAL,
                    step.part().name().toLowerCase(Locale.ROOT), step.phase().word())
                    + clock.columns(Samples.together(rounds.stream().map(Closed::samples).toList()));
        }

        /** The mover's part of a phase, a value a round, by that way of reading a round's ticks. */
        private static Added added(List<Closed> without, List<Closed> with, ToDoubleFunction<Samples> reading) {
            Map<Integer, Samples> bare = without.stream().collect(Collectors.toMap(step -> step.step().round(), Closed::samples));
            List<Double> rounds = new ArrayList<>();
            for (Closed step : with) {
                Samples before = bare.get(step.step().round());
                Samples after = bare.get(step.step().round() + 1);
                if (before != null && after != null) {
                    rounds.add(reading.applyAsDouble(step.samples())
                            - (reading.applyAsDouble(before) + reading.applyAsDouble(after)) / 2);
                }
            }
            return new Added(rounds);
        }

        private String row(Phase phase, List<Closed> without, List<Closed> with) {
            StringBuilder text = new StringBuilder(begun(with));
            Added added = added(without, with, Run::mean);
            if (added.rounds().size() < ROUNDS) {
                text.append(" above_baseline_us=NOT_MEASURED noise_us=NOT_MEASURED");
            } else {
                double baseline = mean(Samples.together(without.stream().map(Closed::samples).toList()));
                // The same from the middle tick of each: it does not see a burst every so many ticks, and
                // neither a long tick that is the computer's.
                Added middle = added(without, with, Run::middle);
                text.append(String.format(Locale.ROOT, " baseline_us=%.1f above_baseline_us=%.1f noise_us=%.1f told_from_noise=%s"
                                + " share_of_tick=%.2f%% each_round_us=\"%s\" median_above_us=%.1f median_noise_us=%.1f", baseline,
                        added.middle(), added.noise(), added.told(baseline) ? "yes" : "no", added.middle() / TICK_US * 100, added.each(),
                        middle.middle(), middle.noise()));
                if (!added.told(baseline) && added.noise() > RESTLESS * baseline) {
                    wrong.add(String.format(Locale.ROOT, "%s: what the mover adds lies %.1f us apart from round to round (%s) over a "
                            + "baseline of %.1f us: the computer was too busy to measure on", phase.word(), 2 * added.noise(),
                            added.each(), baseline));
                } else if (!mover.works() && added.told(baseline)) {
                    wrong.add(String.format(Locale.ROOT, "%s: nobody adds %.1f us (%s), so the rounds' two halves differ in more than "
                            + "the mover", phase.word(), added.middle(), added.each()));
                }
            }
            if (!mover.works()) {
                return text.toString();
            }
            Tally all = new Tally();
            with.forEach(step -> all.add(step.tally()));
            if (phase == Phase.WORKING) {
                text.append(String.format(Locale.ROOT, " machines_supplied=%d/%d products_possible=%.0f",
                        with.stream().mapToLong(Closed::supplied).min().orElse(0), base.machines.size(),
                        base.possible(with.stream().mapToInt(step -> step.samples().count).sum())));
            }
            return text.append(' ').append(moved(all)).append(" rate=\"").append(rate).append('"').toString();
        }

        private void putUp() {
            mover = movers.get();
            stands = true;
            mover.build(base);
        }

        private void takeDown() {
            if (stands) {
                stands = false;
                mover.remove(base);
                PipeBenchmark.Watch.sweep(base.helper.getLevel());
            }
        }

        private void finish() {
            over = true;
            try {
                takeDown();
                base.clear();
            } catch (Throwable thrown) {
                LOGGER.error("[bench] {} could not be taken down", mover(), thrown);
                wrong.add("the rig could not be taken down: " + thrown);
            }
            write();
        }

        @Override
        public void report() {
            write();
            PipeBenchmark.keep(mover(), rows);
        }
    }

    // ------------------------------------------------------------------ the movers

    private interface Mover {
        String name();

        /** Everything a player places, links and filters, on the base that already stands. */
        void build(Base base);

        /** What it is set to, read back from what stands. */
        String rate();

        /** False for {@link Nobody}: the harness feeds and empties the machines as in a baseline. */
        default boolean works() {
            return true;
        }

        /** What the player's power plant does, outside the window. */
        default void feed() {
        }

        /** Whether an item that leaves a store must be in another by the end of the same tick. */
        default boolean conserves() {
            return false;
        }

        void remove(Base base);
    }

    /** Nothing is built and the harness does the mover's work, so its rows are what the method reads for no mover at all. */
    private static final class Nobody implements Mover {
        @Override
        public String name() {
            return "nobody";
        }

        @Override
        public boolean works() {
            return false;
        }

        @Override
        public void build(Base base) {
        }

        @Override
        public String rate() {
            return "nothing";
        }

        @Override
        public void remove(Base base) {
        }
    }

    // The jobs a mover with channels keeps apart, each on its own: the raw material of a group on the
    // channel of its number, then these.
    private static final int FUEL_CHANNEL = Group.values().length;
    private static final int PRODUCT_CHANNEL = FUEL_CHANNEL + 1;
    private static final int ARRIVALS_CHANNEL = PRODUCT_CHANNEL + 1;
    private static final int CHANNELS = ARRIVALS_CHANNEL + 1;

    /**
     * Ours: a pad on the top, the inner side and the underside of every machine and one on every store,
     * all on one network, a channel a job. The sending pad of a chest has a filter a channel, the pad of
     * a store that is for something has one for what it takes, and the chest for the rest comes last by
     * priority. A gold tier upgrade in every pad; amount and wait are left as the tier sets them.
     */
    private static final class Pads implements Mover {
        private static final BlockPos INJECTOR = new BlockPos(23, 2, 0);
        private final Set<BlockPos> spots = new LinkedHashSet<>();
        private @Nullable EnergyInjectorBlockEntity injector;
        private @Nullable PadFace sharing;
        private @Nullable PadFace sorting;
        private @Nullable UUID network;
        private int pads;

        @Override
        public String name() {
            return "pads";
        }

        @Override
        public void build(Base base) {
            GameTestHelper helper = base.helper;
            LinkNetworkManager manager = LogicPadTests.manager(helper);
            helper.setBlock(INJECTOR, ModBlocks.ENERGY_INJECTOR.get());
            injector = base.standing(INJECTOR, EnergyInjectorBlockEntity.class);
            Map<Store, PadFace> onStores = new IdentityHashMap<>();
            for (Store store : base.all) {
                onStores.put(store, pad(base, store.spot(), store.toStore()));
            }
            manager.joinInjector(injector, network);
            for (int channel = 0; channel < CHANNELS; channel++) {
                manager.setChannelKind(network, channel, TransferKind.ITEM, true);
            }
            for (Machine machine : base.machines) {
                take(pad(base, machine.at().above(), Direction.DOWN), machine.group().ordinal());
                take(pad(base, machine.at().relative(machine.fuelSide()), machine.fuelSide().getOpposite()), FUEL_CHANNEL);
                give(pad(base, machine.at().below(), Direction.UP), PRODUCT_CHANNEL);
            }
            for (Group group : Group.values()) {
                PadFace giver = onStores.get(base.giverOf(group));
                // A share for every machine of the group, as the other two movers' round robin does it.
                give(giver, group.ordinal()).setDistribution(Distribution.EVEN_SPLIT);
                filter(giver, group.ordinal(), group.raw);
            }
            sharing = onStores.get(base.mine);
            give(sharing, FUEL_CHANNEL).setDistribution(Distribution.EVEN_SPLIT);
            filter(sharing, FUEL_CHANNEL, FUEL);
            for (Store store : base.products) {
                take(onStores.get(store), PRODUCT_CHANNEL);
                filter(onStores.get(store), PRODUCT_CHANNEL, store.takes());
            }
            sorting = onStores.get(base.arrivals);
            give(sorting, ARRIVALS_CHANNEL);
            for (Store store : base.sorted) {
                PadChannel taking = take(onStores.get(store), ARRIVALS_CHANNEL);
                if (store == base.rest) {
                    taking.setPriority(-1);
                } else {
                    filter(onStores.get(store), ARRIVALS_CHANNEL, store.takes());
                }
            }
            LOGGER.info("[bench] rig typical pads: {} pads in {} blocks, one injector, one network", pads, spots.size());
        }

        private PadFace pad(Base base, BlockPos spot, Direction toHost) {
            LogicPadTests.pad(base.helper, spot, toHost);
            spots.add(spot);
            PadFace face = base.standing(spot, LogicPadBlockEntity.class).face(toHost);
            if (face == null) {
                throw new GameTestAssertException("the rig: no pad at " + spot + " towards " + toHost);
            }
            network = LogicPadTests.manager(base.helper).join(face, network);
            face.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, ModItems.GOLD_TIER_UPGRADE.toStack());
            pads++;
            return face;
        }

        private static PadChannel take(PadFace pad, int channel) {
            PadChannel link = pad.link(channel, TransferKind.ITEM);
            link.setRole(true, false);
            return link;
        }

        private static PadChannel give(PadFace pad, int channel) {
            PadChannel link = pad.link(channel, TransferKind.ITEM);
            link.setRole(false, true);
            link.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
            return link;
        }

        private static void filter(PadFace pad, int channel, List<Item> items) {
            FilterContents contents = FilterContents.EMPTY;
            for (Item item : items) {
                contents = contents.add(FilterContents.Entry.ofItem(new ItemStack(item)));
            }
            ItemStack filter = ModItems.FILTER.toStack();
            FilterItem.setContents(filter, contents);
            pad.filterHandler().setStackInSlot(PadFace.filterSlot(channel, TransferKind.ITEM), filter);
        }

        @Override
        public String rate() {
            PadChannel link = sharing.link(FUEL_CHANNEL, TransferKind.ITEM);
            return link.amount() + " a send, a send every " + link.delayTicks() + " ticks (as the tier sets them), gold tier in every pad, "
                    + "raw material and fuel " + word(link.distribution(PadAction.OUT)) + ", the rest "
                    + word(sorting.link(ARRIVALS_CHANNEL, TransferKind.ITEM).distribution(PadAction.OUT)) + ", " + pads + " pads, " + CHANNELS + " channels";
        }

        private static String word(Distribution distribution) {
            return distribution.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        }

        @Override
        public void feed() {
            injector.energyStorage().setEnergy(injector.energyStorage().capacity());
        }

        @Override
        public boolean conserves() {
            return true;
        }

        @Override
        public void remove(Base base) {
            for (BlockPos spot : spots) {
                base.helper.setBlock(spot, Blocks.AIR);
            }
            base.helper.setBlock(INJECTOR, Blocks.AIR);
            if (network != null) {
                LogicPadTests.manager(base.helper).delete(network, LogicPadTests.testPlayer(base.helper, "bench", 2));
            }
        }
    }

    /**
     * Pipez: it has no channels, so a line of pipe a job, laid by a player's clicks. The pipe at a chest
     * pulls what its filter lists; the pipe under a machine pulls everything and its filter says which
     * store each product goes to, as the mod's Filter Destination Tool writes it. The chest for the rest
     * is named for everything and struck out for what the filtered stores take. An Advanced Upgrade on
     * every pulling side, the first one that has a filter.
     */
    private static final class Pipez implements Mover {
        private static final String FILTER = "de.maxhenkel.pipez.ItemFilter";
        private static final String DESTINATION = "de.maxhenkel.pipez.DirectionalPosition";
        private static final String TAGS = "de.maxhenkel.pipez.corelib.tag.TagUtils";
        private final Set<BlockPos> pipes = new LinkedHashSet<>();
        private @Nullable Block pipe;
        private @Nullable Object itemType;
        private int pulling;
        private String rate = "";

        @Override
        public String name() {
            return "pipez";
        }

        @Override
        public void build(Base base) {
            GameTestHelper helper = base.helper;
            pipe = CompatTests.block("pipez:item_pipe");
            itemType = PipeBenchmark.Pipez.itemType();
            CompatTests.aProfileCacheAsOnARealServer(helper.getLevel().getServer());
            ServerPlayer player = CompatTests.aPlayerWhoCanBeToldThings(helper);
            // The raw material of the furnaces, of the blast furnaces and of the smokers.
            lay(helper, player, 1, 5, 1, 21, 5, 1);
            lay(helper, player, 12, 5, 4, 12, 5, 3);
            lay(helper, player, 11, 5, 3, 2, 5, 3);
            lay(helper, player, 14, 5, 5, 14, 5, 3);
            lay(helper, player, 15, 5, 3, 21, 5, 3);
            // The fuel: under the chest, round the west end and between the rows.
            lay(helper, player, 12, 4, 5, 0, 4, 5);
            lay(helper, player, 0, 4, 4, 0, 4, 2);
            lay(helper, player, 1, 4, 2, 21, 4, 2);
            // The products: under both rows, joined at the east end, and along the four barrels.
            lay(helper, player, 1, 3, 1, 22, 3, 1);
            lay(helper, player, 2, 3, 3, 21, 3, 3);
            lay(helper, player, 22, 3, 2, 22, 3, 5);
            lay(helper, player, 21, 3, 5, 15, 3, 5);
            // The arrivals.
            lay(helper, player, 2, 2, 6, 9, 2, 6);

            Store mine = base.mine;
            pull(base, base.quarry.spot(), base.quarry.toStore(), list(Group.FURNACES.raw), true);
            pull(base, mine.spot(), mine.toStore(), list(Group.BLAST_FURNACES.raw), true);
            pull(base, new BlockPos(14, 5, 5), Direction.WEST, list(Group.SMOKERS.raw), true);
            pull(base, new BlockPos(12, 4, 5), Direction.UP, list(FUEL), true);
            // A store no line of a filter names takes whatever comes, so the list of every machine names all
            // four stores: one upgrade is written once and copied in the crafting grid.
            List<Object> products = new ArrayList<>();
            for (Store store : base.products) {
                for (Item product : store.takes()) {
                    products.add(entry(helper, product, store, false));
                }
            }
            for (Machine machine : base.machines) {
                pull(base, machine.at().below(), Direction.UP, products, false);
                connected(helper, machine.at().above(), Direction.DOWN);
                connected(helper, machine.at().relative(machine.fuelSide()), machine.fuelSide().getOpposite());
            }
            List<Object> sorting = new ArrayList<>();
            for (Store store : base.sorted) {
                if (store == base.rest) {
                    sorting.add(entry(helper, null, store, false));
                } else {
                    for (Item item : store.takes()) {
                        sorting.add(entry(helper, item, store, false));
                        sorting.add(entry(helper, item, base.rest, true));
                    }
                }
            }
            pull(base, base.arrivals.spot(), base.arrivals.toStore(), sorting, false);
            for (Store store : Stream.concat(base.products.stream(), base.sorted.stream()).toList()) {
                connected(helper, store.spot(), store.toStore());
            }
            BlockEntity tile = helper.getBlockEntity(mine.spot());
            rate = CompatTests.call(PipeBenchmark.Pipez.ITEM_TYPE, itemType, "getRate", tile, mine.toStore()) + " a pull, a pull every "
                    + CompatTests.call(PipeBenchmark.Pipez.ITEM_TYPE, itemType, "getSpeed", tile, mine.toStore())
                    + " ticks (as the upgrade sets them), Advanced Upgrade on each of " + pulling + " pulling sides, raw material and fuel "
                    + PipeBenchmark.Pipez.spreadAt(tile, mine.toStore(), itemType) + ", the rest " + PipeBenchmark.Pipez.spreadAt(helper.getBlockEntity(base.arrivals.spot()),
                    base.arrivals.toStore(), itemType)
                    + ", " + pipes.size() + " pipes in 6 lines";
            LOGGER.info("[bench] rig typical pipez: {} pipes, {} sides pulling", pipes.size(), pulling);
        }

        /** A straight run of pipe, each piece clicked onto a block that already stands beside it. */
        private void lay(GameTestHelper helper, ServerPlayer player, int x, int y, int z, int toX, int toY, int toZ) {
            BlockPos spot = new BlockPos(x, y, z);
            BlockPos last = new BlockPos(toX, toY, toZ);
            while (true) {
                put(helper, player, spot);
                if (spot.equals(last)) {
                    return;
                }
                spot = spot.offset(Integer.signum(toX - spot.getX()), Integer.signum(toY - spot.getY()), Integer.signum(toZ - spot.getZ()));
            }
        }

        private void put(GameTestHelper helper, ServerPlayer player, BlockPos spot) {
            for (Direction side : Direction.values()) {
                if (!helper.getBlockState(spot.relative(side)).isAir()) {
                    // Crouching, or the chest, the machine or the pipe that is clicked opens.
                    CompatTests.click(helper, player, new ItemStack(pipe), spot.relative(side), side.getOpposite(), true);
                    break;
                }
            }
            if (!helper.getBlockState(spot).is(pipe)) {
                throw new GameTestAssertException("the rig: no pipe at " + spot + ", there is " + helper.getBlockState(spot));
            }
            pipes.add(spot);
        }

        private List<Object> list(List<Item> items) {
            return items.stream().map(item -> entry(null, item, null, false)).toList();
        }

        /** A line of a filter: that item, or any, for that store, or any; {@code not} strikes it out. */
        private static Object entry(@Nullable GameTestHelper helper, @Nullable Item item, @Nullable Store store, boolean not) {
            Object entry = CompatTests.make(FILTER);
            if (item != null) {
                String id = BuiltInRegistries.ITEM.getKey(item).toString();
                CompatTests.call(FILTER, entry, "setTag", CompatTests.call(TAGS, null, "getItem", id, true));
            }
            if (store != null) {
                // The store's side the pipe is on, which is the side a player clicks with the tool.
                CompatTests.call(FILTER, entry, "setDestination",
                        CompatTests.make(DESTINATION, helper.absolutePos(store.at()), store.toStore().getOpposite()));
            }
            CompatTests.call(FILTER, entry, "setInvert", not);
            return entry;
        }

        private void pull(Base base, BlockPos spot, Direction side, List<Object> filter, boolean shared) {
            GameTestHelper helper = base.helper;
            BlockPos at = helper.absolutePos(spot);
            CompatTests.call(PipeBenchmark.Pipez.PIPE, pipe, "setExtracting", helper.getLevel(), at, side, true);
            if (!Boolean.TRUE.equals(CompatTests.call(PipeBenchmark.Pipez.PIPE, pipe, "isExtracting", helper.getLevel(), at, side))) {
                throw new GameTestAssertException("the rig: the pipe at " + spot + " does not pull from its " + side);
            }
            BlockEntity tile = helper.getBlockEntity(spot);
            CompatTests.call(PipeBenchmark.Pipez.UPGRADES, tile, "setUpgradeItem", side,
                    new ItemStack(CompatTests.item("pipez:advanced_upgrade")));
            CompatTests.call(PipeBenchmark.Pipez.UPGRADES, tile, "setFilters", side, itemType, filter);
            if (shared) {
                CompatTests.call(PipeBenchmark.Pipez.UPGRADES, tile, "setDistribution", side, itemType,
                        PipeBenchmark.Pipez.spread("ROUND_ROBIN"));
            }
            Object kept = CompatTests.call(PipeBenchmark.Pipez.UPGRADES, tile, "getFilters", side, itemType);
            if (!(kept instanceof List<?> lines) || lines.size() != filter.size()) {
                throw new GameTestAssertException("the rig: the pipe at " + spot + " has the filter " + kept + ", not " + filter.size() + " lines");
            }
            pulling++;
        }

        private void connected(GameTestHelper helper, BlockPos spot, Direction side) {
            if (!Boolean.TRUE.equals(CompatTests.call(PipeBenchmark.Pipez.PIPE, pipe, "isConnected", helper.getLevel(),
                    helper.absolutePos(spot), side))) {
                throw new GameTestAssertException("the rig: the pipe at " + spot + " is not connected to its " + side);
            }
        }

        @Override
        public String rate() {
            return rate;
        }

        @Override
        public void remove(Base base) {
            for (BlockPos spot : pipes) {
                base.helper.setBlock(spot, Blocks.AIR);
            }
        }
    }

    /**
     * Logistics Network: a node on every machine and every store, one network, a channel a job. A node
     * reaches each face of its block by the side a channel is set to, so a machine needs one where the
     * others need three. Filters and the last place of the chest for the rest are as in {@link Pads}. A
     * gold upgrade in every node; amount and wait are left as the mod sets them when it goes in.
     */
    private static final class LogisticsNetwork implements Mover {
        private final List<Entity> nodes = new ArrayList<>();
        private @Nullable Entity sharing;
        private @Nullable Entity sorting;
        private @Nullable UUID network;

        @Override
        public String name() {
            return "logisticsnetworks";
        }

        @Override
        public void build(Base base) {
            GameTestHelper helper = base.helper;
            ServerLevel level = helper.getLevel();
            CompatTests.aProfileCacheAsOnARealServer(level.getServer());
            ServerPlayer player = CompatTests.aPlayerWhoCanBeToldThings(helper);
            Map<Store, Entity> onStores = new IdentityHashMap<>();
            for (Store store : base.all) {
                onStores.put(store, node(helper, player, store.at(), store.toStore().getOpposite()));
            }
            for (Machine machine : base.machines) {
                Entity node = node(helper, player, machine.at(), Direction.UP);
                channel(node, machine.group().ordinal(), false, Direction.UP);
                channel(node, FUEL_CHANNEL, false, machine.fuelSide());
                channel(node, PRODUCT_CHANNEL, true, Direction.DOWN);
            }
            for (Group group : Group.values()) {
                Object giving = channel(onStores.get(base.giverOf(group)), group.ordinal(), true, Direction.UP);
                shared(giving);
                filter(level, giving, group.raw);
            }
            sharing = onStores.get(base.mine);
            Object fuel = channel(sharing, FUEL_CHANNEL, true, Direction.UP);
            shared(fuel);
            filter(level, fuel, FUEL);
            for (Store store : base.products) {
                filter(level, channel(onStores.get(store), PRODUCT_CHANNEL, false, Direction.UP), store.takes());
            }
            sorting = onStores.get(base.arrivals);
            channel(sorting, ARRIVALS_CHANNEL, true, Direction.UP);
            for (Store store : base.sorted) {
                Object taking = channel(onStores.get(store), ARRIVALS_CHANNEL, false, Direction.UP);
                if (store == base.rest) {
                    call(taking, "setPriority", -1);
                } else {
                    filter(level, taking, store.takes());
                }
            }
            network = PipeBenchmark.LogisticsNetwork.join(level, player.getUUID(), nodes);
            PipeBenchmark.LogisticsNetwork.changed(level, network);
            LOGGER.info("[bench] rig typical logisticsnetworks: {} nodes on one network", nodes.size());
        }

        /** A node with its upgrade in. Its channels are off as it is placed. */
        private Entity node(GameTestHelper helper, ServerPlayer player, BlockPos on, Direction face) {
            Entity node = PipeBenchmark.LogisticsNetwork.node(helper, player, on, face);
            CompatTests.call(PipeBenchmark.LogisticsNetwork.NODE, node, "setUpgradeItem", 0,
                    new ItemStack(CompatTests.item("logisticsnetworks:gold_upgrade")));
            nodes.add(node);
            return node;
        }

        private static Object of(Entity node, int channel) {
            return CompatTests.call(PipeBenchmark.LogisticsNetwork.NODE, node, "getChannel", channel);
        }

        private static @Nullable Object call(Object channel, String name, Object... arguments) {
            return CompatTests.call(PipeBenchmark.LogisticsNetwork.CHANNEL, channel, name, arguments);
        }

        /** The mod's window calls EXPORT the sender and IMPORT the receiver. */
        private static Object channel(Entity node, int number, boolean gives, Direction side) {
            Object channel = of(node, number);
            call(channel, "setType", PipeBenchmark.LogisticsNetwork.constant("data.ChannelType", "ITEM"));
            call(channel, "setMode", PipeBenchmark.LogisticsNetwork.constant("data.ChannelMode", gives ? "EXPORT" : "IMPORT"));
            call(channel, "setIoDirection", side);
            call(channel, "setEnabled", true);
            return channel;
        }

        private static void shared(Object channel) {
            call(channel, "setDistributionMode", PipeBenchmark.LogisticsNetwork.constant("data.DistributionMode", "ROUND_ROBIN"));
        }

        private static void filter(ServerLevel level, Object channel, List<Item> items) {
            ItemStack filter = new ItemStack(CompatTests.item("logisticsnetworks:small_filter"));
            for (Item item : items) {
                if (!Boolean.TRUE.equals(CompatTests.call("me.almana.logisticsnetworks.filter.FilterItemData", null, "addItem", filter,
                        new ItemStack(item), level.registryAccess()))) {
                    throw new GameTestAssertException("the rig: a filter of Logistics Network does not take " + item);
                }
            }
            call(channel, "setFilterItem", 0, filter);
        }

        @Override
        public String rate() {
            Object fuel = of(sharing, FUEL_CHANNEL);
            return call(fuel, "getBatchSize") + " a send, a send every " + call(fuel, "getTickDelay")
                    + " ticks (as the upgrade leaves them), upgrade tier "
                    + CompatTests.call(PipeBenchmark.LogisticsNetwork.UPGRADES, null, "getUpgradeTier", sharing)
                    + " (gold) in every node, raw material and fuel " + word(call(fuel, "getDistributionMode")) + ", the rest "
                    + word(call(of(sorting, ARRIVALS_CHANNEL), "getDistributionMode")) + ", " + nodes.size() + " nodes, " + CHANNELS + " channels";
        }

        private static String word(@Nullable Object constant) {
            return String.valueOf(constant).toLowerCase(Locale.ROOT).replace('_', ' ');
        }

        @Override
        public void remove(Base base) {
            PipeBenchmark.LogisticsNetwork.takeDown(base.helper.getLevel(), network, nodes);
        }
    }
}
