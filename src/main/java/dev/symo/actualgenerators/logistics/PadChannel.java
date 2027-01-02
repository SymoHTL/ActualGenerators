package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.machine.CountedItems;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.stats.Book;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;


/**
 * One pad's part in one kind on one channel: what it does with the items, the fluids or the
 * energy that colour carries.
 *
 * <p>A channel is a network-wide thing with a set of kinds (see {@link ChannelSettings}); this is
 * the pad's own business for one of them: whether it sends into the channel or receives out of it,
 * where it stands in the queue, how much it keeps in the block behind it either way, how much one send
 * carries, how long it waits between sends, what redstone each of In, Out and Push listens to
 * and how it spreads what it sends and what it passes on across the pads taking it. Every one of those is per kind, so
 * a pad can pour energy on white while it trickles items on the same colour. What it lets
 * through is a Filter item in the pad's slot for this channel and kind, which the pad holds and
 * this reads.
 */
public class PadChannel {
    public static final int MIN_PRIORITY = -64;
    public static final int MAX_PRIORITY = 64;

    /** Counts are items, millibuckets or FE; the ceilings are what the window can still show. */
    public static final int MAX_ITEMS = 9_999;
    public static final int MAX_MILLIBUCKETS = 999_000;
    public static final int MAX_ENERGY = Integer.MAX_VALUE;

    /**
     * The most a Keep holds a block at, items or millibuckets: a big Depot has room for billions.
     * Under the most a slot can show, so that a block can be seen to have reached it.
     */
    public static final int MAX_KEEP = 2_000_000_000;

    /** The longest a pad may be told to wait between sends: a minute, which is already a choice. */
    public static final int MAX_DELAY_TICKS = 1200;

    private static final long NEVER = Long.MIN_VALUE;

    private static final String KEY_INDEX = "Channel";
    private static final String KEY_KIND = "Kind";
    private static final String KEY_INSERT = "Insert";
    private static final String KEY_EXTRACT = "Extract";
    private static final String KEY_PUSH = "Push";
    private static final String KEY_PRIORITY = "Priority";
    private static final String KEY_KEEP = "Keep";
    private static final String KEY_KEEP_OUT = "KeepOut";
    private static final String KEY_AMOUNT = "Amount";
    private static final String KEY_DELAY = "Delay";
    private static final String KEY_REDSTONE_IN = "RedstoneIn";
    private static final String KEY_REDSTONE_OUT = "RedstoneOut";
    private static final String KEY_REDSTONE_PUSH = "RedstonePush";
    private static final String KEY_SPREAD = "Spread";
    private static final String KEY_SPREAD_PUSH = "SpreadPush";
    private static final String KEY_SOURCE = "Source";
    /** The shape before a link was per kind: one entry per channel with a count per kind. */
    private static final String KEY_LEGACY_KEEPS = "Keeps";
    private static final String KEY_LEGACY_AMOUNTS = "Amounts";

    private final PadFace pad;
    private final int index;
    private final TransferKind kind;

    private boolean insert;
    private boolean extract;
    private boolean push;
    private int priority;
    /** How far In fills the block behind the pad, and how much Out leaves in it. Zero is off. */
    private int keepIn;
    private int keepOut;
    /** What one send carries. Zero means the pad's tier ceiling, which is what "as much as I can" is. */
    private int amount;
    /** Ticks between sends. Zero means the pad's tier floor, which is as fast as it goes. */
    private int delay;
    /** A mode an action ({@link PadAction}): a signal that holds the sending need not hold the receiving. */
    private RedstoneMode redstoneIn;
    private RedstoneMode redstoneOut;
    private RedstoneMode redstonePush;
    /**
     * How this pad spreads across the receivers of equal priority, what it sends and what is pushed through it each
     * for itself. The sender's own, so two senders on one channel may each go their way, and set before the pad
     * is on any network like the rest of it.
     */
    private Distribution spread = Distribution.NEAREST_FIRST;
    private Distribution spreadPush = Distribution.NEAREST_FIRST;
    /** What a redstone sender reads off the block behind the pad. Nothing to the other kinds. */
    private SignalSource source = SignalSource.SIGNAL;
    /** Only ever set, by the one place that sets {@link #source} to anything but the redstone it starts with. */
    private static volatile boolean anyReadsContents;

