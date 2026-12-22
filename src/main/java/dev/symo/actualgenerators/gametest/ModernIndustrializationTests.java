package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static dev.symo.actualgenerators.gametest.CompatTests.ae2Field;
import static dev.symo.actualgenerators.gametest.CompatTests.block;
import static dev.symo.actualgenerators.gametest.CompatTests.call;
import static dev.symo.actualgenerators.gametest.CompatTests.heldBy;
import static dev.symo.actualgenerators.gametest.CompatTests.padOn;
import static dev.symo.actualgenerators.gametest.CompatTests.place;
import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;

/**
 * AE2 patterns of items AND fluids into Modern Industrialization's machines (Symo, 2026-12-22:
 * "what about recepies that hav eitems and fluids? (modern industrialization?)"). Its multiblocks
 * take the two through hatches of their own, so the hatches of one standing structure have to be
 * one machine to the pads ({@code compat/mi/MiCompat}). Registered by {@link CompatTests}, so it
 * runs with {@code -Pcompat} only.
 */
@PrefixGameTestTemplate(false)
public final class ModernIndustrializationTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String PLATFORM = "platform";
    private static final String FIELD = "field";
    private static final String CONTROLLER = "aztech.modern_industrialization.machines.multiblocks.MultiblockMachineBlockEntity";
    private static final String SHAPE = "aztech.modern_industrialization.machines.multiblocks.ShapeMatcher";
    private static final String HATCH = "aztech.modern_industrialization.machines.multiblocks.HatchBlockEntity";
    private static final String HATCH_FLAGS = "aztech.modern_industrialization.machines.multiblocks.HatchFlags";
    private static final String HATCH_TYPES = "aztech.modern_industrialization.machines.multiblocks.HatchTypes";
    /** Two Electric Blast Furnaces with their walls touching: three blocks wide each. */
    private static final List<BlockPos> FURNACES = List.of(new BlockPos(9, 4, 14), new BlockPos(12, 4, 14));
    private static final BlockPos REACTOR = new BlockPos(3, 1, 1);

    private ModernIndustrializationTests() {
    }

    /** One of that mod's multiblocks: where its two input hatches stand and the side of each that is open. */
    private record Structure(BlockPos itemHatch, Direction itemSide, BlockPos fluidHatch, Direction fluidSide) {
    }

    /**
     * A blocking pattern provider with one pad on it, and two Electric Blast Furnaces wall to
     * wall, each with a pad on its item input hatch and one on its fluid input hatch. While a
     * block of each shell is missing no hatch belongs to anything and the pattern is refused
     * with nothing moved. Once they stand, the first pattern goes whole into one furnace, copper
     * and water, the second into the other, and a third waits.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = FIELD, timeoutTicks = 900)
    public static void anAe2PatternOfAnItemAndAFluidGoesWholeIntoOneBlastFurnaceOfTwo(GameTestHelper helper) {
        List<Structure> structures = new ArrayList<>();
        List<BlockPos> holes = new ArrayList<>();
        List<BlockState> shells = new ArrayList<>();
        Object[] provider = new Object[1];
        List<Object> pattern = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    place(helper, SOURCE, "ae2:pattern_provider", Direction.SOUTH);
                    place(helper, SOURCE.north(), "ae2:creative_energy_cell", Direction.SOUTH);
                    for (BlockPos furnace : FURNACES) {
                        helper.setBlock(furnace.below(), Blocks.STONE);
                        place(helper, furnace, "modern_industrialization:electric_blast_furnace", Direction.SOUTH);
                    }
                })
                .thenIdle(2)
                .thenExecute(() -> build(helper, structures, holes, shells))
                .thenWaitUntil(() -> assertMatched(helper, structures, true))
                .thenExecute(() -> {
                    LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
                    List<PadFace> pads = new ArrayList<>();
                    for (Structure structure : structures) {
                        pads.add(padOn(helper, structure.itemHatch, structure.itemSide));
                        pads.add(padOn(helper, structure.fluidHatch, structure.fluidSide));
                    }
                    link(helper, pads);
                    provider[0] = CompatTests.providerAt(helper, SOURCE);
                    call(CompatTests.AE2_CONFIG, call(CompatTests.AE2_PROVIDER_LOGIC, provider[0], "getConfigManager"), "putSetting",
                            ae2Field(CompatTests.AE2_SETTINGS, "BLOCKING_MODE"), CompatTests.ae2Enum(CompatTests.AE2_YES_NO, "YES"));
                    pattern.addAll(CompatTests.ae2Stacks(List.of(new ItemStack(Items.COPPER_INGOT, 2))));
                    pattern.add(CompatTests.ae2Fluid(new FluidStack(Fluids.WATER, 1_000)));
                    for (BlockPos hole : holes) {
                        helper.setBlock(hole, Blocks.AIR);
                    }
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    assertMatched(helper, structures, false);
                    helper.assertFalse(CompatTests.pushAPattern(helper, provider[0], pattern),
                            "with no shell standing the hatches are blocks of their own and the pattern waits: " + held(helper, structures));
                    assertHeld(helper, structures, 0, 0);
                    for (int hole = 0; hole < holes.size(); hole++) {
                        helper.setBlock(holes.get(hole), shells.get(hole));
                    }
                })
                .thenWaitUntil(() -> assertMatched(helper, structures, true))
                .thenExecute(() -> {
                    helper.assertTrue(CompatTests.pushAPattern(helper, provider[0], pattern),
                            "the first pattern goes whole into a furnace: " + CompatTests.stateOf(provider[0]) + ", " + held(helper, structures));
                    int first = heldBy(helper, structures.getFirst().itemHatch, Items.COPPER_INGOT) > 0 ? 0 : 1;
                    helper.assertValueEqual(heldBy(helper, structures.get(first).itemHatch, Items.COPPER_INGOT) + "/"
                                    + fluidIn(helper, structures.get(first).fluidHatch, Fluids.WATER), "2/1000",
                            "copper and water of one pattern are in the same furnace: " + held(helper, structures));
                    helper.assertTrue(CompatTests.pushAPattern(helper, provider[0], pattern),
                            "the second goes into the other furnace: " + held(helper, structures));
                    assertHeld(helper, structures, 2, 1_000);
                    helper.assertFalse(CompatTests.pushAPattern(helper, provider[0], pattern),
                            "a third waits while both hold one: " + held(helper, structures));
                    assertHeld(helper, structures, 2, 1_000);
                    LOGGER.info("[compat] an ae2 pattern of 2 copper + 1000 mB of water into two electric blast furnaces wall to wall, "
                            + "a pad on each item and each fluid hatch: {}", held(helper, structures));
                    helper.assertTrue(!CompatTests.busy(provider[0]), "nothing is left to send: " + CompatTests.stateOf(provider[0]));
                    helper.assertValueEqual(CompatTests.stillInTheProvider(provider[0], Items.COPPER_INGOT), 0, "no copper in the provider");
                })
                .thenSucceed();
    }

    /**
     * The one-block Chemical Reactor with one pad for items and fluids. Fresh, it takes a pattern
     * of copper, water and ethanol whole. With other fluids in all but one of its input tanks
     * each of the two still fits alone, and its empty output tanks call them valid: the pattern
     * waits and nothing moves.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 900)
    public static void anAe2PatternOfAnItemAndTwoFluidsGoesWholeIntoAChemicalReactorOrWaits(GameTestHelper helper) {
        String reactor = "modern_industrialization:chemical_reactor";
        Fluid ethanol = ModFluids.ETHANOL.source().get();
        List<Fluid> others = List.of(Fluids.LAVA, ModFluids.ETHYLENE.source().get(), ModFluids.THERMAL_BRINE.source().get(),
                ModFluids.THERMAL_SLUDGE.source().get());
        List<Object> pattern = new ArrayList<>();
        Object[] provider = new Object[1];
        int[] tanks = new int[1];
        helper.startSequence()
                .thenExecute(() -> {
                    place(helper, SOURCE, "ae2:pattern_provider", Direction.SOUTH);
                    place(helper, SOURCE.north(), "ae2:creative_energy_cell", Direction.SOUTH);
                    place(helper, REACTOR, reactor, Direction.NORTH);
                    // how many fluids it takes from outside, by trying: the measure is not the code under test
                    for (Fluid other : others) {
                        tanks[0] += pour(helper, other) > 0 ? 1 : 0;
                    }
                    helper.assertTrue(tanks[0] >= 2 && tanks[0] < others.size(), "the rig: the reactor takes two fluids or more, "
                            + "and fewer than are tried: " + tanks[0]);
                    helper.setBlock(REACTOR, Blocks.AIR);
                    place(helper, REACTOR, reactor, Direction.NORTH);
                    LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
                    link(helper, List.of(padOn(helper, REACTOR, Direction.SOUTH)));
                    pattern.addAll(CompatTests.ae2Stacks(List.of(new ItemStack(Items.COPPER_INGOT, 2))));
                    pattern.add(CompatTests.ae2Fluid(new FluidStack(Fluids.WATER, 1_000)));
                    pattern.add(CompatTests.ae2Fluid(new FluidStack(ethanol, 500)));
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    provider[0] = CompatTests.providerAt(helper, SOURCE);
                    helper.assertTrue(CompatTests.pushAPattern(helper, provider[0], pattern),
                            "a fresh reactor takes the pattern: " + CompatTests.stateOf(provider[0]));
                    helper.assertValueEqual(reactorHolds(helper, ethanol), "2/1000/500", "whole: copper, water, ethanol");
                    helper.setBlock(REACTOR, Blocks.AIR);
                    place(helper, REACTOR, reactor, Direction.NORTH);
                    // the pad went with the block it was on
                    link(helper, List.of(padOn(helper, REACTOR, Direction.SOUTH)));
                    for (int tank = 0; tank < tanks[0] - 1; tank++) {
                        helper.assertTrue(pour(helper, others.get(tank)) > 0, "the rig: another fluid in input tank " + tank);
                    }
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    helper.assertFalse(CompatTests.pushAPattern(helper, provider[0], pattern),
                            "two fluids wait while one input tank is free: " + reactorHolds(helper, ethanol));
                    helper.assertValueEqual(reactorHolds(helper, ethanol), "0/0/0", "nothing of the pattern moved");
                    helper.assertTrue(!CompatTests.busy(provider[0]), "and nothing is stuck in the provider: "
                            + CompatTests.stateOf(provider[0]));
                    helper.assertTrue(CompatTests.pushAPattern(helper, provider[0], pattern.subList(0, 2)),
                            "copper and water alone still go, so the pad is there and the tank is free: " + reactorHolds(helper, ethanol));
                    helper.assertValueEqual(reactorHolds(helper, ethanol), "2/1000/0", "whole into the free tank");
                    LOGGER.info("[compat] an ae2 pattern of copper, water and ethanol into a chemical reactor: whole when fresh, "
                            + "waits with other fluids in {} of its {} input tanks", tanks[0] - 1, tanks[0]);
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the rig

    /**
     * Has each controller lay its own shape, as that mod's creative wrench does, and stands an
     * item and a fluid input hatch in it where the shape allows one and a side of it is open.
     */
    private static void build(GameTestHelper helper, List<Structure> structures, List<BlockPos> holes, List<BlockState> shells) {
        List<Object> shapes = new ArrayList<>();
        Set<BlockPos> taken = new HashSet<>();
        for (BlockPos furnace : FURNACES) {
            Object shape = call(CONTROLLER, helper.getBlockEntity(furnace), "createShapeMatcher");
            call(SHAPE, shape, "buildMultiblock", helper.getLevel());
            shapes.add(shape);
            taken.add(helper.absolutePos(furnace));
            for (Object pos : (Set<?>) call(SHAPE, shape, "getPositions")) {
                taken.add((BlockPos) pos);
            }
        }
        for (Object shape : shapes) {
            List<BlockPos> spots = new ArrayList<>();
            List<Direction> sides = new ArrayList<>();
            BlockPos hole = null;
            List<BlockPos> positions = new ArrayList<>();
            for (Object pos : (Set<?>) call(SHAPE, shape, "getPositions")) {
                positions.add((BlockPos) pos);
            }
            positions.sort(null);
            for (String type : List.of("ITEM_INPUT", "FLUID_INPUT")) {
                for (BlockPos pos : positions) {
                    Object flags = call(SHAPE, shape, "getHatchFlags", pos);
                    Direction side = openSide(helper, pos, taken);
                    if (flags != null && side != null && !spots.contains(pos)
                            && (Boolean) call(HATCH_FLAGS, flags, "allows", ae2Field(HATCH_TYPES, type))) {
                        spots.add(pos);
                        sides.add(side);
                        taken.add(pos.relative(side));
                        break;
                    }
                }
            }
            if (spots.size() < 2) {
                throw new GameTestAssertException("the rig: no open place for an item and a fluid hatch among " + positions.size());
            }
            for (BlockPos pos : positions) {
                if (!spots.contains(pos)) {
                    hole = pos;
                }
            }
            Structure structure = new Structure(inTheRig(helper, spots.get(0)), sides.get(0),
                    inTheRig(helper, spots.get(1)), sides.get(1));
            helper.setBlock(structure.itemHatch, block("modern_industrialization:steel_item_input_hatch"));
            helper.setBlock(structure.fluidHatch, block("modern_industrialization:steel_fluid_input_hatch"));
            structures.add(structure);
            holes.add(inTheRig(helper, hole));
            shells.add(helper.getLevel().getBlockState(hole));
        }
    }

    /** A position in the world as the rig counts it. The helper's own way back turns it half round. */
    static BlockPos inTheRig(GameTestHelper helper, BlockPos world) {
        return world.subtract(helper.absolutePos(BlockPos.ZERO));
    }

    private static Direction openSide(GameTestHelper helper, BlockPos pos, Set<BlockPos> taken) {
        for (Direction side : Direction.values()) {
            if (!taken.contains(pos.relative(side)) && helper.getLevel().getBlockState(pos.relative(side)).isAir()) {
                return side;
            }
        }
        return null;
    }

    private static void assertMatched(GameTestHelper helper, List<Structure> structures, boolean standing) {
        for (Structure structure : structures) {
            for (BlockPos hatch : List.of(structure.itemHatch, structure.fluidHatch)) {
                helper.assertValueEqual((Boolean) call(HATCH, helper.getBlockEntity(hatch), "isMatched"), standing,
                        "the hatch at " + hatch + " is part of a standing furnace");
            }
        }
    }

    /** The provider's pad pushing items and fluids on one channel, and these pads taking both in on it. */
    /** The pad on {@code SOURCE} as a door for items and fluids, and every one of these receiving both. */
    static void link(GameTestHelper helper, List<PadFace> receivers) {
        List<PadFace> all = new ArrayList<>(List.of(face(helper, SOURCE_PAD)));
        all.addAll(receivers);
        LogicPadTests.linkAll(helper, all.toArray(PadFace[]::new));
        for (TransferKind kind : List.of(TransferKind.ITEM, TransferKind.FLUID)) {
            LogicPadTests.carry(helper, ITEMS, kind);
            PadChannel door = face(helper, SOURCE_PAD).link(ITEMS, kind);
            door.setRole(false, false);
            door.setPush(true);
            for (PadFace receiver : receivers) {
                receiver.link(ITEMS, kind).setRole(true, false);
            }
        }
    }

    private static int pour(GameTestHelper helper, Fluid fluid) {
        return tanksOf(helper, REACTOR).fill(new FluidStack(fluid, 1_000), IFluidHandler.FluidAction.EXECUTE);
    }

    private static IFluidHandler tanksOf(GameTestHelper helper, BlockPos pos) {
        IFluidHandler tanks = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pos), Direction.SOUTH);
        if (tanks == null) {
            throw new GameTestAssertException("the rig: no tanks behind the south face of " + helper.getBlockState(pos));
        }
        return tanks;
    }

    private static int fluidIn(GameTestHelper helper, BlockPos pos, Fluid fluid) {
        IFluidHandler tanks = tanksOf(helper, pos);
        int held = 0;
        for (int tank = 0; tank < tanks.getTanks(); tank++) {
            held += tanks.getFluidInTank(tank).is(fluid) ? tanks.getFluidInTank(tank).getAmount() : 0;
        }
        return held;
    }

    private static String reactorHolds(GameTestHelper helper, Fluid second) {
        return heldBy(helper, REACTOR, Items.COPPER_INGOT) + "/" + fluidIn(helper, REACTOR, Fluids.WATER) + "/"
                + fluidIn(helper, REACTOR, second);
    }

    private static void assertHeld(GameTestHelper helper, List<Structure> structures, int copper, int water) {
        for (Structure structure : structures) {
            helper.assertValueEqual(heldBy(helper, structure.itemHatch, Items.COPPER_INGOT), copper, "copper: " + held(helper, structures));
            helper.assertValueEqual(fluidIn(helper, structure.fluidHatch, Fluids.WATER), water, "water: " + held(helper, structures));
        }
    }

    private static String held(GameTestHelper helper, List<Structure> structures) {
        StringBuilder seen = new StringBuilder();
        for (Structure structure : structures) {
            seen.append(seen.isEmpty() ? "" : ", ").append(heldBy(helper, structure.itemHatch, Items.COPPER_INGOT)).append(" copper + ")
                    .append(fluidIn(helper, structure.fluidHatch, Fluids.WATER)).append(" mB");
        }
        return seen.toString();
    }
}
