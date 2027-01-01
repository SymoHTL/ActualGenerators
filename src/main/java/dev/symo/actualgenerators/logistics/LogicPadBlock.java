package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.menu.Windows;
import dev.symo.actualgenerators.logistics.LinkedPlace;
import dev.symo.actualgenerators.item.ConfigCardItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * Pads: two pixels of hardware on the face of whatever they serve, up to six in one block space.
 *
 * <p>A machine has six faces and a base has gaps one block wide, so one pad per block position was
 * the wrong unit — a single block between two machines now serves both. Each face is a separate
 * pad with its own network, filters and switches; the block is only the thing they are screwed to.
 *
 * <p>It is waterloggable, because a pad that a bucket of water washes off the wall is not hardware.
 */
public class LogicPadBlock extends BaseEntityBlock implements SimpleWaterloggedBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    public static final Map<Direction, BooleanProperty> FACE_PROPERTIES = Map.of(
            Direction.DOWN, BlockStateProperties.DOWN,
            Direction.UP, BlockStateProperties.UP,
            Direction.NORTH, BlockStateProperties.NORTH,
            Direction.SOUTH, BlockStateProperties.SOUTH,
            Direction.WEST, BlockStateProperties.WEST,
            Direction.EAST, BlockStateProperties.EAST);

    private static final Map<Direction, VoxelShape> FACE_SHAPES = new EnumMap<>(Map.of(
            Direction.NORTH, Block.box(2, 2, 0, 14, 14, 2),
            Direction.SOUTH, Block.box(2, 2, 14, 14, 14, 16),
            Direction.WEST, Block.box(0, 2, 2, 2, 14, 14),
            Direction.EAST, Block.box(14, 2, 2, 16, 14, 14),
            Direction.DOWN, Block.box(2, 0, 2, 14, 2, 14),
            Direction.UP, Block.box(2, 14, 2, 14, 16, 14)));

    /**
     * How long after the block behind a pad became a different block the pad looks at it: long
     * enough for the new block's block entity to have had a tick, because what a block offers
     * behind a face is often not there in the tick it was placed.
     */
    private static final int SETTLE_TICKS = 5;

    /** Joined once for every state: everything that moves beside a pad asks for it, and the crosshair every frame. */
    private final Map<BlockState, VoxelShape> shapes;

    public LogicPadBlock(Properties properties) {
        super(properties);
        shapes = getShapeForEachState(LogicPadBlock::join);
        BlockState state = getStateDefinition().any().setValue(WATERLOGGED, false);
        for (BooleanProperty property : FACE_PROPERTIES.values()) {
            state = state.setValue(property, false);
        }
        registerDefaultState(state);
    }

    @Override
    protected com.mojang.serialization.MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(LogicPadBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATERLOGGED);
        FACE_PROPERTIES.values().forEach(builder::add);
    }

    /** The plates go round with the building; what each of them does follows them ({@link LogicPadBlockEntity#turnOf}). */
    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return moved(state, rotation::rotate);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return moved(state, mirror::mirror);
    }

    private static BlockState moved(BlockState state, UnaryOperator<Direction> to) {
        BlockState moved = state;
        for (Direction direction : Direction.values()) {
            moved = moved.setValue(FACE_PROPERTIES.get(to.apply(direction)), hasFace(state, direction));
        }
        return moved;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LogicPadBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /** The two-pixel plate a pad on this face occupies, for anything that wants to draw round it. */
    public static VoxelShape shape(Direction direction) {
        return FACE_SHAPES.get(direction);
    }

    public static boolean hasFace(BlockState state, Direction direction) {
        BooleanProperty property = FACE_PROPERTIES.get(direction);
        return property != null && state.hasProperty(property) && state.getValue(property);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state);
    }

    private static VoxelShape join(BlockState state) {
        VoxelShape shape = Shapes.empty();
        for (Direction direction : Direction.values()) {
            if (hasFace(state, direction)) {
                shape = Shapes.or(shape, FACE_SHAPES.get(direction));
            }
        }
        return shape.isEmpty() ? FACE_SHAPES.get(Direction.NORTH) : shape;
    }

    // ------------------------------------------------------------------ placement

    /**
     * Placed against the face that was clicked, pointing back into it, and merged into a pad
     * block that is already at that spot rather than refusing to go. Aimed at the edge of a plate
     * it goes on beside that plate, on the block behind its own spot: see {@link #facingAt}.
     */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction face = facingAt(level, pos, context.getClickedFace());
        BlockState existing = level.getBlockState(pos);
        if (face == null || (existing.is(this) && hasFace(existing, face))) {
            return null;
        }
        return with(level, pos, face);
    }

    /** What stands at a spot with a pad more on it: the pads that are there keep their places, and water stays. */
    BlockState with(Level level, BlockPos pos, Direction face) {
        BlockState there = level.getBlockState(pos);
        BlockState base = there.is(this) ? there : defaultBlockState()
                .setValue(WATERLOGGED, level.getFluidState(pos).getType() == Fluids.WATER);
        return base.setValue(FACE_PROPERTIES.get(face), true);
    }

    /** What stands at a spot with that pad off it: the others, or what the block stood in. */
    static BlockState without(BlockState state, Direction face) {
        BlockState left = state.setValue(FACE_PROPERTIES.get(face), false);
        return anyFace(left) ? left : left.getFluidState().createLegacyBlock();
    }

    /**
     * Which way a pad laid at a spot through a face looks, or null when it has nothing to go on.
     * It looks back into the block that was aimed at. When that block is a pad block, a pad is
     * nothing to stand on: aimed at a plate's edge the new pad lies as that plate lies, on the
     * block behind its own spot, which is how a row of pads is laid along a wall of machines by
     * hand and by a builder's stick alike (the stick asks with the face it looks at, the edge of
     * the pad beside the spot). Aimed at a plate's front there is no such block, and nothing goes.
     */
    private @Nullable Direction facingAt(BlockGetter level, BlockPos pos, Direction clickedFace) {
        Direction back = clickedFace.getOpposite();
        BlockState aimedAt = level.getBlockState(pos.relative(back));
        if (!(aimedAt.getBlock() instanceof LogicPadBlock)) {
            return nothingToStandOn(aimedAt) ? null : back;
        }
        BlockState here = level.getBlockState(pos);
        for (Direction direction : Direction.values()) {
            if (direction.getAxis() != clickedFace.getAxis() && hasFace(aimedAt, direction)
                    && !(here.is(this) && hasFace(here, direction))
                    && canStandOn(level.getBlockState(pos.relative(direction)))) {
                return direction;
            }
        }
        return null;
    }

    /**
     * A pad item aimed at a spot a pad block already takes up adds a pad to it, where
     * {@link #facingAt} finds a face for one. Never for the pad block that was clicked itself: a
     * click on a plate is aimed at the spot beside it, and a pad put on the far side of the
     * clicked block went onto a block the player was not looking at.
     */
    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        if (!context.getItemInHand().is(asItem()) || context.replacingClickedOnBlock()) {
            return false;
        }
        Direction face = facingAt(context.getLevel(), context.getClickedPos(), context.getClickedFace());
        return face != null && !hasFace(state, face);
    }

    /**
     * A plate that arrives is a pad, whoever set the state and however: a builder's gadget and a
     * command lay the state and never call {@link #setPlacedBy}, and a plate with no pad behind
     * it was a dead thing that opened no window and dropped nothing. The pad itself is made here;
     * whose it is, is {@link #setPlacedBy}'s to say when somebody placed it.
     */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof LogicPadBlockEntity padBlock
                && !padBlock.matchState(state).isEmpty()) {
            padBlock.hearRedstone(level);
        }
    }

    /**
     * Says whose the new pad is and sets it up from a Config Card in the placer's other hand. A pad
     * that was on the block before is not this placer's and takes no card
     * ({@link LogicPadBlockEntity#laidJustNow}), and a copy is set up already.
     */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer,
                            ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof LogicPadBlockEntity padBlock)) {
            return;
        }
        LinkNetworkManager manager = LinkNetworkManager.get(level.getServer());
        List<PadFace> placed = padBlock.laidJustNow(state, level.getGameTime());
        for (PadFace face : placed) {
            face.setPlacer(placer instanceof Player player ? manager.whoseCopy(face.networkId(), player) : null);
            if (face.isLinked()) {
                // A copy made in creative is on the network of the pad it was made from. Of one that does not take this player, it has nothing.
                if (placer instanceof Player player && !manager.takesACopy(face.networkId(), player)) {
                    manager.leave(face);
                } else {
                    manager.refresh(face);
                }
                if (!face.isLinked() && placer != null && placer.hasInfiniteMaterials()) {
                    face.blank();
                } else if (!face.isLinked()) {
                    // The item they laid is gone, and its Filters and upgrades were theirs.
                    face.unset();
                }
            }
        }
        padBlock.hearRedstone(level);
        if (placer instanceof ServerPlayer player) {
            for (PadFace face : placed) {
                // A copy brings its own. What the card took out for its own would be in the item still, should a claim say no.
                if (!face.isFilledByItsItem(level.getGameTime())) {
                    ConfigCardItem.applyOnPlacing(player, face);
                }
            }
        }
    }

    /**
     * What a pad cannot be on: air, and whatever a player builds straight into (water where a
     * waterlogged machine stood, fire where a chest burnt, grass).
     */
    public static boolean nothingToStandOn(BlockState host) {
        return host.isAir() || host.canBeReplaced();
    }

    /** What a pad can be put on: a block that is there to stay and is no pad block itself. */
    public static boolean canStandOn(BlockState host) {
        return !nothingToStandOn(host) && !(host.getBlock() instanceof LogicPadBlock);
    }

    /**
     * A pad whose block went away goes with it; the rest of the block stays. Only the STATE is
     * decided here. What follows from a face going (its network, what it held, the pad itself as
     * an item) is {@link #onRemove}'s, which sees every way a face can go and sees it once: this
     * used to take the pad out of the block entity itself, so by the time anything was dropped
     * there was no pad left to drop from.
     *
     * <p>A block that became a DIFFERENT block in one step (an exchanger, a tier put into a
     * barrel, a cauldron emptied) is not judged here: this sees the new block in the tick it
     * was set, before it has anything to offer. It is looked at a moment later, in {@link #tick}.
     */
    @Override
    protected BlockState updateShape(BlockState state,
                                     Direction direction,
                                     BlockState neighbourState,
                                     LevelAccessor level,
                                     BlockPos pos,
                                     BlockPos neighbourPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        if (!hasFace(state, direction)) {
            return state;
        }
        if (nothingToStandOn(neighbourState)) {
            BlockState without = state.setValue(FACE_PROPERTIES.get(direction), false);
            return anyFace(without) ? without : Blocks.AIR.defaultBlockState();
        }
        if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof LogicPadBlockEntity padBlock) {
            PadFace face = padBlock.face(direction);
            if (face != null && face.standsOnAnother(neighbourState.getBlock())) {
                level.scheduleTick(pos, this, SETTLE_TICKS);
            }
        }
        return state;
    }

    /**
     * The look at a block that became another one behind a pad, at the redstone after a load
     * ({@link LogicPadBlockEntity#onLoad}), and the word to the blocks around that is still owed. A pad that lost its host comes off the way it does
     * when the block is broken: the state goes first and {@link #onRemove} does what follows, or
     * the whole block is destroyed when no pad is left on it, which runs the loot table and
     * leaves the water it stood in. A look at a host that is still the same block changes nothing.
     */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof LogicPadBlockEntity padBlock)) {
            return;
        }
        padBlock.hearRedstone(level);
        padBlock.tellOfSignals();
        BlockState without = state;
        for (Direction direction : Direction.values()) {
            PadFace face = hasFace(state, direction) ? padBlock.face(direction) : null;
            if (face != null && face.lostItsHost()) {
                without = without.setValue(FACE_PROPERTIES.get(direction), false);
            }
        }
        if (without == state) {
            return;
        }
        if (anyFace(without)) {
            level.setBlock(pos, without, Block.UPDATE_ALL);
        } else {
            level.destroyBlock(pos, true);
        }
    }

    private static boolean anyFace(BlockState state) {
        for (Direction direction : Direction.values()) {
            if (hasFace(state, direction)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    /**
     * A pad block stands where every plate it shows has a block behind it to be on. Asked by
     * whatever lays a state without a click (a builder's stick and gadget ask before they take
     * the pads for it), and by a hand's merge of the whole block.
     */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        boolean any = false;
        for (Direction direction : Direction.values()) {
            if (!hasFace(state, direction)) {
                continue;
            }
            if (!canStandOn(level.getBlockState(pos.relative(direction)))) {
                return false;
            }
            any = true;
        }
        return any;
    }

    // ------------------------------------------------------------------ interaction

    /**
     * Opens the window for the pad the player is looking at.
     *
     * <p>A pad is approached from its open side, so the block face under the cursor is the opposite
     * of the pad's own direction.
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
        if (level.getBlockEntity(pos) instanceof LogicPadBlockEntity padBlock
                && player instanceof ServerPlayer serverPlayer) {
            PadFace face = padBlock.faceFor(hit.getDirection());
            if (face == null) {
                return InteractionResult.PASS;
            }
            // A linked pad is its network's: the window is for the owner and the invited.
            Windows.openAt(serverPlayer, new LinkedPlace(pos, face.direction()));
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    /**
     * A pad item aimed at a face that has no pad adds one; anything else falls through so the
     * item gets its turn. The linking tool does not even need that: it runs before the block.
     */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected void neighborChanged(BlockState state,
                                   Level level,
                                   BlockPos pos,
                                   Block neighbourBlock,
                                   BlockPos neighbourPos,
                                   boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbourBlock, neighbourPos, movedByPiston);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof LogicPadBlockEntity padBlock) {
            padBlock.hearRedstone(level);
            padBlock.blockBehindChanged(neighbourPos);
            // Something next door changed, which is exactly when a sleeping network is worth
            // waking: a hopper filled a chest, a machine finished, a lever moved.
            padBlock.wakeNetworks();
        }
    }

    /** The block behind a pad changed what it holds, the way a comparator hears it: a stock sensor looks again. */
    @Override
    public void onNeighborChange(BlockState state, LevelReader level, BlockPos pos, BlockPos neighbor) {
        if (PadChannel.isAnyReadingContents() && level instanceof ServerLevel && level.getBlockEntity(pos) instanceof LogicPadBlockEntity padBlock) {
            padBlock.wakeIfSensing(neighbor);
        }
    }

    // ------------------------------------------------------------------ redstone out

    /**
     * A pad receiving redstone is a lever screwed onto the block it is on: it powers that block
     * strongly, at the level of the highest channel it receives on, and everything else round the
     * pad block weakly, as a lever does. {@code side} is the way the asker looks, so the pad a
     * strong signal means is on the opposite face.
     */
    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return level.getBlockEntity(pos) instanceof LogicPadBlockEntity padBlock ? padBlock.signalAround() : 0;
    }

    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return signalOf(level, pos, side);
    }

    private static int signalOf(BlockGetter level, BlockPos pos, Direction side) {
        return level.getBlockEntity(pos) instanceof LogicPadBlockEntity padBlock ? padBlock.signalToward(side.getOpposite()) : 0;
    }

    /**
     * Nothing a pad is or holds is ever simply gone. The block going drops what every pad on it
     * held, and the pads themselves are the loot table's, one for each face. The block staying
     * with fewer faces takes each of those pads off here: it leaves its network, drops what it
     * held and lies on the floor as an item, because no loot table runs for a block that is
     * still standing.
     */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (level.getBlockEntity(pos) instanceof LogicPadBlockEntity padBlock) {
            if (!state.is(newState.getBlock())) {
                if (level instanceof ServerLevel) {
                    padBlock.leaveAllNetworks();
                }
                padBlock.dropContents(level, pos);
            } else {
                for (Direction direction : Direction.values()) {
                    if (hasFace(state, direction) && !hasFace(newState, direction) && padBlock.removeFace(direction)) {
                        popResource(level, pos, new ItemStack(this));
                    }
                }
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
