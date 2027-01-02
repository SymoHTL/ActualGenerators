package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.item.TierUpgradeItem;
import dev.symo.actualgenerators.machine.CountedItems;
import dev.symo.actualgenerators.machine.LazySlots;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.network.ClientTag;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModTags;
import dev.symo.actualgenerators.stats.Book;
import dev.symo.actualgenerators.stats.Subject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * One pad: everything a single face of a Logic Pad block is and knows.
 *
 * <p>A pad block holds up to six of these, one per direction, each on its own network with its
 * own channels, filters, upgrades and redstone. A machine has six faces and a base has gaps one
 * block wide, so a pad that ate a whole block space to serve one neighbour was the wrong unit.
 *
 * <p>What the pad does is said per channel and per kind ({@link PadChannel}): sixteen channels,
 * each carrying any set of items, fluids and energy for the whole network, and for each kind on
 * each of them the pad either sends, receives, or stays out of it, with its own numbers, filter
 * and redstone. A fresh pad does nothing on any of them until told to.
 *
 * <p>A pad keeps a copy of what its network is called and where its centre is. The network
 * manager writes it on every change of membership, and it is what the client draws and what the
 * reach check reads, on both sides.
 *
 * <p>A face has no inventory, tank or buffer: it reads and writes the block in front of it through
 * that block's own sided capability, so a machine's face rules still apply and a pad never gets to
 * go round them.
 */
public class PadFace {
    /** Sixteen channels because there are sixteen dyes, and a colour is quicker to read than a number. */
    public static final int CHANNELS = 16;

    /**
     * The tier upgrade is the one thing a pad is fitted with, in the last of three slots. The first
     * two held the range upgrades and the Unbound Link Card until reach became the network's and
     * both moved into the Energy Injector ({@link LinkReach}): they take nothing
     * now and are not shown, and whatever a pad saved before that still holds there drops with it.
     */
    public static final int UPGRADE_SLOTS = 3;
    public static final int SLOT_TIER = 2;

    /**
     * A Filter slot per channel for items, one for fluids and one for the redstone tab's stock;
     * energy has none. The chemicals' stand after all of those, a slot a channel: saves, labels
     * and copied setups keep a Filter by its slot number, so none that was there may move.
     */
    private static final int FILTERS_PER_CHANNEL = 3;
    private static final int CHEMICAL_FILTERS = CHANNELS * FILTERS_PER_CHANNEL;
    public static final int FILTER_SLOTS = CHEMICAL_FILTERS + CHANNELS;

    private static final String KEY_FACE = "Face";
    private static final String KEY_NETWORK = "Network";
    private static final String KEY_NETWORK_NAME = "NetworkName";
    private static final String KEY_NETWORK_HOME = "NetworkHome";
    private static final String KEY_NETWORK_X = "NetworkX";
    private static final String KEY_NETWORK_Y = "NetworkY";
    private static final String KEY_NETWORK_Z = "NetworkZ";
    private static final String KEY_NETWORK_COLOUR = "NetworkColour";
    private static final String KEY_NETWORK_REACH = "NetworkReach";
    private static final String KEY_NETWORK_UNBOUND = "NetworkUnbound";
    /** The shape before a channel carried more than one kind: an ordinal per channel, -1 for none. */
    private static final String KEY_KINDS = "Kinds";
    private static final String KEY_KIND_MASKS = "KindMasks";
    private static final String KEY_CHANNELS = "Channels";
    private static final String KEY_UPGRADES = "Upgrades";
    private static final String KEY_FILTERS = "Filters";
    private static final String KEY_PLACER = "Placer";
    private static final String KEY_SIGNAL_OUT = "SignalOut";
    private static final String KEY_LABEL = "Label";
    private static final String KEY_LABEL_SINCE = "LabelSince";
    private static final String KEY_HOST = "Host";
    private static final String KEY_SERVED = "Served";
    private static final String KEY_PAUSED = "Paused";
    private static final String KEY_POWERED = "Powered";
    private static final String KEY_SIGNAL_OWED = "SignalOwed";
    /** In what a client is told, and never in a save of the server's: {@link #saveForWorld}. */
    private static final String KEY_LOOK = "Look";

    private final LogicPadBlockEntity host;
    private final Direction direction;

    private @Nullable UUID networkId;
    /** Who placed the pad, so a network that stops admitting them can take it off; null for one nobody placed. */
    private @Nullable UUID placer;
    private String networkName = "";
    private @Nullable ResourceKey<Level> networkHome;
    private Vec3 networkCenter = Vec3.ZERO;
    private int networkColour;
    /** How far the network's injectors let its pads reach, as of the manager's last word. */
    private LinkReach networkReach = LinkReach.NONE;
    /**
     * {@link #inReach()} as last worked out, and the {@link ServerConfig#generation()} it was
     * worked out at (-1: not since the network's home, centre or reach changed). A pass asks it of
     * every pad once for every sender, and it changes only with those three or the config.
     */
    @NotSaved("a cache of inReach(), worked out again at -1")
    private boolean inReachAnswer;
    @NotSaved("a cache of inReach(): -1 works it out again")
    private int inReachWorkedOutAt = -1;
    private final PadChannels links = new PadChannels();

    /** The redstone level this pad puts into the block behind it: the highest channel it receives on. */
    private int signalOut;
    /** The blocks around have not been told of that level yet: some of them were in a chunk that was away. */
    private boolean signalOwed;
    /** The pad's label. Every pad with the same label on the same network is set up the same; see {@link LinkNetworkManager#publish}. */
    private String label = "";
    /** How many labels its network had deleted when the pad took this one: a later deletion of it took it off this pad too. */
    private int labelSince;
    /**
     * Out of a save of before 2026-12-28, until its network has looked at the pad: the kinds that were switched on, by
     * channel ({@link ChannelSettings#switches}). Null for every pad of this version.
     */
    private byte @Nullable [] oldSwitches;
    /**
     * Paused by the player: the pad sends, receives, takes pushes and puts out redstone on no
     * channel, and keeps every setting for when it is switched back on. Per pad, never per
     * label, and never on the clipboard.
     */
    private boolean paused;
    /**
     * Whether redstone reaches this pad: into its own block, never the block it is on. Read by
     * {@link LogicPadBlockEntity#hearRedstone}, on a block tick after a load: until then it is what it
     * was saved as, or a pad a lever holds would send in between.
     */
    private boolean powered;
    /**
     * On the server, the look its clients were last told ({@link LogicPadBlockEntity#syncToClients});
     * on a client, the look the server told it. Null: nothing told yet, or something else that is seen changed since.
     */
    @NotSaved("told to clients with every update of the pad, and worked out from the settings on the server")
    private @Nullable PadLook told;
    /** Read out of what a client was told, which holds nothing the pad is set to: a copy made in creative, before it is taken in ({@link #settleACopy}). */
    @NotSaved("a copy is taken in as it comes into the world")
    private boolean copied;
    /** This pad's lines in its network's ledger, handed in again with the next move ({@link NetworkLedger}). */
    @NotSaved("found again by the first move that is counted")
    @Nullable Book.Line<Subject.Place> worked;
    @NotSaved("found again by the first move that is counted")
    @Nullable Book.Line<Subject.Place> fed;
    @NotSaved("found again by the first move that is counted")
    @Nullable Book.Line<Subject.Place> drew;
    /** Game time of the last move of it that was counted. */
    @NotSaved("nothing is counted before somebody looks")
    long workedAt;

