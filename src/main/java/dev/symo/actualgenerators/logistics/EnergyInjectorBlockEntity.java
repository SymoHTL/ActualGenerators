package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.SideConfig;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.menu.EnergyInjectorMenu;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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

import java.util.Collection;
import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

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
 * <p>And it holds the network's reach (Symo, 2026-12-12): range upgrades, each doubling how far
 * the pads reach from their centre, a full slot the whole home dimension, and the Unbound Link
 * Card, every dimension ({@link LinkReach}). The injector itself needs no reach: it pays from
 * wherever it stands, and it does not pull on the centre.
 */
public class EnergyInjectorBlockEntity extends MachineBlockEntity implements MenuProvider {
    private static final String KEY_NETWORK = "Network";
    private static final String KEY_NETWORK_NAME = "NetworkName";
    private static final String KEY_NETWORK_COLOUR = "NetworkColour";
    private static final String KEY_PLACER = "Placer";
    private static final String KEY_LINK_UPGRADES = "LinkUpgrades";

    public static final int SLOT_RANGE = 0;
    public static final int SLOT_CARD = 1;

    /** Client side only: every loaded injector, for the overlay a held linking tool draws. */
    private static final Set<EnergyInjectorBlockEntity> CLIENT_INJECTORS =
            Collections.newSetFromMap(new WeakHashMap<>());

    private @Nullable UUID networkId;
    private @Nullable UUID placer;
    private String networkName = "";
    private int networkColour;

    /** How far back the usage reading looks: a second (Symo, 2026-12-17: "over the last 20 ticks per tick"). */
    public static final int USAGE_TICKS = 20;
    /** What the network's passes took out of this buffer, a count a tick, the tick's number its place. */
    @NotSaved("a reading of the last second: counted again from the first send after a load")
    private final long[] paid = new long[USAGE_TICKS];
    @NotSaved("the tick the newest count of the usage reading is for")
    private long paidAt;

    /** The range upgrades and the card, which make the reach of the network this injector is on. */
    private final ItemStackHandler linkUpgrades = new ItemStackHandler(2) {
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

    public static Collection<EnergyInjectorBlockEntity> clientInjectors() {
        return CLIENT_INJECTORS;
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
        SideConfig config = SideConfig.of(IoMode.DISABLED, IoMode.DISABLED, IoMode.DISABLED);
        config.setAll(TransferKind.ENERGY, IoMode.INPUT);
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

    private void refitted() {
        sync();
        if (level instanceof ServerLevel serverLevel) {
            LinkNetworkManager.get(serverLevel.getServer()).refitted(this);
        }
    }

    /** Broken: the energy upgrades, the range upgrades and the card all come out. */
    @Override
    public void dropContents(Level level, BlockPos pos) {
        super.dropContents(level, pos);
        for (int slot = 0; slot < linkUpgrades.getSlots(); slot++) {
            spill(level, pos, linkUpgrades.getStackInSlot(slot));
        }
    }

    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        // Nothing of its own to do. The networks it is linked to spend what it holds, when they run.
        return false;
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
        CLIENT_INJECTORS.remove(this);
        if (level instanceof ServerLevel serverLevel) {
            LinkNetworkManager.get(serverLevel.getServer()).unloadedInjector(this);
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

    /**
     * A pass took this much out of the buffer: counted under the tick it happened in. Twenty
     * longs and no ticker; a count is forgotten when its tick is looked at again.
     */
    public void paid(long fe) {
        if (fe > 0 && level != null) {
            long now = level.getGameTime();
            forgetBefore(now);
            paid[(int) Math.floorMod(now, (long) USAGE_TICKS)] += fe;
        }
    }

    /** All that passes took out of this buffer in the last {@link #USAGE_TICKS} ticks, this one included. */
    public long paidOverTheLastSecond() {
        if (level == null) {
            return 0;
        }
        forgetBefore(level.getGameTime());
        long sum = 0;
        for (long count : paid) {
            sum += count;
        }
        return sum;
    }

    /** Empties the counts of every tick since the last look, all of them after a second or a clock set back. */
    private void forgetBefore(long now) {
        long gone = now - paidAt;
        if (gone < 0 || gone >= USAGE_TICKS) {
            java.util.Arrays.fill(paid, 0);
        } else {
            for (long tick = paidAt + 1; tick <= now; tick++) {
                paid[(int) Math.floorMod(tick, (long) USAGE_TICKS)] = 0;
            }
        }
        paidAt = now;
    }

    /** How many pads this injector is paying for. Zero means it is powering nothing yet. */
    public int servedPads() {
        return level instanceof ServerLevel serverLevel
                ? LinkNetworkManager.get(serverLevel.getServer()).padCount(networkId)
                : 0;
    }

    // ------------------------------------------------------------------ menu

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.actualgenerators.energy_injector");
    }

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
        networkId = tag.hasUUID(KEY_NETWORK) ? tag.getUUID(KEY_NETWORK) : null;
        networkName = tag.getString(KEY_NETWORK_NAME);
        networkColour = tag.getInt(KEY_NETWORK_COLOUR);
        placer = tag.hasUUID(KEY_PLACER) ? tag.getUUID(KEY_PLACER) : null;
        if (tag.contains(KEY_LINK_UPGRADES)) {
            linkUpgrades.deserializeNBT(registries, tag.getCompound(KEY_LINK_UPGRADES));
        }
    }
}
