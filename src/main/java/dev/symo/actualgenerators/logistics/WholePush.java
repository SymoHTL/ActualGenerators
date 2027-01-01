package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.logistics.PatternPlan.Line;
import dev.symo.actualgenerators.logistics.PatternPlan.Route;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.StoreDoor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * A pattern pushed into a pad whole: every part of it to ONE machine, or over the many blocks of a
 * craft that has no machine, or nothing at all. Without it, an AE2 pattern provider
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
 * one that holds the fluid or an empty one a pipe may fill, and a chemical part the same. Machines are tried in the order of the
 * first door's spread: nearest first as sorted, round robin and even split from the machine after
 * the last one served (kept on the doors, never saved), random from anywhere. A blocking pusher skips a machine whose receivers'
 * blocks still hold an input of any of its patterns, which is how AE2 reads its own switch.
 *
 * <p>A setup is a craft laid out over many blocks: a core with pedestals or injectors round it, or
 * the hatches of a multiblock whose mod is not known. No mod is asked for one and none is named
 * here, so that it works for every mod's setup and not only for the ones it was tested with.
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
 * nearest to that one. Nothing here holds the next craft back while one is running: that is not a pad's
 * decision. AE2 has the switches for it, and its blocking mode is asked for the setup as for a machine.
 *
 * <p>Free like every push. What a store promised and then would not take goes back into the
 * pusher, and onto the floor at the door when the pusher will not have it either; a fluid or a
 * chemical the pusher refuses is logged, since there is nowhere to put it. Gates {@code PatternPushTests}
 * and, among AE2 and Mekanism themselves, {@code CompatTests.anAe2JobOfFourAlloysGoesOne
 * PatternEachToFourInfusersWithTwoPadsEach}.
 */
public final class WholePush {
    /** The other mods whose machines are known, each added once while the mods load. */
    private static final List<ForeignMachines> FOREIGN = new CopyOnWriteArrayList<>();
    /** The blocks of other mods that hand a pad whole patterns and look for slots and tanks at it as well, each added once while the mods load. */
    private static final List<Predicate<BlockEntity>> HAND_OVER_WHOLE = new CopyOnWriteArrayList<>();

    private WholePush() {
    }

    /** Has every later push ask this mod about its machines too. */
    public static void ask(ForeignMachines machines) {
        FOREIGN.add(machines);
    }

    /** Has a pad show these blocks no slots and no tanks: they push whole patterns through {@link PadFace#planWhole}. */
    public static void handsOverWhole(Predicate<BlockEntity> pusher) {
        HAND_OVER_WHOLE.add(pusher);
    }

    static boolean handsOverWhole(@Nullable Level level, BlockPos pusher) {
        BlockEntity block = HAND_OVER_WHOLE.isEmpty() || level == null ? null : LiveChunks.entityAt(level, pusher, BlockEntity.class);
        return block != null && HAND_OVER_WHOLE.stream().anyMatch(each -> each.test(block));
    }

    /** What a blocking pusher counts as a machine still busy with: an input of any of its patterns. */
    public interface Busy {
        boolean holds(ItemStack stack);

        boolean holds(FluidStack fluid);

        /** Of a chemical, by its id: a pusher that knows none waits for none. */
        default boolean holds(ResourceLocation chemical) {
            return false;
        }

        /** Whether it may wait for anything of this kind: of a pusher whose patterns bring no fluid no tank is looked into. */
        default boolean waitsFor(TransferKind kind) {
            return true;
        }

        /** Whether a whole system holds one: asked of the system as it is now, where the pusher can name what it looks for. */
        default boolean isIn(SystemStore system) {
            return system.listed().items().stream().anyMatch(item -> holds(item) && system.held(item) > 0)
                    || system.listed().fluids().stream().anyMatch(fluid -> holds(fluid) && system.held(fluid) > 0)
                    || system.listed().chemicals().stream().anyMatch(chemical -> holds(chemical) && system.heldOfChemical(chemical) > 0);
        }
    }

