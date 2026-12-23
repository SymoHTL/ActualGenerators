package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.multiblock.HatchIntake;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.machine.multiblock.StoreItems;
import dev.symo.actualgenerators.menu.DepotMenu;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * A room of Crates as one inventory ({@link DepotStock}). The items are the Crates' and stay in
 * them whatever happens to the walls; the controller counts them and holds nothing.
 */
public class DepotBlockEntity extends StoreBlockEntity {
    private final DepotStock stock = new DepotStock(this::eachCrate, this::getLevel, this::stockChanged);
    /** Goes up with every change: what a window compares to know that its list is old. */
    @dev.symo.actualgenerators.machine.NotSaved("a counter for open windows: starts again with the world")
    private int changes;

    public DepotBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DEPOT.get(), pos, state, () -> 0L,
                () -> ServerConfig.valueOr(ServerConfig.DEPOT_MAX_SIZE, 9));
    }

    @Override
    public Block shellCasing() {
        return ModBlocks.POLYMER_DECKING.get();
    }

    @Override
    protected List<Block> interiorBlocks() {
        return List.of(ModBlocks.CRATE.get());
    }

    @Override
    protected HatchKind keeps() {
        return HatchKind.ITEM;
    }

    // ------------------------------------------------------------------ the crates

    public DepotStock stock() {
        return stock;
    }

    public int changes() {
        return changes;
    }

    private void stockChanged() {
        changes++;
    }

    private void eachCrate(Consumer<CrateBlockEntity> to) {
        if (level == null) {
            return;
        }
        for (BlockPos pos : inside()) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof CrateBlockEntity crate) {
                to.accept(crate);
            }
        }
    }

    @Override
    protected void onStructureValidated(ServerLevel level) {
        // First: what lies in a hatch goes into the Crates that stand there now.
        stock.forget();
        super.onStructureValidated(level);
    }

    @Override
    public int report(HatchSignal mode) {
        return mode == HatchSignal.ITEMS ? level(stock.fillPermille(), 1000) : super.report(mode);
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
    public StoreItems doorItems() {
        return stock;
    }

    /** Anything: which of it comes in is the hatch's own Filter's to say. */
    @Override
    protected HatchIntake buildIntake(ServerLevel level) {
        return HatchIntake.anyOf(stack -> true);
    }

    @Override
    public @Nullable IItemHandler itemsForSide(@Nullable Direction side) {
        return isDoor(side) ? stock : null;
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new DepotMenu(containerId, playerInventory, this);
    }
}
