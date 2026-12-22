package dev.symo.actualgenerators.logistics;

import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.objects.Object2LongOpenCustomHashMap;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.TransferKind;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What one sending pad does on one channel when its wait is over: one send.
 *
 * <p>A send carries the sender's Amount and no more; how often one happens is the sender's Delay.
 * Those two numbers are the whole rate, so there is no rate here and no interval to carry between.
 *
 * <p>The kinds are deliberately separate methods over plain capabilities rather than one
 * clever generic one: items have slots and stack sizes, fluid has a type that has to match, and
 * energy has neither, and a chemical is told apart by its id alone. The one thing they share is the
 * shape: offer, simulate, move, and put back
 * anything the destination changed its mind about, so nothing is ever created or destroyed by a
 * transfer that half succeeded.
 *
 * <p>The blocks at either end are other mods' as often as ours, and the movers trust them only as
 * far as one call: a simulation is believed for the one slot it was asked of and never summed
 * over a block (a drawer controller has room for the same last ten items on every slot), a deep
 * slot is asked again while the receivers take all it gives (most hand out a stack a call), a
 * block's tanks are offered one by one, and what neither end will hold in the end lies on the
 * floor at the sending pad rather than nowhere. {@code ForeignInventoryTests} is the gate.
 *
 * <p>Every kind is paid for out of the network's injectors, and each budget is clamped to what the
 * network can actually afford before a single thing moves.
 *
 * <p>Receivers come as the sorted list the network keeps for the sender, and each one's handler is
 * looked up as the send reaches it: a send that is spent after three of three hundred receivers
 * never asks the other two hundred and ninety-seven for anything.
 */
public final class LinkTransfer {
    /** {@link #hand}'s answer when a receiver has no slot that takes any of what it is offered. */
    private static final int REFUSED = -1;
    private static final Logger LOGGER = LogUtils.getLogger();
    /** The stores {@link #lost} has named. */
    private static final Set<Class<?>> BROKE_ITS_WORD = ConcurrentHashMap.newKeySet();

    private LinkTransfer() {
    }

    /** Runs one kind the channel carries, from this sender to these receivers. */
    public static boolean run(TransferKind kind,
                              int channel,
                              Distribution distribution,
                              PadFace sender,
                              List<PadFace> receivers,
                              LinkNetworkManager.PowerBank power) {
        PadChannel link = sender.link(channel, kind);
        return switch (kind) {
            case ITEM -> {
                IItemHandler items = sender.targetItems();
                if (items == null) {
                    yield false;
                }
                int fee = ServerConfig.valueOr(ServerConfig.LINK_FE_PER_ITEM, 10);
                int budget = clampToInt(Math.min(link.amount(), power.affords(fee)));
                int carried = moveItems(link, distribution, items, receivers, channel, budget);
                power.spend((long) carried * fee);
                yield carried > 0;
            }
            case FLUID -> {
                IFluidHandler fluids = sender.targetFluids();
                if (fluids == null) {
                    yield false;
                }
                // Priced by the bucket and charged by the millibucket, rounded up, so a trickle is
                // not free; never past what was affordable, since carried is at most affordable.
                int fee = ServerConfig.valueOr(ServerConfig.LINK_FE_PER_BUCKET, 10);
                long affordable = fee <= 0 ? Long.MAX_VALUE : power.available() * 1000L / fee;
                int budget = clampToInt(Math.min(link.amount(), affordable));
                int carried = moveFluid(link, distribution, fluids, receivers, channel, budget);
                power.spend(Math.ceilDiv((long) carried * fee, 1000L));
                yield carried > 0;
            }
            case CHEMICAL -> {
                ChemicalStore chemicals = sender.targetChemicals();
                if (chemicals == null) {
                    yield false;
                }
                // A fluid's price, charged the way a fluid's is.
                int fee = ServerConfig.valueOr(ServerConfig.LINK_FE_PER_BUCKET, 10);
                long affordable = fee <= 0 ? Long.MAX_VALUE : power.available() * 1000L / fee;
                long carried = moveChemical(link, distribution, chemicals, receivers, channel,
                        Math.min(link.amount(), affordable), link.delayTicks());
                power.spend(Math.ceilDiv(carried * fee, 1000L));
                yield carried > 0;
            }
            // Redstone is not moved; the network reads and writes it itself, before the fee.
            case REDSTONE -> false;
            case ENERGY -> {
                IEnergyStorage energy = sender.targetEnergy();
                if (energy == null) {
                    yield false;
                }
                // Moving energy is free (Symo, 2026-12-15: "it shouldnt cost energy to move
                // energy"); only items and fluids pay the injectors. design/energy-tiers.md.
                long carried = moveEnergy(distribution, energy, receivers, channel, link.amount(), link.delayTicks());
                yield carried > 0;
            }
        };
    }

    private static int clampToInt(long value) {
        return (int) Math.clamp(value, 0, Integer.MAX_VALUE);
    }

    // ------------------------------------------------------------------ items

