package dev.symo.actualgenerators.storage;

import com.google.common.math.LongMath;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.CountedItems;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModDataComponents;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * What is in a Crate: a kind of item ({@link ItemFamily}) and how many, counted in its smallest
 * form. It holds 65,536 of the main one, ingots for a metal, and forgets its kind when the last is
 * taken. In a Depot that stands it holds more, the more Crates there are ({@link #standsWith}). Broken, it
 * keeps everything on its item. One that holds more than it has room for now, because it came out of a
 * Depot or the Depot got smaller, keeps all of it and takes nothing in until it is below again.
 *
 * <p>Every way in and out is {@link #insert} and {@link #extract}; a Depot round it counts along
 * and works its Crates through the same two.
 */
public class CrateBlockEntity extends BlockEntity {
    private static final String KEY_ITEM = "Item";
    private static final String KEY_COUNT = "Count";
    private static final String KEY_MAIN = "Main";
    private static final String KEY_UNIT = "Unit";
    private static final int FULLEST = 3;
    /**
     * The most of the smallest form any factor makes room for: every Crate of the longest Depot full of one kind is still a
     * number a long holds, so its table is kept along and never added up again.
     */
    static final long MOST = Long.MAX_VALUE / (StoreBlockEntity.LONGEST_INSIDE + 1);

    /** One of the smallest form of what is in it; empty for an empty Crate. */
    private ItemStack item = ItemStack.EMPTY;
    private long count;
    /** The form its size is told in, the ingot of a metal, and how many of {@link #item} one of it was by the recipes it was counted by. */
    private ItemStack main = ItemStack.EMPTY;
    private long unit = 1;

    /** What {@link #item} belongs to by the recipes read last; null until somebody asks. */
    @NotSaved("found again by what is in it and the recipes there are")
    private @Nullable ItemFamily family;
    @NotSaved("the recipes the family was found by: a reload asks again")
    private @Nullable Object familyOf;
    /** The Depot that counts this one, told when it goes. */
    @NotSaved("set again by the Depot's next look at its inside")
    private @Nullable DepotStock counted;
    /** How often what it holds on its own it holds now: more than once only in a Depot that stands. */
    @NotSaved("set again by the Depot's next look at its inside")
    private double factor = 1;

    private final IItemHandler drawer = new Drawer();

    public CrateBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CRATE.get(), pos, state);
    }

    // ------------------------------------------------------------------ what is in it

    public boolean isEmpty() {
        return count <= 0;
    }

    /** What is in it by the recipes of now, or null for an empty one; a new larger or smaller form counts from the next look on. */
    public @Nullable ItemFamily family() {
        if (isEmpty() || !(level instanceof ServerLevel server)) {
            return null;
        }
        if (family == null || !ItemFamily.isCurrent(server, familyOf)) {
            familyOf = server.getRecipeManager();
            family = ItemFamily.of(server, item);
            if (!main.isEmpty() && family.formOf(main) < 0) {
                family = countInMain(server);
            }
            int form = Math.max(0, family.formOf(item));
            count = LongMath.saturatedMultiply(count, family.unit(form));
            item = family.forms().getFirst();
            isCountedBy(family);
        }
        return family;
    }

    /**
     * The recipes that made nuggets of an ingot are gone (another version of a pack, a script that failed
     * to load): what was put in as ingots is ingots again and not nine nuggets each that nothing makes an
     * ingot of any more. The few nuggets that are no whole ingot lie in front of it.
     */
    private ItemFamily countInMain(ServerLevel server) {
        long odd = count % unit;
        if (count >= unit) {
            if (odd > 0) {
                MachineBlockEntity.spill(server, worldPosition, item.copyWithCount((int) odd));
            }
            count /= unit;
            item = main;
        }
        return ItemFamily.of(server, item);
    }

    private void isCountedBy(ItemFamily kind) {
        ItemStack form = kind.forms().get(kind.main());
        if (unit != kind.unit(kind.main()) || !ItemStack.isSameItemSameComponents(main, form)) {
            // Saved with the next save, since the recipes that say it may be gone by the next start.
            setChanged();
        }
        main = form;
        unit = kind.unit(kind.main());
    }

    /** How many of the smallest form are in it. */
    public long count() {
        return count;
    }

    /** How many of the smallest form of a kind fit into one Crate that stands on its own. */
    public static long capacityFor(ItemFamily family) {
        return capacityFor(family, 1);
    }

    /** The same for one that holds this many times as much: whole ones of the main form, up to {@link #MOST}. */
    public static long capacityFor(ItemFamily family, double factor) {
        long unit = family.unit(family.main());
        return itemsFor(factor, MOST / unit) * unit;
    }

    /** Whether a Crate with that factor has as much room as any has. */
    public static boolean isBeyondCounting(ItemFamily family, double factor) {
        long unit = family.unit(family.main());
        return itemsFor(factor, MOST / unit) >= MOST / unit;
    }

    /** Items of one kind in such a Crate, and never more than {@code most}. */
    static long itemsFor(double factor, long most) {
        return StoreBlockEntity.dense(ServerConfig.valueOr(ServerConfig.CRATE_ITEMS, 65_536), factor, most);
    }

    void countedBy(@Nullable DepotStock depot) {
        counted = depot;
    }

    /** The Depot round it says how many times as much as on its own it holds; 1 for a Crate that stands alone again. */
    void standsWith(double times) {
        factor = times;
        showFill();
    }

    /** Puts as many of a stack in as go; how many that are. Nothing of another kind than the one in it. */
    public int insert(ItemStack stack, int amount, boolean simulate) {
        if (stack.isEmpty() || amount <= 0 || !(level instanceof ServerLevel server)) {
            return 0;
        }
        if (isEmpty() && CrateContents.isInside(stack)) {
            // A full Crate in a Crate in a Crate has no end, and every one of them is saved with the last.
            return 0;
        }
        ItemFamily kind = isEmpty() ? ItemFamily.of(server, stack) : family();
        int form = kind == null ? -1 : kind.formOf(stack);
        if (form < 0) {
            return 0;
        }
        long unit = kind.unit(form);
        int fits = (int) Math.clamp((capacityFor(kind, factor) - count) / unit, 0, amount);
        if (fits > 0 && !simulate) {
            if (isEmpty()) {
                count = 0;
                item = kind.forms().getFirst();
                family = kind;
                familyOf = server.getRecipeManager();
                isCountedBy(kind);
            }
            count += fits * unit;
            changed();
        }
        return fits;
    }

    /** Takes as many of one form out as there are, up to {@code amount}; how many that are. */
    public int extract(int form, int amount, boolean simulate) {
        ItemFamily kind = family();
        if (kind == null || form < 0 || form >= kind.forms().size() || amount <= 0) {
            return 0;
        }
        long unit = kind.unit(form);
        int taken = (int) Math.min(amount, count / unit);
        if (taken > 0 && !simulate) {
            count -= taken * unit;
            if (count == 0) {
                item = ItemStack.EMPTY;
                family = null;
            }
            changed();
        }
        return taken;
    }

    private void changed() {
        BlockState state = getBlockState();
        if (level != null && !level.isClientSide && state.hasProperty(CrateBlock.FORMED) && state.getValue(CrateBlock.FORMED)) {
            // Beside one in a standing Depot are Crates and the Depot's own walls, and none of them listens.
            level.blockEntityChanged(worldPosition);
        } else {
            setChanged();
        }
        showFill();
    }

    /** The window's four steps are block states: the block is laid again only when it takes the next one. */
    private void showFill() {
        BlockState state = getBlockState();
        if (level == null || level.isClientSide || !state.hasProperty(CrateBlock.FILL)) {
            return;
        }
        ItemFamily kind = family();
        int fill = kind == null ? 0 : (int) Math.clamp(Math.ceil(count * (double) FULLEST / capacityFor(kind, factor)), 1, FULLEST);
        if (state.getValue(CrateBlock.FILL) != fill) {
            level.setBlock(worldPosition, state.setValue(CrateBlock.FILL, fill), Block.UPDATE_CLIENTS);
        }
    }

    /** Hands over a stack of the main form, or of the largest one there still is; false where there is none. */
    public boolean takeAStack(Consumer<ItemStack> to) {
        ItemFamily kind = family();
        if (kind == null) {
            return false;
        }
        for (int form = kind.main(); form >= 0; form--) {
            ItemStack one = kind.forms().get(form);
            int there = extract(form, one.getMaxStackSize(), true);
            if (there > 0) {
                try {
                    extract(form, there, false);
                } finally {
                    // It is out by the time a neighbour of another mod can throw at it.
                    to.accept(one.copyWithCount(there));
                }
                return true;
            }
        }
        return false;
    }

    /** Why a stack a hand held out did not go in, for the line over the hotbar. */
    public Component saysWhyNot(ItemStack stack) {
        if (CrateContents.isInside(stack)) {
            return Component.translatable("message.actualgenerators.crate.no_filled_ones");
        }
        ItemFamily kind = family();
        return kind == null || kind.formOf(stack) >= 0 ? says() : takesOnly(kind);
    }

    /**
     * What a Crate with this kind in it takes: every form by its name, or the one people work with alone where the names together are
     * longer than the one line there is over the hotbar.
     */
    public static Component takesOnly(ItemFamily kind) {
        Component all = takesOnly(kind.inOrder());
        return TextWidth.width(all.getString()) <= MachineLayout.NARROWEST_SCREEN ? all : takesOnly(List.of(kind.forms().get(kind.main())));
    }

    private static Component takesOnly(List<ItemStack> forms) {
        return Component.translatable("message.actualgenerators.crate.another_kind", ComponentUtils.formatList(forms, ItemStack::getHoverName));
    }

    /** What is in it, for the line over the hotbar. */
    public Component says() {
        ItemFamily kind = family();
        if (kind == null) {
            return Component.translatable("message.actualgenerators.crate.empty");
        }
        long unit = kind.unit(kind.main());
        return Component.translatable("message.actualgenerators.crate.holds", kind.forms().get(kind.main()).getHoverName(),
                Numbers.sent(count / unit), Numbers.sent(capacityFor(kind, factor) / unit));
    }

    // ------------------------------------------------------------------ the drawer

    /**
     * Its doors on its own; none while a Depot stands round it. Nobody asks for one inside a Depot, where nothing is but Crates: whoever
     * does has one beside it that may only say so, and it looks.
     */
    public @Nullable IItemHandler drawer() {
        if (!getBlockState().getValue(CrateBlock.FORMED)) {
            return drawer;
        }
        if (level instanceof ServerLevel server) {
            server.scheduleTick(worldPosition, getBlockState().getBlock(), CrateBlock.LOOKS_AFTER);
        }
        return null;
    }

    /** Whoever asked for its door while it stood alone, or while a Depot stood round it, asks again. */
    @Override
    public void setBlockState(BlockState state) {
        boolean stoodAlone = !getBlockState().getValue(CrateBlock.FORMED);
        super.setBlockState(state);
        if (stoodAlone == state.getValue(CrateBlock.FORMED)) {
            invalidateCapabilities();
        }
    }

    /**
     * One slot for what is in it, in the form people work with, and an empty one for its other forms: a slot
     * for each would have whoever counts them count one iron three times. An empty Crate has one that takes anything.
     * Who held on to it from before a Depot was built round the Crate gets nothing through it: the Depot keeps count.
     */
    private final class Drawer implements CountedItems.InForms {
        private boolean isShut() {
            return isRemoved() || getBlockState().getValue(CrateBlock.FORMED);
        }

        @Override
        public int getSlots() {
            ItemFamily kind = family();
            return kind == null || kind.forms().size() == 1 ? 1 : 2;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return getStackInSlot(slot, any -> true);
        }

        @Override
        public ItemStack getStackInSlot(int slot, Predicate<ItemStack> lets) {
            ItemFamily kind = family();
            int form = kind == null || slot != 0 ? -1 : kind.firstForm(lets);
            if (form < 0) {
                return ItemStack.EMPTY;
            }
            long unit = kind.unit(form);
            return kind.forms().get(form).copyWithCount(IntDoor.held(count / unit, Math.max(0, capacityFor(kind, factor) - count) / unit));
        }

        @Override
        public long held(ItemStack what) {
            ItemFamily kind = family();
            int form = kind == null ? -1 : kind.formOf(what);
            return form < 0 ? 0 : count / kind.unit(form);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (isShut() || !isItemValid(slot, stack)) {
                return stack;
            }
            int taken = insert(stack, stack.getCount(), simulate);
            return taken == 0 ? stack : stack.copyWithCount(stack.getCount() - taken);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            ItemFamily kind = family();
            if (kind == null || slot != 0 || isShut()) {
                return ItemStack.EMPTY;
            }
            ItemStack one = kind.forms().get(kind.main());
            // A stack at a time, as every inventory gives: what asks may put it into a slot as it is.
            int taken = extract(kind.main(), Math.min(amount, one.getMaxStackSize()), simulate);
            return taken == 0 ? ItemStack.EMPTY : one.copyWithCount(taken);
        }

        @Override
        public int getSlotLimit(int slot) {
            ItemFamily kind = family();
            // One out of a Depot may hold more than it has room for, and no slot shows more than its limit.
            return kind == null || slot != 0 ? (int) itemsFor(factor, Integer.MAX_VALUE)
                    : (int) Math.min(Integer.MAX_VALUE, Math.max(count, capacityFor(kind, factor)) / kind.unit(kind.main()));
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            ItemFamily kind = family();
            if (kind == null) {
                return !stack.isEmpty() && slot == 0;
            }
            int form = kind.formOf(stack);
            return form >= 0 && slot == (form == kind.main() ? 0 : 1);
        }
    }

    // ------------------------------------------------------------------ item, save

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!isEmpty()) {
            ItemFamily kind = family();
            components.set(ModDataComponents.CRATE.get(), kind == null ? new CrateContents(item.copy(), count, item.copy(), 1)
                    : new CrateContents(item.copy(), count, kind.forms().get(kind.main()).copy(), kind.unit(kind.main())));
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        CrateContents contents = input.get(ModDataComponents.CRATE.get());
        if (contents != null && !contents.item().isEmpty() && contents.count() > 0) {
            item = contents.item().copyWithCount(1);
            count = contents.count();
            main = contents.shown().copyWithCount(1);
            unit = Math.max(1, contents.each());
            family = null;
            changed();
            if (level != null) {
                dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.shellChanged(level, worldPosition);
            }
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(KEY_ITEM);
        tag.remove(KEY_COUNT);
        tag.remove(KEY_MAIN);
        tag.remove(KEY_UNIT);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!isEmpty()) {
            tag.put(KEY_ITEM, OversizedStacks.write(item, registries));
            tag.putLong(KEY_COUNT, count);
            if (unit > 1) {
                tag.put(KEY_MAIN, OversizedStacks.write(main, registries));
                tag.putLong(KEY_UNIT, unit);
            }
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        item = tag.contains(KEY_ITEM) ? OversizedStacks.read(tag.getCompound(KEY_ITEM), registries) : ItemStack.EMPTY;
        count = Math.max(0, tag.getLong(KEY_COUNT));
        main = tag.contains(KEY_MAIN) ? OversizedStacks.read(tag.getCompound(KEY_MAIN), registries) : ItemStack.EMPTY;
        unit = Math.max(1, tag.getLong(KEY_UNIT));
        if (item.isEmpty()) {
            // The nugget it was counted in left with its mod, and the ingots that were put in are still there.
            item = main;
            count = main.isEmpty() ? 0 : count / unit;
            unit = 1;
        }
        family = null;
        // Data put into a Crate that stands: the Depot round it counted what was in it before.
        if (counted != null) {
            counted.forget();
        }
    }

    /** Broken, or its chunk gone: a Depot that counted it counts again. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        if (counted != null) {
            counted.forget();
            counted = null;
        }
    }
}