    /**
     * When this pad last sent, or {@link #NEVER}. The wait is worked out from it with the Delay as it is
     * now, so one that is set shorter counts at once.
     */
    @NotSaved("a pad that is loaded has not sent anything")
    private long lastSentAt = NEVER;
    /** When one that has never sent may begin ({@link #startAt}), whatever Delay it is given until then. */
    @NotSaved("a pad that is loaded starts at a tick of its own")
    private long startsAt;

    /**
     * Until when this pad is left alone because its last try moved nothing, and which waking of
     * its network that try had seen: a later one ends the quiet early.
     */
    @NotSaved("a pad that is loaded has not tried anything")
    private long quietUntil;
    @NotSaved("goes with quietUntil")
    private long quietWake;
    /** How many tries in a row moved nothing. */
    @NotSaved("a pad that is loaded starts with its own wait")
    private int inVain;
    /** Past this many the wait doubles no more: twelve times over a tick is longer than any rest the config allows. */
    private static final int MOST_DOUBLINGS = 12;

    /**
     * The wait and the most a send carries, as last worked out from the pad's tier, its numbers and the config, with the
     * {@link PadFace#changes} and the {@link ServerConfig#generation} they were worked out at: a network asks every sender of
     * its when it is due on every pass, and going to the upgrade in the pad's slot for that was a sixth of what a pass took.
     */
    @NotSaved("worked out from the tier, the numbers and the config")
    private int waits;
    @NotSaved("worked out from the tier, the numbers and the config")
    private int carries;
    @NotSaved("-1 works both out again")
    private int workedOutAt = -1;
    @NotSaved("-1 works both out again")
    private int workedOutUnder = -1;

    /**
     * The turn each of the link's two spreads is at: one on with every send for round robin and even split,
     * rolled for random. Every run of receivers of one priority reads its own start off it
     * ({@link Receivers#turned}).
     */
    @NotSaved("a round begins anew with the first receiver")
    private int turnOut;
    @NotSaved("a round begins anew with the first receiver")
    private int turnPush;

    /** The receivers this link sends to, sorted; the network drops it when a pad changes. Not saved. */
    private @Nullable Receivers receivers;
    /** The slot of the block behind this pad that took the last item in, tried first for the next. */
    @NotSaved("a hint: the slots are tried from the first one again")
    private int slotHint;
    /** What is known of the slots of that block, for a pad on the same block that sends here. Not saved. */
    private @Nullable Shelves shelves;
    /** The line of what this link sent last in its network's ledger, handed in again with the next send. Not saved. */
    @Nullable Book.Line<?> counted;
    /** What went through this link each way lately, while its network's ledger is kept. Not saved. */
    @Nullable NetworkLedger.Ways ways;

    /** @param pad null for a link that is only read and written again, on no pad */
    PadChannel(@Nullable PadFace pad, int index, TransferKind kind) {
        this.pad = pad;
        this.index = index;
        this.kind = kind;
        startRedstone();
    }

    private void startRedstone() {
        redstoneIn = PadAction.IN.startsWith(kind);
        redstoneOut = PadAction.OUT.startsWith(kind);
        redstonePush = PadAction.PUSH.startsWith(kind);
    }

    PadFace pad() {
        return pad;
    }

    public int index() {
        return index;
    }

    public TransferKind kind() {
        return kind;
    }

    /** What one step of a count means for a kind: an item, a bucket, a thousand FE, an item again for stock. */
    public static int unitFor(@Nullable TransferKind kind) {
        return kind == TransferKind.ENERGY || kind != null && kind.inMillibuckets() ? 1000 : 1;
    }

    /** The most one send may be told to carry. */
    public static int ceilingFor(@Nullable TransferKind kind) {
        if (kind != null && kind.inMillibuckets()) {
            return MAX_MILLIBUCKETS;
        }
        return kind == TransferKind.ENERGY ? MAX_ENERGY : MAX_ITEMS;
    }

    // ------------------------------------------------------------------ role

    public boolean insertEnabled() {
        return insert;
    }

    public boolean extractEnabled() {
        return extract;
    }

    /** Whether what the block behind the pad pushes into it leaves on this channel. */
    public boolean pushEnabled() {
        return push;
    }

