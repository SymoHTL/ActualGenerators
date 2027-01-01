package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.EnergyTier;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.InOutMachineBlockEntity;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineItemHandler;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.Remainders;
import dev.symo.actualgenerators.machine.SavedCount;
import dev.symo.actualgenerators.machine.SideConfig;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.menu.ResonanceCrusherMenu;
import dev.symo.actualgenerators.recipe.CrushingRecipe;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModRecipes;
import dev.symo.actualgenerators.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Shakes a material apart at the frequency it resonates at.
 *
 * <p>Every material has one, and the crusher does not know it until it has taken something apart
 * the slow way: the first run on an unfamiliar material is a <em>calibration</em>, which takes
 * several times as long and yields nothing but the plain result. After that the frequency is
 * written down, the material is processed at full speed, and the crusher shakes a bonus loose on
 * top of the ordinary yield.
 *
 * <p>Calibrations are per material, they stay with the crusher's item when it comes off, and a config card
 * copies them — so the second crusher on a base can be born knowing what the first one learned,
 * and a player who has done the work never does it twice.
 */
public class ResonanceCrusherBlockEntity extends InOutMachineBlockEntity implements MenuProvider {
    private static final String KEY_INPUT = "Input";
    private static final String KEY_OUTPUT = "Output";
    private static final String KEY_PROGRESS = "Progress";
    private static final String KEY_TUNED = "Tuned";
    private static final String KEY_LOT = "Lot";
    private static final String KEY_WORKING_ON = "WorkingOn";
    /** What the lowest frequency sounds at, and the highest: an octave. */
    public static final float LOWEST_PITCH = 0.71F;
    public static final float HIGHEST_PITCH = 1.41F;

    /** Both slots grow with the batch; see {@link MachineItemHandler} for why a slot is not a stack. */
    private final MachineItemHandler inputs = new MachineItemHandler(1, this::inputSlotLimit, this::contentsChanged);

    /** Plain handler so the machine can fill it; the sided view is what blocks outside insertion. */
    private final MachineItemHandler outputs = new MachineItemHandler(1, this::outputSlotLimit, this::contentsChanged);

    /** The most any loaded crushing recipe takes and gives per batch item, so the slots fit the worst case. */
    private @Nullable RecipeManager sizedFor;
    @NotSaved("sized from the recipes the level has, on the first tick (sizedFor)")
    private int mostInputs = 1;
    @NotSaved("sized from the recipes the level has, on the first tick (sizedFor)")
    private int mostOutputs = 1;

    /** Caches the last recipe looked up, so a machine chewing a stack is not a search every tick. */
    private final RecipeManager.CachedCheck<SingleRecipeInput, CrushingRecipe> recipeCheck =
            RecipeManager.createCheck(ModRecipes.CRUSHING.get());

    /** Frequencies this crusher has worked out, by recipe. Ordered so a config card is stable. */
    private final Set<ResourceLocation> tuned = new LinkedHashSet<>();

    private int progress;
    /**
     * What the progress on the clock belongs to, so swapping the input cannot inherit it. Saved
     * beside the progress: without it the first tick after every load took the progress for
     * another material's and started the crush again (2026-12-13).
     */
    private @Nullable ResourceLocation workingOn;
    /**
     * The batch the operation on the clock started with; it can shrink with the input and never
     * grow. Sized afresh every tick, an operation paid for one item for all but its last tick and
     * then crushed the 64 a pad had just topped the slot up with.
     */
    private int lot;

