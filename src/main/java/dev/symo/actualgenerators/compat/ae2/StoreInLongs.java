package dev.symo.actualgenerators.compat.ae2;

import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.StoreDoor;
import dev.symo.actualgenerators.machine.multiblock.StoreItems;
import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * A Depot or a Stratum Tank as an ME system keeps its own storage: every kind with the number there really is of it, where a
 * slot says an int at most. AE2 asks a block for this before it reads its slots. Only a door something comes out of has it: one
 * that only takes in is read by its slots as before, since AE2 tells by them what cannot be taken out again.
 *
 * <p>An ME system asks for the whole list once a tick at the most, and only while somebody looks: one pass over the kinds.
 */
final class StoreInLongs implements MEStorage {
    private final StoreDoor.@Nullable Items items;
    private final StoreDoor.@Nullable Fluids fluids;
    private final Component name;

    private StoreInLongs(StoreDoor.@Nullable Items items, StoreDoor.@Nullable Fluids fluids, Component name) {
        this.items = items;
        this.fluids = fluids;
        this.name = name;
    }

    /** The store behind this face of its controller or of a hatch; null where none is or where nothing comes out. */
    static @Nullable StoreInLongs at(MachineBlockEntity block, @Nullable Direction side) {
        StoreDoor.Items items = block.itemsForSide(side) instanceof StoreDoor.Items door && door.gives() ? door : null;
        StoreDoor.Fluids fluids = block.fluidsForSide(side) instanceof StoreDoor.Fluids door && door.gives() ? door : null;
        return items == null && fluids == null ? null : new StoreInLongs(items, fluids, block.getBlockState().getBlock().getName());
    }

    @Override
    public void getAvailableStacks(KeyCounter out) {
        if (items != null) {
            items.eachKind((kind, count) -> out.add(AEItemKey.of(kind), count));
        }
        if (fluids != null) {
            fluids.eachKind((kind, amount) -> out.add(AEFluidKey.of(kind), amount));
        }
    }

    /** Only the store itself takes in where it gives: a hatch goes one way. */
    @Override
    public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
        int asked = (int) Math.clamp(amount, 0, Integer.MAX_VALUE);
        if (items instanceof StoreItems store && what instanceof AEItemKey item) {
            return store.insert(item.toStack(), asked, mode.isSimulate());
        }
        return fluids != null && what instanceof AEFluidKey fluid ? fluids.fill(fluid.toStack(asked), mode.getFluidAction()) : 0;
    }

    @Override
    public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
        if (items != null && what instanceof AEItemKey item) {
            return items.take(item.toStack(), amount, mode.isSimulate());
        }
        return fluids != null && what instanceof AEFluidKey fluid ? fluids.take(fluid.toStack(1), amount, mode.isSimulate()) : 0;
    }

    @Override
    public Component getDescription() {
        return name;
    }
}
