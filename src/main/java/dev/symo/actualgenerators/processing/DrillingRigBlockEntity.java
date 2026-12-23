package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.EnergyTier;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.menu.ChemicalPlantMenu;
import dev.symo.actualgenerators.processing.PlantShape.Part;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.MultiblockRecipeInput;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import dev.symo.actualgenerators.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Drilling Rig ({@code design/new-machines.md} section 4): a derrick that brings up raw ore
 * from under the bedrock, one, four or nine at a time, for FE and Drilling Mud
 * ({@code actualgenerators:drilling}). It never runs dry.
 *
 * <p>It drills down first, a block a second at its usual FE, from where its floor stands to the
 * bottom of the world. No block is touched: the depth is a number it keeps, and a rig broken and
 * placed again starts at the top. What comes up is the chunk's own ({@link ChunkOres}), in turn,
 * each ore as often as its share. Rigs whose pipes go down in one chunk share what one of them
 * would bring up, as Spawner Siphons share a spawner: each lot takes as many times as long as
 * there are rigs at work there when it starts, at that many times less FE a tick.
 */
public class DrillingRigBlockEntity extends ShapedPlantBlockEntity {
    private static final String KEY_DEPTH = "Depth";
    private static final String KEY_BORE = "Bore";
    private static final String KEY_TURN = "Turn";
    /** How often a rig at work is felt in the ground by the Growth Chambers round it. */
    private static final int RUMBLE_TICKS = 40;

    /** Blocks drilled so far. */
    private int depth;
    /** The share of the next block that is drilled, in parts of {@link #WHOLE_OPERATION}. */
    private int bore;
    /** Which of the ores comes up next: a place in {@link ChunkOres#order}. */
    private int turn;
    @NotSaved("a clock: the first working tick after a load rumbles")
    private long rumblesAt;

    /** The chunk's ores and their order, for the recipes they were worked out from. */
    @NotSaved("worked out from the world's seed and the recipes on the first tick")
    private @Nullable List<ChunkOres.Ore> ores;
    @NotSaved("worked out with the ores")
    private int[] order = new int[0];
    @NotSaved("which recipes the ores were worked out from")
    private @Nullable RecipeManager oresOf;
    @NotSaved("which chunk the ores were worked out for")
    private @Nullable ChunkPos oresUnder;
    @NotSaved("which shares of the config the ores were worked out with")
    private List<Integer> oresShared = List.of();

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
        return EnergyTier.perTick(ServerConfig.RIG_ENERGY_TIER, 4);
    }

    @Override
    public PlantShape shape(int stop) {
        return PlantShape.rig(stop);
    }

    @Override
    protected int controllerHeight() {
        return 0;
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
        if (ores == null || oresOf != recipes || !chunk.equals(oresUnder) || !shares.equals(oresShared)) {
            ores = ChunkOres.under(level, chunk);
            order = ChunkOres.order(ores);
            oresShared = shares;
            oresOf = recipes;
            oresUnder = chunk;
        }
        return ores;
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
        setChanged();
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
        return why == Halt.NO_INPUT || why == Halt.NO_RECIPE ? Halt.NO_MUD : why;
    }

    @Override
    public int[] rateFor(int beam) {
        return new int[]{1, level instanceof ServerLevel server ? rigsHere(server) : 1};
    }

    @Override
    protected void delivered(ServerLevel level) {
        // A batch that was under way when the rig was loaded ends before anything asked for the ores.
        ores(level);
        turn = order.length == 0 ? 0 : Math.floorMod(turn + 1, order.length);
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
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        depth = tag.getInt(KEY_DEPTH);
        bore = tag.getInt(KEY_BORE);
        turn = tag.getInt(KEY_TURN);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.actualgenerators.drilling_rig");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ChemicalPlantMenu(ModMenus.DRILLING_RIG.get(), containerId, playerInventory, this);
    }
}
