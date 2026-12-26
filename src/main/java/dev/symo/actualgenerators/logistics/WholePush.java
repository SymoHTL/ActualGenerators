package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A pattern pushed into a pad whole: every part of it to ONE machine, or over the many blocks of a
 * craft that has no machine, or nothing at all (Symo's pick of 2026-12-13, {@code design/pads-and-ae2-patterns.md}). An AE2 pattern provider
 * with two pads on it, one to a machine's input face and one to its infusing face, handed each
 * pad what that pad could place and left the rest; with twenty machines the iron and the redstone
 * of one pattern could land in two of them, and with the parts on two networks nothing landed.
 *
 * <p>A machine is the block behind a receiving pad; a hatch of ours counts as its controller, and
 * a port of another mod's multiblock as its structure where that mod is known ({@link
 * ForeignMachines}), so a pattern of items and fluids goes in through an item hatch and a fluid
 * hatch of one structure. The doors are the asked pad and every linked pad in reach on another face of the
 * pusher that pushes the same patterns. A route is a door, a channel it pushes on, and one
 * receiver on it; a part goes whole through one route that the door's filter, the receiver's
 * filter and the receiver's Keep all let it through, and two parts through one receiver are
 * planned slot by slot so they do not both count the same empty slot. A part no one route of the
 * machine takes whole is shared out over several of them. A fluid part takes a tank of its own,
 * one that holds the fluid or an empty one a pipe may fill. Machines are tried in the order of the
 * first door's spread: nearest first as sorted, round robin and even split from the machine after
 * the last one served (kept on the doors, never saved), random from anywhere. A blocking pusher skips a machine whose receivers'
 * blocks still hold an input of any of its patterns, which is how AE2 reads its own switch.
 *
 * <p>A setup is a craft laid out over many blocks: a core with pedestals or injectors round it, or
 * the hatches of a multiblock whose mod is not known. No mod is asked for one and none is named
 * here (Symo, 2026-12-24: "it has to work for everything not just this one thing i tested with").
 * The blocks themselves say it: where not one block of a channel could hold some of every part of
 * the pattern, none of them is a machine for it, and it is spread over them. One that could is a
 * machine that is busy or too small, and the pattern waits. A pattern of one single thing fits any
 * block, so there the pads say it: a Keep below what the pattern brings is a player's word that no
 * block is to have it all. A machine of ours or a port of a mod we know is never one block of a
 * setup, whether its structure stands or not. What the blocks cannot say: machines that each take
 * only a part of the pattern and share a channel look like a setup and get it spread over them;
 * with a channel each they never do.
 *
 * <p>Over a setup a pattern goes as anything pushed into a pad does: priority first, and as much into
 * each block as its room and its pad's Keep let in, so without a Keep a block that holds a stack is
 * given a stack. Its first part is seated first, on the block of the highest priority, the others on the blocks
 * nearest to that one. Nothing here holds the next craft back while one is running: AE2 has the
 * switches for that, and its blocking mode is asked for the setup as for a machine (Symo,
 * 2026-12-24: "our pads dont decide that").
 *
 * <p>Free like every push. What a store promised and then would not take goes back into the
 * pusher, and onto the floor at the door when the pusher will not have it either; a fluid the
 * pusher refuses is logged, since there is nowhere to put it. Gates {@code PatternPushTests}
 * and, among AE2 and Mekanism themselves, {@code CompatTests.anAe2JobOfFourAlloysGoesOne
 * PatternEachToFourInfusersWithTwoPadsEach}.
 */
public final class WholePush {
    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * How many part-to-route tries one machine gets before it counts as not taking the pattern.
     * A pattern has a handful of parts and a machine a handful of routes, so a fit is found in
     * a few dozen; the cap is for a machine with many pads on one face and a pattern none of
     * them can place, which would otherwise try every assignment there is.
     */
    static final int TRIES_A_MACHINE = 512;

    /** The other mods whose machines are known, each added once while the mods load. */
    private static final List<ForeignMachines> FOREIGN = new CopyOnWriteArrayList<>();

    private WholePush() {
    }

    /** Has every later push ask this mod about its machines too. */
    public static void ask(ForeignMachines machines) {
        FOREIGN.add(machines);
    }

    /** What a blocking pusher counts as a machine still busy with: an input of any of its patterns. */
    public interface Busy {
        boolean holds(ItemStack stack);

        boolean holds(FluidStack fluid);

        /** Whether a whole system holds one: asked of the system as it is now, where the pusher can name what it looks for. */
        default boolean isIn(SystemStore system) {
            return system.listed().items().stream().anyMatch(item -> holds(item) && system.held(item) > 0)
                    || system.listed().fluids().stream().anyMatch(fluid -> holds(fluid) && system.held(fluid) > 0);
        }
    }

    /** One way a part can go: a door, what it pushes on, and one receiver of that channel. */
    private record Route(PadFace door, PadFace receiver, PadChannel sending, PadChannel receiving, TransferKind kind,
                         Line line) {
    }

    /** A channel of a network. What hangs on one is one setup, when no block there is a machine for the pattern. */
    private record Line(@Nullable UUID network, int channel) {
    }

    /** A route a part may take, and how much of it the receiver's Keep lets in. */
    private record Way(Route route, int room) {
    }

