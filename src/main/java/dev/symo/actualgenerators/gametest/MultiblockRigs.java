package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.generator.TeslaShape;
import dev.symo.actualgenerators.machine.CardContents;
import dev.symo.actualgenerators.machine.MachineEnergyStorage;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.processing.ChemicalReactorBlockEntity;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.LotMachineBlockEntity;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.processing.PlantShape;
import dev.symo.actualgenerators.processing.RefineryBlockEntity;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Structures built the way the preview shows them and the guide describes them, so a player who
 * builds what the hologram shows builds what these build.
 *
 * <p>A box: the controller in the bottom row of the front wall (north, facing north out of it),
 * the wall centred on it. A tap: a plate of Geothermal Casing with the 3×3 cap centred on top,
 * the controller in the middle of the cap's north side, facing north.
 */
public final class MultiblockRigs {

    private MultiblockRigs() {
    }

    /** The controller's place in a box whose near corner is {@code corner}. */
    static BlockPos controllerPos(BlockPos corner, int width) {
        return new BlockPos(corner.getX() + width / 2, corner.getY(), corner.getZ());
    }

    /**
     * A hollow box of the controller's own casing ({@code shellCasing}) from {@code corner}, the
     * controller in its front wall, every shell position the predicate allows filled and the
     * inside cleared to air.
     */
    static void buildBox(GameTestHelper helper,
                         BlockPos corner,
                         Block controllerBlock,
                         int width,
                         int height,
                         int depth,
                         Predicate<BlockPos> place) {
        buildBox(helper, corner, controllerBlock, shellOf(controllerBlock), width, height, depth, place);
    }

    /** The block a controller's walls are made of, asked of the controller itself. */
    static Block shellOf(Block controllerBlock) {
        var entity = ((net.minecraft.world.level.block.EntityBlock) controllerBlock)
                .newBlockEntity(BlockPos.ZERO, controllerBlock.defaultBlockState());
        return ((dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity) entity).shellCasing();
    }

    /** The same box of another shell block: the blast furnace's is refractory brick. */
    static void buildBox(GameTestHelper helper,
                         BlockPos corner,
                         Block controllerBlock,
                         Block shellBlock,
                         int width,
                         int height,
                         int depth,
                         Predicate<BlockPos> place) {
        buildBox(helper, corner, controllerBlock, pos -> shellBlock, width, height, depth, place);
    }

