package dev.symo.actualgenerators.machine.multiblock;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.generator.GeothermalTapBlockEntity;
import dev.symo.actualgenerators.generator.TeslaArrayBlockEntity;
import dev.symo.actualgenerators.generator.TeslaShape;
import dev.symo.actualgenerators.machine.Largest;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.MachineTuning;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Structure;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.processing.ChunkOres;
import dev.symo.actualgenerators.processing.CrudeBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.HeatingCoilBlock;
import dev.symo.actualgenerators.processing.LotMachineBlockEntity;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.recipe.BlastSmeltingRecipe;
import dev.symo.actualgenerators.recipe.BreakUp;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.CrushingRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModRecipes;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A multiblock on paper: how big, on which coils, with which upgrades, and from that what it is
 * built of and what it does. What the recipe viewer's calculator shows and what the size strip of
 * a recipe page steps through.
 *
 * <p>It holds a controller that stands in no world and asks it: the sizes, the shape and the block
 * wanted at every position are the methods the preview, Build and the finder use, and the lot, the
 * ticks and the FE are the ones the machine runs on, so the page cannot say something the machine
 * does not do. Gate: {@code MultiblockPlanTests}, which stands every one of them up and compares.
 *
 * <p>Nothing here ticks or is synced. A client reads the server's figures, since the server config
 * comes with the login.
 */
public final class MultiblockPlan {
    /** What a minute is, for "a minute". */
    private static final int TICKS_A_MINUTE = 1200;
    /** One thing that goes in or comes out: every item or fluid that will do, each with the amount one operation takes. */
    public record Stream(List<ItemStack> items, List<FluidStack> fluids, boolean made) {
        public boolean fluid() {
            return !fluids.isEmpty();
        }

        /** Items or millibuckets one operation takes or gives. */
        public int amount() {
            return fluid() ? fluids.getFirst().getAmount() : items.isEmpty() ? 0 : items.getFirst().getCount();
        }
    }

    /**
     * One thing the machine can be reckoned doing: a recipe, a block it burns, a weather.
     *
     * @param key     names it in the lang file where it is no item or fluid, or is empty
     * @param ticks   one operation's own ticks, before heat, height and upgrades
     * @param heat    the heat the recipe asks for; nought where that is no thing
     * @param factor  what a generator's rating is multiplied by, or the FE one item is worth
     * @param share   how much of what it makes an operation gives on the average: under one for an ore a
     *                Drilling Rig brings up beside the others of its chunk, over one for the bonus of a crusher that
     *                knows its material where that is no ore
     * @param beam    the speed a collision asks for, in TeV; nought for every other machine
     * @param outcome what a collision comes to
     */
    public record Choice(String key, List<Stream> streams, int ticks, int heat, double factor, double share, long beam,
                         ChemicalRecipe.Outcome outcome) {
        public Choice(String key, List<Stream> streams, int ticks, int heat, double factor) {
            this(key, streams, ticks, heat, factor, 1, 0, ChemicalRecipe.Outcome.ITEMS);
        }

        /** What the page draws for it: the first thing made, else the first taken, else nothing. */
        public @Nullable Stream face() {
            for (Stream stream : streams) {
                if (stream.made()) {
                    return stream;
                }
            }
            return streams.isEmpty() ? null : streams.getFirst();
        }
    }

    /**
     * What the plan does with a choice.
     *
     * @param lot   operations at a time
     * @param ticks how long a lot takes; neither is a thing to show for a {@link #continuous} machine
     * @param fe    FE a tick, spent by a consumer and made by a generator
     * @param share the choice's own: every operation takes all it needs, and makes that much of what it says
     */
    public record Figures(int lot, int ticks, long fe, double share) {
        public Figures(int lot, int ticks, long fe) {
            this(lot, ticks, fe, 1);
        }

        public double perMinute(Stream stream) {
            return stream.amount() * (double) lot * TICKS_A_MINUTE / ticks * (stream.made() ? share : 1);
        }
    }

    private final Block block;
    private final MultiblockControllerBlockEntity controller;
    private final int[] upgrades = new int[UpgradeType.all().length];
    private int coil;
    /** The ring round a store's walls, as {@link StorageRing#numbered} has them: nought is none. */
    private int ring;

    private MultiblockPlan(Block block, MultiblockControllerBlockEntity controller) {
        this.block = block;
        this.controller = controller;
    }

