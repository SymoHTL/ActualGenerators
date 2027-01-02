package dev.symo.actualgenerators.world;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.WorldThing;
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
import dev.symo.actualgenerators.machine.WorldFilter;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * The Harvester: takes what is ripe in its area and replants it the same tick.
 *
 * <p>A crop goes back to its first age and its seed comes out of what it dropped. A bush and a
 * vine keep standing without their berries, a melon goes and its stem stays, and of a sugar cane
 * only the lowest block does. A tree comes down whole, leaves too, and saplings stand where the
 * ones it grew from stood: those the machine saw, or as many as its feet say, one or a dark oak's four.
 *
 * <p>An entry of the Filter in it means a plant where it fits the plant, its seed or anything it drops, and a tree where it fits
 * its logs, its leaves or its sapling. A tree that was begun is finished, whatever lies in the slot by then.
 */
public class HarvesterBlockEntity extends SearchingMachineBlockEntity {
    private static final List<String> MODES = List.of("harvest");
    private static final String KEY_SAPLING = "Sapling";
    private static final String KEY_FELLING = "Felling";
    private static final String KEY_FOOT = "Foot";
    private static final String KEY_SOW = "Sow";
    private static final String KEY_PLANTED = "Planted";
    /**
     * Past so many logs followed in a tick the next foot waits for the next one. A house of logs is
     * nothing but feet, and following each of them through the walls was most of a second in one tick.
     */
    public static final int LOGS_A_TICK = 512;
    /** So many logs that are no tree are remembered before the ones that are due again are forgotten. */
    private static final int MOST_LEFT_ALONE = 1024;
    /** So many saplings are remembered, by where they stand; the first ones are forgotten for more. */
    private static final int MOST_PLANTED = 1024;
    /** What a plant gives is rolled so often before its Filter is asked: what it gives one time in twenty is among it. */
    private static final int ROLLS = 64;

