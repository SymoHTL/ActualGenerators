package dev.symo.actualgenerators.generator;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.InOutMachineBlockEntity;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.SavedCount;
import dev.symo.actualgenerators.machine.SideConfig;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.menu.EnchantmentCombustorMenu;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Burns the enchantments off an item and keeps the item.
 *
 * <p>A grindstone gives the levels back to the player; this gives them to the grid. Feed it the
 * enchanted junk a mob farm produces, or books bought from a librarian, and it pays out by how
 * much enchantment was on the item — every level of every enchantment counts, so one heavily
 * kitted tool is worth far more than the pile of single-enchantment books that made it.
 *
 * <p>Nothing is destroyed: the stripped item comes out the other side, and an enchanted book
 * comes back as a plain one. That makes the combustor a disenchanter that happens to pay, which
 * is the point — the fuel is the enchantment, not the gear.
 *
 * <p>Enchanted items do not stack, so a batch of them is not a thing that can exist: it takes
 * energy, speed and overclock upgrades but refuses stack upgrades rather than pretending.
 */
public class EnchantmentCombustorBlockEntity extends InOutMachineBlockEntity implements MenuProvider {
    private static final String KEY_INPUT = "Input";
    private static final String KEY_OUTPUT = "Output";
    private static final String KEY_PROGRESS = "Progress";
    private static final String KEY_PROCESSING = "Processing";

    private final ItemStackHandler inputs = slots(1, stack -> totalEnchantmentLevels(stack) > 0);

    /** Plain handler so the machine can fill it; the sided view is what blocks outside insertion. */
    private final ItemStackHandler outputs = slots(1, stack -> true);

    /** The item that has already been taken out of the input slot and is being burned. */
    private ItemStack processing = ItemStack.EMPTY;
    private int progress;

