package dev.symo.actualgenerators.logistics;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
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
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A pattern pushed into a pad whole: every part of it to ONE machine, or nothing at all
 * (Symo's pick of 2026-12-13, {@code design/pads-and-ae2-patterns.md}). An AE2 pattern provider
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
 * planned slot by slot so they do not both count the same empty slot. A fluid part takes a tank
 * of its own, one that holds the fluid or an empty one a pipe may fill. Machines are tried in the order of the first door's spread: nearest first as
 * sorted, round robin and even split from the machine after the last one served (kept on the
 * doors, never saved), random from anywhere. A blocking pusher skips a machine whose receivers'
 * blocks still hold an input of any of its patterns, which is how AE2 reads its own switch.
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
    }

    /** One way a part can go: a door, what it pushes on, and one receiver of that channel. */
    private record Route(PadFace door, PadFace receiver, PadChannel sending, PadChannel receiving, TransferKind kind) {
    }

    /** A block behind receiving pads, with every route that reaches it, in the order they were found. */
    private static final class Machine {
        private final GlobalPos at;
        private final List<Route> routes = new ArrayList<>();
        /** The highest priority among the pads that receive for it. */
        private int priority = Integer.MIN_VALUE;

        private Machine(GlobalPos at) {
            this.at = at;
        }

        private void add(Route route) {
            routes.add(route);
            priority = Math.max(priority, route.receiving.priority());
        }

        /** Whether a receiver's block still holds an input of one of the pusher's patterns. */
        private boolean busy(Busy busy) {
            Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
            for (Route route : routes) {
                IItemHandler items = route.receiver.targetItems();
                if (items != null && seen.add(items)) {
                    for (int slot = 0; slot < items.getSlots(); slot++) {
                        ItemStack held = items.getStackInSlot(slot);
                        if (!held.isEmpty() && busy.holds(held)) {
                            return true;
                        }
                    }
                }
                IFluidHandler fluids = route.receiver.targetFluids();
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
     * @return whether every part went, all into one machine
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
                            found.computeIfAbsent(at, Machine::new)
                                    .add(new Route(door, receiver, sending, receiver.link(channel, kind), kind));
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
                Plan plan = Plan.of(machine, items, fluids);
                if (plan != null) {
                    plan.carryOut();
                    for (PadFace door : doors) {
                        door.lastServed = machine.at;
                    }
                    return true;
                }
            }
        }
        return false;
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
        return level == null || !level.isLoaded(at) ? null : GlobalPos.of(level.dimension(), machineAt(level, at));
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

    // ------------------------------------------------------------------ fitting a pattern into one machine

    /** Every part of a pattern on a route of one machine, the item parts down to the slot. */
    private static final class Plan {
        private final List<ItemStack> items;
        private final List<FluidStack> fluids;
        /** Per part (items first, then fluids): the routes it may take, the one it took, its slots. */
        private final List<List<Route>> candidates = new ArrayList<>();
        private final Route[] chosen;
        private final int[][] slots;
        private final Map<Route, Integer> uses = new IdentityHashMap<>();
        /** What is planned into a store, by every handler a route reached it through. */
        private final Map<IItemHandler, SlotPlan> planned = new IdentityHashMap<>();
        private final Map<IFluidHandler, TankPlan> poured = new IdentityHashMap<>();
        private int tries;

        private Plan(List<ItemStack> items, List<FluidStack> fluids) {
            this.items = items;
            this.fluids = fluids;
            this.chosen = new Route[items.size() + fluids.size()];
            this.slots = new int[items.size()][];
        }

        /** The plan that puts the whole pattern into this machine, or null when it does not fit. */
        static @Nullable Plan of(Machine machine, List<ItemStack> items, List<FluidStack> fluids) {
            Plan plan = new Plan(items, fluids);
            for (ItemStack part : items) {
                List<Route> routes = new ArrayList<>();
                for (Route route : machine.routes) {
                    IItemHandler handler = route.kind == TransferKind.ITEM ? route.receiver.targetItems() : null;
                    if (handler != null && route.sending.allowsItem(part, false) && route.receiving.allowsItem(part, true)
                            && route.receiving.acceptableCount(part, handler) >= part.getCount()) {
                        routes.add(route);
                    }
                }
                plan.candidates.add(routes);
            }
            for (FluidStack part : fluids) {
                List<Route> routes = new ArrayList<>();
                for (Route route : machine.routes) {
                    IFluidHandler handler = route.kind == TransferKind.FLUID ? route.receiver.targetFluids() : null;
                    if (handler != null && route.sending.allowsFluid(part, false) && route.receiving.allowsFluid(part, true)
                            && route.receiving.acceptableAmount(part, handler) >= part.getAmount()) {
                        routes.add(route);
                    }
                }
                plan.candidates.add(routes);
            }
            Integer[] order = new Integer[plan.chosen.length];
            for (int part = 0; part < order.length; part++) {
                if (plan.candidates.get(part).isEmpty()) {
                    return null;
                }
                order[part] = part;
            }
            // the part with the fewest ways to go is placed first
            Arrays.sort(order, (left, right) ->
                    Integer.compare(plan.candidates.get(left).size(), plan.candidates.get(right).size()));
            return plan.place(order, 0) ? plan : null;
        }

        private boolean place(Integer[] order, int index) {
            if (index == order.length) {
                return true;
            }
            int part = order[index];
            // a route no other part took yet first: two parts on one face is the case that can still go wrong
            for (int pass = 0; pass < 2; pass++) {
                for (Route route : candidates.get(part)) {
                    boolean used = uses.getOrDefault(route, 0) > 0;
                    if (used != (pass == 1)) {
                        continue;
                    }
                    if (++tries > TRIES_A_MACHINE) {
                        return false;
                    }
                    if (!put(part, route)) {
                        continue;
                    }
                    uses.merge(route, 1, Integer::sum);
                    chosen[part] = route;
                    if (place(order, index + 1)) {
                        return true;
                    }
                    chosen[part] = null;
                    uses.merge(route, -1, Integer::sum);
                    take(part, route);
                    if (tries > TRIES_A_MACHINE) {
                        return false;
                    }
                }
            }
            return false;
        }

        /** Plans a part onto a route; false, with nothing planned, when the whole of it does not fit. */
        private boolean put(int part, Route route) {
            if (part < items.size()) {
                IItemHandler handler = route.receiver.targetItems();
                if (handler == null) {
                    return false;
                }
                int[] took = slotsBehind(route.receiver, handler).put(handler, items.get(part));
                slots[part] = took;
                return took != null;
            }
            FluidStack fluid = fluids.get(part - items.size());
            IFluidHandler handler = route.receiver.targetFluids();
            if (handler == null) {
                return false;
            }
            if (handler.fill(fluid.copy(), IFluidHandler.FluidAction.SIMULATE) < fluid.getAmount()) {
                return false;
            }
            List<FluidStack> here = tanksBehind(route.receiver, handler).fluids;
            here.add(fluid);
            if (here.size() > 1 && !eachHasATank(route.receiver, handler, here)) {
                here.removeLast();
                return false;
            }
            return true;
        }

        private void take(int part, Route route) {
            if (part < items.size()) {
                IItemHandler handler = route.receiver.targetItems();
                SlotPlan plan = handler == null ? null : planned.get(handler);
                if (plan != null && slots[part] != null) {
                    plan.take(slots[part]);
                }
                slots[part] = null;
                return;
            }
            IFluidHandler handler = route.receiver.targetFluids();
            TankPlan here = handler == null ? null : poured.get(handler);
            if (here != null) {
                FluidStack fluid = fluids.get(part - items.size());
                here.fluids.removeIf(other -> other == fluid);
            }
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
            SlotPlan plan = planned.get(handler);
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
                planned.put(handler, plan);
            }
            return plan;
        }

        /** As {@link #slotsBehind}, for a store's tanks. */
        private TankPlan tanksBehind(PadFace receiver, IFluidHandler handler) {
            TankPlan plan = poured.get(handler);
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
                poured.put(handler, plan);
            }
            return plan;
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
            for (int part = 0; part < items.size(); part++) {
                Route route = chosen[part];
                ItemStack whole = items.get(part);
                IItemHandler handler = route.receiver.targetItems();
                ItemStack left = ItemStack.EMPTY;
                if (handler == null) {
                    left = whole.copy();
                } else {
                    for (int slot = 0; slot < slots[part].length; slot++) {
                        if (slots[part][slot] > 0) {
                            ItemStack refused = handler.insertItem(slot, whole.copyWithCount(slots[part][slot]), false);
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
                if (!left.isEmpty()) {
                    giveBack(route.door, left);
                }
            }
            for (int part = 0; part < fluids.size(); part++) {
                Route route = chosen[items.size() + part];
                FluidStack whole = fluids.get(part);
                IFluidHandler handler = route.receiver.targetFluids();
                int filled = handler == null ? 0 : handler.fill(whole.copy(), IFluidHandler.FluidAction.EXECUTE);
                if (filled < whole.getAmount()) {
                    giveBack(route.door, whole.copyWithAmount(whole.getAmount() - filled));
                }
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
        int[] seated = new int[tanks];
        Arrays.fill(seated, -1);
        for (int fluid = 0; fluid < takes.length; fluid++) {
            if (!seat(fluid, takes, seated, new boolean[tanks])) {
                return false;
            }
        }
        return true;
    }

    /** Finds a fluid a tank, moving the fluids already seated on where one of them has another tank to go to. */
    private static boolean seat(int fluid, boolean[][] takes, int[] seated, boolean[] tried) {
        for (int tank = 0; tank < seated.length; tank++) {
            if (!takes[fluid][tank] || tried[tank]) {
                continue;
            }
            tried[tank] = true;
            if (seated[tank] < 0 || seat(seated[tank], takes, seated, tried)) {
                seated[tank] = fluid;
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

        /** @return how many went into each slot, or null, with nothing planned, when the whole does not fit */
        private int @Nullable [] put(IItemHandler handler, ItemStack stack) {
            int slots = Math.min(item.length, handler.getSlots());
            int[] took = new int[item.length];
            int remaining = stack.getCount();
            // the slots already holding the item first, so the plan tops up as a push does
            for (int pass = 0; pass < 2 && remaining > 0; pass++) {
                for (int slot = 0; slot < slots && remaining > 0; slot++) {
                    if (item[slot] != null && !ItemStack.isSameItemSameComponents(item[slot], stack)) {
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
            if (remaining > 0) {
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