    /** What the tree being felled grows from, kept because its leaves are gone before its last log is. */
    private @Nullable ResourceLocation sapling;
    /**
     * What is left of the tree being felled, from the top; empty between two trees. Kept until the
     * last of it is down: with its leaves gone the foot is a log on the ground, and nobody's tree.
     */
    private final Deque<BlockPos> felling = new ArrayDeque<>();
    private @Nullable BlockPos fellingFrom;
    /** Where the next tree is sown once the one being felled is down. */
    private final Set<BlockPos> sowing = new LinkedHashSet<>();
    /** The saplings it saw in its area: many a tree's leaves do not say what it grew from, nor its foot from how many. */
    private final Map<BlockPos, ResourceLocation> planted = new LinkedHashMap<>();
    /** The saplings that went this tick: a grower of another mod may clear the place out loud before its log stands there. */
    @NotSaved("this tick's")
    private final Map<BlockPos, ResourceLocation> emptied = new HashMap<>();
    @NotSaved("this tick's")
    private long emptiedAt = -1;
    /** Logs that are no tree, and ripe plants that gave nothing. */
    @NotSaved("looked at again after a load")
    private final LeftAlone leftAlone = new LeftAlone();
    /** Feet of trees that its Filter turns down: such a tree is followed once. */
    @NotSaved("looked at again after a load")
    private @Nullable LeftAlone sparedTrees;
    /** What those trees grow from: such a sapling is nothing to wait for. */
    @NotSaved("looked at again after a load")
    private Set<Block> sparedSaplings = Set.of();
    /** Whether the last pass saw something that is on its way and that its Filter lets it have: then it waits for that. */
    @NotSaved("for the reason a pass gives when it is through")
    private boolean sawGrowing;
    /** The same of the pass under way alone. */
    @NotSaved("for the reason a pass gives when it is through")
    private boolean sawGrowingNow;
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
                defaultSides(), GATHERED, false);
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
        return ServerConfig.valueOr(ServerConfig.HARVESTER_BASE_TICKS, 9);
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

    /** A sapling is looked at as well, to remember it. */
    @Override
    protected boolean wanted(BlockState state) {
        return isRipe(state) || isPlanted(state);
    }

    /** A sapling that stands, and not one that hangs in the leaves, as a mangrove's does. */
    private static boolean isPlanted(BlockState state) {
        return state.is(BlockTags.SAPLINGS) && !state.getOptionalValue(BlockStateProperties.HANGING).orElse(false);
    }

    private static boolean isRipe(BlockState state) {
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
        if (!isRipe(state)) {
            remember(pos, state.getBlock());
            if (!sparedSaplings.contains(state.getBlock())) {
                grows();
            }
            return null;
        }
        if (state.is(BlockTags.LOGS) && !state.is(ModTags.Blocks.HARVESTED_AS_COLUMN)) {
            return treeOf(level, pos, state);
        }
        BlockPos ripe = pos;
        if (state.getBlock() instanceof AttachedStemBlock) {
            BlockPos fruit = pos.relative(state.getValue(AttachedStemBlock.FACING));
            if (!box().isInside(fruit) || !LiveChunks.isThereAround(level, fruit) || !holdsItsFruit(level, pos, state, fruit)) {
                return null;
            }
        } else if (state.is(ModTags.Blocks.HARVESTED_AS_COLUMN)) {
            ripe = secondOf(level, pos, state.getBlock());
        } else if (leftAlone.has(level.getGameTime(), pos.asLong())) {
            return null;
        }
        if (!letsPlant(level, pos, state)) {
            if (ripe != null) {
                turnDown();
            }
            return null;
        }
        if (ripe == null) {
            grows();
        }
        return ripe;
    }

    // ------------------------------------------------------------------ what its Filter says

    /** A tree as its Filter is asked about it; any other plant goes by its block. */
    private record Wood(Block log, @Nullable Block leaf) {
    }

    /** Whether its Filter lets it have a plant that is ripe, as it stands there. */
    private boolean letsPlant(ServerLevel level, BlockPos pos, BlockState ripe) {
        WorldFilter filter = worldFilter();
        Boolean known = filter.about(ripe.getBlock(), PadAction.IN);
        return known != null ? known : filter.ask(ripe.getBlock(), PadAction.IN, plantOf(level, pos, ripe));
    }

    /** The plant, its seed and what it gives; the fruit too of a stem that has one. */
    private WorldThing plantOf(ServerLevel level, BlockPos pos, BlockState ripe) {
        WorldThing plant = WorldThing.ofBlock(ripe.getBlock(), WorldThing.itemOf(level, pos, ripe));
        BlockState gives = ripe;
        if (ripe.getBlock() instanceof AttachedStemBlock) {
            gives = level.getBlockState(pos.relative(ripe.getValue(AttachedStemBlock.FACING)));
            plant.andBlock(gives.getBlock());
        }
        FakePlayer placer = standIn(level);
        ItemStack hoe = new ItemStack(Items.IRON_HOE);
        for (int roll = 0; roll < ROLLS; roll++) {
            plant.andItems(Block.getDrops(gives, level, pos, null, placer, hoe));
        }
        return plant;
    }

    private boolean letsTree(ServerLevel level, TreeFeller.Tree tree) {
        BlockPos foot = tree.feet().getFirst();
        BlockState log = level.getBlockState(foot);
        WorldFilter filter = worldFilter();
        Wood wood = new Wood(log.getBlock(), tree.leaf());
        Boolean known = filter.about(wood, PadAction.IN);
        return known != null ? known : filter.ask(wood, PadAction.IN, WorldThing.ofBlock(log.getBlock(), WorldThing.itemOf(level, foot, log))
                .andBlock(tree.leaf()).andBlock(saplingOf(tree)));
    }

    /** What a tree grew from: the kind seen at its foot, or the one its leaves say. */
    private @Nullable Block saplingOf(TreeFeller.Tree tree) {
        Block seen = blockOf(planted.get(tree.feet().getFirst()));
        return seen != null ? seen : TreeFeller.saplingOf(tree.leaf());
    }

    private void grows() {
        sawGrowing = true;
        sawGrowingNow = true;
    }

    /** Only with a Filter in it, and until the first that says enough: without one nothing is ever turned down. */
    @Override
    protected boolean tells(BlockState state) {
        return !sawGrowingNow && (state.getBlock() instanceof StemBlock || grownUp(state) != null);
    }

    @Override
    protected void seen(ServerLevel level, BlockState state) {
        BlockState ripe = grownUp(state);
        // What a stem will bear it does not say before it does.
        if (ripe == null || letsPlant(level, worldPosition, ripe)) {
            grows();
        }
    }

    /** What a young plant is once it is ripe; null for anything else. */
    private static @Nullable BlockState grownUp(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof CropBlock crop) {
            return crop.isMaxAge(state) ? null : crop.getStateForAge(crop.getMaxAge());
        }
        if (block instanceof SweetBerryBushBlock) {
            return state.setValue(SweetBerryBushBlock.AGE, SweetBerryBushBlock.MAX_AGE);
        }
        if (block instanceof CaveVines) {
            return state.setValue(BlockStateProperties.BERRIES, true);
        }
        IntegerProperty age = state.is(ModTags.Blocks.HARVESTED_AT_FULL_AGE) ? ageOf(state) : null;
        return age == null ? null : state.setValue(age, age.getPossibleValues().stream().max(Integer::compare).orElse(0));
    }

    /** A pass found nothing: what it saw is what the machine waits for. */
    @Override
    protected boolean lookFurther(ServerLevel level, int budget) {
        sawGrowing = sawGrowingNow;
        return false;
    }

    /**
     * Whether what lies at a bent stem's end is its fruit. The stem lets go with a block update: a chest set there by
     * something that tells no neighbour was dug out as the melon.
     */
    private static boolean holdsItsFruit(ServerLevel level, BlockPos pos, BlockState stem, BlockPos fruit) {
        return stem.updateShape(stem.getValue(AttachedStemBlock.FACING), level.getBlockState(fruit), level, pos, fruit).is(stem.getBlock());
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
        if (!TreeFeller.isFoot(level, pos, state) || leftAlone.has(level.getGameTime(), pos.asLong())) {
            return null;
        }
        if (sparedTrees != null && sparedTrees.has(level.getGameTime(), pos.asLong())) {
            turnDown();
            return null;
        }
        if (logsFollowed(level) >= LOGS_A_TICK) {
            lookAgainSoon();
            return null;
        }
        TreeFeller.Tree tree = TreeFeller.treeAt(level, pos, mostLogs());
        logsFollowed += tree.touching().size();
        if (tree.isGrown()) {
            if (letsTree(level, tree)) {
                return tree.feet().getFirst();
            }
            if (sparedTrees == null) {
                sparedTrees = new LeftAlone();
                sparedSaplings = new HashSet<>();
            }
            tree.feet().forEach(foot -> leaveAlone(sparedTrees, level, foot));
            Block grewFrom = saplingOf(tree);
            if (grewFrom != null) {
                sparedSaplings.add(grewFrom);
            }
            turnDown();
            return null;
        }
        leaveAlone(leftAlone, level, pos);
        // Wood that was followed to its end is no tree from any of its feet, and is not followed from each.
        boolean whole = tree.touching().size() < mostLogs();
        for (BlockPos log : whole ? tree.touching() : tree.feet()) {
            if (TreeFeller.isFoot(level, log, level.getBlockState(log))) {
                leftAlone.add(level.getGameTime(), log.asLong());
            }
        }
        return null;
    }

    private static void leaveAlone(LeftAlone these, ServerLevel level, BlockPos pos) {
        if (these.size() > MOST_LEFT_ALONE) {
            these.forgetOld(level.getGameTime());
        }
        these.add(level.getGameTime(), pos.asLong());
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
        return ServerConfig.valueOr(ServerConfig.HARVESTER_MOST_LOGS, 1024);
    }

    @Override
    protected boolean sortsItsDrops() {
        return true;
    }

    /** What a Filter throws away needs no room, so with one it finds out at the plant. */
    @Override
    protected Halt whyNotStart() {
        return throwsDropsAway() || Movers.hasRoom(outputs) ? Halt.NONE : Halt.NO_ROOM;
    }

    @Override
    protected Halt nothingToDo() {
        return hasTurnedDown() && !sawGrowing ? Halt.FILTER_LEAVES_NOTHING : Halt.NOTHING_RIPE;
    }

    /** The tree it is at comes down whole, whatever its area is now: half of one would never go. */
    @Override
    protected void startOver() {
        super.startOver();
        leftAlone.clear();
        sparedTrees = null;
        sparedSaplings = Set.of();
        sawGrowing = false;
        if (fellingFrom != null) {
            again(fellingFrom);
        }
    }

    /**
     * Somebody else took the foot of the tree it was at; or it stands, and is looked at first. That the foot comes next is
     * not in a save, and with another area since then no log of the tree need be in it.
     */
    @Override
    protected void passBegins(ServerLevel level) {
        sawGrowingNow = worldFilter().isBlank();
        if (fellingFrom == null || !LiveChunks.isThere(level, fellingFrom)) {
            return;
        }
        if (!level.getBlockState(fellingFrom).is(BlockTags.LOGS)) {
            stopFelling();
        } else if (!felling.isEmpty()) {
            again(fellingFrom);
        }
    }

    // ------------------------------------------------------------------ the work

    /** First the saplings of the tree that came down last, where a tick had no room for all of them. */
    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        if (fellingFrom != null && felling.isEmpty()) {
            sow(level);
            setChanged();
            if (!sowing.isEmpty()) {
                return true;
            }
        }
        return super.tickWork(level, pos, state);
    }

    @Override
    protected Outcome work(ServerLevel level, BlockPos pos, BlockState state) {
        if (!isRipe(state)) {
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
            if (!LiveChunks.isThereAround(level, fruit) || !holdsItsFruit(level, pos, state, fruit)) {
                return Outcome.GONE;
            }
            return !letsPlant(level, pos, state) ? Outcome.GONE
                    : take(level, fruit, level.getBlockState(fruit), Blocks.AIR.defaultBlockState(), false);
        }
        if (!letsPlant(level, pos, state)) {
            return Outcome.GONE;
        }
        if (state.is(ModTags.Blocks.HARVESTED_AS_COLUMN)) {
            return cutColumn(level, pos, block);
        }
        if (block instanceof SweetBerryBushBlock) {
            return take(level, pos, state, state.setValue(SweetBerryBushBlock.AGE, 1), true);
        }
        if (CaveVines.hasGlowBerries(state)) {
            return take(level, pos, state, state.setValue(BlockStateProperties.BERRIES, false), true);
        }
        BlockState young = block instanceof CropBlock crop
                ? keepingTheRest(state, crop.getStateForAge(crop.getAge(state)), crop.getStateForAge(0))
                : state.setValue(ageOf(state), ageOf(state).getPossibleValues().stream().min(Integer::compare).orElse(0));
        return take(level, pos, state, young, false);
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
     * @param berries whether the plant stays and only its berries go: no seed comes out of them, and where a
     *                bush of another mod drops itself beside them, the bush stays where it is
     */
    private Outcome take(ServerLevel level, BlockPos pos, BlockState state, BlockState after, boolean berries) {
        FakePlayer placer = standIn(level);
        List<ItemStack> harvest = new ArrayList<>(Block.getDrops(state, level, pos, null, placer, new ItemStack(Items.IRON_HOE)));
        if (after.is(state.getBlock())) {
            if (harvest.isEmpty()) {
                // A plant that gives its fruit only to a hand: to set it back would be to throw the fruit away.
                leaveAlone(leftAlone, level, pos);
                return Outcome.GONE;
            }
            if (berries) {
                leaveTheBush(harvest, state.getBlock().asItem());
            } else {
                ItemStack seed = state.getBlock().getCloneItemStack(level, pos, state);
                for (ItemStack stack : harvest) {
                    if (stack.is(seed.getItem())) {
                        stack.shrink(1);
                        break;
                    }
                }
                harvest.removeIf(ItemStack::isEmpty);
            }
        }
        List<ItemStack> kept = keptOf(harvest);
        if (!hasRoomFor(kept)) {
            return Outcome.NO_ROOM;
        }
        Outcome whyNot = whyNotTake(level, placer, pos, state);
        if (whyNot != null) {
            return whyNot;
        }
        if (kept != harvest) {
            learnWhatGrowsHere(harvest);
        }
        collect(kept);
        // Roots, leaves and kelp stand in water, which stays.
        level.setBlock(pos, after.isAir() ? state.getFluidState().createLegacyBlock() : after, Block.UPDATE_ALL);
        return Outcome.DONE;
    }

    /** A sapling that is thrown away still says what the tree grew from, where neither its place nor its leaves do. */
    private void learnWhatGrowsHere(List<ItemStack> harvest) {
        if (fellingFrom == null || sapling != null) {
            return;
        }
        for (ItemStack stack : harvest) {
            if (isSapling(stack, null)) {
                sapling = BuiltInRegistries.BLOCK.getKey(((BlockItem) stack.getItem()).getBlock());
                return;
            }
        }
    }

    /** What a bush drops, without the bush where there is anything else. One planted with its berry, as the game's own, has no item but that. */
    public static void leaveTheBush(List<ItemStack> harvest, Item bush) {
        if (bush instanceof ItemNameBlockItem) {
            return;
        }
        if (harvest.stream().anyMatch(stack -> !stack.is(bush))) {
            harvest.removeIf(stack -> stack.is(bush));
        }
    }

    /** From the top down to its second block, so that nothing of it falls on the ground. */
    private Outcome cutColumn(ServerLevel level, BlockPos second, Block plant) {
        BlockPos.MutableBlockPos top = second.mutable();
        while (level.getBlockState(top.above()).is(plant)) {
            top.move(Direction.UP);
        }
        for (; top.getY() >= second.getY(); top.move(Direction.DOWN)) {
            if (!hasWorkLeft(level)) {
                return Outcome.MORE;
            }
            Outcome cut = take(level, top.immutable(), level.getBlockState(top), Blocks.AIR.defaultBlockState(), false);
            if (cut != Outcome.DONE) {
                return cut;
            }
        }
        return Outcome.DONE;
    }

    // ------------------------------------------------------------------ trees

    /** As many blocks of the tree as the tick has left, and the saplings after the last of them. */
    private Outcome fell(ServerLevel level, BlockPos foot) {
        if (!foot.equals(fellingFrom)) {
            stopFelling();
            TreeFeller.Tree tree = TreeFeller.treeAt(level, foot, mostLogs());
            if (!tree.isGrown() || !letsTree(level, tree)) {
                return Outcome.GONE;
            }
            List<BlockPos> roots = TreeFeller.rootsOf(level, tree, mostLogs());
            felling.addAll(tree.inOrder(roots));
            fellingFrom = foot;
            sowing.addAll(sownUnder(level, tree, roots));
            Block grows = TreeFeller.saplingOf(tree.leaf());
            sapling = grows == null ? null : BuiltInRegistries.BLOCK.getKey(grows);
        }
        if (blocksLeftAt != level.getGameTime()) {
            blocksLeftAt = level.getGameTime();
            blocksLeft = ServerConfig.valueOr(ServerConfig.HARVESTER_TREE_BLOCKS_PER_TICK, 64);
        }
        while (!felling.isEmpty()) {
            if (blocksLeft-- <= 0 || !hasWorkLeft(level)) {
                return Outcome.MORE;
            }
            BlockPos at = felling.getFirst();
            if (!LiveChunks.isThereAround(level, at)) {
                // Its chunk went meanwhile. The rest when it is back, if no other tree was begun by then.
                return Outcome.GONE;
            }
            if (felling.size() == 1) {
                // While its last foot stands it is still at this tree.
                Outcome cleared = clearRoots(level);
                if (cleared != Outcome.DONE) {
                    return cleared;
                }
            }
            BlockState state = level.getBlockState(at);
            Outcome cut = Outcome.GONE;
            boolean isRoot = TreeFeller.isRoot(state);
            if (state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES) || isRoot) {
                boolean isFoot = felling.size() == 1 || TreeFeller.isFoot(level, at, state);
                cut = take(level, at, state, Blocks.AIR.defaultBlockState(), false);
                if (cut == Outcome.NO_ROOM) {
                    return cut;
                }
                // A root in somebody's claim stays there, and the rest of the tree falls.
                if (cut == Outcome.REFUSED && !isRoot) {
                    if (isFoot) {
                        felling.clear();
                        sow(level);
                    } else {
                        stopFelling();
                    }
                    return cut;
                }
            }
            if (cut != Outcome.DONE) {
                // Somebody else took this one, and the place it stood in.
                sowing.remove(at);
            }
            felling.removeFirst();
        }
        sow(level);
        return Outcome.DONE;
    }

    private void stopFelling() {
        felling.clear();
        fellingFrom = null;
        sapling = null;
        sowing.clear();
    }

    private void remember(BlockPos pos, Block young) {
        ResourceLocation name = BuiltInRegistries.BLOCK.getKey(young);
        if (name.equals(planted.put(pos.immutable(), name))) {
            return;
        }
        if (planted.size() > MOST_PLANTED) {
            planted.remove(planted.keySet().iterator().next());
        }
        setChanged();
    }

    /**
     * A sapling is remembered as it is set and forgotten as it goes, whether the machine runs or not: a cherry it had looked at,
     * swapped for an oak while a signal held it, was sown again for every oak. A tree that grows clears its place without a word,
     * or puts its log there in the same tick. What the machine takes itself it sows again.
     */
    @Override
    protected void changed(BlockPos pos, BlockState state) {
        if (isPlanted(state)) {
            remember(pos, state.getBlock());
            return;
        }
        if (emptiedAt != level.getGameTime()) {
            emptied.clear();
            emptiedAt = level.getGameTime();
        }
        if (state.is(BlockTags.LOGS) || TreeFeller.isRoot(state)) {
            ResourceLocation grewHere = emptied.remove(pos);
            if (grewHere != null) {
                planted.put(pos.immutable(), grewHere);
            }
        } else if ((state.isAir() || state.getBlock() instanceof LiquidBlock) && !sowing.contains(pos)) {
            ResourceLocation gone = planted.remove(pos);
            if (gone != null) {
                emptied.put(pos.immutable(), gone);
                setChanged();
            }
        }
    }

    /**
     * Where it saw saplings under this tree. As many places as its feet say when it saw none, or when its
     * area ends among them and the feet say one it saw: the rest of a square stood outside. The same for two
     * or three of a square, since a tree that grows from one sapling has one. A trunk on roots says the
     * ground under them: that is where it was planted.
     */
    private List<BlockPos> sownUnder(ServerLevel level, TreeFeller.Tree tree, List<BlockPos> roots) {
        BoundingBox feet = BoundingBox.encapsulatingPositions(tree.feet()).orElseThrow();
        BoundingBox under = new BoundingBox(feet.minX(), feet.minY() - (TreeFeller.standsOnRoots(level, tree) ? TreeFeller.DEEPEST_SAPLING : 0), feet.minZ(),
                feet.maxX(), feet.maxY(), feet.maxZ());
        List<BlockPos> seen = planted.keySet().stream().filter(under::isInside).toList();
        boolean sawAll = !seen.isEmpty() && box().isInside(feet.minX(), seen.getFirst().getY(), feet.minZ())
                && box().isInside(feet.maxX(), seen.getFirst().getY(), feet.maxZ());
        List<BlockPos> said = TreeFeller.sownUnder(level, tree, roots);
        boolean partOfSquare = seen.size() > 1 && seen.size() < said.size() && said.containsAll(seen);
        if (sawAll && !partOfSquare) {
            return seen;
        }
        return seen.isEmpty() || seen.stream().anyMatch(said::contains) ? said : seen;
    }

    /**
     * Another tree's roots may have grown through the place this one was planted in. The machine takes them, or says why not;
     * {@code DONE} when none is left and the tick has room for one block more.
     */
    private Outcome clearRoots(ServerLevel level) {
        for (BlockPos at : List.copyOf(sowing)) {
            if (planted.containsKey(at) && LiveChunks.isThereAround(level, at) && TreeFeller.isRoot(level.getBlockState(at))) {
                Outcome cut = take(level, at, level.getBlockState(at), Blocks.AIR.defaultBlockState(), false);
                if (cut == Outcome.NO_ROOM) {
                    return cut;
                }
                if (cut == Outcome.REFUSED) {
                    // It stays, and no sapling fits beside it.
                    sowing.remove(at);
                }
                if (!hasWorkLeft(level)) {
                    return Outcome.MORE;
                }
            }
        }
        return Outcome.DONE;
    }

    /** The next tree, now that nothing of this one stands: as many saplings as the tick has left, the others in the next one. */
    private void sow(ServerLevel level) {
        while (!sowing.isEmpty()) {
            if (!hasWorkLeft(level)) {
                return;
            }
            BlockPos at = sowing.iterator().next();
            sowing.remove(at);
            if (LiveChunks.isThereAround(level, at) && level.getBlockState(at).canBeReplaced()) {
                worked();
                replant(level, at);
            }
        }
        stopFelling();
    }

    /**
     * A sapling of the same tree where one stood: out of the slots if one is there, and otherwise all
     * the same, since the tree stood on one. It is the kind that was seen there, or the one the leaves
     * say; for a tree of which neither is known, any sapling the machine holds. What the tick itself gave
     * lies in no slot yet and is looked at first.
     */
    private void replant(ServerLevel level, BlockPos foot) {
        Block grows = blockOf(planted.getOrDefault(foot, sapling));
        ItemStack fresh = freshSapling(grows);
        int slot = fresh.isEmpty() ? slotWithSapling(grows) : -1;
        if (grows == null && (slot >= 0 || !fresh.isEmpty())) {
            grows = ((BlockItem) (fresh.isEmpty() ? outputs.getStackInSlot(slot) : fresh).getItem()).getBlock();
        }
        if (grows == null) {
            return;
        }
        if (!TreeFeller.plant(level, standIn(level), foot, grows)) {
            return;
        }
        if (!fresh.isEmpty()) {
            fresh.shrink(1);
            made.removeIf(ItemStack::isEmpty);
        } else if (slot >= 0) {
            outputs.extractItem(slot, 1, false);
        }
    }

    private static @Nullable Block blockOf(@Nullable ResourceLocation kind) {
        return kind == null ? null : BuiltInRegistries.BLOCK.getOptional(kind).orElse(null);
    }

    /** Whether it is a sapling of this kind, or with no kind said any sapling at all. */
    private static boolean isSapling(ItemStack stack, @Nullable Block grows) {
        return stack.getItem() instanceof BlockItem item && (grows == null ? stack.is(ItemTags.SAPLINGS) : item.getBlock() == grows);
    }

    private ItemStack freshSapling(@Nullable Block grows) {
        for (ItemStack stack : made) {
            if (isSapling(stack, grows)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private int slotWithSapling(@Nullable Block grows) {
        for (int slot = 0; slot < outputs.getSlots(); slot++) {
            if (isSapling(outputs.getStackInSlot(slot), grows)) {
                return slot;
            }
        }
        return -1;
    }

    /** A tree that comes down over several ticks is sown at its end, with a sapling its first leaves gave. */
    @Override
    protected boolean needsStill(ItemStack stack) {
        return fellingFrom != null && isSapling(stack, sapling == null ? null : BuiltInRegistries.BLOCK.getOptional(sapling).orElse(null));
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
        if (!sowing.isEmpty()) {
            tag.putLongArray(KEY_SOW, sowing.stream().mapToLong(BlockPos::asLong).toArray());
        }
        if (!planted.isEmpty()) {
            Map<String, List<Long>> kinds = new TreeMap<>();
            planted.forEach((at, kind) -> kinds.computeIfAbsent(kind.toString(), none -> new ArrayList<>()).add(at.asLong()));
            CompoundTag saplings = new CompoundTag();
            kinds.forEach(saplings::putLongArray);
            tag.put(KEY_PLANTED, saplings);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stopFelling();
        planted.clear();
        if (wasElsewhere(tag)) {
            return;
        }
        fellingFrom = tag.contains(KEY_FOOT) ? BlockPos.of(tag.getLong(KEY_FOOT)) : null;
        for (long at : tag.getLongArray(KEY_FELLING)) {
            felling.add(BlockPos.of(at));
        }
        for (long at : tag.getLongArray(KEY_SOW)) {
            sowing.add(BlockPos.of(at));
        }
        CompoundTag saplings = tag.getCompound(KEY_PLANTED);
        for (String kind : saplings.getAllKeys()) {
            ResourceLocation name = ResourceLocation.tryParse(kind);
            for (long at : name == null ? new long[0] : saplings.getLongArray(kind)) {
                planted.put(BlockPos.of(at), name);
            }
        }
        sapling = tag.contains(KEY_SAPLING) ? ResourceLocation.tryParse(tag.getString(KEY_SAPLING)) : null;
    }
}
