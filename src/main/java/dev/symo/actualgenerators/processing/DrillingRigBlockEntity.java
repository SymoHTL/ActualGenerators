package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.item.OreMapItem;
import dev.symo.actualgenerators.machine.CardContents;
import dev.symo.actualgenerators.machine.EnergyTier;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.SavedCount;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.machine.multiblock.DrillPipeBlock;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.menu.DrillingRigMenu;
import dev.symo.actualgenerators.processing.PlantShape.Part;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.MultiblockRecipeInput;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;

/**
 * The Drilling Rig: a derrick that brings up raw ore
 * from under the bedrock, one, four or nine at a time, for FE and Drilling Mud
 * ({@code actualgenerators:drilling}). It never runs dry.
 *
 * <p>It drills down first, a block a second at its usual FE, from where its floor stands to the
 * bottom of the world. No block is touched: the depth is a number it keeps, and a rig broken and
 * placed again starts at the top. What comes up is the chunk's own ({@link ChunkOres}), in turn,
 * each ore as often as its share. Rigs whose pipes go down in one chunk share what one of them
 * would bring up, as Spawner Siphons share a spawner: each lot takes as many times as long as
 * there are rigs at work there when it starts, at that many times less FE a tick.
 *
 * <p>Three slots of its own hold Ore Maps ({@link OreMapItem}): each makes its ore a larger part of the turn from the next
 * batch on ({@link ChunkOres#mapped}). They are set by hand and by nothing else, for what a rig brings up is a choice like
 * its upgrades and no material: the hatches never see them.
 */
public class DrillingRigBlockEntity extends ShapedPlantBlockEntity {
    private static final String KEY_DEPTH = "Depth";
    private static final String KEY_BORE = "Bore";
    private static final String KEY_TURN = "Turn";
    private static final String KEY_MAPS = "Maps";
    /** How many Ore Maps a rig takes. */
    public static final int MAPS = 3;
    /** How often a rig at work is felt in the ground by the Growth Chambers round it. */
    private static final int RUMBLE_TICKS = 40;

    /** Blocks drilled so far. */
    private int depth;
    /** The share of the next block that is drilled, in parts of {@link #WHOLE_OPERATION}. */
    private int bore;
    /** Which of the ores comes up next: a place in {@link ChunkOres#order}. */
    private int turn;
    private final ItemStackHandler maps = slots(MAPS, 1, stack -> stack.is(ModItems.ORE_MAP.get()));
    @NotSaved("a clock: the first working tick after a load rumbles")
    private long rumblesAt;

    /** The chunk's ores with the maps' weight on them, and their order; null where one of what they come from changed. */
    @NotSaved("worked out from the world's seed, the recipes and the maps on the first tick")
    private @Nullable List<ChunkOres.Ore> ores;
    @NotSaved("worked out with the ores")
    private int[] order = new int[0];
    @NotSaved("which recipes the ores were worked out from")
    private @Nullable RecipeManager oresOf;
    @NotSaved("which chunk the ores were worked out for")
    private @Nullable ChunkPos oresUnder;
    @NotSaved("which shares of the config the ores were worked out with")
    private List<Integer> oresShared = List.of();
    @NotSaved("which bonus of the config the maps were weighed with")
    private double oresMapped;
    @NotSaved("the tick a window last asked for the ores in")
    private long oresAskedAt;