    /** What went of a part through one route: the whole of it, nearly always. Slots for an item, null for a fluid. */
    private record Piece(Route route, int amount, int @Nullable [] slots) {
    }

    /** A block behind receiving pads, with every route that reaches it, in the order they were found. */
    private static final class Machine {
        private final GlobalPos at;
        private final List<Route> routes = new ArrayList<>();
        /** {@link WholePush#isKnown}: it is never one block of a setup. */
        private final boolean known;
        /** The highest priority among the pads that receive for it. */
        private int priority = Integer.MIN_VALUE;

        private Machine(GlobalPos at, boolean known) {
            this.at = at;
            this.known = known;
        }

        private boolean isOn(Line line) {
            return routes.stream().anyMatch(route -> route.line.equals(line));
        }

        /**
         * Whether it could hold some of every part, the amounts aside: then it is a machine for this
         * pattern, busy or too small, and no block of a setup. A pattern of one item alone says
         * nothing by that; there a block that holds no two of it is a stand and not a machine.
         */
        private boolean takesSomeOfEverything(List<ItemStack> items, List<FluidStack> fluids) {
            int only = amountOfTheOnly(items, fluids);
            return Plan.of(inOrder().stream().filter(route -> !keepsLessThan(only, route, items, fluids)).toList(),
                    kindsOf(items, fluids), fluids, Fit.SOME) != null;
        }

        /** How much a pattern of one single item or fluid brings of it, and nought for a pattern of several things. */
        private static int amountOfTheOnly(List<ItemStack> items, List<FluidStack> fluids) {
            if (items.isEmpty()) {
                return fluids.size() == 1 ? fluids.getFirst().getAmount() : 0;
            }
            boolean one = fluids.isEmpty() && items.stream().allMatch(part -> ItemStack.isSameItemSameComponents(part, items.getFirst()));
            return one ? items.stream().mapToInt(ItemStack::getCount).sum() : 0;
        }

        /** Whether the pad's Keep, or its filter's for that one thing, lets the block have only a part of that much: the player wants it spread. */
        private static boolean keepsLessThan(int only, Route route, List<ItemStack> items, List<FluidStack> fluids) {
            if (only == 0) {
                return false;
            }
            int keep = route.receiving.keepUnder(items.isEmpty() ? route.receiving.fluidRule(fluids.getFirst(), PadAction.IN)
                    : route.receiving.itemRule(items.getFirst(), PadAction.IN));
            return keep > 0 && keep < only;
        }

        /**
         * The same of a block that holds something, which a simulated insert says nothing about: by
         * what its slots and tanks are for. A block that calls every slot good for everything counts
         * as a machine by its number of slots, and the pattern waits for it.
         */
        private boolean mayTakeSomeOfEverythingOnceEmpty(List<ItemStack> items, List<FluidStack> fluids) {
            List<ItemStack> kinds = kindsOf(items, fluids);
            int only = amountOfTheOnly(items, fluids);
            boolean twoOfOne = !kinds.isEmpty() && kinds.getFirst().getCount() > 1;
            if (twoOfOne) {
                // two parts, and a slot that holds two is a place for both
                kinds.add(kinds.getFirst());
            }
            int placesASlot = twoOfOne ? 2 : 1;
            int parts = kinds.size() + fluids.size();
            Plan stores = new Plan(kinds, fluids, Fit.SOME);
            Map<Object, boolean[][]> takes = new IdentityHashMap<>();
            for (Route route : routes) {
                if (keepsLessThan(only, route, items, fluids)) {
                    continue;
                }
                IItemHandler slots = route.kind == TransferKind.ITEM ? route.receiver.targetItemsForAPattern() : null;
                if (slots != null) {
                    boolean[][] ofStore = takes.computeIfAbsent(stores.slotsBehind(route.receiver, slots),
                            store -> new boolean[slots.getSlots() * placesASlot][parts]);
                    for (int kind = 0; kind < kinds.size(); kind++) {
                        ItemStack part = kinds.get(kind);
                        FilterRule rule = LinkTransfer.at(slots, route.receiving.itemRule(part, PadAction.IN));
                        boolean allowed = route.sending.allowsItem(part, PadAction.PUSH) && rule.passes();
                        for (int place = 0; place < ofStore.length; place++) {
                            int slot = place / placesASlot;
                            ofStore[place][kind] |= allowed && rule.slot(slot) && slots.isItemValid(slot, part)
                                    && place % placesASlot < Math.min(slots.getSlotLimit(slot), part.getMaxStackSize());
                        }
                    }
                }
                IFluidHandler tanks = route.kind == TransferKind.FLUID ? route.receiver.targetFluidsForAPattern() : null;
                if (tanks != null) {
                    boolean[][] ofStore = takes.computeIfAbsent(stores.tanksBehind(route.receiver, tanks),
                            store -> new boolean[tanks.getTanks()][parts]);
                    for (int fluid = 0; fluid < fluids.size(); fluid++) {
                        FluidStack part = fluids.get(fluid);
                        boolean allowed = route.sending.allowsFluid(part, PadAction.PUSH) && route.receiving.allowsFluid(part, PadAction.IN);
                        for (int tank = 0; tank < tanks.getTanks(); tank++) {
                            ofStore[tank][kinds.size() + fluid] |= allowed && tanks.isFluidValid(tank, part);
                        }
                    }
                }
            }
            List<boolean[]> places = takes.values().stream().flatMap(Arrays::stream).toList();
            boolean[][] byPart = new boolean[parts][places.size()];
            for (int part = 0; part < parts; part++) {
                for (int place = 0; place < places.size(); place++) {
                    byPart[part][place] = places.get(place)[part];
                }
            }
            return eachHasASeat(byPart, places.size());
        }