    /**
     * What the pushes of one pusher have found out within a tick, for the next one in the same tick. An autocrafter with a big job tries
     * dozens of patterns in one, and each of them walked the network and looked into every machine: with 250 machines up to 99 ms a tick
     * (2026-12-31). The network hands it out and has another as soon as the tick is over or a pad changes ({@link LinkNetworkManager#roundOf}).
     *
     * <p>Of a machine only a no is kept, that it is busy or has no room for a pattern: nothing but these pushes changes it meanwhile, and they
     * fill it. One that said yes is asked again. That is so for AE2, which hands over all of a tick at its end. The Autocrafters of Refined
     * Storage take turns with the machines within a tick, so each of their pushes stands {@link #alone()}.
     */
    public static final class Round {
        private final long changes;
        private final Map<Asked, Reached> reached = new HashMap<>();
        private final Set<Object> refused = new HashSet<>();
        /** By what a pattern brings, the machines that had no room for it. */
        private final Map<Object, Set<Machine>> hadNoRoom = new HashMap<>();
        private @Nullable Busy busy;

        Round(long changes) {
            this.changes = changes;
        }

        /** For a push by itself. */
        public static Round alone() {
            return new Round(0);
        }

        boolean isOf(long changes) {
            return this.changes == changes;
        }

        /** Whether these very things had no place anywhere a moment ago: a pusher asks at every pad on it, and all of them are one door. */
        public boolean hasRefused(Object what) {
            return refused.contains(what);
        }

        public void refuse(Object what) {
            refused.add(what);
        }

        /** What the pusher counts as busy, read from its patterns once. */
        public Busy busy(Supplier<Busy> read) {
            if (busy == null) {
                busy = read.get();
            }
            return busy;
        }

        private Set<Machine> hadNoRoomFor(Object what) {
            return hadNoRoom.computeIfAbsent(what, pattern -> new HashSet<>());
        }

        /** The machines behind these doors, those of the highest priority first. */
        private Reached reached(LinkNetworkManager manager, List<PadFace> doors, PatternParts parts, @Nullable Busy busy) {
            int kinds = 0;
            int waitedFor = 0;
            for (TransferKind kind : PatternParts.KINDS) {
                if (parts.has(kind)) {
                    kinds |= 1 << kind.ordinal();
                } else if (busy != null && busy.waitsFor(kind)) {
                    waitedFor |= 1 << kind.ordinal();
                }
            }
            return reached.computeIfAbsent(new Asked(doors, kinds, waitedFor), asked -> {
                Reached found = WholePush.reached(manager, doors, parts::has);
                // Priority is the rule under every spread: the machines of the highest priority take
                // their turns among themselves, and one of a lower priority gets a pattern only while
                // every machine above it is busy or has no room for it.
                found.machines.sort(Comparator.comparingInt((Machine machine) -> machine.priority).reversed());
                if (asked.waitedFor != 0) {
                    found.looksInto(WholePush.reached(manager, doors, kind -> (asked.waitedFor & 1 << kind.ordinal()) != 0).machines);
                }
                return found;
            });
        }
    }

    /** Doors in the order they are asked, the kinds of thing a pattern has, one bit a kind, and the others its pusher waits for. */
    private record Asked(List<PadFace> doors, int kinds, int waitedFor) {
    }

    /** A block behind receiving pads, with every route that reaches it, in the order they were found. */
    private static final class Machine {
        private final GlobalPos at;
        private final List<Route> routes = new ArrayList<>();
        /** The ways into it for what the pattern does not bring and its pusher waits for: a fluid hatch, of a pattern of items. */
        private final List<Route> beside = new ArrayList<>();
        private @Nullable List<Route> inOrder;
        private @Nullable Boolean known;
        /** The highest priority among the pads that receive for it. */
        private int priority = Integer.MIN_VALUE;
        /** Whether it said so in this {@link Round}. */
        private boolean foundBusy;

        private Machine(GlobalPos at) {
            this.at = at;
        }

