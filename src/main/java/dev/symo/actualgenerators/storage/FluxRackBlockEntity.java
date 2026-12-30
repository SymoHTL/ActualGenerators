package dev.symo.actualgenerators.storage;

import com.google.common.math.LongMath;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.machine.MachineEnergyStorage;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.network.ClientTag;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.function.Supplier;

/**
 * What is in a Flux Rack's four cells: up to four Flux Crystals of any kind, each with its own
 * charge. A rack does nothing by itself and moves no FE; a Flux Vault that stands round it takes
 * the crystals' charge over and counts them ({@link FluxVaultBlockEntity}). The crystals ride on
 * the rack's item in vanilla's container component, so racks with the same crystals stack.
 */
public class FluxRackBlockEntity extends BlockEntity {
    public static final int CELLS = 4;
    /** What a cell can show: nothing, or one of the five crystals. */
    public static final int CONTENTS = 6;
    private static final int CELL_BITS = 3;
    private static final int CELL_MASK = (1 << CELL_BITS) - 1;
    private static final String KEY_CELL = "Cell";

    private final NonNullList<ItemStack> crystals = NonNullList.withSize(CELLS, ItemStack.EMPTY);

    public FluxRackBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLUX_RACK.get(), pos, state);
    }

    // ------------------------------------------------------------------ the cells

    public ItemStack crystal(int cell) {
        return crystals.get(cell);
    }

    /**
     * Puts one crystal in: into {@code cell}, into the first free cell when that is taken, or in
     * the place of the one there when none is free.
     *
     * @return the crystal that had to make room, or empty
     */
    public ItemStack put(int cell, ItemStack crystal) {
        int into = cell;
        for (int free = 0; free < CELLS && !crystals.get(into).isEmpty(); free++) {
            if (crystals.get(free).isEmpty()) {
                into = free;
            }
        }
        ItemStack old = crystals.set(into, crystal);
        changed();
        return old;
    }

    public ItemStack take(int cell) {
        ItemStack old = crystals.set(cell, ItemStack.EMPTY);
        changed();
        return old;
    }

    /** Whether a cell is free. */
    boolean hasRoom() {
        return crystals.stream().anyMatch(ItemStack::isEmpty);
    }

    /**
     * Fills the free cells as one change, however many of them.
     *
     * @param next hands over one crystal at a time, or nothing once there is no more
     */
    void fill(Supplier<ItemStack> next) {
        boolean filled = false;
        for (int cell = 0; cell < CELLS; cell++) {
            if (crystals.get(cell).isEmpty()) {
                ItemStack crystal = next.get();
                if (crystal.isEmpty()) {
                    break;
                }
                crystals.set(cell, crystal);
                filled = true;
            }
        }
        if (filled) {
            changed();
        }
    }

    /** How many of the four are the same as {@code one}, its charge included. */
    int count(ItemStack one) {
        return (int) crystals.stream().filter(crystal -> ItemStack.isSameItemSameComponents(crystal, one)).count();
    }

    /** Takes up to {@code most} crystals that are the same as {@code one} out, as one change; says how many. */
    int take(ItemStack one, int most) {
        int taken = 0;
        for (int cell = 0; cell < CELLS && taken < most; cell++) {
            if (ItemStack.isSameItemSameComponents(crystals.get(cell), one)) {
                crystals.set(cell, ItemStack.EMPTY);
                taken++;
            }
        }
        if (taken > 0) {
            changed();
        }
        return taken;
    }

    /** The crystals changed: the clients see it, and a vault round the rack counts again. */
    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
            MultiblockControllerBlockEntity.shellChanged(level, worldPosition);
        }
    }

    /** FE on the four crystals. */
    long charge() {
        return crystals.stream().mapToLong(FluxCrystalItem::energyOf).reduce(0, LongMath::saturatedAdd);
    }

    /** Moves what the crystals hold into a vault's buffer, as far as it has room. */
    void emptyInto(MachineEnergyStorage vault) {
        boolean moved = false;
        for (ItemStack crystal : crystals) {
            long charge = FluxCrystalItem.energyOf(crystal);
            long taken = charge <= 0 ? 0 : vault.generate(Math.min(charge, vault.room()));
            if (taken > 0) {
                FluxCrystalItem.setEnergy(crystal, charge - taken);
                moved = true;
            }
        }
        if (moved) {
            // No look changes with the charge: the clients are told when they next load the chunk.
            setChanged();
        }
    }

    /** Fills the crystals out of a vault's buffer, each up to what it holds on its own, as far as there is any. */
    void fillFrom(MachineEnergyStorage vault) {
        boolean moved = false;
        for (ItemStack crystal : crystals) {
            if (crystal.getItem() instanceof FluxCrystalItem kind) {
                long charge = FluxCrystalItem.energyOf(crystal);
                long given = vault.consume(kind.capacity() - charge);
                if (given > 0) {
                    FluxCrystalItem.setEnergy(crystal, charge + given);
                    moved = true;
                }
            }
        }
        if (moved) {
            setChanged();
        }
    }

    // ------------------------------------------------------------------ the look

    /** What the four cells show, packed for the model: {@link #content} reads it. */
    public int look() {
        return lookOf(crystals);
    }

    private static int lookOf(List<ItemStack> crystals) {
        int look = 0;
        for (int cell = 0; cell < CELLS && cell < crystals.size(); cell++) {
            look |= FluxCrystalItem.rung(crystals.get(cell)) << (cell * CELL_BITS);
        }
        return look;
    }

    /** The same for a rack in the hand. */
    public static int lookOf(ItemStack rack) {
        return lookOf(crystalsIn(rack));
    }

    /** What one cell of a {@link #look} shows: 0 for nothing, otherwise a crystal's place in the ladder from 1. */
    public static int content(int look, int cell) {
        return Math.min(look >> (cell * CELL_BITS) & CELL_MASK, CONTENTS - 1);
    }

    // ------------------------------------------------------------------ on the item

    /** The four cells of a rack in the hand, empty ones included. */
    public static NonNullList<ItemStack> crystalsIn(ItemStack rack) {
        NonNullList<ItemStack> crystals = NonNullList.withSize(CELLS, ItemStack.EMPTY);
        rack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(crystals);
        return crystals;
    }

    /** Sets a rack item's four cells; one with none carries no component and stacks with every other empty one. */
    public static void setCrystals(ItemStack rack, NonNullList<ItemStack> crystals) {
        ItemContainerContents contents = ItemContainerContents.fromItems(crystals);
        if (contents.equals(ItemContainerContents.EMPTY)) {
            rack.remove(DataComponents.CONTAINER);
        } else {
            rack.set(DataComponents.CONTAINER, contents);
        }
    }

    /**
     * Whoever makes the rack's item is about to take the rack out of the world, or has just done so: a
     * hand, an explosion, a Resize, another mod's breaker. A vault round it fills its crystals first.
     */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        FluxVaultBlockEntity vault = FluxVaultBlockEntity.around(level, worldPosition);
        if (vault != null) {
            vault.fill(this);
        }
        ItemContainerContents contents = ItemContainerContents.fromItems(crystals);
        if (!contents.equals(ItemContainerContents.EMPTY)) {
            components.set(DataComponents.CONTAINER, contents);
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        input.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(crystals);
        changed();
    }

    /** The save key of a cell. */
    public static String cellKey(int cell) {
        return KEY_CELL + cell;
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        for (int cell = 0; cell < CELLS; cell++) {
            tag.remove(cellKey(cell));
        }
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        for (int cell = 0; cell < CELLS; cell++) {
            if (!crystals.get(cell).isEmpty()) {
                tag.put(KEY_CELL + cell, OversizedStacks.write(crystals.get(cell), registries));
            }
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        for (int cell = 0; cell < CELLS; cell++) {
            crystals.set(cell, tag.contains(KEY_CELL + cell)
                    ? OversizedStacks.read(tag.getCompound(KEY_CELL + cell), registries) : ItemStack.EMPTY);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return ClientTag.fitted(saveCustomOnly(registries));
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /**
     * A client draws the cells into the chunk: it lays the block again when they change. It reads the
     * tag of an empty rack as well, which has nothing in it: the game's own way passes an empty tag
     * over, and the last crystal taken out stayed in the picture.
     */
    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        int shown = look();
        loadWithComponents(packet.getTag(), registries);
        if (level != null && look() != shown) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }
}
