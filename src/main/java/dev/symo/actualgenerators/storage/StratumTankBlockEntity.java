package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.menu.StratumTankMenu;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.stats.Book;
import dev.symo.actualgenerators.stats.Ledger;
import dev.symo.actualgenerators.stats.Subject;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/**
 * One tank for up to eight fluids, 256 buckets for every block inside, and the more of those the
 * denser: every 50 double it ({@link #together}). They lie in layers behind
 * the glass, the heaviest lowest, and every door reaches every one of them ({@link LayeredTank}).
 *
 * <p>The fluids are the controller's: they stay in it when a wall falls, and leave on its item.
 * The layers are drawn on the client, which hears of a change at most every {@link #SHOW_EVERY}
 * ticks, and not at all while no wall has glass in it.
 */
public class StratumTankBlockEntity extends StoreBlockEntity {
    private static final String KEY_FLUIDS = "Fluids";
    private static final int MB_PER_BUCKET = 1000;
    private static final long MOST_BUCKETS = Long.MAX_VALUE / MB_PER_BUCKET;
    /** The least time between two packets about the layers. */
    private static final int SHOW_EVERY = 10;

    private final LayeredTank tank = new LayeredTank(this::tankCapacity,
            () -> ServerConfig.valueOr(ServerConfig.TANK_FLUIDS, 8), this::fluidsChanged, this::moved);

    /** The lines the last fluid in and the last one out were written on. */
    @NotSaved("statistics are never saved")
    private @Nullable Book.Line<FluidStack> lastIn;
    @NotSaved("statistics are never saved")
    private @Nullable Book.Line<FluidStack> lastOut;
    @NotSaved("statistics are never saved")
    private @Nullable Book.Line<FluidStack> lastVoided;

    @NotSaved("looked at again by the first validation after a load")
    private boolean hasGlass;
    @NotSaved("whether a change waits to be sent: a load sends everything")
    private boolean unshown;
    @NotSaved("game time of the last packet: a load sends everything")
    private long shownAt;

