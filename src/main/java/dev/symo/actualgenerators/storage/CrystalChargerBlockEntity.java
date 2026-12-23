package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.machine.EvenPace;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.SideConfig;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.menu.CrystalChargerMenu;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * The bulk charger and discharger for flux crystals, every kind of them: a crystal is filled to
 * its own size, and a lot is crystals of one kind.
 *
 * <p>It takes one crystal at a time out of whatever stack is waiting while its rate is under a
 * crystal a tick, and as many as its rate fills in a tick past that, up to {@code crystalsAtOnce}
 * (Symo, 2026-12-15: "crystal charger fitted rate needs to be 10x"; {@code design/energy-tiers.md}).
 * Each finished lot drops straight into the output slot, so a stack feeds through steadily rather
 * than disappearing for minutes and coming back all at once. The crystals taken together came out
 * of one stack, so they share one charge and one component; the cost to the server is one
 * component write per tick whatever is queued behind it.
 *
 * <p>It runs one way or the other, not both. In charge mode it spends its buffer to fill crystals;
 * in discharge mode it empties them back into its buffer. Partly-charged crystals are welcome in
 * either direction — they are simply taken the rest of the way, which is how a mixed pile gets
 * normalised back into stackable fulls or stackable empties.
 *
 * <p>Nothing is lost in either direction. That is the deliberate contrast with the
 * {@link SurgeBankBlockEntity}: a bank is enormous and leaks, a crystal is dense and does not.
 * The trade is throughput — a crystal moves at the speed of an item, not a wire.
 *
 * <p>Fed less than its rate it takes what it gets evenly, whatever jumps it comes in
 * ({@link EvenPace}): a tick that finishes a crystal goes on with the next one.
 *
 * <p>So it takes energy upgrades only. There is no conversion here to run faster, only a transfer,
 * and the rate of that transfer is exactly the machine's FE throughput. Speed and overclock have
 * nothing to act on, and a stack upgrade would only make the output land in lumps.
 */
public class CrystalChargerBlockEntity extends MachineBlockEntity implements MenuProvider {
    private static final String KEY_INPUT = "Input";
    private static final String KEY_OUTPUT = "Output";
    private static final String KEY_PROCESSING = "Processing";
    private static final String KEY_MOVED = "Moved";
    private static final String KEY_NEEDED = "Needed";
    private static final String KEY_STARTED = "Started";
    private static final String KEY_DISCHARGING = "Discharging";

