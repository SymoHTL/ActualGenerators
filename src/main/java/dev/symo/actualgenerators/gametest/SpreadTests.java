package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.ForeignInventories.Battery;
import dev.symo.actualgenerators.gametest.ForeignInventories.Flasks;
import dev.symo.actualgenerators.gametest.ForeignInventories.Tanks;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.behindAPad;
import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.carry;
import static dev.symo.actualgenerators.gametest.LogicPadTests.count;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.linkAll;

/**
 * What an even split does with the share a receiver turns down: it goes round again among those
 * that still take, in the same send. Until 2026-12-23 it waited for the next send, so one hungry
 * machine among twenty-one full ones was fed a twenty-second of what every sender had (Symo:
 * "spawner siphon is full of energy while the crystal charger is empty").
 *
 * <p>The rig, for all four kinds and for both ways in (sent on the pad's clock, pushed through its
 * door): three receivers of one priority, two of them full.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class SpreadTests {
    private static final String PLATFORM = "platform";
    private static final BlockPos FULL = NEAR;
    private static final BlockPos FULL_PAD = NEAR_PAD;
    private static final BlockPos HUNGRY = new BlockPos(3, 1, 1);
    private static final BlockPos HUNGRY_PAD = new BlockPos(3, 1, 2);
    private static final BlockPos FULL_TOO = new BlockPos(4, 1, 1);
    private static final BlockPos FULL_TOO_PAD = new BlockPos(4, 1, 2);

    private SpreadTests() {
    }

    // ------------------------------------------------------------------ sent on the pad's own clock

    /** Energy: the report itself, with a generator for the source and one charger that has room. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aHungryReceiverAmongFullOnesGetsTheWholeSend(GameTestHelper helper) {
        int amount = (int) MachineTier.NONE.linkAmount(TransferKind.ENERGY);
        behindAPad(helper, SOURCE, new Battery(Integer.MAX_VALUE, 10L * amount, Integer.MAX_VALUE));
        behindAPad(helper, FULL, new Battery(1000, 1000, Integer.MAX_VALUE));
        behindAPad(helper, FULL_TOO, new Battery(1000, 1000, Integer.MAX_VALUE));
        Battery hungry = behindAPad(helper, HUNGRY, new Battery(Integer.MAX_VALUE, 0, Integer.MAX_VALUE));
        helper.startSequence()
                .thenExecute(() -> sender(helper, TransferKind.ENERGY))
                .thenWaitUntil(() -> helper.assertTrue(hungry.stored() > 0, "the hungry one gets something"))
                .thenExecute(() -> helper.assertValueEqual(hungry.stored(), (long) amount,
                        "even split of energy: the one receiver with room gets the whole of a send, the full ones' shares too"))
                .thenSucceed();
    }

    /** Items. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aHungryChestAmongFullOnesGetsTheWholeSend(GameTestHelper helper) {
        // One stack: a send looks at every slot anew, so out of a full chest the next slot would make up the rest.
        barrel(helper, SOURCE).setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        stock(barrel(helper, FULL), Items.DIRT);
        stock(barrel(helper, FULL_TOO), Items.DIRT);
        barrel(helper, HUNGRY);
        PadChannel out = sender(helper, TransferKind.ITEM);
        helper.assertTrue(out.amount() >= 3, "the rig: a send of " + out.amount() + " has a share for each");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(count(helper, HUNGRY, Items.COBBLESTONE) > 0, "the hungry one gets something"))
                .thenExecute(() -> helper.assertValueEqual(count(helper, HUNGRY, Items.COBBLESTONE), out.amount(),
                        "even split of items: the one chest with room gets the whole of a send, the full ones' shares too"))
                .thenSucceed();
    }

    /** A fluid. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aHungryTankAmongFullOnesGetsTheWholeSend(GameTestHelper helper) {
        int amount = (int) MachineTier.NONE.linkAmount(TransferKind.FLUID);
        behindAPad(helper, SOURCE, new Tanks(Integer.MAX_VALUE, new FluidStack(Fluids.WATER, 10 * amount)));
        behindAPad(helper, FULL, new Tanks(1000, new FluidStack(Fluids.WATER, 1000)));
        behindAPad(helper, FULL_TOO, new Tanks(1000, new FluidStack(Fluids.WATER, 1000)));
        Tanks hungry = behindAPad(helper, HUNGRY, new Tanks(Integer.MAX_VALUE, FluidStack.EMPTY));
        helper.startSequence()
                .thenExecute(() -> sender(helper, TransferKind.FLUID))
                .thenWaitUntil(() -> helper.assertTrue(hungry.amountOf(Fluids.WATER) > 0, "the hungry one gets something"))
                .thenExecute(() -> helper.assertValueEqual(hungry.amountOf(Fluids.WATER), amount,
                        "even split of a fluid: the one tank with room gets the whole of a send, the full ones' shares too"))
                .thenSucceed();
    }

    /** And a chemical. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aHungryFlaskAmongFullOnesGetsTheWholeSend(GameTestHelper helper) {
        int amount = (int) MachineTier.NONE.linkAmount(TransferKind.CHEMICAL);
        behindAPad(helper, SOURCE, new Flasks(1, Long.MAX_VALUE).with(0, ForeignInventories.GAS, 10L * amount));
        behindAPad(helper, FULL, new Flasks(1, 1000).with(0, ForeignInventories.GAS, 1000));
        behindAPad(helper, FULL_TOO, new Flasks(1, 1000).with(0, ForeignInventories.GAS, 1000));
        Flasks hungry = behindAPad(helper, HUNGRY, new Flasks(1, Long.MAX_VALUE));
        helper.startSequence()
                .thenExecute(() -> sender(helper, TransferKind.CHEMICAL))
                .thenWaitUntil(() -> helper.assertTrue(hungry.amountOf(ForeignInventories.GAS) > 0, "the hungry one gets something"))
                .thenExecute(() -> helper.assertValueEqual(hungry.amountOf(ForeignInventories.GAS), (long) amount,
                        "even split of a chemical: the one flask with room gets the whole of a send, the full ones' shares too"))
                .thenSucceed();
    }

    // ------------------------------------------------------------------ pushed through a pad's door

    /** A push of each kind: what the full ones turn down is not handed back, and the promise before it says the same. */
    @GameTest(template = PLATFORM)
    public static void aPushedStackGoesWholeToTheOneWithRoom(GameTestHelper helper) {
        barrel(helper, SOURCE);
        stock(barrel(helper, FULL), Items.DIRT);
        stock(barrel(helper, FULL_TOO), Items.DIRT);
        barrel(helper, HUNGRY);
        door(helper, TransferKind.ITEM);
        IItemHandler door = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(SOURCE_PAD), Direction.NORTH);
        helper.assertTrue(door != null, "the pad's face answers for items");
        ItemStack stack = new ItemStack(Items.COBBLESTONE, 64);
        helper.assertValueEqual(door.insertItem(0, stack, true).getCount(), 0, "a simulated push of 64 is promised whole");
        helper.assertValueEqual(door.insertItem(0, stack, false).getCount(), 0, "even split: a push of 64 comes back empty");
        helper.assertValueEqual(count(helper, HUNGRY, Items.COBBLESTONE), 64, "all of it is in the one chest with room");
        helper.succeed();
    }

    @GameTest(template = PLATFORM)
    public static void aPushedFluidGoesWholeToTheOneWithRoom(GameTestHelper helper) {
        barrel(helper, SOURCE);
        behindAPad(helper, FULL, new Tanks(1000, new FluidStack(Fluids.WATER, 1000)));
        behindAPad(helper, FULL_TOO, new Tanks(1000, new FluidStack(Fluids.WATER, 1000)));
        Tanks hungry = behindAPad(helper, HUNGRY, new Tanks(5000, FluidStack.EMPTY));
        door(helper, TransferKind.FLUID);
        IFluidHandler door = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                helper.absolutePos(SOURCE_PAD), Direction.NORTH);
        helper.assertTrue(door != null, "the pad's face answers for fluid");
        FluidStack water = new FluidStack(Fluids.WATER, 3000);
        helper.assertValueEqual(door.fill(water, IFluidHandler.FluidAction.SIMULATE), 3000, "a simulated push is promised whole");
        helper.assertValueEqual(door.fill(water, IFluidHandler.FluidAction.EXECUTE), 3000, "even split: a push of 3,000 mB is taken whole");
        helper.assertValueEqual(hungry.amountOf(Fluids.WATER), 3000, "all of it is in the one tank with room");
        helper.assertValueEqual(door.fill(water, IFluidHandler.FluidAction.SIMULATE), 2000,
                "and no more is promised than the 2,000 mB it still holds, however often the split goes round");
        helper.succeed();
    }

    @GameTest(template = PLATFORM)
    public static void aPushedChemicalGoesWholeToTheOneWithRoom(GameTestHelper helper) {
        barrel(helper, SOURCE);
        behindAPad(helper, FULL, new Flasks(1, 1000).with(0, ForeignInventories.GAS, 1000));
        behindAPad(helper, FULL_TOO, new Flasks(1, 1000).with(0, ForeignInventories.GAS, 1000));
        Flasks hungry = behindAPad(helper, HUNGRY, new Flasks(1, 5000));
        door(helper, TransferKind.CHEMICAL);
        PadFace door = face(helper, SOURCE_PAD);
        helper.assertValueEqual(door.pushChemical(ForeignInventories.GAS, 3000, true), 3000L, "a simulated push is promised whole");
        helper.assertValueEqual(door.pushChemical(ForeignInventories.GAS, 3000, false), 3000L, "even split: a push of 3,000 mB is taken whole");
        helper.assertValueEqual(hungry.amountOf(ForeignInventories.GAS), 3000L, "all of it is in the one flask with room");
        helper.assertValueEqual(door.pushChemical(ForeignInventories.GAS, 3000, true), 2000L,
                "and no more is promised than the 2,000 mB it still holds");
        helper.succeed();
    }

    /** A charge; and a block that takes 4,000 FE a call gets its 4,000 and no more, however often the split comes back to it. */
    @GameTest(template = PLATFORM)
    public static void aPushedChargeGoesToTheOneWithRoomAndNotPastItsRate(GameTestHelper helper) {
        barrel(helper, SOURCE);
        behindAPad(helper, FULL, new Battery(1000, 1000, Integer.MAX_VALUE));
        behindAPad(helper, FULL_TOO, new Battery(1000, 1000, Integer.MAX_VALUE));
        Battery hungry = behindAPad(helper, HUNGRY, new Battery(Integer.MAX_VALUE, 0, 4000));
        door(helper, TransferKind.ENERGY);
        IEnergyStorage door = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                helper.absolutePos(SOURCE_PAD), Direction.NORTH);
        helper.assertTrue(door != null, "the pad's face answers for FE");
        helper.assertValueEqual(door.receiveEnergy(3000, true), 3000, "a simulated push is promised whole");
        helper.assertValueEqual(door.receiveEnergy(3000, false), 3000, "even split: a push of 3,000 FE is taken whole");
        helper.assertValueEqual(hungry.stored(), 3000L, "all of it is in the one block with room");
        helper.assertValueEqual(door.receiveEnergy(6000, true), 4000, "6,000 FE at a block that takes 4,000 a call: promised 4,000");
        helper.assertValueEqual(door.receiveEnergy(6000, false), 4000, "and 4,000 taken, not its share and then its rate on top");
        helper.succeed();
    }

    // ------------------------------------------------------------------ the rig

    private static PadChannel sender(GameTestHelper helper, TransferKind kind) {
        PadChannel out = linked(helper, kind);
        out.setRole(false, true);
        out.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        return out;
    }

    private static void door(GameTestHelper helper, TransferKind kind) {
        PadChannel pushing = linked(helper, kind);
        pushing.setRole(false, false);
        pushing.setPush(true);
        pushing.setRedstoneMode(PadAction.PUSH, RedstoneMode.ALWAYS);
    }

    /** The four pads on one paid network carrying this kind, the three receivers alike, the source pad on Even split. */
    private static PadChannel linked(GameTestHelper helper, TransferKind kind) {
        linkAll(helper, SOURCE_PAD, FULL_PAD, HUNGRY_PAD, FULL_TOO_PAD);
        carry(helper, ITEMS, kind);
        for (BlockPos pad : new BlockPos[] {FULL_PAD, HUNGRY_PAD, FULL_TOO_PAD}) {
            face(helper, pad).link(ITEMS, kind).setRole(true, false);
        }
        PadChannel link = face(helper, SOURCE_PAD).link(ITEMS, kind);
        link.setDistribution(Distribution.EVEN_SPLIT);
        return link;
    }

    /** Every slot of a barrel full of this. */
    private static void stock(Container barrel, Item item) {
        for (int slot = 0; slot < barrel.getContainerSize(); slot++) {
            barrel.setItem(slot, new ItemStack(item, 64));
        }
    }
}
