package dev.symo.actualgenerators.machine;

import dev.symo.actualgenerators.logistics.MachineRun;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.menu.Windows;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.storage.KeepsContents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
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
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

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

    /**
     * Where the machine itself is: here, or the foot for the upper half of a tall one. A click on
     * any part of a machine is a click on the machine.
     */
    public BlockPos mainPos(BlockState state, BlockPos pos) {
        return pos;
    }

    /**
     * The block a tool was used on, a tall machine's foot for its upper half: what every item of
     * ours asks instead of the bare position. Gate {@code ArcPylonTests.everyToolReachesThePylonThroughItsBall}.
     */
    public static BlockPos clicked(UseOnContext context) {
        BlockPos pos = context.getClickedPos();
        return mainPosOf(context.getLevel().getBlockState(pos), pos);
    }

    /** {@link #mainPos} for a block that may be no machine: then it is the block itself. */
    public static BlockPos mainPosOf(BlockState state, BlockPos pos) {
        return state.getBlock() instanceof MachineBlock machine ? machine.mainPos(state, pos) : pos;
    }

    /** A Config Card in the off hand sets it up as it stands ({@link MachineRun#placed}). One of ours that overrides this calls it. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof ServerPlayer player) {
            MachineRun.placed(player, pos, this);
        }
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
        ItemInteractionResult poured = pour(stack, level, mainPos(state, pos), player, hand);
        return poured != null ? poured : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** What is held into the tank of the machine or hatch at this place, or out of it; null when it is nothing for a tank. */
    public static @Nullable ItemInteractionResult pour(ItemStack stack, Level level, BlockPos pos, Player player, InteractionHand hand) {
        if (stack.getCapability(Capabilities.FluidHandler.ITEM) == null
                || !(level.getBlockEntity(pos) instanceof MachineBlockEntity machine)) {
            return null;
        }
        IFluidHandler tank = machine.fluidsForSide(null);
        if (tank == null) {
            return null;
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        boolean[] poured = new boolean[1];
        machine.byHand(() -> poured[0] = FluidUtil.interactWithFluidHandler(player, hand, tank));
        return poured[0] ? ItemInteractionResult.CONSUME : null;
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
        return openWindow(level, mainPos(state, pos), player);
    }

    /** Opens the window of what stands there. */
    public static InteractionResult openWindow(Level level, BlockPos pos, Player player) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof MenuProvider provider && player instanceof ServerPlayer serverPlayer) {
            Windows.open(serverPlayer, provider);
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
            machine.neighbourUpdated(neighbourPos);
            // Event driven rather than polled: redstone state is only read when something changes.
            machine.onNeighbourChanged(machine.readPower());
        }
    }

    /**
     * The block's own item carries the fluid the machine could not hand to anything else
     * ({@link MachineBlockEntity#fluidsLeavingWithTheBlock}). A drop roll that leaves the block
     * itself out (an explosion) loses that fluid with the block. Gate
     * {@code ChemicalPlantTests.aLotsFluidWithNowhereToGoLeavesOnTheControllerBrokenByHand}.
     */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = super.getDrops(state, params);
        BlockEntity machine = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        drops.stream().filter(drop -> drop.is(asItem())).findFirst().ifPresent(itself -> giveItsFluid(itself, machine));
        return drops;
    }

    private static void giveItsFluid(ItemStack itself, @Nullable BlockEntity entity) {
        List<FluidStack> leaving = entity instanceof MachineBlockEntity machine ? machine.fluidsLeavingWithTheBlock() : List.of();
        if (!leaving.isEmpty()) {
            itself.set(ModDataComponents.FLUIDS.get(), leaving.stream().map(SimpleFluidContent::copyOf).toList());
        }
    }

    /**
     * A wrench's plain click: the front goes one step round, unless a standing multiblock hangs on
     * it, asking the claim as that player the way a block set there does. Gate
     * {@code WrenchOnMachinesTests}.
     */
    public void turn(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
        if (!(level.getBlockEntity(pos) instanceof MachineBlockEntity machine) || !machine.letsIn(player)) {
            return;
        }
        String whyNot = machine.whyNoTurn();
        if (whyNot != null) {
            player.displayClientMessage(Component.translatable(whyNot), true);
            return;
        }
        BlockState round = state.setValue(FACING, state.getValue(FACING).getClockWise());
        try {
            if (!AsPlayer.place(level, player, pos, round)) {
                player.displayClientMessage(Component.translatable("message.actualgenerators.wrench.refused"), true);
                return;
            }
        } finally {
            // Also where a neighbour of another mod throws as it hears of the turn: the pipes at its sides would go on by the old front.
            if (level.getBlockState(pos).equals(round)) {
                machine.turned();
            }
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
        AsPlayer.Break asked = AsPlayer.breaking(level, player, pos, state);
        asked.sayWhyNot(player);
        if (asked != AsPlayer.Break.MINE) {
            return;
        }
        BlockEntity machine = level.getBlockEntity(pos);
        List<ItemStack> held = new ArrayList<>();
        try {
            held.addAll(MachineBlockEntity.takeOut(level, pos));
        } finally {
            // A neighbour of another mod may throw as it hears of it: the block is gone by then, and a tank's fluid is on its item alone.
            handOver(level, pos, state, machine, player, held);
        }
        level.levelEvent(null, LevelEvent.PARTICLES_DESTROY_BLOCK, pos, getId(state));
        level.gameEvent(GameEvent.BLOCK_DESTROY, pos, GameEvent.Context.of(player, state));
    }

    /** The block's own item is made last: a plant's hatches take its fluids as it goes, and the item carries only what they had no room for. */
    private void handOver(ServerLevel level, BlockPos pos, BlockState state, @Nullable BlockEntity machine, ServerPlayer player, List<ItemStack> held) {
        List<ItemStack> handed = new ArrayList<>();
        try {
            if (!player.isCreative()) {
                handed.addAll(getDrops(state, level, pos, machine, player, player.getMainHandItem()));
            } else {
                KeepsContents.inCreative(state, machine).ifPresent(handed::add);
            }
        } catch (RuntimeException | Error thrown) {
            if (!player.isCreative()) {
                ItemStack itself = MultiblockControllerBlockEntity.asItem(state, machine);
                handed.add(itself);
                // Last: this may be what threw.
                giveItsFluid(itself, machine);
            }
            throw thrown;
        } finally {
            // Another mod has its say about the drops, and what the block held is out of the world by then.
            handed.addAll(held);
            // Never Inventory.add: for a creative player with no room left it deletes the stack.
            IItemHandler inventory = new PlayerMainInvWrapper(player.getInventory());
            for (ItemStack stack : handed) {
                MachineBlockEntity.spill(level, pos, ItemHandlerHelper.insertItemStacked(inventory, stack, false));
            }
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
