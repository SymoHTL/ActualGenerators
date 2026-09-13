package dev.symo.actualgenerators.machine.multiblock;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.symo.actualgenerators.machine.MachineTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/**
 * A casing with a way through it.
 *
 * <p>A multiblock's controller has no faces of its own: everything that goes in or out goes
 * through a hatch somewhere in the shell. An item hatch holds the slots and a fluid hatch the
 * tank the controller works out of; an energy hatch hands out the controller's buffer, resolved
 * on every call, so an unformed structure or an unloaded controller answers with an empty
 * storage and nothing has to be invalidated.
 *
 * <p>A hatch has a front, the way every machine has: the side facing the player who placed it.
 * Its six faces are set up in the machine side panel every other machine has, relative to that
 * front, and faces that look into the structure are greyed out there. Using an item, energy or
 * fluid hatch opens the hatch's own window, with its slots or tank, the controller's name (a
 * click opens the controller's window) and that panel beside it. A redstone hatch opens a window
 * of its own: what it reports ({@link HatchSignal}).
 */
public class HatchBlock extends BaseEntityBlock {
    /** The side facing the player who placed it; the side panel's faces are relative to it. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    private final HatchKind kind;
    /** Which way it goes; an input hatch's open faces let things in, an output hatch's out. */
    private final HatchDirection direction;
    /** The grade of the hatch: its slots, its tank or what it lends the buffer, by {@code ServerConfig}'s per-tier lists. */
    private final MachineTier tier;
    private final MapCodec<HatchBlock> codec;

    /** The redstone hatch: no direction to speak of, no grade. */
    public HatchBlock(HatchKind kind, Properties properties) {
        this(kind, HatchDirection.INPUT, MachineTier.NONE, properties);
    }

    /**
     * A hatch of a direction and a grade: the door goes one way, and a graded one holds more
     * slots, a bigger tank or lends a bigger buffer -- Modular Machinery's ladder, on Symo's ask
     * (2026-09-09).
     */
    public HatchBlock(HatchKind kind, HatchDirection direction, MachineTier tier, Properties properties) {
        super(properties);
        this.kind = kind;
        this.direction = direction;
        this.tier = tier;
        this.codec = RecordCodecBuilder.mapCodec(instance ->
                instance.group(propertiesCodec()).apply(instance, props -> new HatchBlock(kind, direction, tier, props)));
        registerDefaultState(getStateDefinition().any()
                .setValue(FACING, Direction.NORTH)
                .setValue(MultiblockCasingBlock.FORMED, false));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    public HatchKind kind() {
        return kind;
    }

    public MachineTier tier() {
        return tier;
    }

    public HatchDirection direction() {
        return direction;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return codec;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MultiblockCasingBlock.FORMED);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HatchBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /** A container in hand on a fluid hatch fills or empties its tank before any window opens, a machine's way. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack,
                                              BlockState state,
                                              Level level,
                                              BlockPos pos,
                                              Player player,
                                              InteractionHand hand,
                                              BlockHitResult hit) {
        if (stack.getCapability(Capabilities.FluidHandler.ITEM) != null
                && level.getBlockEntity(pos) instanceof HatchBlockEntity hatch) {
            IFluidHandler tank = hatch.fluidsForSide(null);
            if (tank != null) {
                if (level.isClientSide) {
                    return ItemInteractionResult.SUCCESS;
                }
                if (FluidUtil.interactWithFluidHandler(player, hand, tank)) {
                    return ItemInteractionResult.CONSUME;
                }
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** The hatch's own window: its slots, tank or bar, the controller's line, the side panel. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state,
                                               Level level,
                                               BlockPos pos,
                                               Player player,
                                               BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof HatchBlockEntity hatch) || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        serverPlayer.openMenu(hatch, buffer -> buffer.writeBlockPos(pos));
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) {
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof HatchBlockEntity hatch) {
                hatch.setPowered(level.hasNeighborSignal(pos));
            }
            MultiblockControllerBlockEntity.shellChanged(level, pos);
        }
    }

    /** A broken hatch spills its slots, like any machine; a formed-state flip keeps the entity and drops nothing. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!newState.is(this)) {
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof HatchBlockEntity hatch) {
                hatch.dropContents(level, pos);
            }
            super.onRemove(state, level, pos, newState, movedByPiston);
            MultiblockControllerBlockEntity.shellChanged(level, pos);
            return;
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    // ------------------------------------------------------------------ redstone

    @Override
    protected boolean isSignalSource(BlockState state) {
        return kind == HatchKind.REDSTONE;
    }

    /** A reporting hatch gives its level off on every side, the way a lever powers what it touches. */
    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return kind == HatchKind.REDSTONE && level.getBlockEntity(pos) instanceof HatchBlockEntity hatch
                ? hatch.emitted()
                : 0;
    }

    /**
     * A control hatch hands the signal reaching it to the controller, the tick it changes; every
     * other hatch reads it for its own redstone mode, the way a machine does.
     */
    @Override
    protected void neighborChanged(BlockState state,
                                   Level level,
                                   BlockPos pos,
                                   Block neighbourBlock,
                                   BlockPos neighbourPos,
                                   boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbourBlock, neighbourPos, movedByPiston);
        MultiblockControllerBlockEntity.besideShellChanged(level, neighbourPos);
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof HatchBlockEntity hatch)) {
            return;
        }
        if (kind == HatchKind.REDSTONE) {
            if (hatch.mode() == HatchSignal.CONTROL) {
                MultiblockControllerBlockEntity controller = hatch.controller();
                if (controller != null) {
                    controller.onNeighbourChanged(controller.readPower());
                }
            }
            return;
        }
        hatch.onNeighbourChanged(level.hasNeighborSignal(pos));
    }
}