    public DrillingRigBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DRILLING_RIG.get(), pos, state,
                () -> ServerConfig.valueOr(ServerConfig.RIG_CAPACITY, 4_000_000L));
    }

    @Override
    public ChemicalRecipe.Kind recipeKind() {
        return ChemicalRecipe.Kind.DRILLING;
    }

    @Override
    public int energyPerOperationTick() {
        return EnergyTier.perTick(ServerConfig.RIG_ENERGY_TIER, 3);
    }

    @Override
    public PlantShape shape(int stop) {
        return PlantShape.rig(stop);
    }

    @Override
    public Block shellCasing() {
        return ModBlocks.EXTREME_TEMPERATURE_CASING.get();
    }

    @Override
    public Block ownBlock() {
        return ModBlocks.DERRICK_FRAME.get();
    }

    @Override
    protected Block blockOf(Part part) {
        return part == Part.PIPE ? ModBlocks.DRILL_PIPE.get() : ownBlock();
    }

    /** The string stands upright, whichever way its lengths were put down, and wears a collar where floor or beams go all round it. */
    @Override
    protected BlockState shellState(Structure box, BlockPos pos, BlockState state, boolean formed) {
        if (!state.is(ModBlocks.DRILL_PIPE.get())) {
            return state;
        }
        boolean held = formed && partAt(box.min(), box.max(), pos.west()) != null;
        BlockState upright = formed ? state.setValue(DrillPipeBlock.AXIS, Direction.Axis.Y) : state;
        return upright.setValue(DrillPipeBlock.COLLAR, held);
    }

    /** Mud goes in and ore comes out. */
    @Override
    public boolean acceptsHatch(HatchKind kind, HatchDirection direction) {
        return super.acceptsHatch(kind, direction) && (kind != HatchKind.FLUID || direction == HatchDirection.INPUT)
                && (kind != HatchKind.ITEM || direction == HatchDirection.OUTPUT);
    }

    // ------------------------------------------------------------------ what lies below

    /** The chunk its pipe goes down in, which a wide derrick on a border may not stand in itself. */
    public ChunkPos chunkBelow() {
        return new ChunkPos(worldPosition.relative(facing(getBlockState()).getOpposite(), sideAt(stop()) / 2));
    }

    private List<ChunkOres.Ore> ores(ServerLevel level) {
        ChunkPos chunk = chunkBelow();
        RecipeManager recipes = level.getRecipeManager();
        List<Integer> shares = ChunkOres.shares();
        double bonus = mapBonus();
        if (ores == null || oresOf != recipes || !chunk.equals(oresUnder) || !shares.equals(oresShared) || bonus != oresMapped) {
            ores = ChunkOres.mapped(ChunkOres.under(level, chunk), IntStream.range(0, MAPS).mapToObj(maps::getStackInSlot).toList(), bonus);
            order = ChunkOres.order(ores);
            oresShared = shares;
            oresMapped = bonus;
            oresOf = recipes;
            oresUnder = chunk;
        }
        return ores;
    }

    /**
     * What lies under a rig that stands, each ore with the share it has now; nothing where none stands or on the client. A
     * window asks a dozen times a tick: whether the recipes or the config changed is looked at once.
     */
    public List<ChunkOres.Ore> oresBelow() {
        if (!isFormed() || !(level instanceof ServerLevel server)) {
            return List.of();
        }
        if (ores == null || oresAskedAt != server.getGameTime()) {
            oresAskedAt = server.getGameTime();
            return ores(server);
        }
        return ores;
    }

    public ItemStackHandler maps() {
        return maps;
    }

    @Override
    protected void onCard(CardContents card) {
        super.onCard(card);
        card.stays("maps", maps);
    }

    /** What an Ore Map in one of the slots does. */
    public enum MapState {
        /** No map, or no rig that stands. */
        NONE,
        /** Its ore comes up more often. */
        FOUND,
        /** Its ore is not under this chunk: it does nothing. */
        NOT_BELOW,
        /** The server's config gives a map no bonus: no map does anything. */
        OFF;

        private static final MapState[] VALUES = values();

        /** @param below the ores under a rig that stands; @param bonus what the config says a map adds */
        public static MapState of(ItemStack map, List<ChunkOres.Ore> below, double bonus) {
            if (bonus <= 0) {
                return OFF;
            }
            return map.isEmpty() ? NONE : below.stream().anyMatch(ore -> ChunkOres.isOn(map, ore)) ? FOUND : NOT_BELOW;
        }

        public static MapState byOrdinal(int ordinal) {
            return ordinal >= 0 && ordinal < VALUES.length ? VALUES[ordinal] : NONE;
        }
    }

    public MapState mapState(int slot) {
        return isFormed() ? MapState.of(maps.getStackInSlot(slot), oresBelow(), mapBonus()) : MapState.NONE;
    }

    private static double mapBonus() {
        return ServerConfig.valueOr(ServerConfig.RIG_ORE_MAP_BONUS, 1.0);
    }

    /** A map went in or out: the ores are weighed again before the next batch. */
    @Override
    protected void contentsChanged() {
        ores = null;
        super.contentsChanged();
    }

    /** Blocks between the rig's floor and the bottom of the world. */
    public int depthToBedrock() {
        return level == null ? 0 : Math.max(0, worldPosition.getY() - level.getMinBuildHeight());
    }

    public int depth() {
        return Math.min(depth, depthToBedrock());
    }

    private boolean goingDown() {
        return isFormed() && lot() == 0 && depth < depthToBedrock();
    }

    /**
     * Every rig with its pipe in this rig's chunk and a batch in hand or on the way, this one with
     * them. One held in the middle of a batch counts: held as the other starts, it gave that one
     * the whole chunk for a batch.
     */
    private int rigsHere(ServerLevel level) {
        ChunkPos chunk = chunkBelow();
        int rigs = 1;
        for (var controller : loadedControllers(level)) {
            if (controller != this && controller instanceof DrillingRigBlockEntity rig && rig.isFormed()
                    && (rig.atWork() || rig.isWorking() && !rig.goingDown()) && rig.chunkBelow().equals(chunk)) {
                rigs++;
            }
        }
        return rigs;
    }

    // ------------------------------------------------------------------ work

    @Override
    public WorkSound workSound() {
        return WorkSound.of(ModSounds.RIG_WORK, 0.7F);
    }

    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        boolean worked;
        if (isFormed() && lot() == 0 && ores(level).isEmpty()) {
            worked = stop(Halt.NO_ORE);
        } else {
            worked = goingDown() ? drillDown() : super.tickWork(level, pos, state);
        }
        if (worked && level.getGameTime() >= rumblesAt) {
            rumblesAt = level.getGameTime() + RUMBLE_TICKS;
            level.gameEvent(GameEvent.BLOCK_ACTIVATE, pos, GameEvent.Context.of(state));
        }
        return worked;
    }

    private boolean drillDown() {
        if (!pay(currentEnergyPerTick(maxBatch()))) {
            return stop(whyUnpaid());
        }
        bore += tickOf(ServerConfig.valueOr(ServerConfig.RIG_TICKS_PER_BLOCK, 20));
        if (bore >= WHOLE_OPERATION) {
            bore = 0;
            depth++;
            strike(ModSounds.RIG_CLANK, 0.7F, 1.0F);
        }
        changedWithin();
        return true;
    }

    /** The ore whose turn it is, and no other: a rig that skipped the one with no room would never bring its share up. */
    @Override
    protected List<RecipeHolder<ChemicalRecipe>> matching(ServerLevel level, MultiblockRecipeInput input) {
        List<ChunkOres.Ore> below = ores(level);
        if (below.isEmpty()) {
            return List.of();
        }
        RecipeHolder<ChemicalRecipe> next = below.get(order[Math.floorMod(turn, order.length)]).recipe();
        return next.value().matches(input, level) && hasDoorsFor(next.value()) ? List.of(next) : List.of();
    }

    @Override
    protected Halt whyNothingToRun(ServerLevel level, MultiblockRecipeInput input) {
        Halt why = super.whyNothingToRun(level, input);
        return why == Halt.NO_INPUT || why == Halt.NO_RECIPE || why == Halt.INGREDIENT_MISSING ? Halt.NO_MUD : why;
    }

    @Override
    public int[] rateFor(long beam) {
        return new int[]{1, level instanceof ServerLevel server ? rigsHere(server) : 1};
    }

    @Override
    protected void delivered(ServerLevel level) {
        // A batch that was under way when the rig was loaded ends before anything asked for the ores.
        ores(level);
        turn = order.length == 0 ? 0 : Math.floorMod(turn + 1, order.length);
    }

    /** On the way down it is the ground that says how long it takes. */
    @Override
    public int ticksLeft() {
        return goingDown() ? 0 : super.ticksLeft();
    }

    @Override
    public double progressFraction() {
        return goingDown() ? (depth + shareDone(bore)) / depthToBedrock() : super.progressFraction();
    }

    @Override
    public Note note() {
        return goingDown() ? Note.DRILLING_DOWN : rateDown() > 1 ? Note.SHARED : Note.NONE;
    }

    @Override
    public int noteFirst() {
        return goingDown() ? depth() : rateDown();
    }

    @Override
    public int noteSecond() {
        return depthToBedrock();
    }

    // ------------------------------------------------------------------ persistence and window

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(KEY_DEPTH, depth);
        tag.putInt(KEY_BORE, bore);
        tag.putInt(KEY_TURN, turn);
        tag.put(KEY_MAPS, maps.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        depth = SavedCount.of(tag, KEY_DEPTH);
        bore = SavedCount.of(tag, KEY_BORE);
        turn = SavedCount.of(tag, KEY_TURN);
        OversizedStacks.load(tag, KEY_MAPS, maps, registries);
        ores = null;
    }

    @Override
    protected void takeContents(Consumer<ItemStack> to) {
        super.takeContents(to);
        takeAll(maps, to);
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new DrillingRigMenu(containerId, playerInventory, this);
    }
}
