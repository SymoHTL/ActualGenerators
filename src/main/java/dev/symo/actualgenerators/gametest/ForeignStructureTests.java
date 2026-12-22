package dev.symo.actualgenerators.gametest;

import advRocketry.processing.BlueprintPlacer;
import advRocketry.processing.MultiblockMachine;
import advRocketry.processing.ProjectorBlueprint;
import blusunrize.immersiveengineering.api.multiblocks.MultiblockHandler;
import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.WholePush;
import igentuman.nc.block_entity.MultiblockControllerBE;
import igentuman.nc.block_entity.MultiblockPortBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.slf4j.Logger;
import rearth.oritech.util.MultiblockMachineController;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;

import static dev.symo.actualgenerators.gametest.CompatTests.block;
import static dev.symo.actualgenerators.gametest.CompatTests.padOn;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.ModernIndustrializationTests.inTheRig;

/**
 * A pattern of items and a fluid into the multiblocks of the other mods that take the two through
 * ports of their own (Symo's pick of 2026-12-22, "AE2 for more mods"; {@code compat/StructurePorts}).
 * Two structures of a mod stand side by side, each with a pad on a port that takes the item and
 * one on another block that takes the fluid. What AE2 calls is called here directly
 * ({@link PadFace#pushWhole}); AE2 itself in front of it is {@link ModernIndustrializationTests}.
 * Registered by {@link CompatTests}, so it runs with {@code -Pcompat} only.
 */
