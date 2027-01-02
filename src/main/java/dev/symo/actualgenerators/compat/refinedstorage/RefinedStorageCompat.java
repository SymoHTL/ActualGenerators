package dev.symo.actualgenerators.compat.refinedstorage;

import dev.symo.actualgenerators.logistics.LinkedSystems;
import dev.symo.actualgenerators.logistics.SystemStore;
import dev.symo.actualgenerators.logistics.SystemStores;
import dev.symo.actualgenerators.logistics.WholePush;
import dev.symo.actualgenerators.storage.StoreReaders;
import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.autocrafting.PatternProviderExternalPatternSink;
import com.refinedmods.refinedstorage.api.network.impl.node.externalstorage.ExternalStorageNetworkNode;
import com.refinedmods.refinedstorage.api.network.impl.node.iface.InterfaceNetworkNode;
import com.refinedmods.refinedstorage.api.network.node.container.NetworkNodeContainer;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.common.api.RefinedStorageApi;
import com.refinedmods.refinedstorage.common.api.support.network.InWorldNetworkNodeContainer;
import com.refinedmods.refinedstorage.common.api.support.network.NetworkNodeContainerProvider;
import com.refinedmods.refinedstorage.common.support.resource.FluidResource;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import com.refinedmods.refinedstorage.neoforge.api.RefinedStorageNeoForgeApi;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * A Refined Storage network behind an Interface of it, its Autocrafter beside a pad ({@link PadPatternSink}), and a Config Card
 * that is linked to one ({@link NetworkCardLinks}), and a store of ours told of in longs ({@link StoreBeyondInts}): a pad puts into the network's storage, by its
 * priorities and filters, and not into the Interface's slots. Loaded only behind
 * {@code ModList.isLoaded("refinedstorage")}, and nothing outside this package names a class of that mod
 * (gate {@code checkJarShipsOnlyTheMod}).
 */
public final class RefinedStorageCompat implements SystemStores.Source {
    private RefinedStorageCompat() {
    }

    public static void init() {
        // Theirs first: a version without it is left out whole, and not after half of ours has been told.
        RefinedStorageApi.INSTANCE.addPatternProviderExternalPatternSinkFactory(PadPatternSink::new);
        WholePush.handsOverWhole(PatternProviderExternalPatternSink.class::isInstance);
        RefinedStorageApi.INSTANCE.addExternalStorageProviderFactory(StoreBeyondInts::new);
        StoreReaders.tell(RefinedStorageCompat::lookAgain);
        SystemStores.ask(new RefinedStorageCompat());
        LinkedSystems.ask(new NetworkCardLinks());
    }

    @Override
    public Supplier<@Nullable SystemStore> behind(ServerLevel level, BlockPos pos, Direction side) {
        BlockCapabilityCache<NetworkNodeContainerProvider, @Nullable Direction> cache = BlockCapabilityCache.create(
                RefinedStorageNeoForgeApi.INSTANCE.getNetworkNodeContainerProviderCapability(), level, pos, side);
        return new Supplier<>() {
            private @Nullable NetworkNodeContainerProvider asked;
            private @Nullable Storage found;

            @Override
            public @Nullable SystemStore get() {
                NetworkNodeContainerProvider now = cache.getCapability();
                if (now != asked) {
                    asked = now;
                    InterfaceNetworkNode way = now == null ? null : interfaceIn(now);
                    found = way == null ? null : new Storage(() -> way.isActive() ? way.getNetwork() : null, level, () -> "Logic Pad", true);
                }
                return found;
            }
        };
    }

    /** An External Storage reads what it faces every five to forty of its ticks, and keeps it until then. */
    private static void lookAgain(ServerLevel level, BlockPos beside) {
        NetworkNodeContainerProvider here = level.getCapability(RefinedStorageNeoForgeApi.INSTANCE.getNetworkNodeContainerProviderCapability(), beside, null);
        if (here != null) {
            for (InWorldNetworkNodeContainer container : here.getContainers()) {
                if (((NetworkNodeContainer) container).getNode() instanceof ExternalStorageNetworkNode reader) {
                    reader.detectChanges();
                }
            }
        }
    }

    private static @Nullable InterfaceNetworkNode interfaceIn(NetworkNodeContainerProvider provider) {
        for (InWorldNetworkNodeContainer container : provider.getContainers()) {
            if (((NetworkNodeContainer) container).getNode() instanceof InterfaceNetworkNode way) {
                return way;
            }
        }
        return null;
    }

    /**
     * @param way   the network by this way in at the moment: an Interface is none while it is off
     * @param takes whether whoever asks may put into it
     */
    record Storage(Supplier<@Nullable Network> way, ServerLevel level, Actor actor, boolean takes) implements SystemStore {
        private @Nullable StorageNetworkComponent storage() {
            Network network = way.get();
            return network == null ? null : network.getComponent(StorageNetworkComponent.class);
        }

        @Override
        public Object identity() {
            StorageNetworkComponent storage = storage();
            return storage == null ? this : storage;
        }

        @Override
        public boolean on() {
            return storage() != null;
        }

        private long insert(ResourceKey what, long amount, boolean simulate) {
            StorageNetworkComponent storage = storage();
            return storage == null || !takes || amount <= 0 ? 0 : storage.insert(what, amount, simulate ? Action.SIMULATE : Action.EXECUTE, actor);
        }

        private long extract(ResourceKey what, long amount, boolean simulate) {
            StorageNetworkComponent storage = storage();
            return storage == null || amount <= 0 ? 0 : storage.extract(what, amount, simulate ? Action.SIMULATE : Action.EXECUTE, actor);
        }

        private long held(ResourceKey what) {
            StorageNetworkComponent storage = storage();
            return storage == null ? 0 : storage.get(what);
        }

        @Override
        public SystemStores.Listing listed() {
            StorageNetworkComponent storage = storage();
            if (storage == null) {
                return SystemStores.Listing.NOTHING;
            }
            return SystemStores.listing(storage, level.getGameTime(), () -> {
                List<ItemStack> items = new ArrayList<>();
                LongList counts = new LongArrayList();
                List<FluidStack> fluids = new ArrayList<>();
                for (ResourceAmount each : storage.getAll()) {
                    if (each.resource() instanceof ItemResource item) {
                        items.add(item.toItemStack());
                        counts.add(each.amount());
                    } else if (each.resource() instanceof FluidResource fluid) {
                        fluids.add(new FluidStack(fluid.fluid().builtInRegistryHolder(), 1, fluid.components()));
                    }
                }
                return new SystemStores.Listing(items, counts.toLongArray(), fluids, List.of(), level.getGameTime());
            });
        }

        private static ResourceKey of(ItemStack item) {
            return ItemResource.ofItemStack(item);
        }

        private static ResourceKey of(FluidStack fluid) {
            return new FluidResource(fluid.getFluid(), fluid.getComponentsPatch());
        }

        @Override
        public long insert(ItemStack item, long count, boolean simulate) {
            return insert(of(item), count, simulate);
        }

        @Override
        public long extract(ItemStack item, long count, boolean simulate) {
            return extract(of(item), count, simulate);
        }

        @Override
        public long held(ItemStack item) {
            return held(of(item));
        }

        @Override
        public long insert(FluidStack fluid, long amount, boolean simulate) {
            return insert(of(fluid), amount, simulate);
        }

        @Override
        public long held(FluidStack fluid) {
            return held(of(fluid));
        }
    }
}