        /** One of every item of a pattern, or two of the only one: a block that holds no two of it is a stand and not a machine. */
        private static List<ItemStack> kindsOf(List<ItemStack> items, List<FluidStack> fluids) {
            List<ItemStack> kinds = new ArrayList<>();
            int wanted = 0;
            for (ItemStack part : items) {
                wanted += part.getCount();
                if (kinds.stream().noneMatch(kind -> ItemStack.isSameItemSameComponents(kind, part))) {
                    kinds.add(part.copyWithCount(1));
                }
            }
            if (kinds.size() == 1 && fluids.isEmpty() && wanted > 1) {
                kinds.getFirst().setCount(2);
            }
            return kinds;
        }

        /** Its routes, the receiver of the highest priority first, and at one priority the structure's own block before its ports. */
        private List<Route> inOrder() {
            List<Route> sorted = new ArrayList<>(routes);
            sorted.sort(Comparator.comparingInt((Route route) -> route.receiving.priority()).reversed()
                    .thenComparing(route -> !isItsOwnBlock(route)));
            return sorted;
        }

        private boolean isItsOwnBlock(Route route) {
            return route.receiver.targetPos().equals(at.pos());
        }

        /** Whether every block behind its receivers is empty: of items, and for a pattern with fluids of those too. */
        private boolean isEmpty(boolean ofFluids) {
            for (Route route : routes) {
                IItemHandler items = route.receiver.targetItemsForAPattern();
                for (int slot = 0; items != null && slot < items.getSlots(); slot++) {
                    if (!items.getStackInSlot(slot).isEmpty()) {
                        return false;
                    }
                }
                IFluidHandler fluids = ofFluids ? route.receiver.targetFluidsForAPattern() : null;
                for (int tank = 0; fluids != null && tank < fluids.getTanks(); tank++) {
                    if (!fluids.getFluidInTank(tank).isEmpty()) {
                        return false;
                    }
                }
            }
            return true;
        }

        private void add(Route route) {
            routes.add(route);
            priority = Math.max(priority, route.receiving.priority());
        }

        /** Whether a receiver's block still holds an input of one of the pusher's patterns. */
        private boolean busy(Busy busy) {
            Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
            for (Route route : routes) {
                SystemStore system = route.receiver.targetSystem();
                if (system != null) {
                    if (seen.add(system.identity()) && busy.isIn(system)) {
                        return true;
                    }
                    continue;
                }
                IItemHandler items = route.receiver.targetItemsForAPattern();
                if (items != null && seen.add(items)) {
                    for (int slot = 0; slot < items.getSlots(); slot++) {
                        ItemStack held = items.getStackInSlot(slot);
                        if (!held.isEmpty() && busy.holds(held)) {
                            return true;
                        }
                    }
                }
                IFluidHandler fluids = route.receiver.targetFluidsForAPattern();
                if (fluids != null && seen.add(fluids)) {
                    for (int tank = 0; tank < fluids.getTanks(); tank++) {
                        FluidStack held = fluids.getFluidInTank(tank);
                        if (!held.isEmpty() && busy.holds(held)) {
                            return true;
                        }
                    }
                }
            }
            return false;
        }
    }

