package dev.symo.actualgenerators.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;

/**
 * A machine whose work takes from one set of slots and puts into another: what its own transfer
 * pass sees of the two, and that both fall out with the block. The slots themselves, what goes
 * into them and what is in work between them are the machine's own.
 */
public abstract class InOutMachineBlockEntity extends MachineBlockEntity {
    protected InOutMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, LongSupplier baseCapacity,
                                      IntSupplier baseTransferRate, SideConfig defaultSides) {
        super(type, pos, state, baseCapacity, baseTransferRate, defaultSides);
    }

    /** What the work takes from. */
    public abstract ItemStackHandler inputHandler();

    /** Where the work puts what it made; the sided view is what keeps things from being put in from outside. */
    public abstract ItemStackHandler outputHandler();

    @Override
    protected @Nullable IItemHandler autoInputHandler() {
        return inputHandler();
    }

    @Override
    protected @Nullable IItemHandler autoOutputHandler() {
        return outputHandler();
    }

    @Override
    protected void takeContents(Consumer<ItemStack> to) {
        super.takeContents(to);
        takeAll(inputHandler(), to);
        takeAll(outputHandler(), to);
    }
}
