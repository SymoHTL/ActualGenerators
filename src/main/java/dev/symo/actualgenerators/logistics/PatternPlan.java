package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.StoreDoor;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToIntBiFunction;
import java.util.stream.IntStream;

/**
 * Every part of a pattern on a route of one machine, or of one setup, the item parts down to the slot: what
 * {@link WholePush} finds before anything moves, and then carries out. A part goes whole through one route where
 * one takes it, and else shared out over several.
 */
final class PatternPlan {
    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * How many part-to-route tries one machine gets before it counts as not taking the pattern.
     * A pattern has a handful of parts and a machine a handful of routes, so a fit is found in
     * a few dozen; the cap is for a machine with many pads on one face and a pattern none of
     * them can place, which would otherwise try every assignment there is.
     */
    static final int TRIES_A_MACHINE = 512;

    /** One way a part can go: a door, what it pushes on, and one receiver of that channel. */
    record Route(PadFace door, PadFace receiver, PadChannel sending, PadChannel receiving, TransferKind kind, Line line) {
        /** Whether this part goes this way: a route of its kind that both filters let it through. */
        boolean lets(PatternParts parts, int part) {
            return parts.kindOf(part) == kind && ruleOf(sending, parts, part, PadAction.PUSH).passes()
                    && ruleOf(receiving, parts, part, PadAction.IN).passes();
        }
    }

    /** A channel of a network. What hangs on one is one setup, when no block there is a machine for the pattern. */
    record Line(@Nullable UUID network, int channel) {
    }

    /** How a pattern is to lie. */
    enum Fit {
        /** All of it. */
        WHOLE,
        /** Every item, and of every fluid and chemical whatever goes: could this hold the pattern if there were less of it? */
        SOME
    }

    /** A route a part may take, how much of it the receiver's Keep lets in, and what its Filter says of the part, of an item. */
    private record Way(Route route, int room, FilterRule rule) {
    }

    /** What goes of a part through one route: the whole of it, nearly always. An item's by its slots, a fluid's or a chemical's by its store's tanks. */
    private record Piece(Route route, int amount, @Nullable SlotPlan inSlots, int @Nullable [] slots, @Nullable TankPlan inTanks) {
        /** Whether it lies where the other one does, the pad it came through aside. */
        private boolean liesLike(Piece other) {
            return amount == other.amount && inSlots == other.inSlots && inTanks == other.inTanks && Arrays.equals(slots, other.slots);
        }
    }

    private final PatternParts parts;
    /** Per part: the routes it may take, and what goes through which. */
    private final List<List<Way>> candidates = new ArrayList<>();
    private final List<List<Piece>> chosen = new ArrayList<>();
    private final Map<Route, Integer> uses = new IdentityHashMap<>();
    /** By route, the first of those that are the same way for every part of the pattern. */
    private final Map<Route, Route> alike = new IdentityHashMap<>();
    /** What is planned into a store, by every handler a route reached it through, for each kind of thing. */
    private final Map<Object, SlotPlan> slots = new IdentityHashMap<>();
    private final Map<Object, TankPlan> fluidTanks = new IdentityHashMap<>();
    private final Map<Object, TankPlan> chemicalTanks = new IdentityHashMap<>();
    private final Fit fit;
    private int tries;

    PatternPlan(PatternParts parts, Fit fit) {
        this.parts = parts;
        this.fit = fit;
        for (int part = 0; part < parts.size(); part++) {
            chosen.add(new ArrayList<>());
        }
    }

    /** What a pad's filter says about a part of a pattern. */
    static FilterRule ruleOf(PadChannel pad, PatternParts parts, int part, PadAction action) {
        return switch (parts.kindOf(part)) {
            case ITEM -> pad.itemRule(parts.item(part), action);
            case FLUID -> pad.fluidRule(parts.fluid(part), action);
            default -> pad.chemicalRule(parts.chemical(part).chemical(), action);
        };
    }

