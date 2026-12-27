package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.ForeignInventories.Flasks;
import dev.symo.actualgenerators.gametest.StandInSystem.WayIn;
import dev.symo.actualgenerators.logistics.ChemicalStore;
import dev.symo.actualgenerators.logistics.FilterContents.Entry;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PatternParts;
import dev.symo.actualgenerators.logistics.SystemStores;
import dev.symo.actualgenerators.logistics.WholePush;
import dev.symo.actualgenerators.machine.TransferKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;

import static dev.symo.actualgenerators.gametest.ForeignInventories.ACID;
import static dev.symo.actualgenerators.gametest.ForeignInventories.GAS;
import static dev.symo.actualgenerators.gametest.ForeignInventories.STRONG_ACID;
import static dev.symo.actualgenerators.gametest.ForeignInventories.install;

/**
 * An AE2 pattern with a chemical in it: the chemical is a part like an item or a fluid, and the
 * pattern goes whole into one machine or waits ({@link WholePush}). Over stand-ins, with neither AE2
 * nor a mod with chemicals in the room; with both of them {@link MekanismChemicalTests}.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PatternChemicalTests {
    private static final String ARENA = "arena";
    private static final BlockPos NEAR = new BlockPos(4, 2, 2);
    private static final BlockPos FAR = new BlockPos(7, 2, 2);
    private static final int CHANNEL = 0;
    private static final ItemStack IRON = new ItemStack(Items.RAW_IRON);

    private PatternChemicalTests() {
    }

    /** Item slots and tanks for chemicals behind every face, as a machine of Mekanism's has on a face that takes both. */
    private static final class Vessel extends ItemStackHandler implements ChemicalStore {
        final Flasks tanks;
        /** Says yes to a simulated insert of a chemical and no to the real one. */
        boolean breaksItsPromise;

        Vessel(int slots, Flasks tanks) {
            super(slots);
            this.tanks = tanks;
        }

        /** Items, then the acid, the strong acid and the gas in its tanks. */
        String holds() {
            int items = 0;
            for (int slot = 0; slot < getSlots(); slot++) {
                items += getStackInSlot(slot).getCount();
            }
            return items + "/" + tanks.amountOf(ACID) + "/" + tanks.amountOf(STRONG_ACID) + "/" + tanks.amountOf(GAS);
        }

        @Override
        public int tanks() {
            return tanks.tanks();
        }

        @Override
        public @Nullable ResourceLocation chemicalIn(int tank) {
            return tanks.chemicalIn(tank);
        }

        @Override
        public long amountIn(int tank) {
            return tanks.amountIn(tank);
        }

        @Override
        public boolean isFor(int tank, ResourceLocation chemical) {
            return tanks.isFor(tank, chemical);
        }

        @Override
        public boolean takes(int tank, ResourceLocation chemical) {
            return tanks.takes(tank, chemical);
        }

        @Override
        public long insert(ResourceLocation chemical, long amount, boolean simulate) {
            return breaksItsPromise && !simulate ? 0 : tanks.insert(chemical, amount, simulate);
        }

        @Override
        public long extract(ResourceLocation chemical, long amount, boolean simulate) {
            return tanks.extract(chemical, amount, simulate);
        }
    }

    /**
     * An item and 400 mB of an acid: the nearer machine's one tank holds a gas, so the pattern goes into the
     * one behind it, ten times until its tank is full, and the eleventh waits with nothing moved. A pattern
     * of the chemical alone goes as well.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aPatternWithAChemicalGoesWholeIntoOneMachine(GameTestHelper helper) {
        PadFace door = rig(helper);
        Vessel near = install(helper, NEAR, new Vessel(1, new Flasks(1, 4_000).with(0, GAS, 100)));
        Vessel far = install(helper, FAR, new Vessel(1, new Flasks(1, 4_000)));
        for (int pushed = 1; pushed <= 10; pushed++) {
            helper.assertTrue(push(door, null, IRON, dose(ACID, 400)), "push " + pushed + " of an item and an acid goes");
            helper.assertValueEqual(far.holds(), pushed + "/" + 400 * pushed + "/0/0", "whole into the machine whose tank is free, push " + pushed);
        }
        helper.assertTrue(!push(door, null, IRON, dose(ACID, 400)), "with its tank full the pattern waits");
        helper.assertValueEqual(far.holds() + " and " + near.holds(), "10/4000/0/0 and 0/0/0/100", "and neither machine got a part of it");
        helper.assertTrue(push(door, null, null, dose(GAS, 400)), "a pattern of a gas alone goes");
        helper.assertValueEqual(near.holds(), "0/0/0/500", "to the gas in the nearer one");
        helper.succeed();
    }

    /** Two chemicals want two tanks: one free is not planned for both. One that holds one of the two already has room for it. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void twoChemicalsOfAPatternAreNotBothPlannedIntoTheOneFreeTank(GameTestHelper helper) {
        PadFace door = rig(helper);
        Vessel full = install(helper, NEAR, new Vessel(1, new Flasks(2, 4_000).with(0, GAS, 100)));
        helper.assertTrue(!push(door, null, IRON, dose(ACID, 400), dose(STRONG_ACID, 50)), "two acids wait while one tank is free");
        helper.assertValueEqual(full.holds(), "0/0/0/100", "and nothing of the pattern moved");
        for (List<PatternParts.Dose> order : List.of(List.of(dose(ACID, 400), dose(STRONG_ACID, 50)), List.of(dose(STRONG_ACID, 50), dose(ACID, 400)))) {
            Vessel free = install(helper, FAR, new Vessel(1, new Flasks(2, 4_000)));
            helper.assertTrue(push(door, null, IRON, order.toArray(PatternParts.Dose[]::new)), "with two tanks free they go");
            helper.assertValueEqual(free.holds(), "1/400/50/0", "whole into the machine that has them");
            Vessel half = install(helper, FAR, new Vessel(1, new Flasks(2, 4_000).with(1, ACID, 500)));
            helper.assertTrue(push(door, null, IRON, order.toArray(PatternParts.Dose[]::new)), "one tank free and one with an acid of the pattern take both");
            helper.assertValueEqual(half.holds(), "1/900/50/0", "the acid it held is topped up and the other has the free tank");
        }
        helper.succeed();
    }

    /** AE2's blocking: a machine that still holds a chemical of one of the patterns is busy, whatever its slots hold. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aBlockingPusherWaitsForAChemicalLeftInAMachine(GameTestHelper helper) {
        PadFace door = rig(helper);
        Vessel machine = install(helper, NEAR, new Vessel(1, new Flasks(1, 4_000).with(0, ACID, 5)));
        helper.assertTrue(!push(door, busyWith(ACID), IRON, dose(ACID, 400)), "five millibuckets of the pattern's acid are left in the machine: it waits");
        helper.assertValueEqual(machine.holds(), "0/5/0/0", "and nothing of the pattern moved");
        helper.assertTrue(push(door, busyWith(GAS), IRON, dose(ACID, 400)), "an acid no pattern of the pusher names keeps nothing waiting");
        machine.tanks.extract(ACID, 4_000, false);
        machine.setStackInSlot(0, ItemStack.EMPTY);
        helper.assertTrue(push(door, busyWith(ACID), IRON, dose(ACID, 400)), "the emptied machine takes the next one");
        helper.assertValueEqual(machine.holds(), "1/400/0/0", "in the emptied machine");
        helper.succeed();
    }

    /** The receiving pad has its say for a chemical as for the rest: its filter, and a Keep the pattern would go over. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aPadsFilterAndKeepHoldForAPatternsChemical(GameTestHelper helper) {
        PadFace door = rig(helper);
        Vessel machine = install(helper, NEAR, new Vessel(1, new Flasks(1, 4_000)));
        BlockPos pad = NEAR.south();
        PadChannel link = LogicPadTests.face(helper, pad, Direction.NORTH).link(CHANNEL, TransferKind.CHEMICAL);
        link.setKeep(300);
        helper.assertTrue(!push(door, null, IRON, dose(ACID, 400)), "a Keep of 300 mB is less than the pattern brings: it waits");
        link.setKeep(500);
        SystemStoreTests.filter(helper, pad, TransferKind.CHEMICAL, Entry.ofChemical(ACID).withBlacklist(true));
        helper.assertTrue(!push(door, null, IRON, dose(ACID, 400)), "a filter that denies the acid keeps the pattern out");
        helper.assertValueEqual(machine.holds(), "0/0/0/0", "nothing of the two moved");
        SystemStoreTests.filter(helper, pad, TransferKind.CHEMICAL, Entry.ofChemical(ACID));
        helper.assertTrue(push(door, null, IRON, dose(ACID, 400)), "with the acid allowed and a Keep of 500 mB it goes");
        helper.assertTrue(!push(door, null, IRON, dose(ACID, 400)), "and the next would be more than the Keep");
        helper.assertValueEqual(machine.holds(), "1/400/0/0", "in the machine");
        helper.succeed();
    }

    /** A machine that says it takes the chemical and then does not: the chemical goes back into the block that pushed. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aChemicalRefusedAfterAPromiseGoesBackIntoThePusher(GameTestHelper helper) {
        PadFace door = rig(helper);
        Vessel pusher = install(helper, PatternPushTests.PUSHER, new Vessel(1, new Flasks(1, 4_000)));
        Vessel liar = install(helper, NEAR, new Vessel(1, new Flasks(1, 4_000)));
        liar.breaksItsPromise = true;
        helper.assertTrue(push(door, null, IRON, dose(ACID, 400)), "the rig: the machine promises to take the pattern");
        helper.assertValueEqual(liar.holds() + " and " + pusher.holds(), "1/0/0/0 and 0/400/0/0", "the machine, and the pusher with the acid it got back");
        helper.succeed();
    }

    /**
     * A whole ME system that keeps chemicals takes the pattern's chemical with the rest, and a blocking
     * pusher waits while the system holds one of them. One that keeps none takes no part of the pattern.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aPatternWithAChemicalGoesIntoASystemThatKeepsThem(GameTestHelper helper) {
        PadFace door = rig(helper);
        StandInSystem plain = new StandInSystem(100_000);
        install(helper, NEAR, new WayIn(plain));
        helper.assertTrue(!push(door, null, IRON, dose(ACID, 400)), "a system that keeps no chemicals: the pattern waits");
        helper.assertValueEqual(plain.total(), 0L, "items of it in the system");
        StandInSystem system = new StandInSystem(100_000).with(GAS, 1_000);
        install(helper, NEAR, new WayIn(system));
        helper.assertTrue(push(door, busyWith(ACID), IRON, dose(ACID, 400)), "one that keeps them takes the pattern");
        helper.assertValueEqual(system.holds(IRON) + "/" + system.holds(ACID), "1/400", "the item and the acid in the system");
        helper.runAfterDelay(SystemStores.LISTED_FOR + 2, () -> {
            helper.assertTrue(!push(door, busyWith(ACID), IRON, dose(ACID, 400)), "a blocking pusher waits while the acid is in the system");
            helper.assertTrue(push(door, null, IRON, dose(ACID, 400)), "one that does not block pushes on");
            helper.assertValueEqual(system.holds(ACID), 800L, "the acid of both");
            helper.succeed();
        });
    }

    /** A craft laid out over blocks, one with slots alone and one with a tank alone: each gets its part. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aPatternWithAChemicalIsLaidOutOverASetup(GameTestHelper helper) {
        PadFace door = rig(helper);
        Vessel pedestal = install(helper, NEAR, new Vessel(1, new Flasks(0, 0)));
        Vessel basin = install(helper, FAR, new Vessel(0, new Flasks(1, 1_000)));
        helper.assertTrue(push(door, null, IRON, dose(ACID, 600)), "the item and the acid go into the block that takes each");
        helper.assertValueEqual(pedestal.holds() + " and " + basin.holds(), "1/0/0/0 and 0/600/0/0", "the pedestal and the basin");
        helper.assertTrue(!push(door, null, IRON, dose(ACID, 600)), "and the next waits for the basin");
        helper.assertValueEqual(pedestal.holds() + " and " + basin.holds(), "1/0/0/0 and 0/600/0/0", "the pedestal and the basin after it");
        helper.succeed();
    }

    // ------------------------------------------------------------------ the rig

    /** A barrel that pushes through the pad on its south side, and a receiving pad south of each of the two places. */
    private static PadFace rig(GameTestHelper helper) {
        return PatternPushTests.mixedRig(helper, List.of(NEAR, FAR), TransferKind.ITEM, TransferKind.CHEMICAL);
    }

    private static PatternParts.Dose dose(ResourceLocation chemical, int amount) {
        return new PatternParts.Dose(chemical, amount);
    }

    private static boolean push(PadFace door, WholePush.@Nullable Busy busy, @Nullable ItemStack item, PatternParts.Dose... chemicals) {
        return door.pushWhole(new PatternParts(item == null ? List.of() : List.of(item.copy()), List.of(), Arrays.asList(chemicals)),
                EnumSet.of(Direction.SOUTH), busy);
    }

    private static WholePush.Busy busyWith(ResourceLocation wanted) {
        return new WholePush.Busy() {
            @Override
            public boolean holds(ItemStack stack) {
                return false;
            }

            @Override
            public boolean holds(FluidStack fluid) {
                return false;
            }

            @Override
            public boolean holds(ResourceLocation chemical) {
                return chemical.equals(wanted);
            }
        };
    }
}
