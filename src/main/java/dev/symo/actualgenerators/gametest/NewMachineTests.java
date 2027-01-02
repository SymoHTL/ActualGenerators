package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.BeamSpeed;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.MachineItemHandler;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Requirement;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Structure;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.machine.multiblock.CoilPiece;
import dev.symo.actualgenerators.menu.ParticleColliderMenu;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity.Note;
import dev.symo.actualgenerators.processing.ChunkOres;
import dev.symo.actualgenerators.processing.DrillingRigBlockEntity;
import dev.symo.actualgenerators.processing.GrowthChamberBlockEntity;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.processing.PlantShape;
import dev.symo.actualgenerators.processing.ShapedPlantBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.regex.Pattern;

import static dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity.MAX_STOP;
import static dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity.MIN_STOP;
import static dev.symo.actualgenerators.recipe.ChemicalRecipe.Kind.COLLIDING;
import static dev.symo.actualgenerators.recipe.ChemicalRecipe.Kind.DRILLING;
import static dev.symo.actualgenerators.recipe.ChemicalRecipe.Kind.GROWING;

/**
 * The Growth Chamber, the Drilling Rig and the Particle Collider. What every plant does, the lot
 * out of the hatches and back into them, power, upgrades, saving, is the walkers' and the balance
 * rows'; here is what is these three's own: their shapes, block for block as on their sheet; the
 * chamber set back by what shakes it; the rig's way down, its chunk's ores and what two rigs
 * share; the collider's beam.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class NewMachineTests {
    private static final String EMPTY = "empty";
    private static final String FIELD = "field";
    /** 34 by 7 by 35: the largest ring is thirty-one across and thirty-one deep. */
    private static final String RING = "ring";
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    private static final List<ChemicalRecipe.Kind> KINDS = List.of(GROWING, DRILLING, COLLIDING);

    private NewMachineTests() {
    }

    // ------------------------------------------------------------------ the shapes

    /** A stop on the sheet: the box, the operations and the blocks round the controller. */
    private record Drawn(int across, int tall, int deep, int operations, Map<String, Integer> blocks) {
    }

    /** What the sheet of the three machines counts at the shapes that are built. */
    private static final Map<ChemicalRecipe.Kind, List<Drawn>> SHEET = Map.of(
            GROWING, List.of(
                    new Drawn(3, 4, 3, 2, Map.of("pressure_casing", 25, "reactor_glass", 8)),
                    new Drawn(5, 6, 5, 36, Map.of("pressure_casing", 73, "reactor_glass", 16)),
                    new Drawn(7, 8, 7, 126, Map.of("pressure_casing", 145, "reactor_glass", 24))),
            DRILLING, List.of(
                    new Drawn(5, 8, 5, 1, Map.of("extreme_temperature_casing", 32, "drill_pipe", 7, "derrick_frame", 44)),
                    new Drawn(7, 11, 7, 4, Map.of("extreme_temperature_casing", 56, "drill_pipe", 10, "derrick_frame", 80)),
                    new Drawn(9, 14, 9, 9, Map.of("extreme_temperature_casing", 88, "drill_pipe", 13, "derrick_frame", 124))),
            COLLIDING, List.of(
                    new Drawn(15, 3, 15, 1, Map.of("extreme_temperature_casing", 63, "beam_tube", 47, "beam_magnet", 125, "detector", 5)),
                    new Drawn(23, 3, 23, 4, Map.of("extreme_temperature_casing", 95, "beam_tube", 79, "beam_magnet", 181, "detector", 5)),
                    new Drawn(31, 3, 31, 9, Map.of("extreme_temperature_casing", 127, "beam_tube", 111, "beam_magnet", 325, "detector", 5))));

    /**
     * What the hologram, Build and the calculator lay at every stop is the shape on the sheet: as
     * many of each block round one controller, in a box as large, for as many operations.
     */
    @GameTest(template = EMPTY)
    public static void everyShapeHasTheBlocksOfItsSheet(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (ChemicalRecipe.Kind kind : KINDS) {
            for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
                MultiblockPlan plan = MultiblockRigs.plan(kind, stop);
                Structure box = plan.box();
                Map<String, Integer> blocks = new TreeMap<>();
                int controllers = 0;
                for (BlockPos pos : BlockPos.betweenClosed(box.min(), box.max())) {
                    Block block = plan.blockAt(box, pos);
                    if (block == plan.block()) {
                        controllers++;
                    } else if (block != null) {
                        blocks.merge(BuiltInRegistries.BLOCK.getKey(block).getPath(), 1, Integer::sum);
                    }
                }
                Drawn drawn = SHEET.get(kind).get(stop - 1);
                Drawn laid = new Drawn(box.sizeX(), box.sizeY(), box.sizeZ(), shape(kind, stop).operations(), blocks);
                if (!laid.equals(new Drawn(drawn.across(), drawn.tall(), drawn.deep(), drawn.operations(), new TreeMap<>(drawn.blocks())))
                        || controllers != 1) {
                    wrong.add(name(kind) + " stop " + stop + " is " + laid + " with " + controllers + " controllers, the sheet has " + drawn);
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " shapes are not the sheet's: " + String.join("; ", wrong));
        helper.succeed();
    }

    private static PlantShape shape(ChemicalRecipe.Kind kind, int stop) {
        return switch (kind) {
            case GROWING -> PlantShape.chamber(stop);
            case DRILLING -> PlantShape.rig(stop);
            default -> PlantShape.ring(stop);
        };
    }

    /**
     * The beam's way is one loop: from any block of tube on, out of the one side and in at the
     * next, every block of it is passed once and the box the beams meet in is passed through.
     */
    @GameTest(template = EMPTY)
    public static void theBeamGoesRoundEveryRingInOneLoop(GameTestHelper helper) {
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            PlantShape ring = PlantShape.ring(stop);
            Set<BlockPos> tube = new HashSet<>();
            for (int x = 0; x < ring.across(); x++) {
                for (int z = 0; z < ring.deep(); z++) {
                    if (ring.partAt(x, 1, z) == PlantShape.Part.TUBE) {
                        tube.add(new BlockPos(x, 1, z));
                    }
                }
            }
            helper.assertValueEqual(tube.size(), SHEET.get(COLLIDING).get(stop - 1).blocks().get("beam_tube"), "blocks of tube, stop " + stop);
            List<BlockPos> ends = tube.stream().filter(pos -> beside(tube, pos).size() == 1).toList();
            helper.assertValueEqual(ends.size(), 2, "ends of the tube of stop " + stop + ", at the box the beams meet in");
            for (BlockPos end : ends) {
                long inside = Direction.Plane.HORIZONTAL.stream().map(end::relative)
                        .filter(pos -> ring.partAt(pos.getX(), 1, pos.getZ()) == PlantShape.Part.INSIDE).count();
                helper.assertValueEqual(inside, 1L, "the tube of stop " + stop + " opens into the box at " + end);
            }
            Set<BlockPos> passed = new HashSet<>();
            BlockPos at = ends.getFirst();
            while (at != null) {
                passed.add(at);
                at = beside(tube, at).stream().filter(pos -> !passed.contains(pos)).findFirst().orElse(null);
            }
            helper.assertValueEqual(passed.size(), tube.size(), "blocks of tube the beam passes at stop " + stop);
        }
        helper.succeed();
    }

    private static List<BlockPos> beside(Set<BlockPos> tube, BlockPos pos) {
        return Direction.Plane.HORIZONTAL.stream().map(pos::relative).filter(tube::contains).toList();
    }

    /** The chamber and the rig at every stop, and at the smallest facing every way. */
    @GameTest(template = FIELD, timeoutTicks = 600)
    public static void theChamberAndTheRigStandAtEveryStopFacingEveryWay(GameTestHelper helper) {
        GameTestSequence sequence = helper.startSequence();
        for (ChemicalRecipe.Kind kind : List.of(GROWING, DRILLING)) {
            for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
                for (Rotation turn : stop == MIN_STOP ? Rotation.values() : new Rotation[]{Rotation.NONE}) {
                    stands(helper, sequence, kind, stop, turn);
                }
            }
        }
        sequence.thenSucceed();
    }

    /** The collider the same way: the smallest facing every way, the largest facing two of them. */
    @GameTest(template = RING, timeoutTicks = 600)
    public static void theColliderStandsAtEveryStopFacingEveryWay(GameTestHelper helper) {
        GameTestSequence sequence = helper.startSequence();
        for (Rotation turn : Rotation.values()) {
            stands(helper, sequence, COLLIDING, MIN_STOP, turn);
        }
        stands(helper, sequence, COLLIDING, 2, Rotation.NONE);
        stands(helper, sequence, COLLIDING, MAX_STOP, Rotation.NONE);
        stands(helper, sequence, COLLIDING, MAX_STOP, Rotation.CLOCKWISE_180);
        sequence.thenSucceed();
    }

    /**
     * Built with its controller turned: it stands and reads as its stop; every position of the box
     * takes the block the sheet has there and no other of the machine's blocks; one block of each
     * kind taken out ends it and put back it stands again; a block in its inside ends it too; and in the collider every block of tube
     * wears the piece of the beam that meets both of its neighbours.
     */
    private static void stands(GameTestHelper helper, GameTestSequence sequence, ChemicalRecipe.Kind kind, int stop, Rotation turn) {
        MultiblockPlan plan = MultiblockRigs.plan(kind, stop);
        Structure box = plan.box();
        Map<BlockPos, Block> laid = new HashMap<>();
        BlockPos low = null;
        for (BlockPos pos : BlockPos.betweenClosed(box.min(), box.max())) {
            Block block = plan.blockAt(box, pos);
            BlockPos turned = pos.rotate(turn);
            low = low == null ? turned : new BlockPos(Math.min(low.getX(), turned.getX()), Math.min(low.getY(), turned.getY()),
                    Math.min(low.getZ(), turned.getZ()));
            if (block != null) {
                laid.put(turned, block);
            }
        }
        BlockPos controller = CORNER.subtract(low);
        Direction front = turn.rotate(Direction.NORTH);
        String what = name(kind) + " stop " + stop + " facing " + front;
        Map<Block, BlockPos> one = new HashMap<>();
        laid.forEach((pos, block) -> one.merge(block, pos, (a, b) -> a.compareTo(b) > 0 ? a : b));
        one.remove(plan.block());
        sequence.thenExecute(() -> {
                    laid.forEach((pos, block) -> helper.setBlock(controller.offset(pos), block));
                    helper.setBlock(controller, plan.block().defaultBlockState().setValue(MultiblockControllerBlock.FACING, front));
                })
                .thenExecuteAfter(2, () -> {
                    ShapedPlantBlockEntity plant = (ShapedPlantBlockEntity) plant(helper, controller);
                    helper.assertTrue(plant.isFormed(), what + ": it stands");
                    helper.assertValueEqual(plant.stop(), stop, what + ": and reads as that stop");
                    helper.assertValueEqual(plant.maxBatch(), SHEET.get(kind).get(stop - 1).operations(), what + ": its operations at a time");
                    takesItsBlocksAndNoOther(helper, plant, what, laid);
                    if (kind == COLLIDING) {
                        theBeamMeetsUp(helper, controller, laid, what);
                    }
                });
        for (Map.Entry<Block, BlockPos> spot : one.entrySet()) {
            String block = BuiltInRegistries.BLOCK.getKey(spot.getKey()).getPath();
            sequence.thenExecute(() -> helper.setBlock(controller.offset(spot.getValue()), Blocks.COBBLESTONE))
                    .thenExecuteAfter(2, () -> {
                        helper.assertTrue(!plant(helper, controller).isFormed(), what + ": cobblestone for a " + block + " and it still stands");
                        helper.setBlock(controller.offset(spot.getValue()), spot.getKey());
                    })
                    .thenExecuteAfter(2, () -> helper.assertTrue(plant(helper, controller).isFormed(), what + ": the " + block + " put back, it stands"));
        }
        // A chamber's and a detector's inside is empty; a derrick has no inside, anything may stand between its legs.
        BlockPos[] inside = new BlockPos[1];
        sequence.thenExecute(() -> {
                    ShapedPlantBlockEntity plant = (ShapedPlantBlockEntity) plant(helper, controller);
                    Structure stands = plant.structure();
                    for (BlockPos pos : BlockPos.betweenClosed(stands.min(), stands.max())) {
                        if (plant.partAt(stands.min(), stands.max(), pos) == PlantShape.Part.INSIDE) {
                            inside[0] = pos.subtract(plant.getBlockPos());
                        }
                    }
                    helper.assertTrue(inside[0] != null == (kind != DRILLING), what + ": whether it has an inside");
                    if (inside[0] != null) {
                        helper.setBlock(controller.offset(inside[0]), Blocks.COBBLESTONE);
                    }
                })
                .thenExecuteAfter(2, () -> helper.assertValueEqual(plant(helper, controller).isFormed(), inside[0] == null,
                        what + ": whether it stands with cobblestone in its inside"))
                .thenExecute(() -> {
                    if (inside[0] != null) {
                        helper.setBlock(controller.offset(inside[0]), Blocks.AIR);
                    }
                    laid.keySet().forEach(pos -> helper.setBlock(controller.offset(pos), Blocks.AIR));
                });
    }

    private static void takesItsBlocksAndNoOther(GameTestHelper helper, ShapedPlantBlockEntity plant, String what,
                                                 Map<BlockPos, Block> laid) {
        Structure box = plant.structure();
        List<Block> blocks = List.of(ModBlocks.PRESSURE_CASING.get(), ModBlocks.EXTREME_TEMPERATURE_CASING.get(),
                ModBlocks.MACHINE_CASING.get(), ModBlocks.REACTOR_GLASS.get(), ModBlocks.DERRICK_FRAME.get(),
                ModBlocks.DRILL_PIPE.get(), ModBlocks.BEAM_MAGNET.get(), ModBlocks.BEAM_TUBE.get(), ModBlocks.DETECTOR.get());
        int walked = 0;
        for (BlockPos pos : BlockPos.betweenClosed(box.min(), box.max())) {
            Block wanted = laid.get(pos.subtract(plant.getBlockPos()));
            if (wanted == plant.getBlockState().getBlock()) {
                continue;
            }
            Requirement need = plant.requirementAt(box.min(), box.max(), pos);
            if (wanted == null) {
                helper.assertTrue(need == Requirement.FREE || need == Requirement.INTERIOR,
                        what + " at " + pos + ": the sheet has nothing there and the machine asks for " + need);
                continue;
            }
            for (Block block : blocks) {
                boolean taken = switch (need) {
                    case SHELL -> plant.isShell(block.defaultBlockState());
                    case SPECIAL -> plant.specialAccepts(box.min(), box.max(), pos, block.defaultBlockState());
                    default -> false;
                };
                helper.assertTrue(taken == (block == wanted), what + " at " + pos + ": " + block + (block == wanted
                        ? " belongs there and is refused" : " does not belong there and is taken") + ", the sheet has " + wanted);
            }
            walked++;
        }
        helper.assertValueEqual(walked, laid.size() - 1, what + ": positions walked");
    }

    /** Which two ways the beam goes in a piece: a bend is named for where it lies from the middle of its turn. */
    private static final Map<CoilPiece, Set<Direction>> GOES = Map.of(
            CoilPiece.RING_X, Set.of(Direction.WEST, Direction.EAST), CoilPiece.RING_Z, Set.of(Direction.NORTH, Direction.SOUTH),
            CoilPiece.CORNER_NE, Set.of(Direction.WEST, Direction.SOUTH), CoilPiece.CORNER_NW, Set.of(Direction.EAST, Direction.SOUTH),
            CoilPiece.CORNER_SE, Set.of(Direction.WEST, Direction.NORTH), CoilPiece.CORNER_SW, Set.of(Direction.EAST, Direction.NORTH));

    private static void theBeamMeetsUp(GameTestHelper helper, BlockPos controller, Map<BlockPos, Block> laid, String what) {
        int looked = 0;
        for (Map.Entry<BlockPos, Block> spot : laid.entrySet()) {
            if (spot.getValue() != ModBlocks.BEAM_TUBE.get()) {
                continue;
            }
            BlockState state = helper.getBlockState(controller.offset(spot.getKey()));
            helper.assertTrue(state.getValue(MultiblockCasingBlock.FORMED), what + ": the tube at " + spot.getKey() + " is part of it");
            Set<Direction> ways = GOES.get(state.getValue(CoilPiece.COIL));
            helper.assertTrue(ways != null, what + ": the tube at " + spot.getKey() + " shows no beam but " + state.getValue(CoilPiece.COIL));
            for (Direction way : ways) {
                BlockPos next = spot.getKey().relative(way);
                if (laid.get(next) == null) {
                    continue;
                }
                helper.assertTrue(laid.get(next) == ModBlocks.BEAM_TUBE.get(), what + ": the beam at " + spot.getKey() + " runs into a "
                        + laid.get(next));
                CoilPiece piece = helper.getBlockState(controller.offset(next)).getValue(CoilPiece.COIL);
                helper.assertTrue(GOES.getOrDefault(piece, Set.of()).contains(way.getOpposite()), what + ": the beam leaves "
                        + spot.getKey() + " to the " + way + " and the tube there is " + piece);
            }
            looked++;
        }
        helper.assertTrue(looked > 0, what + ": blocks of tube looked at");
    }

    // ------------------------------------------------------------------ what they make

    /**
     * Every recipe of the chamber in a chamber of its own at its smallest, given exactly what one
     * lot takes: exactly its results come out, nothing is left, and the window is measured while
     * the lot runs. A recipe added later is in this walk.
     */
    @GameTest(template = FIELD, timeoutTicks = 4500)
    public static void everyRecipeOfTheChamberGivesExactlyItsResults(GameTestHelper helper) {
        List<RecipeHolder<ChemicalRecipe>> recipes = recipes(helper, GROWING);
        helper.assertTrue(recipes.size() >= 6 && recipes.size() <= 16, "the chamber's recipes, all in one field: " + recipes.size());
        List<OneLot> lots = new ArrayList<>();
        for (int index = 0; index < recipes.size(); index++) {
            lots.add(new OneLot(helper, recipes.get(index), CORNER.offset(5 * (index % 4), 0, 5 * (index / 4)), MIN_STOP));
        }
        GameTestSequence sequence = helper.startSequence();
        sequence.thenExecute(() -> lots.forEach(OneLot::build)).thenExecuteAfter(2, () -> lots.forEach(OneLot::charge))
                .thenWaitUntil(() -> {
                    lots.forEach(OneLot::tick);
                    lots.forEach(OneLot::through);
                })
                .thenSucceed();
    }

    /**
     * Every recipe of the collider in the smallest ring that is fast enough for it: exactly its
     * results. And a ring that is not says so, with the beam it takes, and keeps its hands off
     * the charge.
     */
    @GameTest(template = RING, timeoutTicks = 12000)
    public static void everyRecipeOfTheColliderGivesExactlyItsResultsInTheRingItNeeds(GameTestHelper helper) {
        // What comes of everything else at the far right, and the black hole there, have their own tests (ColliderSpeedTests).
        List<RecipeHolder<ChemicalRecipe>> recipes = recipes(helper, COLLIDING).stream()
                .filter(holder -> holder.value().outcome() == ChemicalRecipe.Outcome.ITEMS).toList();
        helper.assertTrue(recipes.size() >= 4, "the collider's recipes: " + recipes.size());
        GameTestSequence sequence = helper.startSequence();
        Set<Integer> stops = new HashSet<>();
        for (RecipeHolder<ChemicalRecipe> holder : recipes) {
            int stop = MIN_STOP;
            while (ParticleColliderBlockEntity.topAt(stop) < holder.value().beam()) {
                helper.assertTrue(stop < MAX_STOP, holder.id() + " asks for " + holder.value().beam() + " TeV, which no ring gives");
                stop++;
            }
            stops.add(stop);
            OneLot lot = new OneLot(helper, holder, CORNER, stop);
            if (stop > MIN_STOP) {
                OneLot small = new OneLot(helper, holder, CORNER, stop - 1);
                sequence.thenExecute(small::build).thenExecuteAfter(2, small::charge)
                        .thenExecuteAfter(5, () -> {
                            ChemicalPlantBlockEntity plant = small.plant();
                            helper.assertValueEqual(plant.halt(), Halt.RING_TOO_SMALL, holder.id() + " in a ring too small: why it stands still");
                            helper.assertValueEqual(plant.haltNumber(), holder.value().beam(), holder.id() + ": the beam it says it takes");
                            helper.assertValueEqual(plant.lot(), 0, holder.id() + ": and it took nothing");
                            MachineFrameworkTests.assertWindowFits(helper, small.controller, holder.id() + " in a ring too small");
                            small.clear();
                        });
            }
            sequence.thenExecute(lot::build).thenExecuteAfter(2, lot::charge)
                    .thenWaitUntil(() -> {
                        lot.tick();
                        lot.through();
                    })
                    .thenExecute(lot::clear);
        }
        sequence.thenExecute(() -> helper.assertValueEqual(stops.size(), MAX_STOP, "every size of ring has something only it is fast enough for"))
                .thenSucceed();
    }

    /** One lot of a recipe in a plant of its own: what goes in, what has to come out. */
    private static final class OneLot {
        /** Ticks of its work a lot is watched for at most. */
        private static final int LONGEST_RUN = 1_000;
        private final GameTestHelper helper;
        private final RecipeHolder<ChemicalRecipe> holder;
        private final ChemicalRecipe recipe;
        private final BlockPos corner;
        private final int stop;
        private final MultiblockRigs.PlantHatches hatches;
        final BlockPos controller;
        private int lot;
        private boolean measured;
        /** What the window got wrong while the lot ran: a wait would only try again, and the lot would be through. */
        private @Nullable GameTestAssertException wrong;

        OneLot(GameTestHelper helper, RecipeHolder<ChemicalRecipe> holder, BlockPos corner, int stop) {
            this.helper = helper;
            this.holder = holder;
            this.recipe = holder.value();
            this.corner = corner;
            this.stop = stop;
            this.hatches = MultiblockRigs.PlantHatches.of(corner, recipe.kind(), stop);
            this.controller = MultiblockRigs.plantController(corner, recipe.kind(), stop);
        }

        ChemicalPlantBlockEntity plant() {
            return NewMachineTests.plant(helper, controller);
        }

        /** How many slots the products of so many operations take. */
        private int slots(int operations) {
            return recipe.results().stream().mapToInt(result -> Math.ceilDiv(result.getCount() * operations, result.getMaxStackSize())).sum();
        }

        void build() {
            NewMachineTests.build(helper, corner, recipe.kind(), stop, true);
            MultiblockRigs.collideAt(helper, controller, recipe.beam());
            int most = recipe.fluidIngredients().stream().mapToInt(SizedFluidIngredient::amount).sum()
                    * SHEET.get(recipe.kind()).get(stop - 1).operations();
            for (MachineTier tier : MachineTier.values()) {
                if (most > 0 && most > hatch(helper, hatches.fluidIn()).tank().getCapacity()) {
                    helper.setBlock(hatches.fluidIn(), ModBlocks.hatch(HatchKind.FLUID, HatchDirection.INPUT, tier).get());
                }
            }
        }

        void charge() {
            helper.assertTrue(plant().isFormed(), holder.id() + ": its machine stands with its hatches in the casing");
            lot = plant().maxBatch();
            // What does not stack takes a slot each, and the machine makes no more than its output hatch has room for.
            while (slots(lot) > hatch(helper, hatches.itemOut()).items().getSlots()) {
                lot--;
            }
            for (SizedIngredient ingredient : recipe.ingredients()) {
                put(helper, hatches.itemIn(), ingredient.getItems()[0].getItem(), ingredient.count() * lot);
            }
            for (SizedFluidIngredient ingredient : recipe.fluidIngredients()) {
                int took = hatch(helper, hatches.fluidIn()).tank().fill(new FluidStack(EnergyBalanceTests.source(ingredient),
                        ingredient.amount() * lot), IFluidHandler.FluidAction.EXECUTE);
                helper.assertValueEqual(took, ingredient.amount() * lot, holder.id() + ": the input tank takes its fluid");
            }
        }

        void tick() {
            ChemicalPlantBlockEntity plant = plant();
            plant.energyStorage().setEnergy(plant.energyStorage().capacity());
            if (!measured && plant.lot() > 0) {
                measured = true;
                try {
                    helper.assertValueEqual(plant.lot(), lot, holder.id() + ": the lot it takes");
                    MachineFrameworkTests.assertWindowFits(helper, controller, holder.id() + " running");
                } catch (GameTestAssertException failed) {
                    wrong = failed;
                }
                if (recipe.ticks() > LONGEST_RUN) {
                    // What is left of it is what the others take in all.
                    load(helper, controller, tag -> tag.putInt("Progress",
                            (int) (ChemicalPlantBlockEntity.WHOLE_OPERATION * (1 - LONGEST_RUN / (double) recipe.ticks()))));
                }
            }
        }

        void through() {
            if (wrong != null) {
                throw wrong;
            }
            ItemStack result = recipe.results().getFirst();
            helper.assertValueEqual(contents(helper, hatches.itemOut()),
                    Map.of(result.getItem(), result.getCount() * lot), holder.id() + ": in the output hatch");
            helper.assertTrue(measured, holder.id() + ": its window was measured while the lot ran");
            helper.assertValueEqual(plant().lot(), 0, holder.id() + ": the lot is through");
            helper.assertValueEqual(plant().inputItems().count(), 0, holder.id() + ": every item it was given was taken");
            if (hatches.fluidIn() != null) {
                helper.assertValueEqual(hatch(helper, hatches.fluidIn()).tank().getFluidAmount(), 0, holder.id() + ": and every millibucket");
            }
        }

        void clear() {
            emptyHatches(helper, hatches);
            Structure box = MultiblockRigs.plan(recipe.kind(), stop).box();
            for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(box.max().subtract(box.min())))) {
                helper.setBlock(pos, Blocks.AIR);
            }
        }
    }

    // ------------------------------------------------------------------ the chamber wants quiet

    /**
     * A chamber that redstone holds stands still, and so does its growth: a piston beside it threw a lot back that nothing was
     * growing. Let go, the same piston does.
     */
    @GameTest(template = FIELD, timeoutTicks = 900)
    public static void aChamberThatIsHeldIsNotShaken(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.plantController(CORNER, GROWING, MIN_STOP);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, GROWING, MIN_STOP);
        BlockPos piston = new BlockPos(1, 1, 8);
        double[] before = new double[1];
        helper.startSequence()
                .thenExecute(() -> {
                    build(helper, CORNER, GROWING, MIN_STOP, true);
                    helper.setBlock(piston, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.UP));
                })
                .thenExecuteAfter(2, () -> {
                    put(helper, hatches.itemIn(), Items.QUARTZ, 2);
                    put(helper, hatches.itemIn(), item("lead_dust"), 2);
                    put(helper, hatches.itemIn(), item("tungsten_dust"), 2);
                    fill(helper, hatches.fluidIn(), new FluidStack(ModFluids.THERMAL_BRINE.source().get(), 100));
                })
                .thenWaitUntil(() -> {
                    power(helper, controller);
                    helper.assertTrue(plant(helper, controller).progressFraction() >= 0.4, "it is well grown");
                })
                .thenExecute(() -> {
                    listening(helper, controller);
                    plant(helper, controller).setRedstoneMode(RedstoneMode.WITH_SIGNAL);
                    before[0] = plant(helper, controller).progressFraction();
                    helper.setBlock(piston.north(), Blocks.REDSTONE_BLOCK);
                })
                .thenExecuteAfter(4, () -> {
                    double now = plant(helper, controller).progressFraction();
                    helper.assertTrue(now >= before[0], String.format(Locale.ROOT,
                            "a piston beside a chamber that redstone holds set its growth back from %.3f to %.3f", before[0], now));
                    plant(helper, controller).setRedstoneMode(RedstoneMode.ALWAYS);
                    power(helper, controller);
                    listening(helper, controller);
                    helper.setBlock(piston.north(), Blocks.AIR);
                })
                .thenExecuteAfter(4, () -> helper.assertTrue(plant(helper, controller).progressFraction() < before[0],
                        "the rig: the same piston shakes it once it is let go"))
                .thenSucceed();
    }

    /**
     * A piston, an explosion, a falling block landing and a Drilling Rig at work each set the
     * growth back by a tenth of the whole, a second one straight after does not, and neither a
     * lever nor a block put down does anything. Nothing that went in is lost by it, and the
     * window says so while it is fresh.
     */
    @GameTest(template = FIELD, timeoutTicks = 1600)
    public static void whatShakesAChamberSetsItsGrowthBackAndNothingElseDoes(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.plantController(CORNER, GROWING, MIN_STOP);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, GROWING, MIN_STOP);
        BlockPos piston = new BlockPos(1, 1, 8);
        BlockPos lever = new BlockPos(4, 1, 8);
        // The template's floor is at 1, so it lands three blocks further down.
        BlockPos sand = new BlockPos(7, 5, 8);
        BlockPos rigCorner = new BlockPos(12, 1, 8);
        Vec3 blast = helper.absoluteVec(new Vec3(10.5, 2.5, 3.5));
        double set = ServerConfig.CHAMBER_SHAKE_PERCENT.get() / 100.0;
        double[] before = new double[1];
        Runnable keep = () -> power(helper, controller);
        GameTestSequence sequence = helper.startSequence();
        sequence.thenExecute(() -> {
                    build(helper, CORNER, GROWING, MIN_STOP, true);
                    helper.setBlock(piston, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.UP));
                    helper.setBlock(lever, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE,
                            net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
                })
                .thenExecuteAfter(2, () -> {
                    // The recipe that takes longest, so all of this is one lot's.
                    put(helper, hatches.itemIn(), Items.QUARTZ, 2);
                    put(helper, hatches.itemIn(), item("lead_dust"), 2);
                    put(helper, hatches.itemIn(), item("tungsten_dust"), 2);
                    fill(helper, hatches.fluidIn(), new FluidStack(ModFluids.THERMAL_BRINE.source().get(), 100));
                })
                .thenWaitUntil(() -> {
                    keep.run();
                    helper.assertTrue(plant(helper, controller).progressFraction() >= 0.65, "it is well grown");
                })
                .thenExecute(() -> {
                    listening(helper, controller);
                    GrowthChamberBlockEntity chamber = EnergyBalanceTests.at(helper, controller, GrowthChamberBlockEntity.class);
                    helper.assertTrue(!chamber.shake(helper.getLevel().getGameTime(), 0) && chamber.note() == Note.NONE,
                            "where a shake costs nothing there is nothing to say about one");
                });
        Consumer<String> setBack = what -> {
            double now = plant(helper, controller).progressFraction();
            double dropped = before[0] - now;
            helper.assertTrue(dropped > set - 0.02 && dropped <= set + 1e-6, String.format(Locale.ROOT,
                    "%s sets the growth back by %.0f %%: it went from %.3f to %.3f", what, set * 100, before[0], now));
            helper.assertValueEqual(plant(helper, controller).note(), Note.SHAKEN, what + ": the window says it was shaken");
            helper.assertValueEqual(plant(helper, controller).lot(), 2, what + ": and the lot is still there");
        };
        Runnable hush = () -> {
            keep.run();
            listening(helper, controller);
            before[0] = plant(helper, controller).progressFraction();
            helper.assertValueEqual(plant(helper, controller).note(), Note.NONE, "nothing to say while it is quiet");
        };
        sequence.thenExecute(() -> {
                    hush.run();
                    helper.setBlock(piston.north(), Blocks.REDSTONE_BLOCK);
                })
                .thenExecuteAfter(3, () -> {
                    setBack.accept("a piston");
                    MachineFrameworkTests.assertWindowFits(helper, controller, "a chamber just shaken");
                    // Pulled back a moment later: one shake, not two.
                    before[0] = plant(helper, controller).progressFraction();
                    keep.run();
                    helper.setBlock(piston.north(), Blocks.AIR);
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(plant(helper, controller).progressFraction() > before[0], "a second shake straight after changes nothing");
                    // Out once more with nobody listening, so the way back is heard alone.
                    load(helper, controller, tag -> tag.putLong("QuietUntil", helper.getLevel().getGameTime() + 1_000));
                    helper.setBlock(piston.north(), Blocks.REDSTONE_BLOCK);
                })
                .thenExecuteAfter(4, () -> {
                    hush.run();
                    helper.setBlock(piston.north(), Blocks.AIR);
                })
                .thenExecuteAfter(3, () -> {
                    setBack.accept("a piston pulled back");
                    hush.run();
                    helper.getLevel().explode(null, blast.x, blast.y, blast.z, 0.5f, Level.ExplosionInteraction.NONE);
                    setBack.accept("an explosion");
                    hush.run();
                    helper.pullLever(lever);
                    helper.setBlock(lever.east(), Blocks.STONE);
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(plant(helper, controller).progressFraction() > before[0], "a lever and a block put down change nothing");
                    hush.run();
                    helper.setBlock(sand, Blocks.SAND);
                })
                .thenWaitUntil(() -> helper.assertBlockPresent(Blocks.SAND, sand.below(3)))
                .thenExecute(() -> {
                    double now = plant(helper, controller).progressFraction();
                    helper.assertTrue(before[0] - now > set - 0.05, "sand landing sets the growth back: " + before[0] + " to " + now);
                    build(helper, rigCorner, DRILLING, MIN_STOP, true);
                })
                .thenExecuteAfter(2, () -> {
                    fill(helper, MultiblockRigs.PlantHatches.of(rigCorner, DRILLING, MIN_STOP).fluidIn(),
                            new FluidStack(ModFluids.DRILLING_MUD.source().get(), 1_000));
                    hush.run();
                    power(helper, MultiblockRigs.plantController(rigCorner, DRILLING, MIN_STOP));
                })
                .thenWaitUntil(() -> {
                    keep.run();
                    power(helper, MultiblockRigs.plantController(rigCorner, DRILLING, MIN_STOP));
                    helper.assertTrue(plant(helper, controller).note() == Note.SHAKEN, "a Drilling Rig at work shakes it");
                })
                .thenExecute(() -> helper.assertTrue(plant(helper, controller).lot() == 2, "and the lot is still there"))
                .thenSucceed();
    }

    /** Awake to the next shake, whatever another test's piston has just done to it. */
    private static void listening(GameTestHelper helper, BlockPos controller) {
        load(helper, controller, tag -> tag.putLong("QuietUntil", 0));
    }

    // ------------------------------------------------------------------ the rig

    /**
     * A rig drills down before it brings anything up, a block a second at its usual FE, from its
     * floor to the bottom of the world; no block below it is touched, and the window counts the
     * blocks. Broken and placed again it starts at the top.
     */
    @GameTest(template = FIELD, timeoutTicks = 1200)
    public static void aRigDrillsDownFirstABlockASecond(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.plantController(CORNER, DRILLING, MIN_STOP);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, DRILLING, MIN_STOP);
        BlockPos pipe = CORNER.offset(2, -1, 2);
        int perBlock = ServerConfig.RIG_TICKS_PER_BLOCK.get();
        int[] all = new int[1];
        int[] ticks = new int[1];
        long[] paid = new long[1];
        BlockState[] below = new BlockState[1];
        helper.startSequence()
                .thenExecute(() -> build(helper, CORNER, DRILLING, MIN_STOP, false))
                .thenExecuteAfter(2, () -> {
                    fill(helper, hatches.fluidIn(), new FluidStack(ModFluids.DRILLING_MUD.source().get(), 1_000));
                    DrillingRigBlockEntity rig = rig(helper, controller);
                    helper.assertTrue(rig.isFormed(), "the rig stands");
                    all[0] = rig.depthToBedrock();
                    helper.assertValueEqual(all[0], helper.absolutePos(CORNER).getY() - helper.getLevel().getMinBuildHeight(),
                            "blocks between its floor and the bottom of the world");
                    helper.assertTrue(all[0] > 0 && all[0] < 40, "few enough to wait for: " + all[0]);
                    helper.assertValueEqual(rig.depth(), 0, "a fresh one has drilled nothing");
                    below[0] = helper.getBlockState(pipe);
                    rig.energyStorage().setEnergy(rig.energyStorage().capacity());
                    paid[0] = rig.energyStorage().stored();
                    rig.wake();
                })
                .thenWaitUntil(() -> {
                    DrillingRigBlockEntity rig = rig(helper, controller);
                    helper.assertTrue(rig.isWorking() && rig.depth() == 1, "the first block is drilled");
                })
                .thenExecute(() -> {
                    DrillingRigBlockEntity rig = rig(helper, controller);
                    paid[0] -= rig.energyStorage().stored();
                    helper.assertValueEqual(paid[0], (long) perBlock * rig.energyPerOperationTick(), "FE the first block cost");
                    helper.assertValueEqual(rig.note(), Note.DRILLING_DOWN, "what the window says on the way");
                    helper.assertTrue(rig.noteFirst() == 1 && rig.noteSecond() == all[0], "one block of " + all[0] + ", not "
                            + rig.noteFirst() + " of " + rig.noteSecond());
                    helper.assertValueEqual(rig.lot(), 0, "and it has taken no mud yet");
                    MachineFrameworkTests.assertWindowFits(helper, controller, "a rig on its way down");
                })
                .thenExecuteFor((perBlock) * 2, () -> {
                    ticks[0]++;
                    rig(helper, controller).energyStorage().setEnergy(rig(helper, controller).energyStorage().capacity());
                })
                .thenExecute(() -> helper.assertValueEqual(rig(helper, controller).depth(), Math.min(all[0], 1 + ticks[0] / perBlock),
                        "blocks drilled " + ticks[0] + " ticks later"))
                .thenWaitUntil(() -> {
                    power(helper, controller);
                    helper.assertTrue(rig(helper, controller).lot() > 0, "at the bottom it takes its first mud");
                })
                .thenExecute(() -> {
                    helper.assertValueEqual(rig(helper, controller).depth(), all[0], "having drilled all the way");
                    helper.assertTrue(helper.getBlockState(pipe) == below[0], "and touched no block");
                    helper.setBlock(controller, Blocks.AIR);
                    helper.setBlock(controller, ModBlocks.DRILLING_RIG.get().defaultBlockState()
                            .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                    helper.assertValueEqual(rig(helper, controller).depth(), 0, "a rig placed again starts at the top");
                })
                .thenSucceed();
    }

    /**
     * What comes up is the chunk's own four ores in turn: twenty lots bring up each exactly as
     * often as its share, and nothing else.
     */
    @GameTest(template = FIELD, timeoutTicks = 2400)
    public static void aRigBringsUpItsChunksOresEachAsOftenAsItsShare(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.plantController(CORNER, DRILLING, MIN_STOP);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, DRILLING, MIN_STOP);
        Map<Item, Integer> expected = new HashMap<>();
        Map<Item, Integer> up = new HashMap<>();
        boolean[] given = new boolean[1];
        helper.startSequence()
                .thenExecute(() -> build(helper, CORNER, DRILLING, MIN_STOP, true))
                .thenExecuteAfter(2, () -> {
                    DrillingRigBlockEntity rig = rig(helper, controller);
                    List<ChunkOres.Ore> ores = ChunkOres.under(helper.getLevel(), rig.chunkBelow());
                    helper.assertValueEqual(ores.stream().map(ChunkOres.Ore::share).toList(), ChunkOres.shippedShares(), "the shares of a chunk's ores");
                    for (ChunkOres.Ore ore : ores) {
                        ItemStack result = ore.recipe().value().results().getFirst();
                        expected.merge(result.getItem(), result.getCount() * ore.share() / 5, Integer::sum);
                    }
                    helper.assertValueEqual(expected.size(), 4, "different ores under this chunk");
                    // Fast, and one at a time: the order is what is read.
                    EnergyBalanceTests.fit(rig, true);
                    rig.upgradeInventory().setStackInSlot(dev.symo.actualgenerators.machine.UpgradeType.STACK.ordinal(), ItemStack.EMPTY);
                })
                .thenWaitUntil(() -> {
                    power(helper, controller);
                    // Mud for twenty lots and no more.
                    if (!given[0]) {
                        given[0] = true;
                        fill(helper, hatches.fluidIn(), new FluidStack(ModFluids.DRILLING_MUD.source().get(), 20 * mudALot(helper)));
                    }
                    up.clear();
                    up.putAll(contents(helper, hatches.itemOut()));
                    helper.assertTrue(hatch(helper, hatches.fluidIn()).tank().isEmpty() && rig(helper, controller).lot() == 0
                            && !up.isEmpty(), "the mud of twenty lots is used up");
                })
                .thenExecute(() -> helper.assertValueEqual(up, expected, "what twenty lots brought up"))
                .thenSucceed();
    }

    /**
     * What lies under a chunk, over four hundred of them: up to four different ores, every one
     * from a recipe of the chunk's own dimension, the same whenever it is asked, more often the
     * ones that weigh more; the Nether has its own two and the End none.
     */
    @GameTest(template = EMPTY)
    public static void everyChunkHasOresOfItsOwnDimension(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Map<String, Integer> found = new TreeMap<>();
        Set<List<String>> kinds = new HashSet<>();
        for (int x = 0; x < 20; x++) {
            for (int z = 0; z < 20; z++) {
                List<ChunkOres.Ore> ores = ChunkOres.under(level, new ChunkPos(x, z));
                List<String> names = ores.stream().map(ore -> ore.recipe().id().getPath()).toList();
                helper.assertTrue(ores.size() == 4 && new HashSet<>(names).size() == 4, "four different ores at " + x + ", " + z + ": " + names);
                for (ChunkOres.Ore ore : ores) {
                    helper.assertTrue(ore.recipe().value().vein().dimensions().contains(level.dimension().location()),
                            ore.recipe().id() + " lies in another dimension");
                }
                helper.assertValueEqual(ChunkOres.under(level, new ChunkPos(x, z)).stream().map(ore -> ore.recipe().id().getPath()).toList(),
                        names, "asked again");
                names.forEach(name -> found.merge(name, 1, Integer::sum));
                kinds.add(names);
            }
        }
        int overworld = (int) recipes(helper, DRILLING).stream()
                .filter(holder -> holder.value().vein().dimensions().contains(Level.OVERWORLD.location())).count();
        helper.assertValueEqual(found.size(), overworld, "ores found over four hundred chunks: " + found);
        helper.assertTrue(kinds.size() > 200, "chunks differ: " + kinds.size() + " mixes in four hundred");
        helper.assertTrue(found.get("drilling/iron") > found.get("drilling/wolframite"), "iron weighs more than wolframite: " + found);
        ServerLevel nether = level.getServer().getLevel(Level.NETHER);
        ServerLevel end = level.getServer().getLevel(Level.END);
        helper.assertTrue(nether != null && end != null, "the test server has a Nether and an End");
        helper.assertValueEqual(ChunkOres.under(nether, new ChunkPos(3, 4)).stream().map(ore -> ore.recipe().id().getPath()).sorted().toList(),
                List.of("drilling/gold", "drilling/quartz"), "ores of the Nether");
        helper.assertTrue(ChunkOres.under(end, new ChunkPos(3, 4)).isEmpty(), "and none in the End");
        helper.succeed();
    }

    /**
     * Two rigs with their pipes in one chunk bring up together what one would, each lot twice as
     * long at half the FE a tick, and say so; two whose pipes go down in different chunks know
     * nothing of each other.
     */
    @GameTest(template = FIELD, timeoutTicks = 1200)
    public static void rigsOverOneChunkShareWhatOneWouldBringUp(GameTestHelper helper) {
        // Seventeen blocks apart is never one chunk; six apart is one, on the right side.
        BlockPos far = CORNER.offset(17, 0, 0);
        BlockPos middle = CORNER.offset(8, 0, 9);
        BlockPos[] near = new BlockPos[1];
        BlockPos first = MultiblockRigs.plantController(middle, DRILLING, MIN_STOP);
        GameTestSequence sequence = helper.startSequence();
        sequence.thenExecute(() -> {
                    build(helper, CORNER, DRILLING, MIN_STOP, true);
                    build(helper, far, DRILLING, MIN_STOP, true);
                })
                .thenExecuteAfter(2, () -> List.of(CORNER, far).forEach(corner -> mud(helper, corner)))
                .thenExecuteFor(150, () -> List.of(CORNER, far).forEach(corner ->
                        power(helper, MultiblockRigs.plantController(corner, DRILLING, MIN_STOP))))
                .thenExecute(() -> {
                    for (BlockPos corner : List.of(CORNER, far)) {
                        DrillingRigBlockEntity rig = rig(helper, MultiblockRigs.plantController(corner, DRILLING, MIN_STOP));
                        helper.assertTrue(rig.isWorking() && rig.lot() > 0, "a rig at work over a chunk of its own");
                        helper.assertValueEqual(rig.duration(), ticksALot(helper), "takes its recipe's ticks");
                        helper.assertValueEqual(rig.note(), Note.NONE, "and shares with nobody");
                        clear(helper, corner, DRILLING, MIN_STOP);
                    }
                    build(helper, middle, DRILLING, MIN_STOP, true);
                    near[0] = besideInOneChunk(helper, middle);
                    build(helper, near[0], DRILLING, MIN_STOP, true);
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertValueEqual(rig(helper, first).chunkBelow(), rig(helper, MultiblockRigs.plantController(near[0], DRILLING, MIN_STOP))
                            .chunkBelow(), "the rig: both pipes in one chunk");
                    mud(helper, middle);
                    mud(helper, near[0]);
                })
                .thenWaitUntil(() -> {
                    for (BlockPos corner : List.of(middle, near[0])) {
                        BlockPos controller = MultiblockRigs.plantController(corner, DRILLING, MIN_STOP);
                        power(helper, controller);
                        helper.assertTrue(rig(helper, controller).lot() > 0, "both at work on their first lots");
                    }
                })
                // The first lots may have started before the other was at work, and end at once; the next ones know.
                .thenExecute(() -> List.of(middle, near[0]).forEach(corner -> load(helper, MultiblockRigs.plantController(corner, DRILLING, MIN_STOP),
                        tag -> tag.putInt("Progress", 99_000_000))))
                .thenExecuteFor(60, () -> {
                    power(helper, first);
                    power(helper, MultiblockRigs.plantController(near[0], DRILLING, MIN_STOP));
                })
                .thenExecute(() -> {
                    for (BlockPos corner : List.of(middle, near[0])) {
                        BlockPos controller = MultiblockRigs.plantController(corner, DRILLING, MIN_STOP);
                        DrillingRigBlockEntity rig = rig(helper, controller);
                        helper.assertValueEqual(rig.duration(), 2 * ticksALot(helper), "two over one chunk take twice as long each");
                        helper.assertValueEqual(-rig.displayedEnergyRate(), rig.energyPerOperationTick() / 2, "at half the FE a tick");
                        helper.assertValueEqual(rig.note(), Note.SHARED, "and say so");
                        helper.assertValueEqual(rig.noteFirst(), 2, "by how many");
                        MachineFrameworkTests.assertWindowFits(helper, controller, "a rig that shares its chunk");
                    }
                })
                .thenSucceed();
    }

    /**
     * A rig held by redstone with a batch half done is still one of the rigs over its chunk: the
     * other's next batch is shared with it. Two rigs held in turn while the other began would each
     * have run at full pace.
     */
    @GameTest(template = FIELD, timeoutTicks = 1200)
    public static void aRigHeldWithABatchHalfDoneIsStillSharedWith(GameTestHelper helper) {
        BlockPos middle = CORNER.offset(8, 0, 9);
        BlockPos held = MultiblockRigs.plantController(middle, DRILLING, MIN_STOP);
        BlockPos[] near = new BlockPos[1];
        helper.startSequence()
                .thenExecute(() -> {
                    build(helper, middle, DRILLING, MIN_STOP, true);
                    near[0] = besideInOneChunk(helper, middle);
                    build(helper, near[0], DRILLING, MIN_STOP, true);
                })
                .thenExecuteAfter(2, () -> mud(helper, middle))
                .thenWaitUntil(() -> {
                    power(helper, held);
                    helper.assertTrue(rig(helper, held).lot() > 0 && rig(helper, held).progressFraction() > 0.2, "the first is at work");
                })
                .thenExecute(() -> rig(helper, held).setRedstoneMode(dev.symo.actualgenerators.machine.RedstoneMode.WITH_SIGNAL))
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(!rig(helper, held).isWorking() && rig(helper, held).lot() > 0, "the rig: held, its batch half done");
                    mud(helper, near[0]);
                })
                .thenWaitUntil(() -> {
                    BlockPos other = MultiblockRigs.plantController(near[0], DRILLING, MIN_STOP);
                    power(helper, other);
                    rig(helper, other).wake();
                    helper.assertTrue(rig(helper, other).lot() > 0, "the second begins a batch");
                })
                .thenExecute(() -> {
                    DrillingRigBlockEntity rig = rig(helper, MultiblockRigs.plantController(near[0], DRILLING, MIN_STOP));
                    helper.assertValueEqual(rig.duration(), 2 * ticksALot(helper), "ticks of a batch beside a rig that is held");
                    helper.assertValueEqual(rig.noteFirst(), 2, "rigs it says share the chunk");
                })
                .thenSucceed();
    }

    /** The corner of a second smallest rig, six blocks to the side, whose pipe goes down in the first one's chunk. */
    private static BlockPos besideInOneChunk(GameTestHelper helper, BlockPos corner) {
        int pipe = helper.absolutePos(corner.offset(2, 0, 2)).getX() & 15;
        boolean up = helper.absolutePos(corner.offset(3, 0, 2)).getX() > helper.absolutePos(corner.offset(2, 0, 2)).getX();
        return corner.offset((pipe <= 7) == up ? 6 : -6, 0, 0);
    }

    /**
     * Which ore comes next is kept through a load in the middle of a batch: a rig in a chunk that
     * was loaded again more often than it finished a batch brought up the first ore for good.
     */
    @GameTest(template = FIELD, timeoutTicks = 800)
    public static void aRigLoadedInTheMiddleOfABatchGoesOnWithTheNextOre(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.plantController(CORNER, DRILLING, MIN_STOP);
        int turn = 7;
        helper.startSequence()
                .thenExecute(() -> build(helper, CORNER, DRILLING, MIN_STOP, true))
                .thenExecuteAfter(2, () -> {
                    load(helper, controller, tag -> tag.putInt("Turn", turn));
                    fill(helper, MultiblockRigs.PlantHatches.of(CORNER, DRILLING, MIN_STOP).fluidIn(),
                            new FluidStack(ModFluids.DRILLING_MUD.source().get(), mudALot(helper)));
                })
                .thenWaitUntil(() -> {
                    power(helper, controller);
                    helper.assertTrue(rig(helper, controller).lot() > 0 && rig(helper, controller).progressFraction() > 0.2, "a batch under way");
                })
                .thenExecute(() -> Saves.reload(helper, controller))
                .thenWaitUntil(() -> {
                    power(helper, controller);
                    helper.assertValueEqual(rig(helper, controller).lot(), 0, "batches left after the one it was loaded in");
                })
                .thenExecute(() -> helper.assertValueEqual(rig(helper, controller).saveWithoutMetadata(helper.getLevel().registryAccess())
                        .getInt("Turn"), turn + 1, "the ore whose turn it is"))
                .thenSucceed();
    }

    /**
     * Every drilling recipe the mod ships is something a rig can bring up, and a data pack's that
     * asks for an item, gives a fluid, gives nothing or takes no mud is none: a rig whose turn came
     * to one of those stood still for good.
     */
    @GameTest(template = EMPTY)
    public static void aRecipeARigHasNoDoorForIsNoOreOfAnyChunk(GameTestHelper helper) {
        List<RecipeHolder<ChemicalRecipe>> shipped = recipes(helper, DRILLING);
        helper.assertTrue(!shipped.isEmpty(), "there are drilling recipes");
        for (RecipeHolder<ChemicalRecipe> holder : shipped) {
            helper.assertTrue(ChunkOres.canBringUp(holder.value()), holder.id() + " is an ore a rig brings up");
        }
        ChemicalRecipe good = shipped.getFirst().value();
        List<SizedIngredient> item = List.of(SizedIngredient.of(Items.STICK, 1));
        List<FluidStack> fluid = List.of(new FluidStack(ModFluids.DRILLING_MUD.source().get(), 10));
        Map<String, ChemicalRecipe> bad = Map.of(
                "one that asks for an item", new ChemicalRecipe(DRILLING, item, good.fluidIngredients(), good.results(), List.of(), 200, 0, good.vein()),
                "one that gives a fluid", new ChemicalRecipe(DRILLING, List.of(), good.fluidIngredients(), good.results(), fluid, 200, 0, good.vein()),
                "one that gives nothing", new ChemicalRecipe(DRILLING, List.of(), good.fluidIngredients(), List.of(), List.of(), 200, 0, good.vein()),
                "one that takes no mud", new ChemicalRecipe(DRILLING, List.of(), List.of(), good.results(), List.of(), 200, 0, good.vein()),
                "one that lies nowhere", new ChemicalRecipe(DRILLING, List.of(), good.fluidIngredients(), good.results(), List.of(), 200, 0, null));
        List<String> taken = bad.entrySet().stream().filter(entry -> ChunkOres.canBringUp(entry.getValue())).map(Map.Entry::getKey).sorted().toList();
        helper.assertTrue(taken.isEmpty(), "counted as an ore: " + String.join(", ", taken));
        // And no chunk has one: four recipes are what a chunk draws, and here the only good one stands among five bad.
        List<RecipeHolder<ChemicalRecipe>> mixed = new ArrayList<>(List.of(shipped.getFirst()));
        bad.forEach((name, recipe) -> mixed.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, name.replace(' ', '_')), recipe)));
        for (int x = 0; x < 20; x++) {
            helper.assertValueEqual(ChunkOres.among(mixed, good.vein().dimensions().getFirst(), 5, new ChunkPos(x, 0)).stream()
                    .map(ore -> ore.recipe().id().getPath()).toList(), List.of(shipped.getFirst().id().getPath()), "the ores of a chunk among recipes no rig can run");
        }
        helper.succeed();
    }

    /** What one batch of one takes, the same for every ore ({@link OreMapTests#theSmallestMudMakerKeepsTheLargestRigInMud}). */
    static int mudALot(GameTestHelper helper) {
        return recipes(helper, DRILLING).getFirst().value().fluidIngredients().getFirst().amount();
    }

    private static int ticksALot(GameTestHelper helper) {
        return recipes(helper, DRILLING).getFirst().value().ticks();
    }

    private static void mud(GameTestHelper helper, BlockPos corner) {
        fill(helper, MultiblockRigs.PlantHatches.of(corner, DRILLING, MIN_STOP).fluidIn(),
                new FluidStack(ModFluids.DRILLING_MUD.source().get(), 4_000));
    }

    // ------------------------------------------------------------------ the beam

    /**
     * Without power the batch waits and loses nothing, while its particle slows down. Once there is power again the batch goes on where it was,
     * and the particle is back where the batch is within two seconds, without the batch waiting for it: it takes the ticks of one that was never cut off, in the
     * middle of the climb and near its end.
     */
    @GameTest(template = FIELD, timeoutTicks = 1400)
    public static void aRingWithoutPowerLosesNothingAndItsParticleCatchesUp(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.plantController(CORNER, COLLIDING, MIN_STOP);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, COLLIDING, MIN_STOP);
        int[] paid = new int[1];
        BeamSpeed[] before = new BeamSpeed[1];
        double[] done = new double[1];
        Runnable driven = () -> {
            power(helper, controller);
            ring(helper, controller).wake();
            paid[0] += ring(helper, controller).displayedEnergyRate() < 0 ? 1 : 0;
        };
        GameTestSequence sequence = helper.startSequence()
                .thenExecute(() -> build(helper, CORNER, COLLIDING, MIN_STOP, false))
                .thenExecuteAfter(40, () -> {
                    put(helper, hatches.itemIn(), item("lead_ingot"), 1);
                    put(helper, hatches.itemIn(), item("nickel_ingot"), 1);
                });
        for (double until : new double[]{0.4, 0.96}) {
            sequence.thenWaitUntil(() -> {
                        driven.run();
                        helper.assertTrue(ring(helper, controller).progressFraction() >= until, "it gets as far as " + until);
                    })
                    .thenExecute(() -> {
                        ParticleColliderBlockEntity ring = ring(helper, controller);
                        before[0] = ring.particle();
                        done[0] = ring.progressFraction();
                        ring.energyStorage().setEnergy(0);
                    })
                    .thenExecuteAfter(1, () -> before[0] = ring(helper, controller).particle())
                    .thenExecuteFor(60, () -> {
                        BeamSpeed now = ring(helper, controller).particle();
                        helper.assertTrue(now.now() <= before[0].now(), "without power it slows down: " + now + " after " + before[0]);
                        before[0] = now;
                    })
                    .thenExecute(() -> {
                        ParticleColliderBlockEntity ring = ring(helper, controller);
                        helper.assertTrue(ring.progressFraction() == done[0], "a batch without power is " + ring.progressFraction() + " done, before it was " + done[0]);
                        helper.assertTrue(before[0].now() < 0.8 * before[0].way() / 1000 * 103, "the rig: its particle has become slow, " + before[0]);
                        helper.assertTrue(ring.note() == Note.BEAM_TOO_SLOW, "the window says what it has to come to");
                        MachineFrameworkTests.assertWindowFits(helper, controller, "a ring cut off at " + until);
                    });
            if (until < 0.9) {
                // A save in between, twice: what is read is what was written.
                sequence.thenExecute(() -> {
                            BeamSpeed stood = ring(helper, controller).particle();
                            load(helper, controller, tag -> {
                            });
                            helper.assertValueEqual(ring(helper, controller).particle(), stood, "the particle of a ring that was saved and loaded");
                        })
                        .thenExecuteFor(41, driven)
                        .thenExecuteAfter(1, () -> {
                            BeamSpeed now = ring(helper, controller).particle();
                            double should = 103 * now.way() / 1000.0;
                            helper.assertTrue(Math.abs(now.now() - should) <= 1, "two seconds of driving later it is " + now + " and should be at " + should);
                            load(helper, controller, tag -> {
                            });
                            helper.assertValueEqual(ring(helper, controller).particle(), now, "the particle of a ring on its way that was saved and loaded");
                        });
            }
        }
        sequence.thenWaitUntil(() -> {
                    driven.run();
                    helper.assertValueEqual(ring(helper, controller).lot(), 0, "batches in the ring");
                })
                .thenExecuteAfter(1, () -> {
                    int ticks = recipes(helper, COLLIDING).stream().filter(holder -> holder.id().getPath().endsWith("darmstadtium_ingot")).findFirst().orElseThrow().value().ticks();
                    helper.assertTrue(Math.abs(paid[0] - ticks) <= 2, "it was paid for in " + paid[0] + " ticks, and takes " + ticks + " without a cut");
                    helper.assertValueEqual(contents(helper, hatches.itemOut()), Map.of(ModItems.DARMSTADTIUM_INGOT.get(), 1), "what it makes");
                })
                .thenSucceed();
    }

    /**
     * A batch out of an older save, which has a speed on another scale and may have let its other particle in long before the end: once as the last version wrote it, in TeV, once
     * with a share of the speed of light alone. It goes on where it was with a particle as fast as its batch is far, ends after the ticks that
     * were left of it, and what it makes is there once.
     */
    @GameTest(template = FIELD, timeoutTicks = 1400)
    public static void aBatchOfAnOlderSaveGoesOnWhereItWas(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.plantController(CORNER, COLLIDING, MIN_STOP);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, COLLIDING, MIN_STOP);
        int[] paid = new int[1];
        int[] speed = new int[1];
        GameTestSequence sequence = helper.startSequence().thenExecute(() -> build(helper, CORNER, COLLIDING, MIN_STOP, false)).thenIdle(40);
        for (boolean letIn : new boolean[]{false, true}) {
            double done = letIn ? 0.75 : 0.25;
            sequence.thenExecute(() -> {
                        put(helper, hatches.itemIn(), item("lead_ingot"), 1);
                        put(helper, hatches.itemIn(), item("nickel_ingot"), 1);
                        power(helper, controller);
                        ring(helper, controller).wake();
                    })
                    .thenExecuteAfter(3, () -> {
                        helper.assertValueEqual(ring(helper, controller).lot(), 1, "the rig: batches in the ring");
                        load(helper, controller, tag -> {
                            tag.putInt("Progress", (int) (done * ParticleColliderBlockEntity.WHOLE_OPERATION));
                            tag.putInt("Beam", 1200);
                            if (letIn) {
                                tag.remove("Tev");
                                tag.putDouble("Speed", 2 / 3.0);
                            } else {
                                tag.putDouble("Tev", 1);
                                tag.putDouble("Speed", 0.5);
                            }
                            tag.putBoolean("Inserted", letIn);
                            tag.putLong("DrivenAt", helper.getLevel().getGameTime());
                        });
                        speed[0] = BeamSpeed.reading(done * 0.103125);
                        helper.assertValueEqual(ring(helper, controller).particle().now(), speed[0], "how fast its particle is");
                        paid[0] = 0;
                    })
                    .thenWaitUntil(() -> {
                        power(helper, controller);
                        paid[0] += ring(helper, controller).displayedEnergyRate() < 0 ? 1 : 0;
                        int now = ring(helper, controller).particle().now();
                        helper.assertTrue(ring(helper, controller).lot() == 0 || now >= speed[0], "it is slower than it was: " + now + " after " + speed[0]);
                        speed[0] = ring(helper, controller).lot() == 0 ? speed[0] : now;
                        helper.assertValueEqual(ring(helper, controller).lot(), 0, "batches in the ring");
                    })
                    .thenExecute(() -> {
                        helper.assertTrue(Math.abs(paid[0] - (1 - done) * 625) <= 3, "what was left of the batch took " + paid[0] + " ticks, " + (1 - done) * 625 + " were left");
                        helper.assertValueEqual(contents(helper, hatches.itemOut()), Map.of(ModItems.DARMSTADTIUM_INGOT.get(), 1), "what it makes");
                        emptyHatches(helper, hatches);
                    });
        }
        // A ring at rest whose particle still coasts has the speed those TeV have now, by whichever of the two it was saved.
        sequence.thenExecuteAfter(1, () -> {
                    for (boolean inTev : new boolean[]{true, false}) {
                        for (int tev : new int[]{1, 2, 7, 14}) {
                            load(helper, controller, tag -> {
                                tag.remove("Tev");
                                if (inTev) {
                                    tag.putDouble("Tev", tev);
                                }
                                tag.putDouble("Speed", tev / (tev + 1.0));
                                tag.putLong("DrivenAt", helper.getLevel().getGameTime());
                            });
                            helper.assertValueEqual(ring(helper, controller).particle().now(), BeamSpeed.reading(BeamSpeed.ofLight(tev)), "how fast a particle of " + tev
                                    + " TeV is, saved " + (inTev ? "with its TeV" : "without them"));
                        }
                    }
                })
                .thenSucceed();
    }

    /**
     * What the window says of the particle through everything a ring does, its speed and the speed the other one is let in at in
     * the place of a progress: at rest with nothing to do; on its way up, with the speed it has to come to, to the last tick before they collide; slower again without
     * power; and slowing down to rest after the last one. The gauge, the figure beside it, the third line and the tooltip say the same.
     */
    @GameTest(template = FIELD, timeoutTicks = 2400)
    public static void theWindowSaysTheSpeedAndTheInsertionThroughEverythingARingDoes(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.plantController(CORNER, COLLIDING, MIN_STOP);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, COLLIDING, MIN_STOP);
        int rest = ServerConfig.COLLIDER_CLIMB_TICKS.get() / ServerConfig.COLLIDER_FALL_FACTOR.get();
        int[] speed = new int[1];
        helper.startSequence()
                .thenExecute(() -> build(helper, CORNER, COLLIDING, MIN_STOP, false))
                .thenExecuteAfter(5, () -> {
                    says(helper, controller, new BeamSpeed(0, 0, 0.0), "a ring with nothing in it");
                    put(helper, hatches.itemIn(), item("lead_ingot"), 1);
                    put(helper, hatches.itemIn(), item("nickel_ingot"), 1);
                })
                .thenExecuteFor(200, () -> {
                    power(helper, controller);
                    int now = ring(helper, controller).particle().now();
                    helper.assertTrue(now >= speed[0], "it only gets faster on its way up: " + now + " after " + speed[0]);
                    speed[0] = now;
                })
                .thenExecute(() -> {
                    speed[0] = ring(helper, controller).particle().now();
                    helper.assertTrue(speed[0] > 30 && speed[0] < 36, "the rig: a third of the way up at " + speed[0]);
                    saysOfItsBatch(helper, controller, speed[0], "a ring whose particle speeds up");
                    ring(helper, controller).energyStorage().setEnergy(0);
                })
                .thenExecuteAfter(20, () -> {
                    int now = ring(helper, controller).particle().now();
                    helper.assertTrue(now < speed[0] - 1, "the rig: without power it slows down, to " + now);
                    saysOfItsBatch(helper, controller, now, "a ring without power");
                    power(helper, controller);
                    ring(helper, controller).wake();
                })
                .thenWaitUntil(() -> {
                    power(helper, controller);
                    BeamSpeed particle = ring(helper, controller).particle();
                    helper.assertTrue(particle.insertion() == 0 || particle.now() < 103 && particle.way() < BeamSpeed.FULL, "the gauge is full before they collide: " + particle);
                    if (ring(helper, controller).progressFraction() > 0.99) {
                        saysOfItsBatch(helper, controller, particle.now(), "a ring right before the collision");
                        speed[0]++;
                    }
                    helper.assertValueEqual(ring(helper, controller).lot(), 0, "batches in the ring");
                })
                // The tick after the last driven one is the first it coasts, and has all of its speed still.
                .thenExecuteAfter(2, () -> speed[0] = 103)
                .thenExecuteFor(rest - 7, () -> {
                    int now = ring(helper, controller).particle().now();
                    helper.assertTrue(now > 0 && now <= speed[0] && now >= speed[0] - 1, "a little slower in every tick: " + now + " after " + speed[0]);
                    says(helper, controller, new BeamSpeed(now, 0, 0.0), "a ring that slows down");
                    speed[0] = now;
                })
                .thenExecuteAfter(8, () -> says(helper, controller, new BeamSpeed(0, 0, 0.0), "a ring at rest again"))
                .thenSucceed();
    }

    /** {@link #says} of a ring with a batch at 2 TeV in it. */
    private static void saysOfItsBatch(GameTestHelper helper, BlockPos controller, int now, String what) {
        says(helper, controller, new BeamSpeed(now, 103, ring(helper, controller).progressFraction()), what);
    }

    /** A ring's window, read by a player: the particle it shows, and that every place in it that says something of it agrees. */
    private static void says(GameTestHelper helper, BlockPos controller, BeamSpeed expected, String what) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        if (!(ring(helper, controller).createMenu(1, player.getInventory(), player) instanceof ParticleColliderMenu menu)) {
            throw new GameTestAssertException("a collider opens another window than its own");
        }
        helper.assertValueEqual(menu.particle(), expected, what + ": the particle in the window");
        List<String> lines = menu.textLines().stream().map(line -> english(line.text())).toList();
        helper.assertTrue(lines.contains(ofLight(expected.now())), what + ": " + ofLight(expected.now()) + " beside the gauge, of " + lines);
        String insertion = "Insertion " + ofLight(expected.insertion());
        boolean waits = expected.insertion() > 0 && expected.now() < expected.insertion();
        helper.assertTrue(lines.contains(insertion) == waits, what + ": \"" + insertion + "\" among " + lines);
        List<String> tooltip = menu.gaugeLines().stream().map(NewMachineTests::english).toList();
        helper.assertTrue(tooltip.getFirst().equals("Speed: " + ofLight(expected.now())), what + ": the tooltip " + tooltip);
        helper.assertTrue(tooltip.contains(insertion) == expected.insertion() > 0, what + ": the insertion in the tooltip " + tooltip);
        MachineFrameworkTests.assertWindowFits(helper, controller, what);
    }

    private static String ofLight(int thousandths) {
        return String.format(Locale.ROOT, "0.%03d c", thousandths);
    }

    static String english(Component line) {
        return TextWidth.asWritten(line, MachineWindowText.languages().get("en_us"));
    }

    /**
     * One unit for how fast a particle is, the share of the speed of light, and three places behind the point whatever speed it is, up to 0.990 since
     * none is as fast as light. The slider, the recipes and the help of a status say the same, and beside it how many TeV the two collide at, in the
     * short form of every other amount; and one line of each language has that unit.
     */
    @GameTest(template = EMPTY)
    public static void aParticlesSpeedIsAShareOfLightsInThreePlaces(GameTestHelper helper) {
        List<String> read = new ArrayList<>();
        for (long tev : new long[]{0, 1, 2, 7, 14, 100, 1_000_000, 12_200_000_000_000_000L}) {
            read.add(english(BeamSpeed.text(BeamSpeed.reading(BeamSpeed.ofLight(tev)))));
        }
        helper.assertValueEqual(read, List.of("0.000 c", "0.066 c", "0.103 c", "0.132 c", "0.198 c", "0.243 c", "0.455 c", "0.990 c"),
                "0, 1, 2, 7, 14, 100, a million and as many TeV as there are");
        Pattern places = Pattern.compile("[.,]\\d{4}|[.,]\\d{3}[.,]\\d{3}[.,]\\d");
        List<String> wrong = new ArrayList<>();
        int texts = 0;
        long[] stops = ParticleColliderBlockEntity.stops(helper.getLevel().getRecipeManager(), 12_200_000_000_000_000L);
        // Every thousandth of the way to light's speed, and what rounding and a broken save could make of it.
        for (int part = -5; part <= 10_005; part++) {
            int now = BeamSpeed.reading(part / 10_000.0);
            BeamSpeed particle = new BeamSpeed(now, BeamSpeed.reading(1), part / 10_000.0);
            List<Component> lines = new ArrayList<>(particle.explained(stops[Math.floorMod(part, stops.length)]));
            lines.add(BeamSpeed.text(now));
            lines.add(BeamSpeed.insertionLine(now));
            for (Component line : lines) {
                texts++;
                if (places.matcher(english(line)).find() || english(line).contains("1.000 c")) {
                    wrong.add(part + ": " + english(line));
                }
            }
        }
        helper.assertTrue(texts > 40_000 && wrong.isEmpty(), "of " + texts + " texts, those with more than three places or as fast as light: " + wrong.stream().limit(5).toList());
        for (long tev : stops) {
            String said = english(BeamSpeed.tev(tev));
            helper.assertTrue(said.matches("\\d{1,3}(\\.\\d{1,2})?[kMGTPE]? TeV"), tev + " TeV are written as " + said);
            helper.assertValueEqual(english(BeamSpeed.tevInFull(tev)), String.format(Locale.ROOT, "%,d TeV", tev), "all the digits of it");
            String speed = english(BeamSpeed.text(BeamSpeed.reading(BeamSpeed.ofLight(tev))));
            helper.assertValueEqual(english(BeamSpeed.collision(tev)), speed + " (" + said + ")", "a speed with its TeV");
            MachineWindowText.languages().forEach((language, lines) -> {
                int width = TextWidth.width(TextWidth.asWritten(BeamSpeed.tev(tev), lines));
                helper.assertTrue(width <= ParticleColliderMenu.SPEED_TEV.width(), language + ": " + said + " is " + width + " pixels wide and its place " + ParticleColliderMenu.SPEED_TEV.width());
            });
        }
        MachineWindowText.languages().forEach((language, lines) -> lines.forEach((key, line) -> {
            if (line.contains("TeV") && !key.equals("gui.actualgenerators.collider.tev")) {
                wrong.add(language + " " + key + " \"" + line + "\"");
            }
        }));
        helper.assertTrue(wrong.isEmpty(), "lines that write TeV themselves: " + wrong);
        helper.succeed();
    }

    /** What two rings spend and how long they take for a full batch of the same recipe: every ring speeds its particles up alike. */
    @GameTest(template = RING, timeoutTicks = 2000)
    public static void everyRingTakesAsLongForTheSameEnergy(GameTestHelper helper) {
        int[] ticks = new int[3];
        double[] each = new double[3];
        GameTestSequence sequence = helper.startSequence();
        for (int stop = MIN_STOP; stop <= 2; stop++) {
            int at = stop;
            BlockPos controller = MultiblockRigs.plantController(CORNER, COLLIDING, at);
            MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, COLLIDING, at);
            int lot = SHEET.get(COLLIDING).get(at - 1).operations();
            sequence.thenExecute(() -> build(helper, CORNER, COLLIDING, at, true))
                    .thenExecuteAfter(2, () -> {
                        put(helper, hatches.itemIn(), item("lead_ingot"), lot);
                        put(helper, hatches.itemIn(), item("nickel_ingot"), lot);
                        ring(helper, controller).energyStorage().setEnergy(ring(helper, controller).energyStorage().capacity());
                        ring(helper, controller).wake();
                    })
                    .thenWaitUntil(() -> {
                        ParticleColliderBlockEntity ring = ring(helper, controller);
                        int paid = -ring.displayedEnergyRate();
                        if (paid > 0) {
                            ticks[at]++;
                            each[at] += (double) paid / lot;
                        }
                        ring.energyStorage().setEnergy(ring.energyStorage().capacity());
                        helper.assertValueEqual(contents(helper, hatches.itemOut()), Map.of(ModItems.DARMSTADTIUM_INGOT.get(), lot),
                                "Darmstadtium at stop " + at);
                    })
                    .thenExecute(() -> {
                        emptyHatches(helper, hatches);
                        clear(helper, CORNER, COLLIDING, at);
                    });
        }
        sequence.thenExecute(() -> {
                    helper.assertTrue(Math.abs(ticks[1] - 625) <= 2 && Math.abs(ticks[2] - 625) <= 2, "the two rings take " + ticks[1] + " ticks and " + ticks[2]);
                    helper.assertTrue(Math.abs(each[1] / each[2] - 1) < 0.02, String.format(Locale.ROOT,
                            "a collision costs the same in either: %,.0f FE and %,.0f", each[1], each[2]));
                })
                .thenSucceed();
    }

    /**
     * A ring made smaller round its controller while a batch is in it that asks for more than the
     * small one gives: it says so, draws nothing for a beam that could never be fast enough, keeps
     * the batch, and finishes it once the ring is large again.
     */
    @GameTest(template = RING, timeoutTicks = 2400)
    public static void aRingMadeTooSmallForItsBatchWaitsAndDrawsNothing(GameTestHelper helper) {
        int large = 2;
        RecipeHolder<ChemicalRecipe> holder = recipes(helper, COLLIDING).stream()
                .filter(each -> each.value().beam() > ParticleColliderBlockEntity.topAt(MIN_STOP)
                        && each.value().beam() <= ParticleColliderBlockEntity.topAt(large))
                .findFirst().orElseThrow(() -> new GameTestAssertException("no recipe only the second ring is fast enough for"));
        ItemStack result = holder.value().results().getFirst();
        BlockPos controller = MultiblockRigs.plantController(CORNER, COLLIDING, large);
        BlockPos smallCorner = controller.offset(MultiblockRigs.plan(COLLIDING, MIN_STOP).box().min());
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, COLLIDING, large);
        double[] done = new double[1];
        helper.startSequence()
                .thenExecute(() -> {
                    build(helper, CORNER, COLLIDING, large, true);
                    MultiblockRigs.collideAt(helper, controller, holder.value().beam());
                })
                .thenExecuteAfter(2, () -> holder.value().ingredients().forEach(ingredient ->
                        put(helper, hatches.itemIn(), ingredient.getItems()[0].getItem(), ingredient.count())))
                .thenWaitUntil(() -> {
                    power(helper, controller);
                    helper.assertTrue(ring(helper, controller).progressFraction() > 0.2, "the batch is under way");
                })
                .thenExecute(() -> {
                    around(helper, CORNER, large, controller, true);
                    around(helper, smallCorner, MIN_STOP, controller, false);
                    done[0] = ring(helper, controller).progressFraction();
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertTrue(ring(helper, controller).isFormed() && ring(helper, controller).stop() == MIN_STOP, "the rig: the small ring stands");
                    helper.assertValueEqual(ring(helper, controller).lot(), 1, "with the batch still in it");
                })
                .thenExecuteFor(20, () -> power(helper, controller))
                .thenExecuteAfter(1, () -> {
                    ParticleColliderBlockEntity ring = ring(helper, controller);
                    helper.assertValueEqual(ring.displayedEnergyRate(), 0, "FE a tick for a beam that can never be fast enough");
                    helper.assertValueEqual(ring.halt(), Halt.RING_TOO_SMALL, "why it stands still");
                    helper.assertValueEqual(ring.haltNumber(), holder.value().beam(), "the beam it says it takes");
                    MachineFrameworkTests.assertWindowFits(helper, controller, "a ring made too small for its batch");
                    around(helper, smallCorner, MIN_STOP, controller, true);
                    around(helper, CORNER, large, controller, false);
                })
                .thenExecuteAfter(3, () -> helper.assertTrue(ring(helper, controller).progressFraction() >= done[0], "nothing of the work is lost"))
                .thenWaitUntil(() -> {
                    power(helper, controller);
                    ring(helper, controller).wake();
                    helper.assertValueEqual(contents(helper, hatches.itemOut()), Map.of(result.getItem(), result.getCount()), "what the batch was for");
                })
                .thenSucceed();
    }

    /** A ring and its hatches laid, or taken away, round a controller that stays where it is. */
    private static void around(GameTestHelper helper, BlockPos corner, int stop, BlockPos controller, boolean away) {
        if (away) {
            Structure box = MultiblockRigs.plan(COLLIDING, stop).box();
            for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(box.max().subtract(box.min())))) {
                if (!pos.equals(controller)) {
                    helper.setBlock(pos, Blocks.AIR);
                }
            }
            return;
        }
        MultiblockRigs.buildPlant(helper, corner, COLLIDING, stop, pos -> !pos.equals(controller));
        doors(helper, corner, COLLIDING, stop);
    }

    // ------------------------------------------------------------------ broken in the middle

    /**
     * A controller broken with its batch in it and its fluid hatch full takes the batch's fluid with
     * it on its item. Placed back it gives the fluid to its input hatches as they have room, loses
     * none of it, and works: neither machine has a hatch a fluid could come OUT of, and waiting for
     * one kept them at "no room" for good.
     */
    @GameTest(template = FIELD, timeoutTicks = 1200)
    public static void aChambersFluidOnItsItemGoesBackIntoItsInputs(GameTestHelper helper) {
        fluidOnTheItem(helper, GROWING, ModFluids.THERMAL_BRINE.source().get());
    }

    @GameTest(template = FIELD, timeoutTicks = 1200)
    public static void aRigsMudOnItsItemGoesBackIntoItsInputs(GameTestHelper helper) {
        fluidOnTheItem(helper, DRILLING, ModFluids.DRILLING_MUD.source().get());
    }

    private static void fluidOnTheItem(GameTestHelper helper, ChemicalRecipe.Kind kind, net.minecraft.world.level.material.Fluid fluid) {
        BlockPos controller = MultiblockRigs.plantController(CORNER, kind, MIN_STOP);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, kind, MIN_STOP);
        ChemicalRecipe recipe = recipes(helper, kind).getFirst().value();
        int each = recipe.fluidIngredients().getFirst().amount();
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        int[] full = new int[1];
        Runnable broken = () -> helper.getLevel().destroyBlock(helper.absolutePos(controller), true);
        Runnable placedBack = () -> {
            ItemStack carried = ItemStack.EMPTY;
            for (ItemEntity entity : helper.getEntities(EntityType.ITEM, controller, 3)) {
                if (entity.getItem().is(ModBlocks.plant(kind).asItem())) {
                    carried = entity.getItem().copy();
                }
                entity.discard();
            }
            helper.assertValueEqual(carried.getOrDefault(ModDataComponents.FLUIDS.get(), List.<SimpleFluidContent>of()).stream()
                    .mapToInt(SimpleFluidContent::getAmount).sum(), each, "mB on the controller's item");
            // As ChemicalPlantTests.lotsFluidLeavesOnTheController puts one back: a crouch-click on the block beside the gap.
            player.setYRot(0);
            player.setItemInHand(InteractionHand.MAIN_HAND, carried);
            player.setShiftKeyDown(true);
            BlockPos beside = helper.absolutePos(controller.west());
            player.gameMode.useItemOn(player, helper.getLevel(), carried, InteractionHand.MAIN_HAND,
                    new BlockHitResult(beside.getCenter().relative(Direction.EAST, 0.5), Direction.EAST, beside, false));
            player.setShiftKeyDown(false);
            helper.assertTrue(helper.getBlockEntity(controller) instanceof ChemicalPlantBlockEntity, "the controller goes back where it stood");
        };
        Runnable charge = () -> recipe.ingredients().forEach(ingredient ->
                put(helper, hatches.itemIn(), ingredient.getItems()[0].getItem(), ingredient.count()));
        helper.startSequence()
                .thenExecute(() -> build(helper, CORNER, kind, MIN_STOP, true))
                .thenExecuteAfter(2, () -> {
                    charge.run();
                    fill(helper, hatches.fluidIn(), new FluidStack(fluid, each));
                })
                .thenWaitUntil(() -> {
                    power(helper, controller);
                    helper.assertTrue(plant(helper, controller).progressFraction() > 0.1, "it is under way");
                })
                .thenExecute(() -> {
                    var tank = hatch(helper, hatches.fluidIn()).tank();
                    full[0] = tank.getCapacity();
                    fill(helper, hatches.fluidIn(), new FluidStack(fluid, full[0]));
                    broken.run();
                })
                .thenExecuteAfter(1, placedBack)
                // Broken again while the hatch is still full: what never went in leaves on the item once more.
                .thenExecuteAfter(3, broken)
                .thenExecuteAfter(1, placedBack)
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(plant(helper, controller).isFormed(), "the rig: it stands again");
                    helper.assertValueEqual(hatch(helper, hatches.fluidIn()).tank().getFluidAmount(), full[0], "mB in the hatch, which was full");
                    // A save in between: what waits for room is kept.
                    EnergyBalanceTests.underWay(helper, plant(helper, controller));
                    charge.run();
                })
                .thenWaitUntil(() -> {
                    power(helper, controller);
                    helper.assertTrue(!contents(helper, hatches.itemOut()).isEmpty(), "it works again: it says " + plant(helper, controller).halt());
                })
                .thenExecute(() -> helper.assertValueEqual(hatch(helper, hatches.fluidIn()).tank().getFluidAmount(), full[0],
                        "mB in the hatch after one more batch: full again, out of what the item carried"))
                .thenSucceed();
    }

    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void aChamberBrokenWhileItGrowsGivesBackWhatItTook(GameTestHelper helper) {
        broken(helper, GROWING, Map.of(Items.QUARTZ, 2, Items.SAND, 8), new FluidStack(ModFluids.THERMAL_BRINE.source().get(), 20));
    }

    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void aRigBrokenWhileItDrillsGivesItsMudBackAndNoOre(GameTestHelper helper) {
        broken(helper, DRILLING, Map.of(), new FluidStack(ModFluids.DRILLING_MUD.source().get(), mudALot(helper)));
    }

    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void aColliderBrokenWhileItRunsGivesBackWhatItTook(GameTestHelper helper) {
        broken(helper, COLLIDING, Map.of(item("lead_ingot"), 1, item("nickel_ingot"), 1), FluidStack.EMPTY);
    }

    /**
     * One lot's charge put in, the controller broken in the middle of the work: the items are on
     * the floor, the fluid is back in the hatch it came from, and nothing it was making is
     * anywhere.
     */
    private static void broken(GameTestHelper helper, ChemicalRecipe.Kind kind, Map<Item, Integer> charge, FluidStack fluid) {
        BlockPos controller = MultiblockRigs.plantController(CORNER, kind, MIN_STOP);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, kind, MIN_STOP);
        helper.startSequence()
                .thenExecute(() -> build(helper, CORNER, kind, MIN_STOP, true))
                .thenExecuteAfter(2, () -> {
                    charge.forEach((item, count) -> put(helper, hatches.itemIn(), item, count));
                    if (!fluid.isEmpty()) {
                        fill(helper, hatches.fluidIn(), fluid);
                    }
                })
                .thenWaitUntil(() -> {
                    power(helper, controller);
                    helper.assertTrue(plant(helper, controller).progressFraction() > 0.2, "it is under way");
                })
                .thenExecute(() -> {
                    helper.assertValueEqual(plant(helper, controller).inputItems().count(), 0, "the charge is in the machine");
                    helper.destroyBlock(controller);
                })
                .thenExecuteAfter(1, () -> {
                    Map<Item, Integer> floor = new HashMap<>();
                    for (ItemEntity entity : helper.getEntities(EntityType.ITEM, controller, 3)) {
                        floor.merge(entity.getItem().getItem(), entity.getItem().getCount(), Integer::sum);
                    }
                    floor.remove(ModBlocks.plant(kind).asItem());
                    helper.assertValueEqual(floor, charge, "on the floor");
                    if (!fluid.isEmpty()) {
                        FluidStack back = hatch(helper, hatches.fluidIn()).tank().getFluid();
                        helper.assertTrue(FluidStack.matches(back, fluid), "in the input hatch: " + back + ", it took " + fluid);
                    }
                    helper.assertTrue(contents(helper, hatches.itemOut()).isEmpty(), "and nothing in the output hatch");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ helpers

    private static String name(ChemicalRecipe.Kind kind) {
        return BuiltInRegistries.BLOCK.getKey(ModBlocks.plant(kind)).getPath();
    }

    private static List<RecipeHolder<ChemicalRecipe>> recipes(GameTestHelper helper, ChemicalRecipe.Kind kind) {
        return helper.getLevel().getRecipeManager().getAllRecipesFor(kind.type());
    }

    static Item item(String path) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, path));
    }

    /** The machine with a hatch in every door it has, the item ones netherite; under way or fresh. */
    static void build(GameTestHelper helper, BlockPos corner, ChemicalRecipe.Kind kind, int stop, boolean underWay) {
        MultiblockRigs.buildPlant(helper, corner, kind, stop, pos -> true);
        doors(helper, corner, kind, stop);
        if (underWay) {
            EnergyBalanceTests.underWay(helper, plant(helper, MultiblockRigs.plantController(corner, kind, stop)));
        }
    }

    private static void doors(GameTestHelper helper, BlockPos corner, ChemicalRecipe.Kind kind, int stop) {
        for (MultiblockRigs.PlantDoor door : MultiblockRigs.PlantHatches.of(corner, kind, stop).doors()) {
            helper.setBlock(door.at(), ModBlocks.hatch(door.kind(), door.direction(),
                    door.kind() == HatchKind.ITEM ? MachineTier.NETHERITE : MachineTier.NONE).get());
        }
    }

    private static void clear(GameTestHelper helper, BlockPos corner, ChemicalRecipe.Kind kind, int stop) {
        Structure box = MultiblockRigs.plan(kind, stop).box();
        for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(box.max().subtract(box.min())))) {
            helper.setBlock(pos, Blocks.AIR);
        }
    }

    private static void emptyHatches(GameTestHelper helper, MultiblockRigs.PlantHatches hatches) {
        for (MultiblockRigs.PlantDoor door : hatches.doors()) {
            if (door.kind() == HatchKind.ITEM) {
                EnergyBalanceTests.empty(hatch(helper, door.at()).items());
            }
        }
    }

    private static ChemicalPlantBlockEntity plant(GameTestHelper helper, BlockPos pos) {
        return EnergyBalanceTests.at(helper, pos, ChemicalPlantBlockEntity.class);
    }

    static DrillingRigBlockEntity rig(GameTestHelper helper, BlockPos pos) {
        return EnergyBalanceTests.at(helper, pos, DrillingRigBlockEntity.class);
    }

    static ParticleColliderBlockEntity ring(GameTestHelper helper, BlockPos pos) {
        return EnergyBalanceTests.at(helper, pos, ParticleColliderBlockEntity.class);
    }

    private static HatchBlockEntity hatch(GameTestHelper helper, BlockPos pos) {
        return EnergyBalanceTests.at(helper, pos, HatchBlockEntity.class);
    }

    /** Never short of power this tick. */
    static void power(GameTestHelper helper, BlockPos controller) {
        ChemicalPlantBlockEntity plant = plant(helper, controller);
        plant.energyStorage().setEnergy(plant.energyStorage().capacity());
    }

    /** What the machine keeps, changed as a save that was edited, and read back. */
    static void load(GameTestHelper helper, BlockPos controller, Consumer<CompoundTag> change) {
        var registries = helper.getLevel().registryAccess();
        CompoundTag tag = plant(helper, controller).saveWithoutMetadata(registries);
        change.accept(tag);
        plant(helper, controller).loadWithComponents(tag, registries);
    }

    static void fill(GameTestHelper helper, BlockPos pos, FluidStack fluid) {
        helper.assertValueEqual(hatch(helper, pos).tank().fill(fluid.copy(), IFluidHandler.FluidAction.EXECUTE), fluid.getAmount(),
                "the hatch takes its fluid");
    }

    static void put(GameTestHelper helper, BlockPos pos, Item item, int count) {
        IItemHandler slots = hatch(helper, pos).items();
        ItemStack left = new ItemStack(item, count);
        for (int slot = 0; slot < slots.getSlots() && !left.isEmpty(); slot++) {
            left = slots.insertItem(slot, left, false);
        }
        helper.assertTrue(left.isEmpty(), "the hatch takes " + count + " " + item);
    }

    /** A rig has no items going in: a Redstone Hatch set to Items stood at nothing on it, however full it was of ore. */
    @GameTest(template = FIELD)
    public static void aRedstoneHatchOnARigReadsWhatItBroughtUp(GameTestHelper helper) {
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, DRILLING, MIN_STOP);
        helper.startSequence()
                .thenExecute(() -> build(helper, CORNER, DRILLING, MIN_STOP, false))
                .thenExecuteAfter(2, () -> {
                    DrillingRigBlockEntity rig = rig(helper, MultiblockRigs.plantController(CORNER, DRILLING, MIN_STOP));
                    helper.assertTrue(rig.isFormed(), "the rig: it stands");
                    helper.assertValueEqual(rig.report(HatchSignal.ITEMS), 0, "the signal with nothing brought up");
                    MachineItemHandler slots = hatch(helper, hatches.itemOut()).items();
                    slots.setStackInSlot(0, new ItemStack(Items.RAW_IRON));
                    helper.assertValueEqual(rig.report(HatchSignal.ITEMS), 1, "the signal with one item brought up");
                    for (int slot = 0; slot < slots.getSlots(); slot++) {
                        slots.setStackInSlot(slot, new ItemStack(Items.RAW_IRON, slots.getSlotLimit(slot)));
                    }
                    helper.assertValueEqual(rig.report(HatchSignal.ITEMS), 15, "the signal with every slot of its hatch full");
                })
                .thenSucceed();
    }

    private static Map<Item, Integer> contents(GameTestHelper helper, BlockPos pos) {
        IItemHandler slots = hatch(helper, pos).items();
        Map<Item, Integer> held = new HashMap<>();
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            ItemStack stack = slots.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                held.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }
        return held;
    }
}
