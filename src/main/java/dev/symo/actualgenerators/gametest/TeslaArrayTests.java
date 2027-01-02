package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.generator.TeslaArrayBlockEntity.SeedMode;
import dev.symo.actualgenerators.generator.TeslaArrayBlockEntity;
import dev.symo.actualgenerators.generator.TeslaShape;
import dev.symo.actualgenerators.item.gear.GearPower;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.menu.TeslaArrayMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.IntSummaryStatistics;
import java.util.List;

/**
 * The Tesla Array: the field of towers, what the sky over it is worth, and the cloud seeding.
 *
 * <p>What matters: a decked hexagon with a rod standing on it is an array, and anything missing
 * is not; a rod with something over it stops counting; the rating climbs with height, so an array
 * on the world floor is worth nothing at all; the buffer follows the coil count;
 * and a seeding spends the tank and the buffer, puts a storm over the field and then holds the
 * array off for the cooldown.
 *
 * <p>These tests ask for {@code skyAccess}: the gametest box is otherwise roofed with barriers,
 * and a roofed array is one that makes nothing, which is the point of the roofed test below.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class TeslaArrayTests {
    private static final String ARENA = "arena";
    /** Room for the floor of a size 3 array, which is twenty-three blocks wide; its rods stand out of the top. */
    private static final String FIELD = "field";
    /** The middle of the field template's floor; an array is laid out round it. */
    private static final BlockPos CENTRE = new BlockPos(12, 1, 12);

    /** Matches the config defaults. */
    private static final long CAPACITY_PER_COIL = 400_000L;
    private static final int SEED_WATER = 64_000;
    private static final long SEED_ENERGY = 10_000_000L;
    private static final double RAIN_FACTOR = 2.0;
    private static final double STORM_FACTOR = 20.0;
    private static final int SEED_SIZE = 3;

    private TeslaArrayTests() {
    }

    private static TeslaArrayBlockEntity array(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof TeslaArrayBlockEntity array) {
            return array;
        }
        throw new GameTestAssertException("no tesla array at " + pos);
    }

    /**
     * The world's weather pays only where the sky has weather, in every dimension the server
     * has: the Nether's and the End's level data is the overworld's, and an array in the Nether
     * was paid the storm rate whenever the overworld stormed. Its own seeded cell pays anywhere.
     */
    @GameTest(template = ARENA)
    public static void theWorldsWeatherPaysOnlyWhereTheSkyHasWeather(GameTestHelper helper) {
        double storm = TeslaArrayBlockEntity.weatherFactor(true, true, false, false);
        helper.assertTrue(storm > 1.0, "a storm pays more than a clear sky");
        int walked = 0;
        for (ServerLevel level : helper.getLevel().getServer().getAllLevels()) {
            boolean sky = level.dimensionType().hasSkyLight();
            double natural = TeslaArrayBlockEntity.weatherFactor(false, sky, true, true);
            String name = level.dimension().location().toString();
            if (level.dimension() == net.minecraft.world.level.Level.OVERWORLD) {
                helper.assertValueEqual(natural, storm, name + ": the overworld's storm pays");
            }
            if (level.dimension() == net.minecraft.world.level.Level.NETHER
                    || level.dimension() == net.minecraft.world.level.Level.END) {
                helper.assertValueEqual(natural, 1.0, name + ": the overworld's storm pays nothing here");
            }
            helper.assertValueEqual(TeslaArrayBlockEntity.weatherFactor(true, sky, false, false), storm,
                    name + ": the array's own cell pays wherever it stands");
            walked++;
        }
        helper.assertTrue(walked >= 3, "the overworld, the Nether and the End were walked, not " + walked);
        helper.succeed();
    }

    /**
     * The shape the one slider draws, with no world involved: every stop is its own width, so a
     * formed array can be told which stop it is from its floor alone, and a rod is a winding round
     * a core rather than a solid post.
     */
    @GameTest(template = ARENA)
    public static void oneSliderDrawsFiveShapesAndEveryOneIsItsOwnWidth(GameTestHelper helper) {
        int previous = 0;
        for (int size = TeslaShape.MIN_SIZE; size <= TeslaShape.MAX_SIZE; size++) {
            TeslaShape.Layout layout = TeslaShape.layout(size);
            helper.assertTrue(layout.across() > previous,
                    "every stop is wider than the last, got " + layout.across() + " after " + previous);
            previous = layout.across();
            helper.assertValueEqual(TeslaShape.sizeAcross(layout.across()), size,
                    "and a width says which stop it is, so a formed array knows its own size");
            helper.assertValueEqual(layout.height(), TeslaShape.centreCoils(size) + 2,
                    "the floor, the coils and the cage over them");
            helper.assertTrue(layout.isFloor(0, 0), "the middle of the floor is floor");
            helper.assertTrue(!layout.isFloor(layout.radius(), layout.radius()),
                    "and the corner of the box round it is not: this is a hexagon");
        }

        TeslaShape.Layout big = TeslaShape.layout(TeslaShape.MAX_SIZE);
        helper.assertValueEqual(big.partAt(0, 1, 0), TeslaShape.Part.CORE, "copper up the middle of a rod");
        helper.assertValueEqual(big.partAt(TeslaShape.centreSide(TeslaShape.MAX_SIZE) / 2, 1, 0),
                TeslaShape.Part.COIL, "and coil round the outside of it");
        helper.assertValueEqual(TeslaShape.layout(1).rods().size(), 1, "the smallest build is one rod");
        helper.assertValueEqual(TeslaShape.layout(2).rods().size(), 7, "and the next adds the six round it");
        helper.succeed();
    }

    /**
     * Every block of a rod has decking under its column, and the shape is its own mirror image
     * east to west and north to south, at every stop; no world involved.
     *
     * <p>The satellites were once placed by an angle, rounded: half of an odd ring radius landed a
     * block further out on three corners than on the fourth, and at the fifth stop that put three
     * coil columns in the air beside the deck. Nothing that lays an array from its floor up ever
     * laid them, so the largest array never formed for the rigs here, and no test had built one
     * larger than the second stop.
     */
    @GameTest(template = ARENA)
    public static void everyRodStandsOnTheDeckAndTheShapeIsItsOwnMirrorImage(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (int size = TeslaShape.MIN_SIZE; size <= TeslaShape.MAX_SIZE; size++) {
            TeslaShape.Layout layout = TeslaShape.layout(size);
            // Past the box by a satellite's width: a rod that left the floor is what is looked for.
            int reach = layout.radius() + TeslaShape.satelliteSide(size);
            int offTheDeck = 0;
            int unmirrored = 0;
            String first = "";
            for (int x = -reach; x <= reach; x++) {
                for (int z = -reach; z <= reach; z++) {
                    for (int y = 0; y < layout.height(); y++) {
                        TeslaShape.Part part = layout.partAt(x, y, z);
                        boolean inTheAir = y == 1 && part != TeslaShape.Part.NONE
                                && layout.partAt(x, 0, z) != TeslaShape.Part.DECK;
                        boolean lopsided = part != layout.partAt(-x, y, z) || part != layout.partAt(x, y, -z);
                        offTheDeck += inTheAir ? 1 : 0;
                        unmirrored += lopsided ? 1 : 0;
                        if ((inTheAir || lopsided) && first.isEmpty()) {
                            first = ", the first at " + x + ", " + y + ", " + z + " from the middle of the floor";
                        }
                    }
                }
            }
            if (offTheDeck > 0 || unmirrored > 0) {
                wrong.add("size " + size + ": " + offTheDeck + " rod columns with no decking under them and "
                        + unmirrored + " positions that are not their mirror image" + first);
            }
        }
        if (!wrong.isEmpty()) {
            throw new GameTestAssertException(String.join("; ", wrong));
        }
        helper.succeed();
    }

    /** Every block of the deck has two others of it beside it: one with a single neighbour sticks out of the hexagon by itself. */
    @GameTest(template = ARENA)
    public static void noBlockOfTheDeckSticksOutAlone(GameTestHelper helper) {
        List<String> alone = new ArrayList<>();
        for (int size = TeslaShape.MIN_SIZE; size <= TeslaShape.MAX_SIZE; size++) {
            TeslaShape.Layout layout = TeslaShape.layout(size);
            for (long cell : layout.floorCells()) {
                int x = TeslaShape.keyX(cell);
                int z = TeslaShape.keyZ(cell);
                long beside = Direction.Plane.HORIZONTAL.stream().filter(side -> layout.isFloor(x + side.getStepX(), z + side.getStepZ())).count();
                if (beside < 2) {
                    alone.add("size " + size + " at " + x + ", " + z);
                }
            }
        }
        helper.assertTrue(alone.isEmpty(), alone.size() + " blocks of the deck stick out alone: " + alone);
        helper.succeed();
    }

    /** The preview's line tells the width of the deck as it is laid, at every size. */
    @GameTest(template = ARENA)
    public static void thePreviewTellsTheWidthThatIsLaid(GameTestHelper helper) {
        helper.setBlock(new BlockPos(2, 2, 2), ModBlocks.TESLA_ARRAY.get());
        TeslaArrayBlockEntity array = array(helper, new BlockPos(2, 2, 2));
        List<String> wrong = new ArrayList<>();
        for (int size = TeslaShape.MIN_SIZE; size <= TeslaShape.MAX_SIZE; size++) {
            IntSummaryStatistics laid = new IntSummaryStatistics();
            TeslaShape.layout(size).floorCells().forEach(cell -> laid.accept(TeslaShape.keyX(cell)));
            String said = array.previewLabel(size, size, size).getString();
            String across = (laid.getMax() - laid.getMin() + 1) + " across";
            if (!said.contains(across)) {
                wrong.add("size " + size + " says \"" + said + "\" and is " + across);
            }
        }
        helper.assertTrue(wrong.isEmpty(), "the preview tells another width than the deck has: " + wrong);
        helper.succeed();
    }

    /**
     * An array built while the deck had one block more at its far left and far right still stands: the two are not part of it any more,
     * and nothing says that the place has to be empty.
     */
    @GameTest(template = FIELD, timeoutTicks = 200, skyAccess = true)
    public static void anArrayWithTheTwoOldBlocksOnItsSidesStillStands(GameTestHelper helper) {
        int size = TeslaShape.MIN_SIZE;
        int old = TeslaShape.layout(size).radius();
        BlockPos controller = MultiblockRigs.arrayPos(CENTRE, size);
        helper.startSequence()
                .thenExecute(() -> {
                    for (BlockPos side : List.of(CENTRE.east(old), CENTRE.west(old))) {
                        helper.setBlock(side, ModBlocks.POLYMER_DECKING.get());
                    }
                    MultiblockRigs.buildArray(helper, CENTRE, size, pos -> true);
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertTrue(array(helper, controller).isFormed(), "an array with a block of decking beside each tip of its deck does not form");
                    helper.assertValueEqual(array(helper, controller).size(), size, "its size");
                    helper.setBlock(CENTRE.east(old), Blocks.AIR);
                })
                .thenExecuteAfter(5, () -> helper.assertTrue(array(helper, controller).isFormed(),
                        "an array falls apart when the block beside the tip of its deck is taken away"))
                .thenSucceed();
    }

    @GameTest(template = FIELD, timeoutTicks = 200, skyAccess = true)
    public static void aDeckedHexagonWithARodOnItIsAnArray(GameTestHelper helper) {
        int size = TeslaShape.MIN_SIZE;
        TeslaShape.Layout layout = TeslaShape.layout(size);
        BlockPos controller = MultiblockRigs.arrayPos(CENTRE, size);
        // One arm of the rod: straight up the middle is the copper core, not the winding.
        BlockPos coil = CENTRE.east(1).above(2);
        BlockPos deck = CENTRE.east(layout.radius() - 1);
        helper.startSequence()
                .thenExecute(() -> MultiblockRigs.buildArray(helper, CENTRE, size, pos -> true))
                .thenExecuteAfter(5, () -> {
                    TeslaArrayBlockEntity entity = array(helper, controller);
                    helper.assertTrue(entity.isFormed(), "decking, a rod and the cage over it is an array");
                    helper.assertValueEqual(entity.size(), size, "and it knows which stop of the slider it is");
                    helper.assertValueEqual(entity.rods(), 1, "the smallest build is the middle coil alone");
                    helper.assertValueEqual(entity.coils(), layout.coils(), "the coil in it is what it is paid for");
                    helper.assertValueEqual(entity.coilsWithSky(), layout.coils(), "all of it under an open sky");
                    helper.assertValueEqual(entity.maxBatch(), layout.coils(), "the grade is the coil count");
                    helper.assertTrue(entity.energyStorage().capacity() >= layout.coils() * CAPACITY_PER_COIL,
                            "and the buffer follows it, got " + entity.energyStorage().capacity());
                    helper.assertValueEqual(entity.sliders().length, 1, "one slider");
                    helper.assertValueEqual(entity.sliderMin(Extent.WIDTH), TeslaShape.MIN_SIZE, "from one");
                    helper.assertValueEqual(entity.sliderMax(Extent.WIDTH), TeslaShape.MAX_SIZE, "to five");
                    MachineFrameworkTests.assertWindowFits(helper, controller, "tesla_array formed");
                    // What the array is worth down here and up high is EnergyBalanceTests' job:
                    // it is the one test that moves the two heights, so nothing else may assert on
                    // a figure they set.
                })
                .thenExecute(() -> helper.setBlock(coil, Blocks.AIR))
                .thenExecuteAfter(5, () -> helper.assertTrue(!array(helper, controller).isFormed(),
                        "a rod with a turn missing is not a rod"))
                .thenExecute(() -> helper.setBlock(coil, ModBlocks.TESLA_COIL.get()))
                .thenExecuteAfter(5, () -> helper.assertTrue(array(helper, controller).isFormed(),
                        "and putting it back is an array again"))
                .thenExecute(() -> helper.setBlock(deck, Blocks.AIR))
                .thenExecuteAfter(5, () -> helper.assertTrue(!array(helper, controller).isFormed(),
                        "a hole in the floor is not an array either"))
                .thenExecute(() -> helper.setBlock(deck, Blocks.OXIDIZED_COPPER))
                .thenExecuteAfter(5, () -> helper.assertTrue(!array(helper, controller).isFormed(),
                        "and the floor is decking, not whatever is to hand"))
                .thenSucceed();
    }

    /**
     * A standing array is looked at again whenever a shell block in it changes -- every hatch a
     * player swaps -- and that look must not walk the bounding box: the biggest array is eight
     * thousand blocks in a box of fifty-seven thousand positions. The finder and the shell marker
     * walk the shape instead, worked out once per box. Logged behind {@code [perf]} with a walk of
     * the whole box timed beside it, and guarded loosely.
     */
    @GameTest(template = FIELD, timeoutTicks = 200, skyAccess = true)
    public static void aLookAtAStandingArrayWalksItsShapeNotItsBox(GameTestHelper helper) {
        int size = 2;
        BlockPos controller = MultiblockRigs.arrayPos(CENTRE, size);
        helper.startSequence()
                .thenExecute(() -> MultiblockRigs.buildArray(helper, CENTRE, size, pos -> true))
                .thenExecuteAfter(5, () -> {
                    TeslaArrayBlockEntity entity = array(helper, controller);
                    helper.assertTrue(entity.isFormed(), "the array stands");
                    MultiblockControllerBlockEntity.Structure box = entity.structure();
                    ServerLevel level = helper.getLevel();
                    int rounds = 10;
                    long start = System.nanoTime();
                    for (int i = 0; i < rounds; i++) {
                        entity.requestRevalidation();
                        entity.serverTick(level, entity.getBlockPos(), entity.getBlockState());
                    }
                    long look = (System.nanoTime() - start) / rounds;
                    helper.assertTrue(entity.isFormed(), "and still stands after ten looks");
                    // The old way, for the log: every position of the bounding box asked what goes there.
                    int positions = 0;
                    start = System.nanoTime();
                    for (int i = 0; i < rounds; i++) {
                        for (BlockPos pos : BlockPos.betweenClosed(box.min(), box.max())) {
                            level.getBlockState(pos);
                            entity.requirementAt(box.min(), box.max(), pos);
                            positions++;
                        }
                    }
                    long walk = (System.nanoTime() - start) / rounds;
                    int shape = entity.shapeSize(box.min(), box.max());
                    ActualGenerators.LOGGER.info("[perf] array size {}: one look {} us over a shape of {} positions; a walk of the {}-position box {} us",
                            size, look / 1_000, shape, positions / rounds, walk / 1_000);
                    helper.assertTrue(shape < positions / rounds, "the shape is smaller than the box");
                    helper.assertTrue(look < 50_000_000L,
                            "a look at a standing array is under fifty milliseconds, took " + look / 1_000_000 + " ms");
                })
                .thenSucceed();
    }

    /** The core takes copper however far it has weathered, so an ageing array does not come apart. */
    @GameTest(template = FIELD, timeoutTicks = 200, skyAccess = true)
    public static void aRodsCoreTakesCopperAtAnyAge(GameTestHelper helper) {
        int size = TeslaShape.MIN_SIZE;
        BlockPos controller = MultiblockRigs.arrayPos(CENTRE, size);
        BlockPos core = CENTRE.above(1);
        helper.startSequence()
                .thenExecute(() -> MultiblockRigs.buildArray(helper, CENTRE, size, pos -> true))
                .thenExecuteAfter(5, () -> {
                    helper.assertTrue(array(helper, controller).isFormed(), "copper in the middle of the rod");
                    helper.setBlock(core, Blocks.WAXED_OXIDIZED_COPPER);
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertTrue(array(helper, controller).isFormed(), "green with age and still an array");
                    helper.setBlock(core, Blocks.IRON_BLOCK);
                })
                .thenExecuteAfter(5, () -> helper.assertTrue(!array(helper, controller).isFormed(),
                        "but iron is not copper"))
                .thenSucceed();
    }

    @GameTest(template = FIELD, timeoutTicks = 300, skyAccess = true)
    public static void somethingOverARodTakesItsCoilOutOfTheCount(GameTestHelper helper) {
        int size = TeslaShape.MIN_SIZE;
        TeslaShape.Layout layout = TeslaShape.layout(size);
        BlockPos controller = MultiblockRigs.arrayPos(CENTRE, size);
        BlockPos overTheRod = CENTRE.above(layout.height());
        helper.startSequence()
                .thenExecute(() -> MultiblockRigs.buildArray(helper, CENTRE, size, pos -> true))
                .thenExecuteAfter(5, () -> helper.assertValueEqual(array(helper, controller).coilsWithSky(),
                        layout.coils(), "it starts clear"))
                .thenExecute(() -> helper.setBlock(overTheRod, Blocks.STONE))
                // The sky is looked at on its own interval, not when a block outside the array changes.
                .thenExecuteAfter(60, () -> helper.assertValueEqual(array(helper, controller).coilsWithSky(), 0,
                        "a roofed rod stops counting, all of it"))
                .thenExecute(() -> helper.setBlock(overTheRod, Blocks.SNOW))
                .thenExecuteAfter(60, () -> helper.assertValueEqual(array(helper, controller).coilsWithSky(),
                        layout.coils(), "snow is weather, not a roof"))
                .thenSucceed();
    }

    @GameTest(template = FIELD, timeoutTicks = 200, skyAccess = true)
    public static void theBufferLeavesThroughAnEnergyHatchInTheFloor(GameTestHelper helper) {
        int size = TeslaShape.MIN_SIZE;
        BlockPos controller = MultiblockRigs.arrayPos(CENTRE, size);
        // The deck's easternmost cell: its east face points off the deck, its north face along it.
        TeslaShape.Layout layout = TeslaShape.layout(size);
        int edge = layout.radius();
        while (edge > 0 && !layout.isFloor(edge, 0)) {
            edge--;
        }
        BlockPos hatch = CENTRE.east(edge);
        helper.startSequence()
                .thenExecute(() -> MultiblockRigs.buildArray(helper, CENTRE, size, pos -> !pos.equals(hatch)))
                .thenExecute(() -> helper.setBlock(hatch, ModBlocks.ENERGY_OUTPUT_HATCH.get()))
                .thenExecuteAfter(5, () -> {
                    ServerLevel level = helper.getLevel();
                    TeslaArrayBlockEntity entity = array(helper, controller);
                    helper.assertTrue(entity.isFormed(), "a hatch in the floor is part of the floor");
                    entity.energyStorage().generate(100_000);
                    helper.assertTrue(level.getCapability(Capabilities.EnergyStorage.BLOCK,
                            helper.absolutePos(controller), Direction.NORTH) == null,
                            "the controller's own faces move nothing");
                    // The face pointing off the deck's edge; the one facing back along the deck
                    // looks into the structure and hands out nothing, like any face into a box.
                    helper.assertTrue(level.getCapability(Capabilities.EnergyStorage.BLOCK,
                            helper.absolutePos(hatch), Direction.WEST) == null,
                            "a hatch face into the deck is blocked");
                    IEnergyStorage door = level.getCapability(Capabilities.EnergyStorage.BLOCK,
                            helper.absolutePos(hatch), Direction.EAST);
                    helper.assertTrue(door != null, "the energy hatch is the door");
                    long before = entity.energyStorage().stored();
                    int drawn = door.extractEnergy(1_000, false);
                    helper.assertTrue(drawn > 0, "and the buffer comes out of it");
                    helper.assertValueEqual(entity.energyStorage().stored(), before - drawn,
                            "out of the controller's own buffer");
                    helper.assertValueEqual(door.receiveEnergy(1_000, false), 0, "nothing goes back in through it");
                })
                .thenSucceed();
    }

    /**
     * Both ways of seeding in one test, in sequence: the weather is the whole world's, and two
     * tests running at once would be fighting over it.
     */
    @GameTest(template = FIELD, timeoutTicks = 400, skyAccess = true)
    public static void aSeedingSpendsTheTankAndTheBufferAndThenWaits(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.arrayPos(CENTRE, SEED_SIZE);
        // A netherite fluid input hatch in the deck: the plain one's eight buckets are not a seeding's worth.
        BlockPos hatch = CENTRE.east(TeslaShape.layout(SEED_SIZE).radius() - 1);
        helper.startSequence()
                .thenExecute(() -> helper.getLevel().setWeatherParameters(6_000, 0, false, false))
                .thenExecute(() -> {
                    MultiblockRigs.buildArray(helper, CENTRE, SEED_SIZE, pos -> !pos.equals(hatch));
                    helper.setBlock(hatch, ModBlocks.hatch(HatchKind.FLUID, HatchDirection.INPUT, MachineTier.NETHERITE).get());
                })
                .thenExecuteAfter(5, () -> {
                    TeslaArrayBlockEntity entity = array(helper, controller);
                    helper.assertTrue(entity.isFormed(), "the array stands");
                    helper.assertValueEqual(entity.size(), SEED_SIZE, "which is the size a seeding needs");
                    helper.assertValueEqual(entity.seedMode(), SeedMode.OFF, "and it seeds nothing by itself");
                    helper.assertValueEqual(entity.seedMode().next(), SeedMode.WHEN_READY, "the button walks on");
                    helper.assertValueEqual(entity.seedMode().next().previous(), SeedMode.OFF, "and back");
                    helper.assertTrue(!entity.canSeed(), "an empty tank seeds nothing");

                    IFluidHandler tank = entity.inputTanks();
                    helper.assertValueEqual(tank.getTanks(), 1, "the array's water is the fluid input hatch's tank");
                    helper.assertValueEqual(tank.fill(new FluidStack(Fluids.WATER, SEED_WATER), IFluidHandler.FluidAction.EXECUTE),
                            SEED_WATER, "which takes a seeding's worth");
                    helper.assertTrue(!entity.canSeed(), "and an empty buffer seeds nothing either");
                    entity.energyStorage().generate(SEED_ENERGY);
                    helper.assertTrue(entity.canSeed(), "water and FE: ready");

                    // Left to itself, it fires on the next tick.
                    entity.setSeedMode(SeedMode.WHEN_READY);
                })
                .thenExecuteAfter(5, () -> {
                    ServerLevel level = helper.getLevel();
                    TeslaArrayBlockEntity entity = array(helper, controller);
                    helper.assertTrue(entity.hasLocalStorm(), "left to itself, it seeds as soon as it can");
                    helper.assertTrue(!level.getLevelData().isThundering(),
                            "and the storm is this field's own: the world's weather is not touched");
                    helper.assertValueEqual(entity.weatherFactor(), STORM_FACTOR, "the cell pays the storm rate");
                    // Field plus the configured margin, which is what the client draws.
                    helper.assertValueEqual(entity.stormRadius(),
                            TeslaShape.layout(SEED_SIZE).radius() + 1.0
                                    + 16.0 * ServerConfig.TESLA_STORM_RADIUS_CHUNKS.get(),
                            "the cell is the array and two chunks");
                    helper.assertValueEqual(entity.waterHeld(), 0, "the hatch's water is spent");
                    helper.assertTrue(entity.seedCooldownLeft() > Short.MAX_VALUE, "the clouds are spent for a while, and longer than one number of a window can say");
                    helper.assertTrue(WindowSays.wrong(level, entity.getBlockPos()) == null, "the window of a field that has seeded: " + WindowSays.wrong(level, entity.getBlockPos()));

                    // An Arc Caster shoots out of this storm for nothing, and with an empty crystal, but not without one.
                    ServerPlayer shooter = LogicPadTests.testPlayer(helper);
                    for (ItemStack caster : List.of(GearRigs.fitted(ModItems.ARC_CASTER.toStack(), GearRigs.full(GearRigs.LEAD)),
                            GearRigs.fitted(ModItems.ARC_CASTER.toStack(), GearRigs.crystal(GearRigs.LEAD, 0)), ModItems.ARC_CASTER.toStack())) {
                        shooter.setItemInHand(InteractionHand.MAIN_HAND, caster);
                        long held = GearPower.energy(caster);
                        GearRigs.stand(helper, shooter, CENTRE.above(4).getCenter(), CENTRE.above(12));
                        GearRigs.useInTheAir(helper, shooter, false);
                        helper.assertValueEqual(shooter.getCooldowns().isOnCooldown(ModItems.ARC_CASTER.get()), GearPower.grade(caster) >= 0,
                                "the Arc Caster shot under the storm with " + GearPower.crystal(caster));
                        helper.assertValueEqual(GearPower.energy(caster), held, "and its charge");
                        shooter.getCooldowns().removeCooldown(ModItems.ARC_CASTER.get());
                    }
                    helper.assertTrue(!entity.canSeed(), "so nothing seeds again yet");

                    // Clear skies and no cooldown, the way a saved array comes back much later.
                    level.setWeatherParameters(6_000, 0, false, false);
                    entity.setSeedMode(SeedMode.OFF);
                    HolderLookup.Provider registries = level.registryAccess();
                    CompoundTag saved = entity.saveWithoutMetadata(registries);
                    saved.putLong("NextSeed", 0);
                    saved.putLong("StormUntil", 0);
                    entity.loadWithComponents(saved, registries);
                    entity.inputTanks().fill(new FluidStack(Fluids.WATER, SEED_WATER), IFluidHandler.FluidAction.EXECUTE);
                    entity.energyStorage().generate(SEED_ENERGY);

                    helper.assertTrue(entity.canSeed(), "a cleared cell may seed again");
                    // The game's two flags run on two clocks. Both on is a storm; thunder alone is a clear sky, which pays as one and may be seeded.
                    level.setWeatherParameters(0, 6_000, true, true);
                    helper.assertValueEqual(entity.weatherFactor(), STORM_FACTOR, "the world's own thunderstorm pays the storm rate");
                    helper.assertTrue(entity.hasNaturalStorm() && !entity.canSeed(), "and under it there is nothing to seed");
                    level.setWeatherParameters(6_000, 0, false, true);
                    helper.assertValueEqual(entity.weatherFactor(), 1.0, "thunder without rain is a clear sky");
                    helper.assertTrue(!entity.hasNaturalStorm() && entity.canSeed(), "and one that can be seeded");
                    level.setWeatherParameters(6_000, 0, false, false);
                    // The exact price, read across the one call: a field this size earns half a
                    // million FE a tick, so anything measured across ticks is measuring that too.
                    long paying = entity.energyStorage().stored();
                    helper.assertTrue(entity.seed(level), "the button seeds it by hand");
                    helper.assertValueEqual(entity.energyStorage().stored(), paying - SEED_ENERGY,
                            "and the FE the seeding costs is gone with it");
                    helper.assertTrue(entity.hasLocalStorm(), "and a storm comes over the field");
                    helper.assertTrue(!entity.seed(level), "a second seeding is refused");

                    // What the seeding is FOR, and what the sky is worth without one.
                    helper.assertValueEqual(entity.weatherFactor(), STORM_FACTOR,
                            "a storm is what the array is for");
                    CompoundTag cleared = entity.saveWithoutMetadata(registries);
                    cleared.putLong("StormUntil", 0);
                    entity.loadWithComponents(cleared, registries);
                    level.setWeatherParameters(0, 6_000, true, false);
                    helper.assertValueEqual(entity.weatherFactor(), RAIN_FACTOR, "rain is worth less");
                    level.setWeatherParameters(6_000, 0, false, false);
                    helper.assertValueEqual(entity.weatherFactor(), 1.0, "and a clear sky is the rating itself");
                })
                .thenExecute(() -> helper.getLevel().setWeatherParameters(6_000, 0, false, false))
                .thenSucceed();
    }

    /**
     * One size too small, with the water and the FE there: no storm by the button, by itself or for a signal, and nothing of
     * either spent. The window has the size it asks for, and everything else about the array is as it was: a storm that came over
     * it before is paid to its end.
     */
    @GameTest(template = FIELD, timeoutTicks = 400, skyAccess = true)
    public static void anArrayBelowTheSizeCallsNoStormAndLosesNothingElse(GameTestHelper helper) {
        int size = SEED_SIZE - 1;
        BlockPos controller = MultiblockRigs.arrayPos(CENTRE, size);
        BlockPos hatch = CENTRE.east(TeslaShape.layout(size).radius() - 1);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.startSequence()
                .thenExecute(() -> {
                    helper.getLevel().setWeatherParameters(6_000, 0, false, false);
                    MultiblockRigs.buildArray(helper, CENTRE, size, pos -> !pos.equals(hatch));
                    helper.setBlock(hatch, ModBlocks.hatch(HatchKind.FLUID, HatchDirection.INPUT, MachineTier.NETHERITE).get());
                })
                .thenExecuteAfter(5, () -> {
                    TeslaArrayBlockEntity entity = array(helper, controller);
                    helper.assertValueEqual(entity.size(), size, "the rig: the size that stands");
                    helper.assertValueEqual(entity.inputTanks().fill(new FluidStack(Fluids.WATER, SEED_WATER), IFluidHandler.FluidAction.EXECUTE),
                            SEED_WATER, "the rig: water for one storm");
                    entity.energyStorage().generate(SEED_ENERGY);
                    TeslaArrayMenu window = (TeslaArrayMenu) entity.createMenu(1, player.getInventory(), player);
                    window.clickMenuButton(player, TeslaArrayMenu.BUTTON_SEED);
                    helper.assertTrue(!entity.hasLocalStorm() && !window.canSeed(), "a size " + size + " array calls a storm by the button");
                    helper.assertValueEqual(window.seedSize(), SEED_SIZE, "the size its window asks for");
                    helper.assertTrue(window.size() < window.seedSize(), "and the window knows that this one is smaller");
                    entity.setSeedMode(SeedMode.WHEN_READY);
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertTrue(!array(helper, controller).hasLocalStorm(), "a size " + size + " array calls a storm by itself");
                    array(helper, controller).setSeedMode(SeedMode.WITH_SIGNAL);
                    helper.setBlock(controller.north(), Blocks.REDSTONE_BLOCK);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    TeslaArrayBlockEntity entity = array(helper, controller);
                    helper.assertTrue(!entity.hasLocalStorm(), "a size " + size + " array calls a storm for a signal");
                    helper.assertValueEqual(entity.waterHeld(), SEED_WATER, "its water");
                    helper.assertTrue(entity.energyStorage().stored() >= SEED_ENERGY, "its FE: " + entity.energyStorage().stored());
                    helper.assertValueEqual(entity.ratedEnergyPerTick(), TeslaShape.layout(size).coils() * ServerConfig.TESLA_FE_PER_COIL.get(),
                            "what it makes under a clear sky");
                    long until = helper.getLevel().getGameTime() + 1_000;
                    Saves.reload(helper, controller, saved -> saved.putLong("StormUntil", until));
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(array(helper, controller).hasLocalStorm(), "a storm from before goes on over it");
                    helper.assertValueEqual(array(helper, controller).weatherFactor(), STORM_FACTOR, "and pays as one");
                })
                .thenSucceed();
    }

    /**
     * From off the button goes to "when ready" and on to "with a signal": a ready array it only passed on the way seeds nothing,
     * and one that is left on "when ready" does, a second later.
     */
    @GameTest(template = FIELD, timeoutTicks = 400, skyAccess = true)
    public static void aSeedModeOnlyPassedThroughSeedsNothing(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.arrayPos(CENTRE, SEED_SIZE);
        BlockPos hatch = CENTRE.east(TeslaShape.layout(SEED_SIZE).radius() - 1);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        TeslaArrayMenu[] window = new TeslaArrayMenu[1];
        helper.startSequence()
                .thenExecute(() -> {
                    helper.getLevel().setWeatherParameters(6_000, 0, false, false);
                    MultiblockRigs.buildArray(helper, CENTRE, SEED_SIZE, pos -> !pos.equals(hatch));
                    helper.setBlock(hatch, ModBlocks.hatch(HatchKind.FLUID, HatchDirection.INPUT, MachineTier.NETHERITE).get());
                })
                .thenExecuteAfter(5, () -> {
                    TeslaArrayBlockEntity entity = array(helper, controller);
                    entity.inputTanks().fill(new FluidStack(Fluids.WATER, SEED_WATER), IFluidHandler.FluidAction.EXECUTE);
                    entity.energyStorage().generate(SEED_ENERGY);
                    helper.assertTrue(entity.canSeed(), "the rig: it is ready to seed");
                    window[0] = (TeslaArrayMenu) entity.createMenu(1, player.getInventory(), player);
                    window[0].clickMenuButton(player, TeslaArrayMenu.BUTTON_SEED_MODE);
                    helper.assertValueEqual(entity.seedMode(), SeedMode.WHEN_READY, "the rig: the mode between");
                })
                .thenIdle(10)
                .thenExecute(() -> window[0].clickMenuButton(player, TeslaArrayMenu.BUTTON_SEED_MODE))
                .thenIdle(40)
                .thenExecute(() -> {
                    TeslaArrayBlockEntity entity = array(helper, controller);
                    helper.assertValueEqual(entity.seedMode(), SeedMode.WITH_SIGNAL, "the rig: the mode it is set to");
                    helper.assertValueEqual(entity.waterHeld(), SEED_WATER, "water left after a mode the button only passed");
                    window[0].clickMenuButton(player, TeslaArrayMenu.BUTTON_SEED_MODE_BACK);
                })
                .thenIdle(40)
                .thenExecute(() -> helper.assertTrue(array(helper, controller).hasLocalStorm(), "left on \"when ready\" it seeds nothing"))
                .thenSucceed();
    }

    /**
     * Set to a signal it seeds as the signal comes on, and once: a signal that stays on, over a save and a load too, is the one
     * it has answered, and the next one seeds again.
     */
    @GameTest(template = FIELD, timeoutTicks = 400, skyAccess = true)
    public static void aSignalSeedsOnceHoweverLongItStays(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.arrayPos(CENTRE, SEED_SIZE);
        BlockPos hatch = CENTRE.east(TeslaShape.layout(SEED_SIZE).radius() - 1);
        BlockPos signal = controller.north();
        Runnable fill = () -> {
            TeslaArrayBlockEntity entity = array(helper, controller);
            entity.inputTanks().fill(new FluidStack(Fluids.WATER, SEED_WATER), IFluidHandler.FluidAction.EXECUTE);
            entity.energyStorage().generate(SEED_ENERGY);
        };
        Runnable ready = () -> helper.assertTrue(array(helper, controller).canSeed(), "the rig: it is ready to seed");
        helper.startSequence()
                .thenExecute(() -> {
                    helper.getLevel().setWeatherParameters(6_000, 0, false, false);
                    MultiblockRigs.buildArray(helper, CENTRE, SEED_SIZE, pos -> !pos.equals(hatch));
                    helper.setBlock(hatch, ModBlocks.hatch(HatchKind.FLUID, HatchDirection.INPUT, MachineTier.NETHERITE).get());
                })
                .thenExecuteAfter(5, () -> {
                    fill.run();
                    ready.run();
                    array(helper, controller).setSeedMode(SeedMode.WITH_SIGNAL);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertValueEqual(array(helper, controller).waterHeld(), SEED_WATER, "water left with no signal");
                    helper.setBlock(signal, Blocks.REDSTONE_BLOCK);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(array(helper, controller).hasLocalStorm(), "a signal that comes on seeds nothing");
                    helper.assertValueEqual(array(helper, controller).waterHeld(), 0, "water left after the signal");
                    // Much later, and the chunk was away in between: the signal is on all the while, and all it needs is there.
                    fill.run();
                    Saves.reload(helper, controller, saved -> {
                        saved.putLong("NextSeed", 0);
                        saved.putLong("StormUntil", 0);
                    });
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertTrue(!array(helper, controller).hasLocalStorm(), "a signal that was on all along seeds a second time after a load");
                    helper.assertValueEqual(array(helper, controller).waterHeld(), SEED_WATER, "water left with the same signal still on");
                    ready.run();
                    helper.setBlock(signal, Blocks.AIR);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertValueEqual(array(helper, controller).waterHeld(), SEED_WATER, "water left after the signal went");
                    helper.setBlock(signal, Blocks.REDSTONE_BLOCK);
                })
                .thenIdle(5)
                .thenExecute(() -> helper.assertTrue(array(helper, controller).hasLocalStorm(), "the next signal seeds nothing"))
                .thenSucceed();
    }

    /**
     * The seeding cooldown rides on the controller's item: broken with a pickaxe and placed back,
     * the array seeds no sooner than it would have (before, the block entity was new and a rebuild
     * after every storm kept the array in one), and an item that says later than one whole
     * cooldown, as one carried in from a younger world would, waits one cooldown at most.
     */
    @GameTest(template = FIELD, timeoutTicks = 300, skyAccess = true)
    public static void aControllerBrokenAndPlacedBackSeedsNoSooner(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.arrayPos(CENTRE, SEED_SIZE);
        BlockPos hatch = CENTRE.east(TeslaShape.layout(SEED_SIZE).radius() - 1);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        long cooldown = ServerConfig.TESLA_SEED_COOLDOWN.get();
        long[] leftBefore = {0};
        java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> stood = new java.util.HashMap<>();
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildArray(helper, CENTRE, SEED_SIZE, pos -> !pos.equals(hatch));
                    helper.setBlock(hatch, ModBlocks.hatch(HatchKind.FLUID, HatchDirection.INPUT, MachineTier.NETHERITE).get());
                })
                .thenExecuteAfter(5, () -> {
                    TeslaArrayBlockEntity entity = array(helper, controller);
                    helper.assertTrue(entity.isFormed(), "the array stands");
                    stood.putAll(standing(helper));
                    entity.inputTanks().fill(new FluidStack(Fluids.WATER, SEED_WATER), IFluidHandler.FluidAction.EXECUTE);
                    entity.energyStorage().generate(SEED_ENERGY);
                    // The world's weather is every test's: cleared in the tick the button is pressed.
                    helper.getLevel().setWeatherParameters(6_000, 0, false, false);
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    LogicPadTests.rightClick(helper, player, controller, false);
                    helper.assertTrue(player.containerMenu instanceof TeslaArrayMenu,
                            "a click on the controller opens its window");
                    player.containerMenu.clickMenuButton(player, TeslaArrayMenu.BUTTON_SEED);
                    player.closeContainer();
                    helper.assertTrue(entity.hasLocalStorm(), "the window's button seeds a storm");
                    leftBefore[0] = entity.seedCooldownLeft();
                    helper.assertTrue(leftBefore[0] > 0, "and the clouds are spent for a while");

                    placeBack(helper, player, controller, breakAndPickUp(helper, player, controller));
                })
                .thenExecuteAfter(5, () -> {
                    TeslaArrayBlockEntity entity = array(helper, controller);
                    helper.assertTrue(entity.isFormed(), "the array stands again round the controller placed back"
                            + changedSince(helper, stood));
                    long left = entity.seedCooldownLeft();
                    helper.assertTrue(left > 0 && left >= leftBefore[0] - 20,
                            "a controller broken and placed back seeds no sooner: " + left
                                    + " ticks of cooldown left, " + leftBefore[0] + " before the break");

                    ItemStack fromAYoungerWorld = breakAndPickUp(helper, player, controller);
                    fromAYoungerWorld.set(ModDataComponents.NEXT_SEED.get(), helper.getLevel().getGameTime() + 100 * cooldown);
                    placeBack(helper, player, controller, fromAYoungerWorld);
                    long waits = array(helper, controller).seedCooldownLeft();
                    helper.assertTrue(waits <= cooldown, "an item that says later than a whole cooldown waits one "
                            + "cooldown at most: " + waits + " ticks left, the cooldown is " + cooldown);
                })
                .thenSucceed();
    }

    /** Every block of the seeded array's box as it stands, for a message that says what changed. */
    private static java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> standing(GameTestHelper helper) {
        java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> states = new java.util.HashMap<>();
        TeslaShape.Layout layout = TeslaShape.layout(SEED_SIZE);
        int reach = layout.radius() + 1;
        for (BlockPos pos : BlockPos.betweenClosed(CENTRE.offset(-reach, 0, -reach),
                CENTRE.offset(reach, layout.height(), reach))) {
            states.put(pos.immutable(), helper.getBlockState(pos));
        }
        return states;
    }

    /**
     * What stands otherwise than it did, in words: a red that says only "does not stand" among
     * three hundred other mods names nothing to look at (the whole-pack run of 2026-12-20).
     */
    private static String changedSince(GameTestHelper helper,
            java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> stood) {
        StringBuilder changed = new StringBuilder();
        int count = 0;
        for (var was : stood.entrySet()) {
            net.minecraft.world.level.block.state.BlockState now = helper.getBlockState(was.getKey());
            // FORMED comes and goes with the structure; what is asked is what else moved.
            if (now.getBlock() == was.getValue().getBlock() && sameButFormed(now, was.getValue())) {
                continue;
            }
            if (count++ < 6) {
                changed.append("; at ").append(was.getKey().toShortString()).append(' ')
                        .append(was.getValue()).append(" became ").append(now);
            }
        }
        return ": " + count + " blocks stand otherwise than they did" + changed;
    }

    private static boolean sameButFormed(net.minecraft.world.level.block.state.BlockState now,
            net.minecraft.world.level.block.state.BlockState was) {
        for (var property : was.getProperties()) {
            if (property.getName().equals("formed")) {
                continue;
            }
            if (!was.getValue(property).equals(now.getValue(property))) {
                return false;
            }
        }
        return true;
    }

    /** The controller broken by the player with a pickaxe, and the item it dropped picked up off the floor. */
    private static ItemStack breakAndPickUp(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        BlockPos at = helper.absolutePos(pos);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
        player.gameMode.destroyBlock(at);
        ItemStack dropped = ItemStack.EMPTY;
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2))) {
            if (entity.getItem().is(ModBlocks.TESLA_ARRAY.get().asItem())) {
                dropped = entity.getItem().copy();
                entity.discard();
            }
        }
        helper.assertTrue(!dropped.isEmpty(), "the controller broken with a pickaxe drops itself");
        return dropped;
    }

    /**
     * The item placed by the player against the side of the deck block east of it, facing north as
     * the rig lays it (the deck lies in the template's floor, so nothing stands under it).
     */
    private static void placeBack(GameTestHelper helper, ServerPlayer player, BlockPos pos, ItemStack item) {
        player.setItemInHand(InteractionHand.MAIN_HAND, item);
        player.setShiftKeyDown(false);
        // A controller looks back at whoever places it, and the rig's looks north: the player
        // looks south, said here. Among FTB Continuum 2's mods a test player that was left as
        // it was made looked north by the time it placed (2026-12-20), and the array was looked
        // for on the wrong side of the wall.
        float turnedTo = player.getYRot();
        player.setYRot(0);
        BlockPos beside = helper.absolutePos(pos.east());
        InteractionResult result = player.gameMode.useItemOn(player, helper.getLevel(), item, InteractionHand.MAIN_HAND,
                new BlockHitResult(beside.getCenter().relative(Direction.WEST, 0.5), Direction.WEST, beside, false));
        helper.assertTrue(helper.getBlockState(pos).is(ModBlocks.TESLA_ARRAY.get()), "and goes back where it stood: the click "
                + result + ", " + helper.getBlockState(pos) + " there, " + helper.getBlockState(pos.east()) + " east of it");
        helper.assertTrue(helper.getBlockState(pos).getValue(MultiblockControllerBlock.FACING) == Direction.NORTH,
                "the rig: a controller placed by a player looking south looks north, but looks "
                        + helper.getBlockState(pos).getValue(MultiblockControllerBlock.FACING)
                        + " (the player was turned to " + turnedTo + " before the rig turned it)");
    }
}