    public ResonanceCrusherBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RESONANCE_CRUSHER.get(),
                pos,
                state,
                () -> ServerConfig.valueOr(ServerConfig.CRUSHER_CAPACITY, 100_000),
                () -> ServerConfig.valueOr(ServerConfig.CRUSHER_TRANSFER, 1_000),
                defaultSides());
    }

    /** Material in from the top, dust out of the bottom, power in from every other face. */
    private static SideConfig defaultSides() {
        return SideConfig.powerAndItems(IoMode.INPUT);
    }

    // ------------------------------------------------------------------ balance

    @Override
    protected int baseEnergyPerTick() {
        return EnergyTier.perTick(ServerConfig.CRUSHER_ENERGY_TIER, 1);
    }

    /** Ticks one operation takes at base speed, for whatever the crusher is chewing on. */
    public int baseTicksPerOperation() {
        RecipeHolder<CrushingRecipe> holder = loadedRecipe();
        return holder == null
                ? ServerConfig.valueOr(ServerConfig.CRUSHER_TICKS, 100)
                : baseTicksFor(holder, tuned.contains(holder.id()));
    }

    /** The same, for a recipe already in hand — a calibration takes several times as long. */
    private int baseTicksFor(RecipeHolder<CrushingRecipe> holder, boolean known) {
        int ticks = knownTicks(holder.value());
        return known ? ticks : calibrationTicks(ticks);
    }

    /** What the first operation of a recipe takes that takes {@code ticks} from then on. */
    public static int calibrationTicks(int ticks) {
        return (int) Math.clamp((long) ticks * calibrationMultiplier(), 1, Integer.MAX_VALUE);
    }

    /** Ticks one operation of a recipe the crusher has calibrated takes at base speed. */
    public static int knownTicks(CrushingRecipe recipe) {
        return recipe.ticks() > 0 ? recipe.ticks() : ServerConfig.valueOr(ServerConfig.CRUSHER_TICKS, 100);
    }

    public static int calibrationMultiplier() {
        return ServerConfig.valueOr(ServerConfig.CRUSHER_CALIBRATION_MULTIPLIER, 4);
    }

    /** The chance, per item in a batch, that a tuned crusher shakes an extra one loose. */
    public static double bonusChance() {
        return ServerConfig.valueOr(ServerConfig.CRUSHER_BONUS_PERMILLE, 250) / 1000.0;
    }

    // ------------------------------------------------------------------ work

    /** A processing machine: a tier makes it crush faster and in bigger lots at the same FE per operation. */
    @Override
    public boolean acceptsTier() {
        return true;
    }

    @Override
    protected int inputsPerBatchItem() {
        sizeFromRecipes();
        return mostInputs;
    }

    /** One more than the biggest result, for the bonus a tuned run can shake loose on every item. */
    @Override
    protected int outputsPerBatchItem() {
        sizeFromRecipes();
        return mostOutputs + 1;
    }

    /** Reads the loaded crushing recipes once per reload, so a pack's fattest recipe still fits a slot. */
    private void sizeFromRecipes() {
        if (level == null || level.getRecipeManager() == sizedFor) {
            return;
        }
        int inputs = 1;
        int outputs = 1;
        for (RecipeHolder<CrushingRecipe> holder : level.getRecipeManager().getAllRecipesFor(ModRecipes.CRUSHING.get())) {
            inputs = Math.max(inputs, holder.value().inputCount());
            outputs = Math.max(outputs, holder.value().result().getCount());
        }
        mostInputs = inputs;
        mostOutputs = outputs;
        sizedFor = level.getRecipeManager();
    }

    @Override
    public WorkSound workSound() {
        return pitchedAt(frequency());
    }

    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        RecipeHolder<CrushingRecipe> holder = recipeFor(level, inputs.getStackInSlot(0));
        if (holder == null) {
            progress = 0;
            workingOn = null;
            return stop(inputs.getStackInSlot(0).isEmpty() ? Halt.NO_INPUT : Halt.NO_RECIPE);
        }
        // Progress belongs to the material it was earned on. Swapping cobble for iron ore at the
        // last tick must not finish the iron for free.
        if (!holder.id().equals(workingOn)) {
            progress = 0;
            workingOn = holder.id();
        }

        boolean known = tuned.contains(holder.id());
        int batch = batchFor(holder.value(), known);
        if (batch <= 0) {
            batch = batchPastTheSlot(holder, known);
        }
        if (batch <= 0) {
            boolean enough = inputs.getStackInSlot(0).getCount() >= Math.max(1, holder.value().inputCount());
            return stop(enough ? Halt.NO_ROOM : Halt.TOO_LITTLE);
        }
        if (progress > 0 && lot > 0) {
            batch = Math.min(batch, lot);
        }
        lot = batch;
        if (!pay(currentEnergyPerTick(batch))) {
            return false;
        }
        // A share of the operation at the speed it runs now (MachineBlockEntity.WHOLE_OPERATION).
        progress += tickOf(baseTicksFor(holder, known));
        changedWithin();
        if (progress >= WHOLE_OPERATION) {
            finish(level, holder, batch, known);
        }
        return true;
    }

    /**
     * Hands over the results and, if this was a calibration, writes the frequency down.
     *
     * <p>The calibration run itself pays nothing extra: the crusher was working out what the
     * material is, not shaking it apart properly. Everything after it does.
     */
    private void finish(ServerLevel level, RecipeHolder<CrushingRecipe> holder, int batch, boolean known) {
        CrushingRecipe recipe = holder.value();

        int count = recipe.result().getCount() * batch;
        if (known) {
            count += bonusRolls(level.getRandom(), batch, bonusChance());
        }

        ItemStack left = Remainders.of(inputs.getStackInSlot(0).copyWithCount(recipe.inputCount() * batch));
        inputs.extractItem(0, recipe.inputCount() * batch, false);
        lot = 0;
        progress = 0;
        if (!known) {
            tuned.add(holder.id());
        }
        setChanged();
        // Past the faces first, then into the slot. The batch was sized to fit; if a recipe, an upgrade or a neighbour that
        // breaks its word ever makes that untrue, the items go on the floor rather than quietly nowhere.
        spill(level, getBlockPos(), outputs.insertItem(0, handOn(recipe.result().copyWithCount(count)), false));
        if (!left.isEmpty()) {
            spill(level, getBlockPos(), outputs.insertItem(0, handOn(left), false));
        }
    }

    /** So many items of a batch are rolled for one by one. */
    private static final int ROLLED = 256;

    /**
     * One roll per item in the batch, so a bigger batch is not a better bonus per item. What a config makes larger than
     * {@link #ROLLED} gets the share the chance says for the rest: millions of rolls held the server's tick up.
     */
    public static int bonusRolls(RandomSource random, int batch, double chance) {
        double sure = Math.max(0, batch - ROLLED) * Math.clamp(chance, 0.0, 1.0);
        int extra = (int) sure;
        if (random.nextDouble() < sure - extra) {
            extra++;
        }
        for (int roll = 0; roll < Math.min(batch, ROLLED); roll++) {
            if (random.nextDouble() < chance) {
                extra++;
            }
        }
        return extra;
    }

    /**
     * How many items this operation can take on: what the input holds, what the batch allows, and
     * what the output slot has room for — including room for a bonus that might all land at once.
     */
    private int batchFor(CrushingRecipe recipe, boolean known) {
        int available = inputs.getStackInSlot(0).getCount() / Math.max(1, recipe.inputCount());
        int batch = Math.min(maxBatch(), available);
        if (batch <= 0) {
            return 0;
        }

        ItemStack result = recipe.result();
        ItemStack existing = outputs.getStackInSlot(0);
        if (!existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, result)) {
            return 0;
        }
        // Less than none where a stack upgrade was taken out over a fuller slot.
        int room = Math.max(0, outputs.limitFor(0, result) - existing.getCount());
        int perItem = result.getCount() + (known ? 1 : 0);
        return Math.min(batch, room / Math.max(1, perItem));
    }

    /**
     * The same when the slot has no room for one: as many as a neighbour the crusher hands on to would take. It holds nothing it
     * owes, so the neighbour is asked when the operation starts and once more on the tick that ends it, before the input is spent.
     */
    private int batchPastTheSlot(RecipeHolder<CrushingRecipe> holder, boolean known) {
        CrushingRecipe recipe = holder.value();
        int batch = Math.min(maxBatch(), inputs.getStackInSlot(0).getCount() / Math.max(1, recipe.inputCount()));
        if (batch > 0 && progress > 0 && lot > 0) {
            batch = Math.min(batch, lot);
            if (progress + tickOf(baseTicksFor(holder, known)) < WHOLE_OPERATION) {
                return batch;
            }
        }
        int each = Math.max(1, recipe.result().getCount() + (known ? 1 : 0));
        return batch <= 0 ? 0 : wouldTake(recipe.result().copyWithCount(each * batch)) / each;
    }

    private @Nullable RecipeHolder<CrushingRecipe> recipeFor(ServerLevel level, ItemStack input) {
        if (input.isEmpty()) {
            return null;
        }
        return recipeCheck.getRecipeFor(new SingleRecipeInput(input), level).orElse(null);
    }

    /** The recipe for whatever is in the input slot, on either side. */
    public @Nullable RecipeHolder<CrushingRecipe> loadedRecipe() {
        return level instanceof ServerLevel serverLevel ? recipeFor(serverLevel, inputs.getStackInSlot(0)) : null;
    }

    /** Whether the crusher already knows the frequency of what it is holding. */
    public boolean isTuned() {
        RecipeHolder<CrushingRecipe> holder = loadedRecipe();
        return holder != null && tuned.contains(holder.id());
    }

    /** The frequency of what it is holding, or zero when it is holding nothing it can crush. */
    public int frequency() {
        RecipeHolder<CrushingRecipe> holder = loadedRecipe();
        return holder == null ? 0 : CrushingRecipe.frequencyOf(holder.id());
    }

    /** The crusher at a frequency: each material rings at its own, 0 (nothing loaded) at the middle. */
    public static WorkSound pitchedAt(int frequency) {
        WorkSound sound = WorkSound.of(ModSounds.CRUSHER_WORK, 0.22F);
        return frequency <= 0 ? sound : sound.at(CrushingRecipe.shareOf(frequency), LOWEST_PITCH, HIGHEST_PITCH);
    }

    /** The batch the current operation would run at, for the readout. */
    public int currentBatch() {
        RecipeHolder<CrushingRecipe> holder = loadedRecipe();
        int fits = holder == null ? 0 : batchFor(holder.value(), tuned.contains(holder.id()));
        return progress > 0 && lot > 0 ? Math.min(fits, lot) : fits;
    }

    public int progress() {
        return progress;
    }

    @Override
    public double progressFraction() {
        return shareShown(progress);
    }

    /** Recipes this crusher has calibrated. Exposed so a config card can copy them. */
    @Override
    public List<String> learned() {
        List<String> ids = new ArrayList<>(tuned.size());
        for (ResourceLocation id : tuned) {
            ids.add(id.toString());
        }
        return ids;
    }

    /**
     * Takes on calibrations copied from another crusher.
     *
     * <p>Added to rather than replacing what this one knows: pasting a card is a player teaching a
     * machine something, and teaching it one thing should not make it forget another.
     */
    @Override
    public void applyLearned(List<String> ids) {
        for (String id : ids) {
            ResourceLocation parsed = ResourceLocation.tryParse(id);
            if (parsed != null) {
                tuned.add(parsed);
            }
        }
        wake();
        setChanged();
    }

    // ------------------------------------------------------------------ inventory access

    @Override
    public ItemStackHandler inputHandler() {
        return inputs;
    }

    @Override
    public ItemStackHandler outputHandler() {
        return outputs;
    }

    // ------------------------------------------------------------------ menu

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ResonanceCrusherMenu(containerId, playerInventory, this);
    }

    // ------------------------------------------------------------------ on its item

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!tuned.isEmpty()) {
            components.set(ModDataComponents.CALIBRATIONS.get(), tuned.stream().sorted().toList());
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        List<ResourceLocation> known = input.get(ModDataComponents.CALIBRATIONS.get());
        if (known != null) {
            tuned.addAll(known);
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove(KEY_TUNED);
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(KEY_INPUT, inputs.serializeNBT(registries));
        tag.put(KEY_OUTPUT, outputs.serializeNBT(registries));
        tag.putInt(KEY_PROGRESS, progress);
        tag.putInt(KEY_LOT, lot);
        if (workingOn != null) {
            tag.putString(KEY_WORKING_ON, workingOn.toString());
        }
        ListTag learned = new ListTag();
        for (ResourceLocation id : tuned) {
            learned.add(StringTag.valueOf(id.toString()));
        }
        tag.put(KEY_TUNED, learned);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        OversizedStacks.load(tag, KEY_INPUT, inputs, registries);
        OversizedStacks.load(tag, KEY_OUTPUT, outputs, registries);
        progress = SavedCount.of(tag, KEY_PROGRESS);
        lot = SavedCount.of(tag, KEY_LOT);
        workingOn = tag.contains(KEY_WORKING_ON) ? ResourceLocation.tryParse(tag.getString(KEY_WORKING_ON)) : null;
        tuned.clear();
        for (Tag entry : tag.getList(KEY_TUNED, Tag.TAG_STRING)) {
            ResourceLocation id = ResourceLocation.tryParse(entry.getAsString());
            if (id != null) {
                tuned.add(id);
            }
        }
    }
}