    public EnchantmentCombustorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ENCHANTMENT_COMBUSTOR.get(),
                pos,
                state,
                () -> ServerConfig.valueOr(ServerConfig.COMBUSTOR_CAPACITY, 100_000),
                () -> ServerConfig.valueOr(ServerConfig.COMBUSTOR_TRANSFER, 1_000),
                defaultSides());
    }

    /** Gear in from the top, stripped gear out of the bottom, power out of every face. */
    private static SideConfig defaultSides() {
        return SideConfig.powerAndItems(IoMode.OUTPUT);
    }

    // ------------------------------------------------------------------ work

    @Override
    public boolean acceptsUpgrade(UpgradeType type) {
        return type != UpgradeType.STACK;
    }

    /**
     * FE/t before speed scaling, for whatever is in the slot right now.
     *
     * <p>The config names a total per enchantment level and a time to burn it, so the rate is
     * simply one divided by the other — that keeps the number a player is quoted ("2,000 FE per
     * level") true no matter what the machine is chewing on.
     */
    @Override
    protected int baseEnergyPerTick() {
        return baseEnergyPerTick(loaded());
    }

    /** Whatever the rate should be read off: the committed item first, the slot otherwise. */
    private ItemStack loaded() {
        return processing.isEmpty() ? inputs.getStackInSlot(0) : processing;
    }

    private int baseEnergyPerTick(ItemStack stack) {
        int levels = totalEnchantmentLevels(stack);
        if (levels <= 0) {
            return 0;
        }
        long total = (long) energyPerEnchantmentLevel() * levels;
        return (int) Math.max(1, Math.min(Integer.MAX_VALUE, total / baseTicksPerItem()));
    }

    /** FE/t at the current speed. Sublinear in speed: burning faster wastes the enchantment. */
    public int generatedEnergyPerTick() {
        return tuning().generatorEnergyPerTick(baseEnergyPerTick(), totalSpeedMultiplier(), 1);
    }

    public int energyPerEnchantmentLevel() {
        return ServerConfig.valueOr(ServerConfig.COMBUSTOR_FE_PER_ENCHANTMENT_LEVEL, 2_000);
    }

    public int baseTicksPerItem() {
        return ServerConfig.valueOr(ServerConfig.COMBUSTOR_TICKS_PER_ITEM, 100);
    }

    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        // A stripped item with nowhere to go blocks the combustor: it must not be paid for a
        // second time, and it must not evaporate, so nothing else happens until there is room.
        if (!processing.isEmpty() && progress >= WHOLE_OPERATION) {
            return deliver();
        }
        // A full buffer means the burn has nowhere to go; idle rather than waste an enchantment.
        if (energy.isFull()) {
            return stop(Halt.BUFFER_FULL);
        }
        if (processing.isEmpty() && !commitItem()) {
            return false;
        }

        // Each tick burns its share at the speed it runs now (MachineBlockEntity.WHOLE_OPERATION).
        progress += burn(generatedEnergyPerTick(), baseTicksPerItem(), progress);
        changedWithin();
        if (progress >= WHOLE_OPERATION) {
            deliver();
        }
        return true;
    }

    /**
     * Takes the item out of the input slot before a single FE has been paid for it.
     *
     * <p>Paying first would let a player bank almost a whole item's worth of energy and then pull
     * the item back out still enchanted. Once the burn starts the item belongs to the machine.
     */
    private boolean commitItem() {
        ItemStack input = inputs.getStackInSlot(0);
        if (totalEnchantmentLevels(input) <= 0 || energyPerEnchantmentLevel() <= 0) {
            progress = 0;
            return stop(input.isEmpty() ? Halt.NO_INPUT : Halt.NO_RECIPE);
        }
        ItemStack result = stripped(input).copyWithCount(1);
        if (!canAccept(result) && wouldTake(result) < 1) {
            return stop(Halt.NO_ROOM);
        }
        processing = inputs.extractItem(0, 1, false);
        progress = 0;
        return !processing.isEmpty();
    }

    /** Hands the stripped item on: past the faces, then into the output slot. False while neither takes it. */
    private boolean deliver() {
        ItemStack burnt = processing;
        processing = ItemStack.EMPTY;
        int left = outputs.insertItem(0, handOn(stripped(burnt)), false).getCount();
        processing = burnt.copyWithCount(left);
        setChanged();
        if (left > 0) {
            return stop(Halt.NO_ROOM);
        }
        progress = 0;
        return true;
    }

    /** Whether the output slot can take the stripped item this operation would produce. */
    private boolean canAccept(ItemStack result) {
        ItemStack existing = outputs.getStackInSlot(0);
        if (existing.isEmpty()) {
            return true;
        }
        int limit = Math.min(outputs.getSlotLimit(0), existing.getMaxStackSize());
        return ItemStack.isSameItemSameComponents(existing, result) && existing.getCount() < limit;
    }

    /**
     * The item left once its enchantments are gone.
     *
     * <p>Enchanted books are the one thing that cannot simply be stripped — an enchanted book
     * with nothing on it is a nonsense item — so they come back as the plain book they were
     * written from, under the name they had and with nothing else on them.
     */
    public static ItemStack stripped(ItemStack stack) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (stack.is(Items.ENCHANTED_BOOK)) {
            ItemStack book = new ItemStack(Items.BOOK);
            book.copyFrom(stack, DataComponents.CUSTOM_NAME, DataComponents.LORE);
            return book;
        }
        ItemStack result = stack.copyWithCount(1);
        // Emptied, not removed: every item is born with an empty list, and one without any list
        // stacks with none of its kind and can never be enchanted again.
        result.set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        result.remove(DataComponents.STORED_ENCHANTMENTS);
        return result;
    }

    /**
     * Every level of every enchantment on a stack, applied and stored alike.
     *
     * <p>Levels rather than distinct enchantments, so Sharpness V is worth five times Sharpness I
     * — the reading is "how much enchantment is on this", which is what the machine burns.
     */
    public static int totalEnchantmentLevels(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        return sumLevels(stack.get(DataComponents.ENCHANTMENTS))
                + sumLevels(stack.get(DataComponents.STORED_ENCHANTMENTS));
    }

    private static int sumLevels(@Nullable ItemEnchantments enchantments) {
        if (enchantments == null || enchantments.isEmpty()) {
            return 0;
        }
        int total = 0;
        for (Holder<Enchantment> enchantment : enchantments.keySet()) {
            total += enchantments.getLevel(enchantment);
        }
        return total;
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

    /** Levels left in whatever is being burned, for the screen. */
    public int loadedLevels() {
        return totalEnchantmentLevels(loaded());
    }

    /** The item already taken out of the input slot, empty when nothing is being burned. */
    public ItemStack processing() {
        return processing;
    }

    @Override
    protected void takeContents(Consumer<ItemStack> to) {
        super.takeContents(to);
        take(unburnt(processing, progress), to);
        processing = ItemStack.EMPTY;
    }

    /**
     * What a break gives back of the item in work: with the levels nothing was paid for yet and without the others, so that no
     * enchantment pays twice. It came back whole once, and one book ran a base for a player who kept breaking the machine.
     */
    private static ItemStack unburnt(ItemStack stack, int progress) {
        int levels = totalEnchantmentLevels(stack);
        int burnt = levels - (int) ((long) levels * Math.max(0, WHOLE_OPERATION - progress) / WHOLE_OPERATION);
        if (burnt <= 0) {
            return stack;
        }
        if (burnt >= levels) {
            return stripped(stack);
        }
        ItemStack back = stack.copy();
        burnOff(back, DataComponents.STORED_ENCHANTMENTS, burnOff(back, DataComponents.ENCHANTMENTS, burnt));
        return back;
    }

    /** Takes so many levels off one of the two lists, and says how many there are still to take. */
    private static int burnOff(ItemStack stack, DataComponentType<ItemEnchantments> list, int levels) {
        ItemEnchantments on = stack.getOrDefault(list, ItemEnchantments.EMPTY);
        if (on.isEmpty() || levels <= 0) {
            return levels;
        }
        ItemEnchantments.Mutable left = new ItemEnchantments.Mutable(on);
        for (Holder<Enchantment> enchantment : on.keySet()) {
            int off = Math.min(levels, on.getLevel(enchantment));
            left.set(enchantment, on.getLevel(enchantment) - off);
            levels -= off;
        }
        stack.set(list, left.toImmutable());
        return levels;
    }

    // ------------------------------------------------------------------ menu

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new EnchantmentCombustorMenu(containerId, playerInventory, this);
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