    private final ItemStackHandler inputs = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.isEmpty() || stack.getItem() instanceof FluxCrystalItem;
        }

        @Override
        protected void onContentsChanged(int slot) {
            wake();
            setChanged();
        }
    };

    private final ItemStackHandler outputs = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            wake();
            setChanged();
        }
    };

    /**
     * The crystals taken out of the input slot together, their one charge written in as the work
     * goes on. Their count is the lot's size, fixed when it was taken.
     */
    private ItemStack processing = ItemStack.EMPTY;
    /** FE moved into or out of those crystals so far, and what they need in total; whole multiples of the count. */
    private long moved;
    private long needed;

    /** Each crystal's charge when they were committed, so the running total writes back exactly. */
    private long started;

    private boolean discharging;

    private final EvenPace evenPace = new EvenPace();

    public CrystalChargerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CRYSTAL_CHARGER.get(),
                pos,
                state,
                () -> ServerConfig.valueOr(ServerConfig.CRYSTAL_CHARGER_CAPACITY, 16_000_000L),
                () -> ServerConfig.valueOr(ServerConfig.CRYSTAL_CHARGER_TRANSFER, 100_000),
                defaultSides());
    }

    /**
     * Crystals in from the top, finished ones out of the bottom, power in from every face but the
     * front, which is where a discharged crystal's energy comes back out.
     *
     * <p>Not both ways on every face: a charger that pushes its own buffer at a neighbour is
     * fighting itself for the energy it is trying to store. The one output face is the deliberate
     * one, and the player moves it.
     */
    private static SideConfig defaultSides() {
        SideConfig config = SideConfig.of(IoMode.DISABLED, IoMode.DISABLED, IoMode.DISABLED);
        config.setAll(TransferKind.ENERGY, IoMode.INPUT);
        config.set(TransferKind.ENERGY, RelativeSide.FRONT, IoMode.OUTPUT);
        config.set(TransferKind.ITEM, RelativeSide.TOP, IoMode.INPUT);
        config.set(TransferKind.ITEM, RelativeSide.BOTTOM, IoMode.OUTPUT);
        return config;
    }

    // ------------------------------------------------------------------ work

    @Override
    public boolean acceptsUpgrade(UpgradeType type) {
        return type == UpgradeType.ENERGY;
    }

    @Override
    protected int baseEnergyPerTick() {
        // Its rate is its throughput, not a separate consumption figure.
        return 0;
    }

    /** FE it moves per tick: whatever its faces can carry, which is what energy upgrades raise. */
    public int ratePerTick() {
        return energy.getMaxExtract();
    }

    /**
     * How many crystals that each need {@code needEach} it takes at once: as many as its rate fills
     * in one tick, never fewer than one and never more than {@code crystalsAtOnce}. Whole crystals a
     * tick and not one more: a lot its rate cannot finish in a tick finishes in two and moves fewer.
     */
    public int crystalsAtOnce(long needEach) {
        int most = Math.max(1, ServerConfig.valueOr(ServerConfig.CRYSTAL_CHARGER_AT_ONCE, 10));
        if (needEach <= 0) {
            return most;
        }
        return (int) Math.clamp(ratePerTick() / needEach, 1L, most);
    }

    /** The crystals the next lot takes, so the item pass comes forward before the slot runs short of them. */
    @Override
    protected int inputsPerBatchItem() {
        ItemStack input = inputs.getStackInSlot(0);
        long charge = FluxCrystalItem.energyOf(input);
        return crystalsAtOnce(discharging ? charge : FluxCrystalItem.capacity(input) - charge);
    }

    @Override
    protected int outputsPerBatchItem() {
        return inputsPerBatchItem();
    }

    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        if (!processing.isEmpty() && moved >= needed) {
            return deliver();
        }
        if (processing.isEmpty() && !commit()) {
            return false;
        }

        long pace = evenPace.next(level.getGameTime(), discharging ? energy.room() : energy.stored(), energy.capacity(), ratePerTick());
        boolean underWay = moved > 0;
        long step = work(pace);
        if (step <= 0) {
            evenPace.startOver();
            if (!discharging) {
                // It takes whatever the buffer holds, an FE for each crystal, so that is its next step.
                energy.wakeOnceItHolds(processing.getCount());
            }
            return stop(discharging ? Halt.BUFFER_FULL : Halt.NO_POWER);
        }
        // The rest of a tick that finished a crystal goes into the next one, or the figure would dip
        // with every crystal that comes out. A lot begun this tick was all it takes in a tick.
        if (underWay && processing.isEmpty() && pace > step && commit()) {
            work(pace - step);
        }
        return true;
    }

    /** Moves up to so many FE between the buffer and the lot in hand, and hands the lot over once it is done; how many went. */
    private long work(long most) {
        int count = processing.getCount();
        // Whole FE for every crystal of the lot, so each one's charge is exactly started +- moved / count.
        long step = Math.min(Math.min(Math.ceilDiv(most, (long) count) * count, ratePerTick()), needed - moved);
        step = Math.min(step, discharging ? energy.room() : energy.stored());
        step -= step % count;
        if (step <= 0) {
            return 0;
        }
        if (discharging) {
            make(step);
        } else {
            spend(step);
        }
        evenPace.moved(step);
        moved += step;
        FluxCrystalItem.setEnergy(processing, discharging ? started - moved / count : started + moved / count);
        setChanged();
        if (moved >= needed) {
            deliver();
        }
        return step;
    }

    /**
     * Takes the next lot out of the input slot before a single FE moves: one crystal, or as many as
     * the rate fills in a tick ({@link #crystalsAtOnce}).
     *
     * <p>Never the whole stack: a finished lot drops into the output slot as soon as it is done, so
     * a stack trickles through instead of disappearing for minutes and landing in a lump. It costs
     * nothing to do it this way: the throughput is the FE rate either way, and a lot is one
     * component write per tick whatever is queued behind it.
     *
     * <p>The crystal leaves the slot first, as in every other machine here: whatever is being paid
     * for has to be committed up front, or a player can bank most of a charge and pull it back out.
     */
    private boolean commit() {
        ItemStack input = inputs.getStackInSlot(0);
        if (input.isEmpty() || !(input.getItem() instanceof FluxCrystalItem)) {
            return stop(Halt.NO_CRYSTAL);
        }
        long charge = FluxCrystalItem.energyOf(input);
        long need = discharging ? charge : FluxCrystalItem.capacity(input) - charge;
        if (need <= 0) {
            return stop(Halt.NO_INPUT);
        }
        // Room for a smaller lot is not waited out: the output's room is the lot.
        int count = roomInOutput(input, Math.min(crystalsAtOnce(need), input.getCount()));
        if (count <= 0) {
            return stop(Halt.NO_ROOM);
        }

        processing = inputs.extractItem(0, count, false);
        started = charge;
        moved = 0;
        needed = need * processing.getCount();
        return !processing.isEmpty();
    }

    /** Hands the finished crystal to the output slot. False while that slot has no room. */
    private boolean deliver() {
        FluxCrystalItem.setEnergy(processing, discharging ? 0 : FluxCrystalItem.capacity(processing));
        if (!outputs.insertItem(0, processing, true).isEmpty()) {
            return stop(Halt.NO_ROOM);
        }
        outputs.insertItem(0, processing, false);
        processing = ItemStack.EMPTY;
        started = 0;
        moved = 0;
        needed = 0;
        setChanged();
        return true;
    }

    /** How many of {@code count} finished crystals the output slot takes, which is what gates the next lot. */
    private int roomInOutput(ItemStack template, int count) {
        ItemStack finished = FluxCrystalItem.withEnergy(template, count,
                discharging ? 0 : FluxCrystalItem.capacity(template));
        return count - outputs.insertItem(0, finished, true).getCount();
    }

    // ------------------------------------------------------------------ mode

    /** True when it is emptying crystals into its buffer rather than filling them from it. */
    public boolean isDischarging() {
        return discharging;
    }

    /**
     * Flips the machine round, handing back whatever it was part way through.
     *
     * <p>A half-charged batch is returned to the input slot rather than finished the old way: the
     * player has just said they want it going the other direction, and a partial crystal is a
     * perfectly good input for either mode.
     */
    public void toggleMode() {
        discharging = !discharging;
        evenPace.startOver();
        if (!processing.isEmpty()) {
            processing = inputs.insertItem(0, processing, false);
            if (!processing.isEmpty() && level != null) {
                Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(),
                        processing);
                processing = ItemStack.EMPTY;
            }
            started = 0;
            moved = 0;
            needed = 0;
        }
        wake();
        setChanged();
    }

    // ------------------------------------------------------------------ readouts

    /** 0 to 1 through the current batch. */
    public double progress() {
        return needed <= 0 ? 0.0 : Math.clamp(moved / (double) needed, 0.0, 1.0);
    }

    /** The stack being worked on, empty between batches. */
    public ItemStack processing() {
        return processing;
    }

    // ------------------------------------------------------------------ inventory access

    public IItemHandler inputHandler() {
        return inputs;
    }

    public IItemHandler outputHandler() {
        return outputs;
    }

    @Override
    protected @Nullable IItemHandler autoInputHandler() {
        return inputs;
    }

    @Override
    protected @Nullable IItemHandler autoOutputHandler() {
        return outputs;
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        super.dropContents(level, pos);
        dropAll(level, pos, inputs);
        dropAll(level, pos, outputs);
        spill(level, pos, processing);
    }

    private static void dropAll(Level level, BlockPos pos, ItemStackHandler handler) {
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            spill(level, pos, handler.getStackInSlot(slot));
        }
    }

    // ------------------------------------------------------------------ menu

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.actualgenerators.crystal_charger");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new CrystalChargerMenu(containerId, playerInventory, this);
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(KEY_INPUT, inputs.serializeNBT(registries));
        tag.put(KEY_OUTPUT, outputs.serializeNBT(registries));
        tag.put(KEY_PROCESSING, OversizedStacks.write(processing, registries));
        tag.putLong(KEY_MOVED, moved);
        tag.putLong(KEY_NEEDED, needed);
        tag.putLong(KEY_STARTED, started);
        tag.putBoolean(KEY_DISCHARGING, discharging);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains(KEY_INPUT)) {
            inputs.deserializeNBT(registries, tag.getCompound(KEY_INPUT));
        }
        if (tag.contains(KEY_OUTPUT)) {
            outputs.deserializeNBT(registries, tag.getCompound(KEY_OUTPUT));
        }
        processing = OversizedStacks.read(tag.getCompound(KEY_PROCESSING), registries);
        moved = tag.getLong(KEY_MOVED);
        needed = tag.getLong(KEY_NEEDED);
        started = tag.getLong(KEY_STARTED);
        discharging = tag.getBoolean(KEY_DISCHARGING);
    }
}