    // ------------------------------------------------------------------ finding a place for every part

    /** The plan that puts the pattern through these routes, or null when it does not fit. */
    static @Nullable PatternPlan of(List<Route> routes, PatternParts parts, Fit fit) {
        return of(routes, parts, fit, false);
    }

    /**
     * The plan that spreads the pattern over the blocks of a setup, or null: the highest priority
     * first, and at one priority the block nearest to {@code core}, which the first part goes to.
     */
    static @Nullable PatternPlan ofSetup(List<Route> routes, GlobalPos core, PatternParts parts) {
        List<Route> sorted = new ArrayList<>(routes);
        sorted.sort(Comparator.comparingInt((Route route) -> route.receiving.priority()).reversed()
                .thenComparingDouble(route -> route.receiver.level().dimension() == core.dimension()
                        ? route.receiver.targetPos().distSqr(core.pos()) : Double.MAX_VALUE));
        return of(sorted, parts, Fit.WHOLE, true);
    }

    /** With {@code coreFirst} the pattern's first part is seated before all others, so none of them takes the first route from it. */
    private static @Nullable PatternPlan of(List<Route> routes, PatternParts parts, Fit fit, boolean coreFirst) {
        PatternPlan plan = new PatternPlan(parts, fit);
        Integer[] order = new Integer[parts.size()];
        for (int part = 0; part < order.length; part++) {
            List<Way> ways = new ArrayList<>();
            for (Route route : routes) {
                int room = route.lets(parts, part) ? roomFor(route, parts, part) : 0;
                if (room > 0) {
                    ways.add(new Way(route, room, route.kind != TransferKind.ITEM ? FilterRule.PASS
                            : LinkTransfer.at(route.receiver.targetItemsForAPattern(), route.receiving.itemRule(parts.item(part), PadAction.IN))));
                }
            }
            if (ways.isEmpty()) {
                return null;
            }
            plan.candidates.add(ways);
            order[part] = part;
        }
        // the part with the fewest ways to go is placed first, and of two with as many the one the pattern names first
        Arrays.sort(order, Comparator.comparingInt((Integer part) -> coreFirst && part == 0 ? 0 : plan.candidates.get(part).size()));
        return plan.place(order, 0) ? plan : null;
    }

    /** How much of a part the receiver's Keep lets into its block; nought for a block with no store for it. */
    private static int roomFor(Route route, PatternParts parts, int part) {
        switch (route.kind) {
            case ITEM -> {
                IItemHandler store = route.receiver.targetItemsForAPattern();
                return store == null ? 0 : route.receiving.acceptableCount(parts.item(part), store);
            }
            case FLUID -> {
                IFluidHandler store = route.receiver.targetFluidsForAPattern();
                return store == null ? 0 : route.receiving.acceptableAmount(parts.fluid(part), store);
            }
            case CHEMICAL -> {
                ChemicalStore store = route.receiver.targetChemicalsForAPattern();
                return store == null ? 0 : (int) Math.min(Integer.MAX_VALUE, route.receiving.acceptableAmount(parts.chemical(part).chemical(), store));
            }
            default -> {
                return 0;
            }
        }
    }

