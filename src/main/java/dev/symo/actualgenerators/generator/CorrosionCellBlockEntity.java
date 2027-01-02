package dev.symo.actualgenerators.generator;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.InOutMachineBlockEntity;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.SavedCount;
import dev.symo.actualgenerators.machine.SideConfig;
import dev.symo.actualgenerators.menu.CorrosionCellMenu;
import dev.symo.actualgenerators.recipe.OxidizableShare;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.DataMapHooks;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * A galvanic pile that drives copper up the oxidation ladder and harvests the reaction.
 *
 * <p>Copper goes in, the next weathering stage comes out, and FE flows the whole time. Nothing
 * is destroyed — oxidised copper is a perfectly good building block, so the cell converts
 * rather than consumes.
 *
 * <p>It is deliberately a trickle rather than a burst: the rate stays low even fully overclocked,
 * and what makes the copper worth feeding in is how long each stage takes. Since speed pays a
 * generator sublinearly, running one hot burns through the copper for less total energy — batching
 * is the way to scale it up, which is the trade the whole upgrade system is built around.
 *
 * <p>What counts as oxidisable comes from NeoForge's {@code OXIDIZABLES} data map rather than a
 * hardcoded list, so every vanilla copper variant works, and so does any copper another mod or
 * a datapack adds. Waxed copper has no entry there and is rejected for free — which is exactly
 * right, since wax is what stops the reaction.
 *
 * <p>A block with less copper in it than a full one lasts for its share of the time and pays as much less
 * ({@link OxidizableShare}): a stonecutter makes four Cut Copper out of one Block of Copper, and each of them
 * paid what the block would have.
 */
public class CorrosionCellBlockEntity extends InOutMachineBlockEntity implements MenuProvider {
    private static final String KEY_INPUT = "Input";
    private static final String KEY_OUTPUT = "Output";
    private static final String KEY_PROGRESS = "Progress";
    private static final String KEY_PROCESSING = "Processing";

    private final ItemStackHandler inputs = slots(1, stack -> nextStageOf(stack) != null);

    /**
     * Plain handler so the machine can fill it. Insertion from outside is blocked by the sided
     * view the capability exposes, not here.
     */
    private final ItemStackHandler outputs = slots(1, stack -> true);

    /** The batch that has already been taken out of the input slot and is being worked on. */
    private ItemStack processing = ItemStack.EMPTY;
    private int progress;

