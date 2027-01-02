package dev.symo.actualgenerators.machine;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.client.ClientHooks;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.item.TierUpgradeItem;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.WorldThing;
import dev.symo.actualgenerators.menu.WindowBlock;
import dev.symo.actualgenerators.network.ClientTag;
import dev.symo.actualgenerators.network.WorkLightPayload;
import dev.symo.actualgenerators.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * The chassis every machine and generator in the mod is built on.
 *
 * <p>It owns the parts that are identical everywhere: the FE buffer, the upgrade slots, the
 * per-face input/output configuration, the redstone mode and the overclock ramp. Subclasses
 * supply only what makes them different, by implementing {@link #tickWork}.
 *
 * <p>Ticking is deliberately lazy. A machine that finds no work backs off and only looks
 * again every few ticks, and neighbour lookups go through {@link BlockCapabilityCache} so
 * nothing rescans the world. Anything that could give a sleeping machine something to do
 * calls {@link #wake()}.
 */
public abstract class MachineBlockEntity extends BlockEntity implements Clearable {
    protected static final String KEY_ENERGY = "Energy";
    private static final String KEY_UPGRADES = "Upgrades";
    private static final String KEY_TIER = "Tier";
    private static final String KEY_SIDES = "Sides";
    private static final String KEY_REDSTONE = "RedstoneMode";
    private static final String KEY_OVERCLOCK = "Overclock";
    private static final String KEY_WORKING = "Working";
    private static final String KEY_FILTER = "Filter";
    private static final String KEY_KEPT = "KeptFilter";
    /** In what a client is sent and never in a save. */
    private static final String KEY_LIT = "Lit";

    protected final MachineEnergyStorage energy;
    protected final UpgradeInventory upgrades;
    protected final SideConfig sideConfig;
    protected final OverclockState overclock = new OverclockState();

    protected RedstoneMode redstoneMode = RedstoneMode.ALWAYS;

    // Suppliers rather than captured values: a config reload must reach machines that are
    // already placed, and applyUpgrades() re-reads these whenever the tuning changes.
    private final LongSupplier baseCapacity;
    private final IntSupplier baseTransferRate;

    /** A neighbour that is another one, its chunk coming or going included, ends the rest of a machine that rests on it ({@link #hasASourceToAsk}). */
    @NotSaved("the neighbours are asked again")
    private final Beside beside = new Beside(this::endRest);

    /**
     * The block's own grade, apart from the upgrade queue: one tier item, or nothing. Only machines
     * that say so take one ({@link #acceptsTier()}); its numbers come from {@link MachineTier}.
     */
    private final ItemStackHandler tierSlot = new LazySlots(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.isEmpty() || (acceptsTier() && stack.getItem() instanceof TierUpgradeItem);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            onUpgradesChanged();
            syncToClients();
        }
    };

    /** The Filter of a machine that works on the world; null for every other. */
    private final @Nullable WorldFilter worldFilter = takesAFilter() ? new WorldFilter(this) : null;
    /** The Filter for the drops of such a machine; null for one whose work drops nothing. */
    private final @Nullable KeptFilter keptFilter = sortsItsDrops() ? new KeptFilter(this) : null;

    private MachineTuning appliedTuning = MachineTuning.DEFAULT;
    /**
     * The redstone the machine last heard. Read when it is placed, when a neighbour changes and
     * on its first tick after a load ({@link #powerUnread}): a save would be a lie about a lever
     * moved while the chunk was away, and without the read a machine set to run with a signal
     * stood still beside a lever that was on after every relog (2026-12-13).
     */
    @NotSaved("read from the world again on the first tick after a load")
    private boolean powered;
    /**
     * Why the machine is not working, said by the tick that did no work ({@link #stop}) and kept
     * through the back-off after it; {@link Halt#NONE} while it works. The window, Jade and the
     * tests read it, so "nothing happens" always comes with what it waits for.
     */
    @NotSaved("said again by the first tick after a load that does no work")
    private Halt halt = Halt.NONE;
    /**
     * The reason of the last stop that cut WORK short, and the game time it stays said until
     * ({@link #halt()}): written on the tick a working machine stops, compared by whoever looks,
     * never counted down. A machine that works one tick and is starved the next would otherwise
     * say its reason and nothing by turns, ten times a second; so a reason is held for one second.
     */
    @NotSaved("a second of what the status line says: the next stop that cuts work short sets it again")
    private Halt cutShort = Halt.NONE;
    @NotSaved("the game time cutShort is said until: a second of what the status line says")
    private long saidUntil;
    /**
     * How long a setting a player turns has to stand before the machine goes by it, where what it does cannot be taken back: the
     * button goes through the ones between, and a notch of the wheel is a quarter of a second.
     */
    public static final int SETTLE_TICKS = 20;
    @NotSaved("the game time a setting turned by hand counts from: whoever turned it is a second further after a load")
    private long settledAt;
    @NotSaved("true on every load, so the first tick reads the redstone again")
    private boolean powerUnread = true;
    private boolean working;
    @NotSaved("the auto-I/O clock: a load starts with a pass")
    private int autoIoCooldown;
    @NotSaved("the auto-I/O clock: a load starts with a pass")
    private int ticksSinceAutoIo;
    /** Faces whose neighbour takes or gives power a tick's worth a tick: served every tick. */
    @NotSaved("found again by the first pass that moves something; never saved (PerTickDoors)")
    private final PerTickDoors perTick = new PerTickDoors();
    /** The same for a tank: faces whose neighbour is a pipe that takes its rate a tick. */
    @NotSaved("found again by the first pass that moves something; never saved (PerTickDoors)")
    private final PerTickDoors perTickFluid = new PerTickDoors();
    @NotSaved("the idle back-off: a load starts awake and looks for work at once")
    private int workCooldown;
    /** What the machine's own work put into its buffer and took out of it, a count a tick. */
    @NotSaved("a reading of the last tick: counted again from the first tick of work after a load")
    private final EnergyMeter worked = new EnergyMeter();
    @NotSaved("the game time of this block's newest tick, which says what tick a figure is of: set by the first tick after a load")
    private long tickedAt = -1;
    @NotSaved("the game time of the next beat of the work sound: a machine at work says so again at once after a load")
    private long nextBeat;
    @NotSaved("told a client with the block; a machine that works says so on its first tick")
    private boolean lit;
    @NotSaved("the game time its lights go out at, unless it works again before")
    private long litUntil;
    @NotSaved("what traffic() said a tick ago")
    private long trafficSeen;
    @NotSaved("false until the first tick has read it: what a save brings is no traffic")
    private boolean trafficKnown;
    @NotSaved("the game time of the last tick before its rest, or -1: a load ticks every block, at rest or not")
    private long restsSince = -1;
    /** Whether it went to rest with no store of FE beside it to draw from: one that comes ends the rest, so until then its own FE does not. */
    @NotSaved("of a rest, and no machine is loaded at rest")
    private boolean restsWhateverItHolds;
    /** Whether {@link AtRest} has it on the list of those whose lights go out one day; its alone to set. */
    @NotSaved("of a rest, and no machine is loaded at rest")
    boolean waitsForDark;
    /** Whether a block beside it wants to hear of its FE and of its progress ({@link WhoListens}), and until when that is taken as it was found. */
    @NotSaved("looked up again")
    private boolean isListenedTo;
    @NotSaved("looked up again")
    private long listenedUntil = Long.MIN_VALUE;
    @NotSaved("the game time each strike of this machine was heard at last: a second later it is heard again")
    private @Nullable Map<SoundEvent, Long> struckAt;

    protected MachineBlockEntity(BlockEntityType<?> type,
                                 BlockPos pos,
                                 BlockState state,
                                 LongSupplier baseCapacity,
                                 IntSupplier baseTransferRate,
                                 SideConfig defaultSides) {
        super(type, pos, state);
        this.baseCapacity = baseCapacity;
        this.baseTransferRate = baseTransferRate;
        this.sideConfig = defaultSides;
        this.upgrades = new UpgradeInventory(this::acceptsUpgrade, this::maxUpgrades, this::onUpgradesChanged);

        int rate = baseTransferRate.getAsInt();
        this.energy = new MachineEnergyStorage(baseCapacity.getAsLong(), rate, rate,
                this::onEnergyChanged, this::onBufferHasRoom, this::wake);
        this.energy.isOverOnce(this::isRemoved);
    }

    // ------------------------------------------------------------------ subclass contract

    /**
     * Runs one tick of whatever this machine does.
     *
     * @return true if it did useful, powered work — that is what feeds the overclock ramp
     */
    protected abstract boolean tickWork(ServerLevel level, BlockPos pos, BlockState state);

    /** Slots this machine wants emptied into neighbours on output faces. */
    protected @Nullable IItemHandler autoOutputHandler() {
        return null;
    }

    /** Slots this machine wants filled from neighbours on input faces. */
    protected @Nullable IItemHandler autoInputHandler() {
        return null;
    }

    /** The tank this machine holds, or null for the many that hold none. The faces gate it by their fluid mode. */
    protected @Nullable IFluidHandler fluidTank() {
        return null;
    }

    /** The base FE/t this machine consumes or produces before any scaling. */
    protected abstract int baseEnergyPerTick();

    /**
     * Which upgrade types this machine has any use for. Slots refuse the rest.
     *
     * <p>Most machines take all four. A generator whose output the world dictates — depth,
     * weather, sunlight — takes only energy upgrades, because speed and overclocking would
     * hand it free power rather than trading fuel for it.
     */
    public boolean acceptsUpgrade(UpgradeType type) {
        return true;
    }

    /**
     * Whether a tier goes in. Off by default and on for processing machines only: a tier makes a
     * block faster at the same price per operation, which on a generator would be free FE.
     */
    public boolean acceptsTier() {
        return false;
    }

    public ItemStackHandler tierSlot() {
        return tierSlot;
    }

    /** The grade of this block, from the tier item in its slot. */
    public MachineTier tier() {
        return TierUpgradeItem.tierOf(tierSlot.getStackInSlot(0));
    }

    /**
     * True for a generator whose ramp is a warm-up towards its rating rather than an overclock
     * past it. Such a generator burns no fuel, so it cannot trade efficiency for speed; instead
     * it starts below what it is worth and climbs to it while it keeps running.
     */
    public boolean usesWarmupRamp() {
        return false;
    }

    /**
     * Whether there is a ramp to climb: what warms up, and what takes overclock upgrades. The one
     * answer for its window and for a look at it; everything else never leaves a single speed.
     */
    public boolean hasRamp() {
        return usesWarmupRamp() || acceptsUpgrade(UpgradeType.OVERCLOCK);
    }

    /** Output scale from the ramp: below one while warming up, exactly one for everything else. */
    public double warmupMultiplier() {
        MachineTuning tuning = tuning();
        return usesWarmupRamp() ? tuning.warmupMultiplier(overclock.progress(tuning)) : 1.0;
    }

    /** Scales a rating by the warm-up ramp, never quite to nothing while there is work. */
    protected int warmed(int rated) {
        if (rated <= 0) {
            return 0;
        }
        return Math.max(1, (int) Math.round(rated * warmupMultiplier()));
    }

    /**
     * Anything this machine has worked out for itself that a config card should carry along with
     * the rest of the setup — the Resonance Crusher's calibrated frequencies, for instance.
     *
     * <p>Strings rather than anything structured: a card is a snapshot, not a save file, and every
     * machine that has learned something so far has learned a list of ids.
     */
    public java.util.List<String> learned() {
        return java.util.List.of();
    }

    /** Takes on what another machine of the same kind had learned. */
    public void applyLearned(java.util.List<String> learned) {
    }

    /** How a card from before {@link #onCard} has an area and a mode among what a machine learned. */
    protected static final String CARD_AREA = "area=";
    protected static final String CARD_MODE = "mode=";
    /** How a machine that learns blocks says one among what it {@link #learned()}. */
    protected static final String CARD_KIND = "kind=";

    /**
     * What of this machine a Config Card carries, beyond its sides, its redstone button and what it {@link #learned()}: one
     * line for each setting, each slot with an upgrade or a Filter, and each slot whose goods stay behind. A machine with one of
     * its own overrides this and says {@code super} first. Gate: {@code MachineCardTests.aCopyIsTheMachineItWasCopiedFrom}.
     */
    protected void onCard(CardContents card) {
        for (UpgradeType type : UpgradeType.all()) {
            if (acceptsUpgrade(type)) {
                card.upgrades(type.name().toLowerCase(Locale.ROOT), upgrades, type.ordinal());
            }
        }
        if (acceptsTier()) {
            card.upgrades("tier", tierSlot, 0);
        }
        if (worldFilter != null) {
            card.filter("filter", worldFilter, 0);
        }
        if (keptFilter != null) {
            card.filter("kept", keptFilter, 0);
        }
    }

    /**
     * How far along the operation in progress is, from 0 to 1, or a negative number for a machine
     * that has no such thing to show.
     *
     * <p>Lives on the machine rather than in a menu because a window is not the only thing that
     * asks: a Jade tooltip reports the same figure without anything being open.
     */
    public double progressFraction() {
        return -1;
    }

    /** How many upgrades of a type this machine will count — and therefore accept. */
    public int maxUpgrades(UpgradeType type) {
        return acceptsUpgrade(type) ? tuning().maxUpgrades(type) : 0;
    }

    /**
     * FE/t this machine moved on its own account: what its work put into its buffer less what
     * it took out on ONE tick, {@link #shownTick}. Above nought it is making, below it is
     * spending, and it is nought for a tick that did no work, whatever stopped it. Until
     * 2026-12-19 it was the mean over the last twenty ticks; a figure in FE/t is one tick's, as
     * in other mods, never a second added up. Nothing is sent for it: a window that is open
     * reads it, and a machine fed every other tick shows its rate and nought in turn.
     *
     * <p>MEASURED, never worked out: every FE of work goes through {@link #make},
     * {@link #spend} or {@link #pay}, which count it. Until 2026-12-19 each machine said what
     * it WOULD move: a generator on a full buffer showed its whole rating, a plant without
     * power its whole price, and a fitted Crystal Charger the charge its crystal still lacked,
     * 300,000,000 FE/t for a lithium crystal, and none of them read 0 while nothing moved. What
     * passes through a face is no work and is not counted. Gate: the shown figure of every
     * row of {@code EnergyBalanceTests}, working and standing still.
     */
    public int displayedEnergyRate() {
        if (level == null) {
            return 0;
        }
        return (int) Math.clamp(worked.at(level.getGameTime(), shownTick()), Integer.MIN_VALUE, Integer.MAX_VALUE);
    }

    /**
     * The tick a per-tick figure is of: this one once the block has ticked in it, the one
     * before until then. A window asks before the block entities of its tick have had their
     * turn (the player's own tick sends the window's numbers), and a tick still to come has
     * moved nothing; whatever asks after them (Jade, a test) gets the tick just done.
     */
    protected final long shownTick() {
        long now = level.getGameTime();
        return tickedAt == now ? now : now - 1;
    }

    /** FE the machine made by its own work: into the buffer and into the figure its window shows. Returns what fit. */
    protected final long make(long fe) {
        long made = energy.generate(fe);
        count(made);
        return made;
    }

    /**
     * One tick of an operation that burns something for power: pays {@code due} and says how much of the
     * operation that was. With room for a part of it only that part is burned. Until 2026-12-30 the whole
     * tick was, whatever fitted, and behind a consumer that drew less than the generator made most of an
     * item was gone for nothing.
     *
     * @param progress how much of the operation is burned already: after ticks that were paid in part, the last one
     *                 pays for what is left of it alone
     */
    protected final int burn(long due, int baseTicks, int progress) {
        int share = tickOf(baseTicks);
        return burn(due, share, progress, progress % share != 0);
    }

    /**
     * The same where a tick does {@code share} of the operation, more than a whole one where it is over within the tick.
     *
     * @param exact whether the last tick pays for what is left of the operation alone
     */
    protected final int burn(long due, long share, int progress, boolean exact) {
        int left = WHOLE_OPERATION - progress;
        if (left < share && exact) {
            due = Math.max(1, (long) (due * ((double) left / share)));
            share = left;
        }
        long made = make(due);
        return (int) (made >= due ? share : Math.ceil(share * ((double) made / due)));
    }

    /** FE the machine's own work took, where {@link #pay} does not fit: out of the buffer and into the figure. Returns what was spent. */
    protected final long spend(long fe) {
        long spent = energy.consume(fe);
        count(-spent);
        return spent;
    }

    private void count(long fe) {
        if (level != null) {
            worked.add(level.getGameTime(), fe);
        }
    }

    /** Buffer size before energy upgrades, so a screen can show what one more would add. */
    public long baseCapacity() {
        return baseCapacity.getAsLong();
    }

    /** Throughput before energy upgrades, for the same reason. */
    public int baseTransferRate() {
        return baseTransferRate.getAsInt();
    }

    // ------------------------------------------------------------------ derived stats

    public MachineTuning tuning() {
        return ServerConfig.tuning();
    }

    public int speedUpgrades() {
        return upgrades.count(UpgradeType.SPEED);
    }

    public int overclockUpgrades() {
        return upgrades.count(UpgradeType.OVERCLOCK);
    }

    public int energyUpgrades() {
        return upgrades.count(UpgradeType.ENERGY);
    }

    public int stackUpgrades() {
        return upgrades.count(UpgradeType.STACK);
    }

    /**
     * The largest batch this machine may process in one operation. Machines should shrink this
     * to what their inputs and output room actually allow.
     */
    public int maxBatch() {
        return tuning().maxBatch(stackUpgrades());
    }

    /** Items one operation takes per batch item. A recipe that eats two for one result says two. */
    protected int inputsPerBatchItem() {
        return 1;
    }

    /** Items one operation yields per batch item, at the worst case a batch has to fit. */
    protected int outputsPerBatchItem() {
        return 1;
    }

    /**
     * What an input slot holds: a configured number of operations' worth, rounded up to whole stacks.
     *
     * <p>The slot limit is the feed rate. An AE2 pattern provider pushes until insertion is refused,
     * so a slot capped at sixty-four would cap a machine at sixty-four a tick whatever its batch
     * said; sized from the batch, the batch is the only cap there is. Two operations would cover
     * the rate; the count is a config so a fitted machine visibly holds more than a bare one.
     */
    public int inputSlotLimit() {
        return wholeStacks((long) slotOperations() * maxBatch() * inputsPerBatchItem());
    }

    /** What an output slot holds: the same number of operations' worth of results. */
    public int outputSlotLimit() {
        return wholeStacks((long) slotOperations() * maxBatch() * outputsPerBatchItem());
    }

    /** At least so many items, as whole stacks of sixty-four: a slot that stops at 72 looks like a mistake. */
    private static int wholeStacks(long items) {
        return (int) Math.clamp(Math.ceilDiv(items, 64L), 1, MachineItemHandler.MOST_PER_SLOT / 64) * 64;
    }

    /** Operations' worth a slot holds. */
    public static int slotOperations() {
        return ServerConfig.valueOr(ServerConfig.SLOT_OPERATIONS, 8);
    }

    /** Everything that makes an operation shorter: speed upgrades and however far the overclock ramp has climbed. */
    public double totalSpeedMultiplier() {
        MachineTuning tuning = tuning();
        return tuning.totalSpeedMultiplier(speedUpgrades(), overclockUpgrades(), overclock.progress(tuning));
    }

    /** FE/t at the current multiplier for a batch of one. */
    public int currentEnergyPerTick() {
        return currentEnergyPerTick(1);
    }

    /** FE/t at the current multiplier and batch size — superlinear in speed, linear in batch. */
    public int currentEnergyPerTick(int batchSize) {
        return tuning().energyPerTick(baseEnergyPerTick(), totalSpeedMultiplier(), batchSize);
    }

    /**
     * True once this machine finishes an operation every tick, so extra speed buys nothing and
     * only stack upgrades raise throughput. Worth surfacing in the GUI so players are not
     * paying quadratic energy costs for speed the tick rate cannot deliver.
     */
    public boolean isSpeedSaturated(int baseTicks) {
        return tuning().isSpeedSaturated(baseTicks, totalSpeedMultiplier());
    }

    /** How long one operation takes at the current multiplier. */
    public int ticksForOperation(int baseTicks) {
        return tuning().ticksForOperation(baseTicks, totalSpeedMultiplier());
    }

    /**
     * One operation, in the parts its progress is counted in. Progress is a share of the
     * operation, never a count of ticks: a tick moves it on by {@link #tickOf} the operation at
     * the speed the machine runs THEN, and pays or charges that tick's rate, so every share of
     * the work is paid at the speed it ran at. Counted in ticks against a length read again each
     * tick, a speed upgrade swapped in or out mid-way was paid both ways: a burn started fitted
     * and finished bare paid about a quarter over its item, and a lot run bare to the fitted
     * length finished at once at the bare price when the upgrades went in (the review of
     * 2026-12-12).
     */
    public static final int WHOLE_OPERATION = 100_000_000;
    /**
     * Ticks a reason that cut work short stays said after the machine works again ({@link #halt}):
     * a second, so the status line of a machine that works one tick and is starved the next
     * stands still. Not a balance number and not in the config: it is how long a line stays up.
     */
    public static final int HALT_HOLD_TICKS = 20;

    /**
     * The share of {@link #WHOLE_OPERATION} one tick does of an operation {@code baseTicks} long
     * before upgrades, at the speed the machine runs now; rounded up, so an operation of N ticks
     * at a steady speed still takes N.
     */
    public int tickOf(int baseTicks) {
        long ticks = Math.max(1, ticksForOperation(baseTicks));
        return (int) Math.max(1, (WHOLE_OPERATION + ticks - 1) / ticks);
    }

    /** How far along an operation counted in {@link #WHOLE_OPERATION} parts is, from 0 to 1. */
    protected static double shareDone(int progress) {
        return Math.clamp(progress / (double) WHOLE_OPERATION, 0.0, 1.0);
    }

    /** The same for a bar: whole in the tick an operation ends in, or one that takes a single tick would never be seen at all. */
    protected final double shareShown(int progress) {
        return progress == 0 && isWorking() ? 1 : shareDone(progress);
    }

    public MachineEnergyStorage energyStorage() {
        return energy;
    }

    public UpgradeInventory upgradeInventory() {
        return upgrades;
    }

    public SideConfig sideConfig() {
        return sideConfig;
    }

    /** Takes over the sides a Config Card holds, which may be those of quite another block. */
    public void takeSides(List<Integer> ordinals) {
        sideConfig.loadOrdinals(ordinals);
    }

    public OverclockState overclockState() {
        return overclock;
    }

    public RedstoneMode redstoneMode() {
        return redstoneMode;
    }

    public void setRedstoneMode(RedstoneMode mode) {
        this.redstoneMode = mode;
        wake();
        setChanged();
    }

    public boolean isWorking() {
        return working;
    }

    /** Whether its window says that it works: a pause too short for anybody to do something about is none. */
    public boolean seemsAtWork() {
        return working;
    }

    /** Whether a player may change its settings at all: a machine on a network of somebody else's is that network's. */
    public boolean mayBeSetBy(Player player) {
        return true;
    }

    /** The same for something used on it without its window: whoever may not is told so. */
    public boolean letsIn(Player player) {
        if (!mayBeSetBy(player)) {
            player.displayClientMessage(Component.translatable("gui.actualgenerators.link.no_access"), true);
            return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ the Filter

    /** Whether it has a slot for a Filter that says what of the world it may have. Asked while the machine is being made: a constant of its class. */
    protected boolean takesAFilter() {
        return false;
    }

    /** What the Filter in it says about the world; null where it has no slot for one. */
    public final @Nullable WorldFilter worldFilter() {
        return worldFilter;
    }

    /**
     * The slot of its one Filter, which its window shows and opens in place; null for a block that has none. Closed to everything but a
     * hand, as the upgrade slots are: no face, pipe or pad gets at it. A Config Card that is to carry the Filter along reads and writes here.
     */
    public @Nullable ItemStackHandler filterSlot() {
        return worldFilter;
    }

    /** Whether the Filter lets it have this kind of block, for the action its entries count for here. */
    protected final boolean filterLets(BlockState state, PadAction action) {
        if (worldFilter == null || level == null) {
            return true;
        }
        Boolean known = worldFilter.about(state.getBlock(), action);
        return known != null ? known : worldFilter.ask(state.getBlock(), action,
                WorldThing.ofBlock(state.getBlock(), WorldThing.itemOf(level, worldPosition, state)));
    }

    /** Another Filter lies in it, or what it says is another: always a hand's doing, and it waits for the next as for any other setting. */
    protected void filterChanged() {
        turnedByHand();
        contentsChanged();
    }

    /** Whether it has a second slot for a Filter that says what of its drops it keeps. Asked while the machine is being made: a constant of its class. */
    protected boolean sortsItsDrops() {
        return false;
    }

    /** The slot of the Filter for its drops, closed to everything but a hand as the first one is; null where it has none. */
    public final @Nullable KeptFilter keptFilter() {
        return keptFilter;
    }

    /** Its work goes on as it was, but not before the Filter has stood for a moment: what it throws away is gone. */
    void keptFilterChanged() {
        turnedByHand();
        contentsChanged();
    }

    /** Whether some of its drops are thrown away: none while a Filter has just been put in or changed. */
    protected final boolean throwsDropsAway() {
        return keptFilter != null && !isBeingSet() && keptFilter.sorts();
    }

    /** Whether this drop is the machine's to keep. What is not is destroyed, costs what a kept one costs and needs no room. */
    protected final boolean keeps(ItemStack drop) {
        return !throwsDropsAway() || keptFilter.keeps(drop);
    }

    /** What it keeps of these drops. */
    protected final List<ItemStack> keptOf(List<ItemStack> drops) {
        return throwsDropsAway() ? drops.stream().filter(keptFilter::keeps).toList() : drops;
    }

    // ------------------------------------------------------------------ settings turned by hand

    /** A window's word: a player has just turned a setting that says what the machine does to the world. */
    public final void turnedByHand() {
        if (level != null) {
            settledAt = level.getGameTime() + SETTLE_TICKS;
        }
    }

    /** Whether a setting turned by hand has not stood for {@link #SETTLE_TICKS} yet. */
    protected final boolean isBeingSet() {
        return level != null && level.getGameTime() < settledAt;
    }

    /** Whether all its work waits for that: what it does to the world by the setting between is done. */
    protected boolean waitsWhileItIsSet() {
        return false;
    }

    /** Whether its faces can be set at all: a controller's move nothing, and neither a Config Card nor a save opens one. */
    public boolean hasSides() {
        return true;
    }

    // ------------------------------------------------------------------ ticking

    public void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        if (restsSince >= 0) {
            comeBack(level.getGameTime());
        }
        tickedAt = level.getGameTime();
        applyTuningIfChanged();
        if (powerUnread) {
            powerUnread = false;
            powered = readPower();
        }

        boolean allowed = mayRun();
        boolean didWork = false;
        long workedEnergy = 0;
        if (!allowed) {
            halt = Halt.REDSTONE;
        } else if (halt == Halt.REDSTONE) {
            // Let go: it looks now, not after a back-off it started before the signal held it.
            halt = Halt.NONE;
            workCooldown = 0;
        }

        if (allowed && !(waitsWhileItIsSet() && isBeingSet())) {
            if (workCooldown > 0) {
                workCooldown--;
            } else {
                long before = energy.stored();
                halt = Halt.NONE;
                didWork = tickWork(level, pos, state);
                if (didWork) {
                    halt = Halt.NONE;
                    workedEnergy = energy.stored() - before;
                } else {
                    // Nothing to do: back off instead of retrying every tick.
                    workCooldown = idleTicks();
                }
            }
        }

        // The ramp only ever falls when there is no work or no power -- never between recipes.
        if (overclock.tick(didWork, tuning())) {
            changedWithin();
        }

        if (didWork) {
            hurryTransferIfSlotsAreTight();
            hurryTransferIfBufferIsTight(workedEnergy);
        }
        beat(level, didWork);
        light(level, didWork);

        ticksSinceAutoIo++;
        if (--autoIoCooldown <= 0) {
            autoIoCooldown = ServerConfig.autoIoIntervalTicks();
            // A pass every N ticks carries N ticks' worth of energy, so the configured FE/t is the
            // rate a player actually gets. Capped at the interval so a machine coming back from an
            // unloaded chunk empties a stale gap at the rated speed rather than in one burst.
            autoIo(level, pos, state, Math.min(ticksSinceAutoIo, autoIoCooldown));
            ticksSinceAutoIo = 0;
        } else if (perTick.any() || perTickFluid.any() || doorsBeyondFacesEveryTick()) {
            // A cable takes a tick's worth a tick: between passes, its door gets its tick (PerTickDoors).
            autoIoEveryTick(level, pos, state);
        }

        if (didWork != working) {
            // Saved, and a redstone hatch set to Working reads it. No client is told: a machine short of
            // power or on a full buffer starts and stops every other tick, and its lights are told
            // on their own, with a wait before they go out (light). Until 2026-12-17 each of those sent
            // the block and its whole save to every client near it (EnergyBalanceTests, the fifth reading of every row).
            if (!didWork && halt != Halt.NONE) {
                // The stop that cut work short, and only that one: a machine that stands still is
                // not written down again at every look for work, so what a player puts right after
                // more than a second shows the moment the machine works.
                cutShort = halt;
                saidUntil = level.getGameTime() + HALT_HOLD_TICKS;
            }
            working = didWork;
            setChanged();
        }
        if (isStill() && mayRest() && AtRest.begin(this)) {
            restsSince = level.getGameTime();
            restsWhateverItHolds = !hasASourceToAsk();
            if (lit) {
                AtRest.untilDark(this);
            }
        }
    }

    /**
     * Whether a tick would find nothing to do until something happens to it. Then nothing ticks it any more ({@link AtRest}),
     * and whatever could end that has to come to {@link #wake}: FE that comes or goes, its upgrades, its sides, a block beside
     * it, what such a block offers, its saved data and a config read again do. For a machine without work of its own; asked at
     * the end of each tick that found it still, and again when FE came or went meanwhile. Gate: {@code AtRestTests}.
     */
    protected boolean mayRest() {
        return false;
    }

    /**
     * Whether a face it draws FE through has a store of FE beside it, full or empty: one that is there tells nobody when it
     * fills up, so it has to be asked again and again. Where none is, the day one comes ends the rest ({@link #neighbour}).
     */
    protected final boolean hasASourceToAsk() {
        if (!(level instanceof ServerLevel server) || !sideConfig.autoPull(TransferKind.ENERGY)) {
            return false;
        }
        Direction facing = facing(getBlockState());
        for (Direction side : Direction.values()) {
            if (sideConfig.get(TransferKind.ENERGY, facing, side).pulls()
                    && neighbour(TransferKind.ENERGY, Capabilities.EnergyStorage.BLOCK, server, side) != null) {
                return true;
            }
        }
        return false;
    }

    /** Nothing went through it since its lights were asked for, and no door of it is served every tick. */
    private boolean isStill() {
        return trafficSeen == traffic() && !perTick.any() && !perTickFluid.any() && !doorsBeyondFacesEveryTick();
    }

    /** Whether nothing ticks it for now. */
    public final boolean isAtRest() {
        return restsSince >= 0;
    }

    /**
     * Its first tick after a rest. The clock of its transfer passes went on meanwhile, each of them with nothing to do, so it
     * comes to its next pass on the tick it would have come to it without the rest.
     */
    private void comeBack(long now) {
        // Not one, where a time wand ticks it once more in the tick it went to rest in.
        long missed = Math.max(0, now - restsSince - 1);
        restsSince = -1;
        AtRest.end(this);
        int interval = ServerConfig.autoIoIntervalTicks();
        if (autoIoCooldown > 0 && missed >= autoIoCooldown) {
            ticksSinceAutoIo = (int) ((missed - autoIoCooldown) % interval);
            autoIoCooldown = interval - ticksSinceAutoIo;
            return;
        }
        ticksSinceAutoIo += (int) Math.min(missed, interval);
        if (autoIoCooldown > 0) {
            autoIoCooldown -= (int) missed;
        }
    }

    /**
     * What this machine SAYS about not working: why it stands still, or, while it works, the
     * reason that last cut its work short if that was under {@link #HALT_HOLD_TICKS} ago, or
     * {@link Halt#NONE}. The one reading of the reason there is: the window ({@code
     * MachineMenu.DATA_HALT}) and Jade both ask here, so both hold alike. A comparison on a read,
     * nothing a tick.
     */
    public Halt halt() {
        if (halt != Halt.NONE || cutShort == Halt.NONE) {
            return halt;
        }
        return level != null && level.getGameTime() < saidUntil ? cutShort : Halt.NONE;
    }

    /**
     * Whether it does work of its own, which is what a redstone signal holds and what is heard. One that only holds and
     * hands on has no redstone button, is never held and makes no sound: its window, its tick and its sound ask here.
     * Gate: {@code MachineSummaryTests.nothingIsSaidOfAMachineItCanNotHave}.
     */
    public boolean hasWork() {
        return true;
    }

    /**
     * Whether a redstone signal holds its work. One that works and may never be held has no redstone button either, and no Config Card
     * gives it a mode.
     */
    public boolean heedsRedstone() {
        return hasWork();
    }

    /**
     * What this machine sounds like while it works, or null for one that makes no noise. Asked once
     * a beat, so a pitch that follows the work follows it here.
     */
    public @Nullable WorkSound workSound() {
        return hasWork() ? WorkSound.of(ModSounds.MACHINE_HUM, 0.12F) : null;
    }

    /**
     * Whether it is still heard though it does no work: a ring whose particle is slowing down. Asked every tick it stands
     * still, so it is a sum over its own fields and no more, and it has to come to an end by itself.
     */
    protected boolean runsOn() {
        return false;
    }

    /** Has the work sound said by this tick's beat, before its time: what it sounds like has changed at one stroke. */
    protected final void soundAnew() {
        nextBeat = 0;
    }

    /** Says the work sound again, a beat after the last: the one thing a machine at work sends to anybody. */
    private void beat(ServerLevel level, boolean didWork) {
        if (level.getGameTime() < nextBeat || !didWork && !runsOn()) {
            return;
        }
        nextBeat = level.getGameTime() + WorkSound.BEAT_TICKS;
        WorkSound sound = workSound();
        if (sound != null) {
            sound(level, sound.sound(), sound.volume(), sound.pitch());
        }
        heard(level);
    }

    // ------------------------------------------------------------------ its lights

    /**
     * Its lights go on with the first tick of work and out once it has done none for as long as its sound is heard after it: two
     * seconds, which is longer than a machine that waits for power or room sleeps between two looks, so none of them blinks.
     * Whoever has the chunk is told of each, once. A compare a tick and nothing else.
     */
    private void light(ServerLevel level, boolean didWork) {
        // Asked of every machine: whether one may rest goes by what was seen here (isStill).
        boolean atWork = isAtWork(didWork);
        if (isAlwaysLit()) {
            return;
        }
        long now = level.getGameTime();
        if (atWork) {
            litUntil = now + WorkSound.BEAT_TICKS;
        }
        boolean on = now < litUntil;
        if (on != lit) {
            lit = on;
            PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(worldPosition), new WorkLightPayload(worldPosition, on));
        }
    }

    /** Whether this tick is one its lights are on for: it works, or for one that only holds and hands on, something went in or out. */
    private boolean isAtWork(boolean didWork) {
        if (hasWork()) {
            return didWork || runsOn();
        }
        long before = trafficSeen;
        trafficSeen = traffic();
        boolean first = !trafficKnown;
        trafficKnown = true;
        return !first && trafficSeen != before;
    }

    /** For a machine without work of its own: another number whenever something went in or out of it. */
    private long traffic() {
        return energy.passes();
    }

    /**
     * Whether its lights are on for as long as it stands, whatever goes through it: for what only holds things. Nobody is told of such
     * lights. A client reads them off the block itself, and for a box off its structure ({@link #shines}).
     */
    public boolean isAlwaysLit() {
        return false;
    }

    /** Whether its lights are on: as the server says it, or for as long as it stands. */
    public final boolean isLit() {
        return isAlwaysLit() ? shines().length > 0 : lit;
    }

    /** Where it shines while its lights are on: its own block, or every block of a box that stands. */
    public long[] shines() {
        return new long[]{worldPosition.asLong()};
    }

    /** On the client: the server's word on its lights. */
    public final void lightsTold(boolean on) {
        lit = on;
        showLights();
    }

    /** On the client: it has come, it has gone, its lights or its box are other ones. */
    protected final void showLights() {
        if (level != null && level.isClientSide && ClientHooks.isWhereThePlayerIs(level)) {
            WorkLights.show(level, worldPosition, (lit || isAlwaysLit()) && !isRemoved() ? shines() : WorkLights.NONE);
        }
    }

    /** Whether the block was there for a tick: the game says so to whatever stands by then. */
    @NotSaved("every load says it again")
    private boolean stands;

    @Override
    public void onLoad() {
        super.onLoad();
        stands = true;
        showLights();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        // Never one of the client's, whose thread has no business in the server's list.
        if (restsSince >= 0) {
            AtRest.forget(this);
        }
        showLights();
    }

    /** The work sound has just been said, which is when a machine whose work is seen from far off says what is seen: once a beat. */
    protected void heard(ServerLevel level) {
    }

    /** Where it is heard from: the middle of its block, or of the whole structure for a multiblock that stands. */
    public SoundPlace soundPlace() {
        return SoundPlace.ofBlock(worldPosition);
    }

    /** The one way a machine makes a sound of ours: from {@link #soundPlace()}, to everybody it reaches from there. */
    protected final void sound(ServerLevel level, Supplier<SoundEvent> sound, float volume, float pitch) {
        SoundPlace place = soundPlace();
        level.playSound(null, place.at().x, place.at().y, place.at().z, place.sent(sound.get()), SoundSource.BLOCKS, volume, pitch);
    }

    /**
     * One thing that happened in the work, heard once: a second apart at least, however fast the machine is. Another thing that
     * happens within that second is heard all the same.
     *
     * @return whether it is heard, for what is shown with it
     */
    protected final boolean strike(Supplier<SoundEvent> sound, float volume, float pitch) {
        if (!(level instanceof ServerLevel server)) {
            return false;
        }
        if (struckAt == null) {
            struckAt = new HashMap<>();
        }
        long now = server.getGameTime();
        Long last = struckAt.get(sound.get());
        if (last != null && now - last < WorkSound.STRIKE_TICKS) {
            return false;
        }
        struckAt.put(sound.get(), now);
        sound(server, sound, volume, pitch);
        return true;
    }

    /** The number {@link #halt()} is about, in its line or in what it says to do, for a reason that has one: the beam a collision asks for. */
    public long haltNumber() {
        return 0;
    }

    /**
     * Says why this tick does no work, and is {@code false}: a tick that gives up ends in
     * {@code return stop(why)}. The last one said in a tick stands; a tick that works after all
     * clears it.
     */
    protected final boolean stop(Halt why) {
        halt = why;
        return false;
    }

    /**
     * Ticks a machine that found no work waits before it looks again. A machine in the middle of
     * a look round, which takes several ticks because each has a budget, waits none.
     */
    protected int idleTicks() {
        return ServerConfig.idleRecheckTicks();
    }

    /** Clears the idle back-off and ends a rest. Anything that could give the machine something to do calls this. */
    public void wake() {
        workCooldown = 0;
        endRest();
    }

    /**
     * FE came or went while nothing ticks it. With its lights on, all a tick would do about that is to keep them on, so that is
     * done here: an Energy Injector pays a send every few ticks, and one that was ticked for as long as it shone never rested.
     */
    private boolean staysAtRest() {
        if (restsSince < 0 || !lit || level == null || !restsWhateverItHolds && !mayRest()) {
            return false;
        }
        trafficSeen = traffic();
        litUntil = level.getGameTime() + 1 + WorkSound.BEAT_TICKS;
        return true;
    }

    /** The game time its lights go out at as things are now. */
    long darkAt() {
        return litUntil;
    }

    private void endRest() {
        if (restsSince >= 0) {
            AtRest.end(this);
        }
    }

    /**
     * Pays one tick of work out of the buffer, or says it cannot. A machine that cannot pay
     * backs off {@code idleRecheckTicks} like any idle one, and the power that makes the step
     * payable ends that wait: the buffer is asked to wake it once it holds {@code cost}
     * ({@link MachineEnergyStorage#wakeOnceItHolds}). Until 2026-12-09 nothing did, and a
     * consumer given power every fifth tick worked on the tick after one fill in ten
     * ({@code EnergyBalanceTests}, the fifth reading of every consumer row). A consumer with a
     * fixed price a tick pays through here; one that takes whatever the buffer holds (the
     * Crystal Charger) asks for the wake at its first FE itself.
     */
    protected final boolean pay(long cost) {
        if (cost > energy.capacity()) {
            // A step the config makes dearer than the whole buffer: it could never be paid, and the bar was full.
            energy.setLimits(cost, energy.getMaxReceive(), energy.getMaxExtract());
        }
        if (!energy.hasEnergy(cost)) {
            energy.wakeOnceItHolds(cost);
            return stop(Halt.NO_POWER);
        }
        spend(cost);
        return true;
    }

    /** Something went into a slot or a tank or came out of one: there may be work or room now. */
    protected void contentsChanged() {
        wake();
        setChanged();
    }

    /** Slots that take a stack each of what {@code takes} says, and tell the machine of every change. */
    protected final ItemStackHandler slots(int count, Predicate<ItemStack> takes) {
        return slots(count, Item.ABSOLUTE_MAX_STACK_SIZE, takes);
    }

    /** The same with no more than {@code limit} in a slot. */
    protected final ItemStackHandler slots(int count, int limit, Predicate<ItemStack> takes) {
        return new ItemStackHandler(count) {
            @Override
            public int getSlotLimit(int slot) {
                return limit;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return stack.isEmpty() || takes.test(stack);
            }

            @Override
            protected void onContentsChanged(int slot) {
                contentsChanged();
            }
        };
    }

    /** Makes the next tick run an automatic transfer pass instead of waiting for the interval. */
    public void requestAutoIo() {
        autoIoCooldown = 0;
        endRest();
    }

    /**
     * Brings the next transfer pass forward when the slots can no longer cover an operation.
     *
     * <p>A fully upgraded machine eats and produces a batch every tick, which is far more than a
     * pass every tenth tick can carry — the machine would spend nine ticks in ten waiting on its
     * own slots. So the measure of "tight" is the batch itself: an output that cannot take
     * another one, or an input that cannot fill another one, means the transfer rate has fallen
     * behind the work rate and the pass happens now.
     *
     * <p>That makes the transfer rate follow the work rate for free. An unupgraded machine
     * batching one item at a time is tight only when a slot is actually full or actually empty,
     * so it keeps to the interval; a machine chewing a stack a tick is tight every tick, and gets
     * a pass every tick, which is exactly what it needs to keep going.
     *
     * <p>Only ever called on a tick the machine did work, so an idle one costs nothing.
     */
    private void hurryTransferIfSlotsAreTight() {
        if (autoIoCooldown <= 1) {
            return;
        }
        IItemHandler outputs = sideConfig.moves(TransferKind.ITEM, true) ? autoOutputHandler() : null;
        IItemHandler inputs = sideConfig.moves(TransferKind.ITEM, false) ? autoInputHandler() : null;
        if (outputs == null && inputs == null) {
            return;
        }
        int batch = maxBatch();
        if ((outputs != null && outputIsBackedUp(outputs, batch * outputsPerBatchItem()))
                || (inputs != null && inputIsShort(inputs, batch * inputsPerBatchItem()))) {
            requestAutoIo();
        }
    }

    /**
     * The same for power: brings the next transfer pass forward when the buffer cannot take
     * another tick like the one just worked.
     *
     * <p>A pass every tenth tick carries ten ticks' worth, which is only the rate a player gets
     * while ten ticks' worth FIT the buffer. A Tesla Array under its own storm made four fifths
     * of the buffer it then had a tick ({@code capacityPerCoil} 25k): it filled in two ticks,
     * stopped on the full buffer, backed off, and its energy hatch delivered 7 % of the
     * 10,240,000 FE/t it was making (2026-12-08, read off the first run of the balance table's
     * push row). So the measure of "tight" is the tick's own work: room for less than what this
     * tick made, or less stored than what this tick spent, and the pass happens now and carries
     * one tick. No buffer the config ships with is that tight any more; a pack that shrinks one
     * or stretches the interval is, and {@code EnergyBalanceTests} holds every row there itself
     * (its fourth reading).
     *
     * <p>Not when the machine's door is narrower than its work: a bare machine that makes more
     * than its face lets out is capped by the face at any interval, and a pass every tick would
     * move the same FE for ten times the looking. Not when the machine does not go out itself
     * (both auto flags off, a multiblock without a hatch): then the pace is the neighbour's.
     *
     * <p>Only ever called on a tick the machine did work. A machine with room costs one
     * comparison; one that is tight costs a pass a tick, which is a cached capability and one
     * transfer call for every open face, or one block-entity lookup for every hatch.
     *
     * @param worked what the tick's work added to the buffer, negative for what it took
     */
    private void hurryTransferIfBufferIsTight(long worked) {
        if (autoIoCooldown <= 1 || worked == 0) {
            return;
        }
        boolean push = worked > 0;
        long step = Math.abs(worked);
        long slack = push ? energy.room() : energy.stored();
        if (slack < step && step <= ownEnergyRate(push) && movesEnergyItself(push)) {
            requestAutoIo();
        }
    }

    /**
     * Whether this machine's own transfer pass moves power the given way: out of the buffer for
     * {@code push}, into it otherwise. For a machine with faces that is the auto flag of the way and
     * a side it uses; a multiblock answers for its hatches.
     */
    protected boolean movesEnergyItself(boolean push) {
        return sideConfig.moves(TransferKind.ENERGY, push);
    }

    /**
     * FE a tick this machine's own transfer pass may carry through ONE of its doors: a face's
     * rate, or for a multiblock a hatch's. What a balance row prints as "face".
     */
    public int ownEnergyRate(boolean push) {
        return push ? energy.getMaxExtract() : energy.getMaxReceive();
    }

    /** True when some output slot has room for less than one more batch. */
    public static boolean outputIsBackedUp(IItemHandler outputs, int batch) {
        for (int slot = 0; slot < outputs.getSlots(); slot++) {
            if (outputs.getSlotLimit(slot) - outputs.getStackInSlot(slot).getCount() < batch) {
                return true;
            }
        }
        return false;
    }

    /** True when some input slot holds less than one more batch. */
    public static boolean inputIsShort(IItemHandler inputs, int batch) {
        for (int slot = 0; slot < inputs.getSlots(); slot++) {
            if (inputs.getStackInSlot(slot).getCount() < batch) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ automatic transfer

    private void autoIo(ServerLevel level, BlockPos pos, BlockState state, int ticks) {
        Direction facing = facing(state);
        // A kind with both auto flags off, or with no side of the machine's own, is nobody's business
        // but the neighbours': the faces stay open for anything that comes looking, and the machine
        // itself does not go out.
        if (sideConfig.moves(TransferKind.ENERGY)) {
            autoIoEnergy(level, pos, facing, ticks, false);
        } else {
            perTick.clear();
        }
        if (sideConfig.moves(TransferKind.ITEM)) {
            autoIoItems(level, pos, facing);
        }
        autoIoFluids(level, pos, facing, false);
        autoIoBeyondFaces(level, ticks);
    }

    /**
     * A tick between two passes: every door whose other side takes or gives a tick's worth a tick
     * gets that tick ({@link PerTickDoors}): power through the faces, and whatever a hatch carries.
     * A cable or a pipe beside the machine would make the same call on its own tick.
     */
    private void autoIoEveryTick(ServerLevel level, BlockPos pos, BlockState state) {
        if (perTick.any()) {
            if (sideConfig.moves(TransferKind.ENERGY)) {
                autoIoEnergy(level, pos, facing(state), 1, true);
            } else {
                perTick.clear();
            }
        }
        if (perTickFluid.any()) {
            autoIoFluids(level, pos, facing(state), true);
        }
        if (doorsBeyondFacesEveryTick()) {
            autoIoBeyondFacesEveryTick(level);
        }
    }

    /** Whether a door that is not one of the six faces (a hatch) is served every tick. */
    protected boolean doorsBeyondFacesEveryTick() {
        return false;
    }

    /** Those doors' tick, on a tick with no pass. Nothing by default. */
    protected void autoIoBeyondFacesEveryTick(ServerLevel level) {
    }

    /**
     * The same pass, for whatever a machine moves through that is not one of its own six faces:
     * a multiblock's hatches. Nothing by default.
     */
    protected void autoIoBeyondFaces(ServerLevel level, int ticks) {
    }

    /**
     * Power through every open face, or with {@code everyTickOnly} through the faces served every
     * tick alone. A face that is shut, has nothing beside it or has nothing to move leaves
     * {@link #perTick}.
     */
    private void autoIoEnergy(ServerLevel level, BlockPos pos, Direction facing, int ticks, boolean everyTickOnly) {
        boolean push = sideConfig.autoPush(TransferKind.ENERGY);
        boolean pull = sideConfig.autoPull(TransferKind.ENERGY);
        for (Direction side : Direction.values()) {
            boolean pushHere = push && (!everyTickOnly || perTick.has(side, true));
            boolean pullHere = pull && (!everyTickOnly || perTick.has(side, false));
            // A face that is served every tick was looked at in the last whole pass.
            if (!pushHere && !pullHere || !everyTickOnly && isOnePoolWith(level, pos, side)) {
                perTick.drop(side, true);
                perTick.drop(side, false);
                continue;
            }
            IoMode mode = sideConfig.get(TransferKind.ENERGY, facing, side);
            IEnergyStorage neighbour = mode.isWorked() ? neighbour(TransferKind.ENERGY, Capabilities.EnergyStorage.BLOCK, level, side) : null;
            if (neighbour != null && pushHere && mode.pushes() && energy.canExtract()) {
                pushEnergy(neighbour, side, ticks);
            } else {
                perTick.drop(side, true);
            }
            if (neighbour != null && pullHere && mode.pulls() && !energy.isFull()) {
                pullEnergy(neighbour, side, ticks);
            } else {
                perTick.drop(side, false);
            }
        }
    }

    /** Whether what stands at a side shares its FE with this block anyway, so that neither pushes to or pulls from the other. */
    protected boolean isOnePoolWith(ServerLevel level, BlockPos pos, Direction side) {
        return false;
    }

    /** What a rate of {@code perTick} FE/t adds up to over {@code ticks}, without overflowing. */
    private static long budget(int perTick, int ticks) {
        return (long) perTick * Math.max(ticks, 1);
    }

    /**
     * Offers the budget in one capability call per tick the pass covers, not all at once.
     *
     * <p>Every {@code receiveEnergy} call is capped at the receiver's own per-tick rate, so a
     * single call carrying ten ticks' worth moves a tenth of it: a 1,000 FE/t generator fed a
     * 1,000 FE/t machine at 100 FE/t, and looked in the world like one transfer a second.
     * As many calls as ticks is what a cable ticking beside the machine would have made; the loop
     * ends at the first call that moves nothing, so a full neighbour costs one call. A neighbour
     * that took some and then nothing with more on offer takes a tick's worth a tick, and its face
     * gets one call every tick from then on ({@link PerTickDoors}).
     */
    private void pushEnergy(IEnergyStorage neighbour, Direction side, int ticks) {
        int calls = perTick.calls(side, true, ticks);
        long remaining = Math.min(budget(energy.getMaxExtract(), calls), energy.stored());
        long moved = 0;
        boolean stopped = false;
        for (int call = 0; call < calls && remaining > 0; call++) {
            int accepted = Movers.give(neighbour, Movers.offerable(remaining));
            if (accepted <= 0) {
                stopped = true;
                break;
            }
            energy.consume(accepted);
            remaining -= accepted;
            moved += accepted;
        }
        perTick.after(side, true, moved, stopped);
    }

    /** The same, drawing: a neighbour's {@code extractEnergy} is capped per call just the same. */
    private void pullEnergy(IEnergyStorage neighbour, Direction side, int ticks) {
        int calls = perTick.calls(side, false, ticks);
        long remaining = Math.min(budget(energy.getMaxReceive(), calls), energy.room());
        long moved = 0;
        boolean stopped = false;
        for (int call = 0; call < calls && remaining > 0; call++) {
            int drawn = Movers.draw(neighbour, Movers.offerable(remaining));
            if (drawn <= 0) {
                stopped = true;
                break;
            }
            energy.generate(drawn);
            remaining -= drawn;
            moved += drawn;
            wake();
        }
        perTick.after(side, false, moved, stopped);
    }

    private void autoIoItems(ServerLevel level, BlockPos pos, Direction facing) {
        IItemHandler outputs = sideConfig.autoPush(TransferKind.ITEM) ? autoOutputHandler() : null;
        IItemHandler inputs = sideConfig.autoPull(TransferKind.ITEM) ? autoInputHandler() : null;
        if (outputs == null && inputs == null) {
            return;
        }
        for (Direction side : Direction.values()) {
            IoMode mode = sideConfig.get(TransferKind.ITEM, facing, side);
            if (!mode.isWorked()) {
                continue;
            }
            IItemHandler neighbour = neighbour(TransferKind.ITEM, Capabilities.ItemHandler.BLOCK, level, side);
            if (neighbour == null) {
                continue;
            }
            if (mode.pushes() && outputs != null) {
                pushItems(outputs, neighbour);
            }
            if (mode.pulls() && inputs != null) {
                pullItems(inputs, neighbour);
            }
        }
    }

    /**
     * The tank through every open face, as much as the other side takes or gives in one go, or with
     * {@code everyTickOnly} through the faces served every tick alone. A machine without a tank (most
     * of them) and one that does not go out itself cost two comparisons a pass.
     */
    private void autoIoFluids(ServerLevel level, BlockPos pos, Direction facing, boolean everyTickOnly) {
        IFluidHandler tank = sideConfig.moves(TransferKind.FLUID) ? fluidTank() : null;
        if (tank == null) {
            perTickFluid.clear();
            return;
        }
        for (Direction side : Direction.values()) {
            for (boolean push : new boolean[] {true, false}) {
                if (everyTickOnly && !perTickFluid.has(side, push)) {
                    continue;
                }
                IoMode mode = sideConfig.get(TransferKind.FLUID, facing, side);
                boolean open = sideConfig.auto(TransferKind.FLUID, push) && (push ? mode.pushes() : mode.pulls());
                IFluidHandler neighbour = open ? neighbour(TransferKind.FLUID, Capabilities.FluidHandler.BLOCK, level, side) : null;
                if (neighbour == null) {
                    perTickFluid.drop(side, push);
                    continue;
                }
                boolean moved = push ? Movers.moveFluid(tank, neighbour, true) || perTickFluid.hasGoneOut(side, level.getGameTime())
                        : Movers.moveFluid(neighbour, tank, false);
                if (moved && !push) {
                    wake();
                }
                boolean oursCouldGoOn = false;
                for (int index = 0; index < tank.getTanks() && !oursCouldGoOn; index++) {
                    FluidStack held = tank.getFluidInTank(index);
                    oursCouldGoOn = push ? !held.isEmpty() : held.getAmount() < tank.getTankCapacity(index);
                }
                perTickFluid.after(side, push, moved ? 1 : 0, moved && oursCouldGoOn);
            }
        }
    }

    private void pushItems(IItemHandler from, IItemHandler to) {
        Movers.pushItems(from, to);
    }

    private void pullItems(IItemHandler into, IItemHandler from) {
        if (Movers.pullItems(into, from, stack -> spill(level, worldPosition, stack))) {
            wake();
        }
    }

    /** What the block past a face takes or gives there, or null: looked up once and kept ({@link Beside}). */
    protected final <T> @Nullable T neighbour(TransferKind kind, BlockCapability<T, @Nullable Direction> door, ServerLevel level, Direction side) {
        return beside.ask(kind, door, level, worldPosition, side);
    }

    // ------------------------------------------------------------------ straight out

    /**
     * One way out of a machine that brings its products out itself: what stands past one of its doors. {@code doors} is the set the
     * door is served every tick in, or null for a door that is in none.
     */
    protected interface WayOut<T> {
        /** @return whether there is more to hand on, or to ask for */
        boolean through(T theirs, @Nullable PerTickDoors doors, Direction side);
    }

    /**
     * Shows {@code way} what stands past every face the machine gives items out through, one after the other until it has enough,
     * while it brings them out itself; with the auto output off it shows nothing and costs a comparison.
     */
    protected void waysOut(ItemStack made, WayOut<IItemHandler> way) {
        waysOut(TransferKind.ITEM, Capabilities.ItemHandler.BLOCK, null, way);
    }

    /** The same for a fluid. */
    protected void waysOut(FluidStack made, WayOut<IFluidHandler> way) {
        waysOut(TransferKind.FLUID, Capabilities.FluidHandler.BLOCK, perTickFluid, way);
    }

    private <T> void waysOut(TransferKind kind, BlockCapability<T, @Nullable Direction> capability,
                             @Nullable PerTickDoors doors, WayOut<T> way) {
        if (!sideConfig.autoPush(kind) || !(level instanceof ServerLevel server)) {
            return;
        }
        Direction facing = facing(getBlockState());
        for (Direction side : Direction.values()) {
            if (!sideConfig.get(kind, facing, side).pushes() || !LiveChunks.isThere(server, worldPosition.relative(side))) {
                continue;
            }
            T theirs = neighbour(kind, capability, server, side);
            if (theirs != null && !way.through(theirs, doors, side)) {
                return;
            }
        }
    }

    /**
     * Hands what this machine just made to whoever stands past its open faces, before any slot of its own sees it,
     * and gives back what nobody took: that goes into the slots. One insert a neighbour until nothing is left.
     * Everything a machine makes goes through here; gate: {@code StraightOutTests}.
     *
     * <p>The caller has let go of it: when the insert took this machine out of the world, what is left lies on the floor.
     */
    protected final ItemStack handOn(ItemStack made) {
        ItemStack[] left = {made};
        if (!made.isEmpty()) {
            waysOut(made, (theirs, doors, side) -> {
                ItemStack rest = Movers.give(theirs, left[0]);
                if (doors != null && rest.getCount() < left[0].getCount()) {
                    doors.wentOut(side, level.getGameTime());
                }
                left[0] = rest;
                return !rest.isEmpty();
            });
        }
        if (isRemoved() && level != null) {
            spill(level, worldPosition, left[0]);
            return ItemStack.EMPTY;
        }
        return left[0];
    }

    /** The same for a fluid, which has no floor to lie on. */
    protected final FluidStack handOn(FluidStack made) {
        FluidStack[] left = {made};
        if (!made.isEmpty()) {
            waysOut(made, (theirs, doors, side) -> {
                FluidStack rest = Movers.give(theirs, left[0]);
                if (doors != null && rest.getAmount() < left[0].getAmount()) {
                    doors.wentOut(side, level.getGameTime());
                }
                left[0] = rest;
                return !rest.isEmpty();
            });
        }
        if (isRemoved() && !left[0].isEmpty()) {
            LogUtils.getLogger().warn("{} of {} is gone: the block at {} was taken away while it handed it on",
                    left[0].getAmount(), left[0].getHoverName().getString(), worldPosition);
        }
        return left[0];
    }

    /**
     * How many of these some one neighbour says it would take from {@link #handOn}: asked only when the machine's own slots have no
     * room for a single operation, so that a slot full of something else holds up nothing the chest beside it takes. Never summed
     * over neighbours: two of them can be one store.
     */
    protected final int wouldTake(ItemStack made) {
        int[] most = {0};
        if (!made.isEmpty()) {
            waysOut(made, (theirs, doors, side) -> {
                most[0] = Math.max(most[0], Movers.promised(theirs, made));
                return most[0] < made.getCount();
            });
        }
        return most[0];
    }

    /** The same for a fluid, in millibuckets. */
    protected final int wouldTake(FluidStack made) {
        int[] most = {0};
        if (!made.isEmpty()) {
            waysOut(made, (theirs, doors, side) -> {
                most[0] = Math.clamp(theirs.fill(made.copy(), IFluidHandler.FluidAction.SIMULATE), most[0], made.getAmount());
                return most[0] < made.getAmount();
            });
        }
        return most[0];
    }

    // ------------------------------------------------------------------ capabilities

    /** What everybody else may do through a side: what it is set to. One that goes a single way by itself narrows what is left to others to that. */
    protected IoMode opens(TransferKind kind, Direction side) {
        return sideConfig.get(kind, facing(getBlockState()), side);
    }

    /** The energy view a given face exposes, or null if that face is disabled for energy. */
    public @Nullable IEnergyStorage energyForSide(@Nullable Direction side) {
        if (side == null) {
            return energy;
        }
        IoMode mode = opens(TransferKind.ENERGY, side);
        return mode.isActive() ? new SidedEnergyWrapper(energy, mode) : null;
    }

    /** The inventory view a given face exposes, or null if that face moves no items. */
    public @Nullable IItemHandler itemsForSide(@Nullable Direction side) {
        IItemHandler machineInputs = autoInputHandler();
        IItemHandler machineOutputs = autoOutputHandler();
        if (machineInputs == null && machineOutputs == null) {
            return null;
        }
        if (side == null) {
            return new SidedItemHandler(machineInputs, machineOutputs, this::isRemoved);
        }
        IoMode mode = opens(TransferKind.ITEM, side);
        if (!mode.isActive()) {
            return null;
        }
        SidedItemHandler view = new SidedItemHandler(
                mode.canInput() ? machineInputs : null,
                mode.canOutput() ? machineOutputs : null, this::isRemoved);
        return view.isEmptyView() ? null : view;
    }

    /** The tank view a given face exposes, or null if the machine has none or that face moves no fluid. */
    public @Nullable IFluidHandler fluidsForSide(@Nullable Direction side) {
        IFluidHandler tank = fluidTank();
        if (tank == null) {
            return null;
        }
        IoMode mode = side == null ? IoMode.BOTH : opens(TransferKind.FLUID, side);
        return mode.isActive() ? new SidedFluidHandler(tank, mode, this::isRemoved) : null;
    }

    /** Runs what somebody puts in by hand, or what was in the block already: a store destroys none of that. */
    public void byHand(Runnable moves) {
        moves.run();
    }

    /**
     * What every opening of this machine's window tells the client, whoever opens it: a click, another window, or the
     * game itself for a spectator, who never gets to the block's own click.
     */
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
        WindowBlock.write(buffer, this);
    }

    /** The way the machine looks; its faces in the side panel are counted from here. */
    public Direction facing() {
        return facing(getBlockState());
    }

    protected Direction facing(BlockState state) {
        return state.hasProperty(MachineBlock.FACING) ? state.getValue(MachineBlock.FACING) : Direction.NORTH;
    }

    // ------------------------------------------------------------------ state changes

    private void applyTuningIfChanged() {
        MachineTuning current = tuning();
        if (current != appliedTuning) {
            appliedTuning = current;
            applyUpgrades();
        }
    }

    private void onUpgradesChanged() {
        applyUpgrades();
        wake();
        setChanged();
    }

    /**
     * Recomputes buffer size and throughput from the installed upgrades and the current config.
     * Runs on upgrade changes, on load, and whenever the tuning is rebuilt after a config reload —
     * which is what lets a reload reach machines already in the world.
     *
     * <p>Energy upgrades scale both by their own factor. The batch scales them too: a machine
     * batching twenty-seven draws that many times the FE, so the buffer holds the same seconds of
     * work as a bare one and the faces can still feed it. Generators and the storage blocks batch
     * one, so nothing changes for them.
     */
    protected void applyUpgrades() {
        MachineTuning tuning = tuning();
        int installed = energyUpgrades();
        double work = workFactor();
        long capacity = (long) Math.min(Long.MAX_VALUE, Math.round(tuning.capacity(baseCapacity.getAsLong(), installed) * work));
        int rate = (int) Math.min(Integer.MAX_VALUE, Math.round(tuning.transferRate(baseTransferRate.getAsInt(), installed) * work));
        energy.setLimits(capacity, rate, rate);
        endRest();
    }

    /** How many times a bare machine's FE this one draws at base speed: its batch. */
    public double workFactor() {
        return maxBatch();
    }

    private void onEnergyChanged() {
        if (!staysAtRest()) {
            endRest();
        }
        changedWithin();
        bufferChanged();
    }

    /**
     * Something changed that no block beside this one can read: FE, or how far its work is. It is saved like any other change, and the
     * neighbours are told only where one of them listens. What goes in and out of slots and tanks is {@link #setChanged}'s.
     */
    protected final void changedWithin() {
        if (level == null || level.isClientSide || doesAnybodyListen(level)) {
            setChanged();
        } else {
            level.blockEntityChanged(worldPosition);
        }
    }

    private boolean doesAnybodyListen(Level level) {
        long now = level.getGameTime();
        if (now >= listenedUntil || now < listenedUntil - WhoListens.LOOK_EVERY) {
            isListenedTo = WhoListens.isAnybody(level, worldPosition);
            listenedUntil = now + WhoListens.LOOK_EVERY;
        }
        return isListenedTo;
    }

    /** The buffer holds another amount than a moment ago, whoever changed it: for a block whose figure is what PASSES (the Surge Bank). */
    protected void bufferChanged() {
    }

    /**
     * The buffer was full and something took from it: a pipe or a pad at a face, anything at an
     * energy hatch, a seeding, the machine's own transfer pass.
     *
     * <p>A generator's work stops on a full buffer and the machine then backs off for
     * {@code idleRecheckTicks}. Room in the buffer is the event that ends that wait, so the
     * next tick works. Until 2026-12-09 nothing said so: a generator drained every fifth tick
     * worked on the tick after one draw in ten and slept through the other nine
     * ({@code EnergyBalanceTests}, the fifth reading of every generator row).
     *
     * <p>Only the edge wakes. A machine that is running and never full costs the comparison in
     * {@link MachineEnergyStorage}; one that sits full and is never drained costs nothing; one
     * that is full and drained every tick works every tick, which is what it is for.
     */
    private void onBufferHasRoom() {
        if (stopsOnAFullBuffer()) {
            wake();
        }
    }

    /**
     * True for a machine whose work stops while its buffer is full, so that room made in it is
     * a reason to look again now. A block that only holds power says no: its idle interval is
     * the pace it is built for.
     */
    protected boolean stopsOnAFullBuffer() {
        return true;
    }

    /**
     * Tells the world that this machine's faces now expose different capabilities, so
     * neighbours re-resolve theirs instead of holding a stale view.
     */
    public void invalidateCapabilitiesOnSideChange() {
        if (level != null && !level.isClientSide) {
            level.invalidateCapabilities(getBlockPos());
            wake();
            setChanged();
            syncToClients();
        }
    }

    /** Why a wrench may not turn this block's front now, as the message the player reads; null when it may. */
    public @Nullable String whyNoTurn() {
        return null;
    }

    /**
     * The block's front is another one: every face of it keeps what it is set to, relative to the
     * front ({@link SideConfig}), so every side of the world now meets another face.
     */
    public void turned() {
        invalidateCapabilitiesOnSideChange();
    }

    /**
     * A block update beside the machine: what that neighbour offered is asked again. A block that hands out
     * another store when its state changes and tells only by the update (Dank Storage's dock) kept the empty one
     * here for good. Gate {@code ForeignInventoryTests.aNeighbourThatOffersAnotherStoreIsAskedAgainByEveryDoor}.
     */
    public void neighbourUpdated(BlockPos neighbour) {
        listenedUntil = Long.MIN_VALUE;
        for (Direction side : Direction.values()) {
            if (worldPosition.relative(side).equals(neighbour)) {
                beside.forget(side);
            }
        }
    }

    /** Called by the block when a neighbour changes, so cached redstone state stays current. */
    public void onNeighbourChanged(boolean nowPowered) {
        if (nowPowered != powered) {
            powered = nowPowered;
            setChanged();
        }
        wake();
    }

    public void setPowered(boolean powered) {
        this.powered = powered;
    }

    /**
     * Whether redstone reaches the block now, read from the world: what {@link #isPowered} holds
     * between reads. A ticking block's neighbours are loaded, so the read never loads a chunk.
     */
    public boolean readPower() {
        return level != null && level.hasNeighborSignal(worldPosition);
    }

    /** Whether its redstone mode lets it work now; asked by itself for what happens to a machine between two ticks of it. */
    protected final boolean mayRun() {
        return !heedsRedstone() || redstoneMode.canRun(powerUnread ? readPower() : powered);
    }

    /** The redstone the machine last heard about, whatever its redstone mode makes of it. */
    public boolean isPowered() {
        return powered;
    }

    protected void syncToClients() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_ALL);
            setChanged();
        }
    }

    // ------------------------------------------------------------------ its name

    /** A machine's window is called what its block is called. */
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        CompoundTag energyTag = new CompoundTag();
        energy.save(energyTag);
        tag.put(KEY_ENERGY, energyTag);
        tag.put(KEY_UPGRADES, upgrades.serializeNBT(registries));
        tag.put(KEY_TIER, tierSlot.serializeNBT(registries));
        if (worldFilter != null) {
            tag.put(KEY_FILTER, worldFilter.serializeNBT(registries));
        }
        if (keptFilter != null) {
            tag.put(KEY_KEPT, keptFilter.serializeNBT(registries));
        }
        tag.put(KEY_SIDES, sideConfig.save());
        tag.putByte(KEY_REDSTONE, (byte) redstoneMode.ordinal());
        tag.putInt(KEY_OVERCLOCK, overclock.workedTicks());
        tag.putBoolean(KEY_WORKING, working);
        if (lit && !(level instanceof ServerLevel)) {
            // The player's game copies a block before it breaks it ahead of the server, and lays the copy again when the server says no.
            tag.putBoolean(KEY_LIT, true);
        }
    }

    /** A picked block is no block at work. */
    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove(KEY_LIT);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        OversizedStacks.load(tag, KEY_UPGRADES, upgrades, registries);
        OversizedStacks.load(tag, KEY_TIER, tierSlot, registries);
        if (worldFilter != null) {
            OversizedStacks.load(tag, KEY_FILTER, worldFilter, registries);
        }
        if (keptFilter != null) {
            OversizedStacks.load(tag, KEY_KEPT, keptFilter, registries);
        }
        if (tag.contains(KEY_SIDES) && hasSides()) {
            sideConfig.load(tag.getCompound(KEY_SIDES));
        }
        redstoneMode = RedstoneMode.byOrdinal(tag.getByte(KEY_REDSTONE));
        overclock.setWorkedTicks(tag.getInt(KEY_OVERCLOCK));
        working = tag.getBoolean(KEY_WORKING);

        // Capacity depends on the upgrades, so size the buffer before restoring its contents.
        applyUpgrades();
        if (tag.contains(KEY_ENERGY)) {
            energy.load(tag.getCompound(KEY_ENERGY));
        }
        if (level != null && level.isClientSide) {
            lightsTold(tag.getBoolean(KEY_LIT));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        CompoundTag fitted = ClientTag.fitted(tag);
        if (lit) {
            fitted.putBoolean(KEY_LIT, true);
        }
        return fitted;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /**
     * Called once, just before the machine block leaves the world for good.
     *
     * <p>Unlike {@code setRemoved()}, this does not fire on chunk unload, so it is the right
     * place to undo anything a machine did to its neighbours — the neighbours are still loaded
     * and the change is meant to be permanent.
     */
    public void onRemovedFromWorld(Level level, BlockPos pos) {
    }

    /**
     * The fluid this machine holds that has nowhere to go when its block comes off. The block puts
     * it on its own item ({@code MachineBlock.getDrops}); placing that item gives it back. A
     * question that changes nothing: the block may stay where it is. Asked before
     * {@link #onRemovedFromWorld} or after it, depending on how the block came off, so what a
     * plant's hatches will take then is not in the answer. None by default.
     */
    public List<FluidStack> fluidsLeavingWithTheBlock() {
        return List.of();
    }

    /**
     * Drops the upgrade slots, the tier and the Filters when the machine is broken. One that a claim takes back out as it is placed
     * drops nothing: what is in it came out of its item, and the player still has that. The flag alone does not say so: it
     * stays on when another mod's block throws while the game takes a refused one back out.
     */
    public final void dropContents(Level level, BlockPos pos) {
        if (level.restoringBlockSnapshots && !stands) {
            return;
        }
        takeContents(stack -> spill(level, pos, stack));
    }

    /**
     * A command that moves a block, or puts another one in its place, empties it first: what is in it is
     * already in the copy, or meant to be gone, and falling on the floor as well it was there twice.
     */
    @Override
    public final void clearContent() {
        takeContents(stack -> {
        });
        forgetFluidInHand();
        onUpgradesChanged();
        contentsChanged();
        syncToClients();
    }

    /** Lets go of the fluid of {@link #fluidsLeavingWithTheBlock}, which is in the copy, without handing it to anybody. */
    protected void forgetFluidInHand() {
    }

    /** Takes out all that lies on the floor once the block is broken. */
    protected void takeContents(Consumer<ItemStack> to) {
        takeAll(tierSlot, to);
        takeAll(upgrades, to);
        if (worldFilter != null) {
            takeAll(worldFilter, to);
            worldFilter.forget();
        }
        if (keptFilter != null) {
            takeAll(keptFilter, to);
        }
    }

    /** The stacks themselves are emptied: no slot tells a machine that is just being broken of a change. */
    protected static void takeAll(IItemHandler slots, Consumer<ItemStack> to) {
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            take(slots.getStackInSlot(slot), to);
        }
    }

    protected static void take(ItemStack held, Consumer<ItemStack> to) {
        if (!held.isEmpty()) {
            to.accept(held.copy());
            held.setCount(0);
        }
    }

    /**
     * Drops a stack on the floor, a stack's worth at a time.
     *
     * <p>{@link MachineItemHandler} lets one slot hold several operations' worth, which is the
     * point of it, but vanilla's {@code ItemStack} codec refuses a count over 99 and an item
     * entity is saved through it: a broken machine holding 564 cobblestone dropped one entity of
     * 564 and the world would not save at all. Every spill goes through here.
     *
     * <p>The pieces lie as whole stacks where vanilla's own drop breaks them into tens and twenties: a full ultimate hatch is
     * 384 items on the floor instead of some 1,240.
     */
    public static void spill(Level level, BlockPos pos, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        ItemStack left = stack.copy();
        while (!left.isEmpty()) {
            ItemStack piece = left.split(Math.max(1, Math.min(left.getCount(), left.getMaxStackSize())));
            if (taken != null && taken.level() == level && taken.pos().equals(pos)) {
                taken.held().add(piece);
            } else {
                lay(level, pos, piece);
            }
        }
    }

    /** Throws one stack out of a block that broke, as vanilla's {@code Containers.dropItemStack} does but in one piece. */
    private static void lay(Level level, BlockPos pos, ItemStack piece) {
        double width = EntityType.ITEM.getWidth();
        ItemEntity item = new ItemEntity(level,
                pos.getX() + level.random.nextDouble() * (1 - width) + width / 2,
                pos.getY() + level.random.nextDouble() * (1 - width),
                pos.getZ() + level.random.nextDouble() * (1 - width) + width / 2, piece);
        item.setDeltaMovement(level.random.triangle(0.0, THROWN), level.random.triangle(0.2, THROWN), level.random.triangle(0.0, THROWN));
        level.addFreshEntity(item);
    }

    /** How far from straight up vanilla throws what falls out of a chest. */
    private static final double THROWN = 0.11485000171139836;

    /** A block a wrench is taking down, and what it has given up so far. */
    private record Taken(Level level, BlockPos pos, List<ItemStack> held) {
    }

    /** The one block coming down into a player's hands right now; server thread only, null between two of them. */
    private static @Nullable Taken taken;

    /**
     * Takes a machine's block out of the world and returns what it held, a stack's worth apiece,
     * that would otherwise lie on the floor: the same {@link #dropContents} a pickaxe sets off,
     * caught at {@link #spill}. Only what the block at that spot spills is caught; a pad that
     * comes off its side drops as it always does. Where a neighbour of another mod throws as it hears of
     * it, the block is gone and nobody gets the list: then it lies on the floor after all.
     */
    public static List<ItemStack> takeOut(ServerLevel level, BlockPos pos) {
        List<ItemStack> held = new ArrayList<>();
        boolean handed = false;
        taken = new Taken(level, pos.immutable(), held);
        try {
            level.removeBlock(pos, false);
            handed = true;
        } finally {
            taken = null;
            if (!handed) {
                held.forEach(piece -> lay(level, pos, piece));
            }
        }
        return held;
    }
}
