package dev.symo.actualgenerators.compat.ae2;

import dev.symo.actualgenerators.logistics.SystemStore;
import dev.symo.actualgenerators.logistics.SystemStores;
import dev.symo.actualgenerators.machine.LiveChunks;
import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPartHost;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import appeng.helpers.InterfaceLogicHost;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.ICapabilityInvalidationListener;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * An ME system behind an ME Interface, the block or the part on a cable: what a pad puts in goes to the
 * system's storage by its priorities and partitions, paid for with its own power, and never into the
 * Interface's nine slots. A Pattern Provider is no way in: what comes back through its return side is what
 * AE2 unlocks its crafting by.
 */
final class MeSystems implements SystemStores.Source {
    @Override
    public Supplier<@Nullable SystemStore> behind(ServerLevel level, BlockPos pos, Direction side) {
        return new WayIn(level, pos.immutable(), side);
    }

    /** The Interface at a place, looked up again only after the block there said it is another. */
    private static final class WayIn implements Supplier<@Nullable SystemStore>, ICapabilityInvalidationListener {
        private final ServerLevel level;
        private final BlockPos pos;
        private final Direction side;
        private boolean listening;
        private boolean looked;
        private @Nullable Me found;

        private WayIn(ServerLevel level, BlockPos pos, Direction side) {
            this.level = level;
            this.pos = pos;
            this.side = side;
        }

        @Override
        public @Nullable SystemStore get() {
            if (!looked && LiveChunks.isThere(level, pos)) {
                if (!listening) {
                    level.registerCapabilityListener(pos, this);
                    listening = true;
                }
                BlockEntity block = level.getBlockEntity(pos);
                Object there = block instanceof IPartHost cable ? cable.getPart(side) : block;
                found = there instanceof InterfaceLogicHost way ? new Me(way) : null;
                looked = true;
            }
            return found;
        }

        @Override
        public boolean onInvalidate() {
            looked = false;
            found = null;
            return true;
        }
    }

    /** The system an Interface is on at the moment: none while it is off or has no channel. */
    private record Me(InterfaceLogicHost way, IActionSource source) implements SystemStore {
        private Me(InterfaceLogicHost way) {
            this(way, IActionSource.ofMachine(new IActionHost() {
                @Override
                public @Nullable IGridNode getActionableNode() {
                    return way.getInterfaceLogic().getActionableNode();
                }
            }));
        }

        private @Nullable IGrid grid() {
            IGridNode node = way.getInterfaceLogic().getActionableNode();
            return node != null && node.isActive() ? node.getGrid() : null;
        }

        @Override
        public Object identity() {
            IGrid grid = grid();
            return grid == null ? this : grid;
        }

        @Override
        public boolean on() {
            return grid() != null;
        }

        private long insert(@Nullable AEKey what, long amount, boolean simulate) {
            IGrid grid = grid();
            return grid == null || what == null || amount <= 0 ? 0
                    : StorageHelper.poweredInsert(grid.getEnergyService(), storage(grid), what, amount, source, Actionable.ofSimulate(simulate));
        }

        private long extract(@Nullable AEKey what, long amount, boolean simulate) {
            IGrid grid = grid();
            return grid == null || what == null || amount <= 0 ? 0
                    : StorageHelper.poweredExtraction(grid.getEnergyService(), storage(grid), what, amount, source, Actionable.ofSimulate(simulate));
        }

        /** By a pretended extract of one thing: AE2 adds up the whole system afresh each time its list is asked for. */
        private long held(@Nullable AEKey what) {
            IGrid grid = grid();
            return grid == null || what == null ? 0 : storage(grid).extract(what, Long.MAX_VALUE, Actionable.SIMULATE, source);
        }

        private static MEStorage storage(IGrid grid) {
            return grid.getStorageService().getInventory();
        }

        @Override
        public SystemStores.Listing listed() {
            IGrid grid = grid();
            if (grid == null) {
                return SystemStores.Listing.NOTHING;
            }
            return SystemStores.listing(grid, way.getBlockEntity().getLevel().getGameTime(), () -> {
                List<ItemStack> items = new ArrayList<>();
                LongList counts = new LongArrayList();
                List<FluidStack> fluids = new ArrayList<>();
                List<ResourceLocation> chemicals = new ArrayList<>();
                AEKeyType chemical = MeChemicals.kind();
                for (var each : grid.getStorageService().getCachedInventory()) {
                    if (each.getKey() instanceof AEItemKey item) {
                        items.add(item.toStack());
                        counts.add(each.getLongValue());
                    } else if (each.getKey() instanceof AEFluidKey fluid) {
                        fluids.add(fluid.toStack(1));
                    } else if (chemical != null && each.getKey().getType() == chemical) {
                        chemicals.add(each.getKey().getId());
                    }
                }
                return new SystemStores.Listing(items, counts.toLongArray(), fluids, chemicals, way.getBlockEntity().getLevel().getGameTime());
            });
        }

        @Override
        public long insert(ItemStack item, long count, boolean simulate) {
            return insert(AEItemKey.of(item), count, simulate);
        }

        @Override
        public long extract(ItemStack item, long count, boolean simulate) {
            return extract(AEItemKey.of(item), count, simulate);
        }

        @Override
        public long held(ItemStack item) {
            return held(AEItemKey.of(item));
        }

        @Override
        public long insert(FluidStack fluid, long amount, boolean simulate) {
            return insert(AEFluidKey.of(fluid), amount, simulate);
        }

        @Override
        public long extract(FluidStack fluid, long amount, boolean simulate) {
            return extract(AEFluidKey.of(fluid), amount, simulate);
        }

        @Override
        public long held(FluidStack fluid) {
            return held(AEFluidKey.of(fluid));
        }

        @Override
        public boolean keepsChemicals() {
            return MeChemicals.kind() != null;
        }

        @Override
        public long insertChemical(ResourceLocation chemical, long amount, boolean simulate) {
            return insert(key(chemical), amount, simulate);
        }

        @Override
        public long extractChemical(ResourceLocation chemical, long amount, boolean simulate) {
            return extract(key(chemical), amount, simulate);
        }

        @Override
        public long heldOfChemical(ResourceLocation chemical) {
            return held(key(chemical));
        }

        private @Nullable AEKey key(ResourceLocation chemical) {
            return MeChemicals.of(chemical, way.getBlockEntity().getLevel().registryAccess());
        }
    }
}