    /** Whether this pad does anything at all with this kind on the channel. */
    public boolean participates() {
        return insert || extract || push;
    }

    /**
     * The two halves are separate questions on purpose: a face that can only be one or the other
     * is the single most common complaint about wired logistics, and a pad is a face.
     */
    public void toggleInsert() {
        setRole(!insert, extract);
    }

    public void toggleExtract() {
        setRole(insert, !extract);
    }

    /**
     * PU is its own switch, not a side of EX: EX is the timed pull from the block behind the pad,
     * and a hopper there would be pulled from as well as pushing.
     */
    public void togglePush() {
        setPush(!push);
    }

    public void setPush(boolean push) {
        this.push = push && PadAction.PUSH.worksWith(kind);
        pad.changed();
    }

    public void setRole(boolean insert, boolean extract) {
        this.insert = insert;
        this.extract = extract;
        pad.changed();
    }

    /** What this link worked out of itself is no longer so. A link of a label or a text that is only being read is on no pad. */
    private void touched() {
        if (pad != null) {
            pad.touched();
        }
    }

    /** In, Out and Push off and every number as it was, without a word to the pad: for a pad being read. */
    void switchOff() {
        insert = false;
        extract = false;
        push = false;
        touched();
    }

    /** Back to nothing at all: off the channel, middle of the queue, no numbers, redstone and spread as a fresh pad has them. */
    public void clear() {
        insert = false;
        extract = false;
        push = false;
        priority = 0;
        keepIn = 0;
        keepOut = 0;
        amount = 0;
        delay = 0;
        startRedstone();
        spread = Distribution.NEAREST_FIRST;
        spreadPush = Distribution.NEAREST_FIRST;
        source = SignalSource.SIGNAL;
        pad.changed();
    }

    /** {@link #clear()} without a word to the pad: for a pad being rewritten whole, which speaks once at the end. */
    void reset() {
        insert = false;
        extract = false;
        push = false;
        priority = 0;
        keepIn = 0;
        keepOut = 0;
        amount = 0;
        delay = 0;
        startRedstone();
        spread = Distribution.NEAREST_FIRST;
        spreadPush = Distribution.NEAREST_FIRST;
        source = SignalSource.SIGNAL;
        touched();
    }

    /**
     * Every number back inside what any pad may be set to: a save and a clipboard say anything. Never inside what THIS
     * pad's tier allows, which {@link #workOut} sees to: its upgrade may be on the way with the same paste, or missing for
     * now, and a number cut to a smaller tier is lost for the pad and, over its label, for all that wear it.
     */
    private void sanitize() {
        priority = Math.clamp(priority, MIN_PRIORITY, MAX_PRIORITY);
        keepIn = Math.clamp(keepIn, 0, MAX_KEEP);
        keepOut = Math.clamp(keepOut, 0, MAX_KEEP);
        if (amount != 0) {
            amount = Math.clamp(amount, unitFor(kind), ceilingFor(kind));
        }
        if (delay != 0) {
            delay = Math.clamp(delay, 1, MAX_DELAY_TICKS);
        }
        touched();
    }

    // ------------------------------------------------------------------ numbers

    public int priority() {
        return priority;
    }

    /** Steps, and goes negative: "behind everything else" is a thing a player wants to say. */
    public void nudgePriority(int by) {
        setPriority((long) priority + by);
    }

    public void setPriority(long value) {
        priority = (int) Math.clamp(value, MIN_PRIORITY, MAX_PRIORITY);
        pad.changed();
    }

    /**
     * How much of this kind the pad keeps in the block behind it. Zero is off.
     *
     * <p>A number each way, each its own: In stops filling the block at its number, Out
     * leaves its number in it. The first is what makes a catalyst loop work, since a crafter that uses a rune without
     * consuming it needs exactly one rune and never a second. The second is a stock that is never shipped out, and
     * what a redstone sender that reads a stock calls full. A push is what the block gave away: it keeps nothing.
     */
    public int keep(PadAction action) {
        return switch (action) {
            case IN -> keepIn;
            case OUT -> keepOut;
            case PUSH -> 0;
        };
    }

    public void nudgeKeep(PadAction action, int by) {
        setKeep(action, (long) keep(action) + by);
    }

