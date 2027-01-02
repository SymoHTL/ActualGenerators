package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.BeamSpeed;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.HatchBlock;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.menu.ParticleColliderMenu;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity.Note;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.ChemicalRecipe.Outcome;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.LongStream;

import static dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity.MAX_STOP;
import static dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity.MIN_STOP;
import static dev.symo.actualgenerators.recipe.ChemicalRecipe.Kind.COLLIDING;
import static dev.symo.actualgenerators.recipe.ChemicalRecipe.Kind.GROWING;

/**
 * The slider of the Particle Collider: what it can be set to, what starts at which speed and what is said of everything else,
 * what a speed costs, what breaks up and what opens at the far right of it, and the Collision Timer that sets it by itself.
 * The magnets, the particle and the batches are {@link NewMachineTests}'.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class ColliderSpeedTests {
    private static final String EMPTY = "empty";
    private static final String FIELD = "field";
    /** 34 by 7 by 35: the largest ring is thirty-one across and thirty-one deep. */
    private static final String RING = "ring";
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    /** As fast as the largest ring goes, as the config ships. */
    private static final long FULL = 12_200_000_000_000_000L;
    private static final long TENS_FROM = 100;
    private static final int SETTLED = 3;

    private ColliderSpeedTests() {
    }

    /** A ring with a hatch in every door, in the near corner of its field. */
    private record Ring(GameTestHelper helper, int stop) {
        private BlockPos controller() {
            return MultiblockRigs.plantController(CORNER, COLLIDING, stop);
        }

        private MultiblockRigs.PlantHatches doors() {
            return MultiblockRigs.PlantHatches.of(CORNER, COLLIDING, stop);
        }

        private ParticleColliderBlockEntity machine() {
            return NewMachineTests.ring(helper, controller());
        }

        private void build() {
            NewMachineTests.build(helper, CORNER, COLLIDING, stop, false);
        }

        /** Magnets at their top, a full buffer, and a look for work in this tick. */
        private void ready() {
            EnergyBalanceTests.underWay(helper, machine());
            NewMachineTests.power(helper, controller());
            machine().wake();
        }

        private void set(long tev) {
            MultiblockRigs.collideAt(helper, controller(), tev);
        }

        private void put(ChemicalRecipe recipe, int times) {
            for (SizedIngredient ingredient : recipe.ingredients()) {
                NewMachineTests.put(helper, doors().itemIn(), ingredient.getItems()[0].getItem(), ingredient.count() * times);
            }
        }

        private IItemHandler slots(BlockPos door) {
            return EnergyBalanceTests.at(helper, door, HatchBlockEntity.class).items();
        }

        private Map<Item, Integer> in(BlockPos door) {
            IItemHandler slots = slots(door);
            Map<Item, Integer> held = new HashMap<>();
            for (int slot = 0; slot < slots.getSlots(); slot++) {
                ItemStack stack = slots.getStackInSlot(slot);
                if (!stack.isEmpty()) {
                    held.merge(stack.getItem(), stack.getCount(), Integer::sum);
                }
            }
            return held;
        }

        private void empty() {
            for (BlockPos door : List.of(doors().itemIn(), doors().itemOut())) {
                IItemHandler slots = slots(door);
                for (int slot = 0; slot < slots.getSlots(); slot++) {
                    slots.extractItem(slot, Integer.MAX_VALUE, false);
                }
            }
        }

        private void says(Halt halt, long number, String what) {
            helper.assertValueEqual(machine().halt(), halt, what + ": why it stands still");
            helper.assertValueEqual(machine().haltNumber(), number, what + ": the TeV it says");
            MachineFrameworkTests.assertWindowFits(helper, controller(), what);
        }

        private ParticleColliderMenu window() {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            return (ParticleColliderMenu) Objects.requireNonNull(machine().createMenu(1, player.getInventory(), player));
        }

        /** Every line the window writes, in English. */
        private List<String> lines() {
            return window().textLines().stream().map(line -> NewMachineTests.english(line.text())).toList();
        }

        /** Puts a Collision Timer where casing is, as far into the wall as {@code from} the left corner of the front. */
        private BlockPos timer(int from) {
            BlockPos at = doors().itemIn().above(from);
            helper.setBlock(at, ModBlocks.COLLISION_TIMER.get());
            return at;
        }
    }

    private static List<RecipeHolder<ChemicalRecipe>> recipes(GameTestHelper helper) {
        return helper.getLevel().getRecipeManager().getAllRecipesFor(COLLIDING.type());
    }

    /** What collides into an item at a speed of its own. */
    private static List<RecipeHolder<ChemicalRecipe>> pairs(GameTestHelper helper) {
        List<RecipeHolder<ChemicalRecipe>> pairs = recipes(helper).stream()
                .filter(holder -> holder.value().outcome() == Outcome.ITEMS && holder.value().beam() > 0).toList();
        helper.assertTrue(pairs.size() >= 4, "the rig: " + pairs.size() + " pairs collide");
        return pairs;
    }

    private static ChemicalRecipe only(GameTestHelper helper, Outcome outcome) {
        List<RecipeHolder<ChemicalRecipe>> found = recipes(helper).stream().filter(holder -> holder.value().outcome() == outcome).toList();
        helper.assertValueEqual(found.size(), 1, "the rig: recipes that end in " + outcome);
        return found.getFirst().value();
    }

    // ------------------------------------------------------------------ what it can be set to

    /**
     * By hand as far as a real collider goes, then in tens, and on every ring whatever a recipe asks for that it reaches; the small rings
     * end at their top beam, the largest at the far right. A pack's recipe at 6 TeV is a stop as well.
     */
    @GameTest(template = EMPTY)
    public static void everySpeedARecipeAsksForIsAStopOfTheSlider(GameTestHelper helper) {
        List<Long> all = new ArrayList<>(List.of(1L, 2L, 3L, 4L, 5L, 7L, 9L, 11L, 14L));
        for (long ten = TENS_FROM; ten < FULL; ten *= 10) {
            all.add(ten);
        }
        all.add(FULL);
        RecipeManager packs = new RecipeManager(helper.getLevel().registryAccess());
        packs.replaceRecipes(List.of(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath("pack", "slow"), new ChemicalRecipe(COLLIDING,
                pairs(helper).getFirst().value().ingredients(), List.of(), List.of(new ItemStack(Items.STICK)), List.of(), 20, 6, null, Outcome.ITEMS))));
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            long top = List.of(2L, 7L, FULL).get(stop - 1);
            helper.assertValueEqual(ParticleColliderBlockEntity.sliderTop(stop), top, "the far right of ring " + stop);
            List<Long> stops = stops(helper.getLevel().getRecipeManager(), top);
            helper.assertValueEqual(stops, all.stream().filter(tev -> tev <= top).toList(), "the stops of ring " + stop);
            for (RecipeHolder<ChemicalRecipe> holder : recipes(helper)) {
                long asked = holder.value().beam();
                helper.assertTrue(stops.contains(asked) == asked <= top, holder.id() + " asks for " + asked + " TeV, ring " + stop + " has " + stops);
            }
            helper.assertTrue(stops(packs, top).contains(6L) == top >= 6, "a pack's recipe at 6 TeV, ring " + stop + " has " + stops(packs, top));
        }
        helper.succeed();
    }

    private static List<Long> stops(RecipeManager recipes, long top) {
        return LongStream.of(ParticleColliderBlockEntity.stops(recipes, top)).boxed().toList();
    }

    /**
     * A ring that was never set, new or saved before there was a slider, stands at 1 TeV. The batch the old one had in work is finished at
     * the speed it was started at; the next waits and says what it takes.
     */
    @GameTest(template = FIELD, timeoutTicks = 900)
    public static void aRingNeverSetStandsAtOneTevAndFinishesWhatItHadInWork(GameTestHelper helper) {
        Ring ring = new Ring(helper, MIN_STOP);
        ChemicalRecipe gold = pairs(helper).stream().map(RecipeHolder::value).filter(recipe -> recipe.beam() == 2).findFirst().orElseThrow();
        helper.startSequence()
                .thenExecute(() -> {
                    ring.build();
                    // The rig sets its rings to 2 TeV: a controller nobody has set yet.
                    BlockState controller = helper.getBlockState(ring.controller());
                    helper.setBlock(ring.controller(), Blocks.AIR);
                    helper.setBlock(ring.controller(), controller);
                })
                .thenExecuteAfter(40, () -> {
                    helper.assertTrue(ring.machine().isFormed(), "the rig: the ring stands");
                    helper.assertValueEqual(ring.machine().collidesAt(), 1L, "a ring just placed collides at");
                    ring.set(2);
                    ring.put(gold, 2);
                    ring.ready();
                })
                .thenExecuteAfter(SETTLED, () -> {
                    helper.assertValueEqual(ring.machine().lot(), 1, "the rig: a batch is in work");
                    NewMachineTests.load(helper, ring.controller(), tag -> {
                        tag.remove("CollidesAt");
                        tag.remove("Tev");
                        // A whole number was enough for the speeds there were.
                        tag.putInt("LotBeam", 2);
                    });
                    helper.assertValueEqual(ring.machine().collidesAt(), 1L, "a ring out of an old save collides at");
                    EnergyBalanceTests.underWay(helper, ring.machine());
                })
                .thenWaitUntil(() -> {
                    NewMachineTests.power(helper, ring.controller());
                    helper.assertValueEqual(ring.in(ring.doors().itemOut()), made(gold, 1), "what the batch of the old save gives");
                })
                .thenExecuteAfter(SETTLED, () -> {
                    helper.assertValueEqual(ring.machine().lot(), 0, "batches after it");
                    helper.assertValueEqual(ring.in(ring.doors().itemIn()), taken(gold, 1), "what waits for the right speed");
                    ring.says(Halt.TOO_SLOW, 2, "an old ring at 1 TeV");
                })
                .thenSucceed();
    }

    private static Map<Item, Integer> made(ChemicalRecipe recipe, int times) {
        ItemStack result = recipe.results().getFirst();
        return Map.of(result.getItem(), result.getCount() * times);
    }

    private static Map<Item, Integer> taken(ChemicalRecipe recipe, int times) {
        Map<Item, Integer> all = new HashMap<>();
        recipe.ingredients().forEach(ingredient -> all.merge(ingredient.getItems()[0].getItem(), ingredient.count() * times, Integer::sum));
        return all;
    }

    // ------------------------------------------------------------------ what starts at which speed

    /**
     * Every recipe of the collider at every stop of the largest ring but its own and the far right: nothing starts, nothing is used up, and
     * the status says which way to go and how far.
     */
    @GameTest(template = RING, timeoutTicks = 2400)
    public static void noOtherSpeedStartsARecipeAndTheStatusSaysWhichWay(GameTestHelper helper) {
        Ring ring = new Ring(helper, MAX_STOP);
        GameTestSequence sequence = helper.startSequence().thenExecute(ring::build).thenExecuteAfter(SETTLED, () ->
                helper.assertTrue(ring.machine().isFormed(), "the rig: it stands"));
        int[] asked = new int[1];
        List<RecipeHolder<ChemicalRecipe>> recipes = recipes(helper).stream().filter(holder -> holder.value().outcome() != Outcome.BREAK_UP).toList();
        for (RecipeHolder<ChemicalRecipe> holder : recipes) {
            ChemicalRecipe recipe = holder.value();
            sequence.thenExecute(() -> {
                ring.set(recipe.beam() == 1 ? 2 : 1);
                ring.put(recipe, 1);
                ring.ready();
            });
            for (long tev : ParticleColliderBlockEntity.stops(helper.getLevel().getRecipeManager(), FULL)) {
                if (tev == recipe.beam() || tev == FULL) {
                    continue;
                }
                sequence.thenExecute(() -> ring.set(tev)).thenExecuteAfter(SETTLED, () -> {
                    String what = holder.id() + " at " + tev + " TeV";
                    helper.assertValueEqual(ring.machine().collidesAt(), tev, "the rig: it is set to");
                    helper.assertValueEqual(ring.machine().lot(), 0, what + ": batches");
                    helper.assertValueEqual(ring.in(ring.doors().itemIn()), taken(recipe, 1), what + ": what lies in the hatch");
                    ring.says(tev < recipe.beam() ? Halt.TOO_SLOW : Halt.TOO_FAST, recipe.beam(), what);
                    asked[0]++;
                });
            }
            sequence.thenExecute(ring::empty);
        }
        sequence.thenExecute(() -> helper.assertTrue(asked[0] >= recipes.size() * 20, "speeds tried: " + asked[0])).thenSucceed();
    }

    /**
     * A batch under way ends at the speed it began with, however the slider is turned meanwhile; and a knob dragged over the speed of a
     * recipe starts nothing before the hand is off it.
     */
    @GameTest(template = FIELD, timeoutTicks = 900)
    public static void aBatchEndsAtTheSpeedItBeganWithAndADraggedKnobStartsNothing(GameTestHelper helper) {
        Ring ring = new Ring(helper, MIN_STOP);
        ChemicalRecipe recipe = pairs(helper).stream().map(RecipeHolder::value).filter(pair -> pair.beam() == 2).findFirst().orElseThrow();
        int[] draws = new int[1];
        helper.startSequence()
                .thenExecute(ring::build)
                .thenExecuteAfter(SETTLED, () -> {
                    press(helper, ring, 1);
                    helper.assertValueEqual(ring.machine().collidesAt(), 1L, "set by hand to the first stop");
                    ring.put(recipe, 2);
                    ring.ready();
                })
                .thenExecuteAfter(SETTLED, () -> {
                    press(helper, ring, 2);
                    helper.assertValueEqual(ring.machine().collidesAt(), 2L, "set by hand to the second");
                })
                .thenExecuteAfter(SETTLED, () -> helper.assertValueEqual(ring.machine().lot(), 0, "batches while the knob is still in a hand"))
                .thenWaitUntil(() -> helper.assertValueEqual(ring.machine().lot(), 1, "batches once the hand is off it"))
                .thenExecute(() -> EnergyBalanceTests.underWay(helper, ring.machine()))
                .thenExecuteAfter(SETTLED, () -> {
                    NewMachineTests.power(helper, ring.controller());
                    draws[0] = ring.machine().displayedEnergyRate();
                    helper.assertValueEqual(-draws[0], 50_000, "FE a tick at 2 TeV");
                    press(helper, ring, 1);
                })
                .thenExecuteAfter(SETTLED, () -> {
                    helper.assertValueEqual(ring.machine().lot(), 1, "the batch goes on");
                    helper.assertValueEqual(ring.machine().displayedEnergyRate(), draws[0], "what it draws");
                })
                .thenWaitUntil(() -> {
                    NewMachineTests.power(helper, ring.controller());
                    helper.assertValueEqual(ring.in(ring.doors().itemOut()), made(recipe, 1), "what it gives");
                })
                .thenExecuteAfter(SETTLED, () -> ring.says(Halt.TOO_SLOW, 2, "the next one, at the speed set meanwhile"))
                .thenSucceed();
    }

    /** As the window does it: the button of the stop with this many TeV. */
    private static void press(GameTestHelper helper, Ring ring, long tev) {
        int step = Arrays.binarySearch(ring.machine().stops(), tev);
        helper.assertTrue(step >= 0, "the rig: " + tev + " TeV is a stop");
        ParticleColliderMenu window = ring.window();
        helper.assertTrue(window.clickMenuButton(helper.makeMockPlayer(GameType.SURVIVAL), ParticleColliderMenu.speedButton(step)), "the window takes the press");
    }

    // ------------------------------------------------------------------ what a speed costs

    /**
     * The more TeV, the more FE a tick: as many times as the particles are faster up to what a real collider has, and from there in even
     * steps to twenty million at the far right. What one collision of each kind takes in all follows from it.
     */
    @GameTest(template = EMPTY)
    public static void theFasterTheMoreEnergy(GameTestHelper helper) {
        helper.setBlock(CORNER, ModBlocks.plant(COLLIDING));
        ParticleColliderBlockEntity ring = NewMachineTests.ring(helper, CORNER);
        Map<Long, Integer> told = Map.of(1L, 25_000, 2L, 50_000, 7L, 175_000, 14L, 350_000, FULL, 20_000_000);
        told.forEach((tev, fe) -> helper.assertValueEqual(ring.energyPerOperationTick(tev), fe, "FE a tick at " + tev + " TeV"));
        long[] stops = ParticleColliderBlockEntity.stops(helper.getLevel().getRecipeManager(), FULL);
        for (int step = 1; step < stops.length; step++) {
            int slower = ring.energyPerOperationTick(stops[step - 1]);
            int faster = ring.energyPerOperationTick(stops[step]);
            helper.assertTrue(faster > slower, stops[step] + " TeV draws " + faster + " FE a tick, " + stops[step - 1] + " TeV " + slower);
        }
        // Even on paper with both scales in tens: ten times as fast is the same number of times as much, wherever it starts.
        double ten = ring.energyPerOperationTick(1_000) / (double) ring.energyPerOperationTick(100);
        for (long tev = 1_000; tev < FULL / 10; tev *= 10) {
            double here = ring.energyPerOperationTick(tev * 10) / (double) ring.energyPerOperationTick(tev);
            helper.assertTrue(Math.abs(here / ten - 1) < 0.001, "ten times " + tev + " TeV draws " + here + " times as much, ten times 100 " + ten);
        }
        Map<Long, Long> totals = Map.of(2L, 20_000_000L, 7L, 140_000_000L, 14L, 420_000_000L);
        for (RecipeHolder<ChemicalRecipe> holder : recipes(helper)) {
            ChemicalRecipe recipe = holder.value();
            long total = (long) ring.energyPerOperationTick(recipe.beam()) * recipe.ticks();
            long expected = switch (recipe.outcome()) {
                case BLACK_HOLE -> 120_000_000_000L;
                case BREAK_UP -> 400_000_000L;
                case ITEMS -> totals.getOrDefault(recipe.beam(), 0L);
            };
            helper.assertValueEqual(total, expected, holder.id() + ": FE for one collision");
        }
        helper.succeed();
    }

    /**
     * However many upgrades are in, a collision costs the same whether it is alone in its lot or one of as many as go: a lot whose FE a tick
     * would be more than a machine can draw is a smaller one, not a cheaper one.
     */
    @GameTest(template = RING)
    public static void noUpgradeMakesACollisionCheaperThanOneAlone(GameTestHelper helper) {
        MultiblockPlan ring = MultiblockPlan.of(ModBlocks.plant(COLLIDING)).largest();
        int cut = 0;
        for (RecipeHolder<ChemicalRecipe> holder : recipes(helper)) {
            MultiblockPlan.Choice choice = MultiblockPlan.choice(holder.value());
            for (int speed = 0; speed <= ring.maxUpgrades(UpgradeType.SPEED); speed++) {
                for (int overclock = 0; overclock <= ring.maxUpgrades(UpgradeType.OVERCLOCK); overclock++) {
                    int most = 0;
                    double one = 0;
                    for (int stack = 0; stack <= ring.maxUpgrades(UpgradeType.STACK); stack++) {
                        MultiblockPlan fitted = ring.bare();
                        fitted.fit(UpgradeType.SPEED, speed);
                        fitted.fit(UpgradeType.OVERCLOCK, overclock);
                        fitted.fit(UpgradeType.STACK, stack);
                        MultiblockPlan.Figures figures = fitted.figures(choice);
                        double each = (double) figures.fe() / figures.lot();
                        cut += figures.lot() == most && most > 1 ? 1 : 0;
                        most = figures.lot();
                        one = stack == 0 ? each : one;
                        helper.assertTrue(figures.fe() < Integer.MAX_VALUE && Math.abs(each / one - 1) < 1e-4, holder.id() + " with " + speed + " speed, "
                                + overclock + " overclock and " + stack + " stack upgrades: one of " + most + " draws " + each + " FE a tick, one of a smaller lot " + one);
                    }
                }
            }
        }
        helper.assertTrue(cut > 0, "the rig: no lot is cut, so nothing was asked");
        helper.succeed();
    }

    /**
     * On the way up a lot for the far right draws what the speed the magnets hold by then costs, so the climb is no multiple of what it is
     * for; the tick they have it, and every one after, costs the whole price. At 14 TeV, the ring's own top, it is the whole price all along.
     */
    @GameTest(template = RING, timeoutTicks = 400)
    public static void theMagnetsDrawWhatTheirSpeedCostsOnTheWayUp(GameTestHelper helper) {
        Ring ring = new Ring(helper, MAX_STOP);
        ChemicalRecipe slower = pairs(helper).stream().map(RecipeHolder::value).filter(pair -> pair.beam() == 14).findFirst().orElseThrow();
        GameTestSequence sequence = helper.startSequence().thenExecute(ring::build);
        // Ticks of driving before this one, and what one pair then draws: half of the climb is the ring's own, and half way from there to
        // the far right is half way between the two prices on paper in tens.
        Map<Integer, Double> wanted = new TreeMap<>(Map.of(0, 350_000.0, 599, 350_000.0, 900, Math.sqrt(350_000.0 * 20_000_000), 1_199, 20_000_000.0));
        for (long tev : new long[]{FULL, 14}) {
            sequence.thenExecuteAfter(SETTLED, () -> {
                ring.empty();
                ring.set(tev);
                ring.put(slower, 1);
                NewMachineTests.power(helper, ring.controller());
                ring.machine().wake();
            }).thenExecuteAfter(SETTLED, () -> helper.assertValueEqual(ring.machine().lot(), 1, "the rig: one pair is in work at " + tev + " TeV"));
            wanted.forEach((driven, price) -> sequence.thenExecute(() -> {
                NewMachineTests.power(helper, ring.controller());
                NewMachineTests.load(helper, ring.controller(), tag -> {
                    tag.putInt("Beam", driven);
                    tag.putLong("DrivenAt", helper.getLevel().getGameTime());
                });
            }).thenExecuteAfter(1, () -> {
                double draws = -ring.machine().displayedEnergyRate();
                double right = tev == FULL ? price : 350_000;
                helper.assertTrue(Math.abs(draws / right - 1) < 0.02, "after " + driven + " ticks on the way to " + tev + " TeV it draws " + draws
                        + " FE a tick, its speed then costs " + right);
            }));
            sequence.thenExecute(() -> NewMachineTests.load(helper, ring.controller(), tag ->
                            tag.putInt("Progress", ParticleColliderBlockEntity.WHOLE_OPERATION - 1)))
                    .thenWaitUntil(() -> {
                        NewMachineTests.power(helper, ring.controller());
                        helper.assertValueEqual(ring.machine().lot(), 0, "the rig: the pair of " + tev + " TeV is done");
                    });
        }
        sequence.thenSucceed();
    }

    // ------------------------------------------------------------------ the far right

    /**
     * Every pair of a recipe that asks for less, at the far right: both are used up, one Quark Glue comes out of each, in twenty ticks at
     * twenty million FE a tick, and all of that comes in through one plain energy hatch. The window says so before the start.
     */
    @GameTest(template = RING, timeoutTicks = 2400)
    public static void everyOtherPairBreaksUpIntoOneGlueAtFullSpeed(GameTestHelper helper) {
        Ring ring = new Ring(helper, MAX_STOP);
        int together = 9;
        int ticks = only(helper, Outcome.BREAK_UP).ticks();
        GameTestSequence sequence = helper.startSequence().thenExecute(ring::build);
        int[] paid = new int[2];
        for (RecipeHolder<ChemicalRecipe> holder : pairs(helper)) {
            sequence.thenExecuteAfter(SETTLED, () -> {
                        paid[0] = paid[1] = 0;
                        ring.set(FULL);
                        helper.assertValueEqual(ring.machine().collidesAt(), FULL, "the rig: it is set to the far right");
                        helper.assertTrue(ring.lines().contains("Makes: Quark Glue") && ring.lines().contains("So fast they break up"),
                                "what the window says before anything lies in the hatch: " + ring.lines());
                        ring.put(holder.value(), together);
                        ring.ready();
                    })
                    .thenExecuteAfter(1, () -> {
                        helper.assertValueEqual(ring.machine().lot(), together, holder.id() + ": pairs at once");
                        EnergyBalanceTests.underWay(helper, ring.machine());
                        // From here on what it has is what its one hatch lets in, a tick's worth at a time.
                        ring.machine().energyStorage().setEnergy(0);
                    })
                    .thenWaitUntil(() -> {
                        var power = Objects.requireNonNull(EnergyBalanceTests.at(helper, ring.doors().power(), HatchBlockEntity.class).energyForSide(Direction.NORTH));
                        power.receiveEnergy(Integer.MAX_VALUE, false);
                        int now = -ring.machine().displayedEnergyRate();
                        if (now > 0 && ring.machine().lot() > 0) {
                            paid[0]++;
                            paid[1] = now;
                        }
                        helper.assertValueEqual(ring.in(ring.doors().itemOut()), Map.of(ModItems.QUARK_GLUE.get(), together), holder.id() + ": what comes out");
                    })
                    .thenExecute(() -> {
                        helper.assertValueEqual(paid[1], together * 20_000_000, holder.id() + ": FE a tick for " + together + " at once");
                        helper.assertTrue(Math.abs(paid[0] - ticks) <= 2, holder.id() + ": it took " + paid[0] + " ticks");
                        helper.assertValueEqual(ring.in(ring.doors().itemIn()), Map.of(), holder.id() + ": what is left of them");
                        ring.empty();
                    });
        }
        sequence.thenSucceed();
    }

    /** A collider that writes down what it would open, and opens nothing: the hole itself would take the field with it. */
    private static final class Recorder extends ParticleColliderBlockEntity {
        private final List<BoundingBox> opened = new ArrayList<>();
        private final List<Vec3> where = new ArrayList<>();
        private @Nullable Component refusal;

        private Recorder(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        @Override
        protected void opensAHole(ServerLevel level, Vec3 middle, BoundingBox ring) {
            where.add(middle);
            opened.add(ring);
        }

        @Override
        protected @Nullable Component whyNoHole(ServerLevel level, Vec3 middle) {
            return refusal;
        }
    }

    /**
     * The two blocks at the far right: one pair at a time in the ring that takes nine of anything else, used up once, and at the end a black
     * hole is asked for once, in the middle of the box the beams meet in, and no item comes out. Where none may open nothing is used up and the
     * status says why; before the start the window says what is coming, and how to be ready for it.
     */
    @GameTest(template = RING, timeoutTicks = 1200)
    public static void aBlackHoleTakesOnePairAndOpensOnce(GameTestHelper helper) {
        Ring ring = new Ring(helper, MAX_STOP);
        ChemicalRecipe recipe = only(helper, Outcome.BLACK_HOLE);
        Recorder[] machine = new Recorder[1];
        helper.startSequence()
                .thenExecute(() -> {
                    ring.build();
                    BlockPos at = helper.absolutePos(ring.controller());
                    machine[0] = new Recorder(at, helper.getBlockState(ring.controller()));
                    machine[0].refusal = Component.literal("Somebody lives here");
                    helper.getLevel().setBlockEntity(machine[0]);
                })
                .thenExecuteAfter(40, () -> {
                    helper.assertTrue(ring.machine() == machine[0] && machine[0].isFormed(), "the rig: the ring stands round the collider that writes down");
                    ring.set(FULL);
                    ring.put(recipe, 2);
                    ring.ready();
                })
                .thenExecuteAfter(SETTLED, () -> {
                    ring.says(Halt.NO_BLACK_HOLE, 0, "where no hole may open");
                    helper.assertValueEqual(ring.in(ring.doors().itemIn()), taken(recipe, 2), "what lies in the hatch where none may open");
                    helper.assertValueEqual(ring.window().haltHelp(Halt.NO_BLACK_HOLE).getString(), "Somebody lives here", "the help of that status");
                    helper.assertTrue(ring.lines().contains("A black hole eats the ring"), "what the window says before the start: " + ring.lines());
                    List<String> hint = ring.window().sliderLines().stream().map(NewMachineTests::english).toList();
                    helper.assertTrue(hint.stream().anyMatch(line -> line.contains("Containment Cell")), "what it says when the slider is pointed at: " + hint);
                    machine[0].refusal = null;
                    ring.ready();
                })
                .thenExecuteAfter(SETTLED + 20, () -> {
                    helper.assertValueEqual(machine[0].lot(), 1, "pairs at once");
                    helper.assertValueEqual(ring.in(ring.doors().itemIn()), taken(recipe, 1), "what is left in the hatch");
                    EnergyBalanceTests.underWay(helper, machine[0]);
                    NewMachineTests.power(helper, ring.controller());
                })
                .thenExecuteAfter(SETTLED, () -> {
                    helper.assertValueEqual(-machine[0].displayedEnergyRate(), 20_000_000, "FE a tick");
                    MachineFrameworkTests.assertWindowFits(helper, ring.controller(), "a ring on its way to a black hole");
                    // All but the last of its six thousand ticks.
                    int nearly = (int) (ParticleColliderBlockEntity.WHOLE_OPERATION * 0.999);
                    NewMachineTests.load(helper, ring.controller(), tag -> tag.putInt("Progress", nearly));
                    EnergyBalanceTests.underWay(helper, machine[0]);
                    for (int slot = 0; slot < ring.slots(ring.doors().itemIn()).getSlots(); slot++) {
                        ring.slots(ring.doors().itemIn()).extractItem(slot, Integer.MAX_VALUE, false);
                    }
                })
                .thenWaitUntil(() -> {
                    NewMachineTests.power(helper, ring.controller());
                    helper.assertValueEqual(machine[0].opened.size(), 1, "black holes asked for");
                })
                .thenExecuteAfter(20, () -> {
                    helper.assertValueEqual(machine[0].opened.size(), 1, "black holes asked for, a second later");
                    helper.assertValueEqual(machine[0].lot(), 0, "batches after it");
                    helper.assertValueEqual(ring.in(ring.doors().itemOut()), Map.of(), "items that come out");
                    BoundingBox box = machine[0].opened.getFirst();
                    helper.assertTrue(box.getXSpan() == 31 && box.getYSpan() == 3 && box.getZSpan() == 31, "the ring it is told of: " + box);
                    Vec3 behind = Vec3.atCenterOf(helper.absolutePos(ring.controller())).relative(
                            helper.getBlockState(ring.controller()).getValue(MachineBlock.FACING).getOpposite(), 1).add(0, 1, 0);
                    helper.assertValueEqual(machine[0].where.getFirst(), behind, "where the particles meet");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the Collision Timer

    /**
     * With a Collision Timer in the wall every recipe whose pair lies in the hatch runs, each at the speed it asks for, one after the
     * other and by itself, and nothing breaks up, though the slider stood at the far right.
     */
    @GameTest(template = RING, timeoutTicks = 14000)
    public static void aTimerRunsOneRecipeAfterTheOtherEachAtItsOwnSpeed(GameTestHelper helper) {
        Ring ring = new Ring(helper, MAX_STOP);
        Map<Item, Integer> all = new HashMap<>();
        // Two stars want a bar of Darmstadtium, and a bar of Darmstadtium wants the same lead as gold: each has enough of its own.
        List<RecipeHolder<ChemicalRecipe>> pairs = pairs(helper);
        Map<Long, String> speeds = new HashMap<>();
        GameTestSequence sequence = helper.startSequence()
                .thenExecute(() -> {
                    ring.build();
                    ring.set(FULL);
                    ring.timer(1);
                })
                .thenExecuteAfter(40, () -> {
                    helper.assertValueEqual(ring.machine().timers(), 1, "the rig: Timers in its wall");
                    helper.assertTrue(ring.machine().isFormed(), "the rig: the ring stands with it");
                });
        for (RecipeHolder<ChemicalRecipe> holder : pairs) {
            sequence.thenExecute(() -> {
                ring.put(holder.value(), 1);
                made(holder.value(), 1).forEach((item, count) -> all.merge(item, count, Integer::sum));
            });
        }
        sequence.thenExecute(ring::ready)
                .thenWaitUntil(() -> {
                    ParticleColliderBlockEntity machine = ring.machine();
                    NewMachineTests.power(helper, ring.controller());
                    if (machine.lot() > 0) {
                        speeds.put(machine.collidesAt(), ring.lines().toString());
                        if (machine.note() == Note.BEAM_TOO_SLOW && machine.progressFraction() == 0) {
                            EnergyBalanceTests.underWay(helper, machine);
                        }
                    }
                    helper.assertValueEqual(ring.in(ring.doors().itemOut()), all, "everything that was asked for");
                })
                .thenExecute(() -> {
                    helper.assertValueEqual(speeds.keySet(), new HashSet<>(pairs.stream().map(pair -> pair.value().beam()).toList()), "the speeds it was set to");
                    speeds.forEach((tev, lines) -> helper.assertTrue(lines.contains(NewMachineTests.english(BeamSpeed.tev(tev))) && lines.contains("The Collision Timer sets it"),
                            "the window at " + tev + " TeV: " + lines));
                    helper.assertValueEqual(ring.in(ring.doors().itemIn()), Map.of(), "what is left in the hatch");
                })
                .thenSucceed();
    }

    /**
     * One Timer is enough: a second changes nothing and the window says so. With one in the wall no hand sets the slider; without it the
     * slider is a hand's again. What its ring is too small for it does not start, and says what it takes.
     */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void oneTimerIsEnoughAndNoHandSetsTheSliderBesideIt(GameTestHelper helper) {
        Ring ring = new Ring(helper, MIN_STOP);
        ChemicalRecipe faster = pairs(helper).stream().map(RecipeHolder::value).filter(pair -> pair.beam() == 7).findFirst().orElseThrow();
        helper.startSequence()
                .thenExecute(() -> {
                    ring.build();
                    ring.set(1);
                    ring.timer(1);
                })
                .thenExecuteAfter(40, () -> {
                    helper.assertValueEqual(ring.machine().timers(), 1, "the rig: Timers in its wall");
                    helper.assertTrue(!ring.window().canSet() && !ring.window().clickMenuButton(helper.makeMockPlayer(GameType.SURVIVAL), ParticleColliderMenu.speedButton(1)),
                            "a hand sets the slider of a ring with a Timer");
                    helper.assertValueEqual(ring.machine().collidesAt(), 1L, "and it stands where it stood");
                    helper.assertTrue(ring.lines().contains("The Collision Timer sets it"), "the window with a Timer: " + ring.lines());
                    MachineFrameworkTests.assertWindowFits(helper, ring.controller(), "a ring with a Timer");
                    ring.put(faster, 1);
                    ring.ready();
                })
                .thenExecuteAfter(SETTLED, () -> {
                    ring.says(Halt.RING_TOO_SMALL, 7, "a small ring with a Timer and a pair for 7 TeV");
                    helper.assertValueEqual(ring.in(ring.doors().itemIn()), taken(faster, 1), "what lies in its hatch");
                    ring.empty();
                    helper.setBlock(ring.doors().itemOut().above(2), ModBlocks.COLLISION_TIMER.get());
                })
                .thenExecuteAfter(40, () -> {
                    helper.assertValueEqual(ring.machine().timers(), 2, "the rig: Timers in its wall");
                    helper.assertTrue(ring.lines().contains("One Timer is enough"), "the window with two: " + ring.lines());
                    MachineFrameworkTests.assertWindowFits(helper, ring.controller(), "a ring with two Timers");
                    helper.setBlock(ring.doors().itemOut().above(2), ring.machine().shellCasing());
                    helper.setBlock(ring.doors().itemIn().above(1), ring.machine().shellCasing());
                })
                .thenExecuteAfter(40, () -> {
                    helper.assertValueEqual(ring.machine().timers(), 0, "the rig: Timers in its wall");
                    press(helper, ring, 2);
                    helper.assertValueEqual(ring.machine().collidesAt(), 2L, "without a Timer a hand sets it to");
                })
                .thenSucceed();
    }

    /** Sneaking with a Timer in the hand puts it into the wall of a ring where a casing was, and the ring stands on; a chamber refuses it. */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aTimerGoesIntoTheWallOfARingAndOfNoOtherMachine(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> NewMachineTests.build(helper, CORNER, GROWING, MIN_STOP, false))
                .thenExecuteAfter(40, () -> {
                    BlockPos door = MultiblockRigs.PlantHatches.of(CORNER, GROWING, MIN_STOP).itemOut();
                    helper.assertValueEqual(use(helper, door), InteractionResult.FAIL, "a Timer in the wall of a Growth Chamber");
                    helper.assertTrue(helper.getBlockState(door).getBlock() instanceof HatchBlock, "the chamber keeps its hatch");
                    for (BlockPos pos : BlockPos.betweenClosed(CORNER, CORNER.offset(4, 5, 4))) {
                        helper.setBlock(pos, Blocks.AIR);
                    }
                    NewMachineTests.build(helper, CORNER, COLLIDING, MIN_STOP, false);
                })
                .thenExecuteAfter(40, () -> {
                    Ring ring = new Ring(helper, MIN_STOP);
                    BlockPos spot = ring.doors().itemIn().above();
                    Block casing = ring.machine().shellCasing();
                    helper.assertTrue(helper.getBlockState(spot).is(casing), "the rig: a casing above the item hatch");
                    helper.assertTrue(use(helper, spot).consumesAction(), "a Timer goes onto a casing of a ring");
                    helper.assertTrue(helper.getBlockState(spot).is(ModBlocks.COLLISION_TIMER.get()), "the Timer is in the wall");
                })
                .thenExecuteAfter(40, () -> {
                    Ring ring = new Ring(helper, MIN_STOP);
                    helper.assertTrue(ring.machine().isFormed() && ring.machine().timers() == 1, "the ring stands with its Timer");
                })
                .thenSucceed();
    }

    /** A sneaking player with one Timer in the hand, on the front of this block. */
    private static InteractionResult use(GameTestHelper helper, BlockPos at) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setShiftKeyDown(true);
        ItemStack timer = new ItemStack(ModItems.COLLISION_TIMER.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, timer);
        BlockPos there = helper.absolutePos(at);
        InteractionResult result = timer.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(there).add(0, 0, -0.5), Direction.NORTH, there, false)));
        return result;
    }

    // ------------------------------------------------------------------ the card

    /** What the Config Card carries from the largest ring to a small one is kept as it was set: the small one stands at its own far right. */
    @GameTest(template = EMPTY)
    public static void theCardCarriesTheSpeedAndASmallRingStandsAtItsEnd(GameTestHelper helper) {
        helper.setBlock(CORNER, ModBlocks.plant(COLLIDING));
        ParticleColliderBlockEntity ring = NewMachineTests.ring(helper, CORNER);
        long top = ParticleColliderBlockEntity.sliderTop(ring.stop());
        for (long tev : new long[]{1, 2, FULL}) {
            MultiblockRigs.sliderOnACard(ring).write().accept(Long.toString(tev), null);
            helper.assertValueEqual(MultiblockRigs.sliderOnACard(ring).read().get(), Long.toString(tev), "what the card takes off a ring set to " + tev + " TeV");
            helper.assertValueEqual(ring.collidesAt(), Math.min(tev, top), "where the slider of a small ring stands");
        }
        for (String broken : List.of("", "fast", "-3", "99999999999999999999")) {
            MultiblockRigs.sliderOnACard(ring).write().accept(broken, null);
            helper.assertValueEqual(ring.collidesAt(), top, "after a card that says \"" + broken + "\"");
        }
        helper.succeed();
    }
}
