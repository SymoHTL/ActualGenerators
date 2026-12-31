package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.WornCurios;
import dev.symo.actualgenerators.logistics.ChemicalStore;
import dev.symo.actualgenerators.logistics.Chemicals;
import dev.symo.actualgenerators.logistics.ForeignMachines;
import dev.symo.actualgenerators.logistics.SystemStores;
import dev.symo.actualgenerators.logistics.WholePush;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.EntityCapability;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.gametest.GameTestHooks;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Inventories that behave the way other mods' do and vanilla's never does, so the pads meet them
 * on the test server with no other mod in the room: a drawer's one deep slot, a store that takes
 * an insert on any slot into the whole of itself, a machine's output face that gives and takes
 * nothing back, a block with several tanks, a cell of FE, a block that breaks its promise.
 *
 * <p>They stand behind a lodestone, which has no capability of its own. The providers exist only
 * where gametests are enabled and answer only for a position a test installed something at, so
 * a lodestone anywhere else is still a lodestone.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class ForeignInventories {
    static final Block STAND_IN = Blocks.LODESTONE;
    private static final Map<GlobalPos, Object> INSTALLED = new ConcurrentHashMap<>();
    /** What a test player wears where Curios is not there. */
    private static final Map<Player, IItemHandler> WORN = Collections.synchronizedMap(new WeakHashMap<>());

    private ForeignInventories() {
    }

    @SubscribeEvent
    public static void register(RegisterCapabilitiesEvent event) {
        if (!GameTestHooks.isGametestEnabled()) {
            return;
        }
        event.registerBlock(Capabilities.ItemHandler.BLOCK,
                (level, pos, state, blockEntity, side) -> installed(level, pos, IItemHandler.class), STAND_IN);
        event.registerBlock(Capabilities.FluidHandler.BLOCK,
                (level, pos, state, blockEntity, side) -> installed(level, pos, IFluidHandler.class), STAND_IN);
        event.registerBlock(Capabilities.EnergyStorage.BLOCK,
                (level, pos, state, blockEntity, side) -> installed(level, pos, IEnergyStorage.class), STAND_IN);
        event.registerItem(Capabilities.FluidHandler.ITEM,
                (stack, context) -> Flask.isOne(stack) ? new Flask(stack) : null, STAND_IN);
        event.registerItem(Capabilities.EnergyStorage.ITEM, (stack, context) -> Cell.isOne(stack) ? new Cell(stack) : null, STAND_IN);
        event.registerEntity(WornCurios.WORN, EntityType.PLAYER, (player, context) -> WORN.get(player));
        Chemicals.ask(new StandInChemicals());
        SystemStores.ask((level, pos, side) -> () -> installed(level, pos, StandInSystem.WayIn.class));
        WholePush.ask(new ForeignMachines() {
            @Override
            public @Nullable BlockPos structureOf(Level level, BlockPos port) {
                Vat vat = vatAt(level, port);
                return vat == null ? null : vat.structure;
            }

            @Override
            public boolean isPort(Level level, BlockPos pos) {
                Vat vat = vatAt(level, pos);
                return vat != null && (vat.structure != null || vat.open);
            }

            @Override
            public boolean fillsFromOutside(Level level, BlockPos pos, int tank) {
                Vat vat = vatAt(level, pos);
                return vat == null || tank < vat.inputs.getTanks();
            }
        });
    }

    /**
     * The slots of Curios on this test player: that mod's own where it is there, else three that take anything. That mod fills a
     * player's slots when the player joins the world, by asking for the player's inventory of curios, and a test player never joins.
     */
    static IItemHandler wears(Player player) {
        if (!WornCurios.isThere()) {
            WORN.computeIfAbsent(player, one -> new ItemStackHandler(3));
        } else {
            EntityCapability.getAll().stream().filter(one -> one.name().equals(ResourceLocation.fromNamespaceAndPath(WornCurios.MOD, "inventory")))
                    .forEach(one -> player.getCapability(one, null));
        }
        IItemHandler worn = player.getCapability(WornCurios.WORN);
        if (worn == null) {
            throw new GameTestAssertException("the rig: Curios gives this player no slots");
        }
        return worn;
    }

    private static @Nullable Vat vatAt(Level level, BlockPos pos) {
        return level.getBlockState(pos).is(STAND_IN) ? installed(level, pos, Vat.class) : null;
    }

    private static <T> @Nullable T installed(Level level, BlockPos pos, Class<T> type) {
        Object found = INSTALLED.get(GlobalPos.of(level.dimension(), pos));
        return type.isInstance(found) ? type.cast(found) : null;
    }

    /** What a test installed at {@code pos}. */
    static <T> T at(GameTestHelper helper, BlockPos pos, Class<T> type) {
        T found = installed(helper.getLevel(), helper.absolutePos(pos), type);
        if (found == null) {
            throw new GameTestAssertException("the rig: no " + type.getSimpleName() + " at " + pos);
        }
        return found;
    }

    /** Stands the stand-in block at {@code pos} with this handler behind every face of it. */
    static <T> T install(GameTestHelper helper, BlockPos pos, T handler) {
        BlockPos absolute = helper.absolutePos(pos);
        INSTALLED.put(GlobalPos.of(helper.getLevel().dimension(), absolute), handler);
        helper.setBlock(pos, STAND_IN);
        helper.getLevel().invalidateCapabilities(absolute);
        return handler;
    }

    /**
     * Puts another handler behind the stand-in the way a block that changes its state does it
     * without telling the capability system: a block update to its neighbours and no
     * {@code invalidateCapabilities}. Dank Storage's dock is one (a dank put in or taken out).
     */
    static <T> T swapQuietly(GameTestHelper helper, BlockPos pos, T handler) {
        BlockPos absolute = helper.absolutePos(pos);
        INSTALLED.put(GlobalPos.of(helper.getLevel().dimension(), absolute), handler);
        helper.getLevel().updateNeighborsAt(absolute, STAND_IN);
        return handler;
    }

    /** The other way round: the block says so to the capability system, and no neighbour gets a block update. */
    static <T> T offer(GameTestHelper helper, BlockPos pos, T handler) {
        BlockPos absolute = helper.absolutePos(pos);
        INSTALLED.put(GlobalPos.of(helper.getLevel().dimension(), absolute), handler);
        helper.getLevel().invalidateCapabilities(absolute);
        return handler;
    }

    /** A battery that stacks, as other mods have them: what one is given, every one of the stack has. */
    static final class Cell extends net.neoforged.neoforge.energy.EnergyStorage {
        private static final String CELL = "ActualGeneratorsCell";
        private final ItemStack stack;

        private Cell(ItemStack stack) {
            super(10_000, 1_000, 1_000, stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(CELL));
            this.stack = stack;
        }

        static ItemStack of(int held, int count) {
            ItemStack stack = new ItemStack(STAND_IN, count);
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(CELL, held));
            return stack;
        }

        static boolean isOne(ItemStack stack) {
            return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(CELL);
        }

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            int moved = super.receiveEnergy(toReceive, simulate);
            if (!simulate) {
                CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(CELL, energy));
            }
            return moved;
        }
    }

    /**
     * A container of lava that moves so much a call and holds sixteen buckets, as Mekanism's Gauge
     * Dropper does with 250 mB; one that moves nothing refuses what it is given, and one that moves
     * less than nothing promises that much and then moves none.
     */
    static final class Flask implements IFluidHandlerItem {
        private static final String CALL = "ActualGeneratorsFlaskCall";
        private static final String HELD = "ActualGeneratorsFlaskHeld";
        private final ItemStack stack;

        private Flask(ItemStack stack) {
            this.stack = stack;
        }

        static ItemStack of(int aCall, int held) {
            ItemStack stack = new ItemStack(STAND_IN);
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
                tag.putInt(CALL, aCall);
                tag.putInt(HELD, held);
            });
            return stack;
        }

        static boolean isOne(ItemStack stack) {
            return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(CALL);
        }

        static int held(ItemStack stack) {
            return read(stack, HELD);
        }

        private static int read(ItemStack stack, String key) {
            return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(key);
        }

        private int move(int wanted, int room, int sign, FluidAction action) {
            int call = read(stack, CALL);
            int moved = Math.min(Math.min(wanted, room), action.execute() ? Math.max(call, 0) : Math.abs(call));
            if (action.execute()) {
                CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(HELD, tag.getInt(HELD) + sign * moved));
            }
            return moved;
        }

        @Override
        public ItemStack getContainer() {
            return stack;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return new FluidStack(Fluids.LAVA, held(stack));
        }

        @Override
        public int getTankCapacity(int tank) {
            return 16_000;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack fluid) {
            return fluid.is(Fluids.LAVA);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return isFluidValid(0, resource) ? move(resource.getAmount(), getTankCapacity(0) - held(stack), 1, action) : 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return isFluidValid(0, resource) ? drain(resource.getAmount(), action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            int moved = move(maxDrain, held(stack), -1, action);
            return moved == 0 ? FluidStack.EMPTY : new FluidStack(Fluids.LAVA, moved);
        }
    }

    /**
     * Slots that hold far more than a stack, as a drawer, a bin or a stack-upgraded chest does.
     * With {@code stackAtATime} an extract call gives one stack at most, the vanilla-shaped kind
     * ({@code ItemStackHandler}, and our own machine slots); without it a call gives whatever was
     * asked for as one oversized stack (Functional Storage, Mekanism's bins).
     */
    static final class DeepSlots implements IItemHandler {
        private final ItemStack[] kinds;
        private final long[] counts;
        private final long capacity;
        private final boolean stackAtATime;
        /** A machine's output face: it gives, and takes nothing back. */
        boolean givesOnly;
        /** Slots that show what is in them and give none of it: a machine's own input behind its output face. */
        java.util.Set<Integer> onlyShown = java.util.Set.of();
        /** Says yes to a simulated insert and no to the real one. */
        boolean breaksItsPromise;
        /** Takes nothing of an offer of fewer or of more than these. */
        int takesAtLeast = 1;
        int takesAtMost = Integer.MAX_VALUE;
        /** How many more it takes, over all its slots. */
        long room = Long.MAX_VALUE;
        /** Run whenever something is offered to it, before it answers: where that lies at this moment. */
        Runnable whenOffered = () -> {
        };
        /** How often a slot of it was offered something, simulated or not. */
        int asked;
        /** How often a slot of it was looked at. */
        int looked;

        DeepSlots(int slots, long capacity, boolean stackAtATime) {
            this.kinds = new ItemStack[slots];
            java.util.Arrays.fill(kinds, ItemStack.EMPTY);
            this.counts = new long[slots];
            this.capacity = capacity;
            this.stackAtATime = stackAtATime;
        }

        DeepSlots with(int slot, ItemStack kind, long count) {
            kinds[slot] = kind.copyWithCount(1);
            counts[slot] = count;
            return this;
        }

        long total() {
            long total = 0;
            for (long count : counts) {
                total += count;
            }
            return total;
        }

        @Override
        public int getSlots() {
            return kinds.length;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            looked++;
            return counts[slot] <= 0
                    ? ItemStack.EMPTY
                    : kinds[slot].copyWithCount((int) Math.min(counts[slot], Integer.MAX_VALUE));
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            asked++;
            whenOffered.run();
            if (stack.isEmpty() || givesOnly || stack.getCount() < takesAtLeast || stack.getCount() > takesAtMost) {
                return stack;
            }
            if (counts[slot] > 0 && !ItemStack.isSameItemSameComponents(kinds[slot], stack)) {
                return stack;
            }
            int taken = (int) Math.min(Math.min(capacity - counts[slot], room), stack.getCount());
            if (taken <= 0) {
                return stack;
            }
            if (!simulate) {
                if (breaksItsPromise) {
                    return stack;
                }
                room -= taken;
                kinds[slot] = stack.copyWithCount(1);
                counts[slot] += taken;
            }
            return taken == stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - taken);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (amount <= 0 || counts[slot] <= 0 || onlyShown.contains(slot)) {
                return ItemStack.EMPTY;
            }
            long given = Math.min(amount, counts[slot]);
            if (stackAtATime) {
                given = Math.min(given, kinds[slot].getMaxStackSize());
            }
            ItemStack out = kinds[slot].copyWithCount((int) given);
            if (!simulate) {
                counts[slot] -= given;
            }
            return out;
        }

        @Override
        public int getSlotLimit(int slot) {
            return (int) Math.min(capacity, Integer.MAX_VALUE);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return !givesOnly;
        }
    }

    /**
     * A store that takes an insert on ANY slot into the whole of itself, as a drawer controller's
     * handler or a Sophisticated chest's does: asked one slot at a time, every slot in turn has
     * room for the same last ten items.
     */
    static final class Pooled implements IItemHandler {
        private final int slots;
        private final int capacity;
        private ItemStack kind = ItemStack.EMPTY;
        private int count;

        Pooled(int slots, int capacity) {
            this.slots = slots;
            this.capacity = capacity;
        }

        int count() {
            return count;
        }

        @Override
        public int getSlots() {
            return slots;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return slot == 0 && count > 0 ? kind.copyWithCount(count) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty() || count > 0 && !ItemStack.isSameItemSameComponents(kind, stack)) {
                return stack;
            }
            int taken = Math.min(capacity - count, stack.getCount());
            if (taken <= 0) {
                return stack;
            }
            if (!simulate) {
                kind = stack.copyWithCount(1);
                count += taken;
            }
            return taken == stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - taken);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot != 0 || amount <= 0 || count <= 0) {
                return ItemStack.EMPTY;
            }
            int given = Math.min(Math.min(amount, count), kind.getMaxStackSize());
            ItemStack out = kind.copyWithCount(given);
            if (!simulate) {
                count -= given;
            }
            return out;
        }

        @Override
        public int getSlotLimit(int slot) {
            return capacity;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return true;
        }
    }

    /** A store of FE that moves no more than its rate in one call, as a cell or a machine's buffer does. */
    static final class Battery implements IEnergyStorage {
        private final long capacity;
        private final int rate;
        private long stored;

        Battery(long capacity, long stored, int rate) {
            this.capacity = capacity;
            this.stored = stored;
            this.rate = rate;
        }

        long stored() {
            return stored;
        }

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            int taken = (int) Math.min(Math.min(capacity - stored, toReceive), rate);
            if (taken <= 0) {
                return 0;
            }
            if (!simulate) {
                stored += taken;
            }
            return taken;
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            int given = (int) Math.min(Math.min(stored, toExtract), rate);
            if (given <= 0) {
                return 0;
            }
            if (!simulate) {
                stored -= given;
            }
            return given;
        }

        @Override
        public int getEnergyStored() {
            return (int) Math.min(stored, Integer.MAX_VALUE);
        }

        @Override
        public int getMaxEnergyStored() {
            return (int) Math.min(capacity, Integer.MAX_VALUE);
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }

    /**
     * A store that takes, or gives, no more than {@code perTick} FE in one game tick however often
     * it is called: a cable network, whose buffer its own mod empties once a tick. Mekanism's
     * universal cable takes its tier's rate on the first call of a tick and nothing after it, and
     * a Surge Bank that called it ten times every tenth tick filled a cube at 330 of the cable's
     * 3,200 FE/t ({@code CompatTests}, 2026-12-12). It holds plenty, and room for plenty.
     */
    static final class Cable implements IEnergyStorage {
        private final LongSupplier clock;
        final int perTick;
        private long tick = Long.MIN_VALUE;
        private int left;
        /** What went in and what came out, over the store's life. */
        long received;
        long given;

        Cable(LongSupplier clock, int perTick) {
            this.clock = clock;
            this.perTick = perTick;
        }

        private int left() {
            long now = clock.getAsLong();
            if (now != tick) {
                tick = now;
                left = perTick;
            }
            return left;
        }

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            int taken = Math.min(Math.max(toReceive, 0), left());
            if (!simulate) {
                left -= taken;
                received += taken;
            }
            return taken;
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            int out = Math.min(Math.max(toExtract, 0), left());
            if (!simulate) {
                left -= out;
                given += out;
            }
            return out;
        }

        @Override
        public int getEnergyStored() {
            return Integer.MAX_VALUE / 2;
        }

        @Override
        public int getMaxEnergyStored() {
            return Integer.MAX_VALUE;
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }

    /**
     * The same for items: a conveyor that takes, or hands out, no more than {@code perTick} items
     * in one game tick however often it is called, one slot, the next items it carries showing in
     * it. What it hands out is {@code gives}; what it takes is counted and gone.
     */
    static final class Belt implements IItemHandler {
        private final LongSupplier clock;
        final int perTick;
        private final ItemStack gives;
        private long tick = Long.MIN_VALUE;
        private int left;
        long received;
        long given;

        Belt(LongSupplier clock, int perTick, ItemStack gives) {
            this.clock = clock;
            this.perTick = perTick;
            this.gives = gives.copyWithCount(1);
        }

        private int left() {
            long now = clock.getAsLong();
            if (now != tick) {
                tick = now;
                left = perTick;
            }
            return left;
        }

        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return gives.isEmpty() ? ItemStack.EMPTY : gives.copyWithCount(Math.min(left(), gives.getMaxStackSize()));
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            int taken = Math.min(stack.getCount(), left());
            if (!simulate) {
                left -= taken;
                received += taken;
            }
            return stack.copyWithCount(stack.getCount() - taken);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (gives.isEmpty()) {
                return ItemStack.EMPTY;
            }
            int out = Math.min(Math.min(Math.max(amount, 0), left()), gives.getMaxStackSize());
            if (!simulate) {
                left -= out;
                given += out;
            }
            return gives.copyWithCount(out);
        }

        @Override
        public int getSlotLimit(int slot) {
            return Integer.MAX_VALUE;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return true;
        }
    }

    /**
     * The same for fluids: a pipe network that takes, or gives, no more than {@code perTick} mB in
     * one game tick however often it is called. What it gives is {@code gives}.
     */
    static final class Pipe implements IFluidHandler {
        private final LongSupplier clock;
        final int perTick;
        private final FluidStack gives;
        private long tick = Long.MIN_VALUE;
        private int left;
        long received;
        long given;

        Pipe(LongSupplier clock, int perTick, FluidStack gives) {
            this.clock = clock;
            this.perTick = perTick;
            this.gives = gives.copyWithAmount(1);
        }

        private int left() {
            long now = clock.getAsLong();
            if (now != tick) {
                tick = now;
                left = perTick;
            }
            return left;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return gives.isEmpty() ? FluidStack.EMPTY : gives.copyWithAmount(left());
        }

        @Override
        public int getTankCapacity(int tank) {
            return Integer.MAX_VALUE;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return true;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            int taken = Math.min(resource.getAmount(), left());
            if (action.execute()) {
                left -= taken;
                received += taken;
            }
            return taken;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (gives.isEmpty() || !FluidStack.isSameFluidSameComponents(resource, gives)) {
                return FluidStack.EMPTY;
            }
            return drain(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (gives.isEmpty()) {
                return FluidStack.EMPTY;
            }
            int out = Math.min(Math.max(maxDrain, 0), left());
            if (action.execute()) {
                left -= out;
                given += out;
            }
            return gives.copyWithAmount(out);
        }
    }

    /**
     * A machine of another mod with item slots and tanks behind every face, or one port of its
     * multiblock. Its last tanks are outputs: empty, valid for every fluid and never filled from
     * outside, as Modern Industrialization's are. The structure is what only that mod knows; the
     * pads hear it through the {@link ForeignMachines} this class answers with.
     */
    static class Vat implements IItemHandler, IFluidHandler {
        final ItemStackHandler slots;
        final Tanks inputs;
        private final int outputs;
        private final @Nullable BlockPos structure;
        private boolean open;

        Vat(int slots, Tanks inputs, int outputs, @Nullable BlockPos structure) {
            this.slots = new ItemStackHandler(slots);
            this.inputs = inputs;
            this.outputs = outputs;
            this.structure = structure;
        }

        /** It is a port of a mod that is known, and its structure does not stand; with no structure and without this nobody knows it. */
        Vat open() {
            open = true;
            return this;
        }

        int count(Item item) {
            int held = 0;
            for (int slot = 0; slot < slots.getSlots(); slot++) {
                held += slots.getStackInSlot(slot).is(item) ? slots.getStackInSlot(slot).getCount() : 0;
            }
            return held;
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
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return slots.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slots.isItemValid(slot, stack);
        }

        @Override
        public int getTanks() {
            return inputs.getTanks() + outputs;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tank < inputs.getTanks() ? inputs.getFluidInTank(tank) : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return inputs.getTankCapacity(0);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return true;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return inputs.fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }

    /** The stand-in chemicals: two acids under one tag and a gas under none. No mod has them. */
    static final ResourceLocation ACID = chemical("acid");
    static final ResourceLocation STRONG_ACID = chemical("strong_acid");
    static final ResourceLocation GAS = chemical("gas");
    static final ResourceLocation ACIDS = chemical("acids");
    /** The item a stand-in chemical is in, for a click on the filter's picture slot: gas. */
    static final Item GAS_BOTTLE = Items.DRAGON_BREATH;

    private static ResourceLocation chemical(String path) {
        return ResourceLocation.fromNamespaceAndPath("actualgenerators_gametest", path);
    }

    /** What a mod with chemicals answers the pads, with no such mod in the room. */
    private static final class StandInChemicals implements Chemicals.Source {
        private static final List<ResourceLocation> ALL = List.of(ACID, STRONG_ACID, GAS);

        @Override
        public Supplier<@Nullable ChemicalStore> behind(ServerLevel level, BlockPos pos, Direction side) {
            return () -> at(level, pos, side);
        }

        @Override
        public @Nullable ChemicalStore at(Level level, BlockPos pos, @Nullable Direction side) {
            return level.getBlockState(pos).is(STAND_IN) ? installed(level, pos, ChemicalStore.class) : null;
        }

        @Override
        public List<ResourceLocation> all() {
            return List.copyOf(ALL);
        }

        @Override
        public boolean knows(ResourceLocation chemical) {
            return ALL.contains(chemical);
        }

        @Override
        public Component name(ResourceLocation chemical) {
            return Component.literal(chemical.getPath());
        }

        @Override
        public Chemicals.Picture picture(ResourceLocation chemical) {
            return new Chemicals.Picture(ResourceLocation.withDefaultNamespace("block/water_still"), 0xFFFFFF);
        }

        @Override
        public List<ResourceLocation> tags(ResourceLocation chemical) {
            return isIn(chemical, ACIDS) ? List.of(ACIDS) : List.of();
        }

        @Override
        public boolean isIn(ResourceLocation chemical, ResourceLocation tag) {
            return members(tag).contains(chemical);
        }

        @Override
        public List<ResourceLocation> members(ResourceLocation tag) {
            return tag.equals(ACIDS) ? List.of(ACID, STRONG_ACID) : List.of();
        }

        @Override
        public @Nullable ResourceLocation inside(ItemStack stack) {
            return stack.is(GAS_BOTTLE) ? GAS : null;
        }

        @Override
        public @Nullable ResourceLocation ofIngredient(Object ingredient) {
            return ingredient instanceof ResourceLocation id && knows(id) ? id : null;
        }
    }

    /**
     * Tanks of chemicals behind one face, as Mekanism's are: a tank a chemical, each with a
     * ceiling, and {@code aCall} the most one call moves either way, whatever is in it.
     */
    static final class Flasks implements ChemicalStore {
        private final @Nullable ResourceLocation[] held;
        private final long[] amounts;
        private final long capacity;
        private final long aCall;

        Flasks(int tanks, long capacity, long aCall) {
            this.held = new ResourceLocation[tanks];
            this.amounts = new long[tanks];
            this.capacity = capacity;
            this.aCall = aCall;
        }

        Flasks(int tanks, long capacity) {
            this(tanks, capacity, Long.MAX_VALUE);
        }

        Flasks with(int tank, ResourceLocation chemical, long amount) {
            held[tank] = chemical;
            amounts[tank] = amount;
            return this;
        }

        long amountOf(ResourceLocation chemical) {
            long found = 0;
            for (int tank = 0; tank < held.length; tank++) {
                found += chemical.equals(held[tank]) ? amounts[tank] : 0;
            }
            return found;
        }

        @Override
        public int tanks() {
            return held.length;
        }

        @Override
        public @Nullable ResourceLocation chemicalIn(int tank) {
            return amounts[tank] <= 0 ? null : held[tank];
        }

        @Override
        public long amountIn(int tank) {
            return amounts[tank];
        }

        @Override
        public boolean isFor(int tank, ResourceLocation chemical) {
            return true;
        }

        @Override
        public boolean takes(int tank, ResourceLocation chemical) {
            return amounts[tank] < capacity && (chemicalIn(tank) == null || chemical.equals(chemicalIn(tank)));
        }

        @Override
        public long insert(ResourceLocation chemical, long amount, boolean simulate) {
            int target = -1;
            for (int tank = held.length - 1; tank >= 0; tank--) {
                if (chemicalIn(tank) == null && target < 0 || chemical.equals(chemicalIn(tank))) {
                    target = tank;
                }
            }
            if (target < 0) {
                return 0;
            }
            long goes = Math.min(Math.min(amount, aCall), capacity - amounts[target]);
            if (goes > 0 && !simulate) {
                held[target] = chemical;
                amounts[target] += goes;
            }
            return Math.max(goes, 0);
        }

        @Override
        public long extract(ResourceLocation chemical, long amount, boolean simulate) {
            long left = Math.min(amount, aCall);
            long out = 0;
            for (int tank = 0; tank < held.length && left > 0; tank++) {
                if (chemical.equals(chemicalIn(tank))) {
                    long goes = Math.min(left, amounts[tank]);
                    if (!simulate) {
                        amounts[tank] -= goes;
                    }
                    left -= goes;
                    out += goes;
                }
            }
            return out;
        }
    }

    /** A block with several tanks behind one face: a plain drain gives the first that holds anything. */
    static final class Tanks implements IFluidHandler {
        private final FluidStack[] tanks;
        private final int capacity;
        /** How much more it takes, over all its tanks. */
        long room = Long.MAX_VALUE;
        /** As {@link DeepSlots#whenOffered}. */
        Runnable whenOffered = () -> {
        };

        Tanks(int capacity, FluidStack... contents) {
            this.capacity = capacity;
            this.tanks = contents;
        }

        long total() {
            long held = 0;
            for (FluidStack tank : tanks) {
                held += tank.getAmount();
            }
            return held;
        }

        int amountOf(Fluid fluid) {
            int held = 0;
            for (FluidStack tank : tanks) {
                if (tank.is(fluid)) {
                    held += tank.getAmount();
                }
            }
            return held;
        }

        @Override
        public int getTanks() {
            return tanks.length;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tanks[tank].copy();
        }

        @Override
        public int getTankCapacity(int tank) {
            return capacity;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return true;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return 0;
            }
            whenOffered.run();
            int target = -1;
            for (int tank = 0; tank < tanks.length && target < 0; tank++) {
                if (FluidStack.isSameFluidSameComponents(tanks[tank], resource)) {
                    target = tank;
                }
            }
            for (int tank = 0; tank < tanks.length && target < 0; tank++) {
                if (tanks[tank].isEmpty()) {
                    target = tank;
                }
            }
            if (target < 0) {
                return 0;
            }
            int filled = (int) Math.min(room, Math.min(capacity - tanks[target].getAmount(), resource.getAmount()));
            if (filled > 0 && action.execute()) {
                room -= filled;
                tanks[target] = resource.copyWithAmount(tanks[target].getAmount() + filled);
            }
            return Math.max(filled, 0);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            for (int tank = 0; tank < tanks.length; tank++) {
                if (!tanks[tank].isEmpty() && FluidStack.isSameFluidSameComponents(tanks[tank], resource)) {
                    return drain(tank, resource.getAmount(), action);
                }
            }
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            for (int tank = 0; tank < tanks.length; tank++) {
                if (!tanks[tank].isEmpty()) {
                    return drain(tank, maxDrain, action);
                }
            }
            return FluidStack.EMPTY;
        }

        private FluidStack drain(int tank, int amount, FluidAction action) {
            int given = Math.min(amount, tanks[tank].getAmount());
            if (given <= 0) {
                return FluidStack.EMPTY;
            }
            FluidStack out = tanks[tank].copyWithAmount(given);
            if (action.execute()) {
                tanks[tank] = tanks[tank].copyWithAmount(tanks[tank].getAmount() - given);
            }
            return out;
        }
    }
}
