package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.CountedItems;
import dev.symo.actualgenerators.machine.Movers;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.StoreDoor;
import it.unimi.dsi.fastutil.objects.Object2LongOpenCustomHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenCustomHashMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import net.minecraft.core.GlobalPos;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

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
    static final int REFUSED = -1;

    private LinkTransfer() {
    }

    /** Whether this much FE pays for the least of a kind that a send may carry, an item or a millibucket. Energy moves free. */
    static boolean pays(TransferKind kind, long power) {
        return switch (kind) {
            case ITEM -> power >= Math.max(1, ServerConfig.valueOr(ServerConfig.LINK_FE_PER_ITEM, 10));
            case FLUID, CHEMICAL -> power > 0
                    && LinkNetworkManager.PowerBank.thousandths(power, ServerConfig.valueOr(ServerConfig.LINK_FE_PER_BUCKET, 10)) > 0;
            case ENERGY, REDSTONE -> true;
        };
    }

    /** Runs one kind the channel carries, from this sender to these receivers. */
    public static boolean run(TransferKind kind,
                              int channel,
                              Distribution distribution,
                              PadFace sender,
                              List<PadFace> receivers,
                              LinkNetworkManager.PowerBank power,
                              PassRefusals refused,
                              @Nullable NetworkLedger ledger) {
        PadChannel link = sender.link(channel, kind);
        return switch (kind) {
            case ITEM -> {
                IItemHandler items = sender.sourceItems();
                if (items == null) {
                    yield false;
                }
                int fee = ServerConfig.valueOr(ServerConfig.LINK_FE_PER_ITEM, 10);
                int budget = clampToInt(Math.min(link.amount(), power.affords(fee)));
                int carried = moveItems(link, distribution, items, receivers, channel, budget, refused, ledger);
                power.spend((long) carried * fee);
                yield carried > 0;
            }
            case FLUID -> {
                IFluidHandler fluids = sender.sourceFluids();
                if (fluids == null) {
                    yield false;
                }
                // Priced by the bucket and charged by the millibucket, rounded up, so a trickle is
                // not free; never past what was affordable, since carried is at most affordable.
                int fee = ServerConfig.valueOr(ServerConfig.LINK_FE_PER_BUCKET, 10);
                long affordable = power.affordsThousandths(fee);
                int budget = clampToInt(Math.min(link.amount(), affordable));
                int carried = moveFluid(link, distribution, fluids, receivers, channel, budget, ledger);
                power.spend(Math.ceilDiv((long) carried * fee, 1000L));
                yield carried > 0;
            }
            case CHEMICAL -> {
                ChemicalStore chemicals = sender.sourceChemicals();
                if (chemicals == null) {
                    yield false;
                }
                // A fluid's price, charged the way a fluid's is.
                int fee = ServerConfig.valueOr(ServerConfig.LINK_FE_PER_BUCKET, 10);
                long affordable = power.affordsThousandths(fee);
                long carried = moveChemical(link, distribution, chemicals, receivers, channel,
                        Math.min(link.amount(), affordable), link.delayTicks(), ledger);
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
                // Moving energy is free; only items and fluids pay the injectors.
                if (ledger != null) {
                    ledger.energyLeaves();
                }
                long carried = moveEnergy(distribution, energy, receivers, channel, link.amount(), link.delayTicks(), ledger);
                if (ledger != null) {
                    ledger.energySent(link, PadAction.OUT, carried);
                }
                yield carried > 0;
            }
        };
    }

    static int clampToInt(long value) {
        return (int) Math.clamp(value, 0, Integer.MAX_VALUE);
    }

    // ------------------------------------------------------------------ items

    /** A send nobody watches, alone in its pass. */
    public static int moveItems(PadChannel sender, Distribution distribution, IItemHandler source, List<PadFace> receivers,
                                int channel, int budget) {
        return moveItems(sender, distribution, source, receivers, channel, budget, new PassRefusals(), null);
    }

    /**
     * @param refused what the stores said no to in the sends of this pass before this one
     * @return how many items actually arrived somewhere; each is written down in {@code ledger} where somebody watches.
     */
    public static int moveItems(PadChannel sender,
                                Distribution distribution,
                                IItemHandler source,
                                List<PadFace> receivers,
                                int channel,
                                int budget,
                                PassRefusals refused,
                                @Nullable NetworkLedger ledger) {
        budget = Math.min(budget, sender.amount());
        if (budget <= 0 || receivers.isEmpty()) {
            return 0;
        }
        source = opened(source, sender);
        int carried = 0;
        // Who has already said no to which item. A receiver that took none of an item is not
        // asked about it again in this send, whichever source slot offers it next: thirty slots
        // of cobblestone are one question to a full chest, not thirty. Fifty senders behind 250
        // full barrels were 9 million slot questions a pass without it.
        List<Refusal> refusals = null;
        // A pad that keeps a stock, its own or a filter entry's, counts its block ONCE a send, every item at once, and the
        // count follows what the send moves: counted afresh for every source slot it was the
        // block's slots times the block's slots, a million slot reads a send on a drawer
        // controller (review, 2026-12-12).
        Stock sourceStock = null;
        Stock[] targetStock = null;
        TargetStocks targetStocks = null;
        // What this send has carried of the items whose filter entry holds a send to an Amount.
        Stock sent = null;
        // The pads on the sender's own block, as soon as one of them is reached.
        OwnBlock within = null;
        Object own = OneStore.storeOf(source);

        for (int slot = 0; slot < source.getSlots() && budget > 0; slot++) {
            // A deep slot (a drawer, a bin, one of our own machine slots) hands out a stack a
            // call, so the slot is asked again for as long as the receivers took all it gave, and as long as it is
            // there: a store may be a list whose last place goes with what lay in it.
            while (budget > 0 && slot < source.getSlots()) {
                ItemStack probe = source.extractItem(slot, budget, true);
                FilterRule rule = probe.isEmpty() ? FilterRule.STOP : at(source, sender.itemRule(probe, PadAction.OUT));
                if (!rule.passes() || !rule.slot(slot)) {
                    break;
                }
                Refusal refusal = refusals == null ? null : Refusal.of(refusals, probe);
                if (refusal != null && refusal.count == receivers.size()) {
                    break;
                }
                // A sending pad that keeps a stock leaves that much of this item behind, counted
                // across the whole block rather than this one slot.
                int available = Math.min(budget, probe.getCount());
                int kept = sender.keepUnder(rule, PadAction.OUT);
                if (kept > 0) {
                    sourceStock = sourceStock == null ? Stock.of(source) : sourceStock;
                    available = Math.min(available, PadChannel.surplusOver(kept, sourceStock.of(probe)));
                }
                if (rule.amount() > 0) {
                    sent = sent == null ? Stock.empty() : sent;
                    available = (int) Math.min(available, rule.amount() - sent.of(probe));
                }
                if (available <= 0) {
                    break;
                }
                // Out of what this slot actually gives, not out of the budget: a send with room
                // for 160 items and a chest holding 64 would otherwise hand all 64 to the first
                // receiver and call that an even split.
                Turns turns = new Turns(distribution, receivers, TransferKind.ITEM);
                Reference2IntOpenHashMap<PadChannel> saidNo = refused.of(probe);
                int moved = 0;
                for (int index = turns.next(available); index >= 0; index = turns.next(available - moved)) {
                    if (refusal != null && refusal.by[index]) {
                        continue;
                    }
                    PadFace receiver = receivers.get(index);
                    IItemHandler handler = receiver.targetItems();
                    int arrived = REFUSED;
                    PadChannel link = null;
                    if (own != null && own == OneStore.storeOf(handler)) {
                        continue;
                    }
                    if (handler != null && !OneStore.isItsOwnSystem(sender, handler)) {
                        link = receiver.link(channel, TransferKind.ITEM);
                        // Only Out is held to an Amount and a tier: a receiver takes what the send
                        // carries, up to its filter and its Keep.
                        int room = 0;
                        FilterRule taking = link.itemRule(probe, PadAction.IN);
                        boolean itself = taking.passes() && OwnBlock.isOne(sender, source, slot, receiver, handler);
                        if (itself) {
                            within = within == null ? new OwnBlock(sender, source, slot, receivers, channel) : within;
                            if (within.keeps(slot, probe, link, handler)) {
                                // No refusal of the item: the same one in another slot may have somewhere to go.
                                continue;
                            }
                        }
                        if (taking.passes()) {
                            room = Integer.MAX_VALUE;
                            int keep = link.keepUnder(taking, PadAction.IN);
                            if (keep > 0) {
                                if (targetStock == null) {
                                    targetStock = new Stock[receivers.size()];
                                    targetStocks = new TargetStocks();
                                }
                                if (targetStock[index] == null) {
                                    targetStock[index] = receivers.size() == 1 ? Stock.of(handler) : targetStocks.of(receiver, handler);
                                }
                                room = PadChannel.roomUnder(keep, targetStock[index].of(probe));
                            }
                        }
                        if (room > 0) {
                            int due = (int) Math.min(turns.share(), available - moved);
                            int offered = Math.min(due, room);
                            if (offered <= 0) {
                                continue;
                            }
                            if (itself) {
                                arrived = within.move(slot, probe, offered, link, handler);
                            } else if (saidNo == null || saidNo.getInt(link) != offered) {
                                arrived = hand(sender, source, slot, probe, offered, link, handler, at(handler, taking));
                                if (arrived == REFUSED) {
                                    saidNo = refused.add(saidNo, probe, link, offered, receivers.size());
                                }
                            }
                            if (arrived != REFUSED) {
                                refused.clear();
                            }
                            if (arrived == OwnBlock.STAYS) {
                                continue;
                            }
                            if (arrived != REFUSED) {
                                turns.offered(due, arrived);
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
                    if (ledger != null) {
                        ledger.took(link, arrived);
                    }
                    if (targetStock != null && targetStock[index] != null) {
                        targetStock[index].add(probe, arrived);
                        if (receivers.size() > 1) {
                            targetStocks.filled(targetStock[index], handler);
                        }
                    }
                }
                if (sourceStock != null) {
                    sourceStock.add(probe, -moved);
                }
                if (rule.amount() > 0) {
                    sent.add(probe, moved);
                }
                if (ledger != null) {
                    ledger.sent(sender, PadAction.OUT, probe, moved);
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
     * A rule for one store: a whole system's slots are none a player could name, and a Depot's come and go with
     * what is in it, so no entry's slots are about them.
     */
    static FilterRule at(IItemHandler store, FilterRule rule) {
        return store instanceof SystemItems || store instanceof StoreDoor ? rule.inAnySlot() : rule;
    }

    /**
     * One count for each store a send fills up to a Keep: two pads on one block, or on the two halves of a
     * chest, that each counted for themselves filled it to twice what either of them keeps. A furnace shows
     * another slot on its top than on its side, and what is in one of them is not in the other: only two
     * that show the same slots share a count.
     */
    private static final class TargetStocks {
        private final Map<GlobalPos, List<Stock>> byPlace = new HashMap<>();
        private final Map<Object, List<Stock>> byStore = new IdentityHashMap<>();

        Stock of(PadFace receiver, IItemHandler handler) {
            List<Stock> here = byPlace.computeIfAbsent(OneStore.placeOf(receiver), none -> new ArrayList<>(2));
            List<Stock> there = byStore.computeIfAbsent(OneStore.nameByContents(handler), none -> new ArrayList<>(2));
            Stock stock = sharedBy(here, handler);
            stock = stock == null ? sharedBy(there, handler) : stock;
            stock = stock == null ? Stock.of(handler) : stock;
            here.add(stock);
            there.add(stock);
            return stock;
        }

        /** A chest goes by the first thing in it, and what has come may be that now: its other half is known by it. */
        void filled(Stock stock, IItemHandler handler) {
            List<Stock> there = byStore.computeIfAbsent(OneStore.nameByContents(handler), none -> new ArrayList<>(2));
            if (!there.contains(stock)) {
                there.add(stock);
            }
        }

        private static @Nullable Stock sharedBy(List<Stock> counted, IItemHandler handler) {
            for (Stock stock : counted) {
                if (stock.shown != null && OneStore.showTheSame(stock.shown, handler)) {
                    return stock;
                }
            }
            return null;
        }
    }

    /**
     * What a block held of every item when a send first counted it, kept current with what the
     * send moved in or out: one walk of the block a send.
     */
    private static final class Stock {
        private final Object2LongOpenCustomHashMap<ItemStack> held =
                new Object2LongOpenCustomHashMap<>(ItemStackLinkedSet.TYPE_AND_TAG);
        /** One that knows at any time what it holds, whoever put it in, so nothing of it is remembered. */
        private final @Nullable CountedItems counted;
        /** The slots it was counted from. */
        private final @Nullable IItemHandler shown;

        private Stock(@Nullable CountedItems counted, @Nullable IItemHandler shown) {
            this.counted = counted;
            this.shown = shown;
        }

        static Stock empty() {
            return new Stock(null, null);
        }

        static Stock of(IItemHandler handler) {
            if (handler instanceof CountedItems counted) {
                return new Stock(counted, handler);
            }
            Stock stock = new Stock(null, handler);
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                ItemStack inSlot = handler.getStackInSlot(slot);
                if (!inSlot.isEmpty()) {
                    stock.add(inSlot, inSlot.getCount());
                }
            }
            return stock;
        }

        long of(ItemStack item) {
            return counted != null ? counted.held(item) : held.getLong(item);
        }

        void add(ItemStack item, long count) {
            if (counted != null) {
                return;
            }
            if (held.containsKey(item)) {
                held.addTo(item, count);
            } else {
                // A copy: the key must not change when the slot's stack does.
                held.put(item.copyWithCount(1), count);
            }
        }
    }

    /**
     * Whether a send would find an item to offer: what the source gives when asked, the pad's filter and what it
     * keeps back.
     *
     * @return null where so many slots were looked at and there are more
     */
    static @Nullable Boolean offersItem(PadChannel sender, IItemHandler source, int slots) {
        source = opened(source, sender);
        Stock stock = null;
        ItemStack kept = ItemStack.EMPTY;
        int to = Math.min(source.getSlots(), slots);
        for (int slot = 0; slot < to; slot++) {
            ItemStack probe = source.extractItem(slot, 1, true);
            if (probe.isEmpty() || ItemStack.isSameItemSameComponents(probe, kept)) {
                continue;
            }
            FilterRule rule = at(source, sender.itemRule(probe, PadAction.OUT));
            if (!rule.passes() || !rule.slot(slot)) {
                continue;
            }
            int keep = sender.keepUnder(rule, PadAction.OUT);
            if (keep <= 0) {
                return true;
            }
            stock = stock == null ? Stock.of(source) : stock;
            if (PadChannel.surplusOver(keep, stock.of(probe)) > 0) {
                return true;
            }
            // Thirty slots of what it keeps are one question.
            kept = probe;
        }
        return to < source.getSlots() ? null : false;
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
     * What the stores behind a channel's receivers have said no to in this pass, since anything last moved: fifty senders behind
     * 250 full stores ask each store once and not fifty times. Whatever moves may have made room somewhere, so everything is
     * forgotten then; and it is for one pass, so a store that is emptied is found by the next.
     *
     * <p>A no holds for the count that was offered and for no other: one store takes nothing under a whole stack, another
     * takes one thing at a time.
     */
    public static final class PassRefusals {
        /** For an item the count each receiver refused last. A row stays, empty, when all is forgotten: a send may hold it. */
        private @Nullable Map<ItemStack, Reference2IntOpenHashMap<PadChannel>> rows;
        private boolean empty = true;

        /** Who refused how many of this item, nought for who did not; null when nobody did. */
        private @Nullable Reference2IntOpenHashMap<PadChannel> of(ItemStack item) {
            return empty || rows == null ? null : rows.get(item);
        }

        /** @param row what this or {@link #of} last answered for the item */
        private Reference2IntOpenHashMap<PadChannel> add(@Nullable Reference2IntOpenHashMap<PadChannel> row, ItemStack item,
                                                         PadChannel receiver, int count, int receivers) {
            if (rows == null) {
                // Made with the first no: most passes hear none.
                rows = new Object2ObjectOpenCustomHashMap<>(2, ItemStackLinkedSet.TYPE_AND_TAG);
            }
            if (row == null) {
                row = rows.get(item);
            }
            if (row == null) {
                row = new Reference2IntOpenHashMap<>(receivers);
                // A copy: the key must not change when the slot's stack does.
                rows.put(item.copyWithCount(1), row);
            }
            row.put(receiver, count);
            empty = false;
            return row;
        }

        private void clear() {
            if (!empty && rows != null) {
                rows.values().forEach(Reference2IntOpenHashMap::clear);
                empty = true;
            }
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
     * ({@link #topsUp}), then every slot from the hint on, and of a store of ours from the slot it names ({@link #firstSlot}); the slots the receiver's filter keeps the item
     * out of are never asked.
     *
     * @return how many arrived, or {@link #REFUSED} when no slot of the receiver would take any
     */
    static int hand(PadChannel sender,
                            IItemHandler source,
                            int from,
                            ItemStack probe,
                            int count,
                            PadChannel receiver,
                            IItemHandler handler,
                            FilterRule rule) {
        handler = opened(handler);
        int slots = handler.getSlots();
        if (slots <= 0) {
            return REFUSED;
        }
        int start = firstSlot(receiver, handler, probe, slots);
        int arrived = 0;
        boolean room = false;
        ItemStack offer = ItemStack.EMPTY;
        walk:
        for (int pass = firstPass(handler, probe); pass < 2; pass++) {
            for (int step = 0; step < slots && arrived < count; step++) {
                int slot = slotAt(pass, start, step, slots);
                if (!rule.slot(slot) || pass == TOP_UP && !topsUp(handler, slot, probe)) {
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
                ItemStack taken = from < source.getSlots() ? source.extractItem(from, fits, false) : ItemStack.EMPTY;
                if (taken.isEmpty()) {
                    // The source will not give what it showed. Nothing is in hand, so nothing is owed.
                    break walk;
                }
                if (!ItemStack.isSameItemSameComponents(taken, offer)) {
                    // A store that is a list or sorts itself: another thing has moved into the place, and no filter was asked about it.
                    giveBack(sender, source, from, taken);
                    break walk;
                }
                int inHand = taken.getCount();
                // On the sender's own block the place may have gone with what was just taken.
                ItemStack refused = slot < handler.getSlots() ? handler.insertItem(slot, taken, false) : taken;
                arrived += inHand - refused.getCount();
                if (!refused.isEmpty()) {
                    // It promised and then would not take it.
                    giveBack(sender, source, from, refused);
                    break walk;
                }
                receiver.setSlotHint(slot);
                if (inHand < fits || handler.getSlots() < slots) {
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
    static void giveBack(PadChannel sender, IItemHandler source, int slot, ItemStack refused) {
        ItemStack left = slot < source.getSlots() ? source.insertItem(slot, refused, false) : refused;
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
     * that takes this, rather than asking a chest's thirty full slots from the top for every item. A store of ours names the slot itself.
     * For a push only, where the stack is the pusher's and what does not fit is handed back in the
     * same call; a send goes through {@link #hand}.
     */
    static ItemStack insert(PadChannel receiver, IItemHandler handler, ItemStack stack, boolean simulate) {
        handler = opened(handler);
        int slots = handler.getSlots();
        if (slots <= 0 || stack.isEmpty()) {
            return stack;
        }
        FilterRule rule = at(handler, receiver.itemRule(stack, PadAction.IN));
        int start = firstSlot(receiver, handler, stack, slots);
        // How many places are left: a store may close one as another is filled.
        int open = slots;
        for (int pass = firstPass(handler, stack); pass < 2 && !stack.isEmpty(); pass++) {
            for (int step = 0; step < slots; step++) {
                int slot = slotAt(pass, start, step, slots);
                if (slot >= open || !rule.slot(slot) || pass == TOP_UP && !topsUp(handler, slot, stack)) {
                    continue;
                }
                int before = stack.getCount();
                stack = handler.insertItem(slot, stack, simulate);
                if (stack.getCount() < before) {
                    receiver.setSlotHint(slot);
                    open = handler.getSlots();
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

    private static IItemHandler opened(IItemHandler handler) {
        return handler instanceof StoreDoor.Items door ? door.opened() : handler;
    }

    /** As a send takes out of it: of a metal that is one kind in a Depot the form the pad's Filter asks for, whichever the Depot shows. */
    private static IItemHandler opened(IItemHandler handler, PadChannel sender) {
        return handler instanceof StoreDoor.Items door ? door.opened(stack -> sender.itemRule(stack, PadAction.OUT).passes()) : handler;
    }

    /** A store of ours has one slot for a kind, and says which ({@link #firstSlot}): there is no other stack to top up. */
    private static int firstPass(IItemHandler handler, ItemStack item) {
        return item.isStackable() && !(handler instanceof StoreDoor.Items) ? TOP_UP : TOP_UP + 1;
    }

    /** Where the second pass begins: at the slot the store names for the item, or at the one that took the last item into this block. */
    private static int firstSlot(PadChannel receiver, IItemHandler handler, ItemStack item, int slots) {
        int first = handler instanceof StoreDoor.Items door ? door.slotFor(item) : receiver.slotHint();
        return first >= 0 && first < slots ? first : 0;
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
                                int budget,
                                @Nullable NetworkLedger ledger) {
        budget = Math.min(budget, sender.amount());
        if (budget <= 0 || receivers.isEmpty()) {
            return 0;
        }
        int carried = 0;
        // Tank by tank: a plain drain offers whatever the block's first tank holds, and a pad
        // filtered to the lava in the second would wait on the water in the first for ever.
        List<FluidStack> shown = fluidsIn(source);
        for (int each = 0; each < shown.size() && budget > 0; each++) {
            int moved = sendFluid(sender, distribution, source,
                    source.drain(shown.get(each).copyWithAmount(budget), IFluidHandler.FluidAction.SIMULATE),
                    receivers, channel, budget, ledger);
            budget -= moved;
            carried += moved;
        }
        if (shown.isEmpty()) {
            // A block that shows no tank and gives when asked: an endless source, a wrapper.
            carried += sendFluid(sender, distribution, source,
                    source.drain(budget, IFluidHandler.FluidAction.SIMULATE),
                    receivers, channel, budget, ledger);
        }
        return carried;
    }

    /**
     * The different fluids in a block's tanks, each once: a drain by stack reaches every tank with it, and the entry's Amount
     * went out twice. Read before anything is drained: a Stratum Tank drops the layer that ran out, those above it move down
     * a number, and a walk that drains on its way passed over the next one.
     */
    private static List<FluidStack> fluidsIn(IFluidHandler source) {
        int tanks = source.getTanks();
        List<FluidStack> fluids = List.of();
        for (int tank = 0; tank < tanks; tank++) {
            FluidStack held = source.getFluidInTank(tank);
            if (held.isEmpty() || isAmong(fluids, held)) {
                continue;
            }
            if (fluids.isEmpty()) {
                fluids = List.of(held.copyWithAmount(1));
            } else {
                fluids = new ArrayList<>(fluids);
                fluids.add(held.copyWithAmount(1));
            }
        }
        return fluids;
    }

    private static boolean isAmong(List<FluidStack> fluids, FluidStack held) {
        for (FluidStack fluid : fluids) {
            if (FluidStack.isSameFluidSameComponents(fluid, held)) {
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
                                 @Nullable NetworkLedger ledger) {
        FilterRule rule = available.isEmpty() ? FilterRule.STOP : sender.fluidRule(available, PadAction.OUT);
        if (!rule.passes()) {
            return 0;
        }
        budget = Math.min(Math.min(budget, available.getAmount()), sender.surplusAmount(available, source));
        budget = rule.amount() > 0 ? Math.min(budget, rule.amount()) : budget;
        if (budget <= 0) {
            return 0;
        }
        Turns turns = new Turns(distribution, receivers, TransferKind.FLUID);
        int carried = 0;

        for (int index = turns.next(budget); index >= 0; index = turns.next(budget)) {
            PadFace receiver = receivers.get(index);
            IFluidHandler handler = receiver.targetFluids();
            if (handler == null || OneStore.isItsOwnSystem(sender, handler)) {
                continue;
            }
            boolean one = OneStore.areOne(source, handler);
            if (one && (handler.getTanks() < 2 || handler instanceof StoreDoor)) {
                continue;
            }
            PadChannel link = receiver.link(channel, TransferKind.FLUID);
            if (!link.allowsFluid(available, PadAction.IN)) {
                continue;
            }
            // The receiver's own Amount is no cap: only Out is held to one (see moveItems).
            int due = (int) Math.min(budget, turns.share());
            int room = Math.min(due, link.acceptableAmount(available, handler));
            if (room <= 0) {
                continue;
            }
            int fits = handler.fill(available.copyWithAmount(room), IFluidHandler.FluidAction.SIMULATE);
            if (fits <= 0) {
                continue;
            }
            OneStore.Level before = one || sender.isOnTheBlockOf(receiver) ? OneStore.Level.of(source, available) : null;
            Object fluid = before == null ? null : List.of(available.getFluid(), available.getComponentsPatch());
            if (before != null && link.shelves().cameBack(handler, fluid, before.held())) {
                continue;
            }
            FluidStack taken = source.drain(available.copyWithAmount(fits), IFluidHandler.FluidAction.EXECUTE);
            if (taken.isEmpty()) {
                // The source will not give what it showed; the next receiver would find the same.
                break;
            }
            FluidStack refused = Movers.give(handler, taken);
            int accepted = taken.getAmount() - refused.getAmount();
            if (!refused.isEmpty()) {
                // There is no floor for a fluid: what neither end takes back here is gone, and
                // only a block that breaks the promise of its own single simulated fill gets here.
                Movers.lost(Movers.give(source, refused).getAmount(), BuiltInRegistries.FLUID.getKey(taken.getFluid()), handler);
            }
            if (before != null && !OneStore.Level.of(source, available).isBelow(before)) {
                // Out of a tank and into the same one: nothing was moved, and nothing is paid.
                link.shelves().rememberItCameBack(handler, fluid, before.held());
                continue;
            }
            if (accepted > 0) {
                budget -= accepted;
                carried += accepted;
                if (ledger != null) {
                    ledger.took(link, accepted);
                }
            }
            turns.offered(due, accepted);
        }
        if (ledger != null) {
            ledger.sent(sender, PadAction.OUT, available, carried);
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
                                    int calls,
                                    @Nullable NetworkLedger ledger) {
        budget = Math.min(budget, sender.amount());
        if (budget <= 0 || receivers.isEmpty()) {
            return 0;
        }
        long carried = 0;
        // As for a fluid (fluidsIn): read before anything goes, each once.
        List<ResourceLocation> shown = new ArrayList<>(1);
        for (int tank = 0; tank < source.tanks(); tank++) {
            ResourceLocation chemical = source.chemicalIn(tank);
            if (chemical != null && !shown.contains(chemical)) {
                shown.add(chemical);
            }
        }
        for (int each = 0; each < shown.size() && budget > 0; each++) {
            ResourceLocation chemical = shown.get(each);
            long moved = sendChemical(sender, distribution, source, chemical, receivers, channel, budget,
                    Math.max(calls, 1), ledger);
            budget -= moved;
            if (ledger != null) {
                ledger.sent(sender, PadAction.OUT, chemical, moved);
            }
            carried += moved;
        }
        return carried;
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
                                     @Nullable NetworkLedger ledger) {
        FilterRule rule = sender.chemicalRule(chemical, PadAction.OUT);
        if (!rule.passes()) {
            return 0;
        }
        budget = Math.min(budget, sender.surplusAmount(chemical, source));
        budget = rule.amount() > 0 ? Math.min(budget, rule.amount()) : budget;
        long aCall = budget <= 0 ? 0 : source.extract(chemical, budget, true);
        if (aCall <= 0) {
            return 0;
        }
        // What there is to share: no more than the store holds, nor than its calls can give.
        budget = Math.min(budget, Math.min(Math.max(aCall, PadChannel.amountOf(chemical, source)), aCall * calls));
        Turns turns = new Turns(distribution, receivers, TransferKind.CHEMICAL);
        long carried = 0;

        for (int index = turns.next(budget); index >= 0; index = turns.next(budget)) {
            PadFace receiver = receivers.get(index);
            ChemicalStore store = receiver.targetChemicals();
            if (store == null || OneStore.isItsOwnSystem(sender, store)) {
                continue;
            }
            boolean one = OneStore.areOne(source, store);
            if (one && store.tanks() < 2) {
                continue;
            }
            PadChannel link = receiver.link(channel, TransferKind.CHEMICAL);
            if (!link.allowsChemical(chemical, PadAction.IN)) {
                continue;
            }
            // The receiver's own Amount is no cap: only Out is held to one (see moveItems).
            long due = Math.min(budget, turns.share());
            long left = Math.min(due, link.acceptableAmount(chemical, store));
            if (turns.took() > 0) {
                left = Math.min(left, callsLeft(store.insert(chemical, Long.MAX_VALUE, true), calls, turns.took()));
            }
            OneStore.Level before = one || sender.isOnTheBlockOf(receiver) ? OneStore.Level.of(source, chemical) : null;
            if (before != null && link.shelves().cameBack(store.handler(), chemical, before.held())) {
                continue;
            }
            long arrived = 0;
            for (int call = 0; call < calls && left > 0; call++) {
                long accepted = handOver(source, store, chemical, left);
                if (accepted <= 0) {
                    break;
                }
                left -= accepted;
                arrived += accepted;
            }
            if (before != null && !OneStore.Level.of(source, chemical).isBelow(before)) {
                link.shelves().rememberItCameBack(store.handler(), chemical, before.held());
                continue;
            }
            budget -= arrived;
            carried += arrived;
            if (ledger != null) {
                ledger.took(link, arrived);
            }
            turns.offered(due, arrived);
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
            Movers.lost(over - source.insert(chemical, over, false), chemical, store);
        }
        return accepted;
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
                                  int calls,
                                  @Nullable NetworkLedger ledger) {
        if (budget <= 0 || receivers.isEmpty() || !source.canExtract()) {
            return 0;
        }
        calls = Math.max(calls, 1);
        int available = source.extractEnergy(clampToInt(budget), true);
        if (available <= 0) {
            return 0;
        }
        // What one call can draw is a tick's worth from a rate-capped source, so what an even split
        // shares is that many times over; the budget bounds it for a source that is only a store.
        long shared = distribution.splits() ? Math.min(budget, (long) available * calls) : budget;
        Turns turns = new Turns(distribution, receivers, TransferKind.ENERGY);
        long carried = 0;

        for (int index = turns.next(shared); index >= 0; index = turns.next(shared - carried)) {
            PadFace receiver = receivers.get(index);
            IEnergyStorage handler = receiver.targetEnergy();
            if (handler == null || !handler.canReceive() || OneStore.areOne(source, handler)) {
                continue;
            }
            // The share and nothing else: a receiving pad's own Amount held an untiered pad on
            // a Crystal Charger to 10,240 FE a tick out of a diamond sender's 8,388,608, and the
            // Tesla Array behind that sender filled up (the showroom, 2026-12-18).
            long due = Math.min(turns.share(), shared - carried);
            long allowance = due;
            if (turns.took() > 0) {
                allowance = Math.min(allowance, callsLeft(handler.receiveEnergy(Integer.MAX_VALUE, true), calls, turns.took()));
            }
            long before = carried;
            for (int call = 0; call < calls && budget > 0 && allowance > 0; call++) {
                int drawable = source.extractEnergy(clampToInt(Math.min(budget, allowance)), true);
                if (drawable <= 0) {
                    if (ledger != null) {
                        ledger.energyTaken(receiver.link(channel, TransferKind.ENERGY), carried - before);
                    }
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
                int accepted = Movers.give(handler, drawn);
                Movers.handBack(source, drawn - accepted, handler);
                if (accepted <= 0) {
                    break;
                }
                budget -= accepted;
                allowance -= accepted;
                carried += accepted;
            }
            if (ledger != null) {
                ledger.energyTaken(receiver.link(channel, TransferKind.ENERGY), carried - before);
            }
            turns.offered(due, carried - before);
        }
        return carried;
    }

    /**
     * What a receiver that is served a second time in one send may still be handed: a block that is
     * held to a rate a call has had some of the send's calls already, and an even split that goes
     * round again must not get it past the rate it has a tick.
     *
     * @param aCall what the block would take on one more call
     */
    private static long callsLeft(long aCall, int calls, long took) {
        long whole = aCall > Long.MAX_VALUE / calls ? Long.MAX_VALUE : aCall * calls;
        return Math.max(0, whole - took);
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
     * @param own the door of a store of ours that pushes ({@link OneStore#doorOf}): what else leads into that store gets nothing of
     *            it; null for any other block
     * @return what nobody would take
     */
    public static ItemStack pushItems(PadChannel sender,
                                      @Nullable IItemHandler own,
                                      Distribution distribution,
                                      ItemStack stack,
                                      List<PadFace> receivers,
                                      int channel,
                                      boolean simulate,
                                      @Nullable NetworkLedger ledger) {
        if (stack.isEmpty() || receivers.isEmpty() || !sender.allowsItem(stack, PadAction.PUSH)) {
            return stack;
        }
        ItemStack remaining = stack.copy();
        Turns turns = new Turns(distribution, receivers, TransferKind.ITEM);
        OneStore.Asked asked = simulate && receivers.size() > 1 ? new OneStore.Asked() : null;
        for (int index = turns.next(remaining.getCount()); index >= 0; index = turns.next(remaining.getCount())) {
            PadFace receiver = receivers.get(index);
            IItemHandler handler = receiver.targetItems();
            if (handler == null || own != null && OneStore.areOne(own, handler)) {
                continue;
            }
            PadChannel link = receiver.link(channel, TransferKind.ITEM);
            if (!link.allowsItem(remaining, PadAction.IN)) {
                continue;
            }
            int due = (int) Math.min(turns.share(), remaining.getCount());
            int promised = simulate ? (int) turns.took() : 0;
            int offered = Math.min(due, link.acceptableCount(remaining, handler) - promised);
            if (offered <= 0 || asked != null && turns.took() == 0 && asked.before(receiver, handler)) {
                continue;
            }
            ItemStack refused = simulate
                    ? promise(link, handler, remaining.copyWithCount(promised + offered))
                    : insert(link, handler, remaining.copyWithCount(offered), false);
            int accepted = Math.max(0, offered - refused.getCount());
            turns.offered(due, accepted);
            if (ledger != null) {
                ledger.took(link, accepted);
            }
            remaining.shrink(accepted);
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
        handler = opened(handler);
        FilterRule rule = at(handler, receiver.itemRule(stack, PadAction.IN));
        int slots = handler.getSlots();
        int start = firstSlot(receiver, handler, stack, slots);
        for (int pass = firstPass(handler, stack); pass < 2; pass++) {
            for (int step = 0; step < slots; step++) {
                int slot = slotAt(pass, start, step, slots);
                if (!rule.slot(slot) || pass == TOP_UP && !topsUp(handler, slot, stack)) {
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
                                @Nullable IFluidHandler own,
                                Distribution distribution,
                                FluidStack fluid,
                                List<PadFace> receivers,
                                int channel,
                                IFluidHandler.FluidAction action,
                                @Nullable NetworkLedger ledger) {
        if (fluid.isEmpty() || receivers.isEmpty() || !sender.allowsFluid(fluid, PadAction.PUSH)) {
            return 0;
        }
        int remaining = fluid.getAmount();
        int carried = 0;
        Turns turns = new Turns(distribution, receivers, TransferKind.FLUID);
        OneStore.Asked asked = action.simulate() && receivers.size() > 1 ? new OneStore.Asked() : null;
        for (int index = turns.next(remaining); index >= 0; index = turns.next(remaining)) {
            PadFace receiver = receivers.get(index);
            IFluidHandler handler = receiver.targetFluids();
            if (handler == null || own != null && OneStore.areOne(own, handler)) {
                continue;
            }
            PadChannel link = receiver.link(channel, TransferKind.FLUID);
            if (!link.allowsFluid(fluid, PadAction.IN)) {
                continue;
            }
            int due = (int) Math.min(turns.share(), remaining);
            int promised = action.simulate() ? (int) turns.took() : 0;
            int offered = Math.min(due, link.acceptableAmount(fluid, handler) - promised);
            if (offered <= 0 || asked != null && turns.took() == 0 && asked.before(receiver, handler)) {
                continue;
            }
            int accepted = Math.max(0, handler.fill(fluid.copyWithAmount(promised + offered), action) - promised);
            turns.offered(due, accepted);
            if (ledger != null) {
                ledger.took(link, accepted);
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
                                    boolean simulate,
                                    @Nullable NetworkLedger ledger) {
        if (amount <= 0 || receivers.isEmpty() || !sender.allowsChemical(chemical, PadAction.PUSH)) {
            return 0;
        }
        long remaining = amount;
        Turns turns = new Turns(distribution, receivers, TransferKind.CHEMICAL);
        OneStore.Asked asked = simulate && receivers.size() > 1 ? new OneStore.Asked() : null;
        for (int index = turns.next(remaining); index >= 0; index = turns.next(remaining)) {
            PadFace receiver = receivers.get(index);
            ChemicalStore store = receiver.targetChemicals();
            if (store == null) {
                continue;
            }
            PadChannel link = receiver.link(channel, TransferKind.CHEMICAL);
            if (!link.allowsChemical(chemical, PadAction.IN)) {
                continue;
            }
            long due = Math.min(turns.share(), remaining);
            long promised = simulate ? turns.took() : 0;
            long offered = Math.min(due, link.acceptableAmount(chemical, store) - promised);
            if (!simulate && turns.took() > 0) {
                offered = Math.min(offered, callsLeft(store.insert(chemical, Long.MAX_VALUE, true), 1, turns.took()));
            }
            if (offered <= 0 || asked != null && turns.took() == 0 && asked.before(receiver, store)) {
                continue;
            }
            long accepted = Math.max(0, store.insert(chemical, promised + offered, simulate) - promised);
            turns.offered(due, accepted);
            if (ledger != null) {
                ledger.took(link, accepted);
            }
            remaining -= accepted;
        }
        return amount - remaining;
    }

    /** @return how much of the pushed FE went somewhere */
    public static int pushEnergy(@Nullable IEnergyStorage own,
                                 Distribution distribution,
                                 int amount,
                                 List<PadFace> receivers,
                                 int channel,
                                 boolean simulate,
                                 @Nullable NetworkLedger ledger) {
        if (amount <= 0 || receivers.isEmpty()) {
            return 0;
        }
        int remaining = amount;
        int carried = 0;
        Turns turns = new Turns(distribution, receivers, TransferKind.ENERGY);
        OneStore.Asked asked = simulate && receivers.size() > 1 ? new OneStore.Asked() : null;
        for (int index = turns.next(remaining); index >= 0; index = turns.next(remaining)) {
            PadFace receiver = receivers.get(index);
            IEnergyStorage handler = receiver.targetEnergy();
            if (handler == null || !handler.canReceive() || own != null && OneStore.areOne(own, handler)
                    || asked != null && turns.took() == 0 && asked.before(receiver, handler)) {
                continue;
            }
            int due = (int) Math.min(turns.share(), remaining);
            int promised = simulate ? (int) turns.took() : 0;
            int offered = simulate || turns.took() == 0 ? due
                    : (int) Math.min(due, callsLeft(handler.receiveEnergy(Integer.MAX_VALUE, true), 1, turns.took()));
            int accepted = offered <= 0 ? 0
                    : Math.max(0, handler.receiveEnergy(promised + offered, simulate) - promised);
            turns.offered(due, accepted);
            if (ledger != null) {
                ledger.energyTaken(receiver.link(channel, TransferKind.ENERGY), accepted);
            }
            remaining -= accepted;
            carried += accepted;
        }
        return carried;
    }
}