    /**
     * Pushes the pattern through the doors, the asked one first.
     *
     * @return whether every part went, all into one machine or, where no block is a machine for the
     *     pattern, all over the blocks of one setup
     */
    static boolean push(LinkNetworkManager manager, List<PadFace> doors, List<ItemStack> items, List<FluidStack> fluids,
                        @Nullable Busy busy) {
        Map<GlobalPos, Machine> found = new LinkedHashMap<>();
        Distribution spread = null;
        for (PadFace door : doors) {
            for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
                for (TransferKind kind : new TransferKind[] {TransferKind.ITEM, TransferKind.FLUID}) {
                    if (kind == TransferKind.ITEM ? items.isEmpty() : fluids.isEmpty()) {
                        continue;
                    }
                    PadChannel sending = door.link(channel, kind);
                    if (!door.pushesOn(sending)) {
                        continue;
                    }
                    List<PadFace> receivers = manager.receiversFor(door, channel, kind, true);
                    if (receivers.isEmpty()) {
                        continue;
                    }
                    if (spread == null) {
                        spread = sending.distribution();
                    }
                    for (PadFace receiver : receivers) {
                        GlobalPos at = machineOf(receiver);
                        if (at != null) {
                            found.computeIfAbsent(at, pos -> machineAt(receiver, pos))
                                    .add(new Route(door, receiver, sending, receiver.link(channel, kind), kind,
                                            new Line(door.networkId(), channel)));
                        }
                    }
                }
            }
        }
        if (found.isEmpty()) {
            return false;
        }
        List<Machine> machines = new ArrayList<>(found.values());
        // Priority is the rule under every spread: the machines of the highest priority take
        // their turns among themselves, and one of a lower priority gets a pattern only while
        // every machine above it is busy or has no room for it.
        machines.sort(Comparator.comparingInt((Machine machine) -> machine.priority).reversed());
        for (int from = 0, to; from < machines.size(); from = to) {
            to = from + 1;
            while (to < machines.size() && machines.get(to).priority == machines.get(from).priority) {
                to++;
            }
            List<Machine> run = machines.subList(from, to);
            int start = startAt(doors.getFirst(), spread, run);
            for (int step = 0; step < run.size(); step++) {
                int index = start + step;
                Machine machine = run.get(index >= run.size() ? index - run.size() : index);
                if (busy != null && machine.busy(busy)) {
                    continue;
                }
                Plan plan = Plan.of(machine.inOrder(), items, fluids, Fit.WHOLE);
                if (plan != null) {
                    plan.carryOut();
                    for (PadFace door : doors) {
                        door.lastServed = machine.at;
                    }
                    return true;
                }
            }
        }
        return pushIntoASetup(machines, items, fluids, busy);
    }

    // ------------------------------------------------------------------ a setup of many blocks

    /**
     * No machine takes the pattern whole. The blocks of a channel may take it together, the channels
     * in the order of their highest priority. A block that holds something and could be the machine
     * the pattern waits for makes it wait, on whatever channel it is. A core on a channel of its own
     * is one setup with the blocks on the others, or the pattern waits.
     */
    private static boolean pushIntoASetup(List<Machine> machines, List<ItemStack> items, List<FluidStack> fluids, @Nullable Busy busy) {
        boolean ofFluids = !fluids.isEmpty();
        if (machines.stream().anyMatch(machine -> !machine.isEmpty(ofFluids) && machine.mayTakeSomeOfEverythingOnceEmpty(items, fluids))) {
            return false;
        }
        Set<Line> lines = new LinkedHashSet<>();
        machines.forEach(machine -> machine.routes.forEach(route -> lines.add(route.line)));
        if (isACoreByItself(machines, lines, items, fluids)) {
            return takesTogether(machines, null, items, fluids, busy);
        }
        for (Line line : lines) {
            if (takesTogether(machines, line, items, fluids, busy)) {
                return true;
            }
        }
        return false;
    }

    /** The blocks of a channel that may be of a setup, the highest priority first, as the machines are sorted. */
    private static List<Machine> blocksOn(List<Machine> machines, Line line) {
        return machines.stream().filter(machine -> machine.isOn(line) && !machine.known).toList();
    }

    /** Whether one block of this channel stands above the others there: a core, and nothing on another channel is it. */
    private static boolean hasACore(List<Machine> machines, Line line) {
        List<Machine> blocks = blocksOn(machines, line);
        return blocks.size() > 1 && blocks.getFirst().priority > blocks.get(1).priority;
    }

    /**
     * Whether the block of the highest priority has a channel to itself and is no machine, and hangs
     * beside a channel of two or more that has no core: it is theirs. Blocks with a channel each are
     * never one setup, so that machines which take only a part of a pattern can be told apart.
     */
    private static boolean isACoreByItself(List<Machine> machines, Set<Line> lines, List<ItemStack> items, List<FluidStack> fluids) {
        Machine first = machines.getFirst();
        return machines.size() > 1 && !first.known && first.priority > machines.get(1).priority
                && first.routes.stream().noneMatch(route -> machines.stream().anyMatch(other -> other != first && other.isOn(route.line)))
                && lines.stream().anyMatch(line -> blocksOn(machines, line).size() > 1)
                && lines.stream().noneMatch(line -> hasACore(machines, line))
                && !first.takesSomeOfEverything(items, fluids);
    }

    /**
     * Spreads the pattern over the blocks of a channel, or of all of them, if those are one setup and
     * it fits. A blocking pusher waits while any of them holds an input of its patterns.
     */
    private static boolean takesTogether(List<Machine> machines, @Nullable Line line, List<ItemStack> items,
                                         List<FluidStack> fluids, @Nullable Busy busy) {
        List<Machine> there = machines.stream().filter(machine -> line == null || machine.isOn(line)).toList();
        List<Machine> blocks = there.stream().filter(machine -> !machine.known).toList();
        if (blocks.size() < 2 || there.stream().anyMatch(machine -> machine.takesSomeOfEverything(items, fluids))
                || busy != null && blocks.stream().anyMatch(block -> block.busy(busy))) {
            return false;
        }
        Plan plan = Plan.ofSetup(blocks, line, items, fluids);
        if (plan == null) {
            return false;
        }
        plan.carryOut();
        return true;
    }

    /** The machine a spread starts at among those of one priority: the first as sorted, after the last one served, or anywhere. */
    private static int startAt(PadFace door, @Nullable Distribution spread, List<Machine> machines) {
        if (spread == null || !spread.rotates() || machines.size() < 2) {
            return 0;
        }
        Level level = door.level();
        if (spread == Distribution.RANDOM) {
            return level == null ? 0 : level.random.nextInt(machines.size());
        }
        for (int index = 0; index < machines.size(); index++) {
            if (machines.get(index).at.equals(door.lastServed)) {
                return index + 1 >= machines.size() ? 0 : index + 1;
            }
        }
        return 0;
    }

    /** The machine a receiver's pad serves, or null while its block is not loaded. */
    private static @Nullable GlobalPos machineOf(PadFace receiver) {
        Level level = receiver.level();
        BlockPos at = receiver.targetPos();
        return level == null || !receiver.hostIsThere() ? null : GlobalPos.of(level.dimension(), machineAt(level, at));
    }

    /** The position that stands for the machine a block belongs to: the block itself, or its whole structure's where it is a port of one. */
    public static BlockPos machineAt(Level level, BlockPos at) {
        if (level.getBlockEntity(at) instanceof HatchBlockEntity hatch) {
            MultiblockControllerBlockEntity controller = hatch.controller();
            return controller == null ? at : controller.getBlockPos();
        }
        for (ForeignMachines foreign : FOREIGN) {
            BlockPos structure = foreign.structureOf(level, at);
            if (structure != null) {
                return structure;
            }
        }
        return at;
    }

    private static Machine machineAt(PadFace receiver, GlobalPos at) {
        return new Machine(at, isKnown(receiver.level(), receiver.targetPos()));
    }

    /** Whether the block is a machine of ours or a port of a mod we know, its structure standing or not: no block of a setup. */
    public static boolean isKnown(Level level, BlockPos at) {
        return level.getBlockEntity(at) instanceof MachineBlockEntity || FOREIGN.stream().anyMatch(foreign -> foreign.isPort(level, at));
    }

    // ------------------------------------------------------------------ fitting a pattern into one machine

    /** How a pattern is to lie. */
    private enum Fit {
        /** All of it. */
        WHOLE,
        /** Every item, and of every fluid whatever goes: could this hold the pattern if there were less of it? */
        SOME
    }

    /** Every part of a pattern on a route of one machine, the item parts down to the slot. */
    private static final class Plan {
        private final List<ItemStack> items;
        private final List<FluidStack> fluids;
        /** Per part (items first, then fluids): the routes it may take, and what went through which. */
        private final List<List<Way>> candidates = new ArrayList<>();
        private final List<List<Piece>> chosen = new ArrayList<>();
        private final Map<Route, Integer> uses = new IdentityHashMap<>();
        /** What is planned into a store, by every handler a route reached it through. */
        private final Map<Object, SlotPlan> planned = new IdentityHashMap<>();
        private final Map<Object, TankPlan> poured = new IdentityHashMap<>();
        private final Fit fit;
        private int tries;

        private Plan(List<ItemStack> items, List<FluidStack> fluids, Fit fit) {
            this.items = items;
            this.fluids = fluids;
            this.fit = fit;
            for (int part = 0; part < items.size() + fluids.size(); part++) {
                chosen.add(new ArrayList<>());
            }
        }

        /**
         * The plan that spreads the pattern over the blocks of a setup, or null: the highest priority
         * first, and at one priority the block nearest to the very first.
         */
        static @Nullable Plan ofSetup(List<Machine> blocks, @Nullable Line line, List<ItemStack> items, List<FluidStack> fluids) {
            GlobalPos core = blocks.getFirst().at;
            List<Route> routes = new ArrayList<>();
            for (Machine block : blocks) {
                block.routes.stream().filter(route -> line == null || route.line.equals(line)).forEach(routes::add);
            }
            routes.sort(Comparator.comparingInt((Route route) -> route.receiving.priority()).reversed()
                    .thenComparingDouble(route -> route.receiver.level().dimension() == core.dimension()
                            ? route.receiver.targetPos().distSqr(core.pos()) : Double.MAX_VALUE));
            return of(routes, items, fluids, Fit.WHOLE, true);
        }

        /** The plan that puts the pattern through these routes, or null when it does not fit. */
        static @Nullable Plan of(List<Route> routes, List<ItemStack> items, List<FluidStack> fluids, Fit fit) {
            return of(routes, items, fluids, fit, false);
        }

        /** With {@code coreFirst} the pattern's first part is seated before all others, so none of them takes the first route from it. */
        private static @Nullable Plan of(List<Route> routes, List<ItemStack> items, List<FluidStack> fluids, Fit fit, boolean coreFirst) {
            Plan plan = new Plan(items, fluids, fit);
            for (ItemStack part : items) {
                List<Way> ways = new ArrayList<>();
                for (Route route : routes) {
                    IItemHandler handler = route.kind == TransferKind.ITEM ? route.receiver.targetItemsForAPattern() : null;
                    if (handler != null && route.sending.allowsItem(part, PadAction.PUSH) && route.receiving.allowsItem(part, PadAction.IN)) {
                        int room = route.receiving.acceptableCount(part, handler);
                        if (room > 0) {
                            ways.add(new Way(route, room));
                        }
                    }
                }
                plan.candidates.add(ways);
            }
            for (FluidStack part : fluids) {
                List<Way> ways = new ArrayList<>();
                for (Route route : routes) {
                    IFluidHandler handler = route.kind == TransferKind.FLUID ? route.receiver.targetFluidsForAPattern() : null;
                    if (handler != null && route.sending.allowsFluid(part, PadAction.PUSH) && route.receiving.allowsFluid(part, PadAction.IN)) {
                        int room = route.receiving.acceptableAmount(part, handler);
                        if (room > 0) {
                            ways.add(new Way(route, room));
                        }
                    }
                }
                plan.candidates.add(ways);
            }
            Integer[] order = new Integer[plan.chosen.size()];
            for (int part = 0; part < order.length; part++) {
                if (plan.candidates.get(part).isEmpty()) {
                    return null;
                }
                order[part] = part;
            }
            // the part with the fewest ways to go is placed first, and of two with as many the one the pattern names first
            Arrays.sort(order, Comparator.comparingInt((Integer part) -> coreFirst && part == 0 ? 0 : plan.candidates.get(part).size()));
            return plan.place(order, 0) ? plan : null;
        }

        private boolean place(Integer[] order, int index) {
            if (index == order.length) {
                return true;
            }
            int part = order[index];
            int whole = amountOf(part);
            boolean all = fit != Fit.SOME || part < items.size();
            // a route no other part took yet first: two parts on one face is the case that can still go wrong
            for (int pass = 0; pass < 2; pass++) {
                for (Way way : candidates.get(part)) {
                    if (all && way.room < whole || isUsed(way) != (pass == 1)) {
                        continue;
                    }
                    if (++tries > TRIES_A_MACHINE) {
                        return false;
                    }
                    if (put(part, way, whole, all) == 0) {
                        continue;
                    }
                    if (place(order, index + 1)) {
                        return true;
                    }
                    takeBack(part);
                    if (tries > TRIES_A_MACHINE) {
                        return false;
                    }
                }
            }
            if (shareOut(part, whole) && place(order, index + 1)) {
                return true;
            }
            takeBack(part);
            return false;
        }

        /** Shares a part no one route takes whole out over the routes it may go, in their order, those no part took yet first. */
        private boolean shareOut(int part, int whole) {
            int left = whole;
            for (int pass = 0; pass < 2 && candidates.get(part).size() > 1; pass++) {
                for (Way way : candidates.get(part)) {
                    if (isUsed(way) != (pass == 1)) {
                        continue;
                    }
                    if (++tries > TRIES_A_MACHINE) {
                        return false;
                    }
                    left -= put(part, way, left, false);
                    if (left == 0) {
                        return true;
                    }
                }
            }
            return false;
        }

        private boolean isUsed(Way way) {
            return uses.getOrDefault(way.route, 0) > 0;
        }

        private int amountOf(int part) {
            return part < items.size() ? items.get(part).getCount() : fluids.get(part - items.size()).getAmount();
        }

        /**
         * Plans this much of a part onto a route, or with {@code whole} unset as much of it as goes.
         *
         * @return how much was planned; 0, with nothing planned, when it does not fit
         */
        private int put(int part, Way way, int amount, boolean whole) {
            PadFace receiver = way.route.receiver;
            Piece piece;
            if (part < items.size()) {
                IItemHandler handler = receiver.targetItemsForAPattern();
                if (handler == null) {
                    return 0;
                }
                SlotPlan store = slotsBehind(receiver, handler);
                ItemStack item = items.get(part);
                // Keep counts what stands in the block, so what another pad on it was promised comes off
                int asked = Math.min(amount, way.room - store.planned(item));
                int[] took = asked <= 0 ? null : store.put(handler, item, asked, whole,
                        LinkTransfer.at(handler, way.route.receiving.itemRule(item, PadAction.IN)));
                if (took == null) {
                    return 0;
                }
                piece = new Piece(way.route, Arrays.stream(took).sum(), took);
            } else {
                IFluidHandler handler = receiver.targetFluidsForAPattern();
                if (handler == null) {
                    return 0;
                }
                FluidStack fluid = fluids.get(part - items.size());
                List<FluidStack> here = tanksBehind(receiver, handler).fluids;
                if (here.stream().anyMatch(other -> other == fluid)) {
                    return 0;
                }
                int asked = Math.min(amount, way.room);
                int fills = handler.fill(fluid.copyWithAmount(asked), IFluidHandler.FluidAction.SIMULATE);
                if (fills <= 0 || whole && fills < amount) {
                    return 0;
                }
                here.add(fluid);
                if (here.size() > 1 && !eachHasATank(receiver, handler, here)) {
                    here.removeLast();
                    return 0;
                }
                piece = new Piece(way.route, Math.min(fills, asked), null);
            }
            chosen.get(part).add(piece);
            uses.merge(way.route, 1, Integer::sum);
            return piece.amount;
        }

        /** Plans a part away again, off every route it took. */
        private void takeBack(int part) {
            for (Piece piece : chosen.get(part)) {
                uses.merge(piece.route, -1, Integer::sum);
                if (piece.slots != null) {
                    IItemHandler handler = piece.route.receiver.targetItemsForAPattern();
                    SlotPlan plan = handler == null ? null : planned.get(storeOf(handler));
                    if (plan != null) {
                        plan.take(piece.slots);
                    }
                    continue;
                }
                IFluidHandler handler = piece.route.receiver.targetFluidsForAPattern();
                TankPlan here = handler == null ? null : poured.get(storeOf(handler));
                if (here != null) {
                    FluidStack fluid = fluids.get(part - items.size());
                    here.fluids.removeIf(other -> other == fluid);
                }
            }
            chosen.get(part).clear();
        }

        /**
         * What is planned into the slots this handler shows. Many a block hands out another
         * handler for every side with the same slots behind them, and two pads on two sides of
         * it are two ways into one store: planned as two, the one free slot was promised twice
         * and half a pattern went in. So two handlers of one block are one store where each
         * shows as many slots as the block does when it is asked for no side; a furnace, whose
         * top and side each show a slot of their own, stays two.
         */
        private SlotPlan slotsBehind(PadFace receiver, IItemHandler handler) {
            SlotPlan plan = planned.get(storeOf(handler));
            if (plan == null) {
                BlockPos store = storeBehind(receiver);
                int slots = handler.getSlots();
                for (SlotPlan other : planned.values()) {
                    if (other.store.equals(store) && other.item.length == slots) {
                        IItemHandler whole = receiver.level().getCapability(Capabilities.ItemHandler.BLOCK, store, null);
                        plan = whole != null && whole.getSlots() == slots ? other : null;
                        break;
                    }
                }
                plan = plan == null ? new SlotPlan(store, slots) : plan;
                planned.put(storeOf(handler), plan);
            }
            return plan;
        }

        /** As {@link #slotsBehind}, for a store's tanks. */
        private TankPlan tanksBehind(PadFace receiver, IFluidHandler handler) {
            TankPlan plan = poured.get(storeOf(handler));
            if (plan == null) {
                BlockPos store = storeBehind(receiver);
                int tanks = handler.getTanks();
                for (TankPlan other : poured.values()) {
                    if (other.store.equals(store) && other.tanks == tanks) {
                        IFluidHandler whole = receiver.level().getCapability(Capabilities.FluidHandler.BLOCK, store, null);
                        plan = whole != null && whole.getTanks() == tanks ? other : null;
                        break;
                    }
                }
                plan = plan == null ? new TankPlan(store, tanks, new ArrayList<>()) : plan;
                poured.put(storeOf(handler), plan);
            }
            return plan;
        }

        /** What a plan is kept by: the handler a route reached the store through, and for a system the system. */
        private static Object storeOf(Object handler) {
            return handler instanceof SystemItems items ? items.system().identity()
                    : handler instanceof SystemFluids fluids ? fluids.system().identity() : handler;
        }

        /** The block whose store a pad's receiver shows: the one behind the pad, or the one that block hands on to. */
        private static BlockPos storeBehind(PadFace receiver) {
            BlockPos at = receiver.targetPos();
            for (ForeignMachines foreign : FOREIGN) {
                BlockPos store = foreign.storeAt(receiver.level(), at);
                if (!store.equals(at)) {
                    return store;
                }
            }
            return at;
        }

        /** Puts every part where it was planned; what a store will not take after all goes back. */
        void carryOut() {
            for (int part = 0; part < chosen.size(); part++) {
                for (Piece piece : chosen.get(part)) {
                    if (piece.slots != null) {
                        carryOut(items.get(part), piece.route, piece.slots, piece.amount);
                        continue;
                    }
                    FluidStack share = fluids.get(part - items.size()).copyWithAmount(piece.amount);
                    IFluidHandler handler = piece.route.receiver.targetFluidsForAPattern();
                    int filled = handler == null ? 0 : handler.fill(share.copy(), IFluidHandler.FluidAction.EXECUTE);
                    NetworkTraffic traffic = piece.route.door.traffic();
                    if (traffic != null) {
                        traffic.fluid(piece.route.line.channel, share, filled);
                    }
                    if (filled < piece.amount) {
                        giveBack(piece.route.door, share.copyWithAmount(piece.amount - filled));
                    }
                }
            }
        }

        private static void carryOut(ItemStack part, Route route, int[] slots, int amount) {
            IItemHandler handler = route.receiver.targetItemsForAPattern();
            ItemStack left = ItemStack.EMPTY;
            if (handler == null) {
                left = part.copyWithCount(amount);
            } else {
                for (int slot = 0; slot < slots.length; slot++) {
                    if (slots[slot] > 0) {
                        ItemStack refused = handler.insertItem(slot, part.copyWithCount(slots[slot]), false);
                        if (!refused.isEmpty()) {
                            left = left.isEmpty() ? refused.copy() : left.copyWithCount(left.getCount() + refused.getCount());
                        } else {
                            route.receiving.setSlotHint(slot);
                        }
                    }
                }
                if (!left.isEmpty()) {
                    left = LinkTransfer.insert(route.receiving, handler, left, false);
                }
            }
            NetworkTraffic traffic = route.door.traffic();
            if (traffic != null) {
                traffic.item(route.line.channel, part, amount - left.getCount());
            }
            if (!left.isEmpty()) {
                giveBack(route.door, left);
            }
        }
    }

    /**
     * Whether these fluids can stand in the block side by side, each in a tank of its own. A
     * simulated fill answers for one fluid alone: with one tank left, two fluids each fit, and
     * the second was refused once the first was in, half a pattern in the machine and the other
     * half back in the network. A block does not say which tank a fill would take, so a fluid's
     * tanks are those that hold it and the empty ones that call it valid and that a pipe may
     * fill, and the fluids are seated among them.
     */
    private static boolean eachHasATank(PadFace receiver, IFluidHandler handler, List<FluidStack> fluids) {
        int tanks = handler.getTanks();
        if (tanks < fluids.size()) {
            return false;
        }
        boolean[][] takes = new boolean[fluids.size()][tanks];
        for (int tank = 0; tank < tanks; tank++) {
            FluidStack held = handler.getFluidInTank(tank);
            boolean fromOutside = true;
            for (ForeignMachines foreign : FOREIGN) {
                fromOutside &= foreign.fillsFromOutside(receiver.level(), receiver.targetPos(), tank);
            }
            for (int fluid = 0; fluid < takes.length && fromOutside; fluid++) {
                takes[fluid][tank] = held.isEmpty() ? handler.isFluidValid(tank, fluids.get(fluid))
                        : FluidStack.isSameFluidSameComponents(held, fluids.get(fluid));
            }
        }
        return eachHasASeat(takes, tanks);
    }

    /** Whether every part finds a slot or tank of its own among those that take it, {@code takes[part][place]}. */
    private static boolean eachHasASeat(boolean[][] takes, int places) {
        int[] seated = new int[places];
        Arrays.fill(seated, -1);
        for (int part = 0; part < takes.length; part++) {
            if (!seat(part, takes, seated, new boolean[places])) {
                return false;
            }
        }
        return true;
    }

    /** Finds a part a place, moving the parts already seated on where one of them has another to go to. */
    private static boolean seat(int part, boolean[][] takes, int[] seated, boolean[] tried) {
        for (int place = 0; place < seated.length; place++) {
            if (!takes[part][place] || tried[place]) {
                continue;
            }
            tried[place] = true;
            if (seated[place] < 0 || seat(seated[place], takes, seated, tried)) {
                seated[place] = part;
                return true;
            }
        }
        return false;
    }

    /**
     * What is planned into one store's slots. A simulated insert sees only what
     * the block holds, so a slot planned for one item is closed to every other, and a slot planned
     * for the same item is asked with what is planned added: the block says how much of the lot
     * fits, and the plan takes what is left over that.
     */
    private static final class SlotPlan {
        private final BlockPos store;
        private final ItemStack[] item;
        private final int[] count;

        private SlotPlan(BlockPos store, int slots) {
            this.store = store;
            this.item = new ItemStack[slots];
            this.count = new int[slots];
        }

        /** How many of this item are planned into it. */
        private int planned(ItemStack stack) {
            int found = 0;
            for (int slot = 0; slot < item.length; slot++) {
                found += item[slot] != null && ItemStack.isSameItemSameComponents(item[slot], stack) ? count[slot] : 0;
            }
            return found;
        }

        /**
         * @return how many went into each slot, or null, with nothing planned, when nothing fits, or
         *     not all of them where the {@code whole} is asked for
         */
        private int @Nullable [] put(IItemHandler handler, ItemStack stack, int amount, boolean whole, FilterRule rule) {
            int slots = Math.min(item.length, handler.getSlots());
            int[] took = new int[item.length];
            int remaining = amount;
            // the slots already holding the item first, so the plan tops up as a push does
            for (int pass = 0; pass < 2 && remaining > 0; pass++) {
                for (int slot = 0; slot < slots && remaining > 0; slot++) {
                    if (!rule.slot(slot) || item[slot] != null && !ItemStack.isSameItemSameComponents(item[slot], stack)) {
                        continue;
                    }
                    boolean holdsIt = item[slot] != null || ItemStack.isSameItemSameComponents(handler.getStackInSlot(slot), stack);
                    if (holdsIt != (pass == 0)) {
                        continue;
                    }
                    int asked = (int) Math.min(Integer.MAX_VALUE, (long) remaining + count[slot]);
                    int fits = asked - handler.insertItem(slot, stack.copyWithCount(asked), true).getCount();
                    int more = Math.min(remaining, fits - count[slot]);
                    if (more > 0) {
                        took[slot] = more;
                        remaining -= more;
                    }
                }
            }
            if (remaining == amount || whole && remaining > 0) {
                return null;
            }
            for (int slot = 0; slot < took.length; slot++) {
                if (took[slot] > 0) {
                    count[slot] += took[slot];
                    item[slot] = stack;
                }
            }
            return took;
        }

        private void take(int[] took) {
            for (int slot = 0; slot < took.length; slot++) {
                count[slot] -= took[slot];
                if (count[slot] <= 0) {
                    count[slot] = 0;
                    item[slot] = null;
                }
            }
        }
    }

    /** The fluids planned into one store's tanks. */
    private record TankPlan(BlockPos store, int tanks, List<FluidStack> fluids) {
    }

    // ------------------------------------------------------------------ what will not go

    /** Items a store promised and then refused: into the pusher, and onto the floor at the door after that. */
    private static void giveBack(PadFace door, ItemStack left) {
        IItemHandler pusher = door.targetItems();
        if (pusher != null) {
            left = ItemHandlerHelper.insertItem(pusher, left, false);
        }
        if (!left.isEmpty()) {
            door.spill(left);
        }
    }

    /** A fluid a store promised and then refused: into the pusher, or said in the log, since a fluid has no floor. */
    private static void giveBack(PadFace door, FluidStack left) {
        IFluidHandler pusher = door.targetFluids();
        int back = pusher == null ? 0 : pusher.fill(left.copy(), IFluidHandler.FluidAction.EXECUTE);
        if (back < left.getAmount()) {
            UUID network = door.networkId();
            LOGGER.warn("A pattern's {} mB of {} were refused by the machine that promised them and by the block "
                            + "that pushed them, at the pad at {} on network {}; they are gone",
                    left.getAmount() - back, left.getHoverName().getString(), door.hostPos(), network);
        }
    }
}