    public void setKeep(PadAction action, long value) {
        int within = (int) Math.clamp(value, 0, MAX_KEEP);
        switch (action) {
            case IN -> keepIn = within;
            case OUT -> keepOut = within;
            case PUSH -> throw new IllegalArgumentException("a push keeps nothing");
        }
        pad.changed();
    }

    /** One number both ways, for a pad that is to hold a level. */
    public void setKeep(long value) {
        setKeep(PadAction.IN, value);
        setKeep(PadAction.OUT, value);
    }

    /**
     * What one send carries, sending or receiving. Zero is stored for "as much as this pad can",
     * so a tier upgrade raises it without the player touching it again.
     *
     * <p>This and {@link #delayTicks()} are the whole speed of a pad: amount is the lot, delay is
     * the wait, and the rate a player gets is one divided by the other. There is no third knob and
     * no hidden interval underneath them. The most a send carries follows the wait: a pad set to
     * a shorter wait than it starts with sends a smaller lot, and its rate stays its tier's.
     */
    public int amount() {
        workOut();
        return carries;
    }

    /** Whether the amount is following the pad's tier rather than a number the player set. */
    public boolean amountIsAuto() {
        return amount <= 0;
    }

    public void nudgeAmount(int by) {
        setAmount((long) amount() + by);
    }

    /** At the ceiling it goes back to following the tier, so an upgrade is felt straight away. */
    public void setAmount(long value) {
        int ceiling = pad.amountCeiling(kind, delayTicks());
        int next = (int) Math.clamp(value, unitFor(kind), ceiling);
        amount = next >= ceiling ? 0 : next;
        pad.changed();
    }

    /**
     * Ticks this pad waits between sends. Zero is stored for the wait its tier starts with
     * ({@link PadFace#delayStart}); a player may set it shorter, down to {@link PadFace#delayFloor},
     * where the tier has a shorter one, and longer.
     */
    public int delayTicks() {
        workOut();
        return waits;
    }

    /** {@link #waits} and {@link #carries} anew, where the pad or the config is no longer what they were worked out from. */
    private void workOut() {
        int changes = pad.changes();
        int generation = ServerConfig.generation();
        if (workedOutAt == changes && workedOutUnder == generation) {
            return;
        }
        waits = delay <= 0 ? pad.delayStart(kind) : Math.clamp(delay, pad.delayFloor(kind), MAX_DELAY_TICKS);
        int ceiling = pad.amountCeiling(kind, waits);
        carries = amount <= 0 ? ceiling : Math.min(amount, ceiling);
        workedOutAt = changes;
        workedOutUnder = generation;
    }

    /** Whether the wait is the one the pad's tier starts with rather than a number the player set. */
    public boolean delayIsAuto() {
        return delay <= 0 || delayTicks() == pad.delayStart(kind);
    }

    public void nudgeDelay(int by) {
        setDelay((long) delayTicks() + by);
    }

    /** Set to the wait the tier starts with, it goes back to following the tier. */
    public void setDelay(long value) {
        int next = (int) Math.clamp(value, pad.delayFloor(kind), MAX_DELAY_TICKS);
        delay = next == pad.delayStart(kind) ? 0 : next;
        pad.changed();
    }

    // ------------------------------------------------------------------ redstone

    /** What one of In, Out and Push makes of the redstone that reaches the pad. */
    public RedstoneMode redstoneMode(PadAction action) {
        return switch (action) {
            case IN -> redstoneIn;
            case OUT -> redstoneOut;
            case PUSH -> redstonePush;
        };
    }

    public void setRedstoneMode(PadAction action, RedstoneMode mode) {
        switch (action) {
            case IN -> redstoneIn = mode;
            case OUT -> redstoneOut = mode;
            case PUSH -> redstonePush = mode;
        }
        pad.changed();
    }

    /**
     * Whether one of In, Out and Push may run right now: the pad is not paused and the redstone
     * that reaches it allows THAT action. Whether the action is switched on is the caller's
     * question.
     */
    public boolean canRun(PadAction action) {
        return !pad.paused() && redstoneMode(action).canRun(pad.isPowered());
    }

    /** Whether a signal reaching the pad, or one that stops, changes what this link may do as it is set. */
    boolean mindsRedstone() {
        return !pad.paused() && (insert && minds(PadAction.IN) || extract && minds(PadAction.OUT) || push && minds(PadAction.PUSH));
    }