        /** {@link WholePush#isKnown}: it is never one block of a setup. Asked only where there may be one. */
        private boolean known() {
            if (known == null) {
                PadFace receiver = routes.getFirst().receiver();
                known = isKnown(receiver.level(), receiver.targetPos());
            }
            return known;
        }

        private boolean isOn(Line line) {
            return routes.stream().anyMatch(route -> route.line().equals(line));
        }

        /**
         * Whether it could hold some of every part, the amounts aside: then it is a machine for this
         * pattern, busy or too small, and no block of a setup. A pattern of one item alone says
         * nothing by that; there a block that holds no two of it is a stand and not a machine.
         */
        private boolean takesSomeOfEverything(PatternParts pattern) {
            return PatternPlan.of(inOrder().stream().filter(route -> !keepsLessThanTheOnly(route, pattern)).toList(),
                    pattern.oneOfEachItem(), PatternPlan.Fit.SOME) != null;
        }

        /**
         * Whether the pattern is of one single thing and the pad's Keep, or its filter's for that thing,
         * lets the block have only a part of it: the player wants it spread.
         */
        private static boolean keepsLessThanTheOnly(Route route, PatternParts pattern) {
            int only = pattern.amountOfTheOnly();
            int keep = only == 0 ? 0 : route.receiving().keepUnder(PatternPlan.ruleOf(route.receiving(), pattern, 0, PadAction.IN), PadAction.IN);
            return keep > 0 && keep < only;
        }

        /**
         * The same of a block that holds something, which a simulated insert says nothing about: by
         * what its slots and tanks are for. A block that calls every slot good for everything counts
         * as a machine by its number of slots, and the pattern waits for it.
         */
        private boolean mayTakeSomeOfEverythingOnceEmpty(PatternParts pattern) {
            PatternParts parts = pattern.oneOfEachItem();
            boolean twoOfOne = !parts.items().isEmpty() && parts.item(0).getCount() > 1;
            if (twoOfOne) {
                // two parts, and a slot that holds two is a place for both
                parts = new PatternParts(List.of(parts.item(0), parts.item(0)), List.of(), List.of());
            }
            PatternPlan stores = new PatternPlan(parts, PatternPlan.Fit.SOME);
            Map<Object, boolean[][]> takes = new IdentityHashMap<>();
            for (Route route : routes) {
                if (!keepsLessThanTheOnly(route, pattern)) {
                    markPlaces(route, parts, twoOfOne ? 2 : 1, stores, takes);
                }
            }
            List<boolean[]> places = takes.values().stream().flatMap(Arrays::stream).toList();
            boolean[][] byPart = new boolean[parts.size()][places.size()];
            for (int part = 0; part < byPart.length; part++) {
                for (int place = 0; place < places.size(); place++) {
                    byPart[part][place] = places.get(place)[part];
                }
            }
            return PatternPlan.eachHasASeat(byPart, places.size());
        }

        /** Marks for every slot or tank of the store behind a route which parts it is for, {@code takes[place][part]}, whatever is in it. */
        private static void markPlaces(Route route, PatternParts parts, int placesASlot, PatternPlan stores, Map<Object, boolean[][]> takes) {
            switch (route.kind()) {
                case ITEM -> {
                    IItemHandler slots = route.receiver().targetItemsForAPattern();
                    if (slots instanceof StoreDoor.Items door) {
                        markAStore(route, parts, takes, stores.slotsBehind(route.receiver(), slots), door.placesFor(parts.items()), part -> door.isFor(parts.item(part)));
                    } else if (slots != null) {
                        mark(route, parts, takes, stores.slotsBehind(route.receiver(), slots), slots.getSlots() * placesASlot, part -> {
                            ItemStack item = parts.item(part);
                            FilterRule rule = LinkTransfer.at(slots, route.receiving().itemRule(item, PadAction.IN));
                            return place -> {
                                int slot = place / placesASlot;
                                return rule.slot(slot) && slots.isItemValid(slot, item)
                                        && place % placesASlot < Math.min(slots.getSlotLimit(slot), item.getMaxStackSize());
                            };
                        });
                    }
                }
                case FLUID -> {
                    IFluidHandler tanks = route.receiver().targetFluidsForAPattern();
                    if (tanks instanceof StoreDoor.Fluids door) {
                        markAStore(route, parts, takes, stores.tanksBehind(route.receiver(), tanks), door.placesFor(parts.fluids()), part -> door.isFor(parts.fluid(part)));
                    } else if (tanks != null) {
                        mark(route, parts, takes, stores.tanksBehind(route.receiver(), tanks), tanks.getTanks(),
                                part -> tank -> tanks.isFluidValid(tank, parts.fluid(part)));
                    }
                }
                case CHEMICAL -> {
                    ChemicalStore tanks = route.receiver().targetChemicalsForAPattern();
                    if (tanks != null) {
                        mark(route, parts, takes, stores.tanksBehind(route.receiver(), tanks), tanks.tanks(),
                                part -> tank -> tanks.isFor(tank, parts.chemical(part).chemical()));
                    }
                }
                default -> {
                }
            }
        }