    public StratumTankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STRATUM_TANK.get(), pos, state, () -> 0L,
                () -> ServerConfig.valueOr(ServerConfig.TANK_MAX_SIZE, 9));
        tank.isOverOnce(this::isRemoved);
        tank.destroys(this::surplus, this::voided);
    }

    @Override
    public Block shellCasing() {
        return ModBlocks.MACHINE_CASING.get();
    }

    @Override
    protected HatchKind keeps() {
        return HatchKind.FLUID;
    }

    @Override
    public boolean acceptsAddOn(StoreAddOn kind) {
        return kind == StoreAddOn.VOID;
    }

    /** What one block inside adds to it. */
    @Override
    public long startsToKeep() {
        return (long) ServerConfig.valueOr(ServerConfig.TANK_BUCKETS_PER_BLOCK, 256) * MB_PER_BUCKET;
    }

    // ------------------------------------------------------------------ the fluids

    public LayeredTank tank() {
        return tank;
    }

    /** Millibuckets, all fluids together; nothing while no walls stand round them. */
    public long tankCapacity() {
        return isFormed() ? capacityOf(interiorVolume(), ring()) : 0;
    }

    /** Millibuckets a tank with this many blocks inside and that ring holds: whole buckets, up to what a long counts. */
    public static long capacityOf(int blocksInside, @Nullable StorageRing ring) {
        double alone = (double) blocksInside * ServerConfig.valueOr(ServerConfig.TANK_BUCKETS_PER_BLOCK, 256);
        return dense(alone, together(blocksInside) * StorageRing.factorOf(ring), MOST_BUCKETS) * MB_PER_BUCKET;
    }

    /** Whether that is as much as there is a number for. */
    public static boolean isBeyondCounting(long millibuckets) {
        return millibuckets / MB_PER_BUCKET >= MOST_BUCKETS;
    }

    @Override
    public List<Room> roomFor(int inside, @Nullable StorageRing ring) {
        long capacity = capacityOf(inside, ring);
        long buckets = capacity / MB_PER_BUCKET;
        ItemStack bucket = new ItemStack(Items.BUCKET);
        return List.of(isBeyondCounting(capacity)
                ? new Room(bucket, StorageRing.tooMuch(), Component.translatable("gui.actualgenerators.stratum_tank.would_hold.too_much", StorageRing.tooMuch()))
                : new Room(bucket, Component.translatable("jei.actualgenerators.calculator.buckets", Numbers.scaled(buckets)),
                        Component.translatable("gui.actualgenerators.stratum_tank.would_hold",
                                buckets < 1_000_000 ? Numbers.grouped(buckets) : Numbers.scaled(buckets))));
    }

    /** So much of a fluid went in, or with less than nought out. */
    private void moved(FluidStack fluid, int amount) {
        Ledger ledger = counting().open(this);
        if (ledger == null) {
            return;
        }
        if (amount > 0) {
            lastIn = ledger.book(Subject.FLUIDS_IN).add(lastIn, fluid, -1, amount);
        } else {
            lastOut = ledger.book(Subject.FLUIDS_OUT).add(lastOut, fluid, -1, -(long) amount);
        }
        ledger.holds(held());
    }

    /** So much of a fluid came in and was destroyed. */
    private void voided(FluidStack fluid, int amount) {
        Ledger ledger = counting().open(this);
        if (ledger != null) {
            lastVoided = ledger.book(Subject.FLUIDS_VOIDED).add(lastVoided, fluid, -1, amount);
        }
    }

    @Override
    public TransferKind counts() {
        return TransferKind.FLUID;
    }

    @Override
    public long held() {
        return tank.stored();
    }

    private void fluidsChanged() {
        setChanged();
        if (level == null || level.isClientSide || !hasGlass) {
            return;
        }
        if (level.getGameTime() - shownAt >= SHOW_EVERY) {
            show();
        } else {
            unshown = true;
        }
    }

    private void show() {
        unshown = false;
        shownAt = level == null ? 0 : level.getGameTime();
        syncToClients();
    }

    /** Sends a change that came too soon after the last one: the chassis comes by once an idle interval. */
    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        if (unshown) {
            show();
        }
        return super.tickWork(level, pos, state);
    }

    @Override
    protected void onStructureValidated(ServerLevel level) {
        super.onStructureValidated(level);
        Structure box = structure();
        boolean glass = false;
        if (box != null) {
            for (BlockPos pos : BlockPos.betweenClosed(box.min().above(), box.max().below())) {
                if (Structure.onSurface(box.min(), box.max(), pos) && level.getBlockState(pos).is(ModBlocks.FLUX_GLASS.get())) {
                    glass = true;
                    break;
                }
            }
        }
        if (glass && !hasGlass) {
            unshown = true;
        }
        hasGlass = glass;
    }

    /** The tank's fill is what a hatch reports as its contents. */
    @Override
    public int report(HatchSignal mode) {
        return mode == HatchSignal.ITEMS ? level(tank.stored(), tank.capacity()) : super.report(mode);
    }

    // ------------------------------------------------------------------ doors

    @Override
    public @Nullable IEnergyStorage hatchEnergy() {
        return null;
    }

    @Override
    public @Nullable IEnergyStorage energyForSide(@Nullable Direction side) {
        return null;
    }

    @Override
    public LayeredTank doorFluids() {
        return tank;
    }

    @Override
    public @Nullable IFluidHandler fluidsForSide(@Nullable Direction side) {
        return isDoor(side) ? tank : null;
    }

    // ------------------------------------------------------------------ window, item, save

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new StratumTankMenu(containerId, playerInventory, this);
    }

    /** The fluids leave on the controller's own item. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!tank.layers().isEmpty()) {
            components.set(ModDataComponents.FLUID_LAYERS.get(), List.copyOf(tank.layers()));
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        List<FluidLayer> held = FluidLayer.onItem(input.get(ModDataComponents.FLUID_LAYERS.get()), input.get(ModDataComponents.FLUIDS.get()));
        if (!held.isEmpty()) {
            tank.set(held);
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove(KEY_FLUIDS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(KEY_FLUIDS, tank.save(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tank.load(tag.getList(KEY_FLUIDS, Tag.TAG_COMPOUND), registries);
    }
}
