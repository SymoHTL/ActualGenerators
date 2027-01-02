package dev.symo.actualgenerators.compat.refinedstorage;

import dev.symo.actualgenerators.machine.multiblock.StoreDoor;
import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.external.ExternalStorageProvider;
import com.refinedmods.refinedstorage.common.support.resource.FluidResource;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * What an External Storage of Refined Storage misses of a Depot or a Stratum Tank when it reads its slots: they say an int at
 * most. It adds up everybody who has something to say of the block it looks at, so this one tells only what is there beyond
 * that, and for any other block nothing. In and out the slots do, except for more at a time than an int can ask for.
 */
final class StoreBeyondInts implements ExternalStorageProvider {
    private final BlockCapabilityCache<IItemHandler, @Nullable Direction> items;
    private final BlockCapabilityCache<IFluidHandler, @Nullable Direction> fluids;

    StoreBeyondInts(ServerLevel level, BlockPos pos, Direction side) {
        items = BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, level, pos, side);
        fluids = BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, level, pos, side);
    }

    @Override
    public Iterator<ResourceAmount> iterator() {
        List<ResourceAmount> beyond = new ArrayList<>();
        if (items.getCapability() instanceof StoreDoor.Items door) {
            door.eachKind((kind, count) -> {
                if (count > kind.getCount()) {
                    beyond.add(new ResourceAmount(ItemResource.ofItemStack(kind), count - kind.getCount()));
                }
            });
        }
        if (fluids.getCapability() instanceof StoreDoor.Fluids door) {
            door.eachKind((kind, amount) -> {
                if (amount > kind.getAmount()) {
                    beyond.add(new ResourceAmount(new FluidResource(kind.getFluid(), kind.getComponentsPatch()), amount - kind.getAmount()));
                }
            });
        }
        return beyond.iterator();
    }

    @Override
    public long extract(ResourceKey what, long amount, Action action, Actor actor) {
        boolean simulate = action == Action.SIMULATE;
        if (amount <= Integer.MAX_VALUE) {
            return 0;
        }
        if (what instanceof ItemResource item && items.getCapability() instanceof StoreDoor.Items door) {
            return door.take(item.toItemStack(), amount, simulate);
        }
        return what instanceof FluidResource fluid && fluids.getCapability() instanceof StoreDoor.Fluids door
                ? door.take(new FluidStack(fluid.fluid().builtInRegistryHolder(), 1, fluid.components()), amount, simulate) : 0;
    }

    @Override
    public long insert(ResourceKey what, long amount, Action action, Actor actor) {
        return 0;
    }
}
