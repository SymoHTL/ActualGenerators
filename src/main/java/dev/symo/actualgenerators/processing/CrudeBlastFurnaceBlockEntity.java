package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.Remainders;
import dev.symo.actualgenerators.machine.SavedCount;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchIntake;
import dev.symo.actualgenerators.machine.multiblock.HatchItemView;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.menu.CrudeBlastFurnaceMenu;
import dev.symo.actualgenerators.recipe.BlastSmeltingRecipe;
import dev.symo.actualgenerators.recipe.MultiblockRecipeInput;
import dev.symo.actualgenerators.recipe.Shortfall;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModRecipes;
import dev.symo.actualgenerators.registry.ModSounds;
import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The first machine of the progression: a coal-fired box of Refractory Bricks that makes steel,
 * which the frames, casings, magnets and graded hatches every other machine is built from are
 * crafted out of. No FE anywhere in it.
 *
 * <p>Three by three, three or four tall: this basic furnace stays small, and the big multiblocks
 * are the ones that generate. The interior is the batch, so a 4-tall does two at a time; and the
 * height is the <b>draft</b>: an operation's ticks are the recipe's scaled by the shortest height
 * over the box's, so the 4-tall also runs a third faster.
 *
 * <p><b>The controller has no slots of its own.</b> Hatches are the only doors and they hold the
 * goods, fuel included: coal, dust and flux go in an item input hatch's slots, the furnace takes
 * its charge and its fuel out of every input hatch in the wall, and the steel lands in an item
 * output hatch's slots, from where it can be pulled.
 *
 * <p>Fire is a pool of burn ticks like a vanilla furnace's, filled from the fuel in the hatches
 * only when an operation needs more than the pool holds, and drawn {@code fuelTicksPerItem}
 * times the batch at the moment the charge is taken -- nothing burns while the furnace waits.
 * Consume first: the charge and the fuel are gone when the operation starts, and the products
 * land when it ends.
 *
 * <p>Set to Smelting, it does a plain furnace's recipes instead of its own, on the same fuel and the same draft
 * ({@link PlainSmelting}).
 */
public class CrudeBlastFurnaceBlockEntity extends MultiblockControllerBlockEntity implements BlastFurnace, MenuProvider {
    private static final String KEY_PENDING = "Pending";
    private static final String KEY_CHARGE = "Charge";
    private static final String KEY_PROGRESS = "Progress";
    private static final String KEY_DURATION = "Duration";
    private static final String KEY_FUEL = "Fuel";

    /** What the running lot took, and what it will put into the output hatches when it ends. */
    private final ItemLot items = new ItemLot();
    private int progress;
    private int duration;
    /** Burn ticks in hand. Fuel is only taken when this cannot cover an operation. */
    private int fuelPool;
    /** Its own recipes, or a plain furnace's. */
    private final PlainSmelting smelting = new PlainSmelting(() -> {
        wake();
        setChanged();
    });

    public CrudeBlastFurnaceBlockEntity(BlockPos pos, BlockState state) {
        // No buffer and no face rate: nothing electric happens in a brick furnace.
        super(ModBlockEntities.CRUDE_BLAST_FURNACE.get(), pos, state, () -> 0L);
    }

    // ------------------------------------------------------------------ config

    public static int minHeight() {
        return ServerConfig.valueOr(ServerConfig.CRUDE_FURNACE_MIN_HEIGHT, 3);
    }

    public static int fuelTicksPerItem() {
        return ServerConfig.valueOr(ServerConfig.CRUDE_FURNACE_FUEL_TICKS_PER_ITEM, 200);
    }

    /** The heat rank this furnace fires: recipes up to it run here, hotter ones wait for the electric one. */
    public static int heat() {
        return ServerConfig.valueOr(ServerConfig.CRUDE_FURNACE_HEAT, 1);
    }

    public static boolean isFuel(ItemStack stack) {
        return !stack.isEmpty() && stack.is(ModTags.Items.BLAST_FUEL) && stack.getBurnTime(null) > 0;
    }

    // ------------------------------------------------------------------ the structure's say

    @Override
    protected int longestSize(Extent extent) {
        return extent == Extent.HEIGHT ? ServerConfig.valueOr(ServerConfig.CRUDE_FURNACE_MAX_HEIGHT, 4) : 3;
    }

    @Override
    public int minSize(Extent extent) {
        return extent == Extent.HEIGHT ? minHeight() : 3;
    }

    /** Only the height is the player's: the footprint is three by three and that is the furnace. */
    @Override
    public Extent[] sliders() {
        return new Extent[] {Extent.HEIGHT};
    }

    @Override
    public Block shellCasing() {
        return ModBlocks.REFRACTORY_BRICKS.get();
    }

    /** Items in and out, and redstone: there is no FE to offer an energy hatch and no tank for a fluid one. */
    @Override
    public boolean acceptsHatch(HatchKind kind, HatchDirection direction) {
        return kind == HatchKind.ITEM || kind == HatchKind.REDSTONE;
    }