    /** @return how many items actually arrived somewhere. */
    public static int moveItems(PadChannel sender,
                                Distribution distribution,
                                IItemHandler source,
                                List<PadFace> receivers,
                                int channel,
                                int budget) {
        budget = Math.min(budget, sender.amount());
        if (budget <= 0 || receivers.isEmpty()) {
            return 0;
        }
        int sinks = itemSinks(distribution, receivers);
        if (sinks == 0) {
            return 0;
        }
        int carried = 0;
        // Who has already said no to which item. A receiver that took none of an item is not
        // asked about it again in this send, whichever source slot offers it next: thirty slots
        // of cobblestone are one question to a full chest, not thirty. Fifty senders behind 250
        // full barrels were 9 million slot questions a pass without it.
        List<Refusal> refusals = null;
        // A pad that keeps a stock counts its block ONCE a send, every item at once, and the
        // count follows what the send moves: counted afresh for every source slot it was the
        // block's slots times the block's slots, a million slot reads a send on a drawer
        // controller (review, 2026-12-12).
        Stock sourceStock = sender.keepsAStock() ? Stock.of(source) : null;
        Stock[] targetStock = null;

        for (int slot = 0; slot < source.getSlots() && budget > 0; slot++) {
            // A deep slot (a drawer, a bin, one of our own machine slots) hands out a stack a
            // call, so the slot is asked again for as long as the receivers took all it gave.
            while (budget > 0) {
                ItemStack probe = source.extractItem(slot, budget, true);
                if (probe.isEmpty() || !sender.allowsItem(probe, false)) {
                    break;
                }
                Refusal refusal = refusals == null ? null : Refusal.of(refusals, probe);
                if (refusal != null && refusal.count == receivers.size()) {
                    break;
                }
                // A sending pad that keeps a stock leaves that much of this item behind, counted
                // across the whole block rather than this one slot.
                int available = Math.min(Math.min(budget, probe.getCount()),
                        sourceStock == null ? Integer.MAX_VALUE : sender.surplusCount(sourceStock.of(probe)));
                if (available <= 0) {
                    break;
                }
                // Out of what this slot actually gives, not out of the budget: a send with room
                // for 160 items and a chest holding 64 would otherwise hand all 64 to the first
                // receiver and call that an even split.
                int share = shareOf(distribution, available, sinks);
                Split split = Split.of(distribution, receivers, TransferKind.ITEM);
                int moved = 0;
                for (int index = 0; index < receivers.size(); index++) {
                    if (moved >= available) {
                        break;
                    }
                    if (split != null) {
                        if (!split.reaches(index, available - moved)) {
                            break;
                        }
                        share = (int) split.share;
                    }
                    if (refusal != null && refusal.by[index]) {
                        continue;
                    }
                    PadFace receiver = receivers.get(index);
                    IItemHandler handler = receiver.targetItems();
                    int arrived = REFUSED;
                    PadChannel link = null;
                    if (handler != null) {
                        link = receiver.link(channel, TransferKind.ITEM);
                        // Only Out is held to an Amount and a tier: a receiver takes what the
                        // send carries, up to its filter and its Keep (Symo, 2026-12-19: "only
                        // the "Out" caps based on the upgrade, In and Passthrough have no limits").
                        int room = 0;
                        if (link.allowsItem(probe, true)) {
                            room = Integer.MAX_VALUE;
                            if (link.keepsAStock()) {
                                if (targetStock == null) {
                                    targetStock = new Stock[receivers.size()];
                                }
                                if (targetStock[index] == null) {
                                    targetStock[index] = Stock.of(handler);
                                }
                                room = Math.min(room, link.acceptableCount(targetStock[index].of(probe)));
                            }
                        }
                        if (room > 0) {
                            int due = Math.min(share, available - moved);
                            int offered = Math.min(due, room);
                            if (offered <= 0) {
                                continue;
                            }
                            arrived = hand(sender, source, slot, probe, offered, link, handler);
                            if (split != null && arrived != REFUSED) {
                                split.offered(due, arrived);
                            }
                        }
                    }
                    if (arrived == REFUSED) {
                        if (refusal == null) {
                            if (refusals == null) {
                                refusals = new ArrayList<>(2);
                            }
                            refusal = new Refusal(probe.copyWithCount(1), receivers.size());
                            refusals.add(refusal);
                        }
                        refusal.by[index] = true;
                        refusal.count++;
                        continue;
                    }
                    moved += arrived;
                    if (targetStock != null && targetStock[index] != null) {
                        targetStock[index].add(probe, arrived);
                    }
                }
                if (sourceStock != null) {
                    sourceStock.add(probe, -moved);
                }
                budget -= moved;
                carried += moved;
                if (moved < available) {
                    // The receivers left some of it; asking the slot again would only offer it to them again.
                    break;
                }
            }
        }
        return carried;
    }

    /**
     * What a block held of every item when a send first counted it, kept current with what the
     * send moved in or out: one walk of the block a send.
     */
    private static final class Stock {
        private final Object2LongOpenCustomHashMap<ItemStack> held =
                new Object2LongOpenCustomHashMap<>(ItemStackLinkedSet.TYPE_AND_TAG);

        static Stock of(IItemHandler handler) {
            Stock stock = new Stock();
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                ItemStack inSlot = handler.getStackInSlot(slot);
                if (!inSlot.isEmpty()) {
                    stock.add(inSlot, inSlot.getCount());
                }
            }
            return stock;
        }

        long of(ItemStack item) {
            return held.getLong(item);
        }

