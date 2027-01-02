package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.CardContents;
import dev.symo.actualgenerators.machine.CardPart;
import dev.symo.actualgenerators.machine.ClientBlocks;
import dev.symo.actualgenerators.machine.EnergyMeter;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.LazySlots;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineConfigSnapshot;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.SideConfig;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.menu.EnergyInjectorMenu;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.stats.Book;
import dev.symo.actualgenerators.stats.CountedBlock;
import dev.symo.actualgenerators.stats.Counting;
import dev.symo.actualgenerators.stats.Ledger;
import dev.symo.actualgenerators.stats.Subject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * What pays for a wireless network.
 *
 * <p>Moving something without a pipe costs FE, and this is where that FE comes from: put an
 * injector on a network with the linking tool exactly as you would a pad, keep it fed, and every
 * pad on that network works. A network with no injector on it, or with flat ones, moves nothing —
 * which is the whole point of charging for it.
 *
 * <p>It is a buffer and nothing else: no recipe, no speed, no work. Energy upgrades only, same as
 * every other block that stores rather than converts. It keeps a copy of its network's name and
 * colour for its window and for the overlay, the way a pad does.
 *
 * <p>And it holds the network's reach: range upgrades, each doubling how far the pads reach from
 * their center, a full slot the whole home dimension, and the Unbound Link Card, every dimension
 * ({@link LinkReach}). The injector itself needs no reach: it pays from wherever it stands, and it
 * does not pull on the center.
 */
public class EnergyInjectorBlockEntity extends MachineBlockEntity implements MenuProvider, CountedBlock {
    private static final String KEY_NETWORK = "Network";
    private static final String KEY_NETWORK_NAME = "NetworkName";
    private static final String KEY_NETWORK_COLOUR = "NetworkColour";
    private static final String KEY_PLACER = "Placer";
    private static final String KEY_LINK_UPGRADES = "LinkUpgrades";

    public static final int SLOT_RANGE = 0;
    public static final int SLOT_CARD = 1;

    /** Client side only: every loaded injector, for the overlay a held linking tool draws. */
    private static final ClientBlocks<EnergyInjectorBlockEntity> CLIENT_INJECTORS = new ClientBlocks<>();

    private @Nullable UUID networkId;
    private @Nullable UUID placer;
    private String networkName = "";
    private int networkColour;

    /** How far back the usage reading looks: a second, the last 20 ticks, given per tick. */
    public static final int USAGE_TICKS = EnergyMeter.TICKS;
    /** What the network's passes took out of this buffer over the last second. */
    @NotSaved("a reading of the last second: counted again from the first send after a load")
    private final EnergyMeter paid = new EnergyMeter();

    @NotSaved("statistics are never saved")
    private final Counting<Ledger> counting = Counting.ofBlock();
    /** Its lines in its network's ledger: what came into it from beside it, and what it paid or gave. */
    @NotSaved("statistics are never saved")
    @Nullable Book.Line<Subject.Place> fed;
    @NotSaved("statistics are never saved")
    @Nullable Book.Line<Subject.Place> spent;
    /** The charge as the last change or a load left it: what the next change is measured from. */
    private long countedEnergy;