    /** Its hatches pull what the recipes at its heat take, in their ratio, or whatever a furnace smelts, and coal into one slot. */
    @Override
    protected HatchIntake buildIntake(ServerLevel level) {
        if (smelting.isOn()) {
            return HatchIntake.anyOfAndFuel(PlainSmelting.intake(level), CrudeBlastFurnaceBlockEntity::isFuel);
        }
        int heat = heat();
        return HatchIntake.recipesAndFuel(HatchIntake.ingredientsOf(level, ModRecipes.BLAST_SMELTING.get(),
                recipe -> recipe.runsAt(heat), BlastSmeltingRecipe::ingredients), CrudeBlastFurnaceBlockEntity::isFuel);
    }

    /** Nought for smelting, which takes the same at every heat; the heat in the config is never nought. */
    @Override
    protected int intakeKey() {
        return smelting.isOn() ? 0 : heat();
    }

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
        return items.owed().isEmpty();
    }

    @Override
    public List<String> learned() {
        return smelting.learned();
    }

    @Override
    public void applyLearned(List<String> learned) {
        smelting.applyLearned(learned);
    }

    /** Ticks a lot of plain smelting takes in the shortest box. */
    public static int smeltingTicks() {
        return ServerConfig.valueOr(ServerConfig.CRUDE_FURNACE_SMELTING_TICKS, 20);
    }

    /** Operations at a time: one per block of interior. */
    @Override
    public int maxBatch() {
        return batchFor(interiorVolume());
    }

    /** The lot of a box with this interior. */
    public static int batchFor(int interior) {
        return Math.max(1, interior);
    }

    /** Ticks an operation takes in a box this tall: the recipe's, scaled by the draft. */
    public static int ticksAtHeight(int recipeTicks, int height) {
        return (int) Math.clamp((long) recipeTicks * minHeight() / Math.max(1, height), 1, Integer.MAX_VALUE);
    }

    @Override
    public boolean acceptsUpgrade(UpgradeType type) {
        return false;
    }

    @Override
    public @Nullable IEnergyStorage hatchEnergy() {
        return null;
    }

    /** Nothing electric on any face, so nothing for a cable to find either. */
    @Override
    public @Nullable IEnergyStorage energyForSide(@Nullable Direction side) {
        return null;
    }

    @Override
    protected void onStructureChanged() {
        wake();
        setChanged();
    }

    /** In thousandths: a thousand at the shortest box, more for every course above it. */
    public int draftPermille() {
        Structure box = structure();
        return box == null ? 0 : box.sizeY() * 1000 / Math.max(1, minHeight());
    }

    // ------------------------------------------------------------------ work

    @Override
    protected int baseEnergyPerTick() {
        return 0;
    }

    @Override
    public int ticksLeft() {
        return Math.max(0, duration - progress);
    }

    @Override
    public double progressFraction() {
        return duration > 0 ? progress / (double) duration : 0;
    }

    public int duration() {
        return duration;
    }

    public int fuelPool() {
        return fuelPool;
    }

    public boolean lit() {
        return fuelPool > 0 || !items.owed().isEmpty();
    }

    @Override
    public WorkSound workSound() {
        return WorkSound.of(ModSounds.FURNACE_BREATH, 0.6F);
    }

    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        if (!isFormed()) {
            return stop(Halt.NOT_FORMED);
        }
        if (items.isForNothing()) {
            items.takeLeavings(false, stack -> spill(level, pos, stack));
            progress = 0;
            duration = 0;
            // It may not have worked before either: unsaved, the next start of the world would hand it all back again.
            setChanged();
        }
        if (items.owed().isEmpty() && !commit(level)) {
            return false;
        }
        progress++;
        if (progress >= duration) {
            // The work is done: from here what the lot owes is its products.
            items.workDone();
            deliver();
            if (!items.owed().isEmpty()) {
                // Done, and the products wait for room in the output hatches: the furnace sleeps
                // like any idle machine instead of asking every tick.
                setChanged();
                return stop(whyNoRoom(items.owed(), List.of()));
            }
        }
        changedWithin();
        return true;
    }

    /**
     * Finds a recipe the charge in the input hatches covers, takes the biggest lot the box, the
     * charge and the room in the output hatches allow, and the fuel for it, and starts the clock.
     */
    private boolean commit(ServerLevel level) {
        HatchItemView charge = inputItems();
        MultiblockRecipeInput input = MultiblockRecipeInput.of(charge, 0, charge.getSlots(), List.of());
        if (smelting.isOn()) {
            Halt why = smelting.begin(level, input, (takes, makes) -> start(charge, input, takes, makes, smeltingTicks()));
            return why == Halt.NONE || stop(why != Halt.NO_RECIPE ? why : nothingMatches(input, () -> Shortfall.NOTHING_FITS));
        }
        int heat = heat();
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
            Halt inTheWay = start(charge, input, recipe.ingredients(), recipe.results(), recipe.ticks());
            if (inTheWay == Halt.NONE) {
                return true;
            }
            if (why == null || why == Halt.TOO_COLD || inTheWay == Halt.NO_FUEL || inTheWay == Halt.TOO_LITTLE) {
                why = inTheWay;
            }
        }
        return stop(why != null ? why : nothingMatches(input, () -> Shortfall.of(input, level.getRecipeManager()
                .getAllRecipesFor(ModRecipes.BLAST_SMELTING.get()).stream().map(RecipeHolder::value).filter(recipe -> recipe.runsAt(heat)))));
    }

    /**
     * Takes the biggest lot the box, the charge, the room and the fire allow, and starts the clock.
     *
     * @param ticks what it takes in the shortest box
     * @return {@link Halt#NONE} once it runs, else what is in the way
     */
    private Halt start(HatchItemView charge, MultiblockRecipeInput input, List<SizedIngredient> takes, List<ItemStack> makes, int ticks) {
        List<ItemStack> leaving = Remainders.with(makes, takes);
        int batch = roomFor(leaving, Math.min(maxBatch(), input.coverage(takes, List.of())));
        if (batch <= 0) {
            return whyNoRoom(leaving, List.of());
        }
        batch = stoke(batch);
        if (batch <= 0) {
            return Halt.NO_FUEL;
        }
        // The fuel came out of the same hatches as the charge: a recipe that takes coal may
        // have lost part of its lot to the fire. The lot is what is left after the burn, and
        // the fire's ticks for the part that is not there go back into the pool.
        // And what a fuel leaves behind may lie where the products were to go.
        int left = roomFor(leaving, Math.min(batch,
                MultiblockRecipeInput.of(charge, 0, charge.getSlots(), List.of()).coverage(takes, List.of())));
        fuelPool = bank((long) fuelTicksPerItem() * (batch - left));
        if (left <= 0) {
            return Halt.TOO_LITTLE;
        }
        items.start(charge, takes, makes, left);
        progress = 0;
        duration = ticksAtHeight(ticks, structure().sizeY());
        return Halt.NONE;
    }

    /** As {@link #whyNothingMatches}; coal alone is fuel waiting for a charge, not a thing the furnace has no recipe for. */
    private Halt nothingMatches(MultiblockRecipeInput input, Supplier<Shortfall> nearest) {
        Halt why = whyNothingMatches(input, nearest);
        boolean onlyFuel = input.items().stream().allMatch(stack -> stack.isEmpty() || isFuel(stack));
        return onlyFuel && (why == Halt.NO_RECIPE || why == Halt.INGREDIENT_MISSING) ? Halt.NO_INPUT : why;
    }

    /** The pool with these burn ticks on top. A pack's fuel may burn for longer than the pool can count: it is full then. */
    private int bank(long ticks) {
        return (int) Math.min(Integer.MAX_VALUE, fuelPool + ticks);
    }

    /**
     * Burns fuel out of the input hatches until the pool covers {@code wanted} operations or there is no more, and spends
     * what they cost.
     *
     * @return how many the fire is good for, at most {@code wanted}: what is left of a fire makes what it is good for
     */
    private int stoke(int wanted) {
        HatchItemView charge = inputItems();
        while (fuelPool < (long) fuelTicksPerItem() * wanted) {
            int slot = charge.find(CrudeBlastFurnaceBlockEntity::isFuel);
            if (slot < 0) {
                break;
            }
            ItemStack fuel = charge.extractItem(slot, 1, false);
            int burn = fuel.getBurnTime(null);
            if (burn <= 0) {
                break;
            }
            fuelPool = bank(burn);
            // Whether a lot starts or not: the hatch it came out of, in the next chunk maybe, is written without it.
            setChanged();
            ItemStack left = Remainders.of(fuel);
            if (!left.isEmpty() && level != null) {
                spill(level, worldPosition, bringOut(left));
            }
        }
        int good = Math.min(wanted, fuelPool / fuelTicksPerItem());
        fuelPool -= fuelTicksPerItem() * good;
        return good;
    }

    /** Brings out the finished lot. Room was reserved when it was taken; what still does not fit waits. */
    private void deliver() {
        items.deliver(this::bringOut);
        if (items.owed().isEmpty()) {
            progress = 0;
            duration = 0;
        } else {
            progress = duration;
        }
    }

    /** As {@link LotMachineBlockEntity#takeContents}: this furnace holds a lot too, and runs on fuel instead of a buffer. */
    @Override
    protected void takeContents(Consumer<ItemStack> to) {
        super.takeContents(to);
        items.takeLeavings(progress >= duration, to);
    }

    // ------------------------------------------------------------------ menu

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new CrudeBlastFurnaceMenu(containerId, playerInventory, this);
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        items.save(tag, KEY_PENDING, KEY_CHARGE, registries);
        tag.putInt(KEY_PROGRESS, progress);
        tag.putInt(KEY_DURATION, duration);
        tag.putInt(KEY_FUEL, fuelPool);
        smelting.save(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.load(tag, KEY_PENDING, KEY_CHARGE, registries);
        progress = SavedCount.of(tag, KEY_PROGRESS);
        duration = SavedCount.of(tag, KEY_DURATION);
        fuelPool = SavedCount.of(tag, KEY_FUEL);
        smelting.load(tag);
    }
}