@PrefixGameTestTemplate(false)
public final class ForeignStructureTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String FIELD = "field";
    private static final String PLATFORM = "platform";
    /** Where the two stand, on the field's floor. */
    private static final List<BlockPos> ANCHORS = List.of(new BlockPos(9, 2, 8), new BlockPos(9, 2, 16));

    private ForeignStructureTests() {
    }

    /** A block of a structure and a side of it that is open, both in the world. */
    private record Port(BlockPos pos, Direction side) {
    }

    /** Immersive Engineering's Mixer, its concrete: sand and water. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = FIELD, timeoutTicks = 300)
    public static void aPatternGoesWholeIntoOneMixerOfTwo(GameTestHelper helper) {
        MultiblockHandler.IMultiblock mixer = MultiblockHandler.getByUniqueName(ResourceLocation.parse("immersiveengineering:multiblocks/mixer"));
        List<Set<BlockPos>> structures = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    helper.assertTrue(mixer != null, "the rig: Immersive Engineering has a mixer");
                    for (BlockPos anchor : ANCHORS) {
                        Set<BlockPos> blocks = new HashSet<>();
                        for (StructureTemplate.StructureBlockInfo info : mixer.getStructure(helper.getLevel())) {
                            helper.setBlock(anchor.offset(info.pos()), info.state());
                            if (!info.state().isAir()) {
                                blocks.add(helper.absolutePos(anchor.offset(info.pos())));
                            }
                        }
                        structures.add(blocks);
                        helper.assertTrue(mixer.createStructure(helper.getLevel(), helper.absolutePos(anchor.offset(mixer.getTriggerOffset())),
                                Direction.SOUTH, LogicPadTests.testPlayer(helper, "engineer")), "the rig: the mixer at " + anchor + " forms");
                    }
                })
                .thenIdle(5)
                .thenExecute(() -> onePatternEach(helper, "a mixer", structures, new ItemStack(Items.SAND, 2), new FluidStack(Fluids.WATER, 500)))
                .thenSucceed();
    }

    /** Oritech's Refinery, its cracking of oil: catalyst beads and oil, each through a Machine Core of its own. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = FIELD, timeoutTicks = 300)
    public static void aPatternGoesWholeIntoOneOritechRefineryOfTwo(GameTestHelper helper) {
        List<Set<BlockPos>> structures = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    for (BlockPos anchor : ANCHORS) {
                        helper.setBlock(anchor, facing(block("oritech:refinery_block").defaultBlockState(), Direction.NORTH));
                        BlockPos at = helper.absolutePos(anchor);
                        if (!(helper.getLevel().getBlockEntity(at) instanceof MultiblockMachineController controller)) {
                            throw new GameTestAssertException("the rig: Oritech's refinery is no multiblock controller");
                        }
                        Set<BlockPos> cores = new HashSet<>();
                        for (BlockPos next = controller.getNextMissingCore(); next != null && cores.size() < 64; next = controller.getNextMissingCore()) {
                            helper.getLevel().setBlock(next, block("oritech:machine_core_1").defaultBlockState(), Block.UPDATE_ALL);
                            cores.add(next.immutable());
                        }
                        helper.assertTrue(cores.size() > 1 && controller.initMultiblock(helper.getLevel().getBlockState(at)),
                                "the rig: the refinery at " + anchor + " stands on its " + cores.size() + " cores");
                        structures.add(cores);
                    }
                })
                .thenIdle(5)
                .thenExecute(() -> onePatternEach(helper, "an oritech refinery", structures,
                        new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("oritech:clay_catalyst_beads"))), new FluidStack(oil(), 1_000)))
                .thenSucceed();
    }

    /** Advanced Rocketry's Chemical Reactor: an item hatch and two fluid hatches that do not know their controller. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = FIELD, timeoutTicks = 300)
    public static void aPatternGoesWholeIntoOneRocketryReactorOfTwo(GameTestHelper helper) {
        ResourceLocation id = ResourceLocation.parse("adv_rocketry:chemical_reactor");
        List<Set<BlockPos>> structures = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    for (BlockPos anchor : ANCHORS) {
                        BlockPos at = helper.absolutePos(anchor.above());
                        helper.setBlock(anchor.above(), facing(block(id.toString()).defaultBlockState(), Direction.NORTH));
                        List<ProjectorBlueprint.Cell> cells = ProjectorBlueprint.cells(helper.getLevel().registryAccess(), id, at, Direction.NORTH);
                        BlueprintPlacer.place(helper.getLevel(), cells.stream().filter(cell -> !cell.position().equals(at)).toList(), Direction.NORTH);
                        Set<BlockPos> blocks = new HashSet<>();
                        cells.forEach(cell -> blocks.add(cell.position().immutable()));
                        structures.add(blocks);
                        helper.assertTrue(helper.getLevel().getBlockEntity(at) instanceof MultiblockMachine machine && machine.scanStructure(),
                                "the rig: the reactor at " + anchor + " stands");
                    }
                })
                .thenIdle(5)
                .thenExecute(() -> onePatternEach(helper, "a rocketry chemical reactor", structures,
                        new ItemStack(Items.BONE, 2), new FluidStack(Fluids.WATER, 100)))
                .thenSucceed();
    }

    /**
     * NuclearCraft: every port of a standing structure is that structure, and one of a structure
     * that does not stand is a block of its own. The link is set by hand, as its controller sets
     * it; no reactor is built here.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 100)
    public static void theTwoPortsOfAReactorAreItsController(GameTestHelper helper) {
        BlockPos controllerAt = new BlockPos(1, 1, 1);
        List<BlockPos> ports = List.of(new BlockPos(3, 1, 1), new BlockPos(3, 1, 3));
        helper.setBlock(controllerAt, block("nuclearcraft:fission_reactor_controller"));
        if (!(helper.getBlockEntity(controllerAt) instanceof MultiblockControllerBE controller)) {
            throw new GameTestAssertException("the rig: no reactor controller");
        }
        for (BlockPos port : ports) {
            helper.setBlock(port, block("nuclearcraft:fission_reactor_port"));
            if (!(helper.getBlockEntity(port) instanceof MultiblockPortBE entity)) {
                throw new GameTestAssertException("the rig: no reactor port at " + port);
            }
            entity.setControllerPos(helper.absolutePos(controllerAt));
        }
        for (boolean standing : new boolean[] {false, true}) {
            controller.formed = standing;
            for (BlockPos port : ports) {
                helper.assertValueEqual(inTheRig(helper, WholePush.machineAt(helper.getLevel(), helper.absolutePos(port))),
                        standing ? controllerAt : port, "the machine a port is of, its reactor " + (standing ? "" : "not ") + "standing");
            }
        }
        controller.formed = false;
        helper.succeed();
    }

    // ------------------------------------------------------------------ the rig

    /**
     * The first pattern goes whole into one of the two, the second into the other, and a third
     * waits while both hold one. Which ports take the item and which the fluid is found by
     * trying them, and the two pads of a structure are never on one block.
     */
    private static void onePatternEach(GameTestHelper helper, String name, List<Set<BlockPos>> structures, ItemStack item, FluidStack fluid) {
        List<Port> itemPorts = new ArrayList<>();
        List<Port> fluidPorts = new ArrayList<>();
        Set<BlockPos> taken = new HashSet<>();
        structures.forEach(taken::addAll);
        for (Set<BlockPos> structure : structures) {
            List<Port> items = ports(helper, structure, taken, (pos, side) -> itemsAt(helper, pos, side) instanceof IItemHandler handler
                    && ItemHandlerHelper.insertItem(handler, item.copy(), true).isEmpty());
            List<Port> fluids = ports(helper, structure, taken, (pos, side) -> tanksAt(helper, pos, side) instanceof IFluidHandler handler
                    && handler.fill(fluid.copy(), IFluidHandler.FluidAction.SIMULATE) == fluid.getAmount());
            Port forItem = items.isEmpty() ? null : items.getFirst();
            Port forFluid = fluids.stream().filter(port -> forItem != null && !port.pos.equals(forItem.pos)
                    && !port.pos.relative(port.side).equals(forItem.pos.relative(forItem.side))).findFirst().orElse(null);
            helper.assertTrue(forItem != null && forFluid != null, "the rig: " + name + " has a port for the item and another block for the fluid: "
                    + items.size() + " and " + fluids.size() + " open faces");
            itemPorts.add(forItem);
            fluidPorts.add(forFluid);
            taken.add(forItem.pos.relative(forItem.side));
            taken.add(forFluid.pos.relative(forFluid.side));
        }
        BlockPos first = WholePush.machineAt(helper.getLevel(), itemPorts.getFirst().pos);
        for (int structure = 0; structure < structures.size(); structure++) {
            BlockPos machine = WholePush.machineAt(helper.getLevel(), itemPorts.get(structure).pos);
            helper.assertValueEqual(WholePush.machineAt(helper.getLevel(), fluidPorts.get(structure).pos), machine,
                    "both ports of " + name + " are one machine");
            helper.assertTrue(structure == 0 || !machine.equals(first), "and the two are not the same one");
        }

        LogicPadTests.barrel(helper, SOURCE);
        List<PadFace> pads = new ArrayList<>();
        for (int structure = 0; structure < structures.size(); structure++) {
            for (Port port : List.of(itemPorts.get(structure), fluidPorts.get(structure))) {
                pads.add(padOn(helper, inTheRig(helper, port.pos), port.side));
            }
        }
        ModernIndustrializationTests.link(helper, pads);
        PadFace door = face(helper, SOURCE_PAD);
        WholePush.Busy busy = new WholePush.Busy() {
            @Override
            public boolean holds(ItemStack stack) {
                return ItemStack.isSameItem(stack, item);
            }

            @Override
            public boolean holds(FluidStack held) {
                return FluidStack.isSameFluid(held, fluid);
            }
        };
        for (int pattern = 1; pattern <= structures.size(); pattern++) {
            helper.assertTrue(door.pushWhole(List.of(item.copy()), List.of(fluid.copy()), EnumSet.of(Direction.SOUTH), busy),
                    "pattern " + pattern + " goes whole into " + name + ": " + held(helper, itemPorts, fluidPorts, item, fluid));
        }
        String one = item.getCount() + "/" + fluid.getAmount();
        helper.assertValueEqual(held(helper, itemPorts, fluidPorts, item, fluid), one + ", " + one, "each of the two holds one whole pattern");
        helper.assertTrue(!door.pushWhole(List.of(item.copy()), List.of(fluid.copy()), EnumSet.of(Direction.SOUTH), busy),
                "a third waits while both hold one");
        LOGGER.info("[compat] a pattern of {} and {} mB of {} into two of {}, a pad on each item and each fluid port: {}",
                item, fluid.getAmount(), BuiltInRegistries.FLUID.getKey(fluid.getFluid()), name, held(helper, itemPorts, fluidPorts, item, fluid));
    }

    private static List<Port> ports(GameTestHelper helper, Set<BlockPos> structure, Set<BlockPos> taken, BiPredicate<BlockPos, Direction> takes) {
        List<Port> found = new ArrayList<>();
        for (BlockPos pos : structure.stream().sorted().toList()) {
            for (Direction side : Direction.values()) {
                BlockPos beside = pos.relative(side);
                if (!taken.contains(beside) && helper.getLevel().getBlockState(beside).isAir() && takes.test(pos, side)) {
                    found.add(new Port(pos, side));
                }
            }
        }
        return found;
    }

    private static String held(GameTestHelper helper, List<Port> itemPorts, List<Port> fluidPorts, ItemStack item, FluidStack fluid) {
        List<String> all = new ArrayList<>();
        for (int structure = 0; structure < itemPorts.size(); structure++) {
            IItemHandler items = itemsAt(helper, itemPorts.get(structure).pos, itemPorts.get(structure).side);
            IFluidHandler tanks = tanksAt(helper, fluidPorts.get(structure).pos, fluidPorts.get(structure).side);
            int count = 0;
            for (int slot = 0; items != null && slot < items.getSlots(); slot++) {
                count += ItemStack.isSameItem(items.getStackInSlot(slot), item) ? items.getStackInSlot(slot).getCount() : 0;
            }
            int amount = 0;
            for (int tank = 0; tanks != null && tank < tanks.getTanks(); tank++) {
                amount += FluidStack.isSameFluid(tanks.getFluidInTank(tank), fluid) ? tanks.getFluidInTank(tank).getAmount() : 0;
            }
            all.add(count + "/" + amount);
        }
        return String.join(", ", all);
    }

    private static IItemHandler itemsAt(GameTestHelper helper, BlockPos pos, Direction side) {
        return helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, pos, side);
    }

    private static IFluidHandler tanksAt(GameTestHelper helper, BlockPos pos, Direction side) {
        return helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
    }

    private static BlockState facing(BlockState state, Direction front) {
        return state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? state.setValue(BlockStateProperties.HORIZONTAL_FACING, front)
                : state.hasProperty(BlockStateProperties.FACING) ? state.setValue(BlockStateProperties.FACING, front) : state;
    }

    private static Fluid oil() {
        return BuiltInRegistries.FLUID.getTag(TagKey.create(Registries.FLUID, ResourceLocation.parse("c:oil")))
                .flatMap(tag -> tag.stream().map(holder -> holder.value()).filter(fluid -> fluid.isSource(fluid.defaultFluidState())).findFirst())
                .orElseThrow(() -> new GameTestAssertException("the rig: no fluid under c:oil"));
    }
}