    private boolean minds(PadAction action) {
        RedstoneMode mode = redstoneMode(action);
        return mode.canRun(true) != mode.canRun(false);
    }

    // ------------------------------------------------------------------ spread

    /** How this pad spreads what it sends, or what is pushed into it, across the receivers: a word for each. */
    public Distribution distribution(PadAction action) {
        return action == PadAction.PUSH ? spreadPush : spread;
    }

    public void setDistribution(PadAction action, Distribution distribution) {
        switch (action) {
            case OUT -> spread = distribution;
            case PUSH -> spreadPush = distribution;
            case IN -> throw new IllegalArgumentException("what comes in goes nowhere else");
        }
        pad.changed();
    }

    /** The same spread for what it sends and for what is pushed through it. */
    public void setDistribution(Distribution distribution) {
        setDistribution(PadAction.OUT, distribution);
        setDistribution(PadAction.PUSH, distribution);
    }

    // ------------------------------------------------------------------ what a redstone sender reads

    /**
     * Whether any pad was ever set to read what its block holds since the game started. A chest tells the blocks around it of
     * every item that goes in or out, four times a send, and until one such pad is there not one of them has to be looked up for it.
     */
    static boolean isAnyReadingContents() {
        return anyReadsContents;
    }

    private void takeSource(SignalSource wanted) {
        source = wanted;
        if (wanted != SignalSource.SIGNAL) {
            anyReadsContents = true;
        }
    }

    /** What this link reads off the block behind the pad when it sends redstone. */
    public SignalSource signalSource() {
        return source;
    }

    public void setSignalSource(SignalSource source) {
        takeSource(source);
        pad.changed();
    }

    // ------------------------------------------------------------------ when it sends

    /**
     * Whether this pad is tried now: its wait is over, and it is not lying quiet after a try that
     * moved nothing. A pad that has never sent is due at once ({@link #startAt} for one out of a save), and so is a quiet one whose network
     * was woken since ({@code wake} is the network's count of that).
     */
    public boolean dueAt(long time, long wake) {
        return time >= nextSendAt() && (time >= quietUntil || wake != quietWake);
    }

    /**
     * Where the clock is ours to set, pads get to work in every so many ticks and not in those between. All in one tick are one long
     * tick; each in one of its own cost 3 to 16 % more on average, since the first of every tick finds the processor's caches cold
     * ({@code knowledge/pipe-benchmark.md}). The waits of all tiers but the fastest are so many ticks or a few times that.
     */
    public static final int GROUP_TICKS = 5;

    /**
     * Its pad was loaded at that time. Pads that were loaded in one tick, each due at once, would send in one tick for ever: every time
     * their wait comes round. So the first send after a load is at a tick of the pad's own, sooner than its wait and than {@code longest},
     * and for one that waits long in a group of them ({@link #GROUP_TICKS}).
     * It is counted from the load and not from the first look, or a pad that is held by redstone would miss its first short pulse.
     *
     * @param own a number that is another one for every pad
     */
    public void startAt(long time, int own, int longest) {
        int within = Math.min(delayTicks(), longest);
        long first = time + Math.floorMod(own, within);
        if (within > GROUP_TICKS) {
            first -= Math.floorMod(first, GROUP_TICKS);
            if (first < time) {
                first += within - within % GROUP_TICKS;
            }
        }
        startsAt = first;
    }

    /** What it waited for is here: one that has not sent since it was loaded does not stand back for the others any longer. */
    void startNow() {
        startsAt = 0;
    }

    private long nextSendAt() {
        return lastSentAt == NEVER ? startsAt : lastSentAt + delayTicks();
    }

    /** When this pad is next tried, for the network to sleep until. */
    public long nextTryAt(long wake) {
        return wake != quietWake ? nextSendAt() : Math.max(nextSendAt(), quietUntil);
    }

    /** Records an attempt: the wait starts again whether anything moved or not. */
    public void sentAt(long time) {
        lastSentAt = time;
        quietUntil = 0;
    }

    /** The attempt moved something: the next one that does not is tried again after the pad's own wait. */
    public void movedSomething() {
        inVain = 0;
    }

