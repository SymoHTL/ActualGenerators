package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.ForeignInventories.Flasks;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.ChemicalStore;
import dev.symo.actualgenerators.logistics.Chemicals;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;

import static dev.symo.actualgenerators.gametest.CompatTests.block;
import static dev.symo.actualgenerators.gametest.CompatTests.faceThatTakes;
import static dev.symo.actualgenerators.gametest.CompatTests.heldBy;
import static dev.symo.actualgenerators.gametest.CompatTests.item;
import static dev.symo.actualgenerators.gametest.CompatTests.padOn;
import static dev.symo.actualgenerators.gametest.CompatTests.place;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.behindAPad;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.send;
import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.carry;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.linkAll;

/**
 * Mekanism's own chemicals, tanks, tube and machine at both ends of the pads
 * ({@code compat/mekanism/MekanismCompat}). Registered by {@link CompatTests}, so it runs with
 * {@code -Pcompat} only; everything is asked through {@link Chemicals}, as the pads ask.
 */
@PrefixGameTestTemplate(false)
public final class MekanismChemicalTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String PLATFORM = "platform";
    private static final String ARENA = "arena";
    static final ResourceLocation HYDROGEN = ResourceLocation.parse("mekanism:hydrogen");
    private static final ResourceLocation OXYGEN = ResourceLocation.parse("mekanism:oxygen");
    /** The infuse type a redstone dust is ten millibuckets of. */
    private static final ResourceLocation REDSTONE = ResourceLocation.parse("mekanism:redstone");
    private static final ResourceLocation GASEOUS = ResourceLocation.parse("mekanism:gaseous");
    private static final String TANK = "mekanism:basic_chemical_tank";
    /** Four buckets, well inside a basic tank. */
    static final long FILL = 4_000;

    private MekanismChemicalTests() {
    }

    /**
     * Mekanism's chemical tank gives from its front and takes everywhere else, as its cube does:
     * a pad on the front of a full one, a pad on the back of an empty one. Every millibucket that
     * left one is in the other, and a filter on the sender lets through only what its tag does.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 600)
    public static void aTankGivesFromItsFrontAndTakesOnItsBack(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    tank(helper, SOURCE, Direction.SOUTH);
                    tank(helper, NEAR, Direction.NORTH);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    fill(helper, SOURCE, Direction.NORTH, HYDROGEN);
                    helper.assertTrue(Chemicals.isIn(HYDROGEN, GASEOUS) && !Chemicals.isIn(REDSTONE, GASEOUS),
                            "the rig: hydrogen is under Mekanism's gaseous tag and the redstone infuse type is not");
                    filter(helper, SOURCE_PAD, FilterContents.Entry.ofChemical(REDSTONE));
                    send(helper, TransferKind.CHEMICAL);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(held(helper, SOURCE, HYDROGEN), FILL, "a filter for another chemical holds it all back");
                    filter(helper, SOURCE_PAD, FilterContents.Entry.ofChemical(HYDROGEN).withTag(GASEOUS));
                    LogicPadTests.face(helper, SOURCE_PAD).wakeNetwork();
                })
                .thenWaitUntil(() -> helper.assertValueEqual(held(helper, NEAR, HYDROGEN), FILL, "all of it crosses, by its tag"))
                .thenExecute(() -> helper.assertValueEqual(held(helper, SOURCE, HYDROGEN), 0L, "and none stays behind"))
                .thenSucceed();
    }

    /**
     * Mekanism's Gauge Dropper takes less than a bucket a click: the lava on an Annihilation
     * Furnace's floor stays where it is, and the click says why. No chemical, but Mekanism's own item.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = ARENA)
    public static void aGaugeDropperLeavesTheLavaOnAFurnacesFloor(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos corner = AnnihilationFurnaceTests.CORNER;
        BlockPos controller = MultiblockRigs.controllerPos(corner, AnnihilationFurnaceTests.WIDTH);
        BlockPos floor = corner.offset(1, 1, 1);
        helper.startSequence()
                .thenExecute(() -> MultiblockRigs.buildBox(helper, corner, ModBlocks.ANNIHILATION_FURNACE.get(),
                        AnnihilationFurnaceTests.WIDTH, AnnihilationFurnaceTests.HEIGHT, AnnihilationFurnaceTests.DEPTH, pos -> true))
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(AnnihilationFurnaceTests.furnace(helper, controller).isFormed(), "the rig: the box stands");
                    helper.setBlock(floor, Blocks.LAVA);
                    ItemStack dropper = new ItemStack(item("mekanism:gauge_dropper"));
                    int takes = FluidUtil.getFluidHandler(dropper.copy()).map(tank -> tank.fill(new FluidStack(Fluids.LAVA, 1_000),
                            IFluidHandler.FluidAction.SIMULATE)).orElse(0);
                    helper.assertTrue(takes > 0 && takes < 1_000, "the rig: a gauge dropper takes a part of a bucket, and took " + takes);
                    player.setItemInHand(InteractionHand.MAIN_HAND, dropper);
                    AnnihilationFurnaceTests.clickFront(helper, player, controller);
                    helper.assertBlock(floor, block -> block == Blocks.LAVA, "the lava is still on the floor");
                    helper.assertTrue(FluidUtil.getFluidContained(player.getMainHandItem()).isEmpty(), "and none is in the dropper");
                    helper.assertValueEqual(LogicPadTests.heard(player),
                            List.of("block.actualgenerators.annihilation_furnace.floor_whole_buckets"), "what the click said");
                })
                .thenSucceed();
    }

    /**
     * What a basic tank gives an untiered pad a tick, against the rate of the pad: the tank moves
     * so much a call, and a send makes a call for every tick it covers.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aTanksRateACallDoesNotHoldThePadToATenthOfIt(GameTestHelper helper) {
        Flasks ours = behindAPad(helper, NEAR, new Flasks(1, Long.MAX_VALUE));
        long[] measured = new long[2];
        helper.startSequence()
                .thenExecute(() -> tank(helper, SOURCE, Direction.SOUTH))
                .thenIdle(2)
                .thenExecute(() -> {
                    fill(helper, SOURCE, Direction.NORTH, HYDROGEN);
                    ChemicalStore front = face(helper, SOURCE_PAD).targetChemicals();
                    helper.assertTrue(front != null, "the rig: the pad sees the tank");
                    measured[0] = front.extract(HYDROGEN, Long.MAX_VALUE, true);
                    PadChannel out = face(helper, SOURCE_PAD).link(ITEMS, TransferKind.CHEMICAL);
                    measured[1] = Math.min(FILL, Math.min(out.amount(), measured[0] * out.delayTicks()));
                    send(helper, TransferKind.CHEMICAL);
                    out.setDelay(PadChannel.MAX_DELAY_TICKS);
                    measured[1] = Math.min(FILL, Math.min(out.amount(), measured[0] * out.delayTicks()));
                })
                .thenWaitUntil(() -> helper.assertTrue(ours.amountOf(HYDROGEN) > 0, "a send goes out"))
                .thenExecute(() -> {
                    LOGGER.info("[compat] a basic chemical tank gives {} mB a call; one send of a pad moved {} of its {} mB",
                            measured[0], ours.amountOf(HYDROGEN), FILL);
                    helper.assertValueEqual(ours.amountOf(HYDROGEN), measured[1], "one send carries the pad's Amount, or all the tank gives over it");
                })
                .thenSucceed();
    }

    /** A tank ejects out of its front, with nobody asking it to: into the pad's door, across the network, all of it. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 600)
    public static void aTankEjectsThroughAPadsDoor(GameTestHelper helper) {
        Flasks ours = behindAPad(helper, NEAR, new Flasks(1, Long.MAX_VALUE));
        helper.startSequence()
                .thenExecute(() -> tank(helper, SOURCE, Direction.SOUTH))
                .thenIdle(2)
                .thenExecute(() -> {
                    fill(helper, SOURCE, Direction.NORTH, HYDROGEN);
                    openTheDoor(helper);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(ours.amountOf(HYDROGEN), FILL, "what the tank ejects arrives at the other end"))
                .thenExecute(() -> helper.assertValueEqual(held(helper, SOURCE, HYDROGEN), 0L, "and the tank is empty"))
                .thenSucceed();
    }

    /**
     * A basic pressurized tube between a tank's front and a pad: the tube takes what the tank
     * ejects and pushes it into the pad's door, as it would into a machine.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 600)
    public static void aTubePushesIntoAPad(GameTestHelper helper) {
        BlockPos west = SOURCE.west();
        Flasks ours = behindAPad(helper, NEAR, new Flasks(1, Long.MAX_VALUE));
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(SOURCE, block("mekanism:basic_pressurized_tube"));
                    place(helper, west, TANK, Direction.EAST);
                    LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    fill(helper, west, Direction.WEST, OXYGEN);
                    openTheDoor(helper);
                })
                // A tube keeps the little it cannot share out evenly; the rest of four buckets is not little.
                .thenWaitUntil(() -> helper.assertValueEqual(ours.amountOf(OXYGEN), FILL, "the tank's oxygen goes down the tube and out of the pads"))
                .thenSucceed();
    }

    /**
     * A machine fed its infuse type by a pad: a Metallurgic Infuser with copper in it and a tank
     * of the redstone infuse type at the other end of the network makes its Infused Alloys.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = ARENA, timeoutTicks = 2400)
    public static void anInfuserIsFedItsInfuseTypeThroughAPad(GameTestHelper helper) {
        BlockPos infuser = new BlockPos(4, 2, 3);
        Item alloy = item("mekanism:alloy_infused");
        helper.startSequence()
                .thenExecute(() -> {
                    place(helper, infuser, "mekanism:metallurgic_infuser", Direction.SOUTH);
                    tank(helper, SOURCE, Direction.SOUTH);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    fill(helper, SOURCE, Direction.NORTH, REDSTONE);
                    Direction copperFace = faceThatTakes(helper, infuser, java.util.List.of(Items.COPPER_INGOT), Items.REDSTONE);
                    IItemHandler in = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(infuser), copperFace);
                    helper.assertTrue(in != null && ItemHandlerHelper.insertItem(in, new ItemStack(Items.COPPER_INGOT, 4), false).isEmpty(),
                            "the rig: four copper in the infuser");
                    PadFace pad = padOn(helper, infuser, faceThatTakesChemical(helper, infuser, REDSTONE));
                    linkAll(helper, face(helper, SOURCE_PAD), pad);
                    carry(helper, ITEMS, TransferKind.CHEMICAL);
                    PadChannel out = face(helper, SOURCE_PAD).link(ITEMS, TransferKind.CHEMICAL);
                    out.setRole(false, true);
                    out.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    pad.link(ITEMS, TransferKind.CHEMICAL).setRole(true, false);
                })
                .thenWaitUntil(() -> {
                    power(helper, infuser);
                    helper.assertValueEqual(heldBy(helper, infuser, alloy), 4, "four Infused Alloys out of four copper, the redstone by pad");
                })
                .thenExecute(() -> helper.assertValueEqual(held(helper, SOURCE, REDSTONE) + held(helper, infuser, REDSTONE), FILL - 40,
                        "and ten millibuckets of it are spent an alloy, the rest at one end or the other"))
                .thenSucceed();
    }

    /** A Filter used on a tank crouched lists what is in it, named and pictured as Mekanism does. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aFilterUsedOnATankListsItsChemical(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        helper.startSequence()
                .thenExecute(() -> place(helper, at, TANK, Direction.NORTH))
                .thenIdle(2)
                .thenExecute(() -> {
                    fill(helper, at, Direction.SOUTH, HYDROGEN);
                    ServerPlayer player = LogicPadTests.testPlayer(helper, "tank_filter");
                    player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.FILTER.toStack());
                    LogicPadTests.rightClick(helper, player, at, true);
                    FilterContents taken = FilterItem.contents(player.getMainHandItem());
                    helper.assertTrue(taken.size() == 1 && taken.entry(0).chemical().filter(HYDROGEN::equals).isPresent(),
                            "the tank's hydrogen is on the list: " + taken);
                    helper.assertTrue(!Chemicals.name(HYDROGEN).getString().equals(HYDROGEN.toString()), "it has a name");
                    helper.assertTrue(Chemicals.picture(HYDROGEN) != null && Chemicals.members(GASEOUS).contains(HYDROGEN)
                            && Chemicals.tags(HYDROGEN).contains(GASEOUS), "a picture and its tags");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the rig

    static void tank(GameTestHelper helper, BlockPos pos, Direction front) {
        place(helper, pos, TANK, front);
        LogicPadTests.pad(helper, pos.south(), Direction.NORTH);
    }

    /** Four buckets into a tank through a face that takes, a call at a time as a tube would. */
    static void fill(GameTestHelper helper, BlockPos pos, Direction side, ResourceLocation chemical) {
        ChemicalStore in = Chemicals.behind(helper.getLevel(), helper.absolutePos(pos), side).get();
        helper.assertTrue(in != null, "the rig: the tank at " + pos + " answers for chemicals on its " + side);
        long left = FILL;
        for (int call = 0; call < 1_000 && left > 0; call++) {
            left -= in.insert(chemical, left, false);
        }
        helper.assertValueEqual(left, 0L, "the rig: what of the " + FILL + " mB did not fit");
    }

    static long held(GameTestHelper helper, BlockPos pos, ResourceLocation chemical) {
        ChemicalStore store = Chemicals.at(helper.getLevel(), helper.absolutePos(pos), Direction.NORTH);
        long found = 0;
        for (int tank = 0; store != null && tank < store.tanks(); tank++) {
            found += chemical.equals(store.chemicalIn(tank)) ? store.amountIn(tank) : 0;
        }
        return found;
    }

    /** The source pad a door for chemicals and nothing on its clock, the near pad taking them. */
    private static void openTheDoor(GameTestHelper helper) {
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        carry(helper, ITEMS, TransferKind.CHEMICAL);
        face(helper, NEAR_PAD).link(ITEMS, TransferKind.CHEMICAL).setRole(true, false);
        face(helper, SOURCE_PAD).link(ITEMS, TransferKind.CHEMICAL).setPush(true);
    }

    private static void filter(GameTestHelper helper, BlockPos pad, FilterContents.Entry entry) {
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, FilterContents.EMPTY.add(entry));
        face(helper, pad).filterHandler().setStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.CHEMICAL), filter);
    }

    private static Direction faceThatTakesChemical(GameTestHelper helper, BlockPos machine, ResourceLocation chemical) {
        for (Direction side : Direction.values()) {
            ChemicalStore store = Chemicals.behind(helper.getLevel(), helper.absolutePos(machine), side).get();
            if (store != null && store.insert(chemical, 10, true) > 0) {
                return side;
            }
        }
        throw new GameTestAssertException("the rig: no face of " + machine + " takes " + chemical);
    }

    /** Tops up a machine's buffer through whichever face takes it. */
    private static void power(GameTestHelper helper, BlockPos machine) {
        for (Direction side : Direction.values()) {
            IEnergyStorage in = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(machine), side);
            if (in != null && in.canReceive()) {
                in.receiveEnergy(1_000_000, false);
            }
        }
    }

    /**
     * An AE2 pattern of a copper ingot and ten millibuckets of the redstone infuse type (AE2 has the kind from
     * Applied Mekanistics) through one pad on the provider: the nearer Metallurgic Infuser's tank is full of
     * another infuse type, so both parts go into the farther one, which makes an Infused Alloy of them. Until
     * 2026-12-27 a pad refused every pattern with a chemical in it.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = ARENA, timeoutTicks = 2400)
    public static void anAe2PatternWithAChemicalGoesWholeIntoOneInfuser(GameTestHelper helper) {
        List<BlockPos> infusers = List.of(new BlockPos(4, 2, 3), new BlockPos(7, 2, 3));
        ResourceLocation carbon = ResourceLocation.parse("mekanism:carbon");
        helper.startSequence()
                .thenExecute(() -> {
                    CompatTests.aCraftingNetworkAroundAProvider(helper);
                    infusers.forEach(infuser -> place(helper, infuser, "mekanism:metallurgic_infuser", Direction.SOUTH));
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
                    List<PadFace> pads = new ArrayList<>(List.of(face(helper, SOURCE_PAD)));
                    for (BlockPos infuser : infusers) {
                        pads.add(padOn(helper, infuser, faceThatTakes(helper, infuser, List.of(Items.COPPER_INGOT), Items.REDSTONE)));
                        pads.add(padOn(helper, infuser, faceThatTakesChemical(helper, infuser, REDSTONE)));
                    }
                    linkAll(helper, pads.toArray(PadFace[]::new));
                    for (TransferKind kind : List.of(TransferKind.ITEM, TransferKind.CHEMICAL)) {
                        carry(helper, ITEMS, kind);
                        pads.forEach(pad -> pad.link(ITEMS, kind).setRole(pad != pads.getFirst(), false));
                        pads.getFirst().link(ITEMS, kind).setPush(true);
                    }
                    ChemicalStore full = Chemicals.behind(helper.getLevel(), helper.absolutePos(infusers.getFirst()),
                            faceThatTakesChemical(helper, infusers.getFirst(), carbon)).get();
                    helper.assertTrue(full.insert(carbon, 100, false) > 0, "the rig: carbon in the nearer infuser");
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    List<Object> pattern = new ArrayList<>(CompatTests.ae2Stacks(List.of(new ItemStack(Items.COPPER_INGOT))));
                    pattern.add(CompatTests.ae2Chemical(helper, REDSTONE, 10));
                    helper.assertTrue(CompatTests.pushAPattern(helper, CompatTests.providerAt(helper, SOURCE), pattern),
                            "the provider pushes a pattern of an item and a chemical into its pad");
                    String each = "";
                    for (BlockPos infuser : infusers) {
                        each += heldBy(helper, infuser, Items.COPPER_INGOT) + "/" + held(helper, infuser, REDSTONE) + " ";
                    }
                    helper.assertValueEqual(each.trim(), "0/0 1/10", "copper and redstone in the infuser full of carbon and in the other");
                })
                .thenWaitUntil(() -> {
                    power(helper, infusers.getLast());
                    helper.assertValueEqual(heldBy(helper, infusers.getLast(), item("mekanism:alloy_infused")), 1, "the Infused Alloy it makes of them");
                })
                .thenSucceed();
    }
}
