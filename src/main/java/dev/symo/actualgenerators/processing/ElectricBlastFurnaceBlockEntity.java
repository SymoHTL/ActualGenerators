package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.EnergyTier;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.Remainders;
import dev.symo.actualgenerators.machine.SavedCount;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchItemView;
import dev.symo.actualgenerators.machine.multiblock.HatchIntake;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.menu.ElectricBlastFurnaceMenu;
import dev.symo.actualgenerators.recipe.BlastSmeltingRecipe;
import dev.symo.actualgenerators.recipe.MultiblockRecipeInput;
import dev.symo.actualgenerators.recipe.Shortfall;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModRecipes;
import dev.symo.actualgenerators.registry.ModSounds;
import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The second furnace: the Crude Blast Furnace's recipes on FE, plus what needs more heat than
 * coal gives.
 *
 * <p><b>The shape</b> is one slider with three stops, the Tesla Array's way: stop N is a box
 * {@code 2N+1} square and {@code 2N+3} tall, casing in its bottom and top course, and between
 * them whole courses of Refractory Bricks and heating coils in turn, a brick course first, so stop
 * N has N rings of coil. Hatches and the controller stand in the casing courses.
 *
 * <p><b>Heat</b> is the worst coil's ({@link HeatingCoilBlock#heat()}), looked at whenever the
 * structure is validated. A recipe runs where its heat is at most the furnace's, and an operation
 * takes the recipe's ticks times the recipe's heat over the furnace's: a hotter furnace is
 * faster, never cheaper. FE is drawn every working tick, the furnace's energy tier
 * ({@link EnergyTier}) times the lot on copper coils and more on hotter ones by the ratio of the
 * heats, so an item costs the same FE on any coil.
 *
 * <p><b>Smelting</b>: set to it, it does a plain furnace's recipes instead of its own, a lot of one kind at a time
 * ({@link PlainSmelting}), at the first heat: on hotter coils faster, for the same FE an item.
 *
 * <p><b>Upgrades</b>: the one controller that takes the four upgrade items.
 * Speed and overclock shorten an operation as on any machine, at the chassis' superlinear FE;
 * stack upgrades multiply the lot the interior already is. No tier.
 *
 * <p>Consume first, as the crude furnace: the charge leaves the input hatches when a lot starts,
 * the products land in the output hatches when it ends, room is reserved first. Without FE the
 * lot waits where it is and loses nothing. A lot is priced at the heat it started at, so a coil
 * swapped while it runs changes neither its FE nor its ticks; and the controller broken before
 * the work is done gives back the charge, not the products, which FE has not yet paid for. No fluid in any recipe yet (call 8 a), so no fluid
 * hatch: a door to nothing.
 */
public class ElectricBlastFurnaceBlockEntity extends LotMachineBlockEntity implements BlastFurnace {
    private static final String KEY_PENDING = "Pending";
    private static final String KEY_PROGRESS = "Progress";
    private static final String KEY_LOT = "Lot";
    private static final String KEY_LOT_TICKS = "LotTicks";
    private static final String KEY_HEAT = "Heat";
    private static final String KEY_LOT_HEAT = "LotHeat";
    private static final String KEY_CHARGE = "Charge";

    /** The worst coil's heat as of the last look at the structure; zero while nothing stands. */
    private int heat;
    /** The heat the running lot started at, which prices it to its end; zero between lots. */
    private int lotHeat;
    /** Its own recipes, or a plain furnace's. */
    private final PlainSmelting smelting = new PlainSmelting(() -> {
        wake();
        setChanged();
    });

