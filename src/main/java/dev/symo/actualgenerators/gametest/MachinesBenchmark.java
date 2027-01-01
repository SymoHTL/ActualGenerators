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
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.DyeColor;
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
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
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
import java.util.function.ToDoubleFunction;
import java.util.function.ToLongFunction;

/**
 * A thousand Enrichment Chambers of Mekanism at work, and everything they need and make goes by one mover:
 * {@code ./gradlew runGameTestServer -Pbench=machines:<mover>}, or {@code machines} for all of them in turn. Raw ore out of a chest, FE out of an energy cube, dust into
 * another chest. The machines stand along ten corridors ({@link Corridors}) with their backs to them, and what serves
 * them is in the corridor. The field alone is the same thousand machines working on what the rig gives them between two
 * ticks: what a machine costs is Mekanism's and not the mover's.
 *
 * <p>Two ways to build it ({@link Layout}): all of them on two raw chests, two for the dust and two cubes in the middle,
 * and ten lines of a hundred machines each with a chest, a chest and a cube of its own.
 *
 * <p>Nothing here asserts a time. A row that is no measurement fails: a machine that stood still, ore or dust lost, machines that
 * live on what they had in them and not on what the mover brings, anything that moved where nothing can.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class MachinesBenchmark {
    /** The scenario's name, in {@code -Pbench=machines:<mover>} and in every row. */
    static final String SCENARIO = "machines";
    private static final String BACKWARDS = SCENARIO + ":backwards";
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final int STACK = 64;
    private static final int COUNT = Corridors.COUNT;
    /** Ticks one operation of an Enrichment Chamber without upgrades takes, the FE it uses in each, and the dust one ore gives. */
    private static final int OPERATION = 200;
    private static final int FE_A_TICK = 20;
    private static final int DUST = 2;
    /**
     * Machines that are filled in one tick, and the ticks that takes for all of them: one operation, so that in every tick
     * after it as many begin and end one as in any other.
     */
    private static final int A_TICK = COUNT / OPERATION;
    private static final int CHANGE = OPERATION;
    /**
     * After that, with machines at work: five times as long as the FE in one lasts, and some rounds of a mover that brings the ore
     * round them. They begin full, so how much of it goes in one send settles only after those.
     */
    private static final int SETTLE_WORKING = 2_000;
    /** The same with nothing to do: five waits of a mover that found nothing. */
    private static final int SETTLE = 200;
    private static final int OTHER_TICKS = 100;
    /** So long is each row practised. */
    private static final int PRACTICE_ROUNDS = 2;
    private static final int PRACTICE = 2_000;
    /** How often the rig feeds the machines while no mover is there, and how often somebody looks whether they work. */
    private static final int FEED = 100;
    private static final int LOOK = 10;
    private static final int TIMEOUT = 200_000;

    private MachinesBenchmark() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        String wanted = PipeBenchmark.wanted();
        for (Method test : MachinesBenchmark.class.getDeclaredMethods()) {
            if (test.isAnnotationPresent(GameTest.class) && (test.getName().equals("machinesTogether") ? wanted.equals(SCENARIO) || wanted.equals(BACKWARDS)
                    : wanted.equalsIgnoreCase(SCENARIO + ":" + test.getName().substring(SCENARIO.length())))) {
                event.register(test);
            }
        }
    }

    // The name after the word is the one -Pbench=machines:<name> runs.

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, timeoutTicks = TIMEOUT)
    public static void machinesPads(GameTestHelper helper) {
        alone(helper, Pads::new);
    }

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, timeoutTicks = TIMEOUT)
    public static void machinesLogisticsNetwork(GameTestHelper helper) {
        alone(helper, LogisticsNetwork::new);
    }

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, timeoutTicks = TIMEOUT)
    public static void machinesEnderio(GameTestHelper helper) {
        alone(helper, EnderIO::new);
    }

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, timeoutTicks = TIMEOUT)
    public static void machinesPipez(GameTestHelper helper) {
        alone(helper, Pipez::new);
    }

    /** The same rounds with nobody but the rig: what these rows say is what the method makes up. */
    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, timeoutTicks = TIMEOUT)
    public static void machinesNobody(GameTestHelper helper) {
        alone(helper, Nobody::new);
    }

    /** All four on one server, one after the other in every round, with the rows worth comparing: a server is fast or slow as a whole. */
    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, timeoutTicks = TIMEOUT)
    public static void machinesTogether(GameTestHelper helper) {
        List<Supplier<Mover>> movers = new ArrayList<>(List.of(Pads::new, LogisticsNetwork::new, EnderIO::new, Pipez::new));
        if (PipeBenchmark.wanted().equals(BACKWARDS)) {
            Collections.reverse(movers);
        }
        PipeBenchmark.drive(helper, new Run(new Works(helper), movers, program(Load.WORKING)));
    }

    private static void alone(GameTestHelper helper, Supplier<Mover> mover) {
        PipeBenchmark.drive(helper, new Run(new Works(helper), List.of(mover), program(Load.values())));
    }

    // ------------------------------------------------------------------ what the machines do

    private enum Load {
        /** Every machine works all the time and none has begun with the others: five ores and twenty thousand FE a tick in, ten dusts out. */
        WORKING(OPERATION, SETTLE_WORKING),
        /** Machines, raw chests and dust chests are full. */
        BACKED_UP(OTHER_TICKS, SETTLE),
        /** There is no ore, and the machines are full of FE. */
        IDLE(OTHER_TICKS, SETTLE);

        private final int ticks;
        private final int settle;

        Load(int ticks, int settle) {
            this.ticks = ticks;
            this.settle = settle;
        }

        String word() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private enum Layout {
        /** All thousand on what stands in the middle: one network where a mover has any. */
        TOGETHER,
        /** Ten lines of a hundred, each with chests, a cube and a network of its own. */
        SPLIT
    }

    private record Row(Load does, Layout laid) implements FieldRun.AnyRow {
        @Override
        public String load() {
            return does.word();
        }

        @Override
        public String setting() {
            return laid.name().toLowerCase(Locale.ROOT);
        }
    }

    private static List<Row> program(Load... loads) {
        List<Row> rows = new ArrayList<>();
        for (Layout layout : Layout.values()) {
            for (Load load : loads) {
                rows.add(new Row(load, layout));
            }
        }
        return rows;
    }

    // ------------------------------------------------------------------ the field

    private static final List<Item> ORES = List.of(Items.IRON_ORE, Items.GOLD_ORE, Items.COPPER_ORE);
    private static final List<String> DUSTS = List.of("mekanism:dust_iron", "mekanism:dust_gold", "mekanism:dust_copper");

    /** What the rig reads and sets in a block of Mekanism between two ticks, a few thousand times a row: looked up once. */
    private static final class Mekanism {
        private static final String TILE = "mekanism.common.tile.base.TileEntityMekanism";
        private static final String CONFIGURABLE = "mekanism.common.tile.prefab.TileEntityConfigurableMachine";
        private static final String CONFIG = "mekanism.common.tile.component.TileComponentConfig";
        private static final String INFO = "mekanism.common.tile.component.config.ConfigInfo";
        private static final String DATA = "mekanism.common.tile.component.config.DataType";
        private static final String SIDE = "mekanism.api.RelativeSide";
        private static final String KIND = "mekanism.common.lib.transmitter.TransmissionType";
        private static final String CONTAINER = "mekanism.api.energy.IEnergyContainer";
        private final Method slots = method(TILE, "getInventorySlots", Direction.class);
        private final Method active = method(TILE, "getActive");
        private final Method get = method("mekanism.api.inventory.IInventorySlot", "getStack");
        private final Method set = method("mekanism.api.inventory.IInventorySlot", "setStack", ItemStack.class);

        private static Method method(String type, String name, Class<?>... arguments) {
            try {
                return CompatTests.foreign(type).getMethod(name, arguments);
            } catch (NoSuchMethodException thrown) {
                throw new GameTestAssertException("no " + type + "." + name + ": another version of the mod?");
            }
        }

        private static Object call(Method method, Object on, Object... arguments) {
            try {
                return method.invoke(on, arguments);
            } catch (ReflectiveOperationException thrown) {
                throw new GameTestAssertException("the rig: " + method + " threw " + thrown);
            }
        }

        List<?> slots(BlockEntity machine) {
            return (List<?>) call(slots, machine, (Object) null);
        }

        boolean works(BlockEntity machine) {
            return (Boolean) call(active, machine);
        }

        ItemStack in(Object slot) {
            return (ItemStack) call(get, slot);
        }

        void put(Object slot, ItemStack stack) {
            call(set, slot, stack);
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        private static Object word(String type, String name) {
            return Enum.valueOf((Class) CompatTests.foreign(type), name);
        }

        private static Object sides(BlockEntity block) {
            try {
                return CompatTests.foreign(CONFIGURABLE).getField("configComponent").get(block);
            } catch (ReflectiveOperationException thrown) {
                throw new GameTestAssertException("no side configuration in " + block + ": another version of the mod?");
            }
        }

        /** The Auto-Eject button of the energy tab of a cube's side configuration, left alone if it is on: whether it was. */
        static boolean ejects(BlockEntity cube) {
            Object energy = CompatTests.call(CONFIG, sides(cube), "getConfig", word(KIND, "ENERGY"));
            boolean before = Boolean.TRUE.equals(CompatTests.call(INFO, energy, "isEjecting"));
            CompatTests.call(INFO, energy, "setEjecting", true);
            return before;
        }

        /** One side of a machine in the items tab of its side configuration: what it was set to. */
        static String side(BlockEntity machine, String side, String to) {
            Object component = sides(machine);
            Object items = CompatTests.call(CONFIG, component, "getConfig", word(KIND, "ITEM"));
            String before = String.valueOf(((Enum<?>) CompatTests.call(INFO, items, "getDataType", word(SIDE, side))).name());
            CompatTests.call(INFO, items, "setDataType", word(DATA, to), word(SIDE, side));
            CompatTests.call(CONFIG, component, "sideChanged", word(KIND, "ITEM"), word(SIDE, side));
            return before;
        }

        /** As it comes out of the creative menu, which has the full one. */
        static void fill(BlockEntity cube) {
            Object holds = ((List<?>) CompatTests.call(TILE, cube, "getEnergyContainers", (Object) null)).getFirst();
            CompatTests.call(CONTAINER, holds, "setEnergy", CompatTests.call(CONTAINER, holds, "getMaxEnergy"));
        }
    }

    /** One machine. */
    private static final class Machine {
        private final Place place;
        private final BlockEntity block;
        private final ItemStack ore;
        private final ItemStack dust;
        private final Object input;
        private final Object output;

        Machine(Site site, Place place, Mekanism mekanism) {
            this.place = place;
            CompatTests.place(site.helper(), site.player(), site.of(place.at()), "mekanism:enrichment_chamber", place.back().getOpposite());
            block = site.level().getBlockEntity(place.at());
            ore = new ItemStack(ORES.get(place.index() % ORES.size()), STACK);
            dust = new ItemStack(CompatTests.item(DUSTS.get(place.index() % DUSTS.size())), STACK);
            input = mekanism.slots(block).get(0);
            output = mekanism.slots(block).get(1);
        }

        IEnergyStorage energy() {
            IEnergyStorage energy = block.getLevel() == null ? null
                    : block.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, place.at(), Direction.UP);
            if (energy == null) {
                throw new GameTestAssertException("the rig: the machine at " + place.at() + " takes no FE");
            }
            return energy;
        }

        /** The side its dust comes out of as it is placed: its right, seen from behind. */
        Direction right() {
            return place.back().getOpposite().getCounterClockWise();
        }
    }

    /** A chest that belongs to a line, with the way from it to what serves it. */
    private record Store(BlockPos at, Direction door, NonNullList<ItemStack> holds) {
        BlockPos mover() {
            return at.relative(door);
        }
    }

    /**
     * Machines on the same chests and cubes.
     *
     * @param end   the last block of the way to them, which touches the raw chest and the cube
     * @param half  the side of the middle it is on
     * @param first the first of its corridors, {@code count} how many it has
     */
    private record Line(Store raw, Store dust, BlockPos cube, Direction cubeDoor, BlockPos end, Direction half, int first, int count) {
        boolean has(Machine machine) {
            return machine.place.line() >= first && machine.place.line() < first + count;
        }

        BlockPos cubeMover() {
            return cube.relative(cubeDoor);
        }
    }

    /** The machines, and the chests and cubes of the layout that stands. */
    private static final class Works {
        /** From the middle to the first corridor: room for the chests and cubes that serve all of them. */
        private static final int FIRST = 6;
        /** From the middle to the end of the trunk on either side. */
        private static final int END = 3;
        private final Corridors plan;
        private final Site site;
        private final Mekanism mekanism = new Mekanism();
        private final List<Machine> machines = new ArrayList<>();
        /** The order in which they are given something to do. */
        private final List<Machine> shuffled;
        private final Field items = TypicalBaseBenchmark.Base.reach(ChestBlockEntity.class);
        private final List<Line> lines = new ArrayList<>();
        private @Nullable Layout stands;
        /** Ore out of the raw chests and dust into the others since the counting began. */
        private long drawn;
        private long arrived;

        Works(GameTestHelper helper) {
            plan = new Corridors(helper, FIRST);
            site = plan.site;
            for (Place place : plan.places) {
                machines.add(new Machine(site, place, mekanism));
            }
            shuffled = new ArrayList<>(machines);
            Collections.shuffle(shuffled, new Random(COUNT));
            raise(Layout.TOGETHER);
            LOGGER.info("[bench] rig {}: {} machines in {} chunks round {}", SCENARIO, machines.size(), plan.chunks.size(), plan.middle);
        }

        List<Machine> part(int call) {
            return machines.subList(call * A_TICK, (call + 1) * A_TICK);
        }

        List<Machine> of(Line line) {
            return machines.stream().filter(line::has).toList();
        }

        /** The chests and cubes of that layout in the place of the other's. */
        void raise(Layout layout) {
            if (layout == stands) {
                return;
            }
            lower();
            stands = layout;
            if (layout == Layout.TOGETHER) {
                for (Direction half : List.of(Direction.NORTH, Direction.SOUTH)) {
                    BlockPos end = plan.middle.relative(half, END);
                    lines.add(new Line(store(end.west(), Direction.EAST), store(plan.middle.relative(half), half), cube(end.east(), Direction.WEST),
                            Direction.WEST, end, half, Corridors.lines(half).getFirst(), Corridors.LINES / 2));
                }
            } else {
                for (int line = 0; line < Corridors.LINES; line++) {
                    BlockPos hub = plan.cross(line);
                    lines.add(new Line(store(hub.north(), Direction.SOUTH), store(hub.above(), Direction.DOWN), cube(hub.south(), Direction.NORTH),
                            Direction.NORTH, hub, line < Corridors.LINES / 2 ? Direction.NORTH : Direction.SOUTH, line, 1));
                }
            }
        }

        private Store store(BlockPos at, Direction door) {
            ChestBlockEntity chest = Corridors.chest(plan.level, at, door == Direction.DOWN ? Direction.SOUTH : door.getOpposite());
            return new Store(at, door, TypicalBaseBenchmark.Base.list(items, chest));
        }

        private BlockPos cube(BlockPos at, Direction front) {
            CompatTests.place(site.helper(), site.player(), site.of(at), "mekanism:creative_energy_cube", front);
            Mekanism.fill(plan.level.getBlockEntity(at));
            IEnergyStorage gives = plan.level.getCapability(Capabilities.EnergyStorage.BLOCK, at, front);
            if (gives == null || gives.extractEnergy(COUNT * FE_A_TICK, true) != COUNT * FE_A_TICK) {
                throw new GameTestAssertException("the rig: the cube at " + at + " gives no FE out of its " + front);
            }
            return at;
        }

        private void lower() {
            for (Line line : lines) {
                Collections.fill(line.raw().holds(), ItemStack.EMPTY);
                Collections.fill(line.dust().holds(), ItemStack.EMPTY);
                List.of(line.raw().at(), line.dust().at(), line.cube()).forEach(at -> plan.level.removeBlock(at, false));
            }
            lines.clear();
        }

        /** The chests of all lines as they are with that to do, telling nobody. */
        void stock(Load load) {
            for (Line line : lines) {
                NonNullList<ItemStack> raw = line.raw().holds();
                for (int slot = 0; slot < raw.size(); slot++) {
                    raw.set(slot, load == Load.IDLE ? ItemStack.EMPTY : new ItemStack(ORES.get(slot % ORES.size()), STACK));
                }
                NonNullList<ItemStack> dust = line.dust().holds();
                for (int slot = 0; slot < dust.size(); slot++) {
                    // Half full and every stack of it broken into: what arrives joins its kind, as in a chest in use.
                    dust.set(slot, load != Load.BACKED_UP && slot >= dust.size() / 2 ? ItemStack.EMPTY
                            : new ItemStack(CompatTests.item(DUSTS.get(slot % DUSTS.size())), load == Load.BACKED_UP ? STACK : STACK / 2));
                }
            }
        }

        private long inRaw() {
            return lines.stream().mapToLong(line -> Corridors.held(line.raw().holds())).sum();
        }

        private long inDust() {
            return lines.stream().mapToLong(line -> Corridors.held(line.dust().holds())).sum();
        }

        /** Counts what went since the chests were stocked last, and stocks them again. */
        void restock(Load load, long rawBefore, long dustBefore) {
            drawn += rawBefore - inRaw();
            arrived += inDust() - dustBefore;
            stock(load);
        }

        void fill(Machine machine, Load load) {
            mekanism.put(machine.input, load == Load.IDLE ? ItemStack.EMPTY : machine.ore.copy());
            mekanism.put(machine.output, load == Load.BACKED_UP ? machine.dust.copy() : ItemStack.EMPTY);
            machine.energy().receiveEnergy(Integer.MAX_VALUE, false);
        }

        long sum(ToLongFunction<Machine> of) {
            return machines.stream().mapToLong(of).sum();
        }

        void clear() {
            lower();
            for (Machine machine : machines) {
                mekanism.put(machine.input, ItemStack.EMPTY);
                mekanism.put(machine.output, ItemStack.EMPTY);
                plan.level.removeBlock(machine.place.at(), false);
            }
            plan.letGo();
        }
    }

    // ------------------------------------------------------------------ the run

    /**
     * What a step did.
     *
     * @param operations ores that became dust
     * @param drawn      ore out of the raw chests, {@code arrived} dust into the others
     * @param waiting    dust that lies in the machines at its end
     * @param at         the share of all looks at which a machine was at work
     * @param brought    FE that came into the machines
     * @param empty      of all looks at a machine, those at which it had no ore, {@code full} those at which it had no room for dust
     */
    private record Done(long operations, long drawn, long arrived, long waiting, double at, long brought, long empty, long full) {
    }

    /** What is in the machines. */
    private record Inside(long ore, long dust, long energy) {
    }

    private static final class Run extends FieldRun<Mover, Row, Done> {
        /** Of all looks at all machines, those at which one was at work. */
        private static final double AT_WORK = 0.98;
        /** Ticks something ready may lie in a machine before it is fetched: half as long again as the longest wait of any of the movers. */
        private static final int LONGEST_WAIT = 60;
        private final Works works;
        private Inside before = new Inside(0, 0, 0);
        private boolean counting;
        private long looks;
        private long atWork;
        private long empty;
        private long full;
        private long rawBefore;
        private long dustBefore;

        Run(Works works, List<Supplier<Mover>> movers, List<Row> program) {
            super(works.plan.level, SCENARIO, PipeBenchmark.wanted(), movers, program,
                    program.stream().map(row -> new Row(row.does(), Layout.TOGETHER)).distinct().toList(), CHANGE, SETTLE);
            this.works = works;
        }

        @Override
        public String mover() {
            return String.join(", ", names()) + " serving a thousand Enrichment Chambers";
        }

        @Override
        int ticks(Row row) {
            return row.does().ticks;
        }

        @Override
        int settle(Row row) {
            return row.does().settle;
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

        @Override
        Row bare(Row row) {
            return new Row(row.does(), Layout.TOGETHER);
        }

        @Override
        boolean laidAnew(Mover mover, Row standing, Row row) {
            return standing.laid() != row.laid() || mover.laidForEveryLoad(row.laid());
        }

        @Override
        List<ChunkPos> chunks() {
            return works.plan.chunks;
        }

        @Override
        void enter(Step<Row> step) {
            counting = false;
            if (step.build() || step.bare()) {
                works.raise(step.row().laid());
            }
        }

        @Override
        void change(Step<Row> step, int call) {
            if (call == 0) {
                stock(step.row().does());
            }
            if (step.build()) {
                mover.build(works, step.row().laid(), call);
            }
            for (Machine machine : works.shuffled.subList(call * A_TICK, (call + 1) * A_TICK)) {
                works.fill(machine, step.row().does());
            }
            if (call == CHANGE - 1) {
                // Whoever filled the chests has closed them.
                for (Line line : works.lines) {
                    level.getBlockEntity(line.raw().at()).setChanged();
                    level.getBlockEntity(line.dust().at()).setChanged();
                }
            }
        }

        private void stock(Load load) {
            works.stock(load);
            rawBefore = works.inRaw();
            dustBefore = works.inDust();
        }

        private boolean fedByTheRig(Step<Row> step) {
            return (step.bare() || !mover.works()) && step.row().does() == Load.WORKING;
        }

        private Inside inside() {
            return new Inside(works.sum(machine -> works.mekanism.in(machine.input).getCount()),
                    works.sum(machine -> works.mekanism.in(machine.output).getCount()), works.sum(machine -> machine.energy().getEnergyStored()));
        }

        @Override
        void open(Step<Row> step) {
            if (fedByTheRig(step)) {
                works.machines.forEach(machine -> works.fill(machine, Load.WORKING));
            }
            stock(step.row().does());
            before = inside();
            works.drawn = 0;
            works.arrived = 0;
            looks = 0;
            atWork = 0;
            empty = 0;
            full = 0;
            counting = true;
        }

        @Override
        void between(Step<Row> step, boolean changed) {
            if (!step.bare() && mover.works() && step.row().does() == Load.WORKING) {
                // The ore never runs out and the dust is carried off.
                works.restock(Load.WORKING, rawBefore, dustBefore);
                mover.feed();
            }
            if (changed && !counting && fedByTheRig(step) && turn % FEED == 0) {
                works.machines.forEach(machine -> works.fill(machine, Load.WORKING));
            }
            if (counting && turn % LOOK == 0) {
                looks += COUNT;
                atWork += works.machines.stream().filter(machine -> works.mekanism.works(machine.block)).count();
                empty += works.machines.stream().filter(machine -> works.mekanism.in(machine.input).isEmpty()).count();
                full += works.machines.stream().filter(machine -> works.mekanism.in(machine.output).getCount() > STACK - DUST).count();
            }
        }

        @Override
        Done close(Step<Row> step, String named) {
            counting = false;
            works.restock(step.row().does(), rawBefore, dustBefore);
            Inside after = inside();
            long operations = before.ore() + works.drawn - after.ore();
            long made = after.dust() - before.dust() + works.arrived;
            Done done = new Done(operations, works.drawn, works.arrived, after.dust(), atWork / (double) looks,
                    after.energy() - before.energy() + operations * OPERATION * FE_A_TICK, empty, full);
            if (made != DUST * operations) {
                wrong.add(named + ": " + operations + " ores were used and " + made + " dusts are there for them");
            }
            boolean served = !step.bare() && mover.works();
            if (step.row().does() == Load.WORKING) {
                judge(step, named, done, served);
            } else if (operations != 0 || done.drawn() != 0 || done.arrived() != 0 || atWork != 0) {
                wrong.add(named + ": " + operations + " operations, " + done.drawn() + " ores and " + done.arrived() + " dusts where nothing can move");
            }
            return done;
        }

        /** Whether every machine worked all the time, and on what the mover brought. */
        private void judge(Step<Row> step, String named, Done done, boolean served) {
            double full = COUNT * step.ticks() / (double) OPERATION;
            if (done.at() < AT_WORK || done.operations() < AT_WORK * full) {
                wrong.add(String.format(Locale.ROOT, "%s: the machines were at work %.1f %% of the time and ended %d operations of %.0f", named,
                        done.at() * 100, done.operations(), full));
            }
            if (!served) {
                return;
            }
            if (done.drawn() < PipeBenchmark.HELD * full) {
                wrong.add(String.format(Locale.ROOT, "%s: %d ores were brought where the machines use %.0f", named, done.drawn(), full));
            }
            // Not what was carried off in the row: with waits of forty ticks a tenth more or less of it is still in the machines when it ends.
            long most = (long) DUST * COUNT * LONGEST_WAIT / OPERATION;
            if (done.waiting() > most) {
                wrong.add(String.format(Locale.ROOT, "%s: %d dusts lie in the machines, and with a wait of %d ticks there are no more than %d", named,
                        done.waiting(), LONGEST_WAIT, most));
            }
            if (done.brought() < PipeBenchmark.HELD * full * OPERATION * FE_A_TICK) {
                wrong.add(String.format(Locale.ROOT, "%s: %d FE were brought where the machines use %.0f", named, done.brought(),
                        full * OPERATION * FE_A_TICK));
            }
        }

        // -------------------------------------------------------------- the rows

        @Override
        String rate() {
            return mover.rate(works);
        }

        @Override
        boolean saved(Row row) {
            return row.does() == Load.WORKING;
        }

        @Override
        int count() {
            return COUNT;
        }

        private static long sum(List<Closed<Row, Done>> with, ToLongFunction<Done> of) {
            return with.stream().mapToLong(step -> of.applyAsLong(step.counted())).sum();
        }

        private static double least(List<Closed<Row, Done>> with, ToDoubleFunction<Done> of) {
            return with.stream().mapToDouble(step -> of.applyAsDouble(step.counted())).min().orElse(0);
        }

        /** Ore and dust: what the mover carried and pays for. */
        @Override
        long arrived(List<Closed<Row, Done>> with) {
            return sum(with, Done::drawn) + sum(with, Done::arrived);
        }

        @Override
        String columns(Row row, List<Closed<Row, Done>> with, long ticks) {
            return String.format(Locale.ROOT, " operations=%d at_work=%.2f%% ore_a_tick=%.2f dust_a_tick=%.2f fe_a_tick=%.0f paid_a_tick=%.1f",
                    sum(with, Done::operations), least(with, Done::at) * 100, sum(with, Done::drawn) / (double) ticks,
                    sum(with, Done::arrived) / (double) ticks, sum(with, Done::brought) / (double) ticks,
                    with.stream().mapToLong(Closed::paid).sum() / (double) ticks);
        }

        @Override
        void remove(Mover mover) {
            mover.remove(works);
        }

        @Override
        void clear() {
            works.clear();
        }
    }

    // ------------------------------------------------------------------ the movers

    private interface Mover extends FieldRun.AnyMover {
        /** What a player lays in one of the {@link #CHANGE} ticks, and what they set for ore, FE and dust to go where they belong. */
        void build(Works works, Layout layout, int call);

        /** Whether it is taken down between two loads and laid when the machines do what the next one says. */
        default boolean laidForEveryLoad(Layout layout) {
            return false;
        }

        /** What it is set to, read back from what stands there. */
        String rate(Works works);

        /** Between two ticks: what it runs on is there. */
        default void feed() {
        }

        void remove(Works works);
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
        public void build(Works works, Layout layout, int call) {
        }

        @Override
        public String rate(Works works) {
            return "nothing";
        }

        @Override
        public void remove(Works works) {
        }
    }

    /** The side of a machine somebody sets in its side configuration, and what it was before: put back when the mover goes. */
    private static final class Sides {
        private final String side;
        private String before = "";

        Sides(String side) {
            this.side = side;
        }

        void set(Machine machine, String to) {
            before = Mekanism.side(machine.block, side, to);
        }

        void putBack(Works works) {
            if (!before.isEmpty()) {
                works.machines.forEach(machine -> Mekanism.side(machine.block, side, before));
            }
        }
    }

    /**
     * Ours: one pad on the back of every machine, that takes ore and FE on the first channel and gives dust on the second,
     * with the back set to input and output in the machine's side configuration. A pad on each chest and cube. One
     * network for all of them, or one for each line, and an Energy Injector on every network.
     */
    private static final class Pads implements Mover {
        private static final int GOODS = 0;
        private static final int DUST_OUT = 1;
        private final Sides back = new Sides("BACK");
        private final List<UUID> networks = new ArrayList<>();
        private final List<EnergyInjectorBlockEntity> injectors = new ArrayList<>();
        /** FE put into the injectors since they were laid, past what they were full of. */
        private long fed;

        @Override
        public String name() {
            return "pads";
        }

        @Override
        public void build(Works works, Layout layout, int call) {
            Site site = works.site;
            if (call == 0) {
                for (Line line : works.lines) {
                    boolean first = networks.isEmpty() || layout == Layout.SPLIT;
                    PadFace raw = pad(site, line.raw().at(), line.raw().door(), first ? null : networks.getLast());
                    if (first) {
                        networks.add(raw.networkId());
                        injectors.add(FieldRigs.Pads.injector(site, layout == Layout.SPLIT ? line.raw().at().east() : works.plan.middle, raw.networkId(),
                                layout == Layout.SPLIT ? 1 : 2));
                    }
                    FieldRigs.Pads.fit(raw, layout == Layout.SPLIT ? MachineTier.IRON : MachineTier.GOLD);
                    gives(raw.link(GOODS, TransferKind.ITEM));
                    PadFace cube = pad(site, line.cube(), line.cubeDoor(), networks.getLast());
                    FieldRigs.Pads.fit(cube, MachineTier.IRON);
                    gives(cube.link(GOODS, TransferKind.ENERGY));
                    pad(site, line.dust().at(), line.dust().door(), networks.getLast()).link(DUST_OUT, TransferKind.ITEM).setRole(true, false);
                }
            }
            for (Machine machine : works.part(call)) {
                back.set(machine, "INPUT_OUTPUT");
                PadFace pad = pad(site, machine.place.at(), machine.place.back(), networks.get(networks.size() == 1 ? 0 : machine.place.line()));
                pad.link(GOODS, TransferKind.ITEM).setRole(true, false);
                pad.link(GOODS, TransferKind.ENERGY).setRole(true, false);
                gives(pad.link(DUST_OUT, TransferKind.ITEM));
            }
            if (call == CHANGE - 1) {
                long far = works.machines.stream().filter(machine -> !of(works, machine).inReach()).count();
                if (far > 0) {
                    throw new GameTestAssertException("the rig: " + far + " pads on machines are out of their network's reach");
                }
            }
        }

        private static PadFace pad(Site site, BlockPos on, Direction face, @Nullable UUID network) {
            LinkNetworkManager manager = LogicPadTests.manager(site.helper());
            PadFace pad = FieldRigs.Pads.lay(site, on, face);
            UUID joined = manager.join(pad, network, site.player());
            if (joined == null || network != null && !network.equals(joined)) {
                throw new GameTestAssertException("the rig: the pad on " + on + " is not on its network");
            }
            return pad;
        }

        private static void gives(PadChannel link) {
            link.setRole(false, true);
            link.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        }

        private static PadFace of(Works works, Machine machine) {
            return FieldRigs.Pads.at(works.site, machine.place.mover(), machine.place.back().getOpposite());
        }

        private static String rate(PadChannel link) {
            return link.amount() + " a send, a send every " + link.delayTicks() + " ticks";
        }

        @Override
        public String rate(Works works) {
            Line line = works.lines.getFirst();
            return "ore " + rate(FieldRigs.Pads.at(works.site, line.raw().mover(), line.raw().door().getOpposite()).link(GOODS, TransferKind.ITEM))
                    + "; FE " + rate(FieldRigs.Pads.at(works.site, line.cubeMover(), line.cubeDoor().getOpposite()).link(GOODS, TransferKind.ENERGY))
                    + "; dust " + rate(of(works, works.machines.getFirst()).link(DUST_OUT, TransferKind.ITEM)) + "; "
                    + networks.size() + " networks and injectors";
        }

        @Override
        public long paid() {
            return fed + injectors.stream().mapToLong(injector -> injector.energyStorage().capacity() - injector.energyStorage().stored()).sum();
        }

        /** Full once more before one runs dry: a cable from the base's power does that. */
        @Override
        public void feed() {
            for (EnergyInjectorBlockEntity injector : injectors) {
                if (injector.energyStorage().stored() < injector.energyStorage().capacity() / 2) {
                    fed += injector.energyStorage().capacity() - injector.energyStorage().stored();
                    injector.energyStorage().setEnergy(injector.energyStorage().capacity());
                }
            }
        }

        @Override
        public void remove(Works works) {
            back.putBack(works);
            works.machines.forEach(machine -> works.plan.level.removeBlock(machine.place.mover(), false));
            for (Line line : works.lines) {
                List.of(line.raw().mover(), line.dust().mover(), line.cubeMover()).forEach(at -> works.plan.level.removeBlock(at, false));
            }
            injectors.forEach(injector -> works.plan.level.removeBlock(injector.getBlockPos(), false));
            for (UUID network : networks) {
                if (!LogicPadTests.manager(works.site.helper()).delete(network, works.site.player())) {
                    throw new GameTestAssertException("the rig: a network of the pads is still there");
                }
            }
        }
    }

    /**
     * Logistics Network: one node on every machine, chest and cube, and in the window of each what it does on which channel:
     * ore, dust, FE. A node reaches every side of its block, so the machines stay as they are placed: ore in from above,
     * dust out of the right side.
     */
    private static final class LogisticsNetwork implements Mover {
        private static final int ORE = 0;
        private static final int DUST_OUT = 1;
        private static final int ENERGY = 2;
        private final List<Entity> nodes = new ArrayList<>();
        private final List<List<Entity>> waiting = new ArrayList<>();
        private final List<UUID> networks = new ArrayList<>();
        private String rate = "";

        @Override
        public String name() {
            return "logisticsnetworks";
        }

        @Override
        public void build(Works works, Layout layout, int call) {
            Site site = works.site;
            if (call == 0) {
                for (Line line : works.lines) {
                    if (waiting.isEmpty() || layout == Layout.SPLIT) {
                        waiting.add(new ArrayList<>());
                    }
                    Entity raw = Nodes.lay(site, line.raw().at(), line.raw().door());
                    // As it is placed a node carries sixteen a send; the first upgrade carries what five hundred machines use.
                    Object ore = Nodes.open(raw, ORE, "ITEM", true);
                    if (layout == Layout.TOGETHER) {
                        Nodes.fit(raw, "logisticsnetworks:iron_upgrade");
                        Nodes.call(ore, "setTickDelay", 10);
                    }
                    Nodes.call(ore, "setBatchSize", Nodes.most(raw, "getItemOperationCap"));
                    Entity cube = Nodes.lay(site, line.cube(), line.cubeDoor());
                    Object energy = Nodes.open(cube, ENERGY, "ENERGY", true);
                    Nodes.call(energy, "setIoDirection", line.cubeDoor());
                    Nodes.fit(cube, layout == Layout.TOGETHER ? "logisticsnetworks:gold_upgrade" : "logisticsnetworks:iron_upgrade");
                    Nodes.call(energy, "setTickDelay", 1);
                    Nodes.call(energy, "setBatchSize", Nodes.most(cube, "getEnergyOperationCap"));
                    Entity dust = Nodes.lay(site, line.dust().at(), line.dust().door());
                    Nodes.open(dust, DUST_OUT, "ITEM", false);
                    waiting.getLast().addAll(List.of(raw, cube, dust));
                    rate = "ore " + Nodes.rate(ore) + "; FE " + Nodes.rate(energy);
                }
            }
            for (Machine machine : works.part(call)) {
                Entity node = Nodes.lay(site, machine.place.at(), machine.place.back());
                Nodes.open(node, ORE, "ITEM", false);
                Nodes.call(Nodes.open(node, DUST_OUT, "ITEM", true), "setIoDirection", machine.right());
                Nodes.open(node, ENERGY, "ENERGY", false);
                waiting.get(waiting.size() == 1 ? 0 : machine.place.line()).add(node);
            }
            if (call == CHANGE - 1) {
                rate += "; dust " + Nodes.rate(Nodes.channel(waiting.getFirst().getLast(), DUST_OUT));
                for (List<Entity> together : waiting) {
                    networks.add(PipeBenchmark.LogisticsNetwork.join(works.plan.level, site.player().getUUID(), together));
                    PipeBenchmark.LogisticsNetwork.changed(works.plan.level, networks.getLast());
                    nodes.addAll(together);
                }
            }
        }

        @Override
        public String rate(Works works) {
            return rate + "; " + networks.size() + " networks";
        }

        @Override
        public void remove(Works works) {
            nodes.forEach(Entity::discard);
            networks.forEach(network -> PipeBenchmark.LogisticsNetwork.takeDown(works.plan.level, network, List.of()));
        }
    }

    /**
     * EnderIO: an item and an energy conduit in every block of the corridors. The back of a machine is set to input and output
     * in its side configuration, and in the conduit's window of that side ore comes in on green and dust goes out on blue.
     */
    private static final class EnderIO implements Mover {
        private final Sides back = new Sides("BACK");
        private final List<BlockPos> blocks = new ArrayList<>();
        private String rate = "";

        @Override
        public String name() {
            return "enderio";
        }

        /**
         * A machine that begins or ends its work tells the blocks beside it, and a conduit then looks for its way to every other
         * end of its net anew. With five hundred machines on one net a thousand of those take minutes.
         */
        @Override
        public boolean laidForEveryLoad(Layout layout) {
            return layout == Layout.TOGETHER;
        }

        @Override
        public void build(Works works, Layout layout, int call) {
            works.part(call).forEach(machine -> back.set(machine, "INPUT_OUTPUT"));
            if (call < CHANGE - 1) {
                return;
            }
            ServerLevel level = works.plan.level;
            // In each cycle a slot of a chest gives to one machine. Twenty-seven of those every twenty ticks reach 270 machines in the time
            // of one operation, and five hundred want ore: with the enhanced conduit a third of it was never brought.
            Holder<?> items = Conduits.of(level, layout == Layout.TOGETHER ? "ender_item" : "item");
            Holder<?> energy = Conduits.of(level, layout == Layout.TOGETHER ? "enhanced_energy" : "energy");
            for (Line line : works.lines) {
                blocks.addAll(layout == Layout.TOGETHER ? works.plan.tree(line.half(), Works.END - 1) : works.plan.corridor(line.first()));
            }
            // All of it in one tick: a net that is worked out anew with every block would keep the server for that long a thousand times.
            for (BlockPos block : blocks) {
                Conduits.lay(works.site, items, block.below(), Direction.UP);
                Conduits.add(works.site, energy, block);
            }
            for (Line line : works.lines) {
                Conduits.set(level.getBlockEntity(line.raw().mover()), items, line.raw().door().getOpposite(), "withExtractChannel", DyeColor.GREEN,
                        "withExtractRedstoneControl", Conduits.always(), "withIsRoundRobin", layout == Layout.TOGETHER);
                Conduits.set(level.getBlockEntity(line.dust().mover()), items, line.dust().door().getOpposite(), "withIsInsert", true,
                        "withInsertChannel", DyeColor.BLUE, "withIsExtract", false);
                Conduits.touches(level.getBlockEntity(line.cubeMover()), energy, line.cubeDoor().getOpposite());
            }
            for (Machine machine : works.machines) {
                BlockEntity bundle = level.getBlockEntity(machine.place.mover());
                Conduits.set(bundle, items, machine.place.back().getOpposite(), "withIsInsert", true, "withInsertChannel", DyeColor.GREEN,
                        "withExtractChannel", DyeColor.BLUE, "withExtractRedstoneControl", Conduits.always());
                Conduits.touches(bundle, energy, machine.place.back().getOpposite());
            }
            // An energy conduit takes what is pushed into it and pulls nothing.
            long ejected = works.lines.stream().filter(line -> Mekanism.ejects(level.getBlockEntity(line.cube()))).count();
            rate = Conduits.rate(items) + ", " + Conduits.name(energy) + ", " + blocks.size() + " blocks, " + ejected + " of " + works.lines.size()
                    + " cubes were ejecting as placed and all are now";
        }

        @Override
        public String rate(Works works) {
            return rate;
        }

        @Override
        public void remove(Works works) {
            blocks.forEach(block -> works.plan.level.removeBlock(block, false));
            back.putBack(works);
        }
    }

    /**
     * Pipez: a side of a pipe pulls or puts in and never both, so there are two nets. Universal pipes in the corridors bring ore
     * and FE to the backs of the machines, and item pipes along the tops of the machines pull the dust out. In the machines' side
     * configuration the back takes ore and the top gives dust.
     */
    private static final class Pipez implements Mover {
        private final Block goods = CompatTests.block("pipez:universal_pipe");
        private final Block dust = CompatTests.block("pipez:item_pipe");
        private final Sides back = new Sides("BACK");
        private final Sides top = new Sides("TOP");
        private final List<BlockPos> blocks = new ArrayList<>();
        private String rate = "";

        @Override
        public String name() {
            return "pipez";
        }

        @Override
        public void build(Works works, Layout layout, int call) {
            for (Machine machine : works.part(call)) {
                back.set(machine, "INPUT");
                top.set(machine, "OUTPUT");
            }
            if (call < CHANGE - 1) {
                return;
            }
            ServerLevel level = works.plan.level;
            for (Line line : works.lines) {
                List<BlockPos> below = layout == Layout.TOGETHER ? works.plan.tree(line.half(), Works.END) : works.plan.corridor(line.first());
                below.forEach(block -> Pipes.lay(works.site, goods, block.below(), Direction.UP));
                blocks.addAll(below);
                pull(level, goods, line.raw().mover(), line.raw().door().getOpposite(), layout);
                pull(level, goods, line.cubeMover(), line.cubeDoor().getOpposite(), layout);
                if (layout == Layout.SPLIT) {
                    // Over the middle of a line of its own stands the chest for the dust, and ore has no business in it.
                    Pipes.letGo(level, goods, line.dust().mover(), line.dust().door().getOpposite());
                }
                for (BlockPos block : above(works, line, layout)) {
                    against(works.site, block);
                    blocks.add(block);
                }
                BlockPos way = layout == Layout.TOGETHER ? line.dust().at().above() : line.dust().at().east();
                Direction down = layout == Layout.TOGETHER ? Direction.DOWN : Direction.WEST;
                if (!Pipes.joins(level, dust, way, down)) {
                    throw new GameTestAssertException("the rig: the pipe at " + way + " does not go into the chest for the dust");
                }
            }
            for (Machine machine : works.machines) {
                if (!Pipes.joins(level, goods, machine.place.mover(), machine.place.back().getOpposite())) {
                    throw new GameTestAssertException("the rig: no pipe goes into the back of the machine at " + machine.place.at());
                }
                Pipes.pull(level, dust, machine.place.at().above(), Direction.DOWN);
            }
            Line line = works.lines.getFirst();
            rate = "ore " + rate(level, line.raw().mover(), line.raw().door().getOpposite()) + "; dust "
                    + rate(level, works.machines.getFirst().place.at().above(), Direction.DOWN) + "; "
                    + upgrade(layout) + " in the sides on raw chests and cubes; " + blocks.size() + " pipes";
        }

        private static String upgrade(Layout layout) {
            return layout == Layout.TOGETHER ? "pipez:advanced_upgrade" : "pipez:improved_upgrade";
        }

        private static void pull(ServerLevel level, Block pipe, BlockPos at, Direction side, Layout layout) {
            Pipes.pull(level, pipe, at, side);
            Pipes.fit(level, at, side, upgrade(layout));
        }

        private static String rate(ServerLevel level, BlockPos at, Direction side) {
            return Pipes.read(level, at, side, "getRate") + " a pull, a pull every " + Pipes.read(level, at, side, "getSpeed") + " ticks";
        }

        /**
         * The pipes over the machines of a line and from there to its chest for the dust, each beside one that comes before it
         * or over a machine. A line of its own has two nets, one on either side of its chest.
         */
        private static List<BlockPos> above(Works works, Line line, Layout layout) {
            List<BlockPos> pipes = new ArrayList<>();
            for (Machine machine : works.of(line)) {
                pipes.add(machine.place.at().above());
            }
            if (layout == Layout.TOGETHER) {
                // Over the free places beside the trunk from both sides, and then along the trunk to the chest.
                for (int corridor = line.first(); corridor < line.first() + line.count(); corridor++) {
                    for (int side : new int[]{-1, 1}) {
                        BlockPos over = works.plan.cross(corridor).offset(0, 1, side);
                        pipes.addAll(List.of(over.west(), over.east(), over));
                    }
                }
                BlockPos far = works.plan.cross(line.half() == Direction.NORTH ? line.first() : line.first() + line.count() - 1).above().relative(line.half());
                for (BlockPos at = far; !at.equals(line.dust().at().above().relative(line.half().getOpposite())); at = at.relative(line.half().getOpposite())) {
                    if (!pipes.contains(at)) {
                        pipes.add(at);
                    }
                }
            } else {
                for (BlockPos beside : List.of(line.dust().at().east(), line.dust().at().west())) {
                    pipes.addAll(List.of(beside.north(), beside, beside.south()));
                }
            }
            return pipes;
        }

        /** A pipe onto the machine under that place, or against a pipe or a machine's pipe beside it. */
        private void against(Site site, BlockPos place) {
            if (!site.level().getBlockState(place.below()).isAir()) {
                Pipes.lay(site, dust, place.below(), Direction.UP);
                return;
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (site.level().getBlockState(place.relative(side)).is(dust)) {
                    Pipes.lay(site, dust, place.relative(side), side.getOpposite());
                    return;
                }
            }
            throw new GameTestAssertException("the rig: nothing to lay a pipe against at " + place);
        }

        @Override
        public String rate(Works works) {
            return rate;
        }

        @Override
        public void remove(Works works) {
            blocks.forEach(block -> works.plan.level.removeBlock(block, false));
            back.putBack(works);
            top.putBack(works);
        }
    }
}
