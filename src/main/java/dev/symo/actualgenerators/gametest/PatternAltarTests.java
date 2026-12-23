package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A pattern pushed into an altar: one machine made of many blocks that take one item each
 * ({@code logistics/WholePush}). Symo, 2026-12-23: "i made a draconic evolution crafting setup, 1
 * network, 21 pads, 18 on injectors with prio -1 and keep 1 item in and energy in, then in the
 * fusion crafter keep 1 and prio 0 but Ae2 doesnt push into it". The core and the injectors
 * themselves are {@link DraconicEvolutionTests} in the compat run; the blocks here behave as they do
 * and no mod says what they are, unless a test does.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PatternAltarTests {
    private static final String ARENA = "arena";
    private static final int CHANNEL = 0;
    private static final BlockPos PUSHER = new BlockPos(1, 2, 1);
    private static final BlockPos DOOR = PUSHER.south();
    private static final BlockPos INJECTOR = new BlockPos(3, 4, 1);
    /** Farther from the door than every block of {@link #ROUND}: only its priority puts it first. */
    private static final BlockPos CORE = new BlockPos(8, 2, 7);
    private static final List<BlockPos> ROUND = List.of(new BlockPos(3, 2, 3), new BlockPos(5, 2, 3), new BlockPos(7, 2, 3),
            new BlockPos(3, 2, 5), new BlockPos(5, 2, 5), new BlockPos(7, 2, 5), new BlockPos(3, 2, 7), new BlockPos(5, 2, 7));
    /** His pattern in small: what lies on the core comes first, and two of the others are wanted more than once. */
    private static final List<ItemStack> RECIPE = List.of(new ItemStack(Items.CHEST), new ItemStack(Items.FURNACE, 3),
            new ItemStack(Items.DIAMOND, 2), new ItemStack(Items.IRON_BLOCK));

    private PatternAltarTests() {
    }

    /**
     * His setup with eight blocks round the core for his eighteen: Keep 1 on every pad, the core
     * at priority 0 and the others at -1. The pattern goes in one item a block, its first item on
     * the core. The same pattern and another one wait while any block still holds something, the
     * core cleared or not, and nothing of them moves. Before, it was refused for good: no one of
     * the nine blocks takes it whole.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aPatternGoesOverTheBlocksOfAnAltarItsFirstItemOnTheCore(GameTestHelper helper) {
        PadFace door = altar(helper, 1, 0);
        helper.assertTrue(push(door, RECIPE), "the pattern goes into the empty altar: " + blocks(helper));
        assertLaid(helper);
        List<ItemStack> another = List.of(new ItemStack(Items.EMERALD), new ItemStack(Items.LAPIS_LAZULI));
        helper.assertTrue(!push(door, RECIPE) && !push(door, another), "a pattern waits while the altar is at work: " + blocks(helper));
        slotsAt(helper, CORE).with(0, ItemStack.EMPTY, 0);
        helper.assertTrue(!push(door, another), "and while the last pattern lies round an empty core: " + blocks(helper));
        assertLaidRound(helper);
        for (BlockPos pos : ROUND) {
            slotsAt(helper, pos).with(0, ItemStack.EMPTY, 0);
        }
        helper.assertTrue(push(door, RECIPE), "the emptied altar takes the next: " + blocks(helper));
        assertLaid(helper);
        helper.succeed();
    }

    /**
     * Nobody guesses: the same blocks with no Keep on their pads are nine machines, none of which
     * takes the pattern whole, and it waits with nothing moved.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void blocksWithoutAKeepAreNoAltar(GameTestHelper helper) {
        PadFace door = altar(helper, 0, 0);
        helper.assertTrue(!push(door, RECIPE), "without a Keep every block is a machine of its own: " + blocks(helper));
        assertEmpty(helper);
        helper.succeed();
    }

    /**
     * A machine that takes the whole pattern is on the channel too, and is full: the pattern waits
     * for it, though the altar's blocks stand empty. Emptied, it gets the pattern whole.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aBusyMachineMakesNoAltarOfItsNeighbours(GameTestHelper helper) {
        PadFace door = altar(helper, 1, 0);
        BlockPos machine = new BlockPos(1, 2, 7);
        ForeignInventories.DeepSlots slots = ForeignInventories.install(helper, machine, new ForeignInventories.DeepSlots(4, 64, true));
        PadFace pad = padOn(helper, machine);
        LogicPadTests.manager(helper).join(pad, door.networkId());
        pad.link(CHANNEL, TransferKind.ITEM).setRole(true, false);
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            slots.with(slot, new ItemStack(Items.COBBLESTONE), 64);
        }
        helper.assertTrue(!push(door, RECIPE), "the pattern waits for the machine that takes it whole: " + blocks(helper));
        assertEmpty(helper);
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            slots.with(slot, ItemStack.EMPTY, 0);
        }
        helper.assertTrue(push(door, RECIPE), "and goes once it is empty");
        helper.assertValueEqual(slots.total(), 7L, "whole into the machine");
        assertEmpty(helper);
        helper.succeed();
    }

    /**
     * Two machines of ours, a tank each, are never one altar, Keep or not: a pattern of two fluids
     * waits. Two tanks nobody knows, with the same Keep, take one fluid each.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void machinesOfOursAreNeverTheBlocksOfAnAltar(GameTestHelper helper) {
        List<FluidStack> twoFluids = List.of(new FluidStack(Fluids.WATER, 1_000), new FluidStack(Fluids.LAVA, 1_000));
        List<BlockPos> ours = List.of(new BlockPos(3, 2, 3), new BlockPos(5, 2, 3));
        List<BlockPos> theirs = List.of(new BlockPos(3, 2, 6), new BlockPos(5, 2, 6));
        List<PadFace> pads = new ArrayList<>();
        for (BlockPos pos : ours) {
            helper.setBlock(pos, ModBlocks.FLUID_INPUT_HATCH.get());
            pads.add(padOn(helper, pos));
        }
        PadFace door = link(helper, pads, TransferKind.FLUID);
        pads.forEach(pad -> pad.link(CHANNEL, TransferKind.FLUID).setKeep(4_000));
        helper.assertTrue(!pushFluids(door, twoFluids), "two hatches of ours are two machines");
        for (PadFace pad : pads) {
            helper.assertTrue(pad.targetFluids() != null && pad.targetFluids().getFluidInTank(0).isEmpty(), "and neither got anything");
            pad.link(CHANNEL, TransferKind.FLUID).setRole(false, false);
        }
        List<ForeignInventories.Tanks> tanks = new ArrayList<>();
        for (BlockPos pos : theirs) {
            tanks.add(ForeignInventories.install(helper, pos, new ForeignInventories.Tanks(8_000, FluidStack.EMPTY)));
            PadFace pad = padOn(helper, pos);
            LogicPadTests.manager(helper).join(pad, door.networkId());
            pad.link(CHANNEL, TransferKind.FLUID).setRole(true, false);
            pad.link(CHANNEL, TransferKind.FLUID).setKeep(4_000);
        }
        helper.assertTrue(pushFluids(door, twoFluids), "two tanks nobody knows take a fluid each");
        for (Fluid fluid : List.of(Fluids.WATER, Fluids.LAVA)) {
            helper.assertValueEqual(tanks.stream().mapToInt(tank -> tank.amountOf(fluid)).max().orElse(0), 1_000, "whole: " + fluid);
        }
        helper.assertTrue(tanks.stream().allMatch(tank -> tank.total() == 1_000), "one in each");
        helper.succeed();
    }

    /**
     * Two altars of a mod we know on one channel, and no Keep on any pad: their ports hold a full
     * stack each, and still get one item each, the first item lying on the altar's own block. The
     * second pattern goes into the second altar, and a third waits. A mod we know needs no Keep.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void twoKnownAltarsTakeAPatternEachWithoutAKeep(GameTestHelper helper) {
        List<List<BlockPos>> places = List.of(
                List.of(new BlockPos(3, 2, 7), new BlockPos(3, 2, 3), new BlockPos(2, 2, 5), new BlockPos(4, 2, 5), new BlockPos(3, 4, 5)),
                List.of(new BlockPos(7, 2, 7), new BlockPos(7, 2, 3), new BlockPos(6, 2, 5), new BlockPos(8, 2, 5), new BlockPos(7, 4, 5)));
        List<List<ForeignInventories.Vat>> altars = new ArrayList<>();
        List<PadFace> pads = new ArrayList<>();
        for (List<BlockPos> place : places) {
            List<ForeignInventories.Vat> blocks = new ArrayList<>();
            for (BlockPos pos : place) {
                blocks.add(ForeignInventories.install(helper, pos,
                        new ForeignInventories.Vat(1, new ForeignInventories.Tanks(1_000), 0, helper.absolutePos(place.getFirst()))));
                pads.add(padOn(helper, pos));
            }
            blocks.getFirst().altar = true;
            altars.add(blocks);
        }
        PadFace door = link(helper, pads, TransferKind.ITEM);
        List<ItemStack> recipe = List.of(new ItemStack(Items.CHEST), new ItemStack(Items.FURNACE, 3), new ItemStack(Items.DIAMOND));
        for (int pattern = 1; pattern <= 2; pattern++) {
            helper.assertTrue(push(door, recipe), "pattern " + pattern + " goes into an altar of its own");
            int laid = 0;
            for (List<ForeignInventories.Vat> altar : altars) {
                if (altar.getFirst().count(Items.CHEST) == 0) {
                    helper.assertTrue(altar.stream().allMatch(block -> block.slots.getStackInSlot(0).isEmpty()), "nothing of it lies in the other altar");
                    continue;
                }
                laid++;
                helper.assertTrue(altar.stream().allMatch(block -> block.slots.getStackInSlot(0).getCount() == 1), "one item a block: "
                        + altar.stream().map(block -> block.slots.getStackInSlot(0).toString()).toList());
                helper.assertValueEqual(altar.stream().mapToInt(block -> block.count(Items.FURNACE)).sum(), 3, "furnaces of the pattern");
            }
            helper.assertValueEqual(laid, pattern, "altars with a chest on their own block");
        }
        helper.assertTrue(!push(door, recipe), "a third waits while both are at work");
        altars.getLast().getFirst().slots.setStackInSlot(0, ItemStack.EMPTY);
        helper.assertTrue(!push(door, recipe), "and while the last pattern lies round an empty altar");
        helper.succeed();
    }

    /**
     * A part that no one door of a machine takes whole is shared out over several of them: a
     * hundred and twenty cobblestone over the two hatches of one structure, sixty-four at most in
     * each, and a bucket and a half over its two tanks of a bucket. Two pads on ONE chest, Keep 1
     * on both, are still one store that is to hold one: two of an item wait there.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aPartIsSharedOutOverTheDoorsOfOneMachine(GameTestHelper helper) {
        List<BlockPos> ports = List.of(new BlockPos(4, 2, 4), new BlockPos(6, 2, 4));
        List<ForeignInventories.Vat> vats = new ArrayList<>();
        List<PadFace> pads = new ArrayList<>();
        for (BlockPos pos : ports) {
            vats.add(ForeignInventories.install(helper, pos,
                    new ForeignInventories.Vat(1, new ForeignInventories.Tanks(1_000, FluidStack.EMPTY), 0, helper.absolutePos(ports.getFirst()))));
            pads.add(padOn(helper, pos));
        }
        BlockPos chest = new BlockPos(4, 2, 7);
        helper.setBlock(chest, Blocks.CHEST);
        List<PadFace> onTheChest = List.of(padOn(helper, chest), padOn(helper, chest, Direction.UP));
        List<PadFace> all = new ArrayList<>(pads);
        all.addAll(onTheChest);
        PadFace door = link(helper, all, TransferKind.ITEM, TransferKind.FLUID);
        onTheChest.forEach(pad -> pad.link(CHANNEL, TransferKind.ITEM).setRole(false, false));
        List<ItemStack> stone = List.of(new ItemStack(Items.COBBLESTONE, 120));
        List<FluidStack> water = List.of(new FluidStack(Fluids.WATER, 1_500));
        helper.assertTrue(door.pushWhole(stone, water, EnumSet.of(Direction.SOUTH), null), "the structure takes what one door of it does not");
        helper.assertValueEqual(vats.stream().mapToInt(vat -> vat.count(Items.COBBLESTONE)).sum(), 120, "cobblestone in the structure");
        helper.assertValueEqual(vats.stream().mapToInt(vat -> vat.inputs.amountOf(Fluids.WATER)).sum(), 1_500, "water in the structure");

        pads.forEach(pad -> pad.link(CHANNEL, TransferKind.ITEM).setRole(false, false));
        for (PadFace pad : onTheChest) {
            pad.link(CHANNEL, TransferKind.ITEM).setRole(true, false);
            pad.link(CHANNEL, TransferKind.ITEM).setKeep(1);
        }
        helper.assertTrue(!push(door, List.of(new ItemStack(Items.DIAMOND, 2))), "two pads on one chest that is to hold one take one");
        helper.assertTrue(push(door, List.of(new ItemStack(Items.DIAMOND))), "and one goes");
        helper.succeed();
    }

    // ------------------------------------------------------------------ the rig

    /** The core and the eight blocks round it, a slot each that takes a full stack, the core one priority up. */
    private static PadFace altar(GameTestHelper helper, int keep, int core) {
        List<PadFace> pads = new ArrayList<>();
        for (BlockPos pos : all()) {
            ForeignInventories.install(helper, pos, new ForeignInventories.DeepSlots(1, 64, true));
            pads.add(padOn(helper, pos));
        }
        PadFace door = link(helper, pads, TransferKind.ITEM);
        for (PadFace pad : pads) {
            pad.link(CHANNEL, TransferKind.ITEM).setKeep(keep);
            pad.link(CHANNEL, TransferKind.ITEM).setPriority(pad == pads.getLast() ? core : core - 1);
        }
        return door;
    }

    private static List<BlockPos> all() {
        List<BlockPos> all = new ArrayList<>(ROUND);
        all.add(CORE);
        return all;
    }

    private static PadFace padOn(GameTestHelper helper, BlockPos block) {
        return padOn(helper, block, Direction.SOUTH);
    }

    private static PadFace padOn(GameTestHelper helper, BlockPos block, Direction side) {
        LogicPadTests.pad(helper, block.relative(side), side.getOpposite());
        return LogicPadTests.face(helper, block.relative(side), side.getOpposite());
    }

    /** A barrel for the pattern provider, a door on it that pushes, and the receivers on its channel; an injector pays. */
    private static PadFace link(GameTestHelper helper, List<PadFace> receivers, TransferKind... kinds) {
        helper.setBlock(PUSHER, Blocks.BARREL);
        LogicPadTests.pad(helper, DOOR, Direction.NORTH);
        PadFace door = LogicPadTests.face(helper, DOOR, Direction.NORTH);
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        UUID network = manager.join(door, null);
        receivers.forEach(receiver -> manager.join(receiver, network));
        manager.joinInjector(LogicPadTests.injectorAt(helper, INJECTOR), network);
        for (TransferKind kind : kinds) {
            receivers.forEach(receiver -> receiver.link(CHANNEL, kind).setRole(true, false));
            manager.setChannelKind(network, CHANNEL, kind, true);
            door.link(CHANNEL, kind).setRole(false, false);
            door.link(CHANNEL, kind).setPush(true);
        }
        return door;
    }

    private static boolean push(PadFace door, List<ItemStack> items) {
        return door.pushWhole(items.stream().map(ItemStack::copy).toList(), List.of(), EnumSet.of(Direction.SOUTH), null);
    }

    private static boolean pushFluids(PadFace door, List<FluidStack> fluids) {
        return door.pushWhole(List.of(), fluids.stream().map(FluidStack::copy).toList(), EnumSet.of(Direction.SOUTH), null);
    }

    private static ForeignInventories.DeepSlots slotsAt(GameTestHelper helper, BlockPos pos) {
        return ForeignInventories.at(helper, pos, ForeignInventories.DeepSlots.class);
    }

    private static void assertLaid(GameTestHelper helper) {
        ItemStack core = slotsAt(helper, CORE).getStackInSlot(0);
        helper.assertTrue(core.is(Items.CHEST) && core.getCount() == 1, "the pattern's first item lies on the core: " + blocks(helper));
        assertLaidRound(helper);
    }

    private static void assertLaidRound(GameTestHelper helper) {
        for (ItemStack part : RECIPE.subList(1, RECIPE.size())) {
            int found = 0;
            for (BlockPos pos : ROUND) {
                ItemStack held = slotsAt(helper, pos).getStackInSlot(0);
                helper.assertTrue(held.getCount() <= 1, "one item a block: " + blocks(helper));
                found += held.is(part.getItem()) ? 1 : 0;
            }
            helper.assertValueEqual(found, part.getCount(), part + " round the core: " + blocks(helper));
        }
        Set<Item> strangers = new LinkedHashSet<>();
        for (BlockPos pos : ROUND) {
            ItemStack held = slotsAt(helper, pos).getStackInSlot(0);
            if (!held.isEmpty() && RECIPE.subList(1, RECIPE.size()).stream().noneMatch(part -> part.is(held.getItem()))) {
                strangers.add(held.getItem());
            }
        }
        helper.assertTrue(strangers.isEmpty(), "nothing of another pattern lies there: " + strangers);
    }

    private static void assertEmpty(GameTestHelper helper) {
        for (BlockPos pos : all()) {
            helper.assertValueEqual(slotsAt(helper, pos).total(), 0L, "nothing went into the block at " + pos + ": " + blocks(helper));
        }
    }

    /** What lies on the core, then round it, for a failure's message. */
    private static String blocks(GameTestHelper helper) {
        List<String> seen = new ArrayList<>();
        ROUND.forEach(pos -> seen.add(slotsAt(helper, pos).getStackInSlot(0).toString()));
        return slotsAt(helper, CORE).getStackInSlot(0) + " on the core, round it " + seen;
    }
}