    /** The range upgrades and the card, which make the reach of the network this injector is on. */
    private final ItemStackHandler linkUpgrades = new LazySlots(2) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == SLOT_RANGE ? stack.is(ModItems.LINK_RANGE_UPGRADE.get()) : mayTakeCard(stack);
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == SLOT_RANGE ? LinkReach.maxUpgrades() : 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            refitted();
        }
    };

    public EnergyInjectorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ENERGY_INJECTOR.get(),
                pos,
                state,
                () -> ServerConfig.valueOr(ServerConfig.LINK_INJECTOR_CAPACITY, 32_000_000L),
                () -> ServerConfig.valueOr(ServerConfig.LINK_INJECTOR_TRANSFER, Integer.MAX_VALUE),
                defaultSides());
    }

    /** The injectors that stand in the client's level, at the places asked for. */
    public static List<EnergyInjectorBlockEntity> clientInjectors(Level level, Predicate<BlockPos> where) {
        return CLIENT_INJECTORS.in(level, where);
    }

    /**
     * Power in through every face; nothing ever comes back out of one on purpose.
     *
     * <p>The one block in the mod that pulls on its own initiative, and deliberately: every other
     * machine leaves both auto flags off so a placed machine never surprises anyone, but a buffer
     * whose entire job is to be fed and which cannot push anything anywhere is not a surprise. It
     * is also the only way out of a circle — the network that would carry FE to an injector is the
     * network that injector has to pay for first.
     */
    private static SideConfig defaultSides() {
        SideConfig config = SideConfig.power(IoMode.INPUT);
        config.setAuto(TransferKind.ENERGY, false, true);
        return config;
    }

    @Override
    public boolean acceptsUpgrade(UpgradeType type) {
        return type == UpgradeType.ENERGY;
    }

    // ------------------------------------------------------------------ reach

    public ItemStackHandler linkUpgrades() {
        return linkUpgrades;
    }

    /** What this injector's own slots give its network; the network takes the best of its injectors. */
    public LinkReach fitting() {
        return new LinkReach(linkUpgrades.getStackInSlot(SLOT_RANGE).getCount(),
                !linkUpgrades.getStackInSlot(SLOT_CARD).isEmpty());
    }

    /**
     * The card, refused outright when another injector on the network already holds one, rather
     * than taken and doing nothing.
     */
    private boolean mayTakeCard(ItemStack stack) {
        return stack.is(ModItems.UNBOUND_LINK_CARD.get())
                && (!(level instanceof ServerLevel serverLevel) || networkId == null
                || !LinkNetworkManager.get(serverLevel.getServer()).hasOtherCard(networkId, globalPos()));
    }

    /** Its network is for a player to choose who may use it, and who may move this one. */
    @Override
    protected void onCard(CardContents card) {
        super.onCard(card);
        card.settingBy(CardPart.NETWORK, MachineConfigSnapshot.NETWORK, () -> networkId == null ? null : networkId.toString(), this::join);
        card.upgrades("link_range", linkUpgrades, SLOT_RANGE);
        card.onePerNetwork("link_card", linkUpgrades, SLOT_CARD);
    }

    private void join(String network, @Nullable Player by) {
        UUID wanted = MachineConfigSnapshot.networkNamed(network).orElse(null);
        if (by == null || wanted == null || wanted.equals(networkId) || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        LinkNetworkManager manager = LinkNetworkManager.get(serverLevel.getServer());
        if (manager.canAccess(wanted, by) && manager.mayMove(this, by)) {
            manager.joinInjector(this, wanted, by);
        }
    }

    private void refitted() {
        sync();
        if (level instanceof ServerLevel serverLevel) {
            LinkNetworkManager.get(serverLevel.getServer()).refitted(this);
        }
    }

    /** Broken: the energy upgrades, the range upgrades and the card all come out. */
    @Override
    protected void takeContents(Consumer<ItemStack> to) {
        super.takeContents(to);
        takeAll(linkUpgrades, to);
    }

    /** Nothing of its own to do: the networks it is linked to spend what it holds, whatever redstone says. */
    @Override
    public boolean hasWork() {
        return false;
    }

    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        // Nothing of its own to do. The networks it is linked to spend what it holds, when they run.
        return false;
    }

    /** A full one has nothing to draw, and one with no store of FE beside it nobody to draw from: until that changes nothing ticks it. */
    @Override
    protected boolean mayRest() {
        return !sideConfig.autoPush(TransferKind.ENERGY) && (energy.isFull() || !hasASourceToAsk());
    }

    @Override
    protected int baseEnergyPerTick() {
        // It neither makes power nor spends it on itself; the network spends it, out of the buffer.
        return 0;
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    public void onLoad() {
        super.onLoad();
        if (level == null) {
            return;
        }
        if (level.isClientSide) {
            CLIENT_INJECTORS.add(this);
        } else if (level instanceof ServerLevel serverLevel) {
            LinkNetworkManager.get(serverLevel.getServer()).refreshInjector(this);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level instanceof ServerLevel serverLevel) {
            LinkNetworkManager.get(serverLevel.getServer()).unloadedInjector(this);
        } else {
            CLIENT_INJECTORS.remove(this);
        }
    }

    // ------------------------------------------------------------------ network membership

    /** Who placed the injector, so a network that stops admitting them can take it off. */
    public @Nullable UUID placer() {
        return placer;
    }

    public void setPlacer(@Nullable UUID placer) {
        this.placer = placer;
        setChanged();
    }

    public @Nullable UUID networkId() {
        return networkId;
    }

    public boolean isLinked() {
        return networkId != null;
    }

    /** A linked injector is its network's: it is the owner's and the invited's to set. */
    @Override
    public boolean mayBeSetBy(Player player) {
        return !isLinked() || !(level instanceof ServerLevel server)
                || LinkNetworkManager.get(server.getServer()).lets(this, player);
    }

    /** What is used on it does something to it: one that waits for a network that is gone is its placer's again, as a pad is. */
    @Override
    public boolean letsIn(Player player) {
        return player instanceof ServerPlayer server ? LinkNetworkManager.admits(server, this) : super.letsIn(player);
    }

    /** What the network is called, as of the last time the manager told this injector. */
    public String networkName() {
        return networkName;
    }

    /** The network's colour, RGB without alpha. */
    public int networkColour() {
        return networkColour;
    }

    void setNetworkId(@Nullable UUID id) {
        this.networkId = id;
        if (id == null) {
            networkName = "";
            networkColour = 0;
        }
        sync();
    }

    /** The manager's word on the network, written whenever it changes. */
    void setNetworkInfo(String name, int colour) {
        if (name.equals(networkName) && colour == networkColour) {
            return;
        }
        networkName = name;
        networkColour = colour;
        sync();
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    public GlobalPos globalPos() {
        return GlobalPos.of(level == null ? Level.OVERWORLD : level.dimension(), getBlockPos());
    }

    /** A pass took this much out of the buffer: counted under the tick it happened in ({@link EnergyMeter}). */
    public void paid(long fe) {
        if (fe > 0 && level != null) {
            paid.add(level.getGameTime(), fe);
        }
    }

    // ------------------------------------------------------------------ statistics

    @Override
    public Counting<Ledger> counting() {
        return counting;
    }

    @Override
    public TransferKind counts() {
        return TransferKind.ENERGY;
    }

    @Override
    public long held() {
        return energy.stored();
    }

    /** What came in and what went out, however it did: the price of a pass and what leaves by a face are both a loss here. */
    @Override
    protected void bufferChanged() {
        long came = energy.stored() - countedEnergy;
        countedEnergy = energy.stored();
        if (came == 0) {
            return;
        }
        Ledger own = counting.open(this);
        if (own != null) {
            own.book(came > 0 ? Subject.ENERGY_IN : Subject.ENERGY_OUT).add(Math.abs(came));
            own.holds(held());
        }
        if (networkId != null && Counting.anywhere() && level instanceof ServerLevel server) {
            NetworkLedger network = LinkNetworkManager.get(server.getServer()).ledger(networkId);
            if (network != null && came > 0) {
                network.injectorFed(this, came);
            } else if (network != null) {
                network.injectorGave(this, -came);
            }
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        counting.unloaded(this);
    }

    /** All that passes took out of this buffer in the last {@link #USAGE_TICKS} ticks, this one included. */
    public long paidOverTheLastSecond() {
        return level == null ? 0 : paid.sum(level.getGameTime());
    }

    /** How many pads this injector is paying for. Zero means it is powering nothing yet. */
    public int servedPads() {
        return level instanceof ServerLevel serverLevel
                ? LinkNetworkManager.get(serverLevel.getServer()).padCount(networkId)
                : 0;
    }

    // ------------------------------------------------------------------ menu

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new EnergyInjectorMenu(containerId, playerInventory, this);
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (networkId != null) {
            tag.putUUID(KEY_NETWORK, networkId);
            tag.putString(KEY_NETWORK_NAME, networkName);
            tag.putInt(KEY_NETWORK_COLOUR, networkColour);
        }
        if (placer != null) {
            tag.putUUID(KEY_PLACER, placer);
        }
        tag.put(KEY_LINK_UPGRADES, linkUpgrades.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        countedEnergy = energy.stored();
        UUID before = networkId;
        networkId = tag.hasUUID(KEY_NETWORK) ? tag.getUUID(KEY_NETWORK) : null;
        networkName = tag.getString(KEY_NETWORK_NAME);
        networkColour = tag.getInt(KEY_NETWORK_COLOUR);
        placer = tag.hasUUID(KEY_PLACER) ? tag.getUUID(KEY_PLACER) : null;
        OversizedStacks.load(tag, KEY_LINK_UPGRADES, linkUpgrades, registries);
        ServerLevel standsIn = LiveChunks.standsIn(this);
        if (standsIn != null) {
            LinkNetworkManager manager = LinkNetworkManager.get(standsIn.getServer());
            manager.replacedInjector(this, before);
            manager.refreshInjector(this);
        }
    }
}
