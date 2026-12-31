package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.ChemicalStore;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkTransfer;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PatternParts;
import dev.symo.actualgenerators.logistics.PatternParts.Dose;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.menu.PadAreaMenu;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.function.BiPredicate;

import static dev.symo.actualgenerators.gametest.ForeignInventories.ACID;
import static dev.symo.actualgenerators.gametest.ForeignInventories.GAS;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.behindAPad;
import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.items;
import static dev.symo.actualgenerators.gametest.LogicPadTests.linkAll;
import static dev.symo.actualgenerators.gametest.LogicPadTests.pad;
import static dev.symo.actualgenerators.gametest.LogicPadTests.rightClick;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;

/**
 * What a pad does where the block behind it, a save or a player's bag is not as it is nearly always: tanks that a fluid is
 * spread over, tanks that are gone once they are empty, a number no window lets anybody type, Filters somebody named.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadEdgeTests {
    private static final String PLATFORM = "platform";
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final BlockPos FAR = new BlockPos(4, 1, 1);
    private static final BlockPos FAR_PAD = new BlockPos(4, 1, 2);
    private static final BlockPos MACHINE = new BlockPos(4, 2, 2);
    private static final FluidStack WATER = new FluidStack(Fluids.WATER, 1_000);
    private static final FluidStack LAVA = new FluidStack(Fluids.LAVA, 1_000);

    private PadEdgeTests() {
    }

    // ------------------------------------------------------------------ a pattern and a block's tanks

    /**
     * A block whose fill goes on into the next tank, which it may: first where the fluid is already, then the empty tanks in their
     * order. {@code takes} is what each tank takes, {@code tells} what it says it takes.
     */
    private static final class Spreading implements IFluidHandler {
        private final int capacity;
        private final BiPredicate<Integer, FluidStack> takes;
        private final BiPredicate<Integer, FluidStack> tells;
        private final FluidStack[] tanks;

        private Spreading(int capacity, BiPredicate<Integer, FluidStack> takes, BiPredicate<Integer, FluidStack> tells, FluidStack... tanks) {
            this.capacity = capacity;
            this.takes = takes;
            this.tells = tells;
            this.tanks = tanks;
        }

        private Spreading(int capacity, FluidStack... tanks) {
            this(capacity, (tank, fluid) -> true, (tank, fluid) -> true, tanks);
        }

        private int amountOf(Fluid fluid) {
            return Arrays.stream(tanks).filter(tank -> tank.is(fluid)).mapToInt(FluidStack::getAmount).sum();
        }

        private String waterAndLava() {
            return amountOf(Fluids.WATER) + "/" + amountOf(Fluids.LAVA);
        }

        @Override
        public int getTanks() {
            return tanks.length;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tanks[tank].copy();
        }

        @Override
        public int getTankCapacity(int tank) {
            return capacity;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tells.test(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            int left = resource.getAmount();
            for (boolean empty : new boolean[] {false, true}) {
                for (int tank = 0; tank < tanks.length; tank++) {
                    boolean fits = empty ? tanks[tank].isEmpty() : FluidStack.isSameFluidSameComponents(tanks[tank], resource);
                    int goes = fits && takes.test(tank, resource) ? Math.min(left, capacity - tanks[tank].getAmount()) : 0;
                    if (goes > 0) {
                        left -= goes;
                        if (action.execute()) {
                            tanks[tank] = resource.copyWithAmount(tanks[tank].getAmount() + goes);
                        }
                    }
                }
            }
            return resource.getAmount() - left;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }

    /** The same for chemicals. */
    private static final class SpreadingFlasks implements ChemicalStore {
        private final long capacity;
        private final @Nullable ResourceLocation[] held;
        private final long[] amounts;

        private SpreadingFlasks(int tanks, long capacity) {
            this.capacity = capacity;
            this.held = new ResourceLocation[tanks];
            this.amounts = new long[tanks];
        }

        private String gasAndAcid() {
            long[] sums = new long[2];
            for (int tank = 0; tank < held.length; tank++) {
                sums[0] += GAS.equals(held[tank]) ? amounts[tank] : 0;
                sums[1] += ACID.equals(held[tank]) ? amounts[tank] : 0;
            }
            return sums[0] + "/" + sums[1];
        }

        @Override
        public int tanks() {
            return held.length;
        }

        @Override
        public @Nullable ResourceLocation chemicalIn(int tank) {
            return held[tank];
        }

        @Override
        public long amountIn(int tank) {
            return amounts[tank];
        }

        @Override
        public boolean isFor(int tank, ResourceLocation chemical) {
            return true;
        }

        @Override
        public boolean takes(int tank, ResourceLocation chemical) {
            return takes(tank, chemical, 1);
        }

        @Override
        public boolean takes(int tank, ResourceLocation chemical, long amount) {
            return (held[tank] == null || chemical.equals(held[tank])) && capacity - amounts[tank] >= amount;
        }

        @Override
        public long insert(ResourceLocation chemical, long amount, boolean simulate) {
            long left = amount;
            for (boolean empty : new boolean[] {false, true}) {
                for (int tank = 0; tank < held.length; tank++) {
                    long goes = (empty ? held[tank] == null : chemical.equals(held[tank])) ? Math.min(left, capacity - amounts[tank]) : 0;
                    left -= goes;
                    if (goes > 0 && !simulate) {
                        held[tank] = chemical;
                        amounts[tank] += goes;
                    }
                }
            }
            return amount - left;
        }

        @Override
        public long extract(ResourceLocation chemical, long amount, boolean simulate) {
            return 0;
        }
    }

    private static boolean push(PadFace door, List<FluidStack> fluids, List<Dose> chemicals) {
        return door.pushWhole(new PatternParts(List.of(), fluids.stream().map(FluidStack::copy).toList(), chemicals), EnumSet.of(Direction.SOUTH), null);
    }

    /**
     * Two fluids of a pattern, and a block with some room beside the first and one empty tank: each of them fits alone, and both do
     * not, since what the first has too much runs into the empty tank. The second was sent as well and came back or was gone.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aFluidThatIsSpreadOverTwoTanksLeavesNoneForTheNext(GameTestHelper helper) {
        Spreading little = ForeignInventories.install(helper, MACHINE, new Spreading(4_000, new FluidStack(Fluids.WATER, 3_500), FluidStack.EMPTY));
        PadFace door = PatternPushTests.mixedRig(helper, List.of(MACHINE), TransferKind.FLUID);
        for (List<FluidStack> order : List.of(List.of(WATER, LAVA), List.of(LAVA, WATER))) {
            boolean went = push(door, order, List.of());
            helper.assertTrue(!went && little.waterAndLava().equals("3500/0"),
                    "of 1000 water and 1000 lava, with room for 500 beside the water and one empty tank, the block has now (water/lava) " + little.waterAndLava());
        }
        for (List<FluidStack> order : List.of(List.of(WATER, LAVA), List.of(LAVA, WATER))) {
            Spreading enough = ForeignInventories.install(helper, MACHINE, new Spreading(4_000, new FluidStack(Fluids.WATER, 3_000), FluidStack.EMPTY));
            helper.assertTrue(push(door, order, List.of()), "with room for all of the water beside it the pattern goes");
            helper.assertValueEqual(enough.waterAndLava(), "4000/1000", "water/lava in the block that has the room");
        }
        helper.succeed();
    }

    /**
     * A part larger than any tank of the block takes two of them and leaves the third: 1500 of water kept 500 of lava out of
     * all three, and a pattern that had always gone waited for ever.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void whatNoTankHoldsWholeTakesNoMoreTanksThanItNeeds(GameTestHelper helper) {
        ForeignInventories.install(helper, MACHINE, new Spreading(1_000));
        PadFace door = PatternPushTests.mixedRig(helper, List.of(MACHINE), TransferKind.FLUID);
        FluidStack much = WATER.copyWithAmount(1_500);
        FluidStack little = LAVA.copyWithAmount(500);
        for (List<FluidStack> order : List.of(List.of(much, little), List.of(little, much))) {
            Spreading three = ForeignInventories.install(helper, MACHINE, new Spreading(1_000, FluidStack.EMPTY, FluidStack.EMPTY, FluidStack.EMPTY));
            boolean went = push(door, order, List.of());
            helper.assertTrue(went && three.waterAndLava().equals("1500/500"),
                    "1500 water and 500 lava before three empty tanks of 1000, which hold now (water/lava) " + three.waterAndLava());
            Spreading two = ForeignInventories.install(helper, MACHINE, new Spreading(1_000, FluidStack.EMPTY, FluidStack.EMPTY));
            went = push(door, order, List.of());
            helper.assertTrue(!went && two.waterAndLava().equals("0/0"),
                    "1500 water and 500 lava before two empty tanks of 1000, which hold now (water/lava) " + two.waterAndLava());
        }
        helper.succeed();
    }

    /** The same for two chemicals. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aChemicalThatIsSpreadOverTwoTanksLeavesNoneForTheNext(GameTestHelper helper) {
        SpreadingFlasks little = ForeignInventories.install(helper, MACHINE, new SpreadingFlasks(2, 4_000));
        little.insert(GAS, 3_500, false);
        PadFace door = PatternPushTests.mixedRig(helper, List.of(MACHINE), TransferKind.CHEMICAL);
        Dose gas = new Dose(GAS, 1_000);
        Dose acid = new Dose(ACID, 1_000);
        for (List<Dose> order : List.of(List.of(gas, acid), List.of(acid, gas))) {
            boolean went = push(door, List.of(), order);
            helper.assertTrue(!went && little.gasAndAcid().equals("3500/0"),
                    "of 1000 gas and 1000 acid, with room for 500 beside the gas and one empty tank, the block has now (gas/acid) " + little.gasAndAcid());
        }
        SpreadingFlasks enough = ForeignInventories.install(helper, MACHINE, new SpreadingFlasks(2, 4_000));
        enough.insert(GAS, 3_000, false);
        helper.assertTrue(push(door, List.of(), List.of(gas, acid)), "with room for all of the gas beside it the pattern goes");
        helper.assertValueEqual(enough.gasAndAcid(), "4000/1000", "gas/acid in the block that has the room");
        helper.succeed();
    }

    /** Water may lie in either tank and lava in the first alone: the water, which came first, took the first and the lava came back. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void whatHasOneTankToGoToGoesBeforeWhatHasTwo(GameTestHelper helper) {
        BiPredicate<Integer, FluidStack> lavaFirstOnly = (tank, fluid) -> tank == 0 || fluid.is(Fluids.WATER);
        ForeignInventories.install(helper, MACHINE, new Spreading(4_000));
        PadFace door = PatternPushTests.mixedRig(helper, List.of(MACHINE), TransferKind.FLUID);
        for (List<FluidStack> order : List.of(List.of(WATER, LAVA), List.of(LAVA, WATER))) {
            Spreading block = ForeignInventories.install(helper, MACHINE, new Spreading(4_000, lavaFirstOnly, lavaFirstOnly, FluidStack.EMPTY, FluidStack.EMPTY));
            helper.assertTrue(push(door, order, List.of()), "a pattern with a tank for each of its fluids goes");
            helper.assertValueEqual(block.waterAndLava(), "1000/1000", "water/lava in a block whose first tank alone takes lava");
        }
        helper.succeed();
    }

    /** Three fluids with two tanks each: water and lava, which came first, took both that were for the third, and that one came back. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void eachOfThreeFluidsWithTwoTanksFindsItsOwn(GameTestHelper helper) {
        Fluid ethanol = ModFluids.ETHANOL.source().get();
        FluidStack third = new FluidStack(ethanol, 1_000);
        ForeignInventories.install(helper, MACHINE, new Spreading(4_000));
        PadFace door = PatternPushTests.mixedRig(helper, List.of(MACHINE), TransferKind.FLUID);
        List<String> wrong = new ArrayList<>();
        // Lava goes into two of the three tanks, the other two fluids into another two.
        for (int notForLava = 0; notForLava < 3; notForLava++) {
            for (int notForTheRest = 0; notForTheRest < 3; notForTheRest++) {
                int lava = notForLava;
                int rest = notForTheRest;
                BiPredicate<Integer, FluidStack> named = (tank, fluid) -> tank != (fluid.is(Fluids.LAVA) ? lava : rest);
                for (List<FluidStack> order : List.of(List.of(WATER, LAVA, third), List.of(WATER, third, LAVA), List.of(LAVA, WATER, third),
                        List.of(LAVA, third, WATER), List.of(third, WATER, LAVA), List.of(third, LAVA, WATER))) {
                    // Two tanks for all three of them are one too few.
                    boolean fits = lava != rest;
                    Spreading block = ForeignInventories.install(helper, MACHINE, new Spreading(4_000, named, named, FluidStack.EMPTY, FluidStack.EMPTY, FluidStack.EMPTY));
                    boolean went = push(door, order, List.of());
                    String holds = block.waterAndLava() + "/" + block.amountOf(ethanol);
                    if (went != fits || !holds.equals(fits ? "1000/1000/1000" : "0/0/0")) {
                        wrong.add(order + " with no lava in tank " + lava + " and nothing else in " + rest + ": water/lava/ethanol " + holds);
                    }
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " patterns of three fluids did not go whole or not at all: " + wrong.stream().limit(3).toList());
        helper.succeed();
    }

    /** A block that takes a fluid and says of none of its tanks that they do: whose place it would take nobody knows, so it does not come with others. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aFluidNoTankIsNamedForComesWithNoOther(GameTestHelper helper) {
        Spreading oneTank = ForeignInventories.install(helper, MACHINE, new Spreading(4_000, (tank, fluid) -> true, (tank, fluid) -> fluid.is(Fluids.WATER), FluidStack.EMPTY));
        PadFace door = PatternPushTests.mixedRig(helper, List.of(MACHINE), TransferKind.FLUID);
        boolean went = push(door, List.of(WATER, LAVA), List.of());
        helper.assertTrue(!went && oneTank.waterAndLava().equals("0/0"),
                "of 1000 water and 1000 lava a block with one tank, which says it is for water, has now (water/lava) " + oneTank.waterAndLava());
        helper.assertTrue(push(door, List.of(LAVA), List.of()), "lava alone it takes, whatever it says");
        helper.assertValueEqual(oneTank.waterAndLava(), "0/1000", "water/lava in it then");
        helper.succeed();
    }

    /**
     * Two machines on one channel, and each could hold the whole pattern if it said which tank is for what, or if its tanks were
     * larger: the pattern waits. It was taken for one of an altar's and half of it went into each.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aPatternIsNotHalvedOverTwoMachines(GameTestHelper helper) {
        List<BlockPos> machines = List.of(MACHINE, new BlockPos(7, 2, 2));
        machines.forEach(at -> ForeignInventories.install(helper, at, new Spreading(1_000)));
        PadFace door = PatternPushTests.mixedRig(helper, machines, TransferKind.FLUID);
        BiPredicate<Integer, FluidStack> every = (tank, fluid) -> true;
        BiPredicate<Integer, FluidStack> none = (tank, fluid) -> false;
        FluidStack much = WATER.copyWithAmount(1_500);
        FluidStack little = LAVA.copyWithAmount(500);
        List<String> wrong = new ArrayList<>();
        for (List<FluidStack> order : List.of(List.of(WATER, LAVA), List.of(LAVA, WATER), List.of(much, little), List.of(little, much))) {
            boolean fits = order.contains(WATER);
            List<Spreading> two = machines.stream().map(at -> ForeignInventories.install(helper, at,
                    new Spreading(fits ? 4_000 : 1_000, every, fits ? none : every, FluidStack.EMPTY, FluidStack.EMPTY))).toList();
            boolean went = push(door, order, List.of());
            if (went || two.stream().anyMatch(machine -> !machine.waterAndLava().equals("0/0"))) {
                wrong.add(order + (fits ? " before tanks named for nothing" : " before tanks too small for it") + ": water/lava "
                        + two.stream().map(Spreading::waterAndLava).toList());
            }
        }
        // Two blocks of one tank each are no machine for two fluids, whatever they say: that is a setup.
        List<Spreading> basins = machines.stream().map(at -> ForeignInventories.install(helper, at, new Spreading(4_000, every, none, FluidStack.EMPTY))).toList();
        boolean spread = push(door, List.of(WATER, LAVA), List.of());
        helper.assertTrue(wrong.isEmpty(), "two machines of two tanks were given half a pattern each: " + wrong);
        helper.assertTrue(spread && basins.stream().map(Spreading::waterAndLava).sorted().toList().equals(List.of("0/1000", "1000/0")),
                "two blocks of one tank each take the pattern together, and hold (water/lava) " + basins.stream().map(Spreading::waterAndLava).toList());
        helper.succeed();
    }

    /** The same for two chemicals, one of them more than any flask holds. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aPatternOfChemicalsIsNotHalvedOverTwoMachines(GameTestHelper helper) {
        List<BlockPos> machines = List.of(MACHINE, new BlockPos(7, 2, 2));
        List<SpreadingFlasks> two = machines.stream().map(at -> ForeignInventories.install(helper, at, new SpreadingFlasks(2, 1_000))).toList();
        PadFace door = PatternPushTests.mixedRig(helper, machines, TransferKind.CHEMICAL);
        boolean went = push(door, List.of(), List.of(new Dose(GAS, 1_500), new Dose(ACID, 500)));
        helper.assertTrue(!went && two.stream().allMatch(machine -> machine.gasAndAcid().equals("0/0")),
                "of 1500 gas and 500 acid two machines of two flasks of 1000 were given half a pattern each (gas/acid): " + two.stream().map(SpreadingFlasks::gasAndAcid).toList());
        helper.succeed();
    }

    // ------------------------------------------------------------------ a send and tanks that are gone once empty

    /**
     * The lava on the ground of a Stratum Tank runs out in the middle of a send: its layer is gone, the water moves down to its
     * number, and the send went on behind it. A trickle of lava held the water up to a tenth of a bucket a send.
     */
    @GameTest(template = FIELD)
    public static void aSendGoesOnWhereALayerOfAStratumTankRanOut(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.tank(helper, new BlockPos(8, 2, 8), 3).lay(HatchKind.FLUID);
        BlockPos to = new BlockPos(5, 2, 3);
        ForeignInventories.Tanks receiver = behindAPad(helper, to, new ForeignInventories.Tanks(20_000, FluidStack.EMPTY, FluidStack.EMPTY));
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    rig.tank().tank().fill(new FluidStack(Fluids.LAVA, 100), IFluidHandler.FluidAction.EXECUTE);
                    rig.tank().tank().fill(new FluidStack(Fluids.WATER, 15_000), IFluidHandler.FluidAction.EXECUTE);
                    pad(helper, rig.floor().east(), Direction.WEST);
                    PadChannel out = sendsAtMost(face(helper, rig.floor().east(), Direction.WEST), TransferKind.FLUID, 8_000);
                    LinkTransfer.moveFluid(out, Distribution.NEAREST_FIRST, StoreTests.fluids(helper, rig.floor(), Direction.EAST), List.of(face(helper, to.south())), ITEMS, 8_000, null);
                    helper.assertValueEqual(receiver.amountOf(Fluids.LAVA) + "/" + receiver.amountOf(Fluids.WATER), "100/7900",
                            "lava/water of one send of 8,000 mB out of a Stratum Tank with 100 mB of lava under its water");
                })
                .thenSucceed();
    }

    private static PadChannel sendsAtMost(PadFace pad, TransferKind kind, int amount) {
        pad.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, ModItems.ULTIMATE_TIER_UPGRADE.toStack());
        PadChannel out = pad.link(ITEMS, kind);
        out.setRole(false, true);
        out.setAmount(amount);
        return out;
    }

    /** What a block of another mod may do too: a tank for each fluid there is, and none for one that ran out. */
    private static final class Layers implements IFluidHandler {
        private final List<FluidStack> layers = new ArrayList<>();

        @Override
        public int getTanks() {
            return layers.size();
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tank < layers.size() ? layers.get(tank) : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return Integer.MAX_VALUE;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return true;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            for (FluidStack layer : layers) {
                if (FluidStack.isSameFluidSameComponents(layer, resource)) {
                    FluidStack out = layer.copyWithAmount(Math.min(layer.getAmount(), resource.getAmount()));
                    if (action.execute()) {
                        layer.shrink(out.getAmount());
                        layers.removeIf(FluidStack::isEmpty);
                    }
                    return out;
                }
            }
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return layers.isEmpty() ? FluidStack.EMPTY : drain(layers.getFirst().copyWithAmount(maxDrain), action);
        }
    }

    /** The same out of a block of another mod with three fluids, all of which one send has room for. */
    @GameTest(template = PLATFORM)
    public static void aSendReachesEveryFluidOfABlockThatDropsItsEmptyTanks(GameTestHelper helper) {
        Fluid ethanol = ModFluids.ETHANOL.source().get();
        Layers from = behindAPad(helper, SOURCE, new Layers());
        from.layers.addAll(List.of(new FluidStack(Fluids.LAVA, 100), new FluidStack(Fluids.WATER, 200), new FluidStack(ethanol, 300)));
        ForeignInventories.Tanks to = behindAPad(helper, NEAR, new ForeignInventories.Tanks(20_000, FluidStack.EMPTY, FluidStack.EMPTY, FluidStack.EMPTY));
        PadChannel out = sendsAtMost(face(helper, SOURCE_PAD), TransferKind.FLUID, 8_000);
        LinkTransfer.moveFluid(out, Distribution.NEAREST_FIRST, from, List.of(face(helper, NEAR_PAD)), ITEMS, 8_000, null);
        helper.assertValueEqual(to.amountOf(Fluids.LAVA) + "/" + to.amountOf(Fluids.WATER) + "/" + to.amountOf(ethanol), "100/200/300",
                "lava/water/ethanol of one send out of a block that has a tank for each fluid and none for one that ran out");
        helper.succeed();
    }

    /** {@link Layers} for chemicals. */
    private static final class ChemicalLayers implements ChemicalStore {
        private final List<ResourceLocation> held = new ArrayList<>();
        private final List<Long> amounts = new ArrayList<>();

        @Override
        public int tanks() {
            return held.size();
        }

        @Override
        public @Nullable ResourceLocation chemicalIn(int tank) {
            return tank < held.size() ? held.get(tank) : null;
        }

        @Override
        public long amountIn(int tank) {
            return tank < held.size() ? amounts.get(tank) : 0;
        }

        @Override
        public boolean isFor(int tank, ResourceLocation chemical) {
            return true;
        }

        @Override
        public boolean takes(int tank, ResourceLocation chemical) {
            return false;
        }

        @Override
        public long insert(ResourceLocation chemical, long amount, boolean simulate) {
            return 0;
        }

        @Override
        public long extract(ResourceLocation chemical, long amount, boolean simulate) {
            int tank = held.indexOf(chemical);
            long out = tank < 0 ? 0 : Math.min(amount, amounts.get(tank));
            if (out > 0 && !simulate) {
                amounts.set(tank, amounts.get(tank) - out);
                if (amounts.get(tank) == 0) {
                    amounts.remove(tank);
                    held.remove(tank);
                }
            }
            return out;
        }
    }

    /** And for chemicals. */
    @GameTest(template = PLATFORM)
    public static void aSendReachesEveryChemicalOfABlockThatDropsItsEmptyTanks(GameTestHelper helper) {
        ChemicalLayers from = behindAPad(helper, SOURCE, new ChemicalLayers());
        from.held.addAll(List.of(GAS, ACID, ForeignInventories.STRONG_ACID));
        from.amounts.addAll(List.of(100L, 200L, 300L));
        ForeignInventories.Flasks to = behindAPad(helper, NEAR, new ForeignInventories.Flasks(3, 20_000));
        PadChannel out = sendsAtMost(face(helper, SOURCE_PAD), TransferKind.CHEMICAL, 8_000);
        LinkTransfer.moveChemical(out, Distribution.NEAREST_FIRST, from, List.of(face(helper, NEAR_PAD)), ITEMS, 8_000, 8, null);
        helper.assertValueEqual(to.amountOf(GAS) + "/" + to.amountOf(ACID) + "/" + to.amountOf(ForeignInventories.STRONG_ACID), "100/200/300",
                "gas/acid/strong acid of one send out of a block that has a tank for each chemical and none for one that ran out");
        helper.succeed();
    }

    // ------------------------------------------------------------------ a card and a player's bag

    /** A card that names an upgrade the player has none of takes nothing out of the pad; with one in the bag the two change places. */
    @GameTest(template = PLATFORM)
    public static void aPasteKeepsTheUpgradeItHasNoOtherFor(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        ServerPlayer player = testPlayer(helper, "ag-paster");
        fit(helper, SOURCE_PAD, MachineTier.DIAMOND);
        fit(helper, NEAR_PAD, MachineTier.IRON);
        PadLabelFilterTests.holdACardOf(helper, player, SOURCE_PAD);
        ConfigCardItem.applyPad(player, helper.absolutePos(NEAR_PAD), Direction.NORTH, false);
        helper.assertValueEqual(face(helper, NEAR_PAD).tier(), MachineTier.IRON, "the tier of an Iron pad after a card that says Diamond, with no Diamond Upgrade in the bag");
        helper.assertValueEqual(player.getInventory().countItem(ModItems.IRON_TIER_UPGRADE.get()), 0, "Iron Upgrades that came out of it");

        player.getInventory().setItem(9, ModItems.DIAMOND_TIER_UPGRADE.toStack());
        ConfigCardItem.applyPad(player, helper.absolutePos(NEAR_PAD), Direction.NORTH, false);
        helper.assertValueEqual(face(helper, NEAR_PAD).tier(), MachineTier.DIAMOND, "its tier with a Diamond Upgrade in the bag");
        helper.assertTrue(player.getInventory().countItem(ModItems.IRON_TIER_UPGRADE.get()) == 1 && player.getInventory().countItem(ModItems.DIAMOND_TIER_UPGRADE.get()) == 0,
                "the two upgrades did not change places");
        helper.succeed();
    }

    private static void fit(GameTestHelper helper, BlockPos pad, MachineTier tier) {
        face(helper, pad).upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, PadLabelTierTests.stack(tier, 1));
    }

    /** A blank Filter somebody named keeps its name when a run sets a pad up with it: two of them came as one stack under one name. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aRunKeepsTheNamesOfTheFiltersItTakes(GameTestHelper helper) {
        PadAreaTests.row(helper);
        ServerPlayer player = PadAreaTests.withACard(helper);
        ItemStackHandler filters = face(helper, SOURCE_PAD).filterHandler();
        ItemStack second = ModItems.FILTER.toStack();
        FilterItem.setContents(second, FilterContents.EMPTY.add(FilterContents.Entry.ofFluid(WATER)));
        filters.setStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.FLUID), second);
        rightClick(helper, player, SOURCE_PAD, true);
        player.setShiftKeyDown(false);
        PadAreaTests.give(player, ModItems.LOGIC_PAD.get(), 1);
        for (String name : List.of("Ores", "Fuel")) {
            ItemStack named = ModItems.FILTER.toStack();
            named.set(DataComponents.CUSTOM_NAME, Component.literal(name));
            player.getInventory().add(named);
        }
        PadAreaTests.overTheRow(helper, player);
        PadAreaTests.press(helper, player, PadAreaMenu.BUTTON_PLACE);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    ItemStackHandler set = face(helper, PadAreaTests.ROW.getFirst().north(), Direction.SOUTH).filterHandler();
                    List<String> names = new ArrayList<>();
                    for (int slot = 0; slot < set.getSlots(); slot++) {
                        if (!set.getStackInSlot(slot).isEmpty()) {
                            names.add(set.getStackInSlot(slot).getHoverName().getString());
                        }
                    }
                    names.sort(null);
                    helper.assertValueEqual(names, List.of("Fuel", "Ores"), "the names of the two Filters in the pad a run placed");
                })
                .thenSucceed();
    }

    /**
     * A block of another mod may play its owner under the owner's own id. What it pays with is its own: in one tick with a press of
     * the owner's it paid out of the owner's bag.
     */
    @GameTest(template = PLATFORM)
    public static void whoeverPlaysAnotherPlayerPaysOutOfItsOwnBag(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        barrel(helper, FAR);
        fit(helper, SOURCE_PAD, MachineTier.GOLD);
        ServerPlayer owner = testPlayer(helper, "ag-owner");
        ServerPlayer block = testPlayer(helper, "ag-owner");
        block.setUUID(owner.getUUID());
        for (ServerPlayer player : List.of(owner, block)) {
            PadLabelFilterTests.holdACardOf(helper, player, SOURCE_PAD);
            player.getInventory().setItem(9, ModItems.GOLD_TIER_UPGRADE.toStack(3));
        }
        ConfigCardItem.applyPad(owner, helper.absolutePos(NEAR_PAD), Direction.NORTH, false);
        ConfigCardItem.applyPad(block, helper.absolutePos(FAR_PAD), Direction.NORTH, false);
        helper.assertTrue(face(helper, NEAR_PAD).tier() == MachineTier.GOLD && face(helper, FAR_PAD).tier() == MachineTier.GOLD, "the rig: both cards set their pad up");
        helper.assertValueEqual(owner.getInventory().countItem(ModItems.GOLD_TIER_UPGRADE.get()) + "/" + block.getInventory().countItem(ModItems.GOLD_TIER_UPGRADE.get()), "2/2",
                "Gold Upgrades left of three each, with the owner/with who plays them, after each set up one pad in one tick");
        helper.succeed();
    }

    // ------------------------------------------------------------------ a number out of a save

    /** The lowest priority a save can say is the lowest there is: turned round for the sorting it was the highest. */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void theLowestPriorityOfASaveComesLast(GameTestHelper helper) {
        Container from = barrel(helper, SOURCE);
        Container near = barrel(helper, NEAR);
        Container far = barrel(helper, FAR);
        linkAll(helper, SOURCE_PAD, NEAR_PAD, FAR_PAD);
        items(helper, SOURCE_PAD).setRole(false, true);
        items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        items(helper, NEAR_PAD).setRole(true, false);
        items(helper, FAR_PAD).setRole(true, false);
        int[] changed = {0};
        Saves.reload(helper, NEAR_PAD, saved -> {
            for (Tag pad : saved.getList("Faces", Tag.TAG_COMPOUND)) {
                for (Tag link : ((CompoundTag) pad).getList("Channels", Tag.TAG_COMPOUND)) {
                    ((CompoundTag) link).putInt("Priority", Integer.MIN_VALUE);
                    changed[0]++;
                }
            }
        });
        helper.assertTrue(changed[0] > 0 && face(helper, NEAR_PAD).isLinked(), "the rig: the pad came back with another priority");
        from.setItem(0, new ItemStack(Items.COBBLESTONE, 16));
        helper.startSequence()
                .thenIdle(120)
                .thenExecute(() -> helper.assertValueEqual(near.countItem(Items.COBBLESTONE) + "/" + far.countItem(Items.COBBLESTONE), "0/16",
                        "cobblestone in the barrel whose pad has the lowest priority a save can say/in the one with none"))
                .thenSucceed();
    }
}
