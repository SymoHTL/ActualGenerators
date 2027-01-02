package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Requirement;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.processing.CrudeBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.DrillingRigBlockEntity;
import dev.symo.actualgenerators.processing.LotMachineBlockEntity;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.recipe.BlastSmeltingRecipe;
import dev.symo.actualgenerators.recipe.BreakUp;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.CrushingRecipe;
import dev.symo.actualgenerators.recipe.LotRecipe;
import dev.symo.actualgenerators.recipe.MultiblockRecipeInput;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * Every multiblock that runs recipes, fed, emptied, starved of FE, broken and loaded anew at random. What goes in comes
 * out: all there is stays the same, and changes only when a batch is done, by exactly what its recipe takes and makes, a
 * recipe the machine took whole. And a machine that has come to rest has nothing left to do and says the same reason for
 * it when it is loaded anew.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class RandomLotTests {
    private static final String FIELD = "field";
    private static final BlockPos CORNER = new BlockPos(2, 1, 2);
    /** Ticks a machine is played with, ticks it gets to finish what it holds, and ticks it is given to look anew. */
    private static final int PLAY = 500;
    private static final int REST = 600;
    private static final int LOOK = 45;
    private static final int ROUND = PLAY + REST + LOOK;
    /** At rest is this long without a change: longer than anything of ours waits before it looks again. */
    private static final int STILL = 100;
    private static final String BURN = "ticks of fire";

    private RandomLotTests() {
    }

    @GameTest(template = FIELD, batch = "random_lots", timeoutTicks = 100_000_000)
    public static void whatARecipeMachineTakesIsWhatItMakes(GameTestHelper helper) {
        List<MultiblockPlan> all = MultiblockPlan.all().stream().filter(plan -> {
            BlockEntity machine = ((MultiblockControllerBlock) plan.block()).newBlockEntity(BlockPos.ZERO, plan.block().defaultBlockState());
            return machine instanceof LotMachineBlockEntity || machine instanceof CrudeBlastFurnaceBlockEntity;
            // What a machine is played with goes with its place here: with the crusher last, the others are played with what has them at work.
        }).sorted(Comparator.comparing(plan -> plan.block() == ModBlocks.RESONANCE_CRUSHER.get())).toList();
        List<String> wrong = new ArrayList<>();
        TreeMap<String, Integer> made = new TreeMap<>();
        int[] tick = {0};
        int[] rested = {0};
        Rig[] rig = {null};
        int rounds = all.size() * RandomClickTests.ROUNDS;
        helper.startSequence().thenExecuteFor(ROUND * rounds, () -> {
            int now = tick[0] % ROUND;
            Reload.once(helper.getLevel(), tick[0], ROUND * rounds);
            int round = tick[0]++ / ROUND;
            if (now == PLAY / 2) {
                Reload.recipes(helper.getLevel());
            }
            if (now == 0) {
                rig[0] = new Rig(helper, all.get(round % all.size()), round);
            } else if (rig[0].wrong == null) {
                rig[0].tick(now);
                if (rig[0].wrong != null) {
                    wrong.add(rig[0].wrong);
                }
            }
            if (now == ROUND - 1) {
                rested[0] += rig[0].atRest ? 1 : 0;
                made.merge(rig[0].name, rig[0].operations, Integer::sum);
                rig[0].clear();
            }
        }).thenExecute(() -> {
            ActualGenerators.LOGGER.info("[random] recipe machines: {} played, operations done {}, {} came to rest, {} went wrong",
                    rounds, made, rested[0], wrong.size());
            wrong.forEach(line -> ActualGenerators.LOGGER.info("[random] {}", line));
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " machines went wrong, each in the log as [random]; the first: "
                    + (wrong.isEmpty() ? "" : wrong.getFirst().substring(0, Math.min(500, wrong.getFirst().length()))));
            helper.assertTrue(all.size() >= 8, "every machine that runs recipes in batches: " + all.size());
            helper.assertTrue(ConfigAtItsEdge.inUse() || made.values().stream().mapToInt(Integer::intValue).sum() > rounds, "they work: " + made);
        }).thenSucceed();
    }

    /** What a controller holds of a batch, read from what it saves. */
    private record Held(int lot, int progress, int fire, List<ItemStack> charge, List<ItemStack> pending,
                        List<FluidStack> chargeFluids, List<FluidStack> pendingFluids, List<FluidStack> carried) {
        static final Held NOTHING = new Held(0, 0, 0, List.of(), List.of(), List.of(), List.of(), List.of());

        /** What it took is used up, and what is left are its products. */
        boolean done() {
            return charge.isEmpty() && chargeFluids.isEmpty();
        }

        boolean working() {
            return !done() || !pending.isEmpty() || !pendingFluids.isEmpty();
        }
    }

    /** What the crusher runs, said as the recipes of the others are. What it shakes loose on top of all but an ore stands in none of them. */
    private record Crushing(CrushingRecipe recipe) implements LotRecipe {
        @Override
        public List<SizedIngredient> ingredients() {
            return recipe.ingredients();
        }

        @Override
        public List<SizedFluidIngredient> fluidIngredients() {
            return List.of();
        }

        @Override
        public List<ItemStack> results() {
            return List.of(recipe.result());
        }

        @Override
        public List<FluidStack> fluidResults() {
            return List.of();
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return recipe.getSerializer();
        }

        @Override
        public RecipeType<?> getType() {
            return recipe.getType();
        }

        /** What one of its products counts as, and how much of it. */
        private String counted() {
            return CrudeBlastFurnaceBlockEntity.isFuel(recipe.result()) ? BURN : BuiltInRegistries.ITEM.getKey(recipe.result().getItem()).toString();
        }

        private long each() {
            return CrudeBlastFurnaceBlockEntity.isFuel(recipe.result()) ? recipe.result().getBurnTime(null) : 1;
        }

        /** Counts what came on top of its products in {@code makes}, where {@code there} has no more of it than one for every time. */
        private void addTheBonus(Tally makes, Tally there, int times) {
            long more = there.many(counted()) - makes.many(counted());
            if (!recipe.ore() && more > 0 && more <= times * each()) {
                makes.add(counted(), more);
            }
        }
    }

    /** One controller, its box and its hatches. */
    private static final class Rig {
        private final ServerLevel level;
        private final MultiblockPlan plan;
        private final String name;
        private final long seed;
        private final RandomSource random;
        /** What another mod's time wand does, by a random of its own. */
        private final RandomSource hurry;
        private final BlockPos corner;
        private final BlockPos far;
        private final BlockPos controller;
        private final List<BlockPos> hatches = new ArrayList<>();
        /** The recipes it is fed for, a few of all it knows: with every one of them no two halves would ever meet. */
        private final List<LotRecipe> recipes = new ArrayList<>();
        private final List<LotRecipe> known = new ArrayList<>();
        /** What the player carries. */
        private final List<ItemStack> bag = new ArrayList<>();
        private final Deque<BlockPos> holes = new ArrayDeque<>();
        private final TreeMap<BlockPos, Block> stood = new TreeMap<>();
        private final Deque<String> last = new ArrayDeque<>();
        private Tally expected;
        private Held before = Held.NOTHING;
        private long energy;
        private String looked = "";
        private int still;
        private int operations;
        private boolean atRest;
        private String wrong;

        Rig(GameTestHelper helper, MultiblockPlan plan, int round) {
            this.level = helper.getLevel();
            this.plan = plan;
            this.name = BuiltInRegistries.BLOCK.getKey(plan.block()).getPath();
            this.seed = name.hashCode() * 31L + round * 7919L;
            this.random = RandomSource.create(seed);
            this.hurry = RandomSource.create(seed + 1);
            random.nextInt();
            BlockPos min = plan.box().min();
            BlockPos max = plan.box().max();
            this.controller = helper.absolutePos(CORNER.subtract(min));
            this.corner = helper.absolutePos(CORNER);
            this.far = corner.offset(max.subtract(min));
            clear();
            for (BlockPos at : BlockPos.betweenClosed(min, max)) {
                Block wanted = plan.blockAt(plan.box(), at);
                if (wanted != null) {
                    stood.put(controller.offset(at), wanted);
                }
            }
            stood.forEach((at, block) -> lay(at, block));
            MultiblockControllerBlockEntity standing = standing();
            List<BlockPos> walls = new ArrayList<>(stood.keySet().stream().filter(at -> !at.equals(controller)
                    && stood.get(at) == standing.shellCasing() && standing.requirementAt(corner, far, at) == Requirement.SHELL).toList());
            for (HatchKind kind : List.of(HatchKind.ITEM, HatchKind.FLUID)) {
                for (HatchDirection direction : List.of(HatchDirection.INPUT, HatchDirection.OUTPUT)) {
                    for (int left = standing.acceptsHatch(kind, direction) ? 1 + random.nextInt(2) : 0; left > 0; left--) {
                        BlockPos at = walls.remove(random.nextInt(walls.size()));
                        stood.put(at, hatch(kind, direction));
                        lay(at, hatch(kind, direction));
                        hatches.add(at);
                    }
                }
            }
            if (standing instanceof ParticleColliderBlockEntity && random.nextInt(4) == 0) {
                BlockPos at = walls.remove(random.nextInt(walls.size()));
                stood.put(at, ModBlocks.COLLISION_TIMER.get());
                lay(at, ModBlocks.COLLISION_TIMER.get());
            }
            known.addAll(standing instanceof ParticleColliderBlockEntity ? collisions()
                    : standing instanceof ChemicalPlantBlockEntity plant
                    ? level.getRecipeManager().getAllRecipesFor(plant.recipeKind().type()).stream().map(holder -> (LotRecipe) holder.value()).toList()
                    : standing instanceof ResonanceCrusherBlockEntity
                    ? level.getRecipeManager().getAllRecipesFor(ModRecipes.CRUSHING.get()).stream().map(holder -> (LotRecipe) new Crushing(holder.value())).toList()
                    : level.getRecipeManager().getAllRecipesFor(ModRecipes.BLAST_SMELTING.get()).stream().map(holder -> (LotRecipe) holder.value()).toList());
            if (standing instanceof ResonanceCrusherBlockEntity crusher && random.nextInt(4) != 0) {
                // One that knows nothing yet takes one ore in four hundred ticks: most know it all, and take a batch.
                crusher.applyLearned(level.getRecipeManager().getAllRecipesFor(ModRecipes.CRUSHING.get()).stream().map(holder -> holder.id().toString()).toList());
            }
            List<LotRecipe> runs = known.stream().filter(recipe -> recipe instanceof Crushing || recipe instanceof ChemicalRecipe chemical
                    && ((ChemicalPlantBlockEntity) standing).reaches(chemical.beam())
                    || recipe instanceof BlastSmeltingRecipe smelting && smelting.runsAt(standing instanceof CrudeBlastFurnaceBlockEntity ? CrudeBlastFurnaceBlockEntity.heat() : 2)).toList();
            for (int left = 1 + random.nextInt(3); left > 0; left--) {
                // With a config at its edge none may be in reach: then the machine is fed all the same, and runs nothing.
                recipes.add(runs.isEmpty() ? known.get(random.nextInt(known.size())) : runs.get(random.nextInt(runs.size())));
            }
            for (var upgrade : List.of(ModItems.SPEED_UPGRADE, ModItems.STACK_UPGRADE, ModItems.OVERCLOCK_UPGRADE, ModItems.ENERGY_UPGRADE)) {
                bag.add(upgrade.toStack(16));
            }
            bag.add(ModItems.NETHERITE_TIER_UPGRADE.toStack());
            bag.add(ModItems.IRON_TIER_UPGRADE.toStack());
            slide();
            if (random.nextInt(4) != 0) {
                if (!(standing instanceof ResonanceCrusherBlockEntity)) {
                    // A crusher gives it to whoever opens its window, and its window is looked at here.
                    standing.tierSlot().setStackInSlot(0, take(ModItems.NETHERITE_TIER_UPGRADE.get(), 1));
                }
                bag.add(standing.upgradeInventory().insertItem(UpgradeType.SPEED.ordinal(), take(ModItems.SPEED_UPGRADE.get(), 1 + random.nextInt(16)), false));
                upgrade();
            }
            power();
            expected = count(Held.NOTHING);
        }

        /** Everything a ring makes an item of, at its own speed and broken up at the far right. A black hole would be one. */
        private List<LotRecipe> collisions() {
            List<RecipeHolder<ChemicalRecipe>> all = level.getRecipeManager().getAllRecipesFor(ChemicalRecipe.Kind.COLLIDING.type());
            List<RecipeHolder<ChemicalRecipe>> pairs = all.stream().filter(holder -> holder.value().outcome() == ChemicalRecipe.Outcome.ITEMS).toList();
            List<LotRecipe> makes = new ArrayList<>(pairs.stream().map(holder -> (LotRecipe) holder.value()).toList());
            all.stream().filter(holder -> holder.value().outcome() == ChemicalRecipe.Outcome.BREAK_UP)
                    .forEach(breakUp -> pairs.stream().map(pair -> BreakUp.of(breakUp, pair)).filter(Objects::nonNull).forEach(pair -> makes.add(pair.value())));
            return makes;
        }

        /** The slider of a collider, to what it is fed for or to anywhere. */
        private String slide() {
            if (!(standing() instanceof ParticleColliderBlockEntity ring)) {
                return "nothing to slide";
            }
            long wanted = ((ChemicalRecipe) recipes.get(random.nextInt(recipes.size()))).beam();
            int step = random.nextInt(4) == 0 ? random.nextInt(ring.stops().length) : Math.max(0, Arrays.binarySearch(ring.stops(), wanted));
            ring.setStep(step);
            return "slides to " + ring.collidesAt();
        }

        private static Block hatch(HatchKind kind, HatchDirection direction) {
            return (kind == HatchKind.ITEM
                    ? direction == HatchDirection.INPUT ? ModBlocks.ITEM_INPUT_HATCH : ModBlocks.ITEM_OUTPUT_HATCH
                    : direction == HatchDirection.INPUT ? ModBlocks.FLUID_INPUT_HATCH : ModBlocks.FLUID_OUTPUT_HATCH).get();
        }

        private void tick(int now) {
            sweep();
            look("tick " + now, true);
            if (wrong != null) {
                return;
            }
            if (now < PLAY) {
                if (random.nextInt(5) == 0) {
                    done(now, act());
                }
                if (now % WindowSays.EVERY == 0) {
                    says(now, controller);
                    hatches.forEach(hatch -> says(now, hatch));
                }
                int times = Hurried.timesNow(hurry);
                BlockPos at = hurry.nextInt(3) != 0 ? controller : hatches.get(hurry.nextInt(hatches.size()));
                Hurried.tick(level, at, times, () -> {
                    sweep();
                    look("tick " + now + ", the " + named(at) + " hurried " + times + " times", true);
                });
            } else if (now < PLAY + REST) {
                if (now == PLAY) {
                    while (!holes.isEmpty()) {
                        done(now, mend());
                    }
                }
                // Everything it needs, so it stands still for want of a charge or of room, and for good.
                if (standing() instanceof MachineBlockEntity machine && machine.energyStorage().stored() * 2 < machine.energyStorage().capacity()) {
                    power();
                }
                String looks = looks();
                // A rig on its way down is paid for and shows nothing of it yet: it works, and stops with the last charge it was given.
                boolean works = standing() instanceof MachineBlockEntity machine && machine.isWorking();
                still = looks.equals(looked) && !works ? still + 1 : 0;
                looked = looks;
                if (now == PLAY + REST - 1) {
                    // One that sleeps for as long as its config lets it has not come to rest yet.
                    atRest = still >= Math.max(STILL, 2 * ServerConfig.idleRecheckTicks());
                    if (atRest) {
                        reload(controller);
                    }
                }
            } else if (now == ROUND - 1 && atRest && !looks().equals(looked)) {
                fail("at rest for " + still + " ticks, and loaded anew it is another one: " + looked + " -> " + looks());
            }
        }

        private void done(int now, String what) {
            last.addLast(now + " " + what);
            if (last.size() > 12) {
                last.removeFirst();
            }
            sweep();
            look("tick " + now + ", at once", false);
        }

        private String act() {
            int chance = random.nextInt(100);
            if (chance < 45) {
                return feed();
            }
            if (chance < 65) {
                return empty();
            }
            if (chance < 75) {
                return power();
            }
            if (chance < 78) {
                return upgrade();
            }
            if (chance < 79 && standing() instanceof ParticleColliderBlockEntity) {
                return slide();
            }
            if (chance < 80) {
                return standing() instanceof LotMachineBlockEntity machine ? "redstone: " + RandomPowerTests.hold(random, machine) : "nothing to hold";
            }
            if (chance < 88) {
                return holes.size() > 1 ? mend() : dig();
            }
            if (chance < 94) {
                return holes.isEmpty() ? "nothing to mend" : mend();
            }
            BlockPos at = random.nextBoolean() ? controller : hatches.get(random.nextInt(hatches.size()));
            if (level.getBlockEntity(at) == null) {
                return "nothing to load";
            }
            reload(at);
            return "loads the " + named(at) + " anew";
        }

        /** What a recipe takes, piped into a hatch: sometimes a whole charge, sometimes one thing of it, sometimes nothing it knows. */
        private String feed() {
            LotRecipe recipe = random.nextInt(8) == 0 ? known.get(random.nextInt(known.size())) : recipes.get(random.nextInt(recipes.size()));
            List<Object> takes = new ArrayList<>(recipe.ingredients());
            takes.addAll(recipe.fluidIngredients());
            if (random.nextInt(3) == 0) {
                takes = List.of(takes.get(random.nextInt(takes.size())));
            }
            int times = 1 + random.nextInt(8);
            List<String> put = new ArrayList<>();
            for (Object part : takes) {
                if (part instanceof SizedIngredient items && items.getItems().length > 0) {
                    ItemStack one = items.getItems()[random.nextInt(items.getItems().length)];
                    put.add(pipe(one.copyWithCount(Math.min(one.getMaxStackSize(), items.count() * times))));
                } else if (part instanceof SizedFluidIngredient fluid) {
                    List<Fluid> sources = List.of(fluid.getFluids()).stream().map(FluidStack::getFluid).filter(kind -> kind.isSource(kind.defaultFluidState())).toList();
                    put.add(pipe(new FluidStack(sources.get(random.nextInt(sources.size())), fluid.amount() * times)));
                }
            }
            if (standing() instanceof CrudeBlastFurnaceBlockEntity && random.nextInt(3) == 0) {
                put.add(pipe(new ItemStack(random.nextInt(5) == 0 ? Items.COAL_BLOCK : Items.CHARCOAL)));
            }
            if (random.nextInt(12) == 0) {
                put.add(pipe(new ItemStack(Items.DIRT, 1 + random.nextInt(64))));
            }
            return "pipes in " + put;
        }

        private String pipe(ItemStack stack) {
            HatchBlockEntity hatch = hatchOf(HatchKind.ITEM, random.nextInt(6) == 0 ? HatchDirection.OUTPUT : HatchDirection.INPUT);
            if (hatch == null) {
                return "no hatch for " + stack;
            }
            ItemStack left = ItemHandlerHelper.insertItem(hatch.items(), stack.copy(), false);
            add(expected, stack.copyWithCount(stack.getCount() - left.getCount()), 1);
            return stack + (left.isEmpty() ? "" : " but " + left.getCount());
        }

        private String pipe(FluidStack fluid) {
            HatchBlockEntity hatch = hatchOf(HatchKind.FLUID, random.nextInt(6) == 0 ? HatchDirection.OUTPUT : HatchDirection.INPUT);
            if (hatch == null) {
                return "no hatch for " + fluid;
            }
            int took = hatch.tank().fill(fluid.copy(), IFluidHandler.FluidAction.EXECUTE);
            add(expected, fluid, took);
            return took + " of " + fluid;
        }

        private String empty() {
            HatchDirection direction = random.nextInt(4) == 0 ? HatchDirection.INPUT : HatchDirection.OUTPUT;
            HatchBlockEntity items = hatchOf(HatchKind.ITEM, direction);
            HatchBlockEntity fluids = hatchOf(HatchKind.FLUID, direction);
            String what = "takes out";
            if (items != null) {
                ItemStack out = items.items().extractItem(random.nextInt(items.items().getSlots()), 1 + random.nextInt(64), false);
                add(expected, out, -1);
                what += " " + out;
            }
            if (fluids != null) {
                FluidStack out = fluids.tank().drain(1 + random.nextInt(8_000), IFluidHandler.FluidAction.EXECUTE);
                add(expected, out, -out.getAmount());
                what += " " + out;
            }
            return what;
        }

        private HatchBlockEntity hatchOf(HatchKind kind, HatchDirection direction) {
            List<HatchBlockEntity> all = new ArrayList<>();
            for (BlockPos at : hatches) {
                if (level.getBlockEntity(at) instanceof HatchBlockEntity hatch && hatch.kind() == kind && hatch.direction() == direction) {
                    all.add(hatch);
                }
            }
            return all.isEmpty() ? null : all.get(random.nextInt(all.size()));
        }

        private String power() {
            if (!(standing() instanceof LotMachineBlockEntity machine)) {
                return "no FE to give";
            }
            long full = machine.energyStorage().capacity();
            machine.energyStorage().setEnergy(random.nextInt(4) == 0 ? random.nextInt(2_000) : full);
            energy = machine.energyStorage().stored();
            if (machine instanceof ParticleColliderBlockEntity && random.nextBoolean()) {
                // A minute of driving, which no round has the time for.
                reload(controller, saved -> {
                    saved.putInt("Beam", 1_000_000);
                    saved.putLong("DrivenAt", level.getGameTime());
                });
                return "sets the FE to " + energy + " and the beam to the ring's top";
            }
            return "sets the FE to " + energy;
        }

        private String upgrade() {
            MultiblockControllerBlockEntity machine = standing();
            if (machine == null || !(machine instanceof LotMachineBlockEntity)) {
                return "nothing to upgrade";
            }
            var slots = random.nextInt(3) == 0 ? machine.tierSlot() : machine.upgradeInventory();
            int slot = random.nextInt(slots.getSlots());
            ItemStack out = slots.extractItem(slot, 64, false);
            if (!out.isEmpty()) {
                bag.add(out);
            }
            List<ItemStack> fit = bag.stream().filter(stack -> !stack.isEmpty() && slots.isItemValid(slot, stack)).toList();
            if (fit.isEmpty() || random.nextInt(4) == 0) {
                return "takes out the upgrade " + out;
            }
            ItemStack chosen = fit.get(random.nextInt(fit.size()));
            ItemStack in = chosen.split(1 + random.nextInt(4));
            ItemStack left = slots.insertItem(slot, in.copy(), false);
            if (!left.isEmpty()) {
                bag.add(left);
            }
            return "changes the upgrade " + out + " for " + in;
        }

        private String dig() {
            BlockPos at = random.nextInt(3) == 0 ? controller : random.nextBoolean() ? hatches.get(random.nextInt(hatches.size()))
                    : List.copyOf(stood.keySet()).get(random.nextInt(stood.size()));
            if (level.getBlockState(at).isAir()) {
                return "nothing to break";
            }
            if (at.equals(controller)) {
                // The fire goes out with the furnace.
                expected.add(BURN, -before.fire());
            }
            String what = named(at);
            level.destroyBlock(at, true);
            holes.add(at);
            return "breaks the " + what + " at " + short_(at);
        }

        private String mend() {
            BlockPos at = random.nextBoolean() ? holes.removeFirst() : holes.removeLast();
            Block wanted = stood.get(at);
            ItemStack stack = take(wanted.asItem(), 1);
            if (stack.isEmpty()) {
                fail("nobody has the " + wanted + " that was broken");
                return "has nothing to put back";
            }
            lay(at, wanted);
            BlockEntity laid = level.getBlockEntity(at);
            if (laid != null) {
                laid.applyComponentsFromItemStack(stack);
                laid.setChanged();
            }
            if (at.equals(controller)) {
                energy = laid instanceof MachineBlockEntity machine ? machine.energyStorage().stored() : 0;
            }
            return "puts back the " + named(at) + " at " + short_(at);
        }

        private void lay(BlockPos at, Block block) {
            level.setBlock(at, block == plan.block()
                    ? block.defaultBlockState().setValue(MultiblockControllerBlock.FACING, Direction.NORTH) : block.defaultBlockState(), Block.UPDATE_ALL);
        }

        private MultiblockControllerBlockEntity standing() {
            return level.getBlockEntity(controller) instanceof MultiblockControllerBlockEntity standing ? standing : null;
        }

        /** As a chunk that went and came back leaves it, and the controller is told of the chunk as the game tells it. */
        private void reload(BlockPos at) {
            reload(at, saved -> { });
        }

        private void reload(BlockPos at, Consumer<CompoundTag> change) {
            var registries = level.registryAccess();
            var saved = level.getBlockEntity(at).saveWithFullMetadata(registries);
            change.accept(saved);
            level.removeBlockEntity(at);
            level.setBlockEntity(BlockEntity.loadStatic(at, level.getBlockState(at), saved, registries));
            MultiblockControllerBlockEntity.chunkLoaded(level, new ChunkPos(at));
        }

        private ItemStack take(Item item, int count) {
            for (ItemStack stack : bag) {
                if (stack.is(item)) {
                    return stack.split(count);
                }
            }
            return ItemStack.EMPTY;
        }

        private void sweep() {
            for (ItemEntity dropped : floor()) {
                bag.add(dropped.getItem().copy());
                dropped.discard();
            }
            bag.removeIf(ItemStack::isEmpty);
        }

        private List<ItemEntity> floor() {
            return level.getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(corner, far).inflate(3));
        }

        private void clear() {
            for (BlockPos at : BlockPos.betweenClosed(corner.offset(-1, 0, -1), far.offset(1, 1, 1))) {
                if (!level.getBlockState(at).isAir()) {
                    level.setBlock(at.immutable(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
            floor().forEach(ItemEntity::discard);
        }

        // -------------------------------------------------------------- what there is

        private Held held() {
            MultiblockControllerBlockEntity machine = standing();
            if (machine == null) {
                return Held.NOTHING;
            }
            CompoundTag tag = machine.saveWithFullMetadata(level.registryAccess());
            return new Held(tag.getInt("Lot"), tag.getInt("Progress"), tag.getInt("Fuel"), stacks(tag, "Charge"), stacks(tag, "Pending"),
                    fluids(tag, "ChargeFluids"), fluids(tag, "PendingFluids"), fluids(tag, "CarriedFluids"));
        }

        private List<ItemStack> stacks(CompoundTag tag, String key) {
            List<ItemStack> all = new ArrayList<>();
            OversizedStacks.readAll(tag.getList(key, Tag.TAG_COMPOUND), level.registryAccess(), all::add);
            return all;
        }

        private List<FluidStack> fluids(CompoundTag tag, String key) {
            List<FluidStack> all = new ArrayList<>();
            ListTag list = tag.getList(key, Tag.TAG_COMPOUND);
            for (int index = 0; index < list.size(); index++) {
                FluidStack.parse(level.registryAccess(), list.getCompound(index)).ifPresent(all::add);
            }
            return all;
        }

        /** Everything there is: the blocks, what is in them, what the controller holds of its batch and what the player carries. */
        private Tally count(Held held) {
            Tally all = new Tally();
            bag.forEach(stack -> add(all, stack, 1));
            stood.keySet().forEach(at -> {
                BlockState there = level.getBlockState(at);
                if (there.isAir()) {
                    return;
                }
                add(all, new ItemStack(there.getBlock()), 1);
                BlockEntity inside = level.getBlockEntity(at);
                if (inside instanceof HatchBlockEntity hatch) {
                    for (int slot = 0; hatch.kind() == HatchKind.ITEM && slot < hatch.items().getSlots(); slot++) {
                        add(all, hatch.items().getStackInSlot(slot), 1);
                    }
                    if (hatch.kind() == HatchKind.FLUID) {
                        add(all, hatch.tank().getFluid(), hatch.tank().getFluidAmount());
                    }
                }
                if (inside instanceof MachineBlockEntity machine) {
                    add(all, machine.tierSlot().getStackInSlot(0), 1);
                    for (int slot = 0; slot < machine.upgradeInventory().getSlots(); slot++) {
                        add(all, machine.upgradeInventory().getStackInSlot(slot), 1);
                    }
                }
            });
            (held.done() ? held.pending() : held.charge()).forEach(stack -> add(all, stack, 1));
            (held.done() ? held.pendingFluids() : held.chargeFluids()).forEach(fluid -> add(all, fluid, fluid.getAmount()));
            held.carried().forEach(fluid -> add(all, fluid, fluid.getAmount()));
            all.add(BURN, held.fire());
            return all;
        }

        private static void add(Tally all, ItemStack stack, int times) {
            if (stack.isEmpty()) {
                return;
            }
            long many = (long) times * stack.getCount();
            if (CrudeBlastFurnaceBlockEntity.isFuel(stack)) {
                all.add(BURN, many * stack.getBurnTime(null));
                return;
            }
            all.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), many);
            for (SimpleFluidContent fluid : stack.getOrDefault(ModDataComponents.FLUIDS.get(), List.<SimpleFluidContent>of())) {
                add(all, fluid.copy(), many * fluid.getAmount());
            }
        }

        private static void add(Tally all, FluidStack fluid, long many) {
            if (!fluid.isEmpty() && fluid.getFluid() != Fluids.EMPTY) {
                all.add("mB of " + BuiltInRegistries.FLUID.getKey(fluid.getFluid()), many);
            }
        }

        // -------------------------------------------------------------- what has to hold

        /** @param aTick whether the world went on since the last look: only then a batch may have been started or finished */
        private void look(String when, boolean aTick) {
            Held held = held();
            Tally now = count(held);
            if (aTick && before.working() && !before.done() && (held.done() || !same(before, held))) {
                // The batch is done: what it took is gone and what it makes is there.
                before.charge().forEach(stack -> add(expected, stack, -1));
                before.chargeFluids().forEach(fluid -> add(expected, fluid, -fluid.getAmount()));
                before.pending().forEach(stack -> add(expected, stack, 1));
                before.pendingFluids().forEach(fluid -> add(expected, fluid, fluid.getAmount()));
                operations += Math.max(1, before.lot());
            }
            if (aTick && !held.done() && (before.done() || !same(before, held))) {
                started(when, held);
            }
            // At the top of a server's config a batch is begun and done in one tick, and no look meets it.
            boolean atOnce = ConfigAtItsEdge.inUse() && aTick && !before.working() && !now.equals(expected) && isDoneAtOnce(now);
            if (wrong == null && !now.equals(expected)) {
                fail(when + ": " + now.since(expected) + "; the batch was " + before + " and is " + held);
            }
            if (wrong == null && standing() instanceof LotMachineBlockEntity machine) {
                long has = machine.energyStorage().stored();
                if (aTick && (has > energy || has < energy && !atOnce && !before.working() && !held.working() && !(machine instanceof DrillingRigBlockEntity))) {
                    fail(when + ": the FE went from " + energy + " to " + has + " with the batch " + before + " and then " + held);
                }
                energy = has;
            }
            before = held;
        }

        /** Whether what lies elsewhere now is a recipe's two sides, the same number of times; it is what is expected from here on. */
        private boolean isDoneAtOnce(Tally now) {
            for (LotRecipe recipe : known) {
                int times = recipe instanceof Crushing ? timesTaken(recipe, now) : timesMade(recipe, now);
                if (times <= 0) {
                    continue;
                }
                Tally then = new Tally(expected);
                recipe.results().forEach(stack -> add(then, stack, times));
                recipe.fluidResults().forEach(fluid -> add(then, fluid, (long) fluid.getAmount() * times));
                if (recipe instanceof Crushing crushing) {
                    crushing.addTheBonus(then, now, times);
                }
                if (standing() instanceof CrudeBlastFurnaceBlockEntity) {
                    then.add(BURN, -(long) CrudeBlastFurnaceBlockEntity.fuelTicksPerItem() * times);
                }
                for (SizedIngredient part : recipe.ingredients()) {
                    takeWhatIsGone(then, now, List.of(part.ingredient().getItems()), (long) part.count() * times);
                }
                for (SizedFluidIngredient part : recipe.fluidIngredients()) {
                    long left = (long) part.amount() * times;
                    for (FluidStack fluid : part.getFluids()) {
                        String what = "mB of " + BuiltInRegistries.FLUID.getKey(fluid.getFluid());
                        long gone = Math.clamp(then.many(what) - now.many(what), 0, left);
                        then.add(what, -gone);
                        left -= gone;
                    }
                }
                if (then.equals(now)) {
                    expected = then;
                    operations += times;
                    return true;
                }
            }
            return false;
        }

        private static void takeWhatIsGone(Tally then, Tally now, List<ItemStack> any, long many) {
            long left = many;
            for (ItemStack one : any) {
                boolean fuel = CrudeBlastFurnaceBlockEntity.isFuel(one);
                String what = fuel ? BURN : BuiltInRegistries.ITEM.getKey(one.getItem()).toString();
                int each = fuel ? one.getBurnTime(null) : 1;
                long gone = Math.clamp((then.many(what) - now.many(what)) / each, 0, left);
                then.add(what, -gone * each);
                left -= gone;
            }
        }

        /** How often it was, by what is gone of the one thing it takes: what came of it says it only to a bonus. */
        private int timesTaken(LotRecipe recipe, Tally now) {
            SizedIngredient part = recipe.ingredients().getFirst();
            long gone = 0;
            for (ItemStack one : part.ingredient().getItems()) {
                String what = BuiltInRegistries.ITEM.getKey(one.getItem()).toString();
                gone += Math.max(0, expected.many(what) - now.many(what));
            }
            return (int) Math.min(Integer.MAX_VALUE, gone / part.count());
        }

        /** How often the recipe was made, by the first of its products there is more of than it takes itself. */
        private int timesMade(LotRecipe recipe, Tally now) {
            for (ItemStack made : recipe.results()) {
                int net = made.getCount() - recipe.ingredients().stream().filter(part -> part.ingredient().test(made)).mapToInt(SizedIngredient::count).sum();
                Tally one = new Tally();
                add(one, made.copyWithCount(1), 1);
                String what = CrudeBlastFurnaceBlockEntity.isFuel(made) ? BURN : BuiltInRegistries.ITEM.getKey(made.getItem()).toString();
                if (net > 0) {
                    return (int) ((now.many(what) - expected.many(what)) / (net * one.many(what)));
                }
            }
            for (FluidStack made : recipe.fluidResults()) {
                String what = "mB of " + BuiltInRegistries.FLUID.getKey(made.getFluid());
                return (int) ((now.many(what) - expected.many(what)) / made.getAmount());
            }
            return 0;
        }

        /** The same batch still, further on. What a controller carried in from its item is none of it, and goes as a tank has room. */
        private static boolean same(Held one, Held other) {
            return batchOf(one).equals(batchOf(other)) && other.progress() >= one.progress();
        }

        private static String batchOf(Held held) {
            return new Held(0, 0, 0, held.charge(), held.pending(), held.chargeFluids(), held.pendingFluids(), List.of()).toString();
        }

        /** What was taken and what is owed for it are a recipe's two sides, the same number of times. */
        private void started(String when, Held held) {
            MultiblockRecipeInput charge = new MultiblockRecipeInput(held.charge(), held.chargeFluids());
            long items = held.charge().stream().mapToLong(ItemStack::getCount).sum();
            long fluids = held.chargeFluids().stream().mapToLong(FluidStack::getAmount).sum();
            for (LotRecipe recipe : known) {
                int times = held.lot() > 0 ? held.lot()
                        : recipe.results().isEmpty() || held.pending().isEmpty() ? 0 : held.pending().getFirst().getCount() / recipe.results().getFirst().getCount();
                if (times <= 0 || items != recipe.ingredients().stream().mapToLong(SizedIngredient::count).sum() * times
                        || fluids != recipe.fluidIngredients().stream().mapToLong(SizedFluidIngredient::amount).sum() * times
                        || !charge.handsOver(recipe.ingredients(), recipe.fluidIngredients(), times)) {
                    continue;
                }
                Tally owed = new Tally();
                held.pending().forEach(stack -> add(owed, stack, 1));
                held.pendingFluids().forEach(fluid -> add(owed, fluid, fluid.getAmount()));
                Tally makes = new Tally();
                recipe.results().forEach(stack -> add(makes, stack, times));
                recipe.fluidResults().forEach(fluid -> add(makes, fluid, (long) fluid.getAmount() * times));
                if (recipe instanceof Crushing crushing) {
                    crushing.addTheBonus(makes, owed, times);
                }
                if (owed.equals(makes)) {
                    if (standing() instanceof CrudeBlastFurnaceBlockEntity) {
                        expected.add(BURN, -(long) CrudeBlastFurnaceBlockEntity.fuelTicksPerItem() * times);
                    }
                    return;
                }
            }
            fail(when + ": no recipe takes and makes this: " + held);
        }

        /** What it holds, what is in its hatches, what it says, and how far a collider has driven its beam: one that climbs is at work. */
        private String looks() {
            MultiblockControllerBlockEntity machine = standing();
            if (machine == null) {
                return "no controller";
            }
            int beam = machine.saveWithFullMetadata(level.registryAccess()).getInt("Beam");
            return (beam > 0 ? "beam " + beam + ", " : "") + (machine.isFormed() ? "stands, says " : "does not stand, says ") + machine.halt() + " " + held() + " " + count(Held.NOTHING);
        }

        private void says(int now, BlockPos at) {
            if (WindowSays.wrong(level, at) instanceof String says) {
                fail("tick " + now + ", the window of the " + named(at) + ": " + says);
            }
        }

        private void fail(String what) {
            if (wrong == null) {
                wrong = name + ", seed " + seed + ", " + what + "; hatches " + hatches.stream().map(at -> named(at) + " " + short_(at)).toList()
                        + "; the last: " + String.join(" | ", last);
            }
        }

        private String named(BlockPos at) {
            return BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).getPath();
        }

        private String short_(BlockPos at) {
            return (at.getX() - corner.getX()) + "," + (at.getY() - corner.getY()) + "," + (at.getZ() - corner.getZ());
        }
    }
}
