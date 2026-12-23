package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchItemView;
import dev.symo.actualgenerators.machine.multiblock.HatchIntake;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.menu.CrudeBlastFurnaceMenu;
import dev.symo.actualgenerators.recipe.BlastSmeltingRecipe;
import dev.symo.actualgenerators.recipe.MultiblockRecipeInput;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModRecipes;
import dev.symo.actualgenerators.registry.ModSounds;
import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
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

/**
 * The first machine of the progression: a coal-fired box of Refractory Bricks that makes steel,
 * which the frames, casings, magnets and graded hatches every other machine is built from are
 * crafted out of. No FE anywhere in it.
 *
 * <p>Three by three, three or four tall (Symo, 2026-09-09: "the basic blast furnance should be
 * 3x3x4 max, the generation multiblocks should be the big ones"). The interior is the batch, so
 * a 4-tall does two at a time; and the height is the <b>draft</b>: an operation's ticks are the
 * recipe's scaled by the shortest height over the box's, so the 4-tall also runs a third faster.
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
 */
public class CrudeBlastFurnaceBlockEntity extends MultiblockControllerBlockEntity implements MenuProvider {
    private static final String KEY_PENDING = "Pending";
    private static final String KEY_CHARGE = "Charge";
    private static final String KEY_PROGRESS = "Progress";
    private static final String KEY_DURATION = "Duration";
    private static final String KEY_FUEL = "Fuel";

    /** What the running operation will put in the output hatches when it ends; empty between operations. */
    private final List<ItemStack> pending = new ArrayList<>();
    /** What the lot took out of the input hatches, kept until the work is done: a broken controller gives THIS back. */
    private final List<ItemStack> charge = new ArrayList<>();
    private int progress;
    private int duration;
    /** Burn ticks in hand. Fuel is only taken when this cannot cover an operation. */
    private int fuelPool;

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

    /** Its hatches pull what the recipes at its heat take, in their ratio, and coal into one slot. */
    @Override
    protected HatchIntake buildIntake(ServerLevel level) {
        int heat = heat();
        return HatchIntake.recipesAndFuel(HatchIntake.ingredientsOf(level, ModRecipes.BLAST_SMELTING.get(),
                recipe -> runs(recipe, heat), BlastSmeltingRecipe::ingredients), CrudeBlastFurnaceBlockEntity::isFuel);
    }

    @Override
    protected int intakeKey() {
        return heat();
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
        return Math.max(1, recipeTicks * minHeight() / Math.max(1, height));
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
        return fuelPool > 0 || !pending.isEmpty();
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
        if (pending.isEmpty() && !commit(level)) {
            return false;
        }
        progress++;
        if (progress >= duration) {
            // The work is done: from here what the lot owes is its products.
            charge.clear();
            deliver();
            if (!pending.isEmpty()) {
                // Done, and the products wait for room in the output hatches: the furnace sleeps
                // like any idle machine instead of asking every tick.
                setChanged();
                return stop(whyNoRoom(true, false));
            }
        }
        setChanged();
        return true;
    }

    /**
     * Whether the furnace runs a recipe at all: at or under its heat, and items only, since it
     * has no fluid hatch to take a fluid from or put one in. A pack's recipe with a fluid would
     * otherwise eat its charge and never give the fluid.
     */
    public static boolean runs(BlastSmeltingRecipe recipe, int heat) {
        return recipe.heat() <= heat && recipe.itemsOnly();
    }

