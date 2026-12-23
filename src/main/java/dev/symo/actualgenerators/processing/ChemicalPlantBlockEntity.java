package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.SidedEnergyWrapper;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchFluidView;
import dev.symo.actualgenerators.machine.multiblock.HatchItemView;
import dev.symo.actualgenerators.machine.multiblock.HatchIntake;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.MultiblockRecipeInput;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModSounds;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.LongSupplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The Refinery and the Chemical Reactor (Symo's picks: {@code design/refinery-and-reactor.md},
 * section 8), and on the same work the Growth Chamber, the Drilling Rig and the Particle Collider
 * ({@code design/new-machines.md}, section 4): the Electric Blast Furnace's lot without the heat,
 * with fluids on both sides.
 *
 * <p><b>The shape</b> is one slider with three stops, the furnace's: stop N is {@link #sideAt}
 * square and {@link #tallAt} tall, the controller in the middle of the bottom course of the front
 * wall, hatches where the shape puts casing. What else stands where is the machine's
 * ({@link #requirementAt}).
 *
 * <p><b>The work</b>, consume first as both furnaces: when a lot starts, its charge leaves the
 * input hatches, items and fluids both, and the room its products need in the output hatches is
 * there; when its work is done the products go in. FE is drawn every working tick, the machine's
 * {@link #energyPerOperationTick()} for every operation in the lot, so an item costs the same on
 * every stop. Without FE the lot waits and loses nothing. A controller broken before the work is
 * done gives the charge back: the items on the floor, the fluids into the input hatches as far as
 * they hold them; broken after, the products, the fluids into the output hatches.
 *
 * <p><b>Upgrades</b>: the four, in the window's bottom row once the box stands, as the Electric
 * Blast Furnace (call 9). No tier.
 *
 * <p>Cost: a counter and a buffer draw a working tick; one recipe lookup over the hatches when a
 * lot starts, with a binary search over the output tanks' room (a few dozen tank copies); the
 * structure walked only when a block of it or beside it changes.
 */
public abstract class ChemicalPlantBlockEntity extends MultiblockControllerBlockEntity implements MenuProvider {
    public static final int MIN_STOP = 1;
    public static final int MAX_STOP = 3;

    private static final String KEY_PENDING = "Pending";
    private static final String KEY_PENDING_FLUIDS = "PendingFluids";
    private static final String KEY_CHARGE = "Charge";
    private static final String KEY_CHARGE_FLUIDS = "ChargeFluids";
    private static final String KEY_CARRIED = "CarriedFluids";
    private static final String KEY_PROGRESS = "Progress";
    private static final String KEY_LOT = "Lot";
    private static final String KEY_LOT_TICKS = "LotTicks";
    private static final String KEY_MAKING = "Making";
    private static final String KEY_MAKING_FLUID = "MakingFluid";
    private static final String KEY_RATE_UP = "RateUp";
    private static final String KEY_RATE_DOWN = "RateDown";

    /** What the running lot will put in the output hatches when it ends; empty between lots. */
    private final List<ItemStack> pending = new ArrayList<>();
    private final List<FluidStack> pendingFluids = new ArrayList<>();
    /** What the running lot took from the input hatches, until its work is done; then empty. */
    private final List<ItemStack> charge = new ArrayList<>();
    private final List<FluidStack> chargeFluids = new ArrayList<>();
    /**
     * What came on the controller's item to a machine with no hatch a fluid leaves by: it goes
     * back into the input hatches as they have room.
     */
    private final List<FluidStack> carried = new ArrayList<>();
    private int progress;
    /** Operations in the running lot; zero between lots. */
    private int lot;
    /** The running lot's ticks before upgrades: its recipe's. */
    private int lotTicks;
    /** What the running lot is for: its first fluid result (the stream it refines), or its first item when it makes no fluid. */
    private @Nullable ResourceLocation making;
    private boolean makingFluid;
    /**
     * How many times as fast as its recipe says the running lot goes, up over down, and that many
     * times the FE a tick: an operation costs the same whatever the pace. One over one for a plant.
     */
    private int rateUp = 1;
    private int rateDown = 1;
    /** The number the reason it stands still for is about ({@link #haltNumber}). */
    @NotSaved("said again by the tick that says the reason, which is not saved either")
    private int haltNumber;

    private final IEnergyStorage hatchEnergy = SidedEnergyWrapper.unthrottled(energy, IoMode.INPUT);

    protected ChemicalPlantBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, LongSupplier capacityPerBlock) {
        super(type, pos, state, capacityPerBlock);
    }

    // ------------------------------------------------------------------ what each machine says

    /** The recipes it reads. */
    public abstract ChemicalRecipe.Kind recipeKind();

    /** FE a tick for one operation, before upgrades (server config). */
    public abstract int energyPerOperationTick();

    /** Blocks across at a stop. */
    public abstract int sideAt(int stop);

    /** Blocks tall at a stop. */
    public abstract int tallAt(int stop);

    /** The block of the machine's own courses or faces: the trays, the glass. */
    public abstract Block ownBlock();

    /** Blocks from the controller's wall to the back at a stop: as many as across, but for the ring. */
    public int deepAt(int stop) {
        return sideAt(stop);
    }

    /** Operations at a time at this stop, before stack upgrades: the blocks inside, unless the machine says otherwise. */
    public int operationsAt(int stop) {
        int inside = sideAt(stop) - 2;
        return inside * inside * (tallAt(stop) - 2);
    }

    /** {@link #operationsAt} for a box, standing or on paper. */
    public final int operationsIn(Structure box) {
        return operationsAt(Math.max(MIN_STOP, stopOf(box)));
    }

    /**
     * How fast a lot that asks for this beam goes, {@code {up, down}}: see {@link #rateUp}. Fixed
     * for the lot when it starts, and asked of a controller on paper too.
     */
    public int[] rateFor(int beam) {
        return new int[]{1, 1};
    }

    /** Whether the machine at its size gives the beam a recipe asks for: every one but the collider is asked for none. */
    public boolean reaches(int beam) {
        return true;
    }

    /** A tick of the running lot was paid: whether the work moves on by it. The collider's beam has to be fast enough first. */
    protected boolean driven(ServerLevel level) {
        return true;
    }

    /** The recipes the machine would run now on what the hatches hold, in the order the level gives them. */
    protected List<RecipeHolder<ChemicalRecipe>> matching(ServerLevel level, MultiblockRecipeInput input) {
        return level.getRecipeManager().getRecipesFor(recipeKind().type(), input, level).stream()
                .filter(holder -> hasDoorsFor(holder.value())).toList();
    }

    /** Whether every result of a recipe has a kind of hatch here to leave through. */
    protected final boolean hasDoorsFor(ChemicalRecipe recipe) {
        return (recipe.results().isEmpty() || acceptsHatch(HatchKind.ITEM, HatchDirection.OUTPUT))
                && (recipe.fluidResults().isEmpty() || acceptsHatch(HatchKind.FLUID, HatchDirection.OUTPUT));
    }

    /** Why none of {@link #matching} is there. */
    protected Halt whyNothingToRun(ServerLevel level, MultiblockRecipeInput input) {
        return whyNothingMatches(input, () -> level.getRecipeManager()
                .getAllRecipesFor(recipeKind().type()).stream().anyMatch(holder ->
                        input.holdsSomeOfEach(holder.value().ingredients(), holder.value().fluidIngredients())));
    }

    /** The lot is out of the machine and in the hatches. */
    protected void delivered(ServerLevel level) {
    }

    /**
     * What the window's third line and Jade say in place of what the lot makes, while there is
     * something to say: a line of {@code gui.actualgenerators.plant.<name>} with two numbers.
     */
    public enum Note {
        NONE,
        /** The Growth Chamber was shaken a moment ago. */
        SHAKEN,
        /** The Drilling Rig is on its way down: blocks drilled, blocks to the bedrock. */
        DRILLING_DOWN,
        /** More rigs over the same ore: how many, this one with them. */
        SHARED,
        /** The collider's beam is still climbing: TeV now, TeV the lot asks for. */
        BEAM_TOO_SLOW;

        private static final Note[] VALUES = values();

        public static Note byOrdinal(int ordinal) {
            return ordinal >= 0 && ordinal < VALUES.length ? VALUES[ordinal] : NONE;
        }

        public String key() {
            return "gui.actualgenerators.plant." + name().toLowerCase(java.util.Locale.ROOT);
        }

        public Component line(int first, int second) {
            return Component.translatable(key(), Numbers.sent(first), Numbers.sent(second));
        }
    }

    public Note note() {
        return Note.NONE;
    }

    public int noteFirst() {
        return 0;
    }

    public int noteSecond() {
        return 0;
    }

    // ------------------------------------------------------------------ the shape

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

    /** In blocks: {@link #reach()} is measured in them and the slider is not. */
    @Override
    public int minSize(Extent extent) {
        return extentAt(extent, MIN_STOP);
    }

    @Override
    protected int longestSize(Extent extent) {
        return extentAt(extent, MAX_STOP);
    }

    private int extentAt(Extent extent, int stop) {
        return switch (extent) {
            case WIDTH -> sideAt(stop);
            case HEIGHT -> tallAt(stop);
            case DEPTH -> deepAt(stop);
        };
    }

    /** The stop a box this many blocks across is, or 0 when it is none. */
    public int stopAcross(int across) {
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            if (sideAt(stop) == across) {
                return stop;
            }
        }
        return 0;
    }

    /** The stop of a box, or 0 for none: its front is never the longer of its two ways, whichever way it faces. */
    public int stopOf(Structure box) {
        return stopAcross(Math.min(box.sizeX(), box.sizeZ()));
    }

    /** The stop that stands, or the one the slider is set to while nothing does. */
    public int stop() {
        Structure box = structure();
        int found = box == null ? 0 : stopOf(box);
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
        int stop = stopOf(found);
        if (stop > 0) {
            setPreviewSize(Extent.WIDTH, stop);
        }
    }

    /** {@code width} is a stop: the box at that stop, the controller in the middle of its front wall. */
    @Override
    public BlockPos[] bounds(int width, int height, int depth) {
        int stop = Math.clamp(width, MIN_STOP, MAX_STOP);
        return super.bounds(sideAt(stop), tallAt(stop), deepAt(stop));
    }

    @Override
    public Component previewLabel(int width, int height, int depth) {
        int stop = Math.clamp(width, MIN_STOP, MAX_STOP);
        return Component.translatable("gui.actualgenerators.ebf.preview.label", Numbers.sent(stop),
                Numbers.sides(sideAt(stop), tallAt(stop), deepAt(stop)), Numbers.sent(operationsAt(stop)));
    }

    /**
     * Which stops could stand here, biggest first: each one's {@link #landmarks} are casing,
     * hatches or a controller; {@code find} checks everything else.
     */
    @Override
    protected Stream<BlockPos[]> locate(ServerLevel level) {
        return IntStream.iterate(MAX_STOP, stop -> stop >= MIN_STOP, stop -> stop - 1).mapToObj(stop -> bounds(stop, 0, 0))
                .filter(box -> landmarks(box[0], box[1]).stream()
                        .allMatch(spot -> level.isLoaded(spot) && isShell(level.getBlockState(spot))));
    }

    /** A few spots that are wall in a box of this size: its eight corners, where it has them. */
    protected List<BlockPos> landmarks(BlockPos min, BlockPos max) {
        List<BlockPos> corners = new ArrayList<>(8);
        for (int x : new int[]{min.getX(), max.getX()}) {
            for (int y : new int[]{min.getY(), max.getY()}) {
                for (int z : new int[]{min.getZ(), max.getZ()}) {
                    corners.add(new BlockPos(x, y, z));
                }
            }
        }
        return corners;
    }

    @Override
    public @Nullable Block specialCasing() {
        return ownBlock();
    }

    /** Energy in, items and fluids both ways, and redstone. */
    @Override
    public boolean acceptsHatch(HatchKind kind, HatchDirection direction) {
        return switch (kind) {
            case ENERGY -> direction == HatchDirection.INPUT;
            case ITEM, FLUID, REDSTONE -> true;
            default -> false;
        };
    }

    @Override
    public @Nullable IEnergyStorage hatchEnergy() {
        return hatchEnergy;
    }

    /** Its item input hatches pull what its recipes take, in their ratio. */
    @Override
    protected HatchIntake buildIntake(ServerLevel level) {
        return HatchIntake.recipes(HatchIntake.ingredientsOf(level, recipeKind().type(), this::hasDoorsFor,
                ChemicalRecipe::ingredients));
    }

    /** The four upgrade items, as the Electric Blast Furnace (Symo's call 9). */
    @Override
    public boolean acceptsUpgrade(UpgradeType type) {
        return true;
    }

    /** The box is the lot, and stack upgrades multiply it as they multiply a chassis' batch. */
    @Override
    public int maxBatch() {
        Structure box = structure();
        return batchFor(box == null ? 0 : operationsIn(box));
    }

    /** The lot of a box of this many operations, with the upgrades in now. */
    public int batchFor(int operations) {
        return Math.max(1, operations) * tuning().maxBatch(stackUpgrades());
    }

    /** Ticks a recipe's lot takes before upgrades, whatever its size. */
    public static int lotTicksFor(ChemicalRecipe recipe) {
        return Math.max(1, recipe.ticks());
    }

    /** Ticks a lot goes on for at {@code up} over {@code down} times the pace. */
    public static int ticksAt(int ticks, int up, int down) {
        return (int) Math.clamp((long) ticks * down / Math.max(1, up), 1, Integer.MAX_VALUE);
    }

    /** FE a tick at {@code up} over {@code down} times the pace. */
    public static int energyAt(int energy, int up, int down) {
        return (int) Math.clamp((long) energy * up / Math.max(1, down), 1, Integer.MAX_VALUE);
    }

    // ------------------------------------------------------------------ work

    @Override
    protected int baseEnergyPerTick() {
        return energyAt(energyPerOperationTick(), rateUp, rateDown);
    }

    /** Ticks the running lot takes with the upgrades in now; zero between lots. */
    public int duration() {
        return lot > 0 ? ticksForOperation(lotTicks) : 0;
    }

    /** Operations in the lot that is running; zero between lots. */
    public int lot() {
        return lot;
    }

    /** How many times as long as its recipe says the running lot takes: {@link #rateUp}'s other half. */
    protected final int rateDown() {
        return rateDown;
    }

    /** Whether the running lot still has work in it, as opposed to waiting for room. */
    protected final boolean atWork() {
        return lot > 0 && progress < WHOLE_OPERATION;
    }

    /** What the running lot is for, by its registry id; null between lots. */
    public @Nullable ResourceLocation making() {
        return lot > 0 ? making : null;
    }

    /** Whether {@link #making()} names a fluid rather than an item. */
    public boolean makingFluid() {
        return makingFluid;
    }

    @Override
    public double progressFraction() {
        return lot > 0 ? shareDone(progress) : 0;
    }

    /** The number in the line its reason for standing still reads as, for the ones that have one. */
    @Override
    public int haltNumber() {
        return haltNumber;
    }

    protected final Halt about(Halt why, int number) {
        haltNumber = number;
        return why;
    }

    /** Sets the running lot's work back by a share of the whole; false when nothing was lost by it. */
    protected final boolean setBack(double share) {
        int lost = (int) (WHOLE_OPERATION * share);
        if (lost <= 0 || lot == 0 || progress <= 0 || progress >= WHOLE_OPERATION) {
            return false;
        }
        progress = Math.max(0, progress - lost);
        setChanged();
        return true;
    }

    @Override
    public WorkSound workSound() {
        return WorkSound.of(ModSounds.PLANT_BUBBLE, 0.4F);
    }

    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        if (!isFormed()) {
            return stop(Halt.NOT_FORMED);
        }
        if (!carried.isEmpty()) {
            fillAndKeepTheRest(inputTanks(), carried);
            setChanged();
        }
        if (lot == 0 && !commit(level)) {
            return false;
        }
        // A share of the lot at the speed it runs now (MachineBlockEntity.WHOLE_OPERATION).
        if (progress < WHOLE_OPERATION) {
            if (!pay(currentEnergyPerTick(lot))) {
                return stop(whyUnpaid());
            }
            if (driven(level)) {
                progress += tickOf(lotTicks);
            }
        }
        if (progress >= WHOLE_OPERATION) {
            // The work is paid for: from here what the lot owes is its products.
            charge.clear();
            chargeFluids.clear();
            deliver();
            if (lot > 0) {
                // Done, and the products wait for room someone took meanwhile: that costs nothing.
                setChanged();
                return stop(whyNoRoom(pending, pendingFluids));
            }
            delivered(level);
        }
        setChanged();
        return true;
    }

    /**
     * Finds a recipe the input hatches cover, takes the biggest lot the box, the charge and the
     * room in the output hatches allow, and starts the clock.
     */
    private boolean commit(ServerLevel level) {
        HatchItemView items = inputItems();
        HatchFluidView tanks = inputTanks();
        List<FluidStack> fluids = new ArrayList<>(tanks.getTanks());
        for (int tank = 0; tank < tanks.getTanks(); tank++) {
            fluids.add(tanks.getFluidInTank(tank).copy());
        }
        MultiblockRecipeInput input = MultiblockRecipeInput.of(items, 0, items.getSlots(), fluids);
        List<RecipeHolder<ChemicalRecipe>> matches = new ArrayList<>(matching(level, input));
        // The recipe asking for the most kinds of input first: sugar and water are ethanol, though
        // the water alone is salt's (gate: everyRecipeRunsThroughTheHatchesAndGivesExactlyItsResults).
        matches.sort(Comparator.comparingInt((RecipeHolder<ChemicalRecipe> holder) ->
                holder.value().ingredients().size() + holder.value().fluidIngredients().size()).reversed());
        // What stopped the recipe that came nearest to starting: the plant says it when none starts.
        Halt why = null;
        for (RecipeHolder<ChemicalRecipe> holder : matches) {
            ChemicalRecipe recipe = holder.value();
            int batch = Math.min(maxBatch(), input.coverage(recipe.ingredients(), recipe.fluidIngredients()));
            for (ItemStack result : recipe.results()) {
                batch = Math.min(batch, outputItems().roomFor(result) / Math.max(1, result.getCount()));
            }
            batch = Math.min(batch, fluidRoom(outputTanks(), recipe.fluidResults(), batch));
            if (batch <= 0) {
                if (why == null) {
                    why = whyNoRoom(recipe.results(), recipe.fluidResults());
                }
                continue;
            }
            for (SizedIngredient ingredient : recipe.ingredients()) {
                items.take(ingredient.ingredient(), ingredient.count() * batch, charge::add);
            }
            for (SizedFluidIngredient ingredient : recipe.fluidIngredients()) {
                take(tanks, ingredient, ingredient.amount() * batch);
            }
            for (ItemStack result : recipe.results()) {
                pending.add(result.copyWithCount(result.getCount() * batch));
            }
            for (FluidStack result : recipe.fluidResults()) {
                pendingFluids.add(result.copyWithAmount(result.getAmount() * batch));
            }
            makingFluid = !recipe.fluidResults().isEmpty();
            making = makingFluid
                    ? BuiltInRegistries.FLUID.getKey(recipe.fluidResults().get(0).getFluid())
                    : recipe.results().isEmpty() ? null : BuiltInRegistries.ITEM.getKey(recipe.results().get(0).getItem());
            lot = batch;
            progress = 0;
            int[] rate = rateFor(recipe.beam());
            rateUp = rate[0];
            rateDown = rate[1];
            lotTicks = ticksAt(lotTicksFor(recipe), rateUp, rateDown);
            started(recipe);
            return true;
        }
        return stop(why != null ? why : whyNothingToRun(level, input));
    }

    /** A lot of this recipe was taken out of the hatches. */
    protected void started(ChemicalRecipe recipe) {
    }

    /** Drains {@code amount} millibuckets of whatever the ingredient takes into the charge, tank by tank. */
    private void take(HatchFluidView tanks, SizedFluidIngredient ingredient, int amount) {
        for (int tank = 0; tank < tanks.getTanks() && amount > 0; tank++) {
            FluidStack held = tanks.getFluidInTank(tank);
            if (held.isEmpty() || !ingredient.ingredient().test(held)) {
                continue;
            }
            FluidStack got = tanks.drain(held.copyWithAmount(Math.min(amount, held.getAmount())), IFluidHandler.FluidAction.EXECUTE);
            if (!got.isEmpty()) {
                amount -= got.getAmount();
                merge(chargeFluids, got);
            }
        }
    }

    private static void merge(List<FluidStack> into, FluidStack stack) {
        for (FluidStack held : into) {
            if (FluidStack.isSameFluidSameComponents(held, stack)) {
                held.grow(stack.getAmount());
                return;
            }
        }
        into.add(stack.copy());
    }

    /**
     * The most operations, up to {@code upTo}, whose fluid results all fit the output tanks at
     * once: a tank holding a fluid takes more of it, an empty tank takes one fluid whole. Every
     * result is placed together, so two results never count the same empty tank twice.
     */
    public static int fluidRoom(IFluidHandler tanks, List<FluidStack> perOperation, int upTo) {
        if (perOperation.isEmpty() || upTo <= 0) {
            return upTo;
        }
        int low = 0;
        int high = upTo;
        while (low < high) {
            int mid = low + (high - low + 1) / 2;
            if (fits(tanks, perOperation, mid)) {
                low = mid;
            } else {
                high = mid - 1;
            }
        }
        return low;
    }

    private static boolean fits(IFluidHandler tanks, List<FluidStack> perOperation, int times) {
        int count = tanks.getTanks();
        Fluid[] fluid = new Fluid[count];
        long[] room = new long[count];
        for (int tank = 0; tank < count; tank++) {
            FluidStack held = tanks.getFluidInTank(tank);
            fluid[tank] = held.isEmpty() ? Fluids.EMPTY : held.getFluid();
            room[tank] = tanks.getTankCapacity(tank) - (long) held.getAmount();
        }
        for (FluidStack result : perOperation) {
            long left = (long) result.getAmount() * times;
            for (int tank = 0; tank < count && left > 0; tank++) {
                if (fluid[tank] == result.getFluid() && tanks.isFluidValid(tank, result)) {
                    long put = Math.min(left, room[tank]);
                    room[tank] -= put;
                    left -= put;
                }
            }
            for (int tank = 0; tank < count && left > 0; tank++) {
                if (fluid[tank] == Fluids.EMPTY && room[tank] > 0 && tanks.isFluidValid(tank, result)) {
                    fluid[tank] = result.getFluid();
                    long put = Math.min(left, room[tank]);
                    room[tank] -= put;
                    left -= put;
                }
            }
            if (left > 0) {
                return false;
            }
        }
        return true;
    }

    /** Puts the finished lot in the output hatches. Room was reserved when it was taken; what still does not fit waits. */
    private void deliver() {
        HatchItemView products = outputItems();
        pending.replaceAll(stack -> ItemHandlerHelper.insertItem(products, stack, false));
        pending.removeIf(ItemStack::isEmpty);
        HatchFluidView tanks = outputTanks();
        for (FluidStack stack : pendingFluids) {
            stack.shrink(tanks.fill(stack.copy(), IFluidHandler.FluidAction.EXECUTE));
        }
        pendingFluids.removeIf(FluidStack::isEmpty);
        if (pending.isEmpty() && pendingFluids.isEmpty()) {
            progress = 0;
            lot = 0;
            lotTicks = 0;
            making = null;
            makingFluid = false;
            rateUp = 1;
            rateDown = 1;
        }
    }

    /**
     * A lot taken and not yet delivered, fluid half: its charge while the work is not done, its
     * products once it is, back into the hatches they came from or were bound for, as far as those
     * hold them, since a fluid has no floor to go to. Here and not in {@link #dropContents}: the
     * block calls this first, and the structure's detach in {@code super} is what lets go of the
     * hatches (the first run poured 1,250 mB of water into nothing; gate
     * {@code ChemicalPlantTests.aLotWaitsWithoutPowerAndABreakGivesTheChargeBack}).
     */
    @Override
    public void onRemovedFromWorld(Level level, BlockPos pos) {
        handBackFluids();
        super.onRemovedFromWorld(level, pos);
    }

    /**
     * The lot's fluids into the hatches, as far as they hold them; what does not fit stays in the
     * lists for {@link #fluidsLeavingWithTheBlock} (the first version filled and forgot the rest).
     * A lot not yet done is called off: its charge goes back to the input hatches and the
     * products it was to make are struck, so a second call, after the hatches have been let go,
     * cannot find them and hand them out as if they had been made. Twice is the same as once.
     */
    private void handBackFluids() {
        fillAndKeepTheRest(inputTanks(), carried);
        if (!charge.isEmpty() || !chargeFluids.isEmpty()) {
            pending.clear();
            pendingFluids.clear();
            fillAndKeepTheRest(inputTanks(), chargeFluids);
        } else {
            fillAndKeepTheRest(outputTanks(), pendingFluids);
        }
    }

    private static void fillAndKeepTheRest(HatchFluidView tanks, List<FluidStack> fluids) {
        for (FluidStack stack : fluids) {
            stack.shrink(tanks.fill(stack.copy(), IFluidHandler.FluidAction.EXECUTE));
        }
        fluids.removeIf(FluidStack::isEmpty);
    }

    @Override
    public List<FluidStack> fluidsLeavingWithTheBlock() {
        handBackFluids();
        List<FluidStack> rest = new ArrayList<>();
        carried.forEach(stack -> merge(rest, stack));
        chargeFluids.forEach(stack -> merge(rest, stack));
        pendingFluids.forEach(stack -> merge(rest, stack));
        carried.clear();
        chargeFluids.clear();
        pendingFluids.clear();
        setChanged();
        return rest;
    }

    /**
     * A controller placed from an item that carries fluids starts with them as a finished lot:
     * they go into its output hatches once the box stands, and wait there for room like any
     * product. A lot called off carried its CHARGE; it comes back out of the outputs too, since
     * the inputs are where a recipe would take it again. A machine that takes no fluid output
     * hatch has only the inputs to put it in, and waited for good for a door it can never have.
     */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        List<SimpleFluidContent> onTheItem = input.getOrDefault(ModDataComponents.FLUIDS.get(), List.of());
        if (onTheItem.isEmpty()) {
            return;
        }
        if (!acceptsHatch(HatchKind.FLUID, HatchDirection.OUTPUT)) {
            carried.clear();
            onTheItem.forEach(content -> carried.add(content.copy()));
            return;
        }
        pending.clear();
        charge.clear();
        chargeFluids.clear();
        pendingFluids.clear();
        onTheItem.forEach(content -> pendingFluids.add(content.copy()));
        lot = 1;
        lotTicks = 0;
        // Done: what is left of the lot is its delivery, which costs nothing.
        progress = WHOLE_OPERATION;
        making = null;
        makingFluid = false;
    }

    /** The item half of the lot: its charge while the work is not done, its products once it is, on the floor. */
    @Override
    public void dropContents(Level level, BlockPos pos) {
        boolean done = charge.isEmpty() && chargeFluids.isEmpty();
        super.dropContents(level, pos);
        for (ItemStack stack : done ? pending : charge) {
            spill(level, pos, stack);
        }
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(KEY_PENDING, OversizedStacks.writeAll(pending, registries));
        tag.put(KEY_CHARGE, OversizedStacks.writeAll(charge, registries));
        tag.put(KEY_PENDING_FLUIDS, writeFluids(pendingFluids, registries));
        tag.put(KEY_CHARGE_FLUIDS, writeFluids(chargeFluids, registries));
        tag.put(KEY_CARRIED, writeFluids(carried, registries));
        tag.putInt(KEY_PROGRESS, progress);
        tag.putInt(KEY_LOT, lot);
        tag.putInt(KEY_LOT_TICKS, lotTicks);
        tag.putInt(KEY_RATE_UP, rateUp);
        tag.putInt(KEY_RATE_DOWN, rateDown);
        if (making != null) {
            tag.putString(KEY_MAKING, making.toString());
            tag.putBoolean(KEY_MAKING_FLUID, makingFluid);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        pending.clear();
        OversizedStacks.readAll(tag.getList(KEY_PENDING, Tag.TAG_COMPOUND), registries, pending::add);
        charge.clear();
        OversizedStacks.readAll(tag.getList(KEY_CHARGE, Tag.TAG_COMPOUND), registries, charge::add);
        readFluids(tag.getList(KEY_PENDING_FLUIDS, Tag.TAG_COMPOUND), registries, pendingFluids);
        readFluids(tag.getList(KEY_CHARGE_FLUIDS, Tag.TAG_COMPOUND), registries, chargeFluids);
        readFluids(tag.getList(KEY_CARRIED, Tag.TAG_COMPOUND), registries, carried);
        progress = tag.getInt(KEY_PROGRESS);
        lot = tag.getInt(KEY_LOT);
        lotTicks = tag.getInt(KEY_LOT_TICKS);
        // A lot saved before there was a rate ran at its recipe's.
        rateUp = Math.max(1, tag.getInt(KEY_RATE_UP));
        rateDown = Math.max(1, tag.getInt(KEY_RATE_DOWN));
        making = tag.contains(KEY_MAKING) ? ResourceLocation.tryParse(tag.getString(KEY_MAKING)) : null;
        makingFluid = tag.getBoolean(KEY_MAKING_FLUID);
    }

    private static ListTag writeFluids(List<FluidStack> stacks, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (FluidStack stack : stacks) {
            if (!stack.isEmpty()) {
                list.add(stack.save(registries));
            }
        }
        return list;
    }

    private static void readFluids(ListTag list, HolderLookup.Provider registries, List<FluidStack> into) {
        into.clear();
        for (int index = 0; index < list.size(); index++) {
            FluidStack.parse(registries, list.getCompound(index)).filter(stack -> !stack.isEmpty()).ifPresent(into::add);
        }
    }
}
