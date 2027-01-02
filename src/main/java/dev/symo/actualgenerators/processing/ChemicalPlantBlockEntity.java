package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.BeamSpeed;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.Largest;
import dev.symo.actualgenerators.machine.MachineTuning;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.Remainders;
import dev.symo.actualgenerators.machine.SavedCount;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchFluidView;
import dev.symo.actualgenerators.machine.multiblock.HatchIntake;
import dev.symo.actualgenerators.machine.multiblock.HatchItemView;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.MultiblockRecipeInput;
import dev.symo.actualgenerators.recipe.Shortfall;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.LongSupplier;

/**
 * The Refinery and the Chemical Reactor, and on the same work the Growth Chamber, the Drilling
 * Rig and the Particle Collider: the Electric Blast Furnace's lot without the heat, with fluids
 * on both sides.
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
public abstract class ChemicalPlantBlockEntity extends LotMachineBlockEntity {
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

    /** What the running lot will put into the output tanks when it ends; empty between lots. */
    private final List<FluidStack> pendingFluids = new ArrayList<>();
    /** What the running lot took from the input tanks, until its work is done; then empty. */
    private final List<FluidStack> chargeFluids = new ArrayList<>();
    /**
     * What came on the controller's item to a machine with no hatch a fluid leaves by: it goes
     * back into the input hatches as they have room.
     */
    private final List<FluidStack> carried = new ArrayList<>();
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
    private long haltNumber;

    protected ChemicalPlantBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, LongSupplier capacityPerBlock) {
        super(type, pos, state, capacityPerBlock);
    }

    // ------------------------------------------------------------------ what each machine says

    /** The recipes it reads. */
    public abstract ChemicalRecipe.Kind recipeKind();

    /** FE a tick for one operation, before upgrades (server config). */
    public abstract int energyPerOperationTick();

    /** The same for an operation that asks for this beam: a collision costs the more a tick the faster it is. */
    public int energyPerOperationTick(long beam) {
        return energyPerOperationTick();
    }

    /** FE a tick for one operation that asks for this beam, as fast as the machine at its size works it, before upgrades. */
    public final int energyFor(long beam) {
        int[] rate = rateFor(beam);
        return energyAt(energyPerOperationTick(beam), rate[0], rate[1]);
    }

    /** The beam the running lot asks for, in TeV; nought for none. */
    protected long beamInWork() {
        return 0;
    }

    /**
     * The most operations of a recipe in a lot of up to {@code lot}: one where a black hole comes of it, and never more than whose FE
     * a tick can be counted in whole. Past that a lot would draw less than it says it does.
     */
    public static int mostOf(ChemicalRecipe.Outcome outcome, int lot, MachineTuning tuning, int energy, double speed) {
        double each = energy * tuning.energyCostMultiplier(speed);
        return outcome == ChemicalRecipe.Outcome.BLACK_HOLE ? 1 : Math.clamp((long) (Integer.MAX_VALUE / Math.max(1, each)), 1, Math.max(1, lot));
    }

    /** {@link #mostOf} for this machine with the upgrades in now, however far its overclock is up. */
    public final int mostOf(ChemicalRecipe.Outcome outcome, long beam) {
        return mostOf(outcome, maxBatch(), tuning(), energyFor(beam), tuning().totalSpeedMultiplier(speedUpgrades(), overclockUpgrades(), 1));
    }

    /** The block of the machine's own courses or faces: the trays, the glass. */
    public abstract Block ownBlock();

    /**
     * How fast a lot that asks for this beam goes, {@code {up, down}}: see {@link #rateUp}. Fixed
     * for the lot when it starts, and asked of a controller on paper too.
     */
    public int[] rateFor(long beam) {
        return new int[]{1, 1};
    }

    /** Whether the machine at its size gives the beam a recipe asks for: every one but the collider is asked for none. */
    public boolean reaches(long beam) {
        return true;
    }

    /** The recipes the machine would run now on what the hatches hold, in the order the level gives them. */
    protected List<RecipeHolder<ChemicalRecipe>> matching(ServerLevel level, MultiblockRecipeInput input) {
        return level.getRecipeManager().getRecipesFor(recipeKind().type(), input, level).stream()
                .filter(holder -> hasDoorsFor(holder.value())).toList();
    }

    /** Whether every result of a recipe, and all its ingredients leave behind, has a kind of hatch here to leave through. */
    protected final boolean hasDoorsFor(ChemicalRecipe recipe) {
        return (Remainders.with(recipe.results(), recipe.ingredients()).isEmpty() || acceptsHatch(HatchKind.ITEM, HatchDirection.OUTPUT))
                && (recipe.fluidResults().isEmpty() || acceptsHatch(HatchKind.FLUID, HatchDirection.OUTPUT));
    }

    /** Why none of {@link #matching} is there. */
    protected Halt whyNothingToRun(ServerLevel level, MultiblockRecipeInput input) {
        return whyNothingMatches(input, () -> Shortfall.of(input, level.getRecipeManager()
                .getAllRecipesFor(recipeKind().type()).stream().map(RecipeHolder::value)));
    }

    /**
     * What the window's third line and Jade say in place of what the lot makes, while there is
     * something to say: a line of {@code gui.actualgenerators.plant.<name>} with two numbers, or the collider's own.
     */
    public enum Note {
        NONE,
        /** The Growth Chamber was shaken a moment ago. */
        SHAKEN,
        /** The Drilling Rig is on its way down: blocks drilled, blocks to the bedrock. */
        DRILLING_DOWN,
        /** More rigs over the same ore: how many, this one with them. */
        SHARED,
        /** The collider's particle is still too slow for the other one to be let in: the speed it needs, as {@link BeamSpeed} reads it. */
        BEAM_TOO_SLOW,
        /** The collider's lot makes no item but a black hole. */
        BLACK_HOLE;

        private static final Note[] VALUES = values();

        public static Note byOrdinal(int ordinal) {
            return ordinal >= 0 && ordinal < VALUES.length ? VALUES[ordinal] : NONE;
        }

        public Component line(int first, int second) {
            return switch (this) {
                case BEAM_TOO_SLOW -> BeamSpeed.insertionLine(first);
                case BLACK_HOLE -> Component.translatable("gui.actualgenerators.chemical.making", ChemicalRecipe.blackHole());
                default -> Component.translatable("gui.actualgenerators.plant." + name().toLowerCase(java.util.Locale.ROOT),
                        Numbers.sent(first), Numbers.sent(second));
            };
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

    /** Its item input hatches pull what its recipes take, in their ratio. */
    @Override
    protected HatchIntake buildIntake(ServerLevel level) {
        return HatchIntake.recipes(HatchIntake.ingredientsOf(level, recipeKind().type(),
                recipe -> hasDoorsFor(recipe) && reaches(recipe.beam()), ChemicalRecipe::ingredients));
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
        return energyAt(energyPerOperationTick(beamInWork()), rateUp, rateDown);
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

    /** The number in the line its reason for standing still reads as, for the ones that have one. */
    @Override
    public long haltNumber() {
        return haltNumber;
    }

    protected final Halt about(Halt why, long number) {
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
        if (isFormed() && !carried.isEmpty()) {
            fillAndKeepTheRest(inputTanks(), carried);
            setChanged();
        }
        return super.tickWork(level, pos, state);
    }

    /** What lies in the input hatches, as a recipe is asked about it. */
    protected final MultiblockRecipeInput offered() {
        HatchItemView hatches = inputItems();
        HatchFluidView tanks = inputTanks();
        List<FluidStack> fluids = new ArrayList<>(tanks.getTanks());
        for (int tank = 0; tank < tanks.getTanks(); tank++) {
            fluids.add(tanks.getFluidInTank(tank).copy());
        }
        return MultiblockRecipeInput.of(hatches, 0, hatches.getSlots(), fluids);
    }

    /** What keeps a recipe from starting that everything else is there for, or null for nothing. */
    protected @Nullable Halt whyNot(ServerLevel level, ChemicalRecipe recipe) {
        return null;
    }

    @Override
    protected boolean commit(ServerLevel level) {
        HatchItemView hatches = inputItems();
        HatchFluidView tanks = inputTanks();
        MultiblockRecipeInput input = offered();
        List<RecipeHolder<ChemicalRecipe>> matches = new ArrayList<>(matching(level, input));
        // The recipe asking for the most kinds of input first: sugar and water are ethanol, though
        // the water alone is salt's (gate: everyRecipeRunsThroughTheHatchesAndGivesExactlyItsResults).
        matches.sort(Comparator.comparingInt((RecipeHolder<ChemicalRecipe> holder) ->
                holder.value().ingredients().size() + holder.value().fluidIngredients().size()).reversed());
        // What stopped the recipe that came nearest to starting: the plant says it when none starts.
        Halt why = null;
        for (RecipeHolder<ChemicalRecipe> holder : matches) {
            ChemicalRecipe recipe = holder.value();
            List<ItemStack> leaving = Remainders.with(recipe.results(), recipe.ingredients());
            int batch = roomFor(leaving, Math.min(mostOf(recipe.outcome(), recipe.beam()),
                    input.coverage(recipe.ingredients(), recipe.fluidIngredients())));
            batch = Math.min(batch, fluidRoomFor(recipe.fluidResults(), batch));
            Halt refused = batch <= 0 ? whyNoRoom(leaving, recipe.fluidResults()) : whyNot(level, recipe);
            if (refused != null) {
                if (why == null) {
                    why = refused;
                }
                continue;
            }
            items.start(hatches, recipe.ingredients(), recipe.results(), batch);
            for (SizedFluidIngredient ingredient : recipe.fluidIngredients()) {
                take(tanks, ingredient, ingredient.amount() * batch);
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
        return perOperation.isEmpty() ? upTo : Largest.thatFits(upTo, times -> fits(tanks, perOperation, times));
    }

    /** {@link #roomFor} for the fluids: the output tanks' room, and only where they have none what stands past them. */
    private int fluidRoomFor(List<FluidStack> results, int upTo) {
        int here = fluidRoom(outputTanks(), results, upTo);
        if (here > 0 || upTo <= 0) {
            return here;
        }
        List<FluidStack> kept = new ArrayList<>();
        int room = upTo;
        for (FluidStack result : results) {
            int each = Math.max(1, result.getAmount());
            int taken = wouldTake(result.copyWithAmount((int) Math.min(Integer.MAX_VALUE, (long) each * upTo))) / each;
            if (taken <= 0) {
                kept.add(result);
            } else {
                room = Math.min(room, taken);
            }
        }
        return kept.size() == results.size() ? 0 : fluidRoom(outputTanks(), kept, room);
    }

    private static boolean fits(IFluidHandler tanks, List<FluidStack> perOperation, int times) {
        int count = tanks.getTanks();
        FluidStack[] fluid = new FluidStack[count];
        long[] room = new long[count];
        for (int tank = 0; tank < count; tank++) {
            FluidStack held = tanks.getFluidInTank(tank);
            fluid[tank] = held;
            // One that holds more than its size has no room, and does not eat that of the others.
            room[tank] = Math.max(0, tanks.getTankCapacity(tank) - (long) held.getAmount());
        }
        for (FluidStack result : perOperation) {
            long left = (long) result.getAmount() * times;
            for (int tank = 0; tank < count && left > 0; tank++) {
                if (FluidStack.isSameFluidSameComponents(fluid[tank], result) && tanks.isFluidValid(tank, result)) {
                    long put = Math.min(left, room[tank]);
                    room[tank] -= put;
                    left -= put;
                }
            }
            for (int tank = 0; tank < count && left > 0; tank++) {
                if (fluid[tank].isEmpty() && room[tank] > 0 && tanks.isFluidValid(tank, result)) {
                    fluid[tank] = result;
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

    @Override
    protected void workDone() {
        super.workDone();
        chargeFluids.clear();
    }

    /** Both halves are asked every time: a tank with room takes its share while a slot has none. */
    @Override
    protected boolean deliver() {
        // One at a time: what a neighbour does while it is offered the first may break the controller, and the others go back into the hatches then.
        for (int stacks = pendingFluids.size(); stacks > 0 && !isRemoved(); stacks--) {
            FluidStack left = bringOut(pendingFluids.removeFirst());
            if (!left.isEmpty()) {
                pendingFluids.add(left);
            }
        }
        if (!super.deliver() || !pendingFluids.isEmpty()) {
            return false;
        }
        making = null;
        makingFluid = false;
        rateUp = 1;
        rateDown = 1;
        return true;
    }

    @Override
    protected Halt whyStillOwed() {
        return whyNoRoom(items.owed(), pendingFluids);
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
     * lists for {@link #fluidsLeavingWithTheBlock} (the first version filled and forgot the rest),
     * which works the same thing out for a block that still stands.
     * A lot not yet done is called off: its charge goes back to the input hatches and the
     * products it was to make are struck, so a second call, after the hatches have been let go,
     * cannot find them and hand them out as if they had been made. Twice is the same as once.
     */
    private void handBackFluids() {
        fillAndKeepTheRest(inputTanks(), carried);
        if (!workIsDone()) {
            items.callOff();
            pendingFluids.clear();
            fillAndKeepTheRest(inputTanks(), chargeFluids);
        } else {
            fillAndKeepTheRest(outputTanks(), pendingFluids);
        }
    }

    @Override
    protected boolean isForNothing() {
        return items.owed().isEmpty() && pendingFluids.isEmpty() && holdsCharge();
    }

    /** Whether what the batch took is still there and not used up. */
    protected final boolean holdsCharge() {
        return items.holdsCharge() || !chargeFluids.isEmpty();
    }

    @Override
    protected void callOff(ServerLevel level, BlockPos pos) {
        super.callOff(level, pos);
        carried.addAll(chargeFluids);
        chargeFluids.clear();
        making = null;
        makingFluid = false;
        rateUp = 1;
        rateDown = 1;
    }

    private static void fillAndKeepTheRest(HatchFluidView tanks, List<FluidStack> fluids) {
        for (FluidStack stack : fluids) {
            stack.shrink(tanks.fill(stack.copy(), IFluidHandler.FluidAction.EXECUTE));
        }
        fluids.removeIf(FluidStack::isEmpty);
    }

    /**
     * Worked out and nothing changed: what {@link #handBackFluids} would leave over while the block still
     * stands, and what it did leave over once the block is gone. Many roll the drops of a block and leave
     * it standing (a machine that asks whether they would fit, {@code /loot}): the lot was called off by the
     * question, and the machine worked it to the end for nothing. Gate {@code
     * ChemicalPlantTests.askingWhatAPlantDropsTakesNothingFromItsLot}.
     */
    @Override
    public List<FluidStack> fluidsLeavingWithTheBlock() {
        List<FluidStack> back = new ArrayList<>(carried);
        List<FluidStack> rest = new ArrayList<>();
        if (workIsDone()) {
            outputTanks().leftOver(pendingFluids).forEach(stack -> merge(rest, stack));
        } else {
            back.addAll(chargeFluids);
        }
        inputTanks().leftOver(back).forEach(stack -> merge(rest, stack));
        return rest;
    }

    @Override
    protected void forgetFluidInHand() {
        carried.clear();
        chargeFluids.clear();
        pendingFluids.clear();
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
        items.clear();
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

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        items.save(tag, KEY_PENDING, KEY_CHARGE, registries);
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
        // Before the chassis loads: it sizes the buffer, and a lot of a larger box needs a larger one.
        lot = SavedCount.of(tag, KEY_LOT);
        super.loadAdditional(tag, registries);
        items.load(tag, KEY_PENDING, KEY_CHARGE, registries);
        readFluids(tag.getList(KEY_PENDING_FLUIDS, Tag.TAG_COMPOUND), registries, pendingFluids);
        readFluids(tag.getList(KEY_CHARGE_FLUIDS, Tag.TAG_COMPOUND), registries, chargeFluids);
        readFluids(tag.getList(KEY_CARRIED, Tag.TAG_COMPOUND), registries, carried);
        progress = SavedCount.of(tag, KEY_PROGRESS);
        lotTicks = SavedCount.of(tag, KEY_LOT_TICKS);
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