    /**
     * Finds a recipe the charge in the input hatches covers, takes the biggest lot the box, the
     * charge and the room in the output hatches allow, and the fuel for it, and starts the clock.
     */
    private boolean commit(ServerLevel level) {
        HatchItemView charge = inputItems();
        MultiblockRecipeInput input = MultiblockRecipeInput.of(charge, 0, charge.getSlots(), List.of());
        int heat = heat();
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
                if (why == null || why == Halt.TOO_COLD) {
                    why = whyNoRoom(true, false);
                }
                continue;
            }
            if (!stoke(fuelTicksPerItem() * batch)) {
                why = Halt.NO_FUEL;
                continue;
            }
            // The fuel came out of the same hatches as the charge: a recipe that takes coal may
            // have lost part of its lot to the fire. The lot is what is left after the burn, and
            // the fire's ticks for the part that is not there go back into the pool.
            int left = Math.min(batch, MultiblockRecipeInput.of(charge, 0, charge.getSlots(), List.of()).coverage(recipe));
            fuelPool += fuelTicksPerItem() * (batch - left);
            batch = left;
            if (batch <= 0) {
                why = Halt.TOO_LITTLE;
                continue;
            }
            for (SizedIngredient ingredient : recipe.ingredients()) {
                charge.take(ingredient.ingredient(), ingredient.count() * batch, this.charge::add);
            }
            for (ItemStack result : recipe.results()) {
                pending.add(result.copyWithCount(result.getCount() * batch));
            }
            progress = 0;
            duration = ticksAtHeight(recipe.ticks(), structure().sizeY());
            return true;
        }
        if (why == null) {
            why = whyNothingMatches(input, () -> level.getRecipeManager()
                    .getAllRecipesFor(ModRecipes.BLAST_SMELTING.get()).stream().anyMatch(holder ->
                            runs(holder.value(), heat) && input.holdsSomeOfEach(holder.value().ingredients(), List.of())));
            // Coal alone is fuel waiting for a charge, not a thing the furnace has no recipe for.
            if (why == Halt.NO_RECIPE && input.items().stream().allMatch(stack -> stack.isEmpty() || isFuel(stack))) {
                why = Halt.NO_INPUT;
            }
        }
        return stop(why);
    }

    /** Burns fuel out of the input hatches until the pool covers {@code ticks}, then spends them. False, and nothing spent, when it cannot. */
    private boolean stoke(int ticks) {
        HatchItemView charge = inputItems();
        while (fuelPool < ticks) {
            int slot = charge.find(CrudeBlastFurnaceBlockEntity::isFuel);
            if (slot < 0) {
                return false;
            }
            int burn = charge.extractItem(slot, 1, false).getBurnTime(null);
            if (burn <= 0) {
                return false;
            }
            fuelPool += burn;
        }
        fuelPool -= ticks;
        return true;
    }

    /** Puts the finished lot in the output hatches. Room was reserved when it was taken; what still does not fit waits. */
    private void deliver() {
        HatchItemView products = outputItems();
        pending.replaceAll(stack -> ItemHandlerHelper.insertItem(products, stack, false));
        pending.removeIf(ItemStack::isEmpty);
        if (pending.isEmpty()) {
            progress = 0;
            duration = 0;
        } else {
            progress = duration;
        }
    }

    /**
     * A lot taken and not yet delivered goes on the floor, the hatches spill their own: its
     * charge while the work is not done, its products once it is, as the Electric Blast
     * Furnace does. Until 2026-12-19 it spilled the products from the first tick, so a
     * controller broken a tick into a lot sold the steel for nothing (Symo, 2026-12-18:
     * "breaking a multiblock while its working drops the finished output, this could be
     * abused, it should drop the inputs"). The fuel a lot burnt stays burnt.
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
        return Component.translatable("block.actualgenerators.crude_blast_furnace");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new CrudeBlastFurnaceMenu(containerId, playerInventory, this);
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(KEY_PENDING, OversizedStacks.writeAll(pending, registries));
        tag.put(KEY_CHARGE, OversizedStacks.writeAll(charge, registries));
        tag.putInt(KEY_PROGRESS, progress);
        tag.putInt(KEY_DURATION, duration);
        tag.putInt(KEY_FUEL, fuelPool);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        pending.clear();
        OversizedStacks.readAll(tag.getList(KEY_PENDING, Tag.TAG_COMPOUND), registries, pending::add);
        charge.clear();
        OversizedStacks.readAll(tag.getList(KEY_CHARGE, Tag.TAG_COMPOUND), registries, charge::add);
        progress = tag.getInt(KEY_PROGRESS);
        duration = tag.getInt(KEY_DURATION);
        fuelPool = tag.getInt(KEY_FUEL);
    }
}