        /**
         * The same for a store of ours. What it shows is about what is in it now: one with other things in every Crate has no
         * place for a new one, and would have it once empty. So it says itself how many of the parts it has a place for.
         */
        private static void markAStore(Route route, PatternParts parts, Map<Object, boolean[][]> takes, Object store, int places, IntPredicate isFor) {
            mark(route, parts, takes, store, places, part -> {
                boolean goes = isFor.test(part);
                return place -> goes;
            });
        }

        private static void mark(Route route, PatternParts parts, Map<Object, boolean[][]> takes, Object store, int places,
                                 IntFunction<IntPredicate> isFor) {
            boolean[][] ofStore = takes.computeIfAbsent(store, key -> new boolean[places][parts.size()]);
            for (int part = 0; part < parts.size(); part++) {
                if (route.lets(parts, part)) {
                    IntPredicate takesIt = isFor.apply(part);
                    for (int place = 0; place < places; place++) {
                        ofStore[place][part] |= takesIt.test(place);
                    }
                }
            }
        }

        /** Its routes, the receiver of the highest priority first, and at one priority the structure's own block before its ports. */
        private List<Route> inOrder() {
            if (inOrder == null) {
                inOrder = new ArrayList<>(routes);
                inOrder.sort(Comparator.comparingInt((Route route) -> route.receiving().priority()).reversed()
                        .thenComparing(route -> !isItsOwnBlock(route)));
            }
            return inOrder;
        }

        private boolean isItsOwnBlock(Route route) {
            return route.receiver().targetPos().equals(at.pos());
        }

        /** Whether every block behind its receivers is empty: of items, and of the other kinds of thing the pattern has. */
        private boolean isEmpty(PatternParts pattern) {
            for (Route route : routes) {
                if (holds(route.receiver().targetItemsForAPattern(), held -> true)
                        || pattern.has(TransferKind.FLUID) && holds(route.receiver().targetFluidsForAPattern(), held -> true)
                        || pattern.has(TransferKind.CHEMICAL) && holds(route.receiver().targetChemicalsForAPattern(), held -> true)) {
                    return false;
                }
            }
            return true;
        }

        private static boolean holds(@Nullable IItemHandler store, Predicate<ItemStack> wanted) {
            for (int slot = 0; store != null && slot < store.getSlots(); slot++) {
                ItemStack held = store.getStackInSlot(slot);
                if (!held.isEmpty() && wanted.test(held)) {
                    return true;
                }
            }
            return false;
        }

        private static boolean holds(@Nullable IFluidHandler store, Predicate<FluidStack> wanted) {
            for (int tank = 0; store != null && tank < store.getTanks(); tank++) {
                FluidStack held = store.getFluidInTank(tank);
                if (!held.isEmpty() && wanted.test(held)) {
                    return true;
                }
            }
            return false;
        }

