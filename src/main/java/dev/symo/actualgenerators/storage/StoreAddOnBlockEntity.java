package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.machine.LazySlots;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.menu.CompressionAddOnMenu;
import dev.symo.actualgenerators.menu.CraftingAddOnMenu;
import dev.symo.actualgenerators.menu.VoidAddOnMenu;
import dev.symo.actualgenerators.menu.WindowBlock;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Clearable;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * An add-on in a store's floor or crown: which store it works for, and what a Void Add-on is set to. In a plate that
 * two stores share it works for one of them, as a hatch does.
 */
public class StoreAddOnBlockEntity extends BlockEntity implements Clearable, MenuProvider {
    private static final String KEY_STORE = "Store";
    private static final String KEY_FILTER = "Filter";
    private static final String KEY_ABOVE = "Above";
    private static final String KEY_KEEP = "Keep";

    private @Nullable BlockPos store;
    private final LazySlots filter = new LazySlots(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.getItem() instanceof FilterItem;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    /** Whether it destroys what comes in above {@link #keep} of a kind; otherwise only what there is no room for. */
    private boolean above;
    /** How many of each kind stay; 0 as long as nobody has set a number. */
    private long keep;

    public StoreAddOnBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STORE_ADD_ON.get(), pos, state);
    }

    public StoreAddOn kind() {
        return getBlockState().getBlock() instanceof StoreAddOnBlock block ? block.kind() : StoreAddOn.COMPRESSION;
    }

    // ------------------------------------------------------------------ whose it is

    /** The store that stands round it and counts it, or null: none does, its chunk is away, or another one of this kind is in there. */
    public @Nullable StoreBlockEntity store() {
        StoreBlockEntity named = level == null || store == null ? null : LiveChunks.entityAt(level, store, StoreBlockEntity.class);
        return named != null && worldPosition.equals(named.placeOf(kind())) ? named : null;
    }

    /** Where the store is that counted it last, whether it still does or not. */
    @Nullable BlockPos lastStore() {
        return store;
    }

    void worksFor(BlockPos now) {
        if (!now.equals(store)) {
            store = now.immutable();
            setChanged();
        }
    }

    // ------------------------------------------------------------------ what a Void Add-on is set to

    /** The one slot for a Filter: which kinds it may destroy, every kind while it is empty. */
    public ItemStackHandler filter() {
        return filter;
    }

    public boolean isAbove() {
        return above;
    }

    public void setAbove(boolean now) {
        above = now;
        setChanged();
    }

    /** How many of each kind stay, items or mB, or what the store starts with while no number is set. */
    public long keep(StoreBlockEntity of) {
        return keep > 0 ? keep : of.startsToKeep();
    }

    public void setKeep(long now) {
        keep = Math.clamp(now, 1, StoreBlockEntity.MOST_KEPT);
        setChanged();
    }

    boolean lets(ItemStack stack) {
        return FilterItem.allowsItem(filter.getStackInSlot(0), stack, PadAction.IN);
    }

    boolean lets(FluidStack fluid) {
        return FilterItem.allowsFluid(filter.getStackInSlot(0), fluid, PadAction.IN);
    }

    // ------------------------------------------------------------------ its window

    @Override
    public Component getDisplayName() {
        return kind().title();
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return switch (kind()) {
            case COMPRESSION -> new CompressionAddOnMenu(containerId, inventory, this);
            case VOID -> new VoidAddOnMenu(containerId, inventory, this);
            case CRAFTING -> new CraftingAddOnMenu(containerId, inventory, this);
        };
    }

    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
        WindowBlock.write(buffer, this);
    }

    // ------------------------------------------------------------------ what lies in it

    void dropContents(Level level) {
        ItemStack held = filter.getStackInSlot(0);
        filter.setStackInSlot(0, ItemStack.EMPTY);
        MachineBlockEntity.spill(level, worldPosition, held);
    }

    /** The game empties a block this way before it moves it away. */
    @Override
    public void clearContent() {
        filter.setStackInSlot(0, ItemStack.EMPTY);
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (store != null) {
            tag.putLong(KEY_STORE, store.asLong());
        }
        if (!filter.getStackInSlot(0).isEmpty()) {
            tag.put(KEY_FILTER, filter.serializeNBT(registries));
        }
        if (above) {
            tag.putBoolean(KEY_ABOVE, true);
        }
        if (keep > 0) {
            tag.putLong(KEY_KEEP, keep);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        store = tag.contains(KEY_STORE, Tag.TAG_LONG) ? BlockPos.of(tag.getLong(KEY_STORE)) : null;
        OversizedStacks.load(tag, KEY_FILTER, filter, registries);
        above = tag.getBoolean(KEY_ABOVE);
        keep = Math.clamp(tag.getLong(KEY_KEEP), 0, StoreBlockEntity.MOST_KEPT);
    }
}