    /** The same box with the shell block chosen by position: the Electric Blast Furnace's courses. */
    static void buildBox(GameTestHelper helper,
                         BlockPos corner,
                         Block controllerBlock,
                         Function<BlockPos, Block> shellBlock,
                         int width,
                         int height,
                         int depth,
                         Predicate<BlockPos> place) {
        BlockPos controller = controllerPos(corner, width);
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                for (int z = 0; z < depth; z++) {
                    boolean shell = x == 0 || y == 0 || z == 0 || x == width - 1 || y == height - 1 || z == depth - 1;
                    BlockPos pos = corner.offset(x, y, z);
                    if (!shell) {
                        helper.setBlock(pos, Blocks.AIR);
                    } else if (!place.test(pos)) {
                        continue;
                    } else if (pos.equals(controller)) {
                        helper.setBlock(pos, controllerBlock.defaultBlockState()
                                .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                    } else {
                        helper.setBlock(pos, shellBlock.apply(pos));
                    }
                }
            }
        }
    }

    /**
     * The Electric Blast Furnace at a stop, as its hologram lays it: Machine Casing in the bottom
     * and top course, Refractory Bricks and {@code coil} in the courses between, a brick course
     * first, the controller in the middle of the bottom course of the front wall.
     */
    static void buildElectricFurnace(GameTestHelper helper, BlockPos corner, int stop, Block coil,
                                     Predicate<BlockPos> place) {
        int side = ElectricBlastFurnaceBlockEntity.side(stop);
        int tall = ElectricBlastFurnaceBlockEntity.tall(stop);
        buildBox(helper, corner, ModBlocks.ELECTRIC_BLAST_FURNACE.get(), pos -> furnaceCourse(pos.getY() - corner.getY(), tall, coil),
                side, tall, side, place);
    }

    /** What a course of an Electric Blast Furnace's walls is made of, counted from the bottom. */
    private static Block furnaceCourse(int course, int tall, Block coil) {
        if (course == 0 || course == tall - 1) {
            return ModBlocks.MACHINE_CASING.get();
        }
        return course % 2 == 0 ? coil : ModBlocks.REFRACTORY_BRICKS.get();
    }

    /** An Electric Blast Furnace at its first stop whose controller stands at {@code controller} and looks west out of it. */
    static void buildFurnaceFacingWest(GameTestHelper helper, BlockPos controller, Predicate<BlockPos> place) {
        int tall = ElectricBlastFurnaceBlockEntity.tall(ElectricBlastFurnaceBlockEntity.MIN_STOP);
        for (BlockPos pos : BlockPos.betweenClosed(controller.north(), controller.offset(2, tall - 1, 1))) {
            int course = pos.getY() - controller.getY();
            if (pos.getX() == controller.getX() + 1 && pos.getZ() == controller.getZ() && course > 0 && course < tall - 1) {
                helper.setBlock(pos, Blocks.AIR);
            } else if (place.test(pos) && !pos.equals(controller)) {
                helper.setBlock(pos, furnaceCourse(course, tall, ModBlocks.COPPER_HEATING_COIL.get()));
            }
        }
        helper.setBlock(controller, ModBlocks.ELECTRIC_BLAST_FURNACE.get().defaultBlockState()
                .setValue(MultiblockControllerBlock.FACING, Direction.WEST));
    }

    /** The middle of an Electric Blast Furnace's west wall in its bottom course: the rigs' item input hatch. */
    static BlockPos furnaceInlet(BlockPos corner, int stop) {
        return corner.offset(0, 0, ElectricBlastFurnaceBlockEntity.side(stop) / 2);
    }

    /** The middle of its east wall in the bottom course: the item output hatch. */
    static BlockPos furnaceOutlet(BlockPos corner, int stop) {
        int side = ElectricBlastFurnaceBlockEntity.side(stop);
        return corner.offset(side - 1, 0, side / 2);
    }

    /** The middle of its back wall in the bottom course, its face south to the open: the energy input hatch. */
    static BlockPos furnacePower(BlockPos corner, int stop) {
        int side = ElectricBlastFurnaceBlockEntity.side(stop);
        return corner.offset(side / 2, 0, side - 1);
    }

    /**
     * The Refinery at a stop, as its hologram lays it: Machine Casing in the two bottom and two
     * top courses and between the tray courses, Distillation Trays in every even course between,
     * the controller in the middle of the bottom course of the front wall.
     */
    static void buildRefinery(GameTestHelper helper, BlockPos corner, int stop, Predicate<BlockPos> place) {
        int side = RefineryBlockEntity.side(stop);
        int tall = RefineryBlockEntity.tall(stop);
        buildBox(helper, corner, ModBlocks.REFINERY.get(),
                pos -> RefineryBlockEntity.trayCourse(pos.getY() - corner.getY(), tall)
                        ? ModBlocks.DISTILLATION_TRAY.get() : ModBlocks.MACHINE_CASING.get(),
                side, tall, side, place);
    }

    /** The Chemical Reactor at a stop: a cube, Machine Casing along its twelve edges and Reactor Glass in its faces. */
    static void buildReactor(GameTestHelper helper, BlockPos corner, int stop, Predicate<BlockPos> place) {
        int side = ChemicalReactorBlockEntity.side(stop);
        BlockPos far = corner.offset(side - 1, side - 1, side - 1);
        buildBox(helper, corner, ModBlocks.CHEMICAL_REACTOR.get(),
                pos -> ChemicalReactorBlockEntity.onEdge(corner, far, pos)
                        ? ModBlocks.MACHINE_CASING.get() : ModBlocks.REACTOR_GLASS.get(),
                side, side, side, place);
    }

    /** The plant that runs a kind of chemical recipe, at a stop. */
    static void buildPlant(GameTestHelper helper, BlockPos corner, ChemicalRecipe.Kind kind, int stop,
                           Predicate<BlockPos> place) {
        switch (kind) {
            case REFINING -> buildRefinery(helper, corner, stop, place);
            case REACTING -> buildReactor(helper, corner, stop, place);
            default -> buildShape(helper, corner, plan(kind, stop), place);
        }
        BlockPos controller = plantController(corner, kind, stop);
        if (place.test(controller)) {
            collideAt(helper, controller, ParticleColliderBlockEntity.topAt(ChemicalPlantBlockEntity.MIN_STOP));
        }
    }

    /** The slider of a Particle Collider as a Config Card carries it. */
    static CardContents.Setting sliderOnACard(ParticleColliderBlockEntity ring) {
        return CardContents.of(ring).settings().stream().filter(setting -> setting.key().equals("collides_at")).findFirst().orElseThrow();
    }

    /** Sets the slider of a Particle Collider, as a Config Card does and so whether the ring stands yet or not; any other machine has none. */
    static void collideAt(GameTestHelper helper, BlockPos controller, long tev) {
        if (helper.getBlockEntity(controller) instanceof ParticleColliderBlockEntity ring) {
            sliderOnACard(ring).write().accept(Long.toString(tev), null);
        }
    }

    /** The calculator's plan of the plant that runs a kind of recipe, at a stop: the shape its hologram draws. */
    public static MultiblockPlan plan(ChemicalRecipe.Kind kind, int stop) {
        MultiblockPlan plan = MultiblockPlan.of(ModBlocks.plant(kind));
        plan.step(Extent.WIDTH, stop - plan.size(Extent.WIDTH));
        return plan;
    }

    /**
     * A structure that is no box, as its hologram lays it, the controller facing north: every
     * block of the shape, and air where the shape has none.
     */
    static void buildShape(GameTestHelper helper, BlockPos corner, MultiblockPlan plan, Predicate<BlockPos> place) {
        var box = plan.box();
        for (BlockPos at : BlockPos.betweenClosed(box.min(), box.max())) {
            BlockPos pos = corner.offset(at.subtract(box.min()));
            Block wanted = plan.blockAt(box, at);
            if (wanted == null) {
                helper.setBlock(pos, Blocks.AIR);
            } else if (place.test(pos)) {
                helper.setBlock(pos, wanted == plan.block()
                        ? wanted.defaultBlockState().setValue(MultiblockControllerBlock.FACING, Direction.NORTH)
                        : wanted.defaultBlockState());
            }
        }
    }

    /** The place of a plant's controller in a rig whose near corner is {@code corner}, whatever its shape. */
    public static BlockPos plantController(BlockPos corner, ChemicalRecipe.Kind kind, int stop) {
        return corner.subtract(plan(kind, stop).box().min());
    }

    static int plantSide(ChemicalRecipe.Kind kind, int stop) {
        return plan(kind, stop).box().sizeX();
    }

    static int plantTall(ChemicalRecipe.Kind kind, int stop) {
        return plan(kind, stop).box().sizeY();
    }

    static int plantDeep(ChemicalRecipe.Kind kind, int stop) {
        return plan(kind, stop).box().sizeZ();
    }

    /** A door of a rig's plant and the way out of it; the block past it is {@link #past}. */
    public record PlantDoor(BlockPos at, Direction away, HatchKind kind, HatchDirection direction) {
        BlockPos past() {
            return at.relative(away);
        }
    }

    /**
     * Where the rigs put a plant's hatches, every one in casing at every stop; null where a plant
     * takes no such hatch. A box and the vessel: the item doors in the middle of the west and
     * east walls' bottom course, the fluid doors above them (the Refinery's second casing course,
     * the Reactor's top edge, the chamber's lid), a second fluid output in the back wall's top
     * casing course for a recipe that makes two fluids, and the energy input in the middle of the
     * back wall's bottom course, its face south to the open. The rig has its mud where they have
     * their items, on its floor; the collider has its three in the front of the box the beams
     * meet in, the items either side of the controller and the power above the one on the left,
     * their faces north to the open.
     */
    public record PlantHatches(@Nullable BlockPos itemIn, @Nullable BlockPos fluidIn, @Nullable BlockPos itemOut,
                               @Nullable BlockPos fluidOut, @Nullable BlockPos secondFluidOut, BlockPos power,
                               boolean allInFront) {
        public static PlantHatches of(BlockPos corner, ChemicalRecipe.Kind kind, int stop) {
            int side = plantSide(kind, stop);
            int tall = plantTall(kind, stop);
            int middle = side / 2;
            BlockPos west = corner.offset(0, 0, middle);
            BlockPos east = corner.offset(side - 1, 0, middle);
            BlockPos south = corner.offset(middle, 0, side - 1);
            return switch (kind) {
                case REFINING -> new PlantHatches(west, west.above(), east, east.above(), south.above(tall - 1), south, false);
                case REACTING -> new PlantHatches(west, west.above(tall - 1), east, east.above(tall - 1),
                        south.above(tall - 1), south, false);
                case GROWING -> new PlantHatches(west, west.above(tall - 1), east, null, null, south, false);
                case DRILLING -> new PlantHatches(null, west, east, null, null, south, false);
                case COLLIDING -> new PlantHatches(corner.offset(middle - 1, 0, 0), null, corner.offset(middle + 1, 0, 0),
                        null, null, corner.offset(middle - 1, 2, 0), true);
            };
        }

        /** Where a plant whose recipe takes two fluids has the hatch for the second: over its controller, in the top course. */
        static BlockPos secondFluidIn(BlockPos corner, ChemicalRecipe.Kind kind, int stop) {
            return corner.offset(plantSide(kind, stop) / 2, plantTall(kind, stop) - 1, 0);
        }

        Direction powerAway() {
            return allInFront ? Direction.NORTH : Direction.SOUTH;
        }

        Direction inAway() {
            return allInFront ? Direction.NORTH : Direction.WEST;
        }

        Direction outAway() {
            return allInFront ? Direction.NORTH : Direction.EAST;
        }

        /** Every door there is but the second fluid output, power last. */
        public List<PlantDoor> doors() {
            List<PlantDoor> doors = new ArrayList<>();
            add(doors, itemIn, inAway(), HatchKind.ITEM, HatchDirection.INPUT);
            add(doors, fluidIn, inAway(), HatchKind.FLUID, HatchDirection.INPUT);
            add(doors, itemOut, outAway(), HatchKind.ITEM, HatchDirection.OUTPUT);
            add(doors, fluidOut, outAway(), HatchKind.FLUID, HatchDirection.OUTPUT);
            add(doors, power, powerAway(), HatchKind.ENERGY, HatchDirection.INPUT);
            return doors;
        }

        private static void add(List<PlantDoor> doors, @Nullable BlockPos at, Direction away, HatchKind kind, HatchDirection direction) {
            if (at != null) {
                doors.add(new PlantDoor(at, away, kind, direction));
            }
        }
    }

    /**
     * A Resonance Crusher at a stop as its hologram lays it, the near corner of its box at {@code corner} and the controller
     * facing north: items in at the beam's west end, items out at its east end, power in the back of the east prong, over its
     * coil, each with its face to the open.
     */
    public record Fork(BlockPos corner, int stop) {
        /** The smallest, its controller at {@code controller}: three wide, four high, one deep. */
        static Fork at(BlockPos controller) {
            return new Fork(controller.west(), LotMachineBlockEntity.MIN_STOP);
        }

        public MultiblockPlan plan() {
            MultiblockPlan plan = MultiblockPlan.of(ModBlocks.RESONANCE_CRUSHER.get());
            plan.step(Extent.WIDTH, stop - plan.size(Extent.WIDTH));
            return plan;
        }

        private PlantShape shape() {
            return PlantShape.fork(stop);
        }

        public BlockPos controller() {
            return corner.offset(shape().across() / 2, 0, 0);
        }

        public BlockPos itemIn() {
            return corner.offset(0, 0, shape().deep() / 2);
        }

        public BlockPos itemOut() {
            return corner.offset(shape().across() - 1, 0, shape().deep() / 2);
        }

        public BlockPos power() {
            return corner.offset(shape().across() - 1, PlantShape.overTheBeam(stop) + 1, shape().deep() - 1);
        }

        /** The top of the west prong: a hatch that reports has a place there, and its lamp room on it. */
        BlockPos tip() {
            return corner.above(shape().tall() - 1);
        }

        /** The three doors, power last, as {@link PlantHatches#doors} has them. */
        public List<PlantDoor> doors() {
            return List.of(new PlantDoor(itemIn(), Direction.WEST, HatchKind.ITEM, HatchDirection.INPUT),
                    new PlantDoor(itemOut(), Direction.EAST, HatchKind.ITEM, HatchDirection.OUTPUT),
                    new PlantDoor(power(), Direction.SOUTH, HatchKind.ENERGY, HatchDirection.INPUT));
        }

        /** The last block of its box. */
        BlockPos far() {
            return corner.offset(shape().across() - 1, shape().tall() - 1, shape().deep() - 1);
        }

        /** Every block of it in casing and coil, and no hatch. */
        void buildBare(GameTestHelper helper) {
            buildShape(helper, corner, plan(), pos -> true);
        }

        /** With its three hatches, the item ones of this tier. */
        void build(GameTestHelper helper, MachineTier tier) {
            buildBare(helper);
            for (PlantDoor door : doors()) {
                helper.setBlock(door.at(), ModBlocks.hatch(door.kind(), door.direction(),
                        door.kind() == HatchKind.ITEM ? tier : MachineTier.NONE).get());
            }
        }

        void clear(GameTestHelper helper) {
            for (BlockPos pos : BlockPos.betweenClosed(corner, far())) {
                helper.setBlock(pos, Blocks.AIR);
            }
        }

        ResonanceCrusherBlockEntity crusher(GameTestHelper helper) {
            return EnergyBalanceTests.at(helper, controller(), ResonanceCrusherBlockEntity.class);
        }

        HatchBlockEntity inlet(GameTestHelper helper) {
            return EnergyBalanceTests.at(helper, itemIn(), HatchBlockEntity.class);
        }

        HatchBlockEntity outlet(GameTestHelper helper) {
            return EnergyBalanceTests.at(helper, itemOut(), HatchBlockEntity.class);
        }

        /** The stack goes into the input hatch whole, over as many of its slots as it takes, or the test fails. */
        void give(GameTestHelper helper, ItemStack stack) {
            ItemStack left = ItemHandlerHelper.insertItem(inlet(helper).items(), stack, false);
            helper.assertTrue(left.isEmpty(), "the rig: the input hatch had no room for " + left + " of " + stack);
        }

        /** As a grid beside it would: a full buffer. */
        void power(GameTestHelper helper) {
            MachineEnergyStorage buffer = crusher(helper).energyStorage();
            buffer.setEnergy(Math.max(buffer.stored(), buffer.capacity()));
        }
    }

    /** The middle of the cap: one up from the plate's centre. */
    static BlockPos capCentre(BlockPos corner, int width, int depth) {
        return corner.offset(width / 2, 1, depth / 2);
    }

    /** The tap's place: the middle of the cap's north side. */
    static BlockPos tapPos(BlockPos corner, int width, int depth) {
        return capCentre(corner, width, depth).north();
    }

    /**
     * The Tesla Array's place: the middle of the hexagon's near flat wall, with the controller
     * looking north out of it, so a rig stands the way a player's array does.
     */
    static BlockPos arrayPos(BlockPos centre, int size) {
        return centre.north(TeslaShape.layout(size).apothem());
    }

    /**
     * A Tesla Array of the given size, its floor centred on {@code centre}: a hexagon of Polymer
     * Decking, the rods standing on it, and the controller in the near wall facing north. Every
     * position the predicate allows is filled, so a test can leave one out and watch it not form.
     */
    static void buildArray(GameTestHelper helper, BlockPos centre, int size, Predicate<BlockPos> place) {
        TeslaShape.Layout layout = TeslaShape.layout(size);
        BlockPos controller = arrayPos(centre, size);
        for (long cell : layout.floorCells()) {
            int x = TeslaShape.keyX(cell);
            int z = TeslaShape.keyZ(cell);
            for (int y = 0; y < layout.height(); y++) {
                BlockPos pos = centre.offset(TeslaShape.rotate(x, z, Direction.NORTH)).above(y);
                if (!place.test(pos)) {
                    continue;
                }
                Block block = switch (layout.partAt(x, y, z)) {
                    case DECK -> pos.equals(controller) ? ModBlocks.TESLA_ARRAY.get() : ModBlocks.POLYMER_DECKING.get();
                    case COIL -> ModBlocks.TESLA_COIL.get();
                    case CORE -> Blocks.COPPER_BLOCK;
                    case CAGE -> ModBlocks.CAPACITANCE_CAGE.get();
                    case NONE -> Blocks.AIR;
                };
                if (block == ModBlocks.TESLA_ARRAY.get()) {
                    helper.setBlock(pos, block.defaultBlockState()
                            .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                } else {
                    helper.setBlock(pos, block);
                }
            }
        }
    }

    /**
     * A plate of Geothermal Casing from {@code corner}, {@code width} by {@code depth} and both
     * odd, with the 3×3 cap of Machine Casing centred on top and the tap in the cap's north
     * side; every position the predicate allows is filled.
     */
    static void buildTap(GameTestHelper helper, BlockPos corner, int width, int depth, Predicate<BlockPos> place) {
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < depth; z++) {
                BlockPos pos = corner.offset(x, 0, z);
                if (place.test(pos)) {
                    helper.setBlock(pos, ModBlocks.GEOTHERMAL_CASING.get());
                }
            }
        }
        BlockPos centre = capCentre(corner, width, depth);
        BlockPos tap = tapPos(corner, width, depth);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos pos = centre.offset(dx, 0, dz);
                if (!place.test(pos)) {
                    continue;
                }
                if (pos.equals(tap)) {
                    helper.setBlock(pos, ModBlocks.GEOTHERMAL_TAP.get().defaultBlockState()
                            .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                } else {
                    helper.setBlock(pos, ModBlocks.MACHINE_CASING.get());
                }
            }
        }
    }
}
