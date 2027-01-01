package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.Corridors.Place;
import dev.symo.actualgenerators.gametest.FieldRigs.Conduits;
import dev.symo.actualgenerators.gametest.FieldRigs.Nodes;
import dev.symo.actualgenerators.gametest.FieldRigs.Pipes;
import dev.symo.actualgenerators.gametest.FieldRigs.Site;
import dev.symo.actualgenerators.gametest.FieldRun.Closed;
import dev.symo.actualgenerators.gametest.FieldRun.Step;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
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
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.function.ToLongFunction;

/**
 * A thousand chests that send into one ME Interface of Applied Energistics 2:
 * {@code ./gradlew runGameTestServer -Pbench=interface:<mover>}, or {@code interface} for all of them in turn. What a base does with its farms and machines: each has a
 * chest that fills, and all of it goes into the one system. The chests stand along ten corridors ({@link Corridors}), the
 * interface in the middle, and under the floor its system: a controller, two drives with twenty 256k cells between
 * them, five hundred kinds of things in those, and power.
 *
 * <p>Four movers can do that: our pads, Logistics Network, EnderIO's item conduits and Pipez. Translocators can not:
 * they go from one side of a block to another and have no network.
 *
 * <p>Nothing here asserts a time. A row that is no measurement fails: something lost or made between the chests and the
 * system, a chest that is not kept up with, a rate that is not the one the mover is set to, anything that moved where
 * nothing can. What {@link Mover#throughTheSlots} says is told in the row: such a mover puts into the interface's nine
 * slots, which its system empties in a tick of its own, and where they are the limit no setting of the mover's is.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class InterfaceBenchmark {
    /** The scenario's name, in {@code -Pbench=interface:<mover>} and in every row. */
    static final String SCENARIO = "interface";
    private static final String BACKWARDS = SCENARIO + ":backwards";
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final int STACK = 64;
    private static final int COUNT = Corridors.COUNT;
    /** Chests that are laid, set or filled in one tick, and the ticks that takes for all of them. */
    private static final int A_TICK = 10;
    private static final int CHANGE = COUNT / A_TICK;
    /** After the last chest was changed: the longest time between two deliveries, and five waits of a mover that found nothing. */
    private static final int SETTLE = 200;
    /** The slowest delivery once, so what arrives in them is one number. */
    private static final int DELIVERY_TICKS = 200;
    /** Three of the longest wait there is, which is forty ticks. */
    private static final int OTHER_TICKS = 120;
    /** So long is each row practised: twelve things a tick are few, and code is compiled for good only after thousands of them. */
    private static final int PRACTICE_ROUNDS = 2;
    private static final int PRACTICE = 2_000;
    /** How often a chest that flows is given all it can hold again. */
    private static final int REFILL = 10;
    private static final int TIMEOUT = 200_000;

    private InterfaceBenchmark() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        String wanted = PipeBenchmark.wanted();
        for (Method test : InterfaceBenchmark.class.getDeclaredMethods()) {
            if (test.isAnnotationPresent(GameTest.class) && (test.getName().equals("interfaceTogether") ? wanted.equals(SCENARIO) || wanted.equals(BACKWARDS)
                    : wanted.equalsIgnoreCase(SCENARIO + ":" + test.getName().substring(SCENARIO.length())))) {
                event.register(test);
            }
        }
    }

    // The name after the word is the one -Pbench=interface:<name> runs.

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, timeoutTicks = TIMEOUT)
    public static void interfacePads(GameTestHelper helper) {
        alone(helper, Pads::new);
    }

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, timeoutTicks = TIMEOUT)
    public static void interfaceLogisticsNetwork(GameTestHelper helper) {
        alone(helper, LogisticsNetwork::new);
    }

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, timeoutTicks = TIMEOUT)
    public static void interfaceEnderio(GameTestHelper helper) {
        alone(helper, EnderIO::new);
    }

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, timeoutTicks = TIMEOUT)
    public static void interfacePipez(GameTestHelper helper) {
        alone(helper, Pipez::new);
    }

    /** The same rounds with nothing between the chests and the interface: what these rows say is what the method makes up. */
    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, timeoutTicks = TIMEOUT)
    public static void interfaceNobody(GameTestHelper helper) {
        alone(helper, Nobody::new);
    }

    /** All four on one server, one after the other in every round, with the rows worth comparing: a server is fast or slow as a whole. */
    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, timeoutTicks = TIMEOUT)
    public static void interfaceTogether(GameTestHelper helper) {
        List<Supplier<Mover>> movers = new ArrayList<>(List.of(Pads::new, LogisticsNetwork::new, EnderIO::new, Pipez::new));
        if (PipeBenchmark.wanted().equals(BACKWARDS)) {
            Collections.reverse(movers);
        }
        PipeBenchmark.drive(helper, new Run(new Sources(helper), movers, program(Load.TRICKLE)));
    }

    private static void alone(GameTestHelper helper, Supplier<Mover> mover) {
        PipeBenchmark.drive(helper, new Run(new Sources(helper), List.of(mover), program(Load.values())));
    }

    // ------------------------------------------------------------------ what the chests do

    /** What all thousand do while a row is timed. */
    private enum Load {
        /** Nine hundred are given one thing every two hundred ticks, a hundred of them eight at once every hundred: twelve and a half a tick in all. */
        TRICKLE(DELIVERY_TICKS),
        /** All chests are empty. */
        IDLE(OTHER_TICKS),
        /** No chest ever runs dry, and the system has room. */
        FLOWING(OTHER_TICKS),
        /** All chests are full and the system takes nothing more. */
        FULL(OTHER_TICKS);

        private final int ticks;

        Load(int ticks) {
            this.ticks = ticks;
        }

        String word() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private enum Setting {
        /** Laid, and told what takes out and what puts in: no upgrade, no number touched. */
        PLACED,
        /** What somebody has after some hours: the middle upgrade everywhere. */
        MIDDLE
    }

    private record Row(Load does, Setting set) implements FieldRun.AnyRow {
        @Override
        public String load() {
            return does.word();
        }

        @Override
        public String setting() {
            return set.name().toLowerCase(Locale.ROOT);
        }
    }

    private static List<Row> program(Load... loads) {
        List<Row> rows = new ArrayList<>();
        for (Setting setting : Setting.values()) {
            for (Load load : loads) {
                rows.add(new Row(load, setting));
            }
        }
        return rows;
    }

    // ------------------------------------------------------------------ the field

    /** What there is in the chests, three kinds in each and nine in all. */
    private static final List<Item> KINDS = List.of(Items.COBBLESTONE, Items.RAW_IRON, Items.RAW_COPPER, Items.COAL, Items.REDSTONE,
            Items.WHEAT, Items.BONE, Items.STRING, Items.GUNPOWDER);
    private static final int OF_EACH = 3;

    /** One chest. What left it is what it held and was given less what it holds, so nobody looks into it while a row is timed. */
    private static final class Source {
        private final Place place;
        /** Whether a farm fills it and not a slow machine. */
        private final boolean farm;
        private final NonNullList<ItemStack> holds;
        private long before;
        private long drawn;
        private long delivered;

        Source(ServerLevel level, Place place, boolean farm, Field items) {
            this.place = place;
            this.farm = farm;
            holds = TypicalBaseBenchmark.Base.list(items, Corridors.chest(level, place.at(), place.back().getOpposite()));
        }

        private Item kind(long turn) {
            return KINDS.get((int) ((place.index() + turn % OF_EACH) % KINDS.size()));
        }

        /** It is empty, or full of its three kinds. Nobody is told. */
        private void fill(boolean full) {
            for (int slot = 0; slot < holds.size(); slot++) {
                holds.set(slot, full ? new ItemStack(kind(slot), STACK) : ItemStack.EMPTY);
            }
        }

        void open() {
            before = Corridors.held(holds);
            drawn = 0;
            delivered = 0;
        }

        void settle() {
            long held = Corridors.held(holds);
            drawn += before + delivered - held;
            delivered = 0;
            before = held;
        }

        void refill() {
            settle();
            fill(true);
            before = Corridors.held(holds);
        }

        int brings() {
            return farm ? 8 : 1;
        }

        int every() {
            return farm ? 100 : 200;
        }
    }

    /** The chests and the system. */
    private static final class Sources {
        private static final int FARMS = 100;
        /** From the middle to the first corridor: a row of chests and a block to walk in between it and the interface. */
        private static final int FIRST = 2;
        private static final int CELLS = 10;
        /** Kinds of things a base has in its system, and how many of each. */
        private static final int STOCKED = 500;
        private static final int OF_A_KIND = 1_000;
        private static final String INVENTORY = "appeng.api.inventories.InternalInventory";
        private static final String DRIVE = "appeng.blockentity.storage.DriveBlockEntity";
        private final Corridors plan;
        private final Site site;
        private final List<Source> all = new ArrayList<>();
        private @Nullable Object grid;

        Sources(GameTestHelper helper) {
            plan = new Corridors(helper, FIRST);
            site = plan.site;
            List<Boolean> farms = new ArrayList<>(Collections.nCopies(COUNT, false));
            Collections.fill(farms.subList(0, FARMS), true);
            Collections.shuffle(farms, new Random(COUNT));
            Field items = TypicalBaseBenchmark.Base.reach(ChestBlockEntity.class);
            for (Place place : plan.places) {
                all.add(new Source(plan.level, place, farms.get(place.index()), items));
            }
            machine(plan.middle.below(), "ae2:controller");
            machine(plan.middle.below(2), "ae2:creative_energy_cell");
            for (Direction side : List.of(Direction.EAST, Direction.WEST)) {
                BlockPos drive = plan.middle.below().relative(side);
                machine(drive, "ae2:drive");
                Object bays = CompatTests.call(DRIVE, plan.level.getBlockEntity(drive), "getInternalInventory");
                for (int cell = 0; cell < CELLS; cell++) {
                    ItemStack left = (ItemStack) CompatTests.call(INVENTORY, bays, "addItems", new ItemStack(CompatTests.item("ae2:item_storage_cell_256k")));
                    if (!left.isEmpty()) {
                        throw new GameTestAssertException("the rig: a drive does not take " + CELLS + " cells");
                    }
                }
            }
            machine(plan.middle, "ae2:interface");
            LOGGER.info("[bench] rig {}: {} chests in {} chunks round an ME Interface at {}, the farthest {} blocks off", SCENARIO, all.size(),
                    plan.chunks.size(), plan.middle, String.format(Locale.ROOT, "%.1f", Math.sqrt(all.stream()
                            .mapToDouble(source -> source.place.at().distSqr(plan.middle)).max().orElse(0))));
        }

        private void machine(BlockPos at, String id) {
            CompatTests.place(site.helper(), site.player(), site.of(at), id, Direction.SOUTH);
        }

        List<Source> part(int call) {
            return all.subList(call * A_TICK, (call + 1) * A_TICK);
        }

        /** The system the interface is on, once it has power and a channel. */
        private Object grid() {
            if (grid == null) {
                BlockEntity at = plan.level.getBlockEntity(plan.middle);
                Object logic = CompatTests.call("appeng.helpers.InterfaceLogicHost", at, "getInterfaceLogic");
                Object node = CompatTests.call("appeng.helpers.InterfaceLogic", logic, "getActionableNode");
                if (node == null || !Boolean.TRUE.equals(CompatTests.call("appeng.api.networking.IGridNode", node, "isActive"))) {
                    throw new GameTestAssertException("the rig: the interface is not on a system that runs");
                }
                grid = CompatTests.call("appeng.api.networking.IGridNode", node, "getGrid");
                List<Item> stock = BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR && !KINDS.contains(item))
                        .filter(item -> BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("minecraft")).limit(STOCKED).toList();
                for (Item item : stock) {
                    if (CompatTests.intoTheNetwork(grid, item, OF_A_KIND) != OF_A_KIND) {
                        throw new GameTestAssertException("the rig: the system has no room for " + item);
                    }
                }
            }
            return grid;
        }

        /** The system as a base has it, or with no room for one thing more. */
        void stock(boolean full) {
            Object grid = grid();
            for (Item kind : KINDS) {
                CompatTests.outOfTheNetwork(grid, kind, Long.MAX_VALUE);
                CompatTests.intoTheNetwork(grid, kind, OF_A_KIND);
            }
            for (Item kind : full ? KINDS : List.<Item>of()) {
                CompatTests.intoTheNetwork(grid, kind, Long.MAX_VALUE / 2);
            }
            for (Item kind : KINDS) {
                if (full == CompatTests.fitsIntoTheNetwork(grid, kind, 1) > 0) {
                    throw new GameTestAssertException("the rig: the system " + (full ? "still takes " : "takes no ") + kind);
                }
            }
        }

        /** What of the nine kinds is in the system and in the nine slots of the interface. */
        long held() {
            long held = inSlots();
            for (Item kind : KINDS) {
                held += CompatTests.inTheNetwork(grid(), kind);
            }
            return held;
        }

        private long inSlots() {
            IItemHandler slots = CompatTests.itemsOf(site.helper(), site.of(plan.middle));
            long held = 0;
            for (int slot = 0; slot < slots.getSlots(); slot++) {
                held += slots.getStackInSlot(slot).getCount();
            }
            return held;
        }

        void clear() {
            for (Source source : all) {
                source.fill(false);
                plan.level.removeBlock(source.place.at(), false);
            }
            stock(false);
            for (BlockPos at : List.of(plan.middle, plan.middle.below().east(), plan.middle.below().west(), plan.middle.below(), plan.middle.below(2))) {
                plan.level.removeBlock(at, false);
            }
            plan.letGo();
        }
    }

    // ------------------------------------------------------------------ the run

    /** What a step moved, all chests together. {@code waiting}: chests with more than one delivery in them at its end. */
    private record Moved(long drawn, long arrived, long delivered, long waiting) {
    }

    private static final class Run extends FieldRun<Mover, Row, Moved> {
        /** Four of five things that a full set of slots would be each time the mover comes. */
        private static final double OF_THE_SLOTS = 0.8;
        private static final int SLOTS_HOLD = 9 * STACK;
        private final Sources sources;
        private List<Source> due = List.of();
        private long heldBefore;

        Run(Sources sources, List<Supplier<Mover>> movers, List<Row> program) {
            super(sources.plan.level, SCENARIO, PipeBenchmark.wanted(), movers, program,
                    program.stream().map(row -> alone(row.does())).distinct().toList(), CHANGE, SETTLE);
            this.sources = sources;
        }

        @Override
        public String mover() {
            return String.join(", ", names()) + " from a thousand chests into one ME Interface";
        }

        @Override
        int ticks(Row row) {
            return row.does().ticks;
        }

        @Override
        int practiceRounds() {
            return PRACTICE_ROUNDS;
        }

        @Override
        int practice() {
            return PRACTICE;
        }

        @Override
        boolean tidied() {
            return true;
        }

        /** Only a delivery makes the chests alone do anything. */
        private static Row alone(Load load) {
            return new Row(load == Load.TRICKLE ? Load.TRICKLE : Load.IDLE, Setting.PLACED);
        }

        @Override
        Row bare(Row row) {
            return alone(row.does());
        }

        @Override
        List<ChunkPos> chunks() {
            return sources.plan.chunks;
        }

        @Override
        void change(Step<Row> step, int call) {
            Row row = step.row();
            // The system needs some ticks after it is laid before it runs, and the first step gives it those.
            if (call == (sources.grid == null ? CHANGE - 1 : 0)) {
                sources.stock(row.does() == Load.FULL);
            }
            if (step.build()) {
                mover.build(sources, call);
            }
            if (step.refit() && row.set() != Setting.PLACED) {
                mover.set(sources, call);
            }
            for (Source source : sources.part(call)) {
                source.fill(row.does() == Load.FLOWING || row.does() == Load.FULL);
                // Somebody has filled it, or carried off what was in it, and it says so.
                level.getBlockEntity(source.place.at()).setChanged();
            }
        }

        @Override
        void open(Step<Row> step) {
            sources.all.forEach(Source::open);
            heldBefore = sources.held();
        }

        @Override
        void between(Step<Row> step, boolean changed) {
            due = List.of();
            if (!changed) {
                return;
            }
            if (step.row().does() == Load.FLOWING && mover != null && mover.works()) {
                for (int source = (int) (turn % REFILL); source < COUNT; source += REFILL) {
                    sources.all.get(source).refill();
                }
                mover.feed();
            }
            if (step.row().does() == Load.TRICKLE) {
                due = sources.all.stream().filter(source -> (turn + source.place.index() * 37L) % source.every() == 0).toList();
            }
        }

        /** As a hopper or a machine puts it in, the chest telling whoever listens. Inside the window, for the chests alone as well. */
        @Override
        void within(Step<Row> step) {
            for (Source source : due) {
                IItemHandler chest = level.getCapability(Capabilities.ItemHandler.BLOCK, source.place.at(), Direction.UP);
                ItemStack brought = new ItemStack(source.kind(turn / source.every()), source.brings());
                if (chest == null || !ItemHandlerHelper.insertItem(chest, brought, false).isEmpty()) {
                    throw new GameTestAssertException("the rig: chest " + source.place.index() + " does not take what is brought");
                }
                source.delivered += source.brings();
            }
        }

        @Override
        Moved close(Step<Row> step, String named) {
            long delivered = sources.all.stream().mapToLong(source -> source.delivered).sum();
            sources.all.forEach(Source::settle);
            Moved moved = new Moved(sources.all.stream().mapToLong(source -> source.drawn).sum(), sources.held() - heldBefore, delivered,
                    sources.all.stream().filter(source -> step.row().does() == Load.TRICKLE && source.before > source.brings()).count());
            if (mover != null && mover.works()) {
                judge(step, named, moved);
            } else if (moved.drawn() != 0 || moved.arrived() != 0) {
                wrong.add(named + ": " + moved.drawn() + " items left a chest and " + moved.arrived() + " arrived with nobody there");
            }
            return moved;
        }

        /** Whether the step just closed is a measurement of what its row is named for. */
        private void judge(Step<Row> step, String named, Moved moved) {
            if (moved.drawn() != moved.arrived()) {
                wrong.add(named + ": " + moved.drawn() + " items left the chests and " + moved.arrived() + " arrived in the system");
            }
            switch (step.row().does()) {
                case IDLE, FULL -> {
                    if (moved.drawn() != 0 || moved.arrived() != 0) {
                        wrong.add(named + ": " + moved.drawn() + " items moved where nothing can");
                    }
                }
                case TRICKLE -> {
                    if (moved.waiting() > 0) {
                        wrong.add(named + ": " + moved.waiting() + " chests have more than one delivery waiting: the mover does not keep up");
                    }
                }
                case FLOWING -> {
                    double asked = mover.perTick(sources) * COUNT * step.ticks();
                    double least = !mover.throughTheSlots() ? asked * PipeBenchmark.HELD
                            : Math.min(asked * PipeBenchmark.HELD, OF_THE_SLOTS * SLOTS_HOLD * step.ticks() / mover.wait(sources));
                    if (moved.arrived() < least || moved.arrived() > asked * (2 - PipeBenchmark.HELD)) {
                        wrong.add(String.format(Locale.ROOT, "%s: %.1f items a tick arrived where the mover is set to %.1f and at the least %.1f would",
                                named, moved.arrived() / (double) step.ticks(), asked / step.ticks(), least / step.ticks()));
                    }
                }
            }
        }

        // -------------------------------------------------------------- the rows

        @Override
        String rate() {
            return mover.rate(sources);
        }

        @Override
        boolean saved(Row row) {
            return row.does() == Load.TRICKLE;
        }

        @Override
        int count() {
            return COUNT;
        }

        private static long sum(List<Closed<Row, Moved>> with, ToLongFunction<Moved> of) {
            return with.stream().mapToLong(step -> of.applyAsLong(step.counted())).sum();
        }

        @Override
        long arrived(List<Closed<Row, Moved>> with) {
            return sum(with, Moved::arrived);
        }

        @Override
        String columns(Row row, List<Closed<Row, Moved>> with, long ticks) {
            return String.format(Locale.ROOT, " drawn=%d arrived=%d delivered=%d items_a_tick=%.2f", sum(with, Moved::drawn), arrived(with),
                    sum(with, Moved::delivered), arrived(with) / (double) ticks);
        }

        @Override
        void remove(Mover mover) {
            mover.remove(sources);
        }

        @Override
        void clear() {
            sources.clear();
        }
    }

    // ------------------------------------------------------------------ the movers

    private interface Mover extends FieldRun.AnyMover {
        /** What a player lays in one of the {@link #CHANGE} ticks, and what they have to say for things to go from the chests into the interface. */
        void build(Sources sources, int call);

        /** The same with the middle upgrade. */
        void set(Sources sources, int call);

        /** What a chest is set to, read back from what stands there. */
        String rate(Sources sources);

        /** Ticks between two sends of one chest. */
        int wait(Sources sources);

        /** Items a tick that one chest is set to. */
        double perTick(Sources sources);

        /** Whether it puts into the nine slots of the interface and not straight into its system. */
        default boolean throughTheSlots() {
            return false;
        }

        /** Between two ticks: what it runs on is there. */
        default void feed() {
        }

        void remove(Sources sources);
    }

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
        public void build(Sources sources, int call) {
        }

        @Override
        public void set(Sources sources, int call) {
        }

        @Override
        public String rate(Sources sources) {
            return "nothing";
        }

        @Override
        public int wait(Sources sources) {
            return 1;
        }

        @Override
        public double perTick(Sources sources) {
            return 0;
        }

        @Override
        public void remove(Sources sources) {
        }
    }

    /** Ours: a pad on the back of every chest with Out on, one on the interface with In on, all on one network, and an Energy Injector with a Link Range Upgrade. */
    private static final class Pads implements Mover {
        private static final int RANGE_UPGRADES = 1;
        private @Nullable UUID network;
        private @Nullable EnergyInjectorBlockEntity injector;
        /** FE put into the injector since it was laid, past what it was full of. */
        private long fed;

        @Override
        public String name() {
            return "pads";
        }

        @Override
        public void build(Sources sources, int call) {
            Site site = sources.site;
            LinkNetworkManager manager = LogicPadTests.manager(site.helper());
            if (call == 0) {
                PadFace into = FieldRigs.Pads.lay(site, sources.plan.middle, Direction.UP);
                network = manager.join(into, null, site.player());
                into.link(0, TransferKind.ITEM).setRole(true, false);
                injector = FieldRigs.Pads.injector(site, sources.plan.middle.east(2), network, RANGE_UPGRADES);
            }
            for (Source source : sources.part(call)) {
                PadFace pad = FieldRigs.Pads.lay(site, source.place.at(), source.place.back());
                if (network == null || !network.equals(manager.join(pad, network, site.player()))) {
                    throw new GameTestAssertException("the rig: the pad of chest " + source.place.index() + " is on another network");
                }
                PadChannel giving = pad.link(0, TransferKind.ITEM);
                giving.setRole(false, true);
                giving.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
            }
            if (call == CHANGE - 1) {
                long far = sources.all.stream().filter(source -> !pad(sources, source).inReach()).count();
                if (far > 0 || !into(sources).inReach()) {
                    throw new GameTestAssertException("the rig: " + far + " pads on chests are out of the network's reach");
                }
            }
        }

        private static PadFace pad(Sources sources, Source source) {
            return FieldRigs.Pads.at(sources.site, source.place.mover(), source.place.back().getOpposite());
        }

        private static PadFace into(Sources sources) {
            return FieldRigs.Pads.at(sources.site, sources.plan.middle.above(), Direction.DOWN);
        }

        @Override
        public void set(Sources sources, int call) {
            if (call == 0) {
                FieldRigs.Pads.fit(into(sources), MachineTier.GOLD);
            }
            for (Source source : sources.part(call)) {
                FieldRigs.Pads.fit(pad(sources, source), MachineTier.GOLD);
            }
        }

        private static PadChannel giving(Sources sources) {
            return pad(sources, sources.all.getFirst()).link(0, TransferKind.ITEM);
        }

        @Override
        public String rate(Sources sources) {
            ItemStack tier = pad(sources, sources.all.getFirst()).upgradeHandler().getStackInSlot(PadFace.SLOT_TIER);
            return giving(sources).amount() + " a send, a send every " + giving(sources).delayTicks() + " ticks, "
                    + (tier.isEmpty() ? "no upgrade" : tier.getItem() + " in every pad") + ", one network";
        }

        @Override
        public int wait(Sources sources) {
            return giving(sources).delayTicks();
        }

        @Override
        public double perTick(Sources sources) {
            return giving(sources).amount() / (double) giving(sources).delayTicks();
        }

        @Override
        public long paid() {
            return injector == null ? 0 : fed + injector.energyStorage().capacity() - injector.energyStorage().stored();
        }

        /** Full once more before it runs dry: a cable from the base's power does that. */
        @Override
        public void feed() {
            if (injector != null && injector.energyStorage().stored() < injector.energyStorage().capacity() / 2) {
                fed += injector.energyStorage().capacity() - injector.energyStorage().stored();
                injector.energyStorage().setEnergy(injector.energyStorage().capacity());
            }
        }

        @Override
        public void remove(Sources sources) {
            sources.all.forEach(source -> sources.plan.level.removeBlock(source.place.mover(), false));
            sources.plan.level.removeBlock(sources.plan.middle.above(), false);
            if (injector != null) {
                sources.plan.level.removeBlock(injector.getBlockPos(), false);
            }
            if (network != null && !LogicPadTests.manager(sources.site.helper()).delete(network, sources.site.player())) {
                throw new GameTestAssertException("the rig: the network of the pads is still there");
            }
        }
    }

    /**
     * Logistics Network: a node on the back of every chest and one on the interface, all on one network. A node says nothing
     * as it is placed, so a player opens the window of each: a channel that exports, and one that imports on the interface.
     */
    private static final class LogisticsNetwork implements Mover {
        private final List<Entity> nodes = new ArrayList<>();
        private @Nullable UUID network;

        @Override
        public String name() {
            return "logisticsnetworks";
        }

        @Override
        public void build(Sources sources, int call) {
            for (Source source : sources.part(call)) {
                Entity node = Nodes.lay(sources.site, source.place.at(), source.place.back());
                Nodes.open(node, 0, "ITEM", true);
                nodes.add(node);
            }
            if (call == CHANGE - 1) {
                Entity into = Nodes.lay(sources.site, sources.plan.middle, Direction.UP);
                Nodes.open(into, 0, "ITEM", false);
                nodes.add(into);
                network = PipeBenchmark.LogisticsNetwork.join(sources.plan.level, sources.site.player().getUUID(), nodes);
                PipeBenchmark.LogisticsNetwork.changed(sources.plan.level, network);
            }
        }

        @Override
        public void set(Sources sources, int call) {
            for (Entity node : nodes.subList(call * A_TICK, call == CHANGE - 1 ? nodes.size() : (call + 1) * A_TICK)) {
                Nodes.fit(node, "logisticsnetworks:gold_upgrade");
                Nodes.call(Nodes.channel(node, 0), "setBatchSize", Nodes.most(node, "getItemOperationCap"));
            }
            if (call == CHANGE - 1) {
                PipeBenchmark.LogisticsNetwork.changed(sources.plan.level, network);
            }
        }

        @Override
        public String rate(Sources sources) {
            return Nodes.rate(Nodes.channel(nodes.getFirst(), 0)) + ", upgrade tier "
                    + CompatTests.call(PipeBenchmark.LogisticsNetwork.UPGRADES, null, "getUpgradeTier", nodes.getFirst()) + " in every node, one network";
        }

        @Override
        public int wait(Sources sources) {
            return (Integer) Nodes.call(Nodes.channel(nodes.getFirst(), 0), "getTickDelay");
        }

        @Override
        public double perTick(Sources sources) {
            return Nodes.perTick(Nodes.channel(nodes.getFirst(), 0));
        }

        @Override
        public void remove(Sources sources) {
            PipeBenchmark.LogisticsNetwork.takeDown(sources.plan.level, network, nodes);
        }
    }

    /**
     * What lies in the corridors and the trunk, one block for two chests. The interface stands between the two ends of the
     * trunk, so these are two nets of five hundred chests each and both end in it.
     */
    private abstract static class Laid implements Mover {
        final List<BlockPos> blocks = new ArrayList<>();

        static final List<Direction> HALVES = List.of(Direction.NORTH, Direction.SOUTH);

        /** All of it in one tick: a net that is worked out anew with every block would keep the server for that long a thousand times. */
        @Override
        public void build(Sources sources, int call) {
            if (call == CHANGE - 1) {
                HALVES.forEach(half -> blocks.addAll(sources.plan.tree(half, 1)));
                lay(sources);
            }
        }

        abstract void lay(Sources sources);

        @Override
        public void set(Sources sources, int call) {
            if (call == CHANGE - 1) {
                better(sources);
            }
        }

        abstract void better(Sources sources);

        @Override
        public boolean throughTheSlots() {
            return true;
        }

        @Override
        public void remove(Sources sources) {
            blocks.forEach(block -> sources.plan.level.removeBlock(block, false));
        }
    }

    /** Pipez: item pipes, every side on a chest set to pull as the mod's wrench sets it, and an upgrade in each such side. */
    private static final class Pipez extends Laid {
        private final Block pipe = CompatTests.block("pipez:item_pipe");
        private String upgrade = "no upgrade";

        @Override
        public String name() {
            return "pipez";
        }

        @Override
        void lay(Sources sources) {
            blocks.forEach(block -> Pipes.lay(sources.site, pipe, block.below(), Direction.UP));
            for (Source source : sources.all) {
                Pipes.pull(sources.plan.level, pipe, source.place.mover(), source.place.back().getOpposite());
            }
            for (Direction half : HALVES) {
                if (!Pipes.joins(sources.plan.level, pipe, sources.plan.middle.relative(half), half.getOpposite())) {
                    throw new GameTestAssertException("the rig: the pipe in the " + half + " does not go into the interface");
                }
            }
        }

        @Override
        void better(Sources sources) {
            upgrade = "pipez:advanced_upgrade";
            for (Source source : sources.all) {
                Pipes.fit(sources.plan.level, source.place.mover(), source.place.back().getOpposite(), upgrade);
            }
        }

        private static int read(Sources sources, String what) {
            Place first = sources.all.getFirst().place;
            return Pipes.read(sources.plan.level, first.mover(), first.back().getOpposite(), what);
        }

        @Override
        public String rate(Sources sources) {
            return read(sources, "getRate") + " a pull, a pull every " + read(sources, "getSpeed") + " ticks, " + upgrade + " in every side that pulls";
        }

        @Override
        public int wait(Sources sources) {
            return read(sources, "getSpeed");
        }

        @Override
        public double perTick(Sources sources) {
            return read(sources, "getRate") / (double) read(sources, "getSpeed");
        }
    }

    /** EnderIO: item conduits. In the window of every side: a chest's is always active, and the interface's inserts. */
    private static final class EnderIO extends Laid {
        private @Nullable Holder<?> conduit;

        @Override
        public String name() {
            return "enderio";
        }

        @Override
        void lay(Sources sources) {
            conduit = Conduits.of(sources.plan.level, "item");
            blocks.forEach(block -> Conduits.lay(sources.site, conduit, block.below(), Direction.UP));
            for (Source source : sources.all) {
                Conduits.set(sources.plan.level.getBlockEntity(source.place.mover()), conduit, source.place.back().getOpposite(),
                        "withExtractRedstoneControl", Conduits.always());
            }
            for (Direction half : HALVES) {
                Conduits.set(sources.plan.level.getBlockEntity(sources.plan.middle.relative(half)), conduit, half.getOpposite(),
                        "withIsInsert", true, "withIsExtract", false);
            }
        }

        @Override
        void better(Sources sources) {
            conduit = Conduits.of(sources.plan.level, "enhanced_item");
            blocks.forEach(block -> Conduits.add(sources.site, conduit, block));
        }

        @Override
        public String rate(Sources sources) {
            return Conduits.rate(conduit) + ", " + blocks.size() + " blocks";
        }

        @Override
        public int wait(Sources sources) {
            return Conduits.read(conduit, "networkTickRate");
        }

        @Override
        public double perTick(Sources sources) {
            return Conduits.read(conduit, "transferRatePerCycle") / (double) wait(sources);
        }
    }
}
