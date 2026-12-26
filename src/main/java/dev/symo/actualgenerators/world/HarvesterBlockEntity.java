package dev.symo.actualgenerators.world;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.AsPlayer;
import dev.symo.actualgenerators.machine.EnergyTier;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.LeftAlone;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.Movers;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.SideConfig;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.HarvesterMenu;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * The Harvester: takes what is ripe in its area and sets it back the same tick (Symo, 2026-12-22:
 * "the harvester should directly replant the stuff it harvested (crops, kinda hard for trees maybe
 * we can make it based on the last stem/log?)").
 *
 * <p>A crop goes back to its first age and its seed comes out of what it dropped. A bush and a
 * vine keep standing without their berries, a melon goes and its stem stays, and of a sugar cane
 * only the lowest block does. A tree comes down whole, leaves too, and a sapling stands where
 * each log stood on the earth: one, or the four of a dark oak.
 */
public class HarvesterBlockEntity extends SearchingMachineBlockEntity {
    private static final List<String> MODES = List.of("harvest");
    private static final String KEY_SAPLING = "Sapling";
    private static final String KEY_FELLING = "Felling";
    private static final String KEY_FOOT = "Foot";
    /**
     * Past so many logs followed in a tick the next foot waits for the next one. A house of logs is
     * nothing but feet, and following each of them through the walls was most of a second in one tick.
     */
    public static final int LOGS_A_TICK = 512;
    /** So many logs that are no tree are remembered before the ones that are due again are forgotten. */
    private static final int MOST_FEET = 1024;

    /** What the tree being felled grows from, kept because its leaves are gone before its last log is. */
    private @Nullable ResourceLocation sapling;
    /**
     * What is left of the tree being felled, from the top; empty between two trees. Kept until the
     * last of it is down: with its leaves gone the foot is a log on the ground, and nobody's tree.
     */
    private final Deque<BlockPos> felling = new ArrayDeque<>();
    private @Nullable BlockPos fellingFrom;
    @NotSaved("a log on the ground is looked at again after a load")
    private final LeftAlone noTree = new LeftAlone();
    @NotSaved("this tick's share of logs followed")
    private int logsFollowed;
    @NotSaved("this tick's share of logs followed")
    private long logsFollowedAt = -1;
    @NotSaved("this tick's share of a tree's blocks")
    private int blocksLeft;
    @NotSaved("this tick's share of a tree's blocks")
    private long blocksLeftAt = -1;