    /**
     * The attempt moved nothing. Nothing tells a pad when a chest far away has something in it again or a machine
     * has room, so it looks again: first after its own wait, then after twice as long each time, and at most
     * {@code longest} ticks later, or its own wait where that is longer. A pad that feeds a machine which takes a
     * stack at a time is back in time, and one with nothing to do for long looks seldom. A network that is woken has
     * it tried at once, and the doubling goes on from there. The quiet is this pad's own; the other senders of its
     * network keep their clocks.
     *
     * <p>Those that rest the longest, and longer than their own wait, look again in a tick of their channel's: a base full to the brim was loaded or woken in one tick, and all
     * of it would look in one tick from there on. The senders of one channel keep together, for what a full store refused the first of them
     * the others need not ask.
     *
     * @param together a number for every network, channel and kind, each a few times {@link #GROUP_TICKS}
     */
    public void movedNothing(int longest, long wake, int together) {
        long rest = Math.min(longest, (long) delayTicks() << inVain);
        quietUntil = lastSentAt + rest;
        if (rest == longest) {
            quietUntil -= Math.floorMod(quietUntil + together, longest);
        }
        quietWake = wake;
        inVain = Math.min(inVain + 1, MOST_DOUBLINGS);
    }

    // ------------------------------------------------------------------ filter

    /** The Filter item in this channel's slot for this kind on the pad, or nothing. */
    public ItemStack filter() {
        return pad.filter(index, kind);
    }

    /**
     * Whether this pad will handle a stack for one of its actions. No filter, or a blank one,
     * means anything; otherwise the entries that count for that action decide.
     */
    public boolean allowsItem(ItemStack stack, PadAction action) {
        return itemRule(stack, action).passes();
    }

    public boolean allowsFluid(FluidStack fluid, PadAction action) {
        return fluidRule(fluid, action).passes();
    }

    public boolean allowsChemical(ResourceLocation chemical, PadAction action) {
        return chemicalRule(chemical, action).passes();
    }

    /** All the filter says about a stack for one of the pad's actions: whether it goes, how much of it, and through which slots. */
    FilterRule itemRule(ItemStack stack, PadAction action) {
        return FilterItem.itemRule(filter(), stack, action);
    }

    FilterRule fluidRule(FluidStack fluid, PadAction action) {
        return FilterItem.fluidRule(filter(), fluid, action);
    }

    FilterRule chemicalRule(ResourceLocation chemical, PadAction action) {
        return FilterItem.chemicalRule(filter(), chemical, action);
    }

    // ------------------------------------------------------------------ keep, both ways

    /** What the block keeps of a thing: what its filter entry says, and without a word there the pad's own Keep of that way; nought for none. */
    int keepUnder(FilterRule rule, PadAction action) {
        return rule.keep() > 0 ? rule.keep() : keep(action);
    }

    /** How many more of this item a receiving pad may put into its block. */
    public int acceptableCount(ItemStack stack, IItemHandler target) {
        int keep = keepUnder(itemRule(stack, PadAction.IN), PadAction.IN);
        return keep <= 0 ? Integer.MAX_VALUE : roomUnder(keep, CountedItems.in(target, stack));
    }

    /** How many of this item a sending pad may still take out of its block. */
    public int surplusCount(ItemStack stack, IItemHandler source) {
        int keep = keepUnder(itemRule(stack, PadAction.OUT), PadAction.OUT);
        return keep <= 0 ? Integer.MAX_VALUE : surplusOver(keep, CountedItems.in(source, stack));
    }

    /** How many more may go into a block that is to hold {@code keep} and holds {@code held}. */
    static int roomUnder(int keep, long held) {
        return Math.clamp(keep - held, 0, Integer.MAX_VALUE);
    }

    /** How many may come out of a block that is to keep {@code keep} and holds {@code held}. */
    static int surplusOver(int keep, long held) {
        return Math.clamp(held - keep, 0, Integer.MAX_VALUE);
    }

    /** How much more of this fluid a receiving pad may put into its block, in millibuckets. */
    public int acceptableAmount(FluidStack fluid, IFluidHandler target) {
        int keep = keepUnder(fluidRule(fluid, PadAction.IN), PadAction.IN);
        return keep <= 0 ? Integer.MAX_VALUE : roomUnder(keep, amountOf(fluid, target));
    }