    public ElectricBlastFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ELECTRIC_BLAST_FURNACE.get(), pos, state,
                () -> ServerConfig.valueOr(ServerConfig.EBF_CAPACITY, 400_000L));
    }

    // ------------------------------------------------------------------ the shape

    /** Blocks across at a stop. */
    public static int side(int stop) {
        return 2 * stop + 1;
    }

    /** Blocks tall at a stop: two more than across, so the coil rings are one per stop. */
    public static int tall(int stop) {
        return 2 * stop + 3;
    }

    /** Items inside a box of this stop: the lot before stack upgrades. */
    public static int interiorAt(int stop) {
        int inside = side(stop) - 2;
        return inside * inside * (tall(stop) - 2);
    }

    @Override
    public int sideAt(int stop) {
        return side(stop);
    }

    @Override
    public int tallAt(int stop) {
        return tall(stop);
    }

    /** Casing at the bottom and the top, brick and coil courses between, air inside. */
    @Override
    public Requirement requirementAt(BlockPos min, BlockPos max, BlockPos pos) {
        if (!Structure.onSurface(min, max, pos)) {
            return Requirement.INTERIOR;
        }
        return pos.getY() == min.getY() || pos.getY() == max.getY() ? Requirement.SHELL : Requirement.SPECIAL;
    }

    /** A coil course is every second one up from the casing, the first brick. */
    private static boolean coilCourse(BlockPos min, BlockPos pos) {
        return (pos.getY() - min.getY()) % 2 == 0;
    }

    @Override
    public @Nullable Block specialCasing() {
        return ModBlocks.COPPER_HEATING_COIL.get();
    }

    /** What the hologram and a build lay: the first grade of coil in a coil course, brick in the rest. */
    @Override
    public @Nullable Block specialCasing(BlockPos min, BlockPos max, BlockPos pos) {
        return coilCourse(min, pos) ? ModBlocks.COPPER_HEATING_COIL.get() : ModBlocks.REFRACTORY_BRICKS.get();
    }

    /** A coil course takes any grade of coil; the worst one standing is the furnace's heat. */
    @Override
    public boolean specialAccepts(BlockPos min, BlockPos max, BlockPos pos, BlockState state) {
        if (coilCourse(min, pos)) {
            return state.is(ModTags.Blocks.HEATING_COILS);
        }
        return super.specialAccepts(min, max, pos, state);
    }

    /** Energy in, items both ways, and redstone. */
    @Override
    public boolean acceptsHatch(HatchKind kind, HatchDirection direction) {
        return switch (kind) {
            case ENERGY -> direction == HatchDirection.INPUT;
            case ITEM, REDSTONE -> true;
            default -> false;
        };
    }

    /** Its hatches pull what the recipes at the worst coil's heat take, in their ratio, or whatever a furnace smelts. */
    @Override
    protected HatchIntake buildIntake(ServerLevel level) {
        if (smelting.isOn()) {
            return HatchIntake.anyOf(PlainSmelting.intake(level));
        }
        int heat = heat();
        return HatchIntake.recipes(HatchIntake.ingredientsOf(level, ModRecipes.BLAST_SMELTING.get(),
                recipe -> recipe.runsAt(heat), BlastSmeltingRecipe::ingredients));
    }

    /** Nought for smelting, which takes the same at every heat; no furnace with coils in it is at nought. */
    @Override
    protected int intakeKey() {
        return smelting.isOn() ? 0 : heat();
    }

    // ------------------------------------------------------------------ its own recipes, or a plain furnace's

    @Override
    public BlastMode mode() {
        return smelting.mode();
    }

    @Override
    public void setMode(BlastMode mode) {
        smelting.setMode(mode);
    }

    /** Between lots: a mode a click passed through would melt what the mode after it wanted for something else. */
    @Override
    protected boolean waitsWhileItIsSet() {
        return lot == 0;
    }

    @Override
    public List<String> learned() {
        return smelting.learned();
    }

    @Override
    public void applyLearned(List<String> learned) {
        smelting.applyLearned(learned);
    }

    /** Ticks a lot of plain smelting takes at this heat, before upgrades: a part of one counts whole, so no item is cheaper for it. */
    public static int smeltingTicksAt(int heat) {
        return Math.ceilDiv(ServerConfig.valueOr(ServerConfig.EBF_SMELTING_TICKS, 20), Math.max(1, heat));
    }

    // ------------------------------------------------------------------ heat

    public int heat() {
        return heat;
    }

    /** Every validation, a coil swapped for another grade included: the worst coil's heat. */
    @Override
    protected void onStructureValidated(ServerLevel level) {
        int found = worstCoil(level);
        if (found != heat) {
            heat = found;
            setChanged();
        }
    }

    /** At most three courses of 24 at the largest stop, and only when the structure is looked at. */
    private int worstCoil(ServerLevel level) {
        Structure box = structure();
        if (box == null) {
            return 0;
        }
        BlockPos min = box.min();
        BlockPos max = box.max();
        int worst = Integer.MAX_VALUE;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = min.getY() + 2; y < max.getY(); y += 2) {
            for (int x = min.getX(); x <= max.getX(); x++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    if (x != min.getX() && x != max.getX() && z != min.getZ() && z != max.getZ()) {
                        continue;
                    }
                    BlockState state = level.getBlockState(cursor.set(x, y, z));
                    if (state.getBlock() instanceof HeatingCoilBlock coil) {
                        worst = Math.min(worst, coil.heat());
                    } else if (state.is(ModTags.Blocks.HEATING_COILS)) {
                        // One a pack put into the tag: as good as the first grade, or a furnace made of them stood and stayed cold.
                        worst = Math.min(worst, ModBlocks.COPPER_HEATING_COIL.get().heat());
                    }
                }
            }
        }
        return worst == Integer.MAX_VALUE ? 0 : worst;
    }

    // ------------------------------------------------------------------ work

    /** FE a tick for one item on copper coils, before upgrades: the furnace's energy tier. */
    public static int energyPerItemTickOnCopper() {
        return EnergyTier.perTick(ServerConfig.EBF_ENERGY_TIER, 3);
    }

    /** FE a tick for one item at this heat (the running lot's own), before upgrades. */
    @Override
    protected int baseEnergyPerTick() {
        return energyPerItemTickAt(lot > 0 ? lotHeat : heat);
    }

    /** The same for a furnace of the given heat: the hotter, the more a tick and the fewer ticks. */
    public static int energyPerItemTickAt(int heat) {
        int copper = Math.max(1, ServerConfig.valueOr(ServerConfig.EBF_COPPER_COIL_HEAT, 2));
        return (int) Math.min(Integer.MAX_VALUE, (long) energyPerItemTickOnCopper() * Math.max(1, heat) / copper);
    }

    /**
     * Ticks a recipe's operation takes here before upgrades: its ticks times its heat over the
     * furnace's, so a hotter furnace is faster and an item costs the same FE on any coil.
     */
    public int lotTicksFor(int recipeTicks, int recipeHeat) {
        return ticksAtHeat(recipeTicks, recipeHeat, heat);
    }

    /** The same on a furnace of the given heat, before upgrades. */
    public static int ticksAtHeat(int recipeTicks, int recipeHeat, int heat) {
        return (int) Math.clamp((long) recipeTicks * recipeHeat / Math.max(1, heat), 1, Integer.MAX_VALUE);
    }

    @Override
    public WorkSound workSound() {
        return WorkSound.of(ModSounds.ELECTRIC_FURNACE_WORK, 0.7F);
    }

    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        if (isFormed() && heat <= 0) {
            return stop(Halt.NO_HEAT);
        }
        return super.tickWork(level, pos, state);
    }

    /**
     * Finds a recipe at or under the furnace's heat that the charge in the input hatches covers,
     * takes the biggest lot the box, the charge and the room in the output hatches allow, and
     * starts the clock.
     */
    @Override
    protected boolean commit(ServerLevel level) {
        HatchItemView hatches = inputItems();
        MultiblockRecipeInput input = MultiblockRecipeInput.of(hatches, 0, hatches.getSlots(), List.of());
        if (smelting.isOn()) {
            Halt why = smelting.begin(level, input, (takes, makes) -> start(hatches, input, takes, makes, smeltingTicksAt(heat)));
            return why == Halt.NONE || stop(why != Halt.NO_RECIPE ? why : whyNothingMatches(input, () -> Shortfall.NOTHING_FITS));
        }
        // What stopped the recipe that came nearest to starting: the furnace says it when none starts.
        Halt why = null;
        for (RecipeHolder<BlastSmeltingRecipe> holder : level.getRecipeManager()
                .getRecipesFor(ModRecipes.BLAST_SMELTING.get(), input, level)) {
            BlastSmeltingRecipe recipe = holder.value();
            if (!recipe.runsAt(heat)) {
                if (why == null && recipe.itemsOnly()) {
                    why = Halt.TOO_COLD;
                }
                continue;
            }
            Halt inTheWay = start(hatches, input, recipe.ingredients(), recipe.results(), lotTicksFor(recipe.ticks(), recipe.heat()));
            if (inTheWay == Halt.NONE) {
                return true;
            }
            // A recipe it could run, had it room, says more than one it is too cold for.
            if (why == null || why == Halt.TOO_COLD) {
                why = inTheWay;
            }
        }
        return stop(why != null ? why : whyNothingMatches(input, () -> Shortfall.of(input, level.getRecipeManager()
                .getAllRecipesFor(ModRecipes.BLAST_SMELTING.get()).stream().map(RecipeHolder::value).filter(BlastSmeltingRecipe::itemsOnly))));
    }

    /** Takes the biggest lot there is room for and starts the clock; {@link Halt#NONE} then, else why it has no room. */
    private Halt start(HatchItemView hatches, MultiblockRecipeInput input, List<SizedIngredient> takes, List<ItemStack> makes, int ticks) {
        List<ItemStack> leaving = Remainders.with(makes, takes);
        int batch = roomFor(leaving, Math.min(maxBatch(), input.coverage(takes, List.of())));
        if (batch <= 0) {
            return whyNoRoom(leaving, List.of());
        }
        items.start(hatches, takes, makes, batch);
        lot = batch;
        lotHeat = heat;
        progress = 0;
        lotTicks = ticks;
        return Halt.NONE;
    }

    @Override
    protected void delivered(ServerLevel level) {
        lotHeat = 0;
    }

    // ------------------------------------------------------------------ menu

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ElectricBlastFurnaceMenu(containerId, playerInventory, this);
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        items.save(tag, KEY_PENDING, KEY_CHARGE, registries);
        smelting.save(tag);
        tag.putInt(KEY_LOT_HEAT, lotHeat);
        tag.putInt(KEY_PROGRESS, progress);
        tag.putInt(KEY_LOT, lot);
        tag.putInt(KEY_LOT_TICKS, lotTicks);
        tag.putInt(KEY_HEAT, heat);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        // Before the chassis loads: it sizes the buffer, and a lot of a larger box needs a larger one.
        lot = SavedCount.of(tag, KEY_LOT);
        super.loadAdditional(tag, registries);
        items.load(tag, KEY_PENDING, KEY_CHARGE, registries);
        smelting.load(tag);
        lotHeat = tag.getInt(KEY_LOT_HEAT);
        progress = SavedCount.of(tag, KEY_PROGRESS);
        lotTicks = SavedCount.of(tag, KEY_LOT_TICKS);
        heat = tag.getInt(KEY_HEAT);
    }
}