    public HarvesterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HARVESTER.get(), pos, state,
                () -> ServerConfig.valueOr(ServerConfig.HARVESTER_CAPACITY, 100_000),
                () -> ServerConfig.valueOr(ServerConfig.HARVESTER_TRANSFER, 1_000),
                defaultSides(), 9, false);
    }

    private static SideConfig defaultSides() {
        SideConfig config = SideConfig.of(IoMode.DISABLED, IoMode.DISABLED, IoMode.INPUT);
        config.set(TransferKind.ITEM, RelativeSide.BOTTOM, IoMode.OUTPUT);
        return config;
    }

    // ------------------------------------------------------------------ balance

    @Override
    protected int baseEnergyPerTick() {
        return EnergyTier.perTick(ServerConfig.HARVESTER_ENERGY_TIER, 1);
    }

    @Override
    public int baseTicks() {
        return ServerConfig.valueOr(ServerConfig.HARVESTER_TICKS, 10);
    }

    // ------------------------------------------------------------------ the area

    /** The field around it, on its own layer and the ones next to it. */
    @Override
    protected WorkArea firstArea(Direction front) {
        return new WorkArea(5, 3, 5, 0, 0, 0);
    }

    @Override
    public List<String> modes() {
        return MODES;
    }

    @Override
    protected String standInName() {
        return "[Harvester]";
    }

    // ------------------------------------------------------------------ what is ripe

    @Override
    protected boolean wanted(BlockState state) {
        Block block = state.getBlock();
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) {
            // The top of a plant two blocks high: it is harvested at its foot.
            return false;
        }
        return block instanceof CropBlock crop ? crop.isMaxAge(state)
                : block instanceof SweetBerryBushBlock ? state.getValue(SweetBerryBushBlock.AGE) == SweetBerryBushBlock.MAX_AGE
                : block instanceof AttachedStemBlock || CaveVines.hasGlowBerries(state) || isFullAge(state)
                || state.is(ModTags.Blocks.HARVESTED_AS_COLUMN) || state.is(BlockTags.LOGS);
    }

    private static boolean isFullAge(BlockState state) {
        if (!state.is(ModTags.Blocks.HARVESTED_AT_FULL_AGE)) {
            return false;
        }
        IntegerProperty age = ageOf(state);
        return age != null && state.getValue(age).equals(age.getPossibleValues().stream().max(Integer::compare).orElse(0));
    }

    private static @Nullable IntegerProperty ageOf(BlockState state) {
        for (Property<?> property : state.getProperties()) {
            if (property instanceof IntegerProperty number && property.getName().equals("age")) {
                return number;
            }
        }
        return null;
    }

    @Override
    protected @Nullable BlockPos target(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof AttachedStemBlock) {
            return box().isInside(pos.relative(state.getValue(AttachedStemBlock.FACING))) ? pos : null;
        }
        if (state.is(ModTags.Blocks.HARVESTED_AS_COLUMN)) {
            return secondOf(level, pos, state.getBlock());
        }
        return state.is(BlockTags.LOGS) ? treeOf(level, pos, state) : pos;
    }

    /** The second block of the column this one is in, from the ground; null for a plant that has none yet. */
    private static @Nullable BlockPos secondOf(ServerLevel level, BlockPos pos, Block plant) {
        BlockPos.MutableBlockPos lowest = pos.mutable();
        while (level.getBlockState(lowest.below()).is(plant)) {
            lowest.move(Direction.DOWN);
        }
        BlockPos second = lowest.above();
        return level.getBlockState(second).is(plant) ? second : null;
    }

    /** The foot that stands for the tree this log is the foot of, or null when it is none, or a beam of a house. */
    private @Nullable BlockPos treeOf(ServerLevel level, BlockPos pos, BlockState state) {
        if (felling.contains(pos)) {
            return fellingFrom;
        }
        if (!TreeFeller.isFoot(level, pos, state) || noTree.has(level.getGameTime(), pos.asLong())) {
            return null;
        }
        if (logsFollowed(level) >= LOGS_A_TICK) {
            lookAgainSoon();
            return null;
        }
        TreeFeller.Tree tree = TreeFeller.treeAt(level, pos, mostLogs());
        logsFollowed += tree.touching().size();
        if (tree.isGrown()) {
            return tree.feet().getFirst();
        }
        if (noTree.size() > MOST_FEET) {
            noTree.forgetOld(level.getGameTime());
        }
        noTree.add(level.getGameTime(), pos.asLong());
        // Wood that was followed to its end is no tree from any of its feet, and is not followed from each.
        boolean whole = tree.touching().size() < mostLogs();
        for (BlockPos log : whole ? tree.touching() : tree.feet()) {
            if (TreeFeller.isFoot(level, log, level.getBlockState(log))) {
                noTree.add(level.getGameTime(), log.asLong());
            }
        }
        return null;
    }

    /** How many logs it followed from one to the next this tick, to find out whether they are a tree. */
    public int logsFollowed(ServerLevel level) {
        if (logsFollowedAt != level.getGameTime()) {
            logsFollowedAt = level.getGameTime();
            logsFollowed = 0;
        }
        return logsFollowed;
    }

    private static int mostLogs() {
        return ServerConfig.valueOr(ServerConfig.HARVESTER_MOST_LOGS, 256);
    }

    @Override
    protected Halt whyNotStart() {
        return Movers.hasRoom(outputs) ? Halt.NONE : Halt.NO_ROOM;
    }

    @Override
    protected Halt nothingToDo() {
        return Halt.NOTHING_RIPE;
    }

    /** The tree it is at comes down whole, whatever its area is now: half of one would never go. */
    @Override
    protected void startOver() {
        super.startOver();
        noTree.clear();
        if (fellingFrom != null) {
            again(fellingFrom);
        }
    }

    /** Somebody else took the foot of the tree it was at. */
    @Override
    protected void passBegins(ServerLevel level) {
        if (fellingFrom != null && LiveChunks.isThere(level, fellingFrom) && !level.getBlockState(fellingFrom).is(BlockTags.LOGS)) {
            stopFelling();
        }
    }

    // ------------------------------------------------------------------ the work

    @Override
    protected Outcome work(ServerLevel level, BlockPos pos, BlockState state) {
        if (!wanted(state)) {
            if (pos.equals(fellingFrom)) {
                stopFelling();
            }
            return Outcome.GONE;
        }
        Block block = state.getBlock();
        if (state.is(BlockTags.LOGS)) {
            return fell(level, pos);
        }
        if (block instanceof AttachedStemBlock) {
            BlockPos fruit = pos.relative(state.getValue(AttachedStemBlock.FACING));
            return take(level, fruit, level.getBlockState(fruit), Blocks.AIR.defaultBlockState(), null);
        }
        if (state.is(ModTags.Blocks.HARVESTED_AS_COLUMN)) {
            return cutColumn(level, pos, block);
        }
        if (block instanceof SweetBerryBushBlock) {
            return take(level, pos, state, state.setValue(SweetBerryBushBlock.AGE, 1),
                    new ItemStack(Items.SWEET_BERRIES, 2 + level.random.nextInt(2)));
        }
        if (CaveVines.hasGlowBerries(state)) {
            return take(level, pos, state, state.setValue(BlockStateProperties.BERRIES, false), new ItemStack(Items.GLOW_BERRIES));
        }
        BlockState young = block instanceof CropBlock crop
                ? keepingTheRest(state, crop.getStateForAge(crop.getAge(state)), crop.getStateForAge(0))
                : state.setValue(ageOf(state), 0);
        return take(level, pos, state, young, null);
    }

    /**
     * The young plant with everything the old one had beside its age: a crop is asked for its state
     * at an age and answers with one fresh from the seed, so what another mod's crop carries, such
     * as water round it, would be gone.
     *
     * @param grown what the crop answers for the age the old one has: where that and the old one
     *              differ is what the age does not decide
     */
    public static BlockState keepingTheRest(BlockState old, BlockState grown, BlockState young) {
        BlockState kept = young;
        for (Property<?> property : old.getProperties()) {
            if (grown.hasProperty(property) && kept.hasProperty(property) && !old.getValue(property).equals(grown.getValue(property))) {
                kept = with(kept, old, property);
            }
        }
        return kept;
    }

    private static <T extends Comparable<T>> BlockState with(BlockState state, BlockState from, Property<T> property) {
        return state.setValue(property, from.getValue(property));
    }

    /**
     * Takes what a plant gives and leaves {@code after} in its place, its seed out of the harvest
     * when that is the plant again. Asked as one break: what is left is the same plant.
     *
     * @param picked what a hand picks off it, or null for what it drops when broken
     */
    private Outcome take(ServerLevel level, BlockPos pos, BlockState state, BlockState after, @Nullable ItemStack picked) {
        FakePlayer placer = standIn(level);
        List<ItemStack> harvest = picked != null ? List.of(picked)
                : new ArrayList<>(Block.getDrops(state, level, pos, null, placer, new ItemStack(Items.IRON_HOE)));
        if (picked == null && after.is(state.getBlock())) {
            ItemStack seed = state.getBlock().getCloneItemStack(level, pos, state);
            for (ItemStack stack : harvest) {
                if (stack.is(seed.getItem())) {
                    stack.shrink(1);
                    break;
                }
            }
            harvest.removeIf(ItemStack::isEmpty);
        }
        if (!outputs.takesAll(harvest)) {
            return Outcome.NO_ROOM;
        }
        Outcome whyNot = whyNotTake(level, placer, pos, state);
        if (whyNot != null) {
            return whyNot;
        }
        outputs.putAll(harvest);
        level.setBlock(pos, after, Block.UPDATE_ALL);
        return Outcome.DONE;
    }

    /** From the top down to its second block, so that nothing of it falls on the ground. */
    private Outcome cutColumn(ServerLevel level, BlockPos second, Block plant) {
        BlockPos.MutableBlockPos top = second.mutable();
        while (level.getBlockState(top.above()).is(plant)) {
            top.move(Direction.UP);
        }
        for (; top.getY() >= second.getY(); top.move(Direction.DOWN)) {
            Outcome cut = take(level, top.immutable(), level.getBlockState(top), Blocks.AIR.defaultBlockState(), null);
            if (cut != Outcome.DONE) {
                return cut;
            }
        }
        return Outcome.DONE;
    }

    // ------------------------------------------------------------------ trees

    /** As many blocks of the tree as the tick has left, and the saplings with the last of them. */
    private Outcome fell(ServerLevel level, BlockPos foot) {
        if (!foot.equals(fellingFrom)) {
            stopFelling();
            TreeFeller.Tree tree = TreeFeller.treeAt(level, foot, mostLogs());
            if (!tree.isGrown()) {
                return Outcome.GONE;
            }
            felling.addAll(tree.inOrder());
            fellingFrom = foot;
            Block grows = TreeFeller.saplingOf(tree.leaf());
            sapling = grows == null ? null : BuiltInRegistries.BLOCK.getKey(grows);
        }
        if (blocksLeftAt != level.getGameTime()) {
            blocksLeftAt = level.getGameTime();
            blocksLeft = ServerConfig.valueOr(ServerConfig.HARVESTER_TREE_BLOCKS_PER_TICK, 64);
        }
        while (!felling.isEmpty()) {
            if (blocksLeft-- <= 0) {
                return Outcome.MORE;
            }
            BlockPos at = felling.getFirst();
            if (!LiveChunks.isThereAround(level, at)) {
                // Its chunk went meanwhile. The rest when it is back, if no other tree was begun by then.
                return Outcome.GONE;
            }
            BlockState state = level.getBlockState(at);
            if (state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)) {
                boolean isFoot = TreeFeller.isFoot(level, at, state);
                Outcome cut = take(level, at, state, Blocks.AIR.defaultBlockState(), null);
                if (cut == Outcome.NO_ROOM) {
                    return cut;
                }
                if (cut == Outcome.REFUSED) {
                    stopFelling();
                    return cut;
                }
                if (isFoot && cut == Outcome.DONE) {
                    replant(level, at);
                }
            }
            felling.removeFirst();
        }
        stopFelling();
        return Outcome.DONE;
    }

    private void stopFelling() {
        felling.clear();
        fellingFrom = null;
        sapling = null;
    }

    /**
     * A sapling of the same tree where its trunk stood: out of the slots if one is there, and
     * otherwise all the same, since the tree stood on one. For a tree whose leaves do not say
     * what it grows from, any sapling the machine holds.
     */
    private void replant(ServerLevel level, BlockPos foot) {
        Block grows = sapling == null ? null : BuiltInRegistries.BLOCK.getOptional(sapling).orElse(null);
        int slot = slotWithSapling(grows);
        if (grows == null && slot >= 0) {
            grows = ((BlockItem) outputs.getStackInSlot(slot).getItem()).getBlock();
        }
        if (grows == null) {
            return;
        }
        BlockState young = grows.defaultBlockState();
        if (young.canSurvive(level, foot) && AsPlayer.place(level, standIn(level), foot, young) && slot >= 0) {
            outputs.extractItem(slot, 1, false);
        }
    }

    private int slotWithSapling(@Nullable Block grows) {
        for (int slot = 0; slot < outputs.getSlots(); slot++) {
            ItemStack stack = outputs.getStackInSlot(slot);
            if (stack.getItem() instanceof BlockItem item
                    && (grows == null ? stack.is(ItemTags.SAPLINGS) : item.getBlock() == grows)) {
                return slot;
            }
        }
        return -1;
    }

    // ------------------------------------------------------------------ menu and persistence

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new HarvesterMenu(containerId, playerInventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (sapling != null) {
            tag.putString(KEY_SAPLING, sapling.toString());
        }
        if (fellingFrom != null) {
            tag.putLong(KEY_FOOT, fellingFrom.asLong());
        }
        if (!felling.isEmpty()) {
            tag.putLongArray(KEY_FELLING, felling.stream().mapToLong(BlockPos::asLong).toArray());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stopFelling();
        if (wasElsewhere(tag)) {
            return;
        }
        fellingFrom = tag.contains(KEY_FOOT) ? BlockPos.of(tag.getLong(KEY_FOOT)) : null;
        for (long at : tag.getLongArray(KEY_FELLING)) {
            felling.add(BlockPos.of(at));
        }
        sapling = tag.contains(KEY_SAPLING) ? ResourceLocation.tryParse(tag.getString(KEY_SAPLING)) : null;
    }
}