    /**
     * The game tick in which this pad was made for a plate that arrived with nobody's hand on it
     * ({@link LogicPadBlockEntity#matchState}), or -1. {@link LogicPadBlock#setPlacedBy} asks it:
     * a pad made in the tick it is called in is the one its placer just laid.
     */
    @NotSaved("only the tick a pad arrives in is asked about, by the setPlacedBy of that tick")
    private long arrivedAt = -1;
    /** The game tick in which all it is set to and holds came out of the item it was laid with ({@link #layACopy}), or -1. */
    @NotSaved("only the tick a pad arrives in is asked about, by the setPlacedBy of that tick and by a claim that takes it back out")
    private long filledAt = -1;

    private final ItemStackHandler upgrades = new LazySlots(UPGRADE_SLOTS) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return PadFace.this.isUpgradeValid(slot, stack);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            changed();
        }
    };

    /** Which slots of {@link #filters} hold one, a bit each: a send asks for two, and most pads have none. */
    @NotSaved("read off the slots")
    private long filled;

    /** One Filter item per channel and filterable kind, in the slot the window shows for that link. */
    private final ItemStackHandler filters = new LazySlots(FILTER_SLOTS) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.getItem() instanceof FilterItem;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onLoad() {
            // A pad saved with one Filter per channel spreads them out: each one was for items. One
            // saved with two per channel, items and fluids, moves them over to make room for the
            // redstone tab's. One saved with three has them where they are, and none for chemicals.
            if (stacks.size() < FILTER_SLOTS) {
                int perChannel = Math.clamp(stacks.size() / CHANNELS, 1, FILTERS_PER_CHANNEL);
                NonNullList<ItemStack> widened = NonNullList.withSize(FILTER_SLOTS, ItemStack.EMPTY);
                for (int slot = 0; slot < stacks.size() && slot < CHANNELS * perChannel; slot++) {
                    widened.set((slot / perChannel) * FILTERS_PER_CHANNEL + slot % perChannel, stacks.get(slot));
                }
                stacks = widened;
            }
            for (int slot = 0; slot < FILTER_SLOTS; slot++) {
                note(slot);
            }
            super.onLoad();
        }

        @Override
        protected void onContentsChanged(int slot) {
            note(slot);
            changed();
        }

        private void note(int slot) {
            filled = getStackInSlot(slot).isEmpty() ? filled & ~(1L << slot) : filled | 1L << slot;
        }
    };

    private @Nullable BlockCapabilityCache<IItemHandler, @Nullable Direction> itemTarget;
    private @Nullable BlockCapabilityCache<IFluidHandler, @Nullable Direction> fluidTarget;
    private @Nullable BlockCapabilityCache<IEnergyStorage, @Nullable Direction> energyTarget;
    private @Nullable Supplier<@Nullable ChemicalStore> chemicalTarget;
    private @Nullable Supplier<@Nullable SystemStore> systemTarget;
    private @Nullable SystemViews systemViews;

    /**
     * The block this pad was last seen on, and whether a block it stood on ever had anything
     * to move behind this face. The two tell a host that was swapped for something a pad has
     * no business on (a chest for a stone) from one that changed its name and stayed what it
     * was (a cauldron emptied, a barrel upgraded in place); see {@link #lostItsHost()}.
     */
    private @Nullable Block hostBlock;
    private boolean served;

    /**
     * {@link #changes()}, and the count {@link #sensesContents} was last worked out at: every change of what a block holds asks
     * the pads beside it, a chest a pad fills as often as the pad fills it.
     */
    @NotSaved("counts from where the pad was loaded; only what is worked out since asks for it")
    private int changes;
    @NotSaved("a cache of sensesContents(): -1 works it out again")
    private int sensedAt = -1;
    @NotSaved("a cache of sensesContents(), worked out again at -1")
    private boolean senses;

    @NotSaved("a cache of patternTargets(), worked out again every few seconds and whenever something about this pad changes")
    private @Nullable PatternTargets targets;
    @NotSaved("when targets was worked out")
    private long targetsIn;
    @NotSaved("at which count of changes targets was worked out")
    private int targetsAt;
    @NotSaved("on which network targets was worked out")
    private @Nullable UUID targetsOn;
    @NotSaved("for whom targets was worked out")
    private PatternTargets.@Nullable Eye targetsSeenBy;

    /** What a block pushing into this pad talks to; made when first asked for. */
    private @Nullable PadPassthrough passthrough;
    /** A push that lands on another pad and would come straight back stops here instead. */
    private static int pushing;
    /** What a pusher is called is being worked out: a block that hands on what another offers can lead back to the pad that asks. */
    private static boolean naming;
    /** The machine the last whole pattern through this pad went to, where a turning spread goes on from; never saved. */
    @Nullable GlobalPos lastServed;

    public PadFace(LogicPadBlockEntity host, Direction direction) {
        this.host = host;
        this.direction = direction;
    }

    public LogicPadBlockEntity host() {
        return host;
    }

    public Direction direction() {
        return direction;
    }

    public @Nullable Level level() {
        return host.getLevel();
    }

    public BlockPos hostPos() {
        return host.getBlockPos();
    }

    public PadRef ref() {
        return new PadRef(host.globalPos(), direction);
    }

    /** It came out of a save at that time: each of its cards sends first in a tick of its own, by a number that is the same after every load. */
    void startApart(long time, int longest) {
        for (PadChannel card : links.all()) {
            int own = ((hostPos().hashCode() * 31 + direction.ordinal()) * 31 + card.index()) * 31 + card.kind().ordinal();
            card.startAt(time, Mth.murmurHash3Mixer(own), longest);
        }
    }

    // ------------------------------------------------------------------ channels

    /** What this pad does with one kind on one channel, to be set or shown; whoever walks all of them asks {@link #linkIfSet}. */
    public PadChannel link(int channel, TransferKind kind) {
        PadChannel link = links.at(channel, kind);
        if (link == null) {
            link = new PadChannel(this, Math.floorMod(channel, CHANNELS), kind);
            links.add(link);
        }
        return link;
    }

    /** {@link #link} for a look at it: null for one nobody ever set, which does nothing and has every number as it starts. */
    public @Nullable PadChannel linkIfSet(int channel, TransferKind kind) {
        return links.at(channel, kind);
    }

    public ItemStackHandler filterHandler() {
        return filters;
    }

    /** Where a channel's Filter for a kind sits in {@link #filterHandler()}; -1 for energy, which has none. */
    public static int filterSlot(int channel, TransferKind kind) {
        int row = Math.floorMod(channel, CHANNELS);
        return switch (kind) {
            case ITEM -> row * FILTERS_PER_CHANNEL;
            case FLUID -> row * FILTERS_PER_CHANNEL + 1;
            case REDSTONE -> row * FILTERS_PER_CHANNEL + 2;
            case CHEMICAL -> CHEMICAL_FILTERS + row;
            case ENERGY -> -1;
        };
    }

    public ItemStack filter(int channel, TransferKind kind) {
        int slot = filterSlot(channel, kind);
        return slot < 0 || (filled & 1L << slot) == 0 ? ItemStack.EMPTY : filters.getStackInSlot(slot);
    }

    /** The pad on one side of a pad block, or null: none is there, or its chunk is not. */
    public static @Nullable PadFace at(Level level, BlockPos pos, Direction direction) {
        LogicPadBlockEntity block = LiveChunks.entityAt(level, pos, LogicPadBlockEntity.class);
        return block == null ? null : block.face(direction);
    }

    // ------------------------------------------------------------------ the block it serves

    public BlockPos targetPos() {
        return hostPos().relative(direction);
    }

    /**
     * Whether the block behind this face can be worked with. A pad at the edge of a chunk stands on one of
     * the next, and what it moved in or out of a chunk that is only in memory would not be written down
     * with what it moved here. Of its own chunk whoever has the pad in hand has asked.
     */
    boolean hostIsThere() {
        Level level = level();
        if (level == null) {
            return false;
        }
        BlockPos here = hostPos();
        boolean sameChunk = here.getX() >> 4 == here.getX() + direction.getStepX() >> 4
                && here.getZ() >> 4 == here.getZ() + direction.getStepZ() >> 4;
        return sameChunk || LiveChunks.isThere(level, targetPos());
    }

    /** The server's level while {@link #hostIsThere}, else null: whatever is asked of the block behind this face asks this first. */
    private @Nullable ServerLevel hostLevel() {
        return level() instanceof ServerLevel serverLevel && hostIsThere() ? serverLevel : null;
    }

    /**
     * What this pad puts items into: the slots of the block behind its face, or the whole system
     * where that block is a way into one ({@link SystemStores}).
     */
    public @Nullable IItemHandler targetItems() {
        SystemViews system = system();
        return system == null ? blockItems() : seen(system.itemsIn());
    }

    /** As {@link #targetItems}, with a slot for every part a pattern can have. */
    @Nullable IItemHandler targetItemsForAPattern() {
        SystemViews system = system();
        return system == null ? blockItems() : seen(system.itemsForAPattern());
    }

    /**
     * What this pad takes items out of: the slots of the block behind its face. Of a way into a system too, what
     * its own slots have in stock and nothing else of the system.
     */
    @Nullable IItemHandler sourceItems() {
        return blockItems();
    }

    private boolean isEverybodys() {
        return level() instanceof ServerLevel serverLevel
                && LinkNetworkManager.get(serverLevel.getServer()).sharing(networkId) == Sharing.PUBLIC;
    }

    /** The system the block behind this face is a way into, as this pad's sends see it; null for any other block. */
    private @Nullable SystemViews system() {
        ServerLevel serverLevel = SystemStores.present() ? hostLevel() : null;
        if (serverLevel == null) {
            return null;
        }
        if (systemTarget == null) {
            systemTarget = SystemStores.behind(serverLevel, targetPos(), direction.getOpposite());
        }
        SystemStore now = systemTarget.get();
        if (now == null) {
            systemViews = null;
        } else if (systemViews == null || systemViews.system() != now) {
            systemViews = new SystemViews(now);
        }
        return systemViews;
    }

    /** Whether this is still the pad on its face of its block. */
    boolean stands() {
        return !host.isRemoved() && host.face(direction) == this;
    }

    /** The system behind this face, or null for a block that is no way into one. */
    public @Nullable SystemStore targetSystem() {
        SystemViews system = system();
        return system == null ? null : system.system();
    }

    private @Nullable IItemHandler blockItems() {
        ServerLevel serverLevel = hostLevel();
        if (serverLevel == null) {
            return null;
        }
        if (itemTarget == null) {
            itemTarget = BlockCapabilityCache.create(
                    Capabilities.ItemHandler.BLOCK, serverLevel, targetPos(), direction.getOpposite());
        }
        return seen(itemTarget.getCapability());
    }

    /** {@link #targetItems} for fluids. */
    public @Nullable IFluidHandler targetFluids() {
        SystemViews system = system();
        return system == null ? blockFluids() : seen(system.fluidsIn());
    }

    /** {@link #targetItemsForAPattern} for fluids. */
    @Nullable IFluidHandler targetFluidsForAPattern() {
        SystemViews system = system();
        return system == null ? blockFluids() : seen(system.fluidsForAPattern());
    }

    /** {@link #sourceItems} for fluids. */
    @Nullable IFluidHandler sourceFluids() {
        return blockFluids();
    }

    private @Nullable IFluidHandler blockFluids() {
        ServerLevel serverLevel = hostLevel();
        if (serverLevel == null) {
            return null;
        }
        if (fluidTarget == null) {
            fluidTarget = BlockCapabilityCache.create(
                    Capabilities.FluidHandler.BLOCK, serverLevel, targetPos(), direction.getOpposite());
        }
        return seen(fluidTarget.getCapability());
    }

    public @Nullable IEnergyStorage targetEnergy() {
        ServerLevel serverLevel = hostLevel();
        if (serverLevel == null) {
            return null;
        }
        if (energyTarget == null) {
            energyTarget = BlockCapabilityCache.create(
                    Capabilities.EnergyStorage.BLOCK, serverLevel, targetPos(), direction.getOpposite());
        }
        return seen(energyTarget.getCapability());
    }

    /** {@link #targetItems} for chemicals; null for a block without any, and in a game without a mod that has them. */
    public @Nullable ChemicalStore targetChemicals() {
        SystemViews system = systemWithChemicals();
        return system == null ? blockChemicals() : seen(system.chemicalsIn());
    }

    /** {@link #targetItemsForAPattern} for chemicals. */
    @Nullable ChemicalStore targetChemicalsForAPattern() {
        SystemViews system = systemWithChemicals();
        return system == null ? blockChemicals() : seen(system.chemicalsForAPattern());
    }

    /** {@link #sourceItems} for chemicals. */
    @Nullable ChemicalStore sourceChemicals() {
        return blockChemicals();
    }

    private @Nullable SystemViews systemWithChemicals() {
        SystemViews system = Chemicals.present() ? system() : null;
        return system != null && system.system().keepsChemicals() ? system : null;
    }

    private @Nullable ChemicalStore blockChemicals() {
        ServerLevel serverLevel = Chemicals.present() ? hostLevel() : null;
        if (serverLevel == null) {
            return null;
        }
        if (chemicalTarget == null) {
            chemicalTarget = Chemicals.behind(serverLevel, targetPos(), direction.getOpposite());
        }
        return seen(chemicalTarget.get());
    }

    public void invalidateTargets() {
        itemTarget = null;
        fluidTarget = null;
        energyTarget = null;
        chemicalTarget = null;
        systemTarget = null;
        systemViews = null;
    }

    // ------------------------------------------------------------------ the block it stands on

    /** Anything found behind the face makes this a pad that serves its block, from then on. */
    private <T> @Nullable T seen(@Nullable T found) {
        if (found != null && !served) {
            served = true;
            Level level = level();
            if (hostBlock == null && level != null) {
                hostBlock = level.getBlockState(targetPos()).getBlock();
            }
            host.setChanged();
        }
        return found;
    }

    private boolean offersAnything() {
        boolean items = targetItems() != null;
        boolean fluids = targetFluids() != null;
        boolean energy = targetEnergy() != null;
        boolean chemicals = targetChemicals() != null;
        // Each lookup is kept and listened for from here on, and a pad moves one kind of the four as a rule.
        invalidateTargets();
        return items || fluids || energy || chemicals;
    }

    /** A pad that was just put on looks at what it was put on. */
    void lookAtHost() {
        ServerLevel serverLevel = hostLevel();
        if (serverLevel != null) {
            hostBlock = serverLevel.getBlockState(targetPos()).getBlock();
            offersAnything();
        }
    }

    /** The block it is on, for whoever only looks: while that chunk is away the one it was last seen on, and nothing loads it. */
    public Block standsOn() {
        Level level = level();
        if (level != null && hostIsThere()) {
            return level.getBlockState(targetPos()).getBlock();
        }
        return hostBlock == null ? Blocks.AIR : hostBlock;
    }

    /** Whether this is another block than the one the pad was last seen on. */
    boolean standsOnAnother(Block block) {
        return hostBlock != block;
    }

    /**
     * Looks again at the block behind the face a moment after it became a different block,
     * and says whether the pad has to come off. It comes off a block that is nothing to stand
     * on, and it comes off when it had something to move here and the new block offers
     * nothing: no items, no fluid, no energy, no chemical behind this face. A new block that does offer
     * something is the same machine under another name as far as a pad can tell (a cauldron
     * that was emptied is another block, and so is a barrel with a tier put into it), and a
     * pad that never served anything is on its block for a reason that is not the block's
     * inventory, a redstone signal for one. A stand-in another mod put there for a moment
     * ({@link ModTags.Blocks#PAD_HOST_STAND_INS}) is not the new block yet: the pad waits, and
     * is told again when the stand-in becomes air or a block.
     */
    boolean lostItsHost() {
        ServerLevel serverLevel = hostLevel();
        if (serverLevel == null) {
            return false;
        }
        BlockState now = serverLevel.getBlockState(targetPos());
        if (LogicPadBlock.nothingToStandOn(now)) {
            return true;
        }
        if (now.getBlock() == hostBlock || now.is(ModTags.Blocks.PAD_HOST_STAND_INS)) {
            return false;
        }
        boolean hadSomethingToMove = served;
        hostBlock = now.getBlock();
        invalidateTargets();
        boolean offers = offersAnything();
        host.setChanged();
        return hadSomethingToMove && !offers;
    }

    /** The last resort of a send that neither end will hold: on the floor at this pad, never nowhere. */
    void spill(ItemStack stack) {
        Level level = level();
        if (level != null) {
            MachineBlockEntity.spill(level, hostPos(), stack);
        }
    }

    // ------------------------------------------------------------------ pushed into the pad

    /** What a block pushing into this pad's face talks to; see {@link PadPassthrough}. */
    public PadPassthrough passthrough() {
        if (passthrough == null) {
            passthrough = new PadPassthrough(this);
        }
        return passthrough;
    }

    private @Nullable LinkNetworkManager manager() {
        return networkId != null && level() instanceof ServerLevel serverLevel
                ? LinkNetworkManager.get(serverLevel.getServer())
                : null;
    }

    /** Where what this pad's pushes carry is written down, while somebody has its network's overview or its statistics open; null otherwise. */
    @Nullable NetworkLedger ledger() {
        LinkNetworkManager manager = manager();
        return manager == null ? null : manager.ledger(networkId);
    }

    /**
     * Whether something pushed into the pad may leave through a channel: the link's PU switch is
     * on and Push's redstone mode allows. PU is its own switch because EX is the timed pull, and a hopper
     * behind the pad would be pulled from as well as pushing. What a push skips is the clock, the
     * Amount, the keep-behind and the fee.
     */
    boolean pushesOn(@Nullable PadChannel link) {
        return link != null && link.pushEnabled() && link.canRun(PadAction.PUSH);
    }

    /** What one channel does with what is left of a push: sends on what it can, and says how much that was. */
    private interface ChannelPush {
        long send(int channel, PadChannel link, List<PadFace> receivers, long left, @Nullable NetworkLedger ledger);
    }

    /**
     * Something the block behind this pad pushed into it, sent on at once: over every channel that pushes its kind, one
     * after the other, until nothing is left.
     *
     * @return how much went somewhere
     */
    private long pushOverChannels(TransferKind kind, long amount, boolean simulate, ChannelPush push) {
        LinkNetworkManager manager = manager();
        if (manager == null || amount <= 0 || pushing > 0 || !inReach()) {
            return 0;
        }
        NetworkLedger ledger = simulate ? null : manager.ledger(networkId);
        long carried = 0;
        pushing++;
        try {
            for (int channel = 0; channel < CHANNELS && carried < amount; channel++) {
                PadChannel link = linkIfSet(channel, kind);
                List<PadFace> receivers = pushesOn(link) ? manager.receiversFor(this, channel, kind, simulate) : List.of();
                if (receivers.isEmpty()) {
                    continue;
                }
                carried += push.send(channel, link, receivers, amount - carried, ledger);
                // A promise is one channel's: the next may lead to the same block, and its room is there once.
                if (simulate && carried > 0) {
                    break;
                }
            }
        } finally {
            pushing--;
        }
        return carried;
    }

    /** @return what of the pushed items nobody took */
    public ItemStack pushItems(ItemStack stack, boolean simulate) {
        int went = (int) pushOverChannels(TransferKind.ITEM, stack.getCount(), simulate, (channel, link, receivers, left, ledger) -> {
            ItemStack pushed = left == stack.getCount() ? stack : stack.copyWithCount((int) left);
            ItemStack rest = LinkTransfer.pushItems(link, OneStore.doorOf(targetItems()), link.distribution(PadAction.PUSH), pushed, receivers, channel, simulate, ledger);
            int sent = (int) left - rest.getCount();
            if (ledger != null) {
                ledger.sent(link, PadAction.PUSH, stack, sent);
            }
            return sent;
        });
        return went == 0 ? stack : went == stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - went);
    }

    /**
     * A pattern pushed into this pad whole ({@link WholePush}): every part to one machine that the
     * receivers reach, or nothing at all. {@code pusherSides} are the faces of the block behind
     * this pad that push the same patterns, and a linked pad in reach on any of them is a door of
     * the same push, this one no more than the others: the pusher takes the first one's no for all
     * of them. {@code busy}, when the pusher blocks, says what a machine is still busy with.
     *
     * @return whether the whole pattern went
     */
    public boolean pushWhole(PatternParts parts, Set<Direction> pusherSides, @Nullable WholePush.Busy busy) {
        return pushWhole(parts, parts, pusherSides, busy, WholePush.Round.alone());
    }

    /** The same as one of many pushes in a tick: {@code what} tells one pattern from another, by {@code equals}. */
    public boolean pushWhole(PatternParts parts, Object what, Set<Direction> pusherSides, @Nullable WholePush.Busy busy, WholePush.Round round) {
        Runnable push = planWhole(parts, what, pusherSides, busy, round);
        if (push != null) {
            push.run();
        }
        return push != null;
    }

    /**
     * The same in two steps, for a pusher that asks first and lets go of its things on a yes.
     *
     * @return what pushes the pattern where it was found to fit, to be run before anything there changes, or null where it does not fit
     */
    public @Nullable Runnable planWhole(PatternParts parts, Set<Direction> pusherSides, @Nullable WholePush.Busy busy) {
        return planWhole(parts, parts, pusherSides, busy, WholePush.Round.alone());
    }

    private @Nullable Runnable planWhole(PatternParts parts, Object what, Set<Direction> pusherSides, @Nullable WholePush.Busy busy, WholePush.Round round) {
        LinkNetworkManager manager = manager();
        List<PadFace> doors = manager == null || pushing > 0 || parts.isEmpty() ? List.of() : doors(pusherSides);
        if (doors.isEmpty()) {
            return null;
        }
        pushing++;
        try {
            Runnable push = WholePush.plan(manager, doors, parts, what, busy, round);
            return push == null ? null : () -> carryOut(push);
        } finally {
            pushing--;
        }
    }

    /**
     * What the pushes of the block behind this pad have found out in this tick, whichever pad on it was asked; {@code through} is the one
     * side it asks through, for a part on a cable and whatever else has no other.
     */
    public WholePush.Round pushesOfThisTick(@Nullable Direction through) {
        LinkNetworkManager manager = manager();
        Level level = level();
        return manager == null || level == null ? WholePush.Round.alone() : manager.roundOf(level, targetPos(), through);
    }

    private void carryOut(Runnable push) {
        pushing++;
        try {
            push.run();
        } finally {
            pushing--;
        }
    }

    /** The machines a pattern pushed in here could go to, as the network is now. */
    public WholePush.Machines pushesTo(Set<Direction> pusherSides) {
        LinkNetworkManager manager = manager();
        return manager == null ? WholePush.Machines.NONE : WholePush.machines(manager, doors(pusherSides));
    }

    /** What a pattern pushed in here goes to, for a list that names the pusher by it; the same from every pad on one pusher. */
    public PatternTargets patternTargets(Set<Direction> pusherSides, PatternTargets.Eye eye) {
        // Before what this pad has kept: in a ring of two pads each would put the other's last answer into its own, longer each time.
        if (naming) {
            return PatternTargets.aPad();
        }
        Level level = level();
        long now = level == null ? 0 : level.getGameTime();
        long turn = Math.floorDiv(now + Math.floorMod(targetPos().hashCode(), PatternTargets.KEPT), PatternTargets.KEPT);
        if (targets != null && targetsIn == turn && targetsAt == changes && targetsSeenBy == eye && Objects.equals(targetsOn, networkId)) {
            return targets;
        }
        naming = true;
        try {
            LinkNetworkManager manager = manager();
            targets = PatternTargets.of(this, manager, manager == null ? List.of() : doors(pusherSides), eye);
            targetsIn = turn;
            targetsAt = changes;
            targetsOn = networkId;
            targetsSeenBy = eye;
            return targets;
        } finally {
            naming = false;
        }
    }

    /** Every linked pad in reach on a face of the pusher that pushes: this one first, where it is one. */
    private List<PadFace> doors(Set<Direction> pusherSides) {
        List<PadFace> doors = new ArrayList<>();
        if (isDoor()) {
            doors.add(this);
        }
        Level level = level();
        for (Direction side : Direction.values()) {
            PadFace door = level == null || side == direction.getOpposite() || !pusherSides.contains(side)
                    ? null : at(level, targetPos().relative(side), side.getOpposite());
            if (door != null && door.isDoor()) {
                doors.add(door);
            }
        }
        return doors;
    }

    private boolean isDoor() {
        return isLinked() && inReach();
    }

    /** @return how much of the pushed fluid went somewhere, in millibuckets */
    public int pushFluid(FluidStack fluid, IFluidHandler.FluidAction action) {
        return (int) pushOverChannels(TransferKind.FLUID, fluid.getAmount(), action.simulate(), (channel, link, receivers, left, ledger) -> {
            int sent = LinkTransfer.pushFluid(link, OneStore.doorOf(targetFluids()), link.distribution(PadAction.PUSH),
                    fluid.copyWithAmount((int) left), receivers, channel, action, ledger);
            if (ledger != null) {
                ledger.sent(link, PadAction.PUSH, fluid, sent);
            }
            return sent;
        });
    }

    /** @return how much of the pushed chemical went somewhere, in millibuckets */
    public long pushChemical(ResourceLocation chemical, long amount, boolean simulate) {
        return pushOverChannels(TransferKind.CHEMICAL, amount, simulate, (channel, link, receivers, left, ledger) -> {
            long sent = LinkTransfer.pushChemical(link, link.distribution(PadAction.PUSH), chemical, left, receivers, channel, simulate, ledger);
            if (ledger != null) {
                ledger.sent(link, PadAction.PUSH, chemical, sent);
            }
            return sent;
        });
    }

    /** @return how much of the pushed FE went somewhere */
    public int pushEnergy(int amount, boolean simulate) {
        return (int) pushOverChannels(TransferKind.ENERGY, amount, simulate, (channel, link, receivers, left, ledger) -> {
            if (ledger != null) {
                ledger.energyLeaves();
            }
            int sent = LinkTransfer.pushEnergy(OneStore.doorOf(targetEnergy()), link.distribution(PadAction.PUSH),
                    (int) left, receivers, channel, simulate, ledger);
            if (ledger != null) {
                ledger.energySent(link, PadAction.PUSH, sent);
            }
            return sent;
        });
    }

    // ------------------------------------------------------------------ redstone over the network

    /** The redstone level this pad gives the block behind it, from the channels it receives on. */
    public int signalOut() {
        return signalOut;
    }

    /**
     * The network's word on what this pad emits. The neighbours are told the way a lever tells
     * them: the pad's own, and those of the block the pad is on, so a lamp behind a powered
     * stone hears it too. At the edge of what is loaded they are told later ({@link #tellOfSignal}).
     *
     * @return whether it changed
     */
    public boolean setSignalOut(int level) {
        int clamped = Math.clamp(level, 0, 15);
        if (clamped == signalOut) {
            return false;
        }
        signalOut = clamped;
        signalOwed = true;
        host.setChanged();
        tellOfSignal();
        return true;
    }

    /**
     * Tells the blocks around of a level they have not heard of, or has the block's tick do it: that
     * one runs when everything around is there, and a save keeps that it is owed.
     */
    void tellOfSignal() {
        if (!signalOwed || !(level() instanceof ServerLevel serverLevel)) {
            return;
        }
        Block pad = ModBlocks.LOGIC_PAD.get();
        if (LiveChunks.tellAround(serverLevel, hostPos(), pad) && LiveChunks.tellAround(serverLevel, targetPos(), pad)) {
            signalOwed = false;
            host.setChanged();
        } else {
            serverLevel.scheduleTick(hostPos(), pad, 1);
        }
    }

    /**
     * What this pad reads for one channel, 0 to 15, by the link's {@link SignalSource}: the power
     * reaching the pad's block from any side (a lever beside it, dust into it, the block behind it
     * with a lever on it: what a lamp in the pad's place would see), or the comparator reading or
     * the stock of the block behind it. The block's own output is left out of the reading, or a
     * pad that sends and receives on one channel would hold itself high forever.
     */
    public int readSignal(int channel) {
        Level level = level();
        if (level == null) {
            return 0;
        }
        PadChannel link = link(channel, TransferKind.REDSTONE);
        BlockPos target = targetPos();
        return switch (link.signalSource()) {
            case SIGNAL -> host.powerHere(level);
            case COMPARATOR -> {
                if (!hostIsThere()) {
                    yield 0;
                }
                BlockState state = level.getBlockState(target);
                yield state.hasAnalogOutputSignal() ? state.getAnalogOutputSignal(level, target) : 0;
            }
            case STOCK -> stockLevel(channel, link);
        };
    }

    /** A comparator's arithmetic over what the link's filter lets through: full at the link's number, one at the first. */
    private int stockLevel(int channel, PadChannel link) {
        ItemStack filter = link.filter();
        int full = link.keep(PadAction.OUT);
        SystemViews system = system();
        long count = 0;
        if (system != null && FilterItem.contents(filter).namesItemsForOut() && !isEverybodys()) {
            count = system.holdsOf(channel, FilterItem.contents(filter), Math.max(full, 1));
        } else {
            IItemHandler handler = blockItems();
            if (handler == null) {
                return 0;
            }
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                int at = slot;
                Predicate<ItemStack> read = stack -> isRead(LinkTransfer.at(handler, FilterItem.itemRule(filter, stack, PadAction.IN)), at)
                        && isRead(LinkTransfer.at(handler, FilterItem.itemRule(filter, stack, PadAction.OUT)), at);
                // An entry for blocks of iron counts the blocks a Depot would give, though it shows ingots.
                ItemStack stack = handler instanceof CountedItems.InForms forms ? forms.getStackInSlot(slot, read) : handler.getStackInSlot(slot);
                if (!stack.isEmpty() && read.test(stack)) {
                    count += stack.getCount();
                }
            }
        }
        if (count <= 0) {
            return 0;
        }
        if (full <= 0 || count >= full) {
            return 15;
        }
        return 1 + (int) (14 * count / full);
    }

    private static boolean isRead(FilterRule rule, int slot) {
        return rule.passes() && rule.slot(slot);
    }

    /** Whether a redstone link here reads what the block holds, so a change in that is worth a look. */
    public boolean sensesContents() {
        if (sensedAt != changes) {
            senses = false;
            for (int channel = 0; channel < CHANNELS; channel++) {
                PadChannel link = linkIfSet(channel, TransferKind.REDSTONE);
                senses |= link != null && link.extractEnabled() && link.signalSource() != SignalSource.SIGNAL;
            }
            sensedAt = changes;
        }
        return senses;
    }

    /** Counts what changed about this pad, its settings and what lies in its slots: an answer worked out from them is kept with the count. */
    int changes() {
        return changes;
    }

    /** Something about this pad is no longer what it was, and nobody is to be told of it yet. */
    void touched() {
        changes++;
    }

    // ------------------------------------------------------------------ network membership

    public @Nullable UUID networkId() {
        return networkId;
    }

    public boolean isLinked() {
        return networkId != null;
    }

    /** What the network is called, as of the last time the manager told this pad. */
    public String networkName() {
        return networkName;
    }

    /** The dimension the network's centre is in. */
    public @Nullable ResourceKey<Level> networkHome() {
        return networkHome;
    }

    /** The mean position of every pad on the network, in its home dimension. */
    public Vec3 networkCenter() {
        return networkCenter;
    }

    /** The network's colour, RGB without alpha; zero until the manager has said. */
    public int networkColour() {
        return networkColour;
    }

    /** The kinds this pad has In, Out or Push on for, a bit a kind, by channel: what its network has of it on record. */
    public byte[] cardsOn() {
        byte[] cards = new byte[CHANNELS];
        for (int channel = 0; channel < CHANNELS; channel++) {
            cards[channel] = (byte) cardsOn(channel);
        }
        return cards;
    }

    public int cardsOn(int channel) {
        int cards = 0;
        for (TransferKind kind : TransferKind.all()) {
            PadChannel link = linkIfSet(channel, kind);
            cards |= link != null && link.participates() ? ChannelSettings.bit(link.kind()) : 0;
        }
        return cards;
    }

    /**
     * Until 2026-12-28 a kind was switched on for a channel by itself, and a card of another kind stood still there. A pad
     * of such a save has those cards off once, so nothing begins to move that did not; one of this version is left alone.
     *
     * @param network what its network lets a channel carry, a bit a kind; null for a pad on none, which has its own word
     * @return whether a card was on that is off now
     */
    boolean leaveSwitchesBehind(@Nullable IntUnaryOperator network) {
        byte[] own = oldSwitches;
        oldSwitches = null;
        return own != null && switchOffBeyond(network == null ? channel -> own[channel] : network);
    }

    /** Puts every card off whose kind is not among these, a bit a kind, by channel; whether there was one. */
    boolean switchOffBeyond(IntUnaryOperator kinds) {
        boolean switched = false;
        for (int channel = 0; channel < CHANNELS; channel++) {
            for (TransferKind kind : TransferKind.all()) {
                PadChannel link = linkIfSet(channel, kind);
                if (link != null && link.participates() && (kinds.applyAsInt(channel) & ChannelSettings.bit(link.kind())) == 0) {
                    link.switchOff();
                    switched = true;
                }
            }
        }
        return switched;
    }

    public @Nullable UUID placer() {
        return placer;
    }

    /** Whether the player paused this pad; see {@link PadChannel#canRun}. */
    public boolean paused() {
        return paused;
    }

    /** Whether redstone reaches this pad's own block; see {@link PadChannel#canRun}. */
    public boolean isPowered() {
        return powered;
    }

    /**
     * Only a link that minds the signal is news to the network, and only on its own channel: a
     * redstone clock beside a pad would otherwise have the whole network sorted again at every beat.
     */
    void setPowered(boolean powered) {
        if (this.powered == powered) {
            return;
        }
        this.powered = powered;
        // The lever may stand in the chunk next to this one, and nothing else here changes with it.
        host.setChanged();
        if (networkId == null || !(level() instanceof ServerLevel serverLevel)) {
            return;
        }
        LinkNetworkManager manager = LinkNetworkManager.get(serverLevel.getServer());
        for (PadChannel link : links.all()) {
            if (link.mindsRedstone()) {
                // The pulse may be over before its own tick comes.
                link.startNow();
                manager.linkRuns(networkId, link.index(), link.kind());
            }
        }
    }

    public void setPaused(boolean paused) {
        if (paused != this.paused) {
            this.paused = paused;
            told = null;
            changed();
        }
    }

    /**
     * The channel and kind a window on this pad last showed, so the next window opens there.
     * Neither is saved nor synced: it is where the player was looking, and after a restart the
     * window opens on the first link the pad takes part in, as it always did.
     */
    @NotSaved("where the player was looking; see above")
    private int lastChannel = -1;
    @NotSaved("where the player was looking; see above")
    private @Nullable TransferKind lastKind;

    public void rememberView(int channel, TransferKind kind) {
        lastChannel = channel;
        lastKind = kind;
    }

    /** The channel a window last showed, or -1 when none has since the pad was loaded. */
    public int lastChannel() {
        return lastChannel;
    }

    public @Nullable TransferKind lastKind() {
        return lastKind;
    }

    /**
     * The Reset tab: every link, the kinds the pad remembers, the label and the pause back to a
     * fresh pad's, and every filter and upgrade taken out. The pad stays on its network, and what
     * a channel carries there is the network's, so that is left alone.
     *
     * @return the filters and upgrades that came out, for the player
     */
    public List<ItemStack> blank() {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStackHandler handler : List.of(filters, upgrades)) {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                ItemStack stack = handler.getStackInSlot(slot);
                if (!stack.isEmpty()) {
                    out.add(stack.copy());
                    handler.setStackInSlot(slot, ItemStack.EMPTY);
                }
            }
        }
        unset();
        return out;
    }

    /** Set to nothing, as a fresh pad is, with what it holds still in it. */
    void unset() {
        resetLinks();
        label = "";
        paused = false;
        told = null;
        changed();
    }

    /** Every link as on a fresh pad, without a word to the network: {@link PadChannel#reset}. */
    void resetLinks() {
        for (PadChannel link : links.all()) {
            link.reset();
        }
    }

    /** Whether {@link #blank} or another pad's settings would take anything off this pad. */
    public boolean hasAnythingSet() {
        if (!label.isEmpty()) {
            return true;
        }
        for (ItemStackHandler handler : List.of(filters, upgrades)) {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                if (!handler.getStackInSlot(slot).isEmpty()) {
                    return true;
                }
            }
        }
        for (PadChannel link : links.all()) {
            if (!link.isBlank()) {
                return true;
            }
        }
        return false;
    }

    public void setPlacer(@Nullable UUID placer) {
        this.placer = placer;
        changed();
    }

    /**
     * Takes in a pad a player in creative copied: whoever places it is who placed it, and of its label it keeps what the network
     * knows, for the settings that went with it did not come along ({@link LinkNetworkManager#settleTheLabelOfACopy}).
     */
    void settleACopy(LinkNetworkManager manager, long gameTime) {
        if (copied) {
            copied = false;
            told = null;
            arrived(gameTime);
            manager.settleTheLabelOfACopy(this);
        }
    }

    /**
     * Takes in what the pad was set to and held that this one is a copy of. The signal that one gave and the block it was on are no
     * matter here: a lamp behind the copy stayed dark, and the copy fell off the dirt that grew grass.
     */
    void layACopy(CompoundTag from, ServerLevel level, boolean byNobody) {
        for (String there : List.of(KEY_SIGNAL_OUT, KEY_SIGNAL_OWED, KEY_HOST, KEY_SERVED, KEY_POWERED, KEY_PLACER)) {
            from.remove(there);
        }
        load(from, level.registryAccess());
        lookAtHost();
        settleACopy(LinkNetworkManager.get(level.getServer()), level.getGameTime());
        if (byNobody) {
            setNetworkId(null);
            unset();
        }
        filledAt = level.getGameTime();
    }

    /** Whether it was laid in this tick as a copy: its item keeps all of it where a claim does not let the pad stand. */
    boolean isFilledByItsItem(long gameTime) {
        return filledAt == gameTime;
    }

    void arrived(long gameTime) {
        arrivedAt = gameTime;
    }

    boolean arrivedAt(long gameTime) {
        return arrivedAt == gameTime;
    }

    public String label() {
        return label;
    }

    /** Writes the label on the pad and nothing more; the network side of a label is {@link LinkNetworkManager#relabel}. */
    public void setLabel(String label) {
        String clean = LinkNetworkManager.cleanLabel(label);
        if (clean.equals(this.label)) {
            return;
        }
        this.label = clean;
        host.setChanged();
        host.syncToClients();
    }

    int labelSince() {
        return labelSince;
    }

    void setLabelSince(int deletions) {
        if (deletions != labelSince) {
            labelSince = deletions;
            host.setChanged();
        }
    }

    void setNetworkId(@Nullable UUID id) {
        this.networkId = id;
        // Whatever the links had sorted was for the old network.
        for (PadChannel link : links.all()) {
            link.setReceivers(null);
        }
        if (id == null) {
            networkName = "";
            networkHome = null;
            networkCenter = Vec3.ZERO;
            networkColour = 0;
            networkReach = LinkReach.NONE;
            setSignalOut(0);
        }
        inReachWorkedOutAt = -1;
        host.setChanged();
        host.syncToClients();
    }

    /** The manager's word on the network, written whenever a pad joins or leaves it or its injectors are refitted. */
    void setNetworkInfo(String name, int colour, ResourceKey<Level> home, Vec3 center, LinkReach reach) {
        boolean known = name.equals(networkName) && colour == networkColour && home.equals(networkHome)
                && center.equals(networkCenter) && reach.equals(networkReach);
        // Taken over all the same: out of a save every pad brings its own copy of what all of them say.
        networkName = name;
        networkColour = colour;
        networkHome = home;
        networkCenter = center;
        networkReach = reach;
        if (known) {
            return;
        }
        inReachWorkedOutAt = -1;
        host.setChanged();
        host.syncToClients();
    }

    // ------------------------------------------------------------------ upgrades

    public ItemStackHandler upgradeHandler() {
        return upgrades;
    }

    // ------------------------------------------------------------------ look

    /**
     * What the pad shows of itself in the world. The server works it out from the settings; a
     * client has what the server told it, since what a channel carries is the network's to know.
     */
    public PadLook look() {
        Level level = level();
        return told != null && level != null && level.isClientSide ? told : PadLook.of(this);
    }

    /** The look clients were last told (or, on a client, the one it was told); null for none yet. */
    public @Nullable PadLook toldLook() {
        return told;
    }

    /** What a pad in a picture shows: nobody tells it ({@link LogicPadBlockEntity#showInAPicture}). */
    void looksLike(PadLook look) {
        told = look;
    }

    /** The pad's clients are being told about it right now. */
    void toldNow() {
        told = PadLook.of(this);
    }

    /**
     * What everybody is told whose game has the block: what the world and the Linking Tool draw of the pad, and nothing it is
     * set to. That goes to whoever opens its window ({@link #saveForWindow}).
     */
    CompoundTag saveForWorld() {
        CompoundTag tag = saveSeen();
        tag.putLong(KEY_LOOK, PadLook.of(this).packed());
        return tag;
    }

    /**
     * What the pad's window is told: the save, with what the pad looks like beside it and without its Filters. The window is
     * told of its slots by itself, and sixty-four full Filters are more than a client can read at once ({@link ClientTag}).
     */
    CompoundTag saveForWindow(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutFilters(registries);
        tag.putLong(KEY_LOOK, PadLook.of(this).packed());
        return tag;
    }

    /** Anything on the pad changed: save it, show it, and give a sleeping network a reason to look. */
    void changed() {
        touched();
        host.setChanged();
        if (told != null && told.equals(PadLook.of(this))) {
            host.tellWindows();
        } else {
            host.syncToClients();
        }
        padChanged();
    }

    /** Something about this pad that decides who sends where moved: the network re-sorts, and runs. */
    public void padChanged() {
        if (level() instanceof ServerLevel serverLevel && networkId != null) {
            LinkNetworkManager.get(serverLevel.getServer()).padChanged(this);
        }
    }

    /** Anything that could give a sleeping network something to do says so. */
    public void wakeNetwork() {
        if (level() instanceof ServerLevel serverLevel && networkId != null) {
            LinkNetworkManager.get(serverLevel.getServer()).wake(networkId);
        }
    }

    // ------------------------------------------------------------------ reach

    /** How far the network's injectors let its pads reach: the same for every pad on it. */
    public LinkReach reach() {
        return networkReach;
    }

    // ------------------------------------------------------------------ tier

    /** The grade of this pad, from the tier upgrade in its slot. */
    public MachineTier tier() {
        return TierUpgradeItem.tierOf(upgrades.getStackInSlot(SLOT_TIER));
    }

    /** The most one send of this pad may carry of a kind at the wait it starts with ({@link MachineTier#linkAmount}). */
    public int amountCeiling(@Nullable TransferKind kind) {
        return amountCeiling(kind, delayStart(kind));
    }

    /**
     * The most one send of this pad may carry of a kind at a wait of {@code delay} ticks: the
     * tier's rate over that wait, so a pad set to a shorter wait sends a smaller lot and moves the
     * same rate. Never under one unit of the kind, never over what the window can show.
     */
    public int amountCeiling(@Nullable TransferKind kind, int delay) {
        return (int) Math.clamp(tier().linkAmount(kind, delay), PadChannel.unitFor(kind), PadChannel.ceilingFor(kind));
    }

    /** The wait between sends of a kind this pad starts with, in ticks. A tier buys a shorter one. */
    public int delayStart(@Nullable TransferKind kind) {
        return tier().linkDelayTicks(kind);
    }

    /** The shortest wait between sends of a kind a player may set on this pad ({@link MachineTier#linkDelayFloor}). */
    public int delayFloor(@Nullable TransferKind kind) {
        return tier().linkDelayFloor(kind);
    }

    /** Blocks from the network's centre this pad may stand, short of a whole dimension ({@link LinkReach#range}). */
    public int range() {
        return networkReach.range();
    }

    /**
     * Whether this pad is close enough to its network's centre to take part.
     *
     * <p>Reach is measured from the centre of all the pads, not pad to pad: the centre moves as
     * pads join and leave, and every pad is judged against the same point, by the same reach,
     * the network's ({@link LinkReach#reaches}).
     */
    public boolean inReach() {
        Level level = level();
        if (networkId == null || networkHome == null || level == null) {
            return false;
        }
        int generation = ServerConfig.generation();
        if (inReachWorkedOutAt != generation) {
            inReachAnswer = networkReach.reaches(level.dimension(), Vec3.atCenterOf(hostPos()), networkHome, networkCenter);
            inReachWorkedOutAt = generation;
        }
        return inReachAnswer;
    }

    /** What the upgrade slots will take: a tier in the tier slot, and nothing in the two retired ones. */
    private boolean isUpgradeValid(int slot, ItemStack stack) {
        return slot == SLOT_TIER && stack.getItem() instanceof TierUpgradeItem;
    }

    // ------------------------------------------------------------------ persistence

    public CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutFilters(registries);
        tag.put(KEY_FILTERS, filters.serializeNBT(registries));
        if (told != null && !(level() instanceof ServerLevel)) {
            // The player's game copies a block before it breaks it ahead of the server, and lays the copy again when the server says no.
            tag.putLong(KEY_LOOK, told.packed());
        }
        return tag;
    }

    /** What of a save is seen in the world: where the pad is, its label, whether it is paused, and its network as the Linking Tool draws it. */
    private CompoundTag saveSeen() {
        CompoundTag tag = new CompoundTag();
        tag.putByte(KEY_FACE, (byte) direction.get3DDataValue());
        if (!label.isEmpty()) {
            tag.putString(KEY_LABEL, label);
        }
        if (paused) {
            tag.putBoolean(KEY_PAUSED, true);
        }
        if (networkId != null) {
            tag.putUUID(KEY_NETWORK, networkId);
            tag.putString(KEY_NETWORK_NAME, networkName);
            if (networkHome != null) {
                tag.putString(KEY_NETWORK_HOME, networkHome.location().toString());
            }
            tag.putDouble(KEY_NETWORK_X, networkCenter.x);
            tag.putDouble(KEY_NETWORK_Y, networkCenter.y);
            tag.putDouble(KEY_NETWORK_Z, networkCenter.z);
            tag.putInt(KEY_NETWORK_COLOUR, networkColour);
            tag.putInt(KEY_NETWORK_REACH, networkReach.upgrades());
            tag.putBoolean(KEY_NETWORK_UNBOUND, networkReach.unbound());
        }
        return tag;
    }

    private CompoundTag saveWithoutFilters(HolderLookup.Provider registries) {
        CompoundTag tag = saveSeen();
        if (placer != null) {
            tag.putUUID(KEY_PLACER, placer);
        }
        if (signalOut != 0) {
            tag.putByte(KEY_SIGNAL_OUT, (byte) signalOut);
        }
        if (signalOwed) {
            tag.putBoolean(KEY_SIGNAL_OWED, true);
        }
        if (!label.isEmpty() && labelSince > 0) {
            tag.putInt(KEY_LABEL_SINCE, labelSince);
        }
        if (hostBlock != null) {
            tag.putString(KEY_HOST, BuiltInRegistries.BLOCK.getKey(hostBlock).toString());
        }
        if (served) {
            tag.putBoolean(KEY_SERVED, true);
        }
        if (powered) {
            tag.putBoolean(KEY_POWERED, true);
        }
        tag.putByteArray(KEY_KIND_MASKS, oldSwitches == null ? ChannelSettings.noSwitches() : oldSwitches);
        ListTag list = new ListTag();
        for (PadChannel link : links.all()) {
            if (!link.isBlank()) {
                list.add(link.save());
            }
        }
        tag.put(KEY_CHANNELS, list);
        tag.put(KEY_UPGRADES, upgrades.serializeNBT(registries));
        return tag;
    }

    public static Direction directionOf(CompoundTag tag) {
        return Direction.from3DDataValue(tag.getByte(KEY_FACE));
    }

    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        networkId = tag.hasUUID(KEY_NETWORK) ? tag.getUUID(KEY_NETWORK) : null;
        placer = tag.hasUUID(KEY_PLACER) ? tag.getUUID(KEY_PLACER) : null;
        signalOut = Math.clamp(tag.getByte(KEY_SIGNAL_OUT), 0, 15);
        signalOwed = tag.getBoolean(KEY_SIGNAL_OWED);
        label = LinkNetworkManager.cleanLabel(tag.getString(KEY_LABEL));
        labelSince = tag.getInt(KEY_LABEL_SINCE);
        // A block that is no longer registered reads as unknown, and unknown is looked at again.
        ResourceLocation hostId = ResourceLocation.tryParse(tag.getString(KEY_HOST));
        hostBlock = hostId == null ? null : BuiltInRegistries.BLOCK.getOptional(hostId).orElse(null);
        served = tag.getBoolean(KEY_SERVED);
        paused = tag.getBoolean(KEY_PAUSED);
        powered = tag.getBoolean(KEY_POWERED);
        told = tag.contains(KEY_LOOK) ? PadLook.unpacked(tag.getLong(KEY_LOOK)) : null;
        copied = told != null;
        networkName = tag.getString(KEY_NETWORK_NAME);
        ResourceLocation home = ResourceLocation.tryParse(tag.getString(KEY_NETWORK_HOME));
        networkHome = home == null ? null : ResourceKey.create(Registries.DIMENSION, home);
        networkCenter = new Vec3(tag.getDouble(KEY_NETWORK_X), tag.getDouble(KEY_NETWORK_Y), tag.getDouble(KEY_NETWORK_Z));
        networkColour = tag.getInt(KEY_NETWORK_COLOUR);
        networkReach = new LinkReach(tag.getInt(KEY_NETWORK_REACH), tag.getBoolean(KEY_NETWORK_UNBOUND));
        inReachWorkedOutAt = -1;
        links.clear();
        for (Tag entry : tag.getList(KEY_CHANNELS, Tag.TAG_COMPOUND)) {
            CompoundTag linkTag = (CompoundTag) entry;
            int channel = PadChannel.indexOf(linkTag);
            TransferKind kind = PadChannel.kindOf(linkTag);
            if (kind != null) {
                link(channel, kind).load(linkTag);
            } else {
                // Written when a link was per channel: the same roles for every kind there was, each its own count.
                for (TransferKind each : TransferKind.all()) {
                    if (each != TransferKind.CHEMICAL) {
                        link(channel, each).load(linkTag);
                    }
                }
            }
        }
        oldSwitches = ChannelSettings.switches(tag, KEY_KIND_MASKS);
        byte[] single = tag.getByteArray(KEY_KINDS);
        if (single.length > 0 && !tag.contains(KEY_KIND_MASKS)) {
            oldSwitches = new byte[CHANNELS];
            for (int channel = 0; channel < Math.min(CHANNELS, single.length); channel++) {
                oldSwitches[channel] = (byte) (single[channel] < 0 ? 0 : ChannelSettings.bit(TransferKind.byOrdinal(single[channel])));
            }
        }
        if (networkId == null) {
            leaveSwitchesBehind(null);
        }
        OversizedStacks.load(tag, KEY_UPGRADES, upgrades, registries);
        OversizedStacks.loadNarrower(tag, KEY_FILTERS, filters, registries);
        touched();
    }
}