    /** How much of this fluid a sending pad may still drain out of its block. */
    public int surplusAmount(FluidStack fluid, IFluidHandler source) {
        int keep = keepUnder(fluidRule(fluid, PadAction.OUT), PadAction.OUT);
        return keep <= 0 ? Integer.MAX_VALUE : surplusOver(keep, amountOf(fluid, source));
    }

    /** How much more of this chemical a receiving pad may put into its block, in millibuckets. */
    public long acceptableAmount(ResourceLocation chemical, ChemicalStore target) {
        int keep = keepUnder(chemicalRule(chemical, PadAction.IN), PadAction.IN);
        return keep <= 0 ? Long.MAX_VALUE : Math.max(0, keep - amountOf(chemical, target));
    }

    /** How much of this chemical a sending pad may still take out of its block. */
    public long surplusAmount(ResourceLocation chemical, ChemicalStore source) {
        int keep = keepUnder(chemicalRule(chemical, PadAction.OUT), PadAction.OUT);
        return keep <= 0 ? Long.MAX_VALUE : Math.max(0, amountOf(chemical, source) - keep);
    }

    /** The system the block behind this pad is a way into, or null. */
    @Nullable SystemStore system() {
        return pad.targetSystem();
    }

    /** Whether both pads work on one block. */
    boolean isOnTheBlockOf(PadFace other) {
        return OneStore.areOnOneBlock(pad, other);
    }

    Shelves shelves() {
        if (shelves == null) {
            shelves = new Shelves();
        }
        return shelves;
    }

    /** The last resort of a send neither end will hold; see {@link PadFace#spill}. */
    void spill(ItemStack stack) {
        pad.spill(stack);
    }