    /** The plan of this controller at its smallest, bare and on its coolest coils; null for any other block. */
    public static @Nullable MultiblockPlan of(Block block) {
        if (block instanceof EntityBlock entity
                && entity.newBlockEntity(BlockPos.ZERO, block.defaultBlockState()) instanceof MultiblockControllerBlockEntity made) {
            return new MultiblockPlan(block, made);
        }
        return null;
    }

    /** One plan a controller of the mod that a player builds out of blocks, in registry order. */
    public static List<MultiblockPlan> all() {
        List<MultiblockPlan> plans = standing();
        plans.removeIf(plan -> !plan.controller.isBuiltOfBlocks());
        return plans;
    }

    /** The same with what comes as one item and is no building of a player's: every multiblock that can stand somewhere. */
    public static List<MultiblockPlan> standing() {
        List<MultiblockPlan> plans = new ArrayList<>();
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            MultiblockPlan plan = of(entry.get());
            if (plan != null) {
                plans.add(plan);
            }
        }
        return plans;
    }

    /** The same machine at the same size on the same coils, with the same ring and the same upgrades, free to change. */
    public MultiblockPlan copy() {
        MultiblockPlan copy = of(block);
        for (Extent extent : controller.sliders()) {
            copy.controller.setPreviewSize(extent, controller.previewSize(extent));
        }
        System.arraycopy(upgrades, 0, copy.upgrades, 0, upgrades.length);
        copy.coil = coil;
        copy.ring = ring;
        return copy;
    }

    /** {@link #copy} with every upgrade taken out. */
    public MultiblockPlan bare() {
        MultiblockPlan copy = copy();
        Arrays.fill(copy.upgrades, 0);
        return copy;
    }

    public Block block() {
        return block;
    }

    // ------------------------------------------------------------------ what a player sets

    public Extent[] sliders() {
        return controller.sliders();
    }

    public int size(Extent extent) {
        return controller.previewSize(extent);
    }

    /** Whether a step of this many sizes moves this extent: what a stepper asks before it is drawn. */
    public boolean canStep(Extent extent, int steps) {
        int wanted = size(extent) + steps * controller.sizeStep(extent);
        return wanted >= controller.sliderMin(extent) && wanted <= controller.sliderMax(extent);
    }

    public void step(Extent extent, int steps) {
        controller.setPreviewSize(extent, size(extent) + steps * controller.sizeStep(extent));
    }

    /** "5x7x5" with the multiplication sign, or the array's one number, which is no width. */
    public net.minecraft.network.chat.Component sizeName() {
        Structure box = box();
        return controller instanceof TeslaArrayBlockEntity
                ? net.minecraft.network.chat.Component.translatable("jei.actualgenerators.calculator.size", Numbers.sent(size(Extent.WIDTH)))
                : net.minecraft.network.chat.Component.literal(Numbers.sides(box.sizeX(), box.sizeY(), box.sizeZ()));
    }

    /** The upgrades that change what it makes: not the energy ones, which only widen its buffer. */
    public List<UpgradeType> upgradesTaken() {
        return Arrays.stream(UpgradeType.all())
                .filter(type -> type != UpgradeType.ENERGY && controller.maxUpgrades(type) > 0).toList();
    }

    public int upgrades(UpgradeType type) {
        return upgrades[type.ordinal()];
    }

    public int maxUpgrades(UpgradeType type) {
        return controller.maxUpgrades(type);
    }

    public boolean canFit(UpgradeType type, int steps) {
        int wanted = upgrades(type) + steps;
        return wanted >= 0 && wanted <= maxUpgrades(type);
    }

    public void fit(UpgradeType type, int count) {
        upgrades[type.ordinal()] = Math.clamp(count, 0, maxUpgrades(type));
    }

    /** Every grade of coil, coolest first. */
    public static List<HeatingCoilBlock> coils() {
        List<HeatingCoilBlock> coils = new ArrayList<>();
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            if (entry.get() instanceof HeatingCoilBlock grade) {
                coils.add(grade);
            }
        }
        coils.sort(Comparator.comparingInt(HeatingCoilBlock::heat));
        return coils;
    }

    public boolean hasCoils() {
        return controller instanceof ElectricBlastFurnaceBlockEntity;
    }

    public HeatingCoilBlock coil() {
        List<HeatingCoilBlock> grades = coils();
        return grades.get(Math.clamp(coil, 0, grades.size() - 1));
    }

    public boolean canChangeCoil(int steps) {
        return coil + steps >= 0 && coil + steps < coils().size();
    }

    public void changeCoil(int steps) {
        coil = Math.clamp(coil + steps, 0, coils().size() - 1);
    }

    /** Puts in the coolest coil this heat runs on, or the hottest there is. */
    public void coilFor(int heat) {
        List<HeatingCoilBlock> grades = coils();
        for (coil = 0; coil < grades.size() - 1 && grades.get(coil).heat() < heat; ) {
            coil++;
        }
    }

    /** Whether its walls may have a band of Storage Rings: it is a store. */
    public boolean hasRings() {
        return controller instanceof StoreBlockEntity;
    }

    /** The grade of its band, or null for none. */
    public @Nullable StorageRing ring() {
        return StorageRing.numbered(ring);
    }

    public boolean canChangeRing(int steps) {
        return ring + steps >= 0 && ring + steps <= StorageRing.values().length;
    }

    public void changeRing(int steps) {
        ring = Math.clamp(ring + steps, 0, StorageRing.values().length);
    }

    /** What a store holds at this size with this ring; nothing for a machine. */
    public List<StoreBlockEntity.Room> rooms() {
        return controller instanceof StoreBlockEntity store ? store.roomFor(box().interior(), ring()) : List.of();
    }

    // ------------------------------------------------------------------ what it is built of

    /** The box at this size, standing on the controller. */
    public Structure box() {
        BlockPos[] corners = controller.previewBounds();
        return new Structure(corners[0], corners[1], List.of(), List.of());
    }

    /** What the shape wants at a position of {@link #box}: the controller, a wall block, or null for air. */
    public @Nullable Block blockAt(Structure box, BlockPos pos) {
        if (pos.equals(controller.getBlockPos())) {
            return block;
        }
        StorageRing round = ring();
        if (round != null && hasRings() && StoreBlockEntity.isInBand(box.min(), box.max(), pos)) {
            return ModBlocks.STORAGE_RINGS.get(round).get();
        }
        Block wanted = controller.wantedAt(box.min(), box.max(), pos);
        return hasCoils() && wanted instanceof HeatingCoilBlock ? coil() : wanted;
    }

    /** Whether a block is one the player fills the inside with, which the shape itself does not ask for. */
    public boolean fillsTheInside(BlockState state) {
        return controller.interiorPart(state);
    }

    /** {@link #blockAt} as it looks once the structure stands: joined to its neighbours, the tap's plate in its rings. */
    public @Nullable BlockState stateAt(Structure box, BlockPos pos) {
        Block wanted = blockAt(box, pos);
        if (wanted == null) {
            return null;
        }
        BlockState state = wanted.defaultBlockState();
        return state.hasProperty(MultiblockCasingBlock.FORMED)
                ? controller.shellState(box, pos, state.setValue(MultiblockCasingBlock.FORMED, true), true) : state;
    }

    /**
     * Every item the box takes, the controller first and one hatch of every kind it has a use
     * for last, each hatch in a wall block's place.
     */
    public Map<net.minecraft.world.item.Item, Integer> blocks() {
        Structure box = box();
        Map<Block, Integer> walls = new LinkedHashMap<>();
        walls.put(block, 0);
        for (BlockPos pos : BlockPos.betweenClosed(box.min(), box.max())) {
            Block wanted = blockAt(box, pos);
            if (wanted != null) {
                walls.merge(wanted, 1, Integer::sum);
            }
        }
        Map<net.minecraft.world.item.Item, Integer> hatches = new LinkedHashMap<>();
        for (HatchKind kind : List.of(HatchKind.ITEM, HatchKind.FLUID, HatchKind.ENERGY)) {
            for (HatchDirection direction : HatchDirection.values()) {
                if (controller.acceptsHatch(kind, direction)) {
                    hatches.put(ModItems.HATCH_ITEMS.get(kind).get(direction).get(MachineTier.NONE).get(), 1);
                }
            }
        }
        walls.computeIfPresent(controller.shellCasing(), (casing, count) -> Math.max(0, count - hatches.size()));
        Map<net.minecraft.world.item.Item, Integer> bill = new LinkedHashMap<>();
        walls.forEach((wall, count) -> {
            if (count > 0) {
                bill.put(wall.asItem(), count);
            }
        });
        bill.putAll(hatches);
        return bill;
    }

    // ------------------------------------------------------------------ what it does

    /** Whether it is paid for what it does rather than paying: it makes FE. */
    public boolean generates() {
        return controller instanceof GeothermalTapBlockEntity || controller instanceof TeslaArrayBlockEntity;
    }

    /** Whether it is rated by the tick and has no lot to speak of: every one that makes FE. */
    public boolean continuous() {
        return generates();
    }

    /** Whether it burns coal instead of drawing FE. */
    public boolean burnsFuel() {
        return controller instanceof CrudeBlastFurnaceBlockEntity;
    }

    /** Everything it can be reckoned doing, in the order the recipes are read. */
    public List<Choice> choices(RecipeManager recipes) {
        List<Choice> choices = new ArrayList<>();
        if (controller instanceof ChemicalPlantBlockEntity plant) {
            List<RecipeHolder<ChemicalRecipe>> all = recipes.getAllRecipesFor(plant.recipeKind().type());
            for (RecipeHolder<ChemicalRecipe> holder : all) {
                ChemicalRecipe recipe = holder.value();
                if (recipe.outcome() == ChemicalRecipe.Outcome.BLACK_HOLE) {
                    // It makes one, and the ring is gone: nothing to count by the minute.
                    continue;
                }
                Choice choice = choice(recipe.outcome() == ChemicalRecipe.Outcome.BREAK_UP ? BreakUp.shown(recipe, recipes) : recipe);
                if (plant.recipeKind() != ChemicalRecipe.Kind.DRILLING) {
                    choices.add(choice);
                } else if (ChunkOres.canBringUp(recipe)) {
                    // A rig brings up every ore of its chunk in turn: reckoned over a chunk that has the most of this one.
                    choices.add(new Choice(choice.key(), choice.streams(), choice.ticks(), choice.heat(), choice.factor(),
                            ChunkOres.bestShare(all, recipe), choice.beam(), choice.outcome()));
                }
            }
        } else if (hasCoils() || burnsFuel()) {
            int hottest = burnsFuel() ? CrudeBlastFurnaceBlockEntity.heat() : coils().getLast().heat();
            for (RecipeHolder<BlastSmeltingRecipe> holder : recipes.getAllRecipesFor(ModRecipes.BLAST_SMELTING.get())) {
                if (holder.value().runsAt(hottest)) {
                    choices.add(choice(holder.value()));
                }
            }
        } else if (controller instanceof ResonanceCrusherBlockEntity) {
            for (RecipeHolder<CrushingRecipe> holder : recipes.getAllRecipesFor(ModRecipes.CRUSHING.get())) {
                choices.add(choice(holder.value()));
            }
        } else if (controller instanceof GeothermalTapBlockEntity) {
            choices.add(brine());
        } else if (controller instanceof TeslaArrayBlockEntity) {
            choices.add(new Choice("clear", List.of(), 1, 0, TeslaArrayBlockEntity.weatherFactor(false, true, false, false)));
            choices.add(new Choice("rain", List.of(), 1, 0, TeslaArrayBlockEntity.weatherFactor(false, true, false, true)));
            choices.add(new Choice("storm", List.of(), 1, 0, TeslaArrayBlockEntity.weatherFactor(true, true, false, false)));
        }
        return choices;
    }

    /** The Geothermal Fissure Tap at full depth, with the brine it brings up. */
    public static Choice brine() {
        return new Choice("depth", List.of(new Stream(List.of(),
                List.of(new FluidStack(ModFluids.THERMAL_BRINE.source().get(), 1)), true)), 1, 0, 1);
    }

    public static Choice choice(ChemicalRecipe recipe) {
        return new Choice("", streams(recipe.ingredients(), recipe.fluidIngredients(), recipe.results(), recipe.fluidResults()),
                ChemicalPlantBlockEntity.lotTicksFor(recipe), 0, 0, 1, recipe.beam(), recipe.outcome());
    }

    public static Choice choice(BlastSmeltingRecipe recipe) {
        return new Choice("", streams(recipe.ingredients(), recipe.fluidIngredients(), recipe.results(), recipe.fluidResults()),
                recipe.ticks(), recipe.heat(), 0);
    }

    /** As a crusher that knows the material does it: an ore in less time, all else with the bonus it shakes loose on the average. */
    public static Choice choice(CrushingRecipe recipe) {
        double bonus = recipe.ore() ? 0 : ResonanceCrusherBlockEntity.bonusChance() / Math.max(1, recipe.result().getCount());
        return new Choice("", streams(recipe.ingredients(), List.of(), List.of(recipe.result()), List.of()),
                ResonanceCrusherBlockEntity.knownTicks(recipe), 0, 0, 1 + bonus, 0, ChemicalRecipe.Outcome.ITEMS);
    }

    private static List<Stream> streams(List<SizedIngredient> items, List<SizedFluidIngredient> fluids,
                                        List<ItemStack> results, List<FluidStack> fluidResults) {
        List<Stream> streams = new ArrayList<>();
        items.forEach(item -> streams.add(new Stream(Arrays.stream(item.ingredient().getItems())
                .map(stack -> stack.copyWithCount(item.count())).toList(), List.of(), false)));
        fluids.forEach(fluid -> streams.add(new Stream(List.of(), List.of(fluid.getFluids()), false)));
        results.forEach(stack -> streams.add(new Stream(List.of(stack), List.of(), true)));
        fluidResults.forEach(stack -> streams.add(new Stream(List.of(), List.of(stack), true)));
        return streams;
    }

    /** Whether it can do this as it is set: a recipe hotter than its coils waits for better ones, a beam for a larger ring. */
    public boolean runs(Choice choice) {
        if (controller instanceof ChemicalPlantBlockEntity plant) {
            return plant.reaches(choice.beam());
        }
        return !hasCoils() || choice.heat() <= coil().heat();
    }

    /** Takes the next larger size until this can be done, or the largest: the ring a beam needs. Coils are {@link #coilFor}'s. */
    public void sizeFor(Choice choice) {
        if (controller instanceof ChemicalPlantBlockEntity) {
            Extent extent = sliders()[0];
            while (!runs(choice) && canStep(extent, 1)) {
                step(extent, 1);
            }
        }
    }

    /** Whether a choice asks for a beam where a furnace's asks for heat. */
    public boolean hasBeam() {
        return controller instanceof ParticleColliderBlockEntity;
    }

    /** What it does with a choice, warm and with its overclock at the top of the ramp. */
    public Figures figures(Choice choice) {
        MachineTuning tuning = ServerConfig.tuning();
        Structure box = box();
        if (controller instanceof TeslaArrayBlockEntity) {
            long coils = TeslaShape.layout(size(Extent.WIDTH)).coils();
            long perCoil = ServerConfig.valueOr(ServerConfig.TESLA_FE_PER_COIL, 1_000);
            return new Figures(1, 1, Math.min(Integer.MAX_VALUE, Math.round(perCoil * coils * choice.factor())));
        }
        if (controller instanceof GeothermalTapBlockEntity) {
            int plates = box.sizeX() * box.sizeZ();
            long rated = Math.round(GeothermalTapBlockEntity.ratingAtFullDepth(plates));
            // A millibucket every so many FE's worth: as many millibuckets as that worth a tick, in as many ticks as FE a millibucket.
            return new Figures((int) Math.min(Integer.MAX_VALUE, GeothermalTapBlockEntity.brineWorth(rated, plates)),
                    (int) Math.min(Integer.MAX_VALUE, GeothermalTapBlockEntity.energyPerBrineMillibucket()), rated);
        }
        int lot = (controller instanceof LotMachineBlockEntity machine ? machine.operationsIn(box)
                : CrudeBlastFurnaceBlockEntity.batchFor(box.interior())) * tuning.maxBatch(upgrades(UpgradeType.STACK));
        double speed = tuning.totalSpeedMultiplier(upgrades(UpgradeType.SPEED), upgrades(UpgradeType.OVERCLOCK), 1);
        if (burnsFuel()) {
            return new Figures(lot, CrudeBlastFurnaceBlockEntity.ticksAtHeight(choice.ticks(), box.sizeY()), 0);
        }
        int base;
        int ticks;
        if (controller instanceof ElectricBlastFurnaceBlockEntity) {
            base = ElectricBlastFurnaceBlockEntity.energyPerItemTickAt(coil().heat());
            ticks = ElectricBlastFurnaceBlockEntity.ticksAtHeat(choice.ticks(), choice.heat(), coil().heat());
        } else if (controller instanceof ResonanceCrusherBlockEntity) {
            base = ResonanceCrusherBlockEntity.energyPerOreTick();
            ticks = choice.ticks();
        } else {
            ChemicalPlantBlockEntity plant = (ChemicalPlantBlockEntity) controller;
            int[] rate = plant.rateFor(choice.beam());
            base = plant.energyFor(choice.beam());
            ticks = ChemicalPlantBlockEntity.ticksAt(choice.ticks(), rate[0], rate[1]);
            lot = ChemicalPlantBlockEntity.mostOf(choice.outcome(), lot, tuning, base, speed);
        }
        return new Figures(lot, tuning.ticksForOperation(ticks, speed), tuning.energyPerTick(base, speed, lot), choice.share());
    }

    /** FE that one collision takes in all, in whatever ring; for a plan of a ring. */
    public long collisionTakes(Choice choice) {
        return (long) ((ChemicalPlantBlockEntity) controller).energyPerOperationTick(choice.beam()) * choice.ticks();
    }

    /** Burn ticks of fuel a minute the Crude Blast Furnace takes: a coal is sixteen hundred. */
    public double fuelTicksAMinute(Figures figures) {
        return burnsFuel() ? (double) CrudeBlastFurnaceBlockEntity.fuelTicksPerItem() * figures.lot() * TICKS_A_MINUTE / figures.ticks() : 0;
    }

    /** What a rate asked for is counted in: a generator's FE a tick, else the first thing made, a minute. */
    public double rate(Choice choice) {
        Figures figures = figures(choice);
        Stream face = choice.face();
        return generates() || face == null ? figures.fe() : figures.perMinute(face);
    }

    /**
     * The smallest box that reaches a rate, the calculator read backwards:
     * the fewest blocks first, then the coolest coils, then the least FE a tick,
     * then the fewest upgrades. Null when the largest, fully fitted, does not reach it.
     */
    public @Nullable MultiblockPlan smallestFor(Choice choice, double wanted) {
        List<MultiblockPlan> sizes = sizes();
        for (MultiblockPlan size : sizes) {
            for (int grade = 0; grade < (hasCoils() ? coils().size() : 1); grade++) {
                size.coil = grade;
                if (!size.runs(choice)) {
                    continue;
                }
                MultiblockPlan best = null;
                long bestFe = Long.MAX_VALUE;
                int bestCount = Integer.MAX_VALUE;
                for (int speed = 0; speed <= maxUpgrades(UpgradeType.SPEED); speed++) {
                    for (int overclock = 0; overclock <= maxUpgrades(UpgradeType.OVERCLOCK); overclock++) {
                        size.fit(UpgradeType.SPEED, speed);
                        size.fit(UpgradeType.OVERCLOCK, overclock);
                        // One stack upgrade more is never less made nor less FE, so the first that reaches it is the one.
                        int most = maxUpgrades(UpgradeType.STACK);
                        int stack = Largest.thatFits(most + 1, tooFew -> {
                            size.fit(UpgradeType.STACK, tooFew - 1);
                            return size.rate(choice) < wanted;
                        });
                        if (stack > most) {
                            continue;
                        }
                        size.fit(UpgradeType.STACK, stack);
                        long fe = generates() ? 0 : size.figures(choice).fe();
                        int count = speed + overclock + stack;
                        if (fe < bestFe || fe == bestFe && count < bestCount) {
                            best = size.copy();
                            bestFe = fe;
                            bestCount = count;
                        }
                    }
                }
                if (best != null) {
                    return best;
                }
            }
        }
        return null;
    }

    /** The largest box on the best coils with every upgrade that makes it do more. */
    public MultiblockPlan largest() {
        MultiblockPlan most = sizes().getLast();
        most.coil = coils().size() - 1;
        for (UpgradeType type : most.upgradesTaken()) {
            most.fit(type, maxUpgrades(type));
        }
        return most;
    }

    /** One bare plan a size there is, the fewest blocks of box first. */
    public List<MultiblockPlan> sizes() {
        List<MultiblockPlan> found = new ArrayList<>();
        MultiblockPlan start = bare();
        for (Extent extent : sliders()) {
            start.controller.setPreviewSize(extent, controller.sliderMin(extent));
        }
        found.add(start);
        for (Extent extent : sliders()) {
            for (MultiblockPlan from : List.copyOf(found)) {
                MultiblockPlan next = from;
                while (next.canStep(extent, 1)) {
                    next = next.copy();
                    next.step(extent, 1);
                    found.add(next);
                }
            }
        }
        found.sort(Comparator.comparingInt(plan -> {
            Structure box = plan.box();
            return box.sizeX() * box.sizeY() * box.sizeZ();
        }));
        return found;
    }

    /** The item the calculator's page is looked up under and drawn with. */
    public ItemStack icon() {
        return new ItemStack(block);
    }

    /** What a coal is worth in burn ticks. */
    public static int coalTicks() {
        return new ItemStack(Items.COAL).getBurnTime(null);
    }
}
