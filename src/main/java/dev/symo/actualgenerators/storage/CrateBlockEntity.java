package dev.symo.actualgenerators.storage;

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
 * What is in a Crate: a kind of item ({@link ItemFamily}) and how many. It holds 65,536 of it, and forgets its
 * kind when the last is taken. In a Depot that stands it holds more, the more Crates there are ({@link #standsWith}). Broken, it
 * keeps everything on its item. One that holds more than it has room for now, because it came out of a
 * Depot or the Depot got smaller, keeps all of it and takes nothing in until it is below again.
 *
 * <p>In a Depot with a Compression Add-on the nugget, the ingot and the block of a metal are one kind, and its number is kept in the
 * smallest of them ({@link #packs}). Without one an item is a kind of its own. What was counted in nuggets before is shown in
 * ingots then, and its number stays as it is: the few nuggets that make no whole one are {@link #odd}, nobody gets at them
 * before the last ingot is out, and from then on they are what is in it. One that is so full of something packed nine times over
 * that no number holds it in the smallest stays a kind by itself until less is in it ({@link #tooMany}).
 *
 * <p>Every way in and out is {@link #insert} and {@link #extract}; a Depot round it counts along, and puts in and takes out by
 * the smallest form ({@link #add}, {@link #take}): one of a large form may be more than any one Crate has room for.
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

    /** Smaller ones that lie on the floor in front of it at the most, where the recipes that made them one are gone. */
    private static final long MOST_LAID_OUT = ItemFamily.TO_ONE * ItemFamily.TO_ONE;

    /** One of the smallest form of what is in it; empty for an empty Crate. */
    private ItemStack item = ItemStack.EMPTY;
    /** So many of {@link #item}. */
    private long count;
    /**
     * The form its size is told in, the ingot of a metal, and how many of {@link #item} one of it was by the recipes it was counted by.
     * Empty where a save does not say: the recipes do.
     */
    private ItemStack main = ItemStack.EMPTY;
    private long unit = 1;

    /** Whether the forms of a metal are one kind in it: what the Depot round it says, and never on its own. */
    @NotSaved("set again by the Depot's next look at its inside")
    private boolean packs;
    /** What {@link #item} belongs to by the recipes read last; null until somebody asks. */
    @NotSaved("found again by what is in it and the recipes there are")
    private @Nullable ItemFamily family;
    @NotSaved("the recipes the family was found by: a reload asks again")
    private @Nullable Object familyOf;
    /** Whether there are more in it than a number holds in the smallest form there is: it is a Crate of what it is counted in then. */
    @NotSaved("found with the family")
    private boolean tooMany;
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
            tooMany = false;
            family = packs ? asOneKind(server) : asItself(server);
        }
        return family;
    }

    /** All forms of a metal: the number is brought into the smallest there is now. */
    private ItemFamily asOneKind(ServerLevel server) {
        ItemFamily kind = ItemFamily.of(server, item);
        if (!main.isEmpty() && kind.formOf(main) < 0) {
            kind = countInMain(server);
        }
        long each = kind.unit(Math.max(0, kind.formOf(item)));
        if (count > Long.MAX_VALUE / each) {
            tooMany = true;
            return ItemFamily.alone(item);
        }
        count *= each;
        item = kind.forms().getFirst();
        isCountedBy(kind);
        return kind;
    }

    /** The one form people work with, or the smallest once there is no whole one of that; the number stays as it is. */
    private ItemFamily asItself(ServerLevel server) {
        if (main.isEmpty()) {
            ItemFamily kind = ItemFamily.of(server, item);
            int form = Math.max(0, kind.formOf(item));
            int shown = Math.max(form, kind.main());
            main = kind.forms().get(shown);
            unit = kind.unit(shown) / kind.unit(form);
            setChanged();
        }
        if (count < unit) {
            main = item;
            unit = 1;
            setChanged();
        }
        return ItemFamily.alone(main);
    }

    /**
     * The recipes that made nuggets of an ingot are gone (another version of a pack, a script that failed
     * to load): what was put in as ingots is ingots again and not nine nuggets each that nothing makes an
     * ingot of any more. The few nuggets that are no whole ingot lie in front of it.
     */
    private ItemFamily countInMain(ServerLevel server) {
        long odd = count % unit;
        if (count >= unit && unit <= MOST_LAID_OUT) {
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

    /** How many of {@link #item} one of the smallest form of its {@link #family} is. */
    private long each() {
        return packs ? 1 : unit;
    }

    /** How many of the smallest form of its kind are in it. */
    public long count() {
        family();
        return count / each();
    }

    /** How many lie in it that make no whole one of what it is told in, and {@link #oddOnes what} they are. */
    public long odd() {
        family();
        return count % each();
    }

    public ItemStack oddOnes() {
        return item;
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

    /** @param packs whether that Depot counts the forms of a metal as one */
    void countedBy(@Nullable DepotStock depot, boolean packs) {
        counted = depot;
        if (this.packs != packs) {
            this.packs = packs;
            family = null;
        }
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
        ItemFamily kind = !isEmpty() ? family() : packs ? ItemFamily.of(server, stack) : ItemFamily.alone(stack);
        int form = kind == null ? -1 : kind.formOf(stack);
        if (form < 0) {
            return 0;
        }
        long unit = kind.unit(form);
        int fits = (int) Math.clamp((capacityFor(kind, factor) - count()) / unit, 0, amount);
        if (fits > 0 && !simulate) {
            put(server, kind, fits * unit);
        }
        return fits;
    }

    /** Puts so many of the smallest form of its kind in, or of any while it is empty, as far as there is room; how many that are. */
    long add(ItemFamily kind, long pieces) {
        long fits = Math.clamp(capacityFor(kind, factor) - count(), 0, pieces);
        if (fits > 0 && level instanceof ServerLevel server) {
            put(server, kind, fits);
            return fits;
        }
        return 0;
    }

    private void put(ServerLevel server, ItemFamily kind, long pieces) {
        if (isEmpty()) {
            count = 0;
            item = kind.forms().getFirst();
            family = kind;
            familyOf = server.getRecipeManager();
            tooMany = false;
            isCountedBy(kind);
        }
        count += pieces * each();
        changed();
    }

    /** Takes as many of one form out as there are, up to {@code amount}; how many that are. */
    public int extract(int form, int amount, boolean simulate) {
        ItemFamily kind = family();
        if (kind == null || form < 0 || form >= kind.forms().size() || amount <= 0) {
            return 0;
        }
        long unit = kind.unit(form);
        int taken = (int) Math.min(amount, count() / unit);
        if (taken > 0 && !simulate) {
            take(taken * unit);
        }
        return taken;
    }

    /** Takes so many of the smallest form of its kind out, or all there are; how many that are. */
    long take(long pieces) {
        long taken = Math.min(pieces, count());
        if (taken <= 0) {
            return 0;
        }
        count -= taken * each();
        if (count == 0) {
            item = ItemStack.EMPTY;
            main = ItemStack.EMPTY;
            unit = 1;
        }
        if (count < each() || tooMany) {
            // Empty, or only odd ones are left, or there may be few enough now: what it is a Crate of is another thing from here on.
            family = null;
        }
        changed();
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
        int fill = kind == null ? 0 : (int) Math.clamp(Math.ceil(count() * (double) FULLEST / capacityFor(kind, factor)), 1, FULLEST);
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
        Component name = kind.forms().get(kind.main()).getHoverName();
        return odd() == 0
                ? Component.translatable("message.actualgenerators.crate.holds", name, Numbers.sent(count() / unit), Numbers.sent(capacityFor(kind, factor) / unit))
                : Component.translatable("message.actualgenerators.crate.holds_odd", name, Numbers.sent(count() / unit), Numbers.sent(odd()), oddOnes().getHoverName());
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
            return kind.forms().get(form).copyWithCount(IntDoor.held(count() / unit, Math.max(0, capacityFor(kind, factor) - count()) / unit));
        }

        @Override
        public long held(ItemStack what) {
            ItemFamily kind = family();
            int form = kind == null ? -1 : kind.formOf(what);
            return form < 0 ? 0 : count() / kind.unit(form);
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
                    : (int) Math.min(Integer.MAX_VALUE, Math.max(count(), capacityFor(kind, factor)) / kind.unit(kind.main()));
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
                    : new CrateContents(item.copy(), count, main.copy(), unit));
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
            unit = Math.clamp(contents.each(), 1, ItemFamily.LARGEST_UNIT);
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
            if (!main.isEmpty()) {
                // With the number alone its one form is the smallest itself: what a stack holds is not written twice.
                tag.putLong(KEY_UNIT, unit);
                if (!ItemStack.isSameItemSameComponents(main, item)) {
                    tag.put(KEY_MAIN, OversizedStacks.write(main, registries));
                }
            }
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        item = tag.contains(KEY_ITEM) ? OversizedStacks.read(tag.getCompound(KEY_ITEM), registries) : ItemStack.EMPTY;
        count = Math.max(0, tag.getLong(KEY_COUNT));
        main = tag.contains(KEY_MAIN) ? OversizedStacks.read(tag.getCompound(KEY_MAIN), registries) : tag.contains(KEY_UNIT) ? item : ItemStack.EMPTY;
        unit = Math.clamp(tag.getLong(KEY_UNIT), 1, ItemFamily.LARGEST_UNIT);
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
            countedBy(null, false);
        }
    }
}