        void add(ItemStack item, long count) {
            if (held.containsKey(item)) {
                held.addTo(item, count);
            } else {
                // A copy: the key must not change when the slot's stack does.
                held.put(item.copyWithCount(1), count);
            }
        }
    }

    /** One item of a send and the receivers, by their place in the send's list, that took none of it. */
    private static final class Refusal {
        private final ItemStack item;
        private final boolean[] by;
        private int count;

        private Refusal(ItemStack item, int receivers) {
            this.item = item;
            this.by = new boolean[receivers];
        }

        /** The refusals of this item so far, or null when nobody has refused it. A send has a handful of items. */
        @Nullable
        private static Refusal of(List<Refusal> refusals, ItemStack probe) {
            for (int index = 0; index < refusals.size(); index++) {
                Refusal refusal = refusals.get(index);
                if (ItemStack.isSameItemSameComponents(refusal.item, probe)) {
                    return refusal;
                }
            }
            return null;
        }
    }

    /**
     * Moves up to {@code count} of the probed item out of one source slot into one receiver, a
     * destination slot at a time: the slot is asked what it would take, exactly that much comes
     * out of the source, and it goes into that same slot. A simulation summed over the slots of
     * a block is not a promise. A drawer controller or a Sophisticated chest takes an insert on
     * any slot into the whole of itself, so every slot in turn has room for the same last ten
     * items, and what was taken out on that word then has nowhere to go.
     *
     * <p>The slots already holding a part-filled stack of the item are asked first
     * ({@link #topsUp}), then every slot from the hint on.
     *
     * @return how many arrived, or {@link #REFUSED} when no slot of the receiver would take any
     */
    private static int hand(PadChannel sender,
                            IItemHandler source,
                            int from,
                            ItemStack probe,
                            int count,
                            PadChannel receiver,
                            IItemHandler handler) {
        int slots = handler.getSlots();
        if (slots <= 0) {
            return REFUSED;
        }
        int hint = receiver.slotHint();
        int start = hint >= 0 && hint < slots ? hint : 0;
        int arrived = 0;
        boolean room = false;
        ItemStack offer = ItemStack.EMPTY;
        walk:
        for (int pass = firstPass(probe); pass < 2; pass++) {
            for (int step = 0; step < slots && arrived < count; step++) {
                int slot = slotAt(pass, start, step, slots);
                if (pass == TOP_UP && !topsUp(handler, slot, probe)) {
                    continue;
                }
                // A handler never changes the stack it is offered, so one copy serves every slot that refuses it.
                if (offer.getCount() != count - arrived) {
                    offer = probe.copyWithCount(count - arrived);
                }
                int fits = offer.getCount() - handler.insertItem(slot, offer, true).getCount();
                if (fits <= 0) {
                    continue;
                }
                room = true;
                ItemStack taken = source.extractItem(from, fits, false);
                if (taken.isEmpty()) {
                    // The source will not give what it showed. Nothing is in hand, so nothing is owed.
                    break walk;
                }
                int inHand = taken.getCount();
                ItemStack refused = handler.insertItem(slot, taken, false);
                arrived += inHand - refused.getCount();
                if (!refused.isEmpty()) {
                    // It promised and then would not take it.
                    giveBack(sender, source, from, refused);
                    break walk;
                }
                receiver.setSlotHint(slot);
                if (inHand < fits) {
                    break walk;
                }
            }
        }
        return room ? arrived : REFUSED;
    }

    /**
     * What a receiver promised to take and then would not: back into the slot it came from, then
     * anywhere in that block, and if the block gives and takes nothing back (a machine's output
     * face), on the floor at the sending pad. Never nowhere.
     */
    private static void giveBack(PadChannel sender, IItemHandler source, int slot, ItemStack refused) {
        ItemStack left = source.insertItem(slot, refused, false);
        if (!left.isEmpty()) {
            left = ItemHandlerHelper.insertItem(source, left, false);
        }
        if (!left.isEmpty()) {
            sender.spill(left);
        }
    }

    /**
     * {@link ItemHandlerHelper#insertItem} that tops up the part-filled stacks of the item first
     * and then starts at the slot that took the last item into this block, remembering the one
     * that takes this, rather than asking a chest's thirty full slots from the top for every item.
     * For a push only, where the stack is the pusher's and what does not fit is handed back in the
     * same call; a send goes through {@link #hand}.
     */
    static ItemStack insert(PadChannel receiver, IItemHandler handler, ItemStack stack, boolean simulate) {
        int slots = handler.getSlots();
        if (slots <= 0 || stack.isEmpty()) {
            return stack;
        }
        int hint = receiver.slotHint();
        int start = hint >= 0 && hint < slots ? hint : 0;
        for (int pass = firstPass(stack); pass < 2 && !stack.isEmpty(); pass++) {
            for (int step = 0; step < slots; step++) {
                int slot = slotAt(pass, start, step, slots);
                if (pass == TOP_UP && !topsUp(handler, slot, stack)) {
                    continue;
                }
                int before = stack.getCount();
                stack = handler.insertItem(slot, stack, simulate);
                if (stack.getCount() < before) {
                    receiver.setSlotHint(slot);
                }
                if (stack.isEmpty()) {
                    break;
                }
            }
        }
        return stack;
    }

    /** The pass of a slot walk that asks only the slots already holding a part-filled stack of the item. */
    private static final int TOP_UP = 0;

    /**
     * A receiver keeps ONE part-filled stack of an item. The hint is the slot that took the last
     * item of ANY kind, so two items taking turns into one chest, walked from the hint alone,
     * started a new stack each send (the showroom's product chest, Flux Crystals in twos and
     * threes over a dozen slots). Gates {@code ForeignInventoryTests.aSendTopsUpTheStackTheStore
     * HasBeforeStartingAnother} and {@code aPushTopsUpTheStackTheStoreHasBeforeStartingAnother}.
     * The cost is one {@code getStackInSlot} a slot of the receiver a send; only a part-filled
     * stack of the same item is asked to take anything. An item that does not stack skips it.
     */
    private static boolean topsUp(IItemHandler handler, int slot, ItemStack item) {
        ItemStack there = handler.getStackInSlot(slot);
        return !there.isEmpty() && there.getCount() < there.getMaxStackSize() && ItemStack.isSameItemSameComponents(there, item);
    }

    private static int firstPass(ItemStack item) {
        return item.isStackable() ? TOP_UP : TOP_UP + 1;
    }

    /** The slot a walk asks at this step: in order on the top-up pass, from the hint round on the other. */
    private static int slotAt(int pass, int start, int step, int slots) {
        if (pass == TOP_UP) {
            return step;
        }
        int slot = start + step;
        return slot >= slots ? slot - slots : slot;
    }

    // ------------------------------------------------------------------ fluid

    /** @return how many millibuckets actually arrived somewhere. */
    public static int moveFluid(PadChannel sender,
                                Distribution distribution,
                                IFluidHandler source,
                                List<PadFace> receivers,
                                int channel,
                                int budget) {
        budget = Math.min(budget, sender.amount());
        if (budget <= 0 || receivers.isEmpty()) {
            return 0;
        }
        int sinks = fluidSinks(distribution, receivers);
        if (sinks == 0) {
            return 0;
        }
        int carried = 0;
        // Tank by tank: a plain drain offers whatever the block's first tank holds, and a pad
        // filtered to the lava in the second would wait on the water in the first for ever.
        boolean shown = false;
        for (int tank = 0; tank < source.getTanks() && budget > 0; tank++) {
            FluidStack held = source.getFluidInTank(tank);
            if (held.isEmpty()) {
                continue;
            }
            shown = true;
            if (heldEarlier(source, tank, held)) {
                continue;
            }
            int moved = sendFluid(sender, distribution, source,
                    source.drain(held.copyWithAmount(budget), IFluidHandler.FluidAction.SIMULATE),
                    receivers, channel, budget, sinks);
            budget -= moved;
            carried += moved;
        }
        if (!shown) {
            // A block that shows no tank and gives when asked: an endless source, a wrapper.
            carried += sendFluid(sender, distribution, source,
                    source.drain(budget, IFluidHandler.FluidAction.SIMULATE),
                    receivers, channel, budget, sinks);
        }
        return carried;
    }

    /** Whether an earlier tank of the block holds this same fluid, which a drain by stack has reached already. */
    private static boolean heldEarlier(IFluidHandler source, int tank, FluidStack held) {
        for (int earlier = 0; earlier < tank; earlier++) {
            if (FluidStack.isSameFluidSameComponents(source.getFluidInTank(earlier), held)) {
                return true;
            }
        }
        return false;
    }

    /**
     * One fluid of a send, to the receivers in order. {@code available} is what a drain of that
     * fluid would give; every drain after it is by stack, never by amount: draining "200" from a
     * block with two fluids in it could hand back the wrong one.
     *
     * @return how many millibuckets of it arrived
     */
    private static int sendFluid(PadChannel sender,
                                 Distribution distribution,
                                 IFluidHandler source,
                                 FluidStack available,
                                 List<PadFace> receivers,
                                 int channel,
                                 int budget,
                                 int sinks) {
        if (available.isEmpty() || !sender.allowsFluid(available, false)) {
            return 0;
        }
        budget = Math.min(Math.min(budget, available.getAmount()), sender.surplusAmount(available, source));
        if (budget <= 0) {
            return 0;
        }
        int share = shareOf(distribution, budget, sinks);
        Split split = Split.of(distribution, receivers, TransferKind.FLUID);
        int carried = 0;

        for (int index = 0; index < receivers.size(); index++) {
            if (budget <= 0) {
                break;
            }
            if (split != null) {
                if (!split.reaches(index, budget)) {
                    break;
                }
                share = (int) split.share;
            }
            PadFace receiver = receivers.get(index);
            IFluidHandler handler = receiver.targetFluids();
            if (handler == null) {
                continue;
            }
            PadChannel link = receiver.link(channel, TransferKind.FLUID);
            if (!link.allowsFluid(available, true)) {
                continue;
            }
            // The receiver's own Amount is no cap: only Out is held to one (see moveItems).
            int due = Math.min(budget, share);
            int room = Math.min(due, link.acceptableAmount(available, handler));
            if (room <= 0) {
                continue;
            }
            int fits = handler.fill(available.copyWithAmount(room), IFluidHandler.FluidAction.SIMULATE);
            if (fits <= 0) {
                continue;
            }
            FluidStack taken = source.drain(available.copyWithAmount(fits), IFluidHandler.FluidAction.EXECUTE);
            if (taken.isEmpty()) {
                // The source will not give what it showed; the next receiver would find the same.
                break;
            }
            int accepted = handler.fill(taken, IFluidHandler.FluidAction.EXECUTE);
            if (accepted < taken.getAmount()) {
                // There is no floor for a fluid: what neither end takes back here is gone, and
                // only a block that breaks the promise of its own single simulated fill gets here.
                int over = taken.getAmount() - accepted;
                lost(over - source.fill(taken.copyWithAmount(over), IFluidHandler.FluidAction.EXECUTE),
                        BuiltInRegistries.FLUID.getKey(taken.getFluid()), handler);
            }
            if (accepted > 0) {
                budget -= accepted;
                carried += accepted;
            }
            if (split != null) {
                split.offered(due, accepted);
            }
        }
        return carried;
    }

    // ------------------------------------------------------------------ chemicals

    /**
     * A fluid's send over a {@link ChemicalStore}: chemical by chemical, by its id and never by
     * "whatever comes out". A store may be held to a rate a call and give a tick's
     * worth however much it holds, so a receiver is served over as many calls
     * as the sender's Delay has ticks, the way an energy send is.
     *
     * @return how many millibuckets actually arrived somewhere
     */
    public static long moveChemical(PadChannel sender,
                                    Distribution distribution,
                                    ChemicalStore source,
                                    List<PadFace> receivers,
                                    int channel,
                                    long budget,
                                    int calls) {
        budget = Math.min(budget, sender.amount());
        if (budget <= 0 || receivers.isEmpty()) {
            return 0;
        }
        int sinks = chemicalSinks(distribution, receivers);
        if (sinks == 0) {
            return 0;
        }
        long carried = 0;
        for (int tank = 0; tank < source.tanks() && budget > 0; tank++) {
            ResourceLocation chemical = source.chemicalIn(tank);
            if (chemical == null || heldEarlier(source, tank, chemical)) {
                continue;
            }
            long moved = sendChemical(sender, distribution, source, chemical, receivers, channel, budget,
                    Math.max(calls, 1), sinks);
            budget -= moved;
            carried += moved;
        }
        return carried;
    }

    /** Whether an earlier tank of the block holds this same chemical, which an extract by id has reached already. */
    private static boolean heldEarlier(ChemicalStore source, int tank, ResourceLocation chemical) {
        for (int earlier = 0; earlier < tank; earlier++) {
            if (chemical.equals(source.chemicalIn(earlier))) {
                return true;
            }
        }
        return false;
    }

    /** One chemical of a send, to the receivers in order. */
    private static long sendChemical(PadChannel sender,
                                     Distribution distribution,
                                     ChemicalStore source,
                                     ResourceLocation chemical,
                                     List<PadFace> receivers,
                                     int channel,
                                     long budget,
                                     int calls,
                                     int sinks) {
        if (!sender.allowsChemical(chemical, false)) {
            return 0;
        }
        budget = Math.min(budget, sender.surplusAmount(chemical, source));
        long aCall = budget <= 0 ? 0 : source.extract(chemical, budget, true);
        if (aCall <= 0) {
            return 0;
        }
        // What there is to share: no more than the store holds, nor than its calls can give.
        budget = Math.min(budget, Math.min(Math.max(aCall, PadChannel.amountOf(chemical, source)), aCall * calls));
        long share = distribution.splits() ? Math.max(1, ceilDiv(budget, sinks)) : budget;
        Split split = Split.of(distribution, receivers, TransferKind.CHEMICAL);
        long carried = 0;

        for (int index = 0; index < receivers.size(); index++) {
            if (budget <= 0) {
                break;
            }
            if (split != null) {
                if (!split.reaches(index, budget)) {
                    break;
                }
                share = split.share;
            }
            PadFace receiver = receivers.get(index);
            ChemicalStore store = receiver.targetChemicals();
            if (store == null) {
                continue;
            }
            PadChannel link = receiver.link(channel, TransferKind.CHEMICAL);
            if (!link.allowsChemical(chemical, true)) {
                continue;
            }
            // The receiver's own Amount is no cap: only Out is held to one (see moveItems).
            long due = Math.min(budget, share);
            long left = Math.min(due, link.acceptableAmount(chemical, store));
            long arrived = 0;
            for (int call = 0; call < calls && left > 0; call++) {
                long accepted = handOver(source, store, chemical, left);
                if (accepted <= 0) {
                    break;
                }
                left -= accepted;
                arrived += accepted;
            }
            budget -= arrived;
            carried += arrived;
            if (split != null) {
                split.offered(due, arrived);
            }
        }
        return carried;
    }

    /** One call of a chemical from one store to another: what would come out, what would go in, then that and no more. */
    private static long handOver(ChemicalStore source, ChemicalStore store, ResourceLocation chemical, long most) {
        long offered = source.extract(chemical, most, true);
        long fits = offered <= 0 ? 0 : store.insert(chemical, offered, true);
        long taken = fits <= 0 ? 0 : source.extract(chemical, fits, false);
        if (taken <= 0) {
            return 0;
        }
        long accepted = store.insert(chemical, taken, false);
        if (accepted < taken) {
            // As for a fluid: only a block that breaks the promise of its own simulated insert gets here.
            long over = taken - accepted;
            lost(over - source.insert(chemical, over, false), chemical, store);
        }
        return accepted;
    }

    /** What neither end of a send would hold, said in the log: the first time for each kind of store that refuses what it promised. */
    private static void lost(long amount, ResourceLocation what, Object store) {
        if (amount > 0 && BROKE_ITS_WORD.add(store.getClass())) {
            LOGGER.warn("{} mB of {} were refused by a store that had promised to take them ({}) and by the store they came out of: "
                    + "they are gone. Said once for that kind of store", amount, what, store.getClass().getName());
        }
    }

    // ------------------------------------------------------------------ energy

    /**
     * A send covers {@code calls} ticks, the sender's Delay, and makes that many capability calls
     * per sink: every {@code extractEnergy} and {@code receiveEnergy} call is capped at its
     * owner's per-tick rate, so one call for ten ticks' worth would move a tenth of the send.
     *
     * @return how much FE actually arrived somewhere.
     */
    public static long moveEnergy(Distribution distribution,
                                  IEnergyStorage source,
                                  List<PadFace> receivers,
                                  int channel,
                                  long budget,
                                  int calls) {
        if (budget <= 0 || receivers.isEmpty() || !source.canExtract()) {
            return 0;
        }
        int sinks = energySinks(distribution, receivers);
        if (sinks == 0) {
            return 0;
        }
        calls = Math.max(calls, 1);
        int available = source.extractEnergy(clampToInt(budget), true);
        if (available <= 0) {
            return 0;
        }
        // What one call can draw is a tick's worth from a rate-capped source, so the send's worth
        // is that many times over; the budget bounds it for a source that is only a store.
        long share = distribution.splits()
                ? Math.max(1, ceilDiv(Math.min(budget, (long) available * calls), sinks))
                : budget;
        Split split = Split.of(distribution, receivers, TransferKind.ENERGY);
        long carried = 0;

        for (int index = 0; index < receivers.size(); index++) {
            if (budget <= 0) {
                break;
            }
            if (split != null) {
                if (!split.reaches(index, Math.min(budget, (long) available * calls - carried))) {
                    break;
                }
                share = split.share;
            }
            IEnergyStorage handler = receivers.get(index).targetEnergy();
            if (handler == null || !handler.canReceive()) {
                continue;
            }
            // The share and nothing else: a receiving pad's own Amount held an untiered pad on
            // a Crystal Charger to 10,240 FE a tick out of a diamond sender's 8,388,608, and the
            // Tesla Array behind that sender filled up (the showroom, 2026-12-18).
            long allowance = share;
            for (int call = 0; call < calls && budget > 0 && allowance > 0; call++) {
                int drawable = source.extractEnergy(clampToInt(Math.min(budget, allowance)), true);
                if (drawable <= 0) {
                    return carried;
                }
                int fits = handler.receiveEnergy(drawable, true);
                if (fits <= 0) {
                    break;
                }
                int drawn = source.extractEnergy(fits, false);
                if (drawn <= 0) {
                    break;
                }
                int accepted = handler.receiveEnergy(drawn, false);
                if (accepted < drawn) {
                    source.receiveEnergy(drawn - accepted, false);
                }
                if (accepted <= 0) {
                    break;
                }
                budget -= accepted;
                allowance -= accepted;
                carried += accepted;
            }
            if (split != null) {
                split.offered(share, share - allowance);
            }
        }
        return carried;
    }

    // ------------------------------------------------------------------ pushed into a pad

    /**
     * What a block that pushes INTO a pad gets: its stack handed straight on to the channel's
     * receivers, under the pusher's limits and nobody else's. No Amount, no Delay, no keep-behind
     * and no fee; the filters at both ends, the order and the spread and the receivers' keep all
     * still apply. What a receiver turns down is not re-offered: it goes back to the pusher, which
     * is the one with a clock.
     *
     * <p>A SIMULATED push is a promise the pusher will act on, so it is kept small enough to be
     * true: one slot's answer per block ({@link #promise}), and a block reached through two pads
     * asked once. Nothing is put in between two simulated calls, so two of them on one block count
     * the same room twice.
     *
     * @return what nobody would take
     */
    public static ItemStack pushItems(PadChannel sender,
                                      Distribution distribution,
                                      ItemStack stack,
                                      List<PadFace> receivers,
                                      int channel,
                                      boolean simulate) {
        if (stack.isEmpty() || receivers.isEmpty() || !sender.allowsItem(stack, false)) {
            return stack;
        }
        int sinks = itemSinks(distribution, receivers);
        if (sinks == 0) {
            return stack;
        }
        ItemStack remaining = stack.copy();
        int share = shareOf(distribution, remaining.getCount(), sinks);
        Split split = Split.of(distribution, receivers, TransferKind.ITEM);
        LongSet asked = simulate && receivers.size() > 1 ? new LongOpenHashSet() : null;
        for (int index = 0; index < receivers.size(); index++) {
            if (remaining.isEmpty()) {
                break;
            }
            if (split != null) {
                if (!split.reaches(index, remaining.getCount())) {
                    break;
                }
                share = (int) split.share;
            }
            PadFace receiver = receivers.get(index);
            IItemHandler handler = receiver.targetItems();
            if (handler == null) {
                continue;
            }
            PadChannel link = receiver.link(channel, TransferKind.ITEM);
            if (!link.allowsItem(remaining, true)) {
                continue;
            }
            int due = Math.min(share, remaining.getCount());
            int offered = Math.min(due, link.acceptableCount(remaining, handler));
            if (offered <= 0 || asked != null && !asked.add(receiver.targetPos().asLong())) {
                continue;
            }
            ItemStack refused = simulate
                    ? promise(link, handler, remaining.copyWithCount(offered))
                    : insert(link, handler, remaining.copyWithCount(offered), false);
            if (split != null) {
                split.offered(due, offered - refused.getCount());
            }
            remaining.shrink(offered - refused.getCount());
        }
        return remaining;
    }

    /**
     * What a pusher may be promised of a block: what ONE slot says it takes, the first that takes
     * anything. Simulated answers are not added up over a block, because nothing was put in
     * between them: a store that answers for the whole of itself on every slot has room for the
     * same ten items thirty times. Too small a promise costs the pusher a second call; too big a
     * one costs it the items, since most pipes send what they were promised and never look at what
     * comes back. A part-filled stack of the item is that slot when there is one ({@link #topsUp}):
     * the push that follows starts where the promise set the hint.
     */
    private static ItemStack promise(PadChannel receiver, IItemHandler handler, ItemStack stack) {
        int slots = handler.getSlots();
        int hint = receiver.slotHint();
        int start = hint >= 0 && hint < slots ? hint : 0;
        for (int pass = firstPass(stack); pass < 2; pass++) {
            for (int step = 0; step < slots; step++) {
                int slot = slotAt(pass, start, step, slots);
                if (pass == TOP_UP && !topsUp(handler, slot, stack)) {
                    continue;
                }
                ItemStack left = handler.insertItem(slot, stack, true);
                if (left.getCount() < stack.getCount()) {
                    receiver.setSlotHint(slot);
                    return left;
                }
            }
        }
        return stack;
    }

    /** @return how many millibuckets of the pushed fluid went somewhere */
    public static int pushFluid(PadChannel sender,
                                Distribution distribution,
                                FluidStack fluid,
                                List<PadFace> receivers,
                                int channel,
                                IFluidHandler.FluidAction action) {
        if (fluid.isEmpty() || receivers.isEmpty() || !sender.allowsFluid(fluid, false)) {
            return 0;
        }
        int sinks = fluidSinks(distribution, receivers);
        if (sinks == 0) {
            return 0;
        }
        int remaining = fluid.getAmount();
        int share = shareOf(distribution, remaining, sinks);
        int carried = 0;
        Split split = Split.of(distribution, receivers, TransferKind.FLUID);
        LongSet asked = action.simulate() && receivers.size() > 1 ? new LongOpenHashSet() : null;
        for (int index = 0; index < receivers.size(); index++) {
            if (remaining <= 0) {
                break;
            }
            if (split != null) {
                if (!split.reaches(index, remaining)) {
                    break;
                }
                share = (int) split.share;
            }
            PadFace receiver = receivers.get(index);
            IFluidHandler handler = receiver.targetFluids();
            if (handler == null) {
                continue;
            }
            PadChannel link = receiver.link(channel, TransferKind.FLUID);
            if (!link.allowsFluid(fluid, true)) {
                continue;
            }
            int due = Math.min(share, remaining);
            int offered = Math.min(due, link.acceptableAmount(fluid, handler));
            if (offered <= 0 || asked != null && !asked.add(receiver.targetPos().asLong())) {
                continue;
            }
            int accepted = handler.fill(fluid.copyWithAmount(offered), action);
            if (split != null) {
                split.offered(due, accepted);
            }
            remaining -= accepted;
            carried += accepted;
        }
        return carried;
    }

    /** @return how many millibuckets of the pushed chemical went somewhere */
    public static long pushChemical(PadChannel sender,
                                    Distribution distribution,
                                    ResourceLocation chemical,
                                    long amount,
                                    List<PadFace> receivers,
                                    int channel,
                                    boolean simulate) {
        if (amount <= 0 || receivers.isEmpty() || !sender.allowsChemical(chemical, false)) {
            return 0;
        }
        int sinks = chemicalSinks(distribution, receivers);
        if (sinks == 0) {
            return 0;
        }
        long remaining = amount;
        long share = distribution.splits() ? Math.max(1, ceilDiv(remaining, sinks)) : remaining;
        Split split = Split.of(distribution, receivers, TransferKind.CHEMICAL);
        LongSet asked = simulate && receivers.size() > 1 ? new LongOpenHashSet() : null;
        for (int index = 0; index < receivers.size(); index++) {
            if (remaining <= 0) {
                break;
            }
            if (split != null) {
                if (!split.reaches(index, remaining)) {
                    break;
                }
                share = split.share;
            }
            PadFace receiver = receivers.get(index);
            ChemicalStore store = receiver.targetChemicals();
            if (store == null) {
                continue;
            }
            PadChannel link = receiver.link(channel, TransferKind.CHEMICAL);
            if (!link.allowsChemical(chemical, true)) {
                continue;
            }
            long due = Math.min(share, remaining);
            long offered = Math.min(due, link.acceptableAmount(chemical, store));
            if (offered <= 0 || asked != null && !asked.add(receiver.targetPos().asLong())) {
                continue;
            }
            long accepted = store.insert(chemical, offered, simulate);
            if (split != null) {
                split.offered(due, accepted);
            }
            remaining -= accepted;
        }
        return amount - remaining;
    }

    /** @return how much of the pushed FE went somewhere */
    public static int pushEnergy(Distribution distribution,
                                 int amount,
                                 List<PadFace> receivers,
                                 boolean simulate) {
        if (amount <= 0 || receivers.isEmpty()) {
            return 0;
        }
        int sinks = energySinks(distribution, receivers);
        if (sinks == 0) {
            return 0;
        }
        int remaining = amount;
        int share = shareOf(distribution, amount, sinks);
        int carried = 0;
        Split split = Split.of(distribution, receivers, TransferKind.ENERGY);
        LongSet asked = simulate && receivers.size() > 1 ? new LongOpenHashSet() : null;
        for (int index = 0; index < receivers.size(); index++) {
            if (remaining <= 0) {
                break;
            }
            if (split != null) {
                if (!split.reaches(index, remaining)) {
                    break;
                }
                share = (int) split.share;
            }
            PadFace receiver = receivers.get(index);
            IEnergyStorage handler = receiver.targetEnergy();
            if (handler == null || !handler.canReceive()
                    || asked != null && !asked.add(receiver.targetPos().asLong())) {
                continue;
            }
            int due = Math.min(share, remaining);
            int accepted = handler.receiveEnergy(due, simulate);
            if (split != null) {
                split.offered(due, accepted);
            }
            remaining -= accepted;
            carried += accepted;
        }
        return carried;
    }

    // ------------------------------------------------------------------ shared

    /**
     * How many receivers have a block to write into, which is what even split shares between.
     * The other modes hand the lot to whoever comes first, so they need not count; the lookups
     * are cached per pad and cost nothing to repeat.
     */
    private static int itemSinks(Distribution distribution, List<PadFace> receivers) {
        if (!distribution.splits()) {
            return receivers.size();
        }
        int found = 0;
        for (PadFace receiver : receivers) {
            if (receiver.targetItems() != null) {
                found++;
            }
        }
        return found;
    }

    private static int fluidSinks(Distribution distribution, List<PadFace> receivers) {
        if (!distribution.splits()) {
            return receivers.size();
        }
        int found = 0;
        for (PadFace receiver : receivers) {
            if (receiver.targetFluids() != null) {
                found++;
            }
        }
        return found;
    }

    private static int chemicalSinks(Distribution distribution, List<PadFace> receivers) {
        if (!distribution.splits()) {
            return receivers.size();
        }
        int found = 0;
        for (PadFace receiver : receivers) {
            if (receiver.targetChemicals() != null) {
                found++;
            }
        }
        return found;
    }

    private static int energySinks(Distribution distribution, List<PadFace> receivers) {
        if (!distribution.splits()) {
            return receivers.size();
        }
        int found = 0;
        for (PadFace receiver : receivers) {
            if (receiver.targetEnergy() != null) {
                found++;
            }
        }
        return found;
    }

    /**
     * What any one receiver may be offered out of this send.
     *
     * <p>Even split shares what is on offer evenly, so a sender with three chests fills all three
     * rather than the first; every other mode hands the lot to whoever comes first and lets the
     * order do the work. What is left over when a receiver turns its share down waits for the next
     * send, which is along when the sender's delay is up: spreading is the whole reason to pick
     * this mode.
     */
    private static int shareOf(Distribution distribution, int budget, int sinks) {
        return distribution.splits()
                ? Math.max(1, (budget + sinks - 1) / sinks)
                : budget;
    }

    private static long ceilDiv(long dividend, int divisor) {
        return (dividend + divisor - 1) / divisor;
    }

    /**
     * An even split over receivers of more than one priority: it shares among the pads of the
     * highest priority, and goes one priority down only with what NONE of the pads above took
     * all it was offered of. While one of them still takes its whole share, the rest waits for
     * the next send, as it does among equals; a pad at its Keep, behind a filter that refuses or
     * with no room counts as full. Never made for the other spreads, which hand the lot to
     * whoever comes first and so reach a lower priority only behind every pad above it, nor for
     * receivers of one priority, where the share of the whole list is the share.
     */
    private static final class Split {
        private final List<PadFace> receivers;
        private final TransferKind kind;
        /** Where the run of equal priority the walk is in ends; nought before the first. */
        private int runEnd;
        /** What a pad of that run may be offered. */
        private long share;
        /** Whether a pad of a run so far took all it was offered. */
        private boolean tookAll;

        private Split(List<PadFace> receivers, TransferKind kind) {
            this.receivers = receivers;
            this.kind = kind;
        }

        static @Nullable Split of(Distribution distribution, List<PadFace> receivers, TransferKind kind) {
            return distribution.splits() && Receivers.runEnd(receivers, 0) < receivers.size()
                    ? new Split(receivers, kind)
                    : null;
        }

        /**
         * @param left what the send still has to give
         * @return whether the walk goes on to this place; false where a lower priority begins
         *         while a pad above it still took all it was offered
         */
        boolean reaches(int index, long left) {
            if (index < runEnd) {
                return true;
            }
            if (tookAll) {
                return false;
            }
            runEnd = Receivers.runEnd(receivers, index);
            int sinks = 0;
            for (int at = index; at < runEnd; at++) {
                if (hasABlock(receivers.get(at))) {
                    sinks++;
                }
            }
            share = sinks == 0 ? left : Math.max(1, ceilDiv(left, sinks));
            return true;
        }

        /** Whether a pad has a block to write into, which is what a share is counted over. */
        private boolean hasABlock(PadFace receiver) {
            return switch (kind) {
                case ITEM -> receiver.targetItems() != null;
                case FLUID -> receiver.targetFluids() != null;
                case ENERGY -> receiver.targetEnergy() != null;
                case CHEMICAL -> receiver.targetChemicals() != null;
                case REDSTONE -> false;
            };
        }

        /** A pad was offered so much of its share, before its Keep and its room, and took so much. */
        void offered(long due, long accepted) {
            tookAll |= accepted >= due;
        }
    }
}
