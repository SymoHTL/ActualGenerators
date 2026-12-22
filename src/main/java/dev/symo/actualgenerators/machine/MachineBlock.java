package dev.symo.actualgenerators.machine;

import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import dev.symo.actualgenerators.registry.ModDataComponents;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper;
import org.jetbrains.annotations.Nullable;

/**
 * The block half of the machine chassis: facing, ticking, redstone notification and dropping
 * a machine's contents when it is broken.
 */
public abstract class MachineBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    protected MachineBlock(Properties properties) {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level,
                                                                           BlockState state,
                                                                           BlockEntityType<T> type) {
        // Machines only tick on the server; clients read synced state instead.
        return level.isClientSide ? null : (tickLevel, pos, tickState, blockEntity) -> {
            if (blockEntity instanceof MachineBlockEntity machine
                    && tickLevel instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                machine.serverTick(serverLevel, pos, tickState);
            }
        };
    }

    /**
     * A bucket or any other fluid container used on a machine with a tank fills or empties it
     * before the window opens; on everything else, and when nothing could move, the click falls
     * through to the window. The tank's own faces decide which way fluid may go.
     */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack,
                                              BlockState state,
                                              Level level,
                                              BlockPos pos,
                                              Player player,
                                              InteractionHand hand,
                                              BlockHitResult hit) {
        if (stack.getCapability(Capabilities.FluidHandler.ITEM) != null
                && level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            IFluidHandler tank = machine.fluidsForSide(null);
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

    /**
     * Opens the machine's screen. Every machine that provides a menu gets this for free; the
     * position rides along in the buffer so the client can find the block entity again.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state,
                                               Level level,
                                               BlockPos pos,
                                               Player player,
                                               BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof MenuProvider provider && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(provider, buffer -> buffer.writeBlockPos(pos));
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            machine.setPowered(machine.readPower());
        }
    }

    @Override
    protected void neighborChanged(BlockState state,
                                   Level level,
                                   BlockPos pos,
                                   Block neighbourBlock,
                                   BlockPos neighbourPos,
                                   boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbourBlock, neighbourPos, movedByPiston);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            // Event driven rather than polled: redstone state is only read when something changes.
            machine.onNeighbourChanged(machine.readPower());
        }
    }

    /**
     * The block's own item carries the fluid the machine could not hand to anything else
     * ({@link MachineBlockEntity#fluidsLeavingWithTheBlock}). A drop roll that leaves the block
     * itself out (an explosion) loses that fluid with the block. Gate
     * {@code ChemicalPlantTests.aLotsFluidsWithNowhereToGoLeaveOnTheController}.
     */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = super.getDrops(state, params);
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof MachineBlockEntity machine) {
            List<FluidStack> leaving = machine.fluidsLeavingWithTheBlock();
            if (!leaving.isEmpty()) {
                for (ItemStack drop : drops) {
                    if (drop.is(asItem())) {
                        drop.set(ModDataComponents.FLUIDS.get(), leaving.stream().map(SimpleFluidContent::copyOf).toList());
                        break;
                    }
                }
            }
        }
        return drops;
    }

    /**
     * A wrench's plain click: the front goes one step round, unless a standing multiblock hangs on
     * it, asking the claim as that player the way a block set there does. Gate
     * {@code WrenchOnMachinesTests}.
     */
    public void turn(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
        if (!(level.getBlockEntity(pos) instanceof MachineBlockEntity machine)) {
            return;
        }
        if (!machine.mayTurn()) {
            player.displayClientMessage(Component.translatable("message.actualgenerators.wrench.standing"), true);
            return;
        }
        BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, pos);
        level.setBlock(pos, state.setValue(FACING, state.getValue(FACING).getClockWise()), UPDATE_ALL);
        boolean refused = EventHooks.onBlockPlace(player, before, Direction.UP);
        if (refused) {
            level.setBlock(pos, state, UPDATE_ALL);
        }
        machine.turned();
        if (refused) {
            player.displayClientMessage(Component.translatable("message.actualgenerators.wrench.refused"), true);
            return;
        }
        level.playSound(null, pos, state.getSoundType(level, pos, player).getPlaceSound(), SoundSource.BLOCKS, 0.5F, 1.2F);
    }

    /**
     * A wrench's crouched click: the block comes off as a pickaxe takes it, asking the claim as
     * that player, and the block and everything it held go into the player's inventory; what has
     * no room there falls where the block stood. A creative player gets what it held and no
     * block, as with a pickaxe. Gate {@code WrenchOnMachinesTests}.
     */
    public void takeDown(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
        if (CommonHooks.fireBlockBreak(level, player.gameMode.getGameModeForPlayer(), player, pos, state).isCanceled()) {
            player.displayClientMessage(Component.translatable("message.actualgenerators.wrench.refused"), true);
            return;
        }
        BlockEntity machine = level.getBlockEntity(pos);
        List<ItemStack> held = MachineBlockEntity.takeOut(level, pos);
        // The block's own item last: a plant's hatches take its fluids as it goes, and the item
        // carries only what they had no room for.
        List<ItemStack> handed = new ArrayList<>();
        if (!player.isCreative()) {
            handed.addAll(getDrops(state, level, pos, machine, player, player.getMainHandItem()));
        }
        handed.addAll(held);
        level.levelEvent(null, LevelEvent.PARTICLES_DESTROY_BLOCK, pos, getId(state));
        level.gameEvent(GameEvent.BLOCK_DESTROY, pos, GameEvent.Context.of(player, state));
        // Never Inventory.add: for a creative player with no room left it deletes the stack.
        IItemHandler inventory = new PlayerMainInvWrapper(player.getInventory());
        for (ItemStack stack : handed) {
            MachineBlockEntity.spill(level, pos, ItemHandlerHelper.insertItemStacked(inventory, stack, false));
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            machine.onRemovedFromWorld(level, pos);
            machine.dropContents(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