    public CorrosionCellBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CORROSION_CELL.get(),
                pos,
                state,
                () -> ServerConfig.valueOr(ServerConfig.CORROSION_CELL_CAPACITY, 100_000),
                () -> ServerConfig.valueOr(ServerConfig.CORROSION_CELL_TRANSFER, 1_000),
                defaultSides());
    }

    /** Copper in from the top, results out of the bottom, power out of every face. */
    private static SideConfig defaultSides() {
        return SideConfig.powerAndItems(IoMode.OUTPUT);
    }

    // ------------------------------------------------------------------ work

    @Override
    protected int baseEnergyPerTick() {
        return ServerConfig.valueOr(ServerConfig.CORROSION_CELL_FE_PER_TICK, 33);
    }

    public int baseTicksPerStage() {
        return ServerConfig.valueOr(ServerConfig.CORROSION_CELL_TICKS_PER_STAGE, 1200);
    }

    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        // A finished batch with nowhere to go blocks the cell: it must not be paid for a second
        // time, and it must not evaporate, so nothing else happens until the output has room.
        if (!processing.isEmpty() && progress >= WHOLE_OPERATION) {
            return deliver();
        }
        if (!processing.isEmpty() && nextStageOf(processing) == null) {
            return handBack();
        }
        // A full buffer means the reaction has nowhere to go; idle rather than waste copper.
        if (energy.isFull()) {
            return stop(Halt.BUFFER_FULL);
        }
        if (processing.isEmpty() && !commitBatch()) {
            return false;
        }

        // Each tick does its share at the speed it runs now (MachineBlockEntity.WHOLE_OPERATION).
        progress += oxidize(level);
        changedWithin();
        if (progress >= WHOLE_OPERATION) {
            deliver();
        }
        return true;
    }

    /** A tick of the batch. A block of less copper is done in less time, and the tick it is done in pays for no more than was left of it. */
    private int oxidize(ServerLevel level) {
        int rate = generatedEnergyPerTick(processing.getCount());
        double share = OxidizableShare.of(processing, level.getRecipeManager(), level.registryAccess());
        return share >= 1 ? burn(rate, baseTicksPerStage(), progress)
                : burn(rate, (long) Math.ceil(tickOf(baseTicksPerStage()) / share), progress, true);
    }

    /**
     * Takes the copper out of the input slot before a single FE has been paid for it.
     *
     * <p>Every furnace-shaped machine has to decide when the input is spent, and paying first is
     * an exploit: a player could bank almost all of an operation's energy and then pull the stack
     * out -- or pull the stack upgrades that set the batch size -- and be paid nine items' worth
     * for one. The batch is committed up front, at the size it was committed at, and nothing that
     * happens afterwards can shrink it.
     */
    private boolean commitBatch() {
        int batch = currentBatch();
        if (batch <= 0) {
            batch = batchPastTheSlot();
        }
        if (batch <= 0) {
            ItemStack waiting = inputs.getStackInSlot(0);
            return stop(waiting.isEmpty() ? Halt.NO_INPUT : nextStageOf(waiting) == null ? Halt.NO_RECIPE : Halt.NO_ROOM);
        }
        processing = inputs.extractItem(0, batch, false);
        progress = 0;
        return !processing.isEmpty();
    }

    /**
     * What is in work does not oxidise any more: a data pack took the next stage away since. It pays
     * nothing, as it paid for ever once, and goes to the output, since the input takes only what does.
     */
    private boolean handBack() {
        progress = 0;
        return bringOut(processing);
    }

    /** Past the cell's faces, then into the output slot. What neither takes is in work still, and then this is false. */
    private boolean bringOut(ItemStack finished) {
        ItemStack worked = processing;
        processing = ItemStack.EMPTY;
        int left = outputs.insertItem(0, handOn(finished), false).getCount();
        processing = worked.copyWithCount(left);
        setChanged();
        return left == 0 || stop(Halt.NO_ROOM);
    }

    /** Hands on the finished batch. False while some of it has nowhere to go. */
    private boolean deliver() {
        if (nextStageOf(processing) == null) {
            return handBack();
        }

        if (!bringOut(corroded(processing, processing.getCount()))) {
            return false;
        }
        progress = 0;
        return true;
    }

    /**
     * FE/t at the current speed and batch. Linear in batch, sublinear in speed — overclocking
     * this cell buys burst power and wastes copper doing it.
     */
    public int generatedEnergyPerTick(int batchSize) {
        return tuning().generatorEnergyPerTick(baseEnergyPerTick(), totalSpeedMultiplier(), batchSize);
    }

    /** Items one operation would advance right now, bounded by the input and the room to put it. */
    public int currentBatch() {
        ItemStack input = inputs.getStackInSlot(0);
        ItemStack result = corroded(input, 1);
        if (result.isEmpty()) {
            return 0;
        }
        return Math.max(0, Math.min(Math.min(maxBatch(), input.getCount()), roomFor(result)));
    }

    /** The same when the slot has no room for one: as many as a neighbour the cell hands on to would take. */
    private int batchPastTheSlot() {
        ItemStack input = inputs.getStackInSlot(0);
        ItemStack result = corroded(input, Math.min(maxBatch(), input.getCount()));
        return result.isEmpty() ? 0 : wouldTake(result);
    }

    /** The batch already taken out of the input slot, empty when the cell is between operations. */
    public ItemStack processing() {
        return processing;
    }

    /** How many of {@code result} the output slot can still take. */
    private int roomFor(ItemStack result) {
        ItemStack existing = outputs.getStackInSlot(0);
        int limit = Math.min(outputs.getSlotLimit(0), result.getMaxStackSize());
        if (existing.isEmpty()) {
            return limit;
        }
        return ItemStack.isSameItemSameComponents(existing, result) ? Math.max(0, limit - existing.getCount()) : 0;
    }

    /** So many of the next stage, with the name and whatever else was on the item; empty for one that has no next stage. */
    private static ItemStack corroded(ItemStack stack, int count) {
        Item next = nextStageOf(stack);
        return next == null ? ItemStack.EMPTY : stack.transmuteCopy(next, count);
    }

    /** The next weathering stage of a stack, or null if it does not oxidise. */
    public static @Nullable Item nextStageOf(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        Block block = Block.byItem(stack.getItem());
        if (block == Blocks.AIR) {
            return null;
        }
        Block next = DataMapHooks.getNextOxidizedStage(block);
        if (next == null) {
            return null;
        }
        Item nextItem = next.asItem();
        return nextItem == Items.AIR ? null : nextItem;
    }

    // ------------------------------------------------------------------ inventory access

    @Override
    public ItemStackHandler inputHandler() {
        return inputs;
    }

    @Override
    public ItemStackHandler outputHandler() {
        return outputs;
    }

    public int progress() {
        return progress;
    }

    @Override
    public double progressFraction() {
        return processing.isEmpty() ? 0 : shareDone(progress);
    }

    /** As much of the batch as was paid for comes back a stage on, the rest as it went in: no copper pays for one stage twice. */
    @Override
    protected void takeContents(Consumer<ItemStack> to) {
        super.takeContents(to);
        int paid = (int) Math.ceilDiv((long) processing.getCount() * Math.min(progress, WHOLE_OPERATION), (long) WHOLE_OPERATION);
        ItemStack onward = corroded(processing, paid);
        if (!onward.isEmpty()) {
            processing.shrink(paid);
            take(onward, to);
        }
        take(processing, to);
        processing = ItemStack.EMPTY;
    }

    // ------------------------------------------------------------------ menu

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new CorrosionCellMenu(containerId, playerInventory, this);
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(KEY_INPUT, inputs.serializeNBT(registries));
        tag.put(KEY_OUTPUT, outputs.serializeNBT(registries));
        tag.put(KEY_PROCESSING, OversizedStacks.write(processing, registries));
        tag.putInt(KEY_PROGRESS, progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        OversizedStacks.load(tag, KEY_INPUT, inputs, registries);
        OversizedStacks.load(tag, KEY_OUTPUT, outputs, registries);
        processing = OversizedStacks.read(tag.getCompound(KEY_PROCESSING), registries);
        progress = SavedCount.of(tag, KEY_PROGRESS);
    }
}