    private boolean place(Integer[] order, int index) {
        if (index == order.length) {
            return true;
        }
        int part = order[index];
        int whole = parts.amountOf(part);
        boolean all = fit != Fit.SOME || parts.kindOf(part) == TransferKind.ITEM;
        // Four pads on one machine are four ways to one and the same place, and what the others found with this part there, they find
        // again: as long as the four are alike for them too.
        List<Piece> layBefore = new ArrayList<>();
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
                if (isNew(part, layBefore) && place(order, index + 1)) {
                    return true;
                }
                takeBack(part);
                if (tries > TRIES_A_MACHINE) {
                    return false;
                }
            }
        }
        if (shareOut(part, whole) && isNew(part, layBefore) && place(order, index + 1)) {
            return true;
        }
        takeBack(part);
        return false;
    }

    /** Whether a part lies where it has not lain before with all others as they are. */
    private boolean isNew(int part, List<Piece> layBefore) {
        List<Piece> lies = chosen.get(part);
        if (lies.size() != 1) {
            return true;
        }
        Piece piece = lies.getFirst();
        return layBefore.stream().noneMatch(before -> piece.liesLike(before) && firstAlike(piece.route) == firstAlike(before.route))
                && layBefore.add(piece);
    }

    private Route firstAlike(Route route) {
        Route first = alike.get(route);
        if (first == null) {
            first = alike.values().stream().filter(other -> areAlike(route, other)).findFirst().orElse(route);
            alike.put(route, first);
        }
        return first;
    }

    /**
     * Whether two routes are the same way for every part. A part that is shared out goes through the routes no part took yet
     * first, so which of two pads another part came through decides how much of it goes, where a Keep or named slots tell them apart.
     */
    private boolean areAlike(Route one, Route other) {
        for (List<Way> ways : candidates) {
            Way way = wayOf(ways, one);
            Way too = wayOf(ways, other);
            if (way == null ? too != null : too == null || way.room != too.room || !way.rule.equals(too.rule)) {
                return false;
            }
        }
        return true;
    }

    private static @Nullable Way wayOf(List<Way> ways, Route route) {
        for (Way way : ways) {
            if (way.route == route) {
                return way;
            }
        }
        return null;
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

    /**
     * Plans this much of a part onto a route, or with {@code whole} unset as much of it as goes.
     *
     * @return how much was planned; 0, with nothing planned, when it does not fit
     */
    private int put(int part, Way way, int amount, boolean whole) {
        int asked = Math.min(amount, way.room);
        Piece piece = switch (way.route.kind) {
            case ITEM -> inSlots(parts.item(part), part, way, amount, whole);
            case FLUID -> inATank(parts.fluid(part), part, way.route, asked, whole ? amount : 1);
            default -> inATank(parts.chemical(part).chemical(), part, way.route, asked, whole ? amount : 1);
        };
        if (piece == null) {
            return 0;
        }
        chosen.get(part).add(piece);
        uses.merge(way.route, 1, Integer::sum);
        return piece.amount;
    }

    private @Nullable Piece inSlots(ItemStack item, int part, Way way, int amount, boolean whole) {
        IItemHandler store = way.route.receiver.targetItemsForAPattern();
        if (store == null) {
            return null;
        }
        SlotPlan here = slotsBehind(way.route.receiver, store);
        // Keep counts what stands in the block, so what another pad on it was promised comes off
        int asked = Math.min(amount, way.room - here.planned(item));
        int[] took = asked <= 0 ? null : store instanceof StoreDoor.Items door ? here.putInOneRoom(door, item, part, asked, whole, way.rule)
                : here.put(store, item, asked, whole, way.rule);
        return took == null ? null : new Piece(way.route, Arrays.stream(took).sum(), here, took, null);
    }

    private @Nullable Piece inATank(FluidStack fluid, int part, Route route, int asked, int least) {
        IFluidHandler store = route.receiver.targetFluidsForAPattern();
        int fits = store == null ? 0 : Math.min(asked, store.fill(fluid.copyWithAmount(asked), IFluidHandler.FluidAction.SIMULATE));
        if (fits >= least && store instanceof StoreDoor.Fluids door) {
            TankPlan here = tanksBehind(route.receiver, store);
            int beside = here.parts.containsKey(part) ? 0 : here.room.put(door::trial, fluid, part, fits, least);
            if (beside == 0) {
                return null;
            }
            here.parts.put(part, beside);
            return new Piece(route, beside, null, null, here);
        }
        return fits < least ? null : inATankOfItsOwn(tanksBehind(route.receiver, store), part, route, fits,
                new TanksFor() {
                    @Override
                    public boolean[] that(int each, int takeOfIt) {
                        return tanksThatTake(route.receiver, store, parts.fluid(each), takeOfIt);
                    }

                    @Override
                    public int runsInto(boolean[] some, int amount) {
                        return tanksItFills(store, some, amount);
                    }
                });
    }

    private @Nullable Piece inATank(ResourceLocation chemical, int part, Route route, int asked, int least) {
        ChemicalStore store = route.receiver.targetChemicalsForAPattern();
        int fits = store == null ? 0 : (int) Math.min(asked, store.insert(chemical, asked, true));
        return fits < least ? null : inATankOfItsOwn(tanksBehind(route.receiver, store), part, route, fits,
                (each, all) -> tanksThatTake(store, parts.chemical(each).chemical(), all));
    }

    /**
     * Plans a part into a store's tanks where everything planned there finds a tank of its own. A
     * simulated fill answers for one fluid alone: with one tank left, two fluids each fit, and
     * the second was refused once the first was in, half a pattern in the machine and the other
     * half back in the network. A block does not say which tank a fill would take, so the parts are
     * seated among those that take them.
     *
     * <p>A tank with room for only some of a part is no seat for it: a block may spread one fluid over two tanks, and
     * the first fluid's rest went into the tank the second was seated in. A part no tank has the room for takes as many
     * seats as it may need, the smallest rooms first, and keeps the others out of every one where nobody can say how many.
     *
     * @param tanksFor by part and by how much of it, the tanks that take it now
     */
    private @Nullable Piece inATankOfItsOwn(TankPlan here, int part, Route route, int amount, TanksFor tanksFor) {
        if (here.parts.containsKey(part)) {
            return null;
        }
        here.parts.put(part, amount);
        if (here.parts.size() > 1 && !eachHasATank(here, tanksFor)) {
            here.parts.remove(part);
            return null;
        }
        return new Piece(route, amount, null, null, here);
    }

    private interface TanksFor {
        boolean[] that(int part, int takeOfIt);

        /** Into how many of these tanks so much runs at the most, or 0 where the store does not say how much room each has. */
        default int runsInto(boolean[] some, int amount) {
            return 0;
        }
    }

    /** The smallest rooms first: whichever tanks the block fills, it needs no more of them. */
    private static int tanksItFills(IFluidHandler store, boolean[] some, int amount) {
        long[] rooms = IntStream.range(0, some.length).filter(tank -> some[tank])
                .mapToLong(tank -> store.getTankCapacity(tank) - (long) store.getFluidInTank(tank).getAmount()).sorted().toArray();
        long left = amount;
        for (int tank = 0; tank < rooms.length; tank++) {
            left -= rooms[tank];
            if (left <= 0) {
                return tank + 1;
            }
        }
        return 0;
    }

    private boolean eachHasATank(TankPlan here, TanksFor tanksFor) {
        if (fit == Fit.SOME) {
            return eachHasATankForSome(here, tanksFor);
        }
        List<boolean[]> seated = new ArrayList<>();
        boolean[] overrun = new boolean[here.places];
        boolean oneIsSpread = here.parts.entrySet().stream().anyMatch(part -> !isAny(tanksFor.that(part.getKey(), part.getValue())));
        for (Map.Entry<Integer, Integer> part : here.parts.entrySet()) {
            boolean[] whole = tanksFor.that(part.getKey(), part.getValue());
            if (isAny(whole) && !oneIsSpread) {
                seated.add(whole);
                continue;
            }
            boolean[] some = tanksFor.that(part.getKey(), 1);
            if (!isAny(some)) {
                // The block takes it and names no tank for it: nobody knows whose place it would take.
                return false;
            }
            int tanks = tanksFor.runsInto(some, part.getValue());
            if (tanks > 0 || isAny(whole)) {
                // Beside one that is spread each counts as spread: a block may put the first of it into a tank too small for it.
                for (int seat = 0; seat < Math.max(1, tanks); seat++) {
                    seated.add((tanks > 0 ? some : whole).clone());
                }
                continue;
            }
            for (int tank = 0; tank < some.length; tank++) {
                if (some[tank] && overrun[tank]) {
                    return false;
                }
                overrun[tank] |= some[tank];
            }
        }
        for (boolean[] takes : seated) {
            for (int tank = 0; tank < takes.length; tank++) {
                takes[tank] &= !overrun[tank];
            }
        }
        return eachHasASeat(seated.toArray(boolean[][]::new), here.places);
    }

    /**
     * The same with the amounts aside: a tank each is enough, and a part no tank is named for may lie in any of them. Such a block
     * is a machine the pattern waits for; as none it was one block of a setup, and two of them got half the pattern each.
     */
    private static boolean eachHasATankForSome(TankPlan here, TanksFor tanksFor) {
        boolean[][] takes = new boolean[here.parts.size()][];
        int seat = 0;
        for (int part : here.parts.keySet()) {
            boolean[] some = tanksFor.that(part, 1);
            if (!isAny(some)) {
                Arrays.fill(some, true);
            }
            takes[seat++] = some;
        }
        return eachHasASeat(takes, here.places);
    }

    private static boolean isAny(boolean[] takes) {
        for (boolean takesIt : takes) {
            if (takesIt) {
                return true;
            }
        }
        return false;
    }

    /** The tanks that hold this fluid, and the empty ones that call it valid and that a pipe may fill, with room for so much of it. */
    private static boolean[] tanksThatTake(PadFace receiver, IFluidHandler store, FluidStack fluid, int amount) {
        boolean[] takes = new boolean[store.getTanks()];
        for (int tank = 0; tank < takes.length; tank++) {
            FluidStack held = store.getFluidInTank(tank);
            takes[tank] = (held.isEmpty() ? store.isFluidValid(tank, fluid) : FluidStack.isSameFluidSameComponents(held, fluid))
                    && store.getTankCapacity(tank) - (long) held.getAmount() >= amount && WholePush.fillsFromOutside(receiver, tank);
        }
        return takes;
    }

    private static boolean[] tanksThatTake(ChemicalStore store, ResourceLocation chemical, int amount) {
        boolean[] takes = new boolean[store.tanks()];
        for (int tank = 0; tank < takes.length; tank++) {
            takes[tank] = store.takes(tank, chemical, amount);
        }
        return takes;
    }

    /** Plans a part away again, off every route it took. */
    private void takeBack(int part) {
        for (Piece piece : chosen.get(part)) {
            uses.merge(piece.route, -1, Integer::sum);
            if (piece.inSlots != null) {
                piece.inSlots.take(piece.slots, part);
            } else {
                piece.inTanks.parts.remove(part);
                piece.inTanks.room.take(part);
            }
        }
        chosen.get(part).clear();
    }

    // ------------------------------------------------------------------ one store behind several handlers

    /** What is planned into one store. */
    private interface StorePlan {
        BlockPos store();

        int places();
    }

    /**
     * What is planned into the store this handler shows. Many a block hands out another
     * handler for every side with the same slots behind them, and two pads on two sides of
     * it are two ways into one store: planned as two, the one free slot was promised twice
     * and half a pattern went in. So two handlers of one block are one store where each
     * shows as many slots as the block does when it is asked for no side; a furnace, whose
     * top and side each show a slot of their own, stays two. The same for a store's tanks, and
     * for two blocks that end in one store, as the halves of a double chest do.
     *
     * @param places          how many slots or tanks the handler shows
     * @param ofTheWholeBlock how many the block shows for no side, or -1 where it shows none
     * @param isOne           whether another handler, seen on another block, ends in the store of this one
     */
    private static <P extends StorePlan> P behind(Map<Object, P> plans, Object handler, PadFace receiver, int places,
                                                  ToIntBiFunction<Level, BlockPos> ofTheWholeBlock, Predicate<Object> isOne,
                                                  BiFunction<BlockPos, Integer, P> made) {
        Object key = OneStore.nameOf(handler);
        P plan = plans.get(key);
        if (plan == null) {
            BlockPos store = WholePush.storeBehind(receiver);
            for (Map.Entry<Object, P> known : plans.entrySet()) {
                P other = known.getValue();
                if (other.places() == places && (other.store().equals(store)
                        ? ofTheWholeBlock.applyAsInt(receiver.level(), store) == places : isOne.test(known.getKey()))) {
                    plan = other;
                    break;
                }
            }
            plan = plan == null ? made.apply(store, places) : plan;
            plans.put(key, plan);
        }
        return plan;
    }

    SlotPlan slotsBehind(PadFace receiver, IItemHandler handler) {
        return behind(slots, handler, receiver, handler.getSlots(), (level, store) -> {
            IItemHandler whole = level.getCapability(Capabilities.ItemHandler.BLOCK, store, null);
            return whole == null ? -1 : whole.getSlots();
        }, other -> other instanceof IItemHandler items && OneStore.areOne(items, handler), SlotPlan::new);
    }

    TankPlan tanksBehind(PadFace receiver, IFluidHandler handler) {
        return behind(fluidTanks, handler, receiver, handler.getTanks(), (level, store) -> {
            IFluidHandler whole = level.getCapability(Capabilities.FluidHandler.BLOCK, store, null);
            return whole == null ? -1 : whole.getTanks();
        }, other -> other instanceof IFluidHandler tanks && OneStore.areOne(tanks, handler), TankPlan::new);
    }

    TankPlan tanksBehind(PadFace receiver, ChemicalStore handler) {
        return behind(chemicalTanks, handler, receiver, handler.tanks(), (level, store) -> {
            ChemicalStore whole = Chemicals.whole(level, store);
            return whole == null ? -1 : whole.tanks();
        }, other -> false, TankPlan::new);
    }

    // ------------------------------------------------------------------ carrying it out

    /** A piece on its way, and the tanks of its block that take it whole and that no piece before it went into; none for an item. */
    private record Step(int part, Piece piece, boolean[] takes) {
        /** How many those are; what goes into no single one goes last. */
        private int tanks() {
            int tanks = 0;
            for (boolean takesIt : takes) {
                tanks += takesIt ? 1 : 0;
            }
            return tanks == 0 && takes.length > 0 ? takes.length + 1 : tanks;
        }

        /** The one a block fills, or -1. */
        private int firstTank() {
            for (int tank = 0; tank < takes.length; tank++) {
                if (takes[tank]) {
                    return tank;
                }
            }
            return -1;
        }

        private boolean isBeside(Step other) {
            return piece.inTanks != null && piece.inTanks == other.piece.inTanks;
        }
    }

    /**
     * Puts every part where it was planned; what a store will not take after all goes back. What has the fewest tanks to go to
     * goes first: a block fills the first one that takes a thing, and water that may lie in either of two took the only one for lava.
     */
    void carryOut() {
        List<Step> steps = new ArrayList<>();
        for (int part = 0; part < chosen.size(); part++) {
            for (Piece piece : chosen.get(part)) {
                steps.add(new Step(part, piece, tanksFor(part, piece.route, piece.amount)));
            }
        }
        steps.sort(Comparator.comparingInt(Step::tanks));
        while (!steps.isEmpty()) {
            Step step = next(steps);
            steps.remove(step);
            int tank = step.firstTank();
            if (tank >= 0) {
                steps.stream().filter(step::isBeside).forEach(other -> other.takes[tank] = false);
            }
            Piece piece = step.piece;
            switch (piece.route.kind) {
                case ITEM -> carryOut(parts.item(step.part), piece.route, piece.slots, piece.amount);
                case FLUID -> carryOut(parts.fluid(step.part), piece.route, piece.amount);
                default -> carryOut(parts.chemical(step.part).chemical(), piece.route, piece.amount);
            }
        }
    }

    /**
     * The first whose tank leaves one for each of the others. Of three fluids with two tanks each, all have as many: water and lava
     * took both that were for the third, and there always is an order in which nobody does.
     */
    private static Step next(List<Step> steps) {
        for (Step step : steps) {
            int tank = step.firstTank();
            if (tank < 0) {
                return step;
            }
            List<boolean[]> others = new ArrayList<>();
            for (Step other : steps) {
                if (other != step && other.isBeside(step) && other.firstTank() >= 0) {
                    boolean[] left = other.takes.clone();
                    left[tank] = false;
                    others.add(left);
                }
            }
            if (eachHasASeat(others.toArray(boolean[][]::new), step.takes.length)) {
                return step;
            }
        }
        return steps.getFirst();
    }

    /** The tanks a fluid or a chemical may go to; none to choose from for an item, and in a store whose tanks share one room. */
    private boolean[] tanksFor(int part, Route route, int amount) {
        boolean[] takes = {};
        if (route.kind == TransferKind.FLUID) {
            IFluidHandler store = route.receiver.targetFluidsForAPattern();
            takes = store == null || store instanceof StoreDoor ? takes : tanksThatTake(route.receiver, store, parts.fluid(part), amount);
        } else if (route.kind == TransferKind.CHEMICAL) {
            ChemicalStore store = route.receiver.targetChemicalsForAPattern();
            takes = store == null ? takes : tanksThatTake(store, parts.chemical(part).chemical(), amount);
        }
        return takes;
    }

    private static void carryOut(FluidStack part, Route route, int amount) {
        IFluidHandler store = route.receiver.targetFluidsForAPattern();
        int filled = store == null ? 0 : store.fill(part.copyWithAmount(amount), IFluidHandler.FluidAction.EXECUTE);
        NetworkLedger ledger = route.door.ledger();
        if (ledger != null) {
            ledger.took(route.receiving, filled);
            ledger.sent(route.door.link(route.line.channel, TransferKind.FLUID), PadAction.PUSH, part, filled);
        }
        if (filled < amount) {
            giveBack(route.door, part.copyWithAmount(amount - filled));
        }
    }

    private static void carryOut(ResourceLocation part, Route route, int amount) {
        ChemicalStore store = route.receiver.targetChemicalsForAPattern();
        long filled = store == null ? 0 : store.insert(part, amount, false);
        NetworkLedger ledger = route.door.ledger();
        if (ledger != null) {
            ledger.took(route.receiving, filled);
            ledger.sent(route.door.link(route.line.channel, TransferKind.CHEMICAL), PadAction.PUSH, part, filled);
        }
        if (filled < amount) {
            giveBack(route.door, part, amount - filled);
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
                    // A machine that began with the part before this one may have closed the place.
                    ItemStack going = part.copyWithCount(slots[slot]);
                    ItemStack refused = slot < handler.getSlots() ? handler.insertItem(slot, going, false) : going;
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
        NetworkLedger ledger = route.door.ledger();
        if (ledger != null) {
            ledger.took(route.receiving, amount - left.getCount());
            ledger.sent(route.door.link(route.line.channel, TransferKind.ITEM), PadAction.PUSH, part, amount - left.getCount());
        }
        if (!left.isEmpty()) {
            giveBack(route.door, left);
        }
    }

    /** Whether every part finds a slot or tank of its own among those that take it, {@code takes[part][place]}. */
    static boolean eachHasASeat(boolean[][] takes, int places) {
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
     * What is planned into a store whose things share one room ({@link StoreDoor}). It is asked for all of them
     * together, in the order the parts go in, so that no two are promised the same room.
     */
    private static final class OneRoom<T> {
        private record Promise<T>(int part, T thing, int amount) {
        }

        private final List<Promise<T>> promised = new ArrayList<>();

        /** @return how much of a part goes in beside the others; nought, with nothing planned, for less than {@code least} */
        private int put(Supplier<StoreDoor.@Nullable Trial<T>> asIs, T thing, int part, int amount, int least) {
            StoreDoor.Trial<T> trial = asIs.get();
            if (trial == null) {
                return 0;
            }
            int at = 0;
            while (at < promised.size() && promised.get(at).part <= part) {
                trial.put(promised.get(at).thing, promised.get(at++).amount);
            }
            int fits = trial.put(thing, amount);
            for (Promise<T> later : promised.subList(at, promised.size())) {
                if (trial.put(later.thing, later.amount) < later.amount) {
                    return 0;
                }
            }
            if (fits < Math.max(1, least)) {
                return 0;
            }
            promised.add(at, new Promise<>(part, thing, fits));
            return fits;
        }

        private void take(int part) {
            promised.removeIf(promise -> promise.part == part);
        }
    }

    /**
     * What is planned into one store's slots. A simulated insert sees only what
     * the block holds, so a slot planned for one item is closed to every other, and a slot planned
     * for the same item is asked with what is planned added: the block says how much of the lot
     * fits, and the plan takes what is left over that.
     */
    static final class SlotPlan implements StorePlan {
        private final BlockPos store;
        private final ItemStack[] item;
        private final int[] count;
        private final OneRoom<ItemStack> room = new OneRoom<>();

        private SlotPlan(BlockPos store, int slots) {
            this.store = store;
            this.item = new ItemStack[slots];
            this.count = new int[slots];
        }

        @Override
        public BlockPos store() {
            return store;
        }

        @Override
        public int places() {
            return item.length;
        }

        /** How many of this item are planned into it. */
        private int planned(ItemStack stack) {
            int found = 0;
            for (int slot = 0; slot < item.length; slot++) {
                found += item[slot] != null && ItemStack.isSameItemSameComponents(item[slot], stack) ? count[slot] : 0;
            }
            for (OneRoom.Promise<ItemStack> promise : room.promised) {
                found += ItemStack.isSameItemSameComponents(promise.thing, stack) ? promise.amount : 0;
            }
            return found;
        }

        /** The same as {@link #put} for a store of ours: any number of things may go by the one slot it has for all that is new. */
        private int @Nullable [] putInOneRoom(StoreDoor.Items door, ItemStack stack, int part, int amount, boolean whole, FilterRule rule) {
            for (int slot = 0; slot < Math.min(item.length, door.getSlots()); slot++) {
                if (rule.slot(slot) && door.insertItem(slot, stack.copyWithCount(1), true).isEmpty()) {
                    int fits = room.put(door::trial, stack, part, amount, whole ? amount : 1);
                    int[] took = new int[item.length];
                    took[slot] = fits;
                    return fits == 0 ? null : took;
                }
            }
            return null;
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

        private void take(int[] took, int part) {
            room.take(part);
            for (int slot = 0; slot < took.length; slot++) {
                count[slot] -= took[slot];
                if (count[slot] <= 0) {
                    count[slot] = 0;
                    item[slot] = null;
                }
            }
        }
    }

    /** What is planned into one store's tanks: how much of each part, by its number. */
    record TankPlan(BlockPos store, int places, Map<Integer, Integer> parts, OneRoom<FluidStack> room) implements StorePlan {
        private TankPlan(BlockPos store, int places) {
            this(store, places, new LinkedHashMap<>(), new OneRoom<>());
        }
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
        lost(door, left.getAmount() - back, left.getHoverName());
    }

    /** As for a fluid. */
    private static void giveBack(PadFace door, ResourceLocation chemical, long left) {
        ChemicalStore pusher = door.targetChemicals();
        lost(door, left - (pusher == null ? 0 : pusher.insert(chemical, left, false)), Chemicals.name(chemical));
    }

    private static void lost(PadFace door, long amount, Component what) {
        if (amount > 0) {
            LOGGER.warn("A pattern's {} mB of {} were refused by the machine that promised them and by the block "
                    + "that pushed them, at the pad at {} on network {}; they are gone", amount, what.getString(), door.hostPos(), door.networkId());
        }
    }
}
