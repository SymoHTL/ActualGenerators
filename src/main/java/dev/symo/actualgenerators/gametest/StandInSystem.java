package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.logistics.ChemicalStore;
import dev.symo.actualgenerators.logistics.SystemStore;
import dev.symo.actualgenerators.logistics.SystemStores;
import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenCustomHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * An ME system or a Refined Storage network as the pads know one ({@link SystemStore}), for the
 * tests that run without either mod: it holds any number of kinds of thing up to so many items.
 */
final class StandInSystem {
    private final Object2LongLinkedOpenCustomHashMap<ItemStack> items = new Object2LongLinkedOpenCustomHashMap<>(ItemStackLinkedSet.TYPE_AND_TAG);
    private final Map<FluidType, FluidStack> fluids = new HashMap<>();
    private final Map<ResourceLocation, Long> chemicals = new LinkedHashMap<>();
    private final long capacity;
    /** Whether chemicals are kept in it, as an ME system does with an add-on for them. */
    boolean keepsChemicals;
    boolean on = true;
    /** It holds what it holds and lets none of it out, as Refined Storage's "Insert only". */
    boolean insertOnly;
    /** It says it would give and gives nothing. */
    boolean breaksItsWord;
    /** How often it made the list of all it holds, was asked to give something, simulated or not, and gave something. */
    int listed;
    int asked;
    int gave;

    StandInSystem(long capacity) {
        this.capacity = capacity;
    }

    StandInSystem with(ItemStack item, long count) {
        items.put(item.copyWithCount(1), count);
        return this;
    }

    StandInSystem with(FluidStack fluid) {
        fluids.put(fluid.getFluidType(), fluid);
        return this;
    }

    /** From here on it keeps chemicals, this one among them. */
    StandInSystem with(ResourceLocation chemical, long amount) {
        keepsChemicals = true;
        chemicals.put(chemical, amount);
        return this;
    }

    long holds(ResourceLocation chemical) {
        return chemicals.getOrDefault(chemical, 0L);
    }

    long holds(ItemStack item) {
        return items.getLong(item);
    }

    int holds(FluidType fluid) {
        return fluids.getOrDefault(fluid, FluidStack.EMPTY).getAmount();
    }

    long total() {
        return items.values().longStream().sum();
    }

    /** A block that is a way into the system, with slots of its own as the mods' Interfaces have. */
    static class WayIn implements IItemHandler, SystemStore {
        final StandInSystem system;
        final ForeignInventories.DeepSlots slots = new ForeignInventories.DeepSlots(9, 64, true);

        WayIn(StandInSystem system) {
            this.system = system;
        }

        @Override
        public Object identity() {
            return system;
        }

        @Override
        public boolean on() {
            return system.on;
        }

        @Override
        public long insert(ItemStack item, long count, boolean simulate) {
            long in = system.on ? Math.min(count, system.capacity - system.total()) : 0;
            if (!simulate && in > 0) {
                system.items.merge(item.copyWithCount(1), in, Long::sum);
            }
            return in;
        }

        @Override
        public long extract(ItemStack item, long count, boolean simulate) {
            system.asked++;
            long out = system.insertOnly || system.breaksItsWord && !simulate ? 0 : Math.min(count, held(item));
            if (!simulate && out > 0) {
                system.gave++;
                system.items.addTo(item, -out);
            }
            return out;
        }

        @Override
        public long held(ItemStack item) {
            return system.on ? system.holds(item) : 0;
        }

        @Override
        public long insert(FluidStack fluid, long amount, boolean simulate) {
            if (!simulate && system.on) {
                system.with(fluid.copyWithAmount((int) (amount + held(fluid))));
            }
            return system.on ? amount : 0;
        }

        @Override
        public long extract(FluidStack fluid, long amount, boolean simulate) {
            long out = Math.min(amount, held(fluid));
            if (!simulate && out > 0) {
                system.gave++;
                system.with(fluid.copyWithAmount((int) (held(fluid) - out)));
            }
            return out;
        }

        @Override
        public long held(FluidStack fluid) {
            return system.on ? system.holds(fluid.getFluidType()) : 0;
        }

        @Override
        public boolean keepsChemicals() {
            return system.keepsChemicals;
        }

        @Override
        public long insertChemical(ResourceLocation chemical, long amount, boolean simulate) {
            if (!simulate && system.on) {
                system.with(chemical, amount + system.holds(chemical));
            }
            return system.on ? amount : 0;
        }

        @Override
        public long extractChemical(ResourceLocation chemical, long amount, boolean simulate) {
            long out = Math.min(amount, heldOfChemical(chemical));
            if (!simulate && out > 0) {
                system.gave++;
                system.with(chemical, system.holds(chemical) - out);
            }
            return out;
        }

        @Override
        public long heldOfChemical(ResourceLocation chemical) {
            return system.on ? system.holds(chemical) : 0;
        }

        @Override
        public SystemStores.Listing listed() {
            long now = ServerLifecycleHooks.getCurrentServer().getTickCount();
            return SystemStores.listing(system, now, () -> {
                system.listed++;
                return new SystemStores.Listing(new ArrayList<>(system.items.keySet()), system.items.values().toLongArray(), new ArrayList<>(system.fluids.values()), new ArrayList<>(system.chemicals.keySet()), now);
            });
        }

        @Override
        public int getSlots() {
            return slots.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return slots.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return slots.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slots.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return slots.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slots.isItemValid(slot, stack);
        }
    }

    /** A way in with tanks for chemicals of its own, as an ME Interface has with Applied Mekanistics. */
    static final class WayInWithTanks extends WayIn implements ChemicalStore {
        final ForeignInventories.Flasks tanks;

        WayInWithTanks(StandInSystem system, ForeignInventories.Flasks tanks) {
            super(system);
            this.tanks = tanks;
        }

        @Override
        public int tanks() {
            return tanks.tanks();
        }

        @Override
        public @Nullable ResourceLocation chemicalIn(int tank) {
            return tanks.chemicalIn(tank);
        }

        @Override
        public long amountIn(int tank) {
            return tanks.amountIn(tank);
        }

        @Override
        public long insert(ResourceLocation chemical, long amount, boolean simulate) {
            return tanks.insert(chemical, amount, simulate);
        }

        @Override
        public long extract(ResourceLocation chemical, long amount, boolean simulate) {
            return tanks.extract(chemical, amount, simulate);
        }
    }
}