    static long amountOf(FluidStack fluid, IFluidHandler handler) {
        if (handler instanceof SystemFluids whole) {
            return whole.system().held(fluid);
        }
        long held = 0;
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            FluidStack inTank = handler.getFluidInTank(tank);
            if (FluidStack.isSameFluidSameComponents(inTank, fluid)) {
                held += inTank.getAmount();
            }
        }
        return held;
    }

    static long amountOf(ResourceLocation chemical, ChemicalStore store) {
        if (store instanceof SystemChemicals whole) {
            return whole.system().heldOfChemical(chemical);
        }
        long held = 0;
        for (int tank = 0; tank < store.tanks(); tank++) {
            if (chemical.equals(store.chemicalIn(tank))) {
                held += store.amountIn(tank);
            }
        }
        return held;
    }

    // ------------------------------------------------------------------ round robin

    @Nullable Receivers receivers() {
        return receivers;
    }

    void setReceivers(@Nullable Receivers receivers) {
        this.receivers = receivers;
    }

    int slotHint() {
        return slotHint;
    }

    void setSlotHint(int slot) {
        slotHint = slot;
    }

    /** The turn this send is at, and one on for the next. */
    public int takeTurn(PadAction action) {
        int turn = peekTurn(action);
        setTurn(action, turn == Integer.MAX_VALUE ? 0 : turn + 1);
        return turn;
    }

    /**
     * The turn without moving it along: for a simulated push, which must land where the real one
     * will. A hopper simulates before it moves, and a turn that advanced for both put every item
     * on the same receiver.
     */
    public int peekTurn(PadAction action) {
        return action == PadAction.PUSH ? turnPush : turnOut;
    }

    private void setTurn(PadAction action, int turn) {
        if (action == PadAction.PUSH) {
            turnPush = turn;
        } else {
            turnOut = turn;
        }
    }

    /**
     * The turn random is at, then rolls the next one. The roll comes after for the same reason
     * the turn is peeked: the simulated push and the real one must agree.
     */
    public int takeRandomTurn(PadAction action, RandomSource random) {
        int turn = peekTurn(action);
        setTurn(action, random.nextInt() & Integer.MAX_VALUE);
        return turn;
    }

    // ------------------------------------------------------------------ persistence

    /** Whether there is anything here worth writing down. Most of a pad's are blank. */
    public boolean isBlank() {
        return !insert && !extract && !push && priority == 0 && keepIn == 0 && keepOut == 0 && amount == 0 && delay == 0
                && redstoneIn == PadAction.IN.startsWith(kind) && redstoneOut == PadAction.OUT.startsWith(kind)
                && redstonePush == PadAction.PUSH.startsWith(kind) && spread == Distribution.NEAREST_FIRST
                && spreadPush == Distribution.NEAREST_FIRST
                && source == SignalSource.SIGNAL;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putByte(KEY_INDEX, (byte) index);
        tag.putByte(KEY_KIND, (byte) kind.ordinal());
        tag.putBoolean(KEY_INSERT, insert);
        tag.putBoolean(KEY_EXTRACT, extract);
        tag.putBoolean(KEY_PUSH, push);
        tag.putInt(KEY_PRIORITY, priority);
        tag.putInt(KEY_KEEP, keepIn);
        tag.putInt(KEY_KEEP_OUT, keepOut);
        tag.putInt(KEY_AMOUNT, amount);
        tag.putInt(KEY_DELAY, delay);
        tag.putByte(KEY_REDSTONE_IN, (byte) redstoneIn.ordinal());
        tag.putByte(KEY_REDSTONE_OUT, (byte) redstoneOut.ordinal());
        tag.putByte(KEY_REDSTONE_PUSH, (byte) redstonePush.ordinal());
        tag.putByte(KEY_SPREAD, (byte) spread.ordinal());
        tag.putByte(KEY_SPREAD_PUSH, (byte) spreadPush.ordinal());
        tag.putByte(KEY_SOURCE, (byte) source.ordinal());
        return tag;
    }

    public static int indexOf(CompoundTag tag) {
        return tag.getByte(KEY_INDEX);
    }

    /** The kind an entry is for, or null for one written when a link was per channel. */
    public static @Nullable TransferKind kindOf(CompoundTag tag) {
        return tag.contains(KEY_KIND, Tag.TAG_BYTE) ? TransferKind.byOrdinal(tag.getByte(KEY_KIND)) : null;
    }

    /**
     * Reads an entry, this kind's count out of a per-channel one, so an old pad keeps its numbers. One written while
     * Keep and spread were one word for both ways has that word both ways.
     */
    public void load(CompoundTag tag) {
        insert = tag.getBoolean(KEY_INSERT);
        extract = tag.getBoolean(KEY_EXTRACT);
        push = tag.getBoolean(KEY_PUSH) && PadAction.PUSH.worksWith(kind);
        priority = tag.getInt(KEY_PRIORITY);
        keepIn = tag.contains(KEY_KEEP, Tag.TAG_INT) ? tag.getInt(KEY_KEEP) : legacyCount(tag, KEY_LEGACY_KEEPS);
        keepOut = tag.contains(KEY_KEEP_OUT, Tag.TAG_INT) ? tag.getInt(KEY_KEEP_OUT) : keepIn;
        amount = tag.contains(KEY_AMOUNT, Tag.TAG_INT) ? tag.getInt(KEY_AMOUNT) : legacyCount(tag, KEY_LEGACY_AMOUNTS);
        delay = tag.getInt(KEY_DELAY);
        redstoneIn = savedMode(tag, KEY_REDSTONE_IN, PadAction.IN);
        redstoneOut = savedMode(tag, KEY_REDSTONE_OUT, PadAction.OUT);
        redstonePush = savedMode(tag, KEY_REDSTONE_PUSH, PadAction.PUSH);
        spread = tag.contains(KEY_SPREAD, Tag.TAG_BYTE) ? Distribution.byOrdinal(tag.getByte(KEY_SPREAD)) : Distribution.NEAREST_FIRST;
        spreadPush = tag.contains(KEY_SPREAD_PUSH, Tag.TAG_BYTE) ? Distribution.byOrdinal(tag.getByte(KEY_SPREAD_PUSH)) : spread;
        takeSource(SignalSource.byOrdinal(tag.getByte(KEY_SOURCE)));
        sanitize();
    }

    /** An action's mode out of an entry; one that says nothing has the mode a fresh pad starts with. */
    private RedstoneMode savedMode(CompoundTag tag, String key, PadAction action) {
        return tag.contains(key, Tag.TAG_BYTE) ? RedstoneMode.byOrdinal(tag.getByte(key)) : action.startsWith(kind);
    }

    private int legacyCount(CompoundTag tag, String key) {
        int[] saved = tag.getIntArray(key);
        return kind.ordinal() < saved.length ? saved[kind.ordinal()] : 0;
    }
}
