package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.EnergyTier;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.MachineItemHandler;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.Remainders;
import dev.symo.actualgenerators.machine.SavedCount;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchIntake;
import dev.symo.actualgenerators.machine.multiblock.HatchItemView;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.menu.ResonanceCrusherMenu;
import dev.symo.actualgenerators.processing.PlantShape.Part;
import dev.symo.actualgenerators.recipe.CrushingRecipe;
import dev.symo.actualgenerators.recipe.MultiblockRecipeInput;
import dev.symo.actualgenerators.recipe.Shortfall;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModRecipes;
import dev.symo.actualgenerators.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Shakes a material apart at the frequency it resonates at, between the prongs of a tuning fork.
 *
 * <p><b>The shape</b> is one slider with three stops ({@link PlantShape#fork}): a beam on the ground with a
 * prong on each end, and the controller in the middle of the beam's front. Hatches stand anywhere in the casing of beam and
 * prongs, none in the coil at a prong's foot, and the gap between the prongs is empty. It works in lots like the other
 * multiblocks on FE ({@link LotMachineBlockEntity}).
 *
 * <p><b>Tuning.</b> Every material has a frequency, and the crusher does not know it until it has taken one ore apart
 * the slow way: that first run is a <em>calibration</em>, which takes several times as long and yields nothing but the
 * plain result. After that the frequency is written down and the material is crushed at full speed and by the lot. An ore
 * is then done in less time and for less FE ({@link #knownTicks}) and gives no more than it says; of everything else the
 * crusher shakes a bonus loose on top of the ordinary yield. A material it does not know goes before those it knows,
 * and of those the one there is the most of.
 *
 * <p>Calibrations are per material, they stay with the crusher's item when it comes off, and a config card
 * copies them, so the second crusher on a base can be born knowing what the first one learned,
 * and a player who has done the work never does it twice.
 *
 * <p>It was a machine of one block once, with two slots and a tier. What one of those still held is kept until somebody
 * opens its window, or falls out with the block ({@link #handBack}).
 */
public class ResonanceCrusherBlockEntity extends LotMachineBlockEntity {
    /** What the one-block machine had in its two slots. */
    private static final String KEY_INPUT = "Input";
    private static final String KEY_OUTPUT = "Output";
    private static final String KEY_PROGRESS = "Progress";
    private static final String KEY_TUNED = "Tuned";
    private static final String KEY_LOT = "Lot";
    private static final String KEY_WORKING_ON = "WorkingOn";
    private static final String KEY_PENDING = "Pending";
    private static final String KEY_CHARGE = "Charge";
    private static final String KEY_LOT_TICKS = "LotTicks";
    /** What the lowest frequency sounds at, and the highest: an octave. */
    public static final float LOWEST_PITCH = 0.71F;
    public static final float HIGHEST_PITCH = 1.41F;

    /** Left from when it was one block: nothing goes in any more. */
    private final MachineItemHandler keptInput = new MachineItemHandler(1, () -> MachineItemHandler.MOST_PER_SLOT, this::setChanged);
    private final MachineItemHandler keptOutput = new MachineItemHandler(1, () -> MachineItemHandler.MOST_PER_SLOT, this::setChanged);

    /** Frequencies this crusher has worked out, by recipe. Ordered so a config card is stable. */
    private final Set<ResourceLocation> tuned = new LinkedHashSet<>();

    /** The recipe of the running lot, or between lots of the last one: what a client is told falls between the prongs. */
    private @Nullable ResourceLocation workingOn;

    /** One batch in this many goes to the next material in turn. */
    static final int TURN_EVERY = 4;
    /** Batches begun since a material had its turn, and which it was. */
    @NotSaved("only says whose turn it is: after a load the turns begin again")
    private int sinceATurn;
    @NotSaved("only says whose turn it is: after a load the turns begin again")
    private @Nullable ResourceLocation lastInTurn;

    public ResonanceCrusherBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RESONANCE_CRUSHER.get(), pos, state,
                () -> ServerConfig.valueOr(ServerConfig.CRUSHER_CAPACITY_PER_OPERATION, 16_000L));
    }

    // ------------------------------------------------------------------ the shape

    @Override
    public int sideAt(int stop) {
        return PlantShape.fork(stop).across();
    }

    @Override
    public int tallAt(int stop) {
        return PlantShape.fork(stop).tall();
    }

    @Override
    public int deepAt(int stop) {
        return PlantShape.fork(stop).deep();
    }

    @Override
    public int operationsAt(int stop) {
        return PlantShape.fork(stop).operations();
    }

    /** A fork is wider than it is deep, whichever way it faces. */
    @Override
    public int stopOf(Structure box) {
        return stopAcross(Math.max(box.sizeX(), box.sizeZ()));
    }

    /** What the fork has at a position of a box of its size, or null for nothing. */
    public final @Nullable Part partAt(BlockPos min, BlockPos max, BlockPos pos) {
        int stop = stopAcross(Math.max(max.getX() - min.getX(), max.getZ() - min.getZ()) + 1);
        return stop == 0 ? null : PlantShape.fork(stop).partAt(worldPosition, facing(getBlockState()), pos);
    }

    @Override
    public Requirement requirementAt(BlockPos min, BlockPos max, BlockPos pos) {
        Part part = partAt(min, max, pos);
        if (part == null) {
            return Requirement.FREE;
        }
        return switch (part) {
            case CASING -> Requirement.SHELL;
            case INSIDE -> Requirement.INTERIOR;
            default -> Requirement.SPECIAL;
        };
    }

    /** The room between the prongs is open to the sky: snow that falls into it is no reason to come apart. */
    @Override
    public boolean interiorAccepts(BlockPos pos, BlockState state) {
        return super.interiorAccepts(pos, state) || state.is(Blocks.SNOW);
    }

    @Override
    public @Nullable Block specialCasing(BlockPos min, BlockPos max, BlockPos pos) {
        return partAt(min, max, pos) == Part.COIL ? ModBlocks.MAGNET_COIL.get() : null;
    }

    /** The Copper Heating Coil as well, which a fork was built with before it had a coil of its own. Nothing asks for one any more. */
    @Override
    public boolean specialAccepts(BlockPos min, BlockPos max, BlockPos pos, BlockState state) {
        return super.specialAccepts(min, max, pos, state) || partAt(min, max, pos) == Part.COIL && state.is(ModBlocks.COPPER_HEATING_COIL.get());
    }

    /** The lowest course of the beam, its ends first: no smaller stop reaches there. */
    @Override
    protected List<BlockPos> landmarks(BlockPos min, BlockPos max) {
        return farthestFirst(min, max.atY(min.getY()), pos -> true);
    }

    /** What it crushes at a time is no room inside. */
    @Override
    public Component previewLabel(int width, int height, int depth) {
        int stop = Math.clamp(width, MIN_STOP, MAX_STOP);
        return Component.translatable("gui.actualgenerators.crusher.preview.label", Numbers.sent(stop),
                Numbers.sides(sideAt(stop), tallAt(stop), deepAt(stop)), Numbers.sent(operationsAt(stop)));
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
    protected HatchIntake buildIntake(ServerLevel level) {
        return HatchIntake.recipes(HatchIntake.ingredientsOf(level, ModRecipes.CRUSHING.get(), recipe -> true, CrushingRecipe::ingredients));
    }

    /** The two ends of the gap between the prongs of the fork that stands, or null while none does. */
    public BlockPos @Nullable [] gap() {
        Structure box = structure();
        int stop = box == null ? 0 : stopOf(box);
        if (stop == 0) {
            return null;
        }
        Direction facing = facing(getBlockState());
        int half = PlantShape.betweenTheProngs(stop) / 2;
        return corners(worldPosition.relative(facing.getClockWise(), -half).above(PlantShape.overTheBeam(stop)),
                worldPosition.relative(facing.getClockWise(), half).above(tallAt(stop) - 1).relative(facing.getOpposite(), deepAt(stop) - 1));
    }

    /** Crumbs of ore a tick that fall between the prongs of a fork of this size while it works. */
    public static float crumbsATick(int stop) {
        return stop == MIN_STOP ? 0.4F : stop < MAX_STOP ? 1.2F : 3;
    }

    /** Where one of them comes loose: anywhere in the {@link #gap()}, and not in the face of a prong. */
    public static Vec3 crumb(BlockPos[] gap, RandomSource random) {
        return new Vec3(between(gap[0].getX(), gap[1].getX(), random), between(gap[0].getY(), gap[1].getY(), random),
                between(gap[0].getZ(), gap[1].getZ(), random));
    }

    private static double between(int first, int last, RandomSource random) {
        double edge = 0.15;
        return first + edge + random.nextDouble() * (last + 1 - first - 2 * edge);
    }

    // ------------------------------------------------------------------ balance

    /** FE a tick for one ore, before upgrades: the crusher's energy tier. */
    public static int energyPerOreTick() {
        return EnergyTier.perTick(ServerConfig.CRUSHER_ENERGY_TIER, 1);
    }

    @Override
    protected int baseEnergyPerTick() {
        return energyPerOreTick();
    }

    /** What the first operation of a recipe takes that says {@code ticks}. */
    public static int calibrationTicks(int ticks) {
        return (int) Math.clamp((long) ticks * calibrationMultiplier(), 1, Integer.MAX_VALUE);
    }

    /** Ticks one operation takes at base speed by the recipe alone, before the crusher has anything of knowing it. */
    public static int plainTicks(CrushingRecipe recipe) {
        return recipe.ticks() > 0 ? recipe.ticks() : ServerConfig.valueOr(ServerConfig.CRUSHER_TICKS, 100);
    }

    /** Ticks one operation of a recipe the crusher has calibrated takes at base speed: less than it says for an ore, and so less FE. */
    public static int knownTicks(CrushingRecipe recipe) {
        int plain = plainTicks(recipe);
        return recipe.ore() ? (int) Math.max(1, plain - (long) plain * oreSavingPermille() / 1000) : plain;
    }

    /** How much of an ore's time, and so of its FE, a tuned crusher saves. */
    public static int oreSavingPermille() {
        return ServerConfig.valueOr(ServerConfig.CRUSHER_ORE_SAVING_PERMILLE, 250);
    }

    public static int calibrationMultiplier() {
        return ServerConfig.valueOr(ServerConfig.CRUSHER_CALIBRATION_MULTIPLIER, 4);
    }

    /** The chance, per item in a batch of anything but an ore, that a tuned crusher shakes an extra one loose. */
    public static double bonusChance() {
        return ServerConfig.valueOr(ServerConfig.CRUSHER_BONUS_PERMILLE, 250) / 1000.0;
    }

    // ------------------------------------------------------------------ work

    /**
     * Of the materials the input hatches hold and the output hatches have room for, one the crusher does not know yet, a
     * single ore of it; else the one it can take the most of, and as much as the box, the charge and the room allow. Of
     * several it can take as much of they take turns, and every {@link #TURN_EVERY}th batch is the next one's in turn whatever
     * there is of it: a few ores of a rare one would wait for as long as another keeps coming in.
     */
    @Override
    protected boolean commit(ServerLevel level) {
        HatchItemView hatches = inputItems();
        MultiblockRecipeInput input = MultiblockRecipeInput.of(hatches, 0, hatches.getSlots(), List.of());
        List<RecipeHolder<CrushingRecipe>> recipes = input.holdsNothing() ? List.of()
                : level.getRecipeManager().getAllRecipesFor(ModRecipes.CRUSHING.get());
        Halt why = null;
        RecipeHolder<CrushingRecipe> best = null;
        int batch = 0;
        boolean known = true;
        boolean turn = sinceATurn == TURN_EVERY - 1;
        int after = placeOf(turn ? lastInTurn : workingOn, recipes);
        for (int step = 1; step <= recipes.size(); step++) {
            RecipeHolder<CrushingRecipe> holder = recipes.get((after + step) % recipes.size());
            CrushingRecipe recipe = holder.value();
            int covered = input.coverage(recipe.ingredients(), List.of());
            boolean knows = tuned.contains(holder.id());
            int most = Math.min(covered, knows ? maxBatch() : 1);
            if (most <= 0 || knows && best != null && (turn || most <= batch)) {
                continue;
            }
            // With room for the bonus of every item of it, which might all land at once.
            List<ItemStack> leaving = Remainders.with(
                    List.of(recipe.result().copyWithCount(recipe.result().getCount() + (knows && !recipe.ore() ? 1 : 0))), recipe.ingredients());
            int fits = roomFor(leaving, most);
            if (fits <= 0) {
                why = why == null ? whyNoRoom(leaving, List.of()) : why;
            } else if (!knows || fits > batch) {
                best = holder;
                batch = fits;
                known = knows;
                if (!knows) {
                    break;
                }
            }
        }
        if (best == null) {
            return stop(why != null ? why : whyNothingMatches(input, () -> recipes.stream()
                    .anyMatch(holder -> input.holdsSomeOfEach(holder.value().ingredients(), List.of())) ? Shortfall.TOO_LITTLE : Shortfall.NOTHING_FITS));
        }
        CrushingRecipe recipe = best.value();
        items.start(hatches, recipe.ingredients(), List.of(recipe.result()), batch);
        if (known && !recipe.ore()) {
            items.owe(recipe.result().copyWithCount(bonusRolls(level.getRandom(), batch, bonusChance())));
        }
        lot = batch;
        sinceATurn = turn ? 0 : sinceATurn + 1;
        lastInTurn = turn ? best.id() : lastInTurn;
        progress = 0;
        lotTicks = known ? knownTicks(recipe) : calibrationTicks(plainTicks(recipe));
        if (!best.id().equals(workingOn)) {
            workingOn = best.id();
            // The one thing of its work a client is told, and only when it is another: what falls between the prongs.
            syncToClients();
        }
        return true;
    }

    /** Where a recipe stands in the list, or before its first for one that is not in it. */
    private static int placeOf(@Nullable ResourceLocation recipe, List<RecipeHolder<CrushingRecipe>> recipes) {
        for (int i = 0; i < recipes.size(); i++) {
            if (recipes.get(i).id().equals(recipe)) {
                return i;
            }
        }
        return -1;
    }

    /** Whatever ran to its end rang at its frequency: from here the crusher knows it. */
    @Override
    protected void workDone() {
        super.workDone();
        if (workingOn != null) {
            tuned.add(workingOn);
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

    /** Whether the crusher knows the frequency of what it is at. */
    public boolean isTuned() {
        return lot > 0 && workingOn != null && tuned.contains(workingOn);
    }

    /** Whether what it is at is an ore, which knowing it makes quicker and not more. */
    public boolean isAtAnOre() {
        return lot > 0 && workingOn != null && level != null && level.getRecipeManager().byKey(workingOn)
                .map(holder -> holder.value() instanceof CrushingRecipe recipe && recipe.ore()).orElse(false);
    }

    /** The frequency of what it is at, or zero between lots. */
    public int frequency() {
        return lot > 0 && workingOn != null ? CrushingRecipe.frequencyOf(workingOn) : 0;
    }

    /** What is seen falling between the prongs: an ore of the running lot, or one its recipe takes. */
    public ItemStack crushing() {
        if (!items.charge().isEmpty()) {
            return items.charge().getFirst();
        }
        if (workingOn == null || level == null) {
            return ItemStack.EMPTY;
        }
        return level.getRecipeManager().byKey(workingOn)
                .map(holder -> holder.value() instanceof CrushingRecipe recipe && recipe.input().getItems().length > 0
                        ? recipe.input().getItems()[0] : ItemStack.EMPTY).orElse(ItemStack.EMPTY);
    }

    // ------------------------------------------------------------------ its sound

    @Override
    public WorkSound workSound() {
        return pitchedAt(frequency());
    }

    /** The crusher at a frequency: each material rings at its own, 0 (nothing in work) at the middle. */
    public static WorkSound pitchedAt(int frequency) {
        WorkSound sound = WorkSound.of(ModSounds.CRUSHER_WORK, 0.22F);
        return frequency <= 0 ? sound : sound.at(CrushingRecipe.shareOf(frequency), LOWEST_PITCH, HIGHEST_PITCH);
    }

    // ------------------------------------------------------------------ what it has learned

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

    // ------------------------------------------------------------------ what the one-block machine held

    /** Whether something is left of the time it was one block: an ore, its dust or a tier upgrade. */
    private boolean keepsOldThings() {
        return !keptInput.getStackInSlot(0).isEmpty() || !keptOutput.getStackInSlot(0).isEmpty() || !tierSlot().getStackInSlot(0).isEmpty();
    }

    /** A crusher of one block held ore, dust and a tier upgrade, which the fork has no place for: whoever opens it has them. */
    private void handBack(Player player) {
        if (!keepsOldThings() || player.isSpectator()) {
            return;
        }
        for (ItemStackHandler slot : List.of(keptInput, keptOutput, tierSlot())) {
            ItemStack held = slot.getStackInSlot(0);
            while (!held.isEmpty()) {
                // A piece at a time, each out of the slot before it is anywhere else.
                player.getInventory().placeItemBackInInventory(held.split(Math.max(1, held.getMaxStackSize())));
            }
            slot.setStackInSlot(0, ItemStack.EMPTY);
        }
        setChanged();
        player.displayClientMessage(Component.translatable("message.actualgenerators.crusher.handed_back"), false);
    }

    @Override
    protected void takeContents(Consumer<ItemStack> to) {
        super.takeContents(to);
        takeAll(keptInput, to);
        takeAll(keptOutput, to);
    }

    // ------------------------------------------------------------------ menu

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        handBack(player);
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
        tag.put(KEY_INPUT, keptInput.serializeNBT(registries));
        tag.put(KEY_OUTPUT, keptOutput.serializeNBT(registries));
        items.save(tag, KEY_PENDING, KEY_CHARGE, registries);
        tag.putInt(KEY_PROGRESS, progress);
        tag.putInt(KEY_LOT, lot);
        tag.putInt(KEY_LOT_TICKS, lotTicks);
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
        // The one-block machine saved a lot and its progress too, and its ore was still in the slot: nothing was taken for it.
        boolean took = tag.contains(KEY_CHARGE);
        // Before the chassis loads: it sizes the buffer, and a lot of a larger box needs a larger one.
        lot = took ? SavedCount.of(tag, KEY_LOT) : 0;
        super.loadAdditional(tag, registries);
        OversizedStacks.load(tag, KEY_INPUT, keptInput, registries);
        OversizedStacks.load(tag, KEY_OUTPUT, keptOutput, registries);
        items.load(tag, KEY_PENDING, KEY_CHARGE, registries);
        progress = took ? SavedCount.of(tag, KEY_PROGRESS) : 0;
        lotTicks = SavedCount.of(tag, KEY_LOT_TICKS);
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
