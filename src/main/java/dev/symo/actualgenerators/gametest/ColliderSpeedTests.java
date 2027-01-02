package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.BeamSpeed;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.machine.multiblock.HatchBlock;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Structure;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.menu.ParticleColliderMenu;
import dev.symo.actualgenerators.processing.BeamLight;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.processing.RingLight;
import dev.symo.actualgenerators.recipe.ChemicalRecipe.Outcome;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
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
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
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

        /** A full buffer, and a look for work in this tick. */
        private void ready() {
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

    /** In the order of their names: the game has them in another order with other mods around, and a test that takes the first one would take another. */
    private static List<RecipeHolder<ChemicalRecipe>> recipes(GameTestHelper helper) {
        return helper.getLevel().getRecipeManager().getAllRecipesFor(COLLIDING.type()).stream().sorted(Comparator.comparing(RecipeHolder::id)).toList();
    }

    /** What collides into an item at a speed of its own. */
    private static List<RecipeHolder<ChemicalRecipe>> pairs(GameTestHelper helper) {
        List<RecipeHolder<ChemicalRecipe>> pairs = recipes(helper).stream()
                .filter(holder -> holder.value().outcome() == Outcome.ITEMS && holder.value().beam() > 0).toList();
        helper.assertTrue(pairs.size() >= 4, "the rig: " + pairs.size() + " pairs collide");
        return pairs;
    }

    /** A pair a hatch takes many of: an Elytra lies one to a slot. */
    private static ChemicalRecipe aPairThatStacks(GameTestHelper helper) {
        return pairs(helper).stream().map(RecipeHolder::value)
                .filter(pair -> pair.ingredients().stream().allMatch(part -> part.getItems()[0].getMaxStackSize() == 64)).findFirst().orElseThrow();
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
        ChemicalRecipe ingot = pairs(helper).stream().map(RecipeHolder::value).filter(recipe -> recipe.beam() == 2).findFirst().orElseThrow();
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
                    ring.put(ingot, 2);
                    ring.ready();
                })
                .thenExecuteAfter(SETTLED, () -> {
                    helper.assertValueEqual(ring.machine().lot(), 1, "the rig: a batch is in work");
                    NewMachineTests.load(helper, ring.controller(), tag -> {
                        List.of("CollidesAt", "Tev", "Speed", "Inserted").forEach(tag::remove);
                        // A whole number was enough for the speeds there were.
                        tag.putInt("LotBeam", 2);
                    });
                    helper.assertValueEqual(ring.machine().collidesAt(), 1L, "a ring out of an old save collides at");
                })
                .thenWaitUntil(() -> {
                    NewMachineTests.power(helper, ring.controller());
                    helper.assertValueEqual(ring.in(ring.doors().itemOut()), made(ingot, 1), "what the batch of the old save gives");
                })
                .thenExecuteAfter(SETTLED, () -> {
                    helper.assertValueEqual(ring.machine().lot(), 0, "batches after it");
                    helper.assertValueEqual(ring.in(ring.doors().itemIn()), taken(ingot, 1), "what waits for the right speed");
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
        return times == 0 ? Map.of() : all;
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
     * The more TeV, the more FE a tick: up to the small ring's top beam the tier's, from there as many times that as there are more TeV up to what a real
     * collider has, and then in even steps to twenty million at the far right. What one collision of each kind takes in all follows from it.
     */
    @GameTest(template = EMPTY)
    public static void theFasterTheMoreEnergy(GameTestHelper helper) {
        helper.setBlock(CORNER, ModBlocks.plant(COLLIDING));
        ParticleColliderBlockEntity ring = NewMachineTests.ring(helper, CORNER);
        Map<Long, Integer> told = Map.of(1L, 50_000, 2L, 50_000, 4L, 100_000, 7L, 175_000, 14L, 350_000, FULL, 20_000_000);
        told.forEach((tev, fe) -> helper.assertValueEqual(ring.energyPerOperationTick(tev), fe, "FE a tick at " + tev + " TeV"));
        long[] stops = ParticleColliderBlockEntity.stops(helper.getLevel().getRecipeManager(), FULL);
        for (int step = 1; step < stops.length; step++) {
            int slower = ring.energyPerOperationTick(stops[step - 1]);
            int faster = ring.energyPerOperationTick(stops[step]);
            helper.assertTrue(faster > slower || stops[step] <= 2 && faster == slower, stops[step] + " TeV draws " + faster + " FE a tick, " + stops[step - 1] + " TeV " + slower);
        }
        // Even on paper with both scales in tens: ten times as fast is the same number of times as much, wherever it starts.
        double ten = ring.energyPerOperationTick(1_000) / (double) ring.energyPerOperationTick(100);
        for (long tev = 1_000; tev < FULL / 10; tev *= 10) {
            double here = ring.energyPerOperationTick(tev * 10) / (double) ring.energyPerOperationTick(tev);
            helper.assertTrue(Math.abs(here / ten - 1) < 0.001, "ten times " + tev + " TeV draws " + here + " times as much, ten times 100 " + ten);
        }
        Map<Long, Long> totals = Map.of(1L, 20_000_000L, 2L, 31_250_000L, 7L, 140_000_000L, 14L, 420_000_000L);
        for (RecipeHolder<ChemicalRecipe> holder : recipes(helper)) {
            ChemicalRecipe recipe = holder.value();
            long total = (long) ring.energyPerOperationTick(recipe.beam()) * recipe.ticks();
            long expected = switch (recipe.outcome()) {
                case BLACK_HOLE -> 120_000_000_000L;
                case BREAK_UP -> 1_875_000_000L * recipe.results().getFirst().getCount();
                case ITEMS -> totals.getOrDefault(recipe.beam(), 0L);
            };
            helper.assertValueEqual(total, expected, holder.id() + ": FE for one collision");
            helper.assertTrue(recipe.ticks() >= 10 * ParticleColliderBlockEntity.RIDE_TICKS, holder.id() + ": its particle has " + recipe.ticks() + " ticks to get up to its speed");
        }
        helper.succeed();
    }

    /**
     * One scale: a ring speeds its particle up by the same in every tick, and 0.99 of the speed of light takes 6,000 of them. So every recipe of ours asks for the
     * speed its own ticks make, and the slider shows a faster one with each of its stops. Read backwards it is the same scale.
     */
    @GameTest(template = EMPTY)
    public static void everyRecipeAsksForTheSpeedItsTicksMake(GameTestHelper helper) {
        for (RecipeHolder<ChemicalRecipe> holder : recipes(helper)) {
            double speed = BeamSpeed.ofLight(holder.value().beam());
            helper.assertTrue(Math.abs(speed - 0.99 * holder.value().ticks() / 6000) < 1.0E-9, holder.id() + " takes " + holder.value().ticks() + " ticks and asks for " + speed
                    + " of the speed of light");
        }
        int before = 0;
        for (long tev : ParticleColliderBlockEntity.stops(helper.getLevel().getRecipeManager(), FULL)) {
            int shown = BeamSpeed.reading(BeamSpeed.ofLight(tev));
            helper.assertTrue(shown > before && shown <= 990, "the slider shows " + shown + " thousandths of the speed of light at " + tev + " TeV, and " + before + " a stop below");
            before = shown;
        }
        for (double tev = 0.01; tev < FULL; tev *= 1.37) {
            double back = BeamSpeed.tevAt(BeamSpeed.ofLight(tev));
            helper.assertTrue(Math.abs(back / tev - 1) < 1.0E-6, tev + " TeV are " + back + " once they are read back from a speed");
        }
        helper.assertTrue(BeamSpeed.ofLight(0) == 0 && BeamSpeed.tevAt(0) == 0 && BeamSpeed.ofLight(Long.MAX_VALUE) == 0.99, "the ends of the scale: " + BeamSpeed.ofLight(Long.MAX_VALUE));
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

    // ------------------------------------------------------------------ one batch, tick by tick

    /** What a ring shows after a paid tick of a batch, and how long the batch is at the speed it runs then. */
    private record Seen(BeamSpeed particle, int duration) {
    }

    /** One batch that was driven to its end: what was shown after each tick but the last, and the FE of all of them. */
    private record Batch(List<Seen> seen, long fe) {
        private int ticks() {
            return seen.size() + 1;
        }
    }

    /** Drives the batch for what lies in the hatch in one tick of the game, every tick of it paid. */
    private static Batch drive(GameTestHelper helper, ParticleColliderBlockEntity ring, String what) {
        List<Seen> seen = new ArrayList<>();
        long fe = 0;
        do {
            long full = ring.energyStorage().capacity();
            ring.energyStorage().setEnergy(full);
            ring.wake();
            ring.serverTick(helper.getLevel(), ring.getBlockPos(), ring.getBlockState());
            fe += full - ring.energyStorage().stored();
            if (ring.lot() > 0) {
                seen.add(new Seen(ring.particle(), ring.duration()));
            }
            helper.assertTrue(fe > 0 && seen.size() < 7_000, what + " does not run: " + ring.halt() + " after " + seen.size() + " ticks");
        } while (ring.lot() > 0);
        return new Batch(seen, fe);
    }

    /**
     * Every recipe in every ring that is fast enough for it, bare, with all the speed upgrades and with all the overclocks, five times from a
     * cold ring on. The other particle is let in and they collide in the tick this one has the speed the recipe asks for, which is the last of the batch. What is
     * shown is less in every tick before that, falls in none and stands still for no more than a thirtieth of the batch. The first batch takes as many
     * ticks and as much FE as the fifth and as one in any other ring, and bare that is what its page says.
     */
    @GameTest(template = RING, timeoutTicks = 4000)
    public static void theyCollideInTheTickTheParticleHasItsSpeed(GameTestHelper helper) {
        GameTestSequence sequence = helper.startSequence();
        int[] rides = new int[2];
        Map<String, Batch> elsewhere = new HashMap<>();
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            Ring ring = new Ring(helper, stop);
            sequence.thenExecute(() -> {
                ring.build();
                helper.getLevel().setBlockEntity(new Recorder(helper.absolutePos(ring.controller()), helper.getBlockState(ring.controller())));
            }).thenExecuteAfter(40, () -> helper.assertTrue(ring.machine().isFormed(), "the rig: ring " + ring.stop() + " stands"));
            for (RecipeHolder<ChemicalRecipe> holder : recipes(helper)) {
                if (holder.value().beam() > ParticleColliderBlockEntity.sliderTop(stop)) {
                    continue;
                }
                for (UpgradeType fitted : new UpgradeType[]{null, UpgradeType.SPEED, UpgradeType.OVERCLOCK}) {
                    sequence.thenExecuteAfter(1, () -> {
                        rides[0] += rides(helper, ring, holder, fitted, elsewhere);
                        rides[1]++;
                    });
                }
            }
            sequence.thenExecute(() -> {
                Structure box = Objects.requireNonNull(ring.machine().structure());
                BlockPos.betweenClosed(box.min(), box.max()).forEach(pos -> helper.getLevel().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
            });
        }
        sequence.thenExecute(() -> helper.assertTrue(rides[1] >= 3 * (2 + 4 + 10) && rides[0] >= 4 * rides[1],
                "batches driven: " + rides[0] + " in " + rides[1] + " settings")).thenSucceed();
    }

    /**
     * The longest batch there is, in the ring that makes it: from one twentieth of it to the next the number, the gauge, the hum's pitch and the light are
     * further up, to the last, and the gauge is not full before the collision.
     */
    @GameTest(template = RING, timeoutTicks = 200)
    public static void theLongestBatchIsSeenAndHeardClimbingToItsLastTick(GameTestHelper helper) {
        Ring ring = new Ring(helper, MAX_STOP);
        helper.startSequence()
                .thenExecute(() -> {
                    ring.build();
                    helper.getLevel().setBlockEntity(new Recorder(helper.absolutePos(ring.controller()), helper.getBlockState(ring.controller())));
                })
                .thenExecuteAfter(40, () -> {
                    ChemicalRecipe recipe = recipes(helper).stream().map(RecipeHolder::value).filter(one -> !one.ingredients().isEmpty()).max(Comparator.comparingInt(ChemicalRecipe::ticks)).orElseThrow();
                    ParticleColliderBlockEntity machine = ring.machine();
                    ring.set(recipe.beam());
                    ring.put(recipe, 1);
                    int twentieth = recipe.ticks() / 20;
                    helper.assertTrue(twentieth > 2 * WorkSound.STRIKE_TICKS, "the rig: a batch of " + recipe.ticks() + " ticks is long");
                    double[] before = new double[4];
                    for (int tick = 1; tick < recipe.ticks(); tick++) {
                        machine.energyStorage().setEnergy(machine.energyStorage().capacity());
                        machine.wake();
                        machine.serverTick(helper.getLevel(), machine.getBlockPos(), machine.getBlockState());
                        BeamSpeed shown = machine.particle();
                        String when = "tick " + tick + " of " + recipe.ticks() + ": " + shown;
                        helper.assertTrue(machine.lot() == 1, when + ", and it is not over yet");
                        helper.assertTrue(shown.way() < BeamSpeed.FULL && shown.now() < shown.insertion(), when + ": its gauge is full before they collide");
                        if (tick % twentieth == 0 || tick == recipe.ticks() - 1) {
                            double speed = shown.now() / (double) BeamSpeed.LIGHT;
                            double[] now = {shown.now(), shown.way(), machine.workSound().pitch(), BeamLight.rounds(speed, RingLight.of(MAX_STOP).round())};
                            String[] what = {"the number", "the gauge", "the hum's pitch", "the light"};
                            for (int which = 0; which < now.length; which++) {
                                helper.assertTrue(now[which] > before[which], when + ": " + what[which] + " stands at " + now[which] + " since a twentieth of it");
                            }
                            before = now;
                        }
                    }
                })
                .thenSucceed();
    }

    /** Five batches one after the other, and how many of them were rides of their own. */
    private static int rides(GameTestHelper helper, Ring ring, RecipeHolder<ChemicalRecipe> holder, @Nullable UpgradeType fitted, Map<String, Batch> elsewhere) {
        ChemicalRecipe recipe = holder.value();
        // What breaks up has no pair of its own: any other one's.
        ChemicalRecipe pair = recipe.ingredients().isEmpty() ? pairs(helper).getFirst().value() : recipe;
        ParticleColliderBlockEntity machine = ring.machine();
        String what = holder.id().getPath() + " in ring " + ring.stop() + " with " + (fitted == null ? "no upgrade" : fitted);
        for (UpgradeType type : UpgradeType.values()) {
            machine.upgradeInventory().setStackInSlot(type.ordinal(), type == fitted
                    ? new ItemStack((type == UpgradeType.SPEED ? ModItems.SPEED_UPGRADE : ModItems.OVERCLOCK_UPGRADE).get(), machine.maxUpgrades(type)) : ItemStack.EMPTY);
        }
        NewMachineTests.load(helper, ring.controller(), tag -> {
            tag.putDouble("Tev", 0);
            tag.putLong("DrivenAt", 0);
        });
        ring.set(recipe.beam());
        helper.assertTrue(machine.particle().now() == 0 && machine.collidesAt() == recipe.beam(), "the rig: a cold ring set to " + recipe.beam());
        int asked = BeamSpeed.reading(BeamSpeed.ofLight(recipe.beam()));
        Batch first = null;
        for (int turn = 1; turn <= 5; turn++) {
            ring.empty();
            ring.put(pair, 1);
            String which = what + ", batch " + turn;
            Batch batch = drive(helper, machine, which);
            int lasts = batch.seen().getLast().duration();
            helper.assertTrue(lasts >= ParticleColliderBlockEntity.RIDE_TICKS, which + " is too short for a climb of its own, " + lasts + " ticks");
            helper.assertTrue(fitted == UpgradeType.OVERCLOCK || batch.ticks() == lasts, which + " takes " + batch.ticks() + " ticks and says " + lasts);
            int before = 0;
            int way = 0;
            int longest = Math.max(1, batch.ticks() / 30);
            int speedStood = 0;
            int gaugeStood = 0;
            for (int tick = 1; tick < batch.ticks(); tick++) {
                BeamSpeed shown = batch.seen().get(tick - 1).particle();
                String when = which + " of " + batch.ticks() + " ticks, tick " + tick + ": " + shown;
                helper.assertTrue(shown.now() >= before && shown.way() >= way, when + " is less than before, " + before + " and " + way);
                helper.assertTrue(shown.now() < asked && shown.way() < BeamSpeed.FULL, when + " has the speed it is asked for before they collide");
                helper.assertValueEqual(shown.insertion(), asked, when + ": the speed it waits for");
                speedStood = shown.now() == before ? speedStood + 1 : 0;
                gaugeStood = shown.way() == way ? gaugeStood + 1 : 0;
                helper.assertTrue(Math.max(speedStood, gaugeStood) <= longest, when + " stands still for " + Math.max(speedStood, gaugeStood)
                        + " ticks of a batch that is climbing, and no more than " + longest + " are little");
                before = shown.now();
                way = shown.way();
            }
            helper.assertValueEqual(machine.particle().now(), asked, which + ": how fast the particle is that collided");
            if (fitted == null) {
                helper.assertValueEqual(batch.ticks(), recipe.ticks(), which + ": ticks, as many as its page says");
                double price = (double) ring.machine().energyPerOperationTick(recipe.beam()) * recipe.ticks();
                helper.assertTrue(Math.abs(batch.fe() / price - 1) < 0.01, which + " takes " + batch.fe() + " FE, its page says " + price);
            }
            if (first == null) {
                first = batch;
                Batch other = fitted == UpgradeType.OVERCLOCK ? null : elsewhere.putIfAbsent(holder.id() + " " + fitted, batch);
                helper.assertTrue(other == null || other.ticks() == batch.ticks() && other.fe() == batch.fe(), which + " takes " + batch.ticks() + " ticks and " + batch.fe()
                        + " FE, and in a smaller ring " + other);
            } else if (fitted != UpgradeType.OVERCLOCK) {
                helper.assertValueEqual(batch.ticks(), first.ticks(), which + ": ticks, as many as the first from a cold ring");
                helper.assertValueEqual(batch.fe(), first.fe(), which + ": FE, as much as the first from a cold ring");
            }
        }
        ring.empty();
        return 5;
    }

    // ------------------------------------------------------------------ the far right

    /**
     * Every pair of a recipe that asks for less, at the far right: both are used up and a stack of Quark Glue comes out of each pair, in as many ticks as the
     * way to a black hole takes, at twenty million FE a tick, and all of that comes in through one plain energy hatch. The window says so before the start.
     */
    @GameTest(template = RING, timeoutTicks = 2400)
    public static void everyOtherPairBreaksUpIntoAStackOfGlueAtFullSpeed(GameTestHelper helper) {
        Ring ring = new Ring(helper, MAX_STOP);
        int together = 3;
        int counted = 40;
        int ticks = only(helper, Outcome.BREAK_UP).ticks();
        helper.assertValueEqual(ticks, only(helper, Outcome.BLACK_HOLE).ticks(), "ticks a pair takes to break up, as long as one that makes a black hole");
        GameTestSequence sequence = helper.startSequence().thenExecute(ring::build);
        int[] paid = new int[1];
        for (RecipeHolder<ChemicalRecipe> holder : pairs(helper)) {
            sequence.thenExecuteAfter(SETTLED, () -> {
                        paid[0] = 0;
                        ring.set(FULL);
                        helper.assertValueEqual(ring.machine().collidesAt(), FULL, "the rig: it is set to the far right");
                        helper.assertTrue(ring.lines().contains("Makes: Quark Glue") && ring.lines().contains("So fast they break up"),
                                "what the window says before anything lies in the hatch: " + ring.lines());
                        ring.put(holder.value(), together);
                        ring.ready();
                    })
                    .thenExecuteAfter(1, () -> {
                        helper.assertValueEqual(ring.machine().lot(), together, holder.id() + ": pairs at once");
                        // For a while what it has is what its one hatch lets in, a tick's worth at a time.
                        ring.machine().energyStorage().setEnergy(0);
                    })
                    .thenExecuteFor(counted, () -> {
                        var power = Objects.requireNonNull(EnergyBalanceTests.at(helper, ring.doors().power(), HatchBlockEntity.class).energyForSide(Direction.NORTH));
                        power.receiveEnergy(Integer.MAX_VALUE, false);
                        paid[0] += -ring.machine().displayedEnergyRate() == together * 20_000_000 ? 1 : 0;
                    })
                    .thenExecute(() -> {
                        helper.assertTrue(paid[0] >= counted - 2, holder.id() + ": in " + paid[0] + " of " + counted + " ticks it drew the FE of " + together + " at once");
                        Batch rest = drive(helper, ring.machine(), holder.id().toString());
                        helper.assertTrue(Math.abs(rest.ticks() + counted - ticks) <= 4, holder.id() + ": after " + counted + " ticks it took " + rest.ticks() + " more");
                        helper.assertValueEqual(ring.in(ring.doors().itemOut()), Map.of(ModItems.QUARK_GLUE.get(), together * 64), holder.id() + ": what comes out");
                        helper.assertValueEqual(ring.in(ring.doors().itemIn()), Map.of(), holder.id() + ": what is left of them");
                        ring.empty();
                    });
        }
        sequence.thenSucceed();
    }

    /**
     * One pair gives a whole stack of glue, so a batch is as many pairs as an empty output hatch of its grade has room for, and with a plain one that is at least
     * one. Every pair costs the same, and all of it comes out. In a hatch with room for less than a stack nothing is begun or used up and the status says so;
     * with room for one again, one goes.
     */
    @GameTest(template = RING, timeoutTicks = 1200)
    public static void aBatchOfGlueIsAsManyPairsAsItsHatchHasRoomFor(GameTestHelper helper) {
        Ring ring = new Ring(helper, MAX_STOP);
        ChemicalRecipe glue = only(helper, Outcome.BREAK_UP);
        ChemicalRecipe pair = aPairThatStacks(helper);
        int stack = glue.results().getFirst().getCount();
        double each = 20_000_000.0 * glue.ticks();
        int[] smaller = new int[1];
        GameTestSequence sequence = helper.startSequence().thenExecute(ring::build);
        for (MachineTier grade : MachineTier.values()) {
            sequence.thenExecute(() -> {
                BlockPos door = ring.doors().itemOut();
                helper.setBlock(door, ModBlocks.hatch(HatchKind.ITEM, HatchDirection.OUTPUT, grade).get().withPropertiesOf(helper.getBlockState(door)));
            }).thenIdle(SETTLED);
            for (boolean fitted : new boolean[]{false, true}) {
                sequence.thenExecuteAfter(1, () -> {
                    ParticleColliderBlockEntity machine = ring.machine();
                    helper.assertTrue(machine.isFormed(), "the rig: the ring stands with a hatch of grade " + grade);
                    ring.empty();
                    ring.set(FULL);
                    machine.upgradeInventory().setStackInSlot(UpgradeType.STACK.ordinal(),
                            fitted ? new ItemStack(ModItems.STACK_UPGRADE.get(), machine.maxUpgrades(UpgradeType.STACK)) : ItemStack.EMPTY);
                    int most = machine.mostOf(Outcome.ITEMS, FULL);
                    IItemHandler out = ring.slots(ring.doors().itemOut());
                    int room = 0;
                    for (int slot = 0; slot < out.getSlots(); slot++) {
                        room += out.getSlotLimit(slot);
                    }
                    int goes = Math.min(most, room / stack);
                    String what = goes + " of " + most + " pairs into a hatch of grade " + grade + " with room for " + room;
                    helper.assertTrue(most >= 9 && goes >= 1, "the rig: " + what);
                    ring.put(pair, most);
                    Batch batch = drive(helper, machine, what);
                    helper.assertValueEqual(ring.in(ring.doors().itemOut()), Map.of(ModItems.QUARK_GLUE.get(), goes * stack), what + ": what comes out");
                    helper.assertValueEqual(ring.in(ring.doors().itemIn()), taken(pair, most - goes), what + ": what is left");
                    helper.assertTrue(Math.abs(batch.fe() / (goes * each) - 1) < 0.001, what + ": " + batch.fe() + " FE, one pair is " + each);
                    ActualGenerators.LOGGER.info("[glue] {}", what);
                    if (goes < most && room - goes * stack < stack) {
                        smaller[0]++;
                        tick(helper, machine);
                        helper.assertTrue(machine.lot() == 0 && machine.halt() == Halt.NO_ROOM, what + ", full: " + machine.lot() + " pairs in the ring, it says " + machine.halt());
                        helper.assertValueEqual(ring.in(ring.doors().itemIn()), taken(pair, most - goes), what + ", full: what is left");
                        for (int slot = 0, left = stack; slot < out.getSlots() && left > 0; slot++) {
                            left -= out.extractItem(slot, left, false).getCount();
                        }
                        drive(helper, machine, what + ", with room for one more");
                        helper.assertValueEqual(ring.in(ring.doors().itemIn()), taken(pair, most - goes - 1), what + ", with room for one more: what is left");
                    }
                    // Or the ring goes on with what is left while the next hatch is put in.
                    ring.empty();
                });
            }
        }
        sequence.thenExecute(() -> helper.assertTrue(smaller[0] > 0, "the rig: no hatch was too small for a batch")).thenSucceed();
    }

    private static void tick(GameTestHelper helper, ParticleColliderBlockEntity ring) {
        ring.energyStorage().setEnergy(ring.energyStorage().capacity());
        ring.wake();
        ring.serverTick(helper.getLevel(), ring.getBlockPos(), ring.getBlockState());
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

        /** What it would hand out if it were broken now, asked of another one with the same save. */
        private Map<Item, Integer> givesBack() {
            Recorder same = new Recorder(getBlockPos(), getBlockState());
            same.setLevel(level);
            same.loadWithComponents(saveWithoutMetadata(level.registryAccess()), level.registryAccess());
            Map<Item, Integer> all = new HashMap<>();
            same.takeContents(stack -> all.merge(stack.getItem(), stack.getCount(), Integer::sum));
            return all;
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
                    NewMachineTests.power(helper, ring.controller());
                })
                .thenExecuteAfter(SETTLED, () -> {
                    helper.assertValueEqual(-machine[0].displayedEnergyRate(), 20_000_000, "FE a tick");
                    MachineFrameworkTests.assertWindowFits(helper, ring.controller(), "a ring on its way to a black hole");
                    // All but the last of its ticks.
                    int nearly = (int) (ParticleColliderBlockEntity.WHOLE_OPERATION * 0.999);
                    NewMachineTests.load(helper, ring.controller(), tag -> tag.putInt("Progress", nearly));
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

    /**
     * One may open when the batch starts and none any more when it ends, for the one a second ring has opened meanwhile: the ring asks again. It
     * waits with the same words, draws nothing, keeps the two blocks as what it took, out of a save as well, and gives them back when its
     * controller is broken; once one may open there is one, and they are used up.
     */
    @GameTest(template = RING, timeoutTicks = 400)
    public static void aFinishedBatchWaitsWithItsTwoBlocksUntilABlackHoleMayOpen(GameTestHelper helper) {
        Ring ring = new Ring(helper, MAX_STOP);
        ChemicalRecipe recipe = only(helper, Outcome.BLACK_HOLE);
        Recorder[] machine = new Recorder[1];
        helper.startSequence()
                .thenExecute(() -> {
                    ring.build();
                    machine[0] = new Recorder(helper.absolutePos(ring.controller()), helper.getBlockState(ring.controller()));
                    helper.getLevel().setBlockEntity(machine[0]);
                })
                .thenExecuteAfter(40, () -> {
                    ring.set(FULL);
                    ring.put(recipe, 1);
                    ring.ready();
                })
                .thenExecuteAfter(SETTLED, () -> {
                    helper.assertValueEqual(machine[0].lot(), 1, "the rig: it is at work on one");
                    machine[0].refusal = Component.literal("There is one near");
                    NewMachineTests.load(helper, ring.controller(), tag -> tag.putInt("Progress", ParticleColliderBlockEntity.WHOLE_OPERATION - 1));
                    ring.ready();
                })
                .thenExecuteFor(20, () -> NewMachineTests.power(helper, ring.controller()))
                .thenExecuteAfter(1, () -> {
                    // As it comes out of a save, and a good while later.
                    NewMachineTests.load(helper, ring.controller(), tag -> {
                    });
                    machine[0].wake();
                })
                .thenExecuteAfter(20, () -> {
                    helper.assertValueEqual(machine[0].opened.size(), 0, "black holes beside another one");
                    helper.assertValueEqual(machine[0].lot(), 1, "batches that wait");
                    helper.assertValueEqual(machine[0].displayedEnergyRate(), 0, "FE a tick while it waits");
                    ring.says(Halt.NO_BLACK_HOLE, 0, "a batch that is through where no hole may open");
                    helper.assertValueEqual(ring.window().haltHelp(Halt.NO_BLACK_HOLE).getString(), "There is one near", "the help of that status");
                    helper.assertValueEqual(machine[0].givesBack(), taken(recipe, 1), "what the controller gives back while it waits");
                    machine[0].refusal = null;
                    machine[0].wake();
                })
                .thenExecuteAfter(SETTLED + 20, () -> {
                    helper.assertValueEqual(machine[0].opened.size(), 1, "black holes once one may open");
                    helper.assertValueEqual(machine[0].lot(), 0, "batches after it");
                    helper.assertValueEqual(machine[0].givesBack(), Map.of(), "what the controller gives back after it");
                })
                .thenSucceed();
    }

    /**
     * What an ingredient leaves, as the bucket of a pack's recipe, waits for room like any product once the batch is through, and comes back with the
     * controller that is broken meanwhile; the hole opens once it is out.
     */
    @GameTest(template = RING, timeoutTicks = 300)
    public static void whatABlackHolesBatchLeavesIsNotLost(GameTestHelper helper) {
        Ring ring = new Ring(helper, MAX_STOP);
        ChemicalRecipe recipe = only(helper, Outcome.BLACK_HOLE);
        Recorder[] machine = new Recorder[1];
        helper.startSequence()
                .thenExecute(() -> {
                    ring.build();
                    machine[0] = new Recorder(helper.absolutePos(ring.controller()), helper.getBlockState(ring.controller()));
                    helper.getLevel().setBlockEntity(machine[0]);
                })
                .thenExecuteAfter(40, () -> {
                    ring.set(FULL);
                    ring.put(recipe, 1);
                    ring.ready();
                })
                .thenExecuteAfter(SETTLED, () -> {
                    helper.assertValueEqual(machine[0].lot(), 1, "the rig: it is at work on one");
                    IItemHandlerModifiable out = (IItemHandlerModifiable) ring.slots(ring.doors().itemOut());
                    for (int slot = 0; slot < out.getSlots(); slot++) {
                        out.setStackInSlot(slot, new ItemStack(Items.COBBLESTONE, 64));
                    }
                    NewMachineTests.load(helper, ring.controller(), tag -> {
                        tag.putInt("Progress", ParticleColliderBlockEntity.WHOLE_OPERATION - 1);
                        tag.put("Charge", OversizedStacks.writeAll(List.of(new ItemStack(Items.MILK_BUCKET)), helper.getLevel().registryAccess()));
                    });
                    tick(helper, machine[0]);
                    helper.assertTrue(machine[0].lot() == 1 && machine[0].halt() == Halt.NO_ROOM, "the rig: a batch of " + machine[0].lot() + " says " + machine[0].halt());
                    helper.assertValueEqual(machine[0].opened.size(), 0, "black holes before the batch is out");
                    helper.assertValueEqual(machine[0].givesBack(), Map.of(Items.BUCKET, 1), "what the controller gives back while the bucket waits for room");
                    ring.empty();
                    tick(helper, machine[0]);
                    helper.assertValueEqual(ring.in(ring.doors().itemOut()), Map.of(Items.BUCKET, 1), "what comes out");
                    helper.assertValueEqual(machine[0].opened.size(), 1, "black holes once it is out");
                })
                .thenSucceed();
    }

    /**
     * Two rings near each other: while one is at work on a black hole the other does not start its own, uses nothing up and says which ring it
     * waits for; it starts once that one is done. Anything else it goes on making.
     */
    @GameTest(template = RING, timeoutTicks = 400, batch = "two_rings_and_one_hole")
    public static void oneOfTwoRingsNearEachOtherMakesABlackHole(GameTestHelper helper) {
        Ring ring = new Ring(helper, MAX_STOP);
        ChemicalRecipe recipe = only(helper, Outcome.BLACK_HOLE);
        // In the yard of the large ring: a small one, whose save says that it is at work on a hole, straight behind the other's controller.
        BlockPos yard = CORNER.offset(8, 0, 9);
        BlockPos other = MultiblockRigs.plantController(yard, COLLIDING, MIN_STOP);
        helper.startSequence()
                .thenExecute(() -> {
                    ring.build();
                    NewMachineTests.build(helper, yard, COLLIDING, MIN_STOP, false);
                    for (BlockPos at : List.of(ring.controller(), other)) {
                        helper.getLevel().setBlockEntity(new Recorder(helper.absolutePos(at), helper.getBlockState(at)));
                    }
                })
                .thenExecuteAfter(40, () -> {
                    helper.assertTrue(ring.machine().isFormed() && NewMachineTests.ring(helper, other).isFormed(), "the rig: both stand");
                    NewMachineTests.load(helper, other, tag -> {
                        tag.putInt("Lot", 1);
                        tag.putInt("LotTicks", recipe.ticks());
                        tag.putLong("LotBeam", FULL);
                        tag.putBoolean("OpensAHole", true);
                    });
                    ring.set(FULL);
                    ring.put(recipe, 1);
                    ring.ready();
                })
                .thenExecuteAfter(20, () -> {
                    helper.assertValueEqual(ring.machine().lot(), 0, "batches of the ring beside it");
                    helper.assertValueEqual(ring.in(ring.doors().itemIn()), taken(recipe, 1), "what lies in its hatch");
                    ring.says(Halt.NO_BLACK_HOLE, 0, "a ring beside one that makes a black hole");
                    BlockPos there = helper.absolutePos(other);
                    helper.assertValueEqual(NewMachineTests.english(ring.window().haltHelp(Halt.NO_BLACK_HOLE)),
                            "The ring at " + there.getX() + " " + there.getY() + " " + there.getZ() + " is already making one.", "the help of that status");
                    // No hole opens this far from another one, and so none is begun there either: the ring would stand at the end with all of it paid.
                    int between = other.getZ() - ring.controller().getZ();
                    helper.assertValueEqual(ring.controller().distSqr(other), (double) between * between, "the rig: they lie in one line");
                    try {
                        ServerConfig.HOLE_APART.set(between);
                        tick(helper, ring.machine());
                        helper.assertValueEqual(ring.machine().lot(), 0, "batches of a ring as far from the other as no second hole may be");
                    } finally {
                        ServerConfig.HOLE_APART.set(ServerConfig.HOLE_APART.getDefault());
                    }
                    NewMachineTests.load(helper, other, tag -> {
                        tag.putInt("Lot", 0);
                        tag.putBoolean("OpensAHole", false);
                    });
                    ring.ready();
                })
                .thenExecuteAfter(20, () -> helper.assertValueEqual(ring.machine().lot(), 1, "batches once the other is done"))
                .thenSucceed();
    }

    /**
     * A ring out of a save from before one knew who placed it opens its hole for nobody, and nobody may build in a claim: whoever moves its slider
     * is who placed it from then on, and with a Collision Timer whoever opens its window. Who has placed it stays that, and a spectator is nobody.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aRingOfNobodysIsWhosesSetsIt(GameTestHelper helper) {
        Ring ring = new Ring(helper, MIN_STOP);
        Player first = helper.makeMockPlayer(GameType.SURVIVAL);
        Player second = helper.makeMockPlayer(GameType.SURVIVAL);
        second.setUUID(UUID.randomUUID());
        Player ghost = helper.makeMockPlayer(GameType.SPECTATOR);
        ghost.setUUID(UUID.randomUUID());
        Runnable forgotten = () -> NewMachineTests.load(helper, ring.controller(), tag -> tag.remove("Placer"));
        helper.startSequence()
                .thenExecute(ring::build)
                .thenExecuteAfter(40, () -> {
                    forgotten.run();
                    ring.machine().createMenu(1, first.getInventory(), first);
                    helper.assertTrue(placer(helper, ring) == null, "a window that is only opened makes nobody the one who placed the ring");
                    turn(ring, ghost, 0);
                    helper.assertTrue(placer(helper, ring) == null, "a spectator is nobody a ring is placed by");
                    turn(ring, first, 1);
                    helper.assertValueEqual(placer(helper, ring), first.getUUID(), "who moved the slider of a ring of nobody's");
                    turn(ring, second, 0);
                    helper.assertValueEqual(placer(helper, ring), first.getUUID(), "whose it stays when another one moves the slider");
                    ring.timer(1);
                })
                .thenExecuteAfter(40, () -> {
                    helper.assertValueEqual(ring.machine().timers(), 1, "the rig: Timers in its wall");
                    forgotten.run();
                    ring.machine().createMenu(1, ghost.getInventory(), ghost);
                    helper.assertTrue(placer(helper, ring) == null, "a spectator who opens the window of a ring with a Timer is nobody");
                    ring.machine().createMenu(1, second.getInventory(), second);
                    helper.assertValueEqual(placer(helper, ring), second.getUUID(), "who opened the window of a ring with a Timer and of nobody's");
                })
                .thenSucceed();
    }

    private static void turn(Ring ring, Player player, int step) {
        ((ParticleColliderMenu) Objects.requireNonNull(ring.machine().createMenu(1, player.getInventory(), player)))
                .clickMenuButton(player, ParticleColliderMenu.speedButton(step));
    }

    private static @Nullable UUID placer(GameTestHelper helper, Ring ring) {
        CompoundTag saved = ring.machine().saveWithoutMetadata(helper.getLevel().registryAccess());
        return saved.hasUUID("Placer") ? saved.getUUID("Placer") : null;
    }

    /**
     * The same recipe manager with other recipes in it, as a client has after {@code /reload}: the slider has the stops of those, since the number beside
     * a knob that is dragged is read from them.
     */
    @GameTest(template = EMPTY)
    public static void theSliderHasTheStopsOfTheRecipesThereAreNow(GameTestHelper helper) {
        helper.setBlock(CORNER, ModBlocks.plant(COLLIDING));
        ParticleColliderBlockEntity ring = NewMachineTests.ring(helper, CORNER);
        // No ring stands, so it is the one its window is set to: one that goes up to 7 TeV, where 6 is no stop of its own.
        ring.setPreviewSize(MultiblockControllerBlockEntity.Extent.WIDTH, 2);
        RecipeManager manager = helper.getLevel().getRecipeManager();
        List<RecipeHolder<?>> shipped = List.copyOf(manager.getRecipes());
        List<RecipeHolder<?>> without = shipped.stream().filter(holder -> !(holder.value() instanceof ChemicalRecipe recipe) || recipe.kind() != COLLIDING)
                .collect(Collectors.toCollection(ArrayList::new));
        without.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath("pack", "odd"), new ChemicalRecipe(COLLIDING,
                pairs(helper).getFirst().value().ingredients(), List.of(), List.of(new ItemStack(Items.STICK)), List.of(), 20, 6, null, Outcome.ITEMS)));
        helper.assertValueEqual(stopsOf(ring), List.of(1L, 2L, 3L, 4L, 5L, 7L), "the stops of a ring up to 7 TeV");
        try {
            manager.replaceRecipes(without);
            helper.assertValueEqual(stopsOf(ring), List.of(1L, 2L, 3L, 4L, 5L, 6L, 7L), "its stops once a recipe at 6 TeV is there");
        } finally {
            manager.replaceRecipes(shipped);
        }
        helper.assertValueEqual(stopsOf(ring), List.of(1L, 2L, 3L, 4L, 5L, 7L), "and with the old recipes back");
        helper.succeed();
    }

    private static List<Long> stopsOf(ParticleColliderBlockEntity ring) {
        return LongStream.of(ring.stops()).boxed().toList();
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
        // Every copy wants a bar of Darmstadtium, and that is made here as well: each has enough of its own.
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
