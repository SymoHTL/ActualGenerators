package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.EnergyTier;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.SidedEnergyWrapper;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchItemView;
import dev.symo.actualgenerators.machine.multiblock.HatchIntake;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.menu.ElectricBlastFurnaceMenu;
import dev.symo.actualgenerators.recipe.BlastSmeltingRecipe;
import dev.symo.actualgenerators.recipe.MultiblockRecipeInput;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModRecipes;
import dev.symo.actualgenerators.registry.ModSounds;
import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The second furnace (Symo's picks: {@code design/electric-blast-furnace.md}, section 8): the
 * Crude Blast Furnace's recipes on FE, plus what needs more heat than coal gives.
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
 * <p><b>Upgrades</b>: the one controller that takes the four upgrade items (Symo, call 3 b).
 * Speed and overclock shorten an operation as on any machine, at the chassis' superlinear FE;
 * stack upgrades multiply the lot the interior already is. No tier.
 *
 * <p>Consume first, as the crude furnace: the charge leaves the input hatches when a lot starts,
 * the products land in the output hatches when it ends, room is reserved first. Without FE the
 * lot waits where it is and loses nothing. A lot is priced at the heat it started at, so a coil
 * swapped while it runs changes neither its FE nor its ticks; and the controller broken before
 * the work is done gives back the charge, not the products, which FE has not yet paid for. No fluid in any recipe yet (call 8 a), so no fluid
 * hatch: a door to nothing, like an item output hatch on the Annihilation Furnace.
 */
public class ElectricBlastFurnaceBlockEntity extends MultiblockControllerBlockEntity implements MenuProvider {
    /** The slider's stops. */
    public static final int MIN_STOP = 1;
    public static final int MAX_STOP = 3;

    private static final String KEY_PENDING = "Pending";
    private static final String KEY_PROGRESS = "Progress";
    private static final String KEY_LOT = "Lot";
    private static final String KEY_LOT_TICKS = "LotTicks";
    private static final String KEY_HEAT = "Heat";
    private static final String KEY_LOT_HEAT = "LotHeat";
    private static final String KEY_CHARGE = "Charge";

    /** What the running lot will put in the output hatches when it ends; empty between lots. */
    private final List<ItemStack> pending = new ArrayList<>();
    /** What the running lot took from the input hatches, until its work is done; then empty. */
    private final List<ItemStack> charge = new ArrayList<>();
    private int progress;
    /** Operations in the running lot; zero between lots. */
    private int lot;
    /** The running lot's ticks before upgrades: the recipe's, times its heat over the furnace's. */
    private int lotTicks;
    /** The worst coil's heat as of the last look at the structure; zero while nothing stands. */
    private int heat;
    /** The heat the running lot started at, which prices it to its end; zero between lots. */
    private int lotHeat;

    private final IEnergyStorage hatchEnergy = SidedEnergyWrapper.unthrottled(energy, IoMode.INPUT);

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

    /** The stop a box this many blocks across is, or 0 when it is none. */
    public static int stopAcross(int across) {
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            if (side(stop) == across) {
                return stop;
            }
        }
        return 0;
    }

    /** Items inside a box of this stop: the lot before stack upgrades. */
    public static int interiorAt(int stop) {
        int inside = side(stop) - 2;
        return inside * inside * (tall(stop) - 2);
    }

    @Override
    public Extent[] sliders() {
        return new Extent[]{Extent.WIDTH};
    }

    @Override
    public int sliderMin(Extent extent) {
        return MIN_STOP;
    }

    @Override
    public int sliderMax(Extent extent) {
        return MAX_STOP;
    }

    @Override
    public int sizeStep(Extent extent) {
        return 1;
    }

    /** In blocks, these two: {@link #reach()} is measured in them and the slider is not. */
    @Override
    public int minSize(Extent extent) {
        return extent == Extent.HEIGHT ? tall(MIN_STOP) : side(MIN_STOP);
    }

    @Override
    protected int longestSize(Extent extent) {
        return extent == Extent.HEIGHT ? tall(MAX_STOP) : side(MAX_STOP);
    }

    /** The stop that stands, or the one the slider is set to while nothing does. */
    public int stop() {
        Structure box = structure();
        int found = box == null ? 0 : stopAcross(box.sizeX());
        return found == 0 ? previewSize(Extent.WIDTH) : found;
    }

    @Override
    public int standingSize(Extent extent) {
        return extent == Extent.WIDTH ? stop() : previewSize(extent);
    }

    @Override
    public Component sizeName(int width, int height, int depth) {
        return Component.translatable("gui.actualgenerators.ebf.size", Numbers.sent(width));
    }

    @Override
    protected void rememberSize(Structure found) {
        int stop = stopAcross(found.sizeX());
        if (stop > 0) {
            setPreviewSize(Extent.WIDTH, stop);
        }
    }

    /** {@code width} is a stop: the box at that stop, the controller in the middle of its front wall. */
    @Override
    public BlockPos[] bounds(int width, int height, int depth) {
        int stop = Math.clamp(width, MIN_STOP, MAX_STOP);
        return super.bounds(side(stop), tall(stop), side(stop));
    }

    @Override
    public Component previewLabel(int width, int height, int depth) {
        int stop = Math.clamp(width, MIN_STOP, MAX_STOP);
        return Component.translatable("gui.actualgenerators.ebf.preview.label", Numbers.sent(stop),
                Numbers.sides(side(stop), tall(stop), side(stop)), Numbers.sent(interiorAt(stop)));
    }

    /**
     * Which stops could stand here, biggest first: the eight corners of each one's box are casing,
     * hatches or a controller; {@code find} checks everything else.
     */
    @Override
    protected Stream<BlockPos[]> locate(ServerLevel level) {
        return IntStream.iterate(MAX_STOP, stop -> stop >= MIN_STOP, stop -> stop - 1).mapToObj(stop -> bounds(stop, 0, 0))
                .filter(box -> cornersStand(level, box[0], box[1]));
    }

    private boolean cornersStand(ServerLevel level, BlockPos min, BlockPos max) {
        for (int x : new int[]{min.getX(), max.getX()}) {
            for (int y : new int[]{min.getY(), max.getY()}) {
                for (int z : new int[]{min.getZ(), max.getZ()}) {
                    BlockPos corner = new BlockPos(x, y, z);
                    if (!level.isLoaded(corner) || !isShell(level.getBlockState(corner))) {
                        return false;
                    }
                }
            }
        }
        return true;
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

    @Override
    public @Nullable IEnergyStorage hatchEnergy() {
        return hatchEnergy;
    }

    /** The first controller that takes upgrades: all four, in the window's bottom row once it stands. */
    @Override
    public boolean acceptsUpgrade(UpgradeType type) {
        return true;
    }

    /** The interior is the lot, and stack upgrades multiply it as they multiply a chassis' batch. */
    @Override
    public int maxBatch() {
        return batchFor(interiorVolume());
    }

    /** The lot of a box with this interior, with the upgrades in now. */
    public int batchFor(int interior) {
        return Math.max(1, interior) * tuning().maxBatch(stackUpgrades());
    }

    /** Its hatches pull what the recipes at the worst coil's heat take, in their ratio. */
    @Override
    protected HatchIntake buildIntake(ServerLevel level) {
        int heat = heat();
        return HatchIntake.recipes(HatchIntake.ingredientsOf(level, ModRecipes.BLAST_SMELTING.get(),
                recipe -> runs(recipe, heat), BlastSmeltingRecipe::ingredients));
    }

    @Override
    protected int intakeKey() {
        return heat();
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
                    if (level.getBlockState(cursor.set(x, y, z)).getBlock() instanceof HeatingCoilBlock coil) {
                        worst = Math.min(worst, coil.heat());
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

    /** Ticks the running lot takes with the upgrades in now; zero between lots. */
    public int duration() {
        return lot > 0 ? ticksForOperation(lotTicks) : 0;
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
        return (int) Math.max(1, (long) recipeTicks * recipeHeat / Math.max(1, heat));
    }

    /** Operations in the lot that is running; zero between lots. */
    public int lot() {
        return lot;
    }

    @Override
    public double progressFraction() {
        return lot > 0 ? shareDone(progress) : 0;
    }

    @Override
    public WorkSound workSound() {
        return WorkSound.of(ModSounds.ELECTRIC_FURNACE_WORK, 0.7F);
    }

    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        if (!isFormed() || heat <= 0) {
            return stop(isFormed() ? Halt.NO_HEAT : Halt.NOT_FORMED);
        }
        if (lot == 0 && !commit(level)) {
            return false;
        }
        // A share of the lot at the speed it runs now (MachineBlockEntity.WHOLE_OPERATION).
        if (progress < WHOLE_OPERATION) {
            if (!pay(currentEnergyPerTick(lot))) {
                return stop(whyUnpaid());
            }
            progress += tickOf(lotTicks);
        }
        if (progress >= WHOLE_OPERATION) {
            // The work is paid for: from here what the lot owes is its products.
            charge.clear();
            deliver();
            if (lot > 0) {
                // Done, and the products wait for room someone took meanwhile: that costs nothing.
                setChanged();
                return stop(whyNoRoom(pending, List.of()));
            }
        }
        setChanged();
        return true;
    }

    /**
     * Finds a recipe at or under the furnace's heat that the charge in the input hatches covers,
     * takes the biggest lot the box, the charge and the room in the output hatches allow, and
     * starts the clock.
     */
    private boolean commit(ServerLevel level) {
        HatchItemView hatches = inputItems();
        MultiblockRecipeInput input = MultiblockRecipeInput.of(hatches, 0, hatches.getSlots(), List.of());
        // What stopped the recipe that came nearest to starting: the furnace says it when none starts.
        Halt why = null;
        for (RecipeHolder<BlastSmeltingRecipe> holder : level.getRecipeManager()
                .getRecipesFor(ModRecipes.BLAST_SMELTING.get(), input, level)) {
            BlastSmeltingRecipe recipe = holder.value();
            if (!runs(recipe, heat)) {
                if (why == null && recipe.itemsOnly()) {
                    why = Halt.TOO_COLD;
                }
                continue;
            }
            int batch = Math.min(maxBatch(), input.coverage(recipe));
            for (ItemStack result : recipe.results()) {
                batch = Math.min(batch, outputItems().roomFor(result) / Math.max(1, result.getCount()));
            }
            if (batch <= 0) {
                // A recipe it could run, had it room, says more than one it is too cold for.
                if (why == null || why == Halt.TOO_COLD) {
                    why = whyNoRoom(recipe.results(), List.of());
                }
                continue;
            }
            for (SizedIngredient ingredient : recipe.ingredients()) {
                hatches.take(ingredient.ingredient(), ingredient.count() * batch, charge::add);
            }
            for (ItemStack result : recipe.results()) {
                pending.add(result.copyWithCount(result.getCount() * batch));
            }
            lot = batch;
            lotHeat = heat;
            progress = 0;
            lotTicks = lotTicksFor(recipe.ticks(), recipe.heat());
            return true;
        }
        return stop(why != null ? why : whyNothingMatches(input, () -> level.getRecipeManager()
                .getAllRecipesFor(ModRecipes.BLAST_SMELTING.get()).stream().anyMatch(holder ->
                        holder.value().itemsOnly() && input.holdsSomeOfEach(holder.value().ingredients(), List.of()))));
    }

    /** At or under the furnace's heat, and items only until a recipe takes a fluid and the furnace a fluid hatch. */
    public static boolean runs(BlastSmeltingRecipe recipe, int heat) {
        return recipe.heat() <= heat && recipe.itemsOnly();
    }

    /** Puts the finished lot in the output hatches. Room was reserved when it was taken; what still does not fit waits. */
    private void deliver() {
        HatchItemView products = outputItems();
        pending.replaceAll(stack -> ItemHandlerHelper.insertItem(products, stack, false));
        pending.removeIf(ItemStack::isEmpty);
        if (pending.isEmpty()) {
            progress = 0;
            lot = 0;
            lotTicks = 0;
            lotHeat = 0;
        }
    }

    /**
     * A lot taken and not yet delivered goes on the floor, the hatches spill their own: its
     * charge while the work is not done, its products once it is. Spilling the products of a
     * lot one tick in would sell 1,575 steel for a tick of FE.
     */
    @Override
    public void dropContents(Level level, BlockPos pos) {
        super.dropContents(level, pos);
        for (ItemStack stack : charge.isEmpty() ? pending : charge) {
            spill(level, pos, stack);
        }
    }

    // ------------------------------------------------------------------ menu

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.actualgenerators.electric_blast_furnace");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ElectricBlastFurnaceMenu(containerId, playerInventory, this);
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        // A lot is 1,575 steel at the largest stop and vanilla's stack codec stops at 99.
        tag.put(KEY_PENDING, OversizedStacks.writeAll(pending, registries));
        tag.put(KEY_CHARGE, OversizedStacks.writeAll(charge, registries));
        tag.putInt(KEY_LOT_HEAT, lotHeat);
        tag.putInt(KEY_PROGRESS, progress);
        tag.putInt(KEY_LOT, lot);
        tag.putInt(KEY_LOT_TICKS, lotTicks);
        tag.putInt(KEY_HEAT, heat);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        pending.clear();
        OversizedStacks.readAll(tag.getList(KEY_PENDING, Tag.TAG_COMPOUND), registries, pending::add);
        charge.clear();
        OversizedStacks.readAll(tag.getList(KEY_CHARGE, Tag.TAG_COMPOUND), registries, charge::add);
        lotHeat = tag.getInt(KEY_LOT_HEAT);
        progress = tag.getInt(KEY_PROGRESS);
        lot = tag.getInt(KEY_LOT);
        lotTicks = tag.getInt(KEY_LOT_TICKS);
        heat = tag.getInt(KEY_HEAT);
    }
}
