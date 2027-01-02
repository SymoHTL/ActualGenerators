package dev.symo.actualgenerators.hole;

import com.mojang.serialization.MapCodec;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Properties;

/** The front of a Containment Cell, and the whole of it to a Wrench: an empty cell comes off as the one item it was. */
public class ContainmentCellBlock extends MultiblockControllerBlock implements CellPart {
    public static final MapCodec<ContainmentCellBlock> CODEC = simpleCodec(ContainmentCellBlock::new);

    public ContainmentCellBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends MachineBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ContainmentCellBlockEntity(pos, state);
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    /** On the front it stands where the other sides have a redstone hatch, and gives the same signal. */
    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof ContainmentCellBlockEntity cell ? cell.emitted() : 0;
    }

    /** The word to the blocks around that it could not give: some of them were in a chunk that was away. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        LiveChunks.tellAroundNowOrLater(level, pos, this);
    }

    /** It heeds no signal, works nothing off and is as good at it as it ever is. */
    @Override
    public boolean says(HatchSignal mode) {
        return switch (mode) {
            case FORMED, WORKING, ENERGY, SIZE -> true;
            case CONTROL, ITEMS, EFFICIENCY -> false;
        };
    }

    /** With a hole in it that would let the hole loose, which nobody means by a click with a Wrench. */
    @Override
    public void takeDown(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
        if (level.getBlockEntity(pos) instanceof ContainmentCellBlockEntity cell && cell.holdsOne()) {
            player.displayClientMessage(Component.translatable("message.actualgenerators.containment_cell.not_empty"), true);
            return;
        }
        super.takeDown(level, pos, state, player);
    }
}