        private static boolean holds(@Nullable ChemicalStore store, Predicate<ResourceLocation> wanted) {
            for (int tank = 0; store != null && tank < store.tanks(); tank++) {
                ResourceLocation held = store.chemicalIn(tank);
                if (held != null && wanted.test(held)) {
                    return true;
                }
            }
            return false;
        }

        private void add(Route route) {
            routes.add(route);
            priority = Math.max(priority, route.receiving().priority());
        }

        /** {@link #busy}, for the pushes of one round: one that was busy still is. */
        private boolean isBusy(Busy busy) {
            foundBusy = foundBusy || busy(busy);
            return foundBusy;
        }

        /**
         * Whether a receiver's block still holds an input of one of the pusher's patterns, be it one the pattern in hand does not bring:
         * the fluid of the last one lies in a hatch that no item goes through.
         */
        private boolean busy(Busy busy) {
            // One object may be a block's slots and its tanks at once, and is asked for each of them.
            Set<Object> systems = byIdentity();
            Set<Object> slots = byIdentity();
            Set<Object> tanks = byIdentity();
            Set<Object> flasks = byIdentity();
            boolean forItems = busy.waitsFor(TransferKind.ITEM);
            boolean forFluids = busy.waitsFor(TransferKind.FLUID);
            boolean forChemicals = busy.waitsFor(TransferKind.CHEMICAL);
            for (Route route : beside.isEmpty() ? routes : Stream.concat(routes.stream(), beside.stream()).toList()) {
                SystemStore system = route.receiver().targetSystem();
                if (system != null) {
                    if (systems.add(system.identity()) && busy.isIn(system)) {
                        return true;
                    }
                    continue;
                }
                IItemHandler items = forItems ? route.receiver().targetItemsForAPattern() : null;
                IFluidHandler fluids = forFluids ? route.receiver().targetFluidsForAPattern() : null;
                ChemicalStore chemicals = forChemicals ? route.receiver().targetChemicalsForAPattern() : null;
                if (items != null && slots.add(items) && holds(items, busy::holds)
                        || fluids != null && tanks.add(fluids) && holds(fluids, busy::holds)
                        || chemicals != null && flasks.add(chemicals.handler()) && holds(chemicals, busy::holds)) {
                    return true;
                }
            }
            return false;
        }

        /** Small at first: nearly every machine has one store or two, and hundreds of them are asked a tick. */
        private static Set<Object> byIdentity() {
            return Collections.newSetFromMap(new IdentityHashMap<>(2));
        }
    }

    /**
     * The machines behind the pads that receive what the doors push of these kinds, and the spread of the first door that has any.
     *
     * @param others blocks that get nothing of the pattern and may hold what its pusher waits for: the basin of an altar, of a pattern of items
     */
    private record Reached(List<Machine> machines, List<Machine> others, @Nullable Distribution spread) {
        /** Has each of these looked into for what the pusher waits for: as more ways into a machine that is here, or as one of the others. */
        private void looksInto(List<Machine> holders) {
            Map<GlobalPos, Machine> here = new HashMap<>();
            machines.forEach(machine -> here.put(machine.at, machine));
            for (Machine holder : holders) {
                Machine machine = here.get(holder.at);
                if (machine == null) {
                    others.add(holder);
                } else {
                    machine.beside.addAll(holder.routes);
                }
            }
        }
    }

    private static Reached reached(LinkNetworkManager manager, List<PadFace> doors, Predicate<TransferKind> kinds) {
        Map<GlobalPos, Machine> found = new LinkedHashMap<>();
        Distribution spread = null;
        for (PadFace door : doors) {
            for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
                for (TransferKind kind : PatternParts.KINDS) {
                    if (!kinds.test(kind)) {
                        continue;
                    }
                    PadChannel sending = door.linkIfSet(channel, kind);
                    if (!door.pushesOn(sending)) {
                        continue;
                    }
                    List<PadFace> receivers = manager.receiversFor(door, channel, kind, true);
                    if (receivers.isEmpty()) {
                        continue;
                    }
                    if (spread == null) {
                        spread = sending.distribution(PadAction.PUSH);
                    }
                    for (PadFace receiver : receivers) {
                        GlobalPos at = machineOf(receiver);
                        if (at != null) {
                            found.computeIfAbsent(at, Machine::new)
                                    .add(new Route(door, receiver, sending, receiver.link(channel, kind), kind,
                                            new Line(door.networkId(), channel)));
                        }
                    }
                }
            }
        }
        return new Reached(new ArrayList<>(found.values()), new ArrayList<>(), spread);
    }

    /**
     * Where what the doors push could go, with a pad that feeds it, for whoever wants to know what stands there: also behind a Push
     * that is paused or waits for redstone, which is still where it leads.
     */
    static Map<GlobalPos, PadFace> behind(LinkNetworkManager manager, List<PadFace> doors) {
        Map<GlobalPos, PadFace> found = new LinkedHashMap<>();
        for (PadFace door : doors) {
            for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
                for (TransferKind kind : PatternParts.KINDS) {
                    PadChannel sending = door.linkIfSet(channel, kind);
                    if (sending != null && sending.pushEnabled()) {
                        for (PadFace receiver : manager.receiversFor(door, channel, kind, true)) {
                            GlobalPos at = machineOf(receiver);
                            if (at != null) {
                                found.putIfAbsent(at, receiver);
                            }
                        }
                    }
                }
            }
        }
        return found;
    }

    /** The machines behind the doors of a pusher as they were when it was asked, for one that wants to know every tick whether one is free. */
    public static final class Machines {
        static final Machines NONE = new Machines(List.of());
        private final List<Machine> behind;

        private Machines(List<Machine> behind) {
            this.behind = behind;
        }

        /** Whether one of them is not busy now, or there is none at all. */
        public boolean oneIsNot(Busy busy) {
            return behind.isEmpty() || behind.stream().anyMatch(machine -> !machine.busy(busy));
        }
    }

    static Machines machines(LinkNetworkManager manager, List<PadFace> doors) {
        return new Machines(reached(manager, doors, kind -> true).machines);
    }

    /**
     * Plans how the pattern goes through the doors, the asked one first.
     *
     * @param what what it is made of, as the pusher tells one pattern of a round from another
     * @return what pushes every part, all into one machine or, where no block is a machine for the
     *     pattern, all over the blocks of one setup; null where it does not fit whole
     */
    static @Nullable Runnable plan(LinkNetworkManager manager, List<PadFace> doors, PatternParts parts, Object what, @Nullable Busy busy, Round round) {
        Reached reached = round.reached(manager, doors, parts, busy);
        List<Machine> machines = reached.machines;
        if (machines.isEmpty()) {
            return null;
        }
        Set<Machine> hadNoRoom = round.hadNoRoomFor(what);
        for (int from = 0, to; from < machines.size(); from = to) {
            to = from + 1;
            while (to < machines.size() && machines.get(to).priority == machines.get(from).priority) {
                to++;
            }
            List<Machine> run = machines.subList(from, to);
            int start = startAt(doors.getFirst(), reached.spread, run);
            for (int step = 0; step < run.size(); step++) {
                int index = start + step;
                Machine machine = run.get(index >= run.size() ? index - run.size() : index);
                if (busy != null && machine.isBusy(busy) || hadNoRoom.contains(machine)) {
                    continue;
                }
                PatternPlan plan = PatternPlan.of(machine.inOrder(), parts, PatternPlan.Fit.WHOLE);
                if (plan != null) {
                    return () -> {
                        plan.carryOut();
                        for (PadFace door : doors) {
                            door.lastServed = machine.at;
                        }
                    };
                }
                hadNoRoom.add(machine);
            }
        }
        return planASetup(reached, parts, busy);
    }

    // ------------------------------------------------------------------ a setup of many blocks

    /**
     * No machine takes the pattern whole. The blocks of a channel may take it together, the channels
     * in the order of their highest priority. A block that holds something and could be the machine
     * the pattern waits for makes it wait, on whatever channel it is. A core on a channel of its own
     * is one setup with the blocks on the others, or the pattern waits.
     */
    private static @Nullable Runnable planASetup(Reached reached, PatternParts parts, @Nullable Busy busy) {
        List<Machine> machines = reached.machines;
        if (machines.stream().anyMatch(machine -> !machine.isEmpty(parts) && machine.mayTakeSomeOfEverythingOnceEmpty(parts))) {
            return null;
        }
        Set<Line> lines = new LinkedHashSet<>();
        machines.forEach(machine -> machine.routes.forEach(route -> lines.add(route.line())));
        if (isACoreByItself(machines, lines, parts)) {
            return takesTogether(reached, null, parts, busy);
        }
        for (Line line : lines) {
            Runnable push = takesTogether(reached, line, parts, busy);
            if (push != null) {
                return push;
            }
        }
        return null;
    }

    /** The blocks of a channel that may be of a setup, the highest priority first, as the machines are sorted. */
    private static List<Machine> blocksOn(List<Machine> machines, Line line) {
        return machines.stream().filter(machine -> machine.isOn(line) && !machine.known()).toList();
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
    private static boolean isACoreByItself(List<Machine> machines, Set<Line> lines, PatternParts parts) {
        Machine first = machines.getFirst();
        return machines.size() > 1 && first.priority > machines.get(1).priority
                && first.routes.stream().noneMatch(route -> machines.stream().anyMatch(other -> other != first && other.isOn(route.line())))
                && lines.stream().anyMatch(line -> blocksOn(machines, line).size() > 1)
                && lines.stream().noneMatch(line -> hasACore(machines, line))
                && !first.known() && !first.takesSomeOfEverything(parts);
    }

    /**
     * How the pattern spreads over the blocks of a channel, or of all of them, if those are one setup and
     * it fits. A blocking pusher waits while any of them holds an input of its patterns, and while a block beside them does that gets
     * nothing of this one.
     */
    private static @Nullable Runnable takesTogether(Reached reached, @Nullable Line line, PatternParts parts, @Nullable Busy busy) {
        List<Machine> there = reached.machines.stream().filter(machine -> line == null || machine.isOn(line)).toList();
        List<Machine> blocks = there.stream().filter(machine -> !machine.known()).toList();
        if (blocks.size() < 2 || there.stream().anyMatch(machine -> machine.takesSomeOfEverything(parts))
                || busy != null && (blocks.stream().anyMatch(block -> block.isBusy(busy))
                        || reached.others.stream().anyMatch(block -> (line == null || block.isOn(line)) && !block.known() && block.isBusy(busy)))) {
            return null;
        }
        List<Route> routes = blocks.stream().flatMap(block -> block.routes.stream()).filter(route -> line == null || route.line().equals(line)).toList();
        PatternPlan plan = PatternPlan.ofSetup(routes, blocks.getFirst().at, parts);
        return plan == null ? null : plan::carryOut;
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

    /** Whether the block is a machine of ours or a port of a mod we know, its structure standing or not: no block of a setup. */
    public static boolean isKnown(Level level, BlockPos at) {
        return level.getBlockEntity(at) instanceof MachineBlockEntity || FOREIGN.stream().anyMatch(foreign -> foreign.isPort(level, at));
    }

    /** The block whose store a pad's receiver shows: the one behind the pad, or the one that block hands on to. */
    static BlockPos storeBehind(PadFace receiver) {
        BlockPos at = receiver.targetPos();
        for (ForeignMachines foreign : FOREIGN) {
            BlockPos store = foreign.storeAt(receiver.level(), at);
            if (!store.equals(at)) {
                return store;
            }
        }
        return at;
    }

    /** Whether a pipe may fill this tank of the block behind a receiver, as far as a mod we know has a word in it. */
    static boolean fillsFromOutside(PadFace receiver, int tank) {
        return FOREIGN.stream().allMatch(foreign -> foreign.fillsFromOutside(receiver.level(), receiver.targetPos(), tank));
    }
}
