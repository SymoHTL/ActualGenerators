package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.generator.GeothermalTapBlockEntity;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineItemHandler;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.menu.HatchMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * A graded hatch is a bigger door: an energy hatch lends the controller behind it a bigger
 * buffer and takes it back when it goes -- but never what the buffer holds; an item hatch has
 * more slots that hold more each; a fluid hatch has a bigger tank. Hatches have tiers like
 * Mekanism's and Modular Machinery's, the item and fluid hatches too, so an array that makes
 * tens of millions a tick has somewhere to put it.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public class HatchTierTests {
    private static final String ARENA = "arena";
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    /** The middle of the east wall of an Electric Blast Furnace, in the course its hatches stand in. */
    private static final BlockPos WALL = MultiblockRigs.furnaceOutlet(CORNER, 1);

    /**
     * A tier upgrade used while sneaking goes in, or the block says that it takes none. On a machine without tiers the click did
     * nothing at all, and nothing told whether it had missed.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aTierUpgradeGoesInOrIsRefusedAloud(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int[] seen = new int[2];
        BlocksOthersMoveTests.forEachOfOurs(helper, (block, name) -> {
            if (!(helper.getBlockEntity(BlocksOthersMoveTests.FROM) instanceof MachineBlockEntity machine)) {
                return;
            }
            // A player of its own each time, who has been told nothing yet.
            ServerPlayer player = LogicPadTests.testPlayer(helper, "ag-tier-" + seen[0]);
            player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.IRON_TIER_UPGRADE.toStack());
            LogicPadTests.rightClick(helper, player, BlocksOthersMoveTests.FROM, true);
            String key = "item.actualgenerators.tier_upgrade." + (machine.acceptsTier() ? "installed" : "refused");
            if (!LogicPadTests.saidLast(player).contains(key) || player.getMainHandItem().isEmpty() != machine.acceptsTier()) {
                wrong.add(name + " said " + LogicPadTests.saidLast(player) + " and left " + player.getMainHandItem());
            }
            seen[0]++;
            seen[1] += machine.acceptsTier() ? 1 : 0;
        }, () -> {
            helper.assertTrue(seen[1] > 0 && seen[0] - seen[1] > 10, "the rig: " + seen[1] + " machines of " + seen[0] + " take a tier");
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " machines do not answer a tier upgrade: " + wrong.subList(0, Math.min(6, wrong.size())));
        });
    }

    /**
     * An item hatch's window with every number of slots the config allows: no slot under another, under a button of the
     * bottom row or over the glass. Six columns, which only a config makes, once stood in the button for the sides.
     */
    @GameTest(template = "empty")
    public static void noSlotOfAHatchStandsInAnotherThing(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (int slots = 1; slots <= ServerConfig.MOST_HATCH_SLOTS; slots++) {
            List<MachineLayout.Box> there = new ArrayList<>(List.of(MachineLayout.CONFIG_BUTTON, HatchMenu.FILTER_SLOT,
                    MachineLayout.readoutLine(0, MachineLayout.BESIDE_SLOTS_Y[0], HatchMenu.FILTER_SLOT.x())));
            for (int slot = 0; slot < slots; slot++) {
                MachineLayout.Box frame = HatchMenu.slotFrame(slots, slot);
                for (MachineLayout.Box other : there) {
                    if (frame.overlaps(other)) {
                        wrong.add(slots + " slots: " + frame.name() + " meets the " + other.name());
                    }
                }
                if (!MachineLayout.CONTENT.holds(frame)) {
                    wrong.add(slots + " slots: " + frame.name() + " is not on the glass");
                }
                there.add(frame);
            }
        }
        helper.assertTrue(wrong.isEmpty(), String.join(", ", wrong.subList(0, Math.min(5, wrong.size()))));
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aGradedEnergyHatchLendsTheBufferAndTheBufferKeepsItsChargeWhenItGoes(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 3);
        long lent = ServerConfig.hatchEnergyCapacity(MachineTier.NETHERITE);
        long[] plain = new long[1];
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildElectricFurnace(helper, CORNER, 1, ModBlocks.COPPER_HEATING_COIL.get(), pos -> !pos.equals(WALL));
                    helper.setBlock(WALL, ModBlocks.ENERGY_INPUT_HATCH.get());
                })
                .thenExecuteAfter(5, () -> {
                    ElectricBlastFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(furnace.isFormed(), "the box stands with a plain energy hatch in its wall");
                    plain[0] = furnace.energyStorage().capacity();
                    helper.assertTrue(lent > 0, "a netherite energy hatch lends something");
                    helper.setBlock(WALL, ModBlocks.hatch(HatchKind.ENERGY, HatchDirection.INPUT, MachineTier.NETHERITE).get());
                })
                .thenExecuteAfter(5, () -> {
                    ElectricBlastFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(furnace.isFormed(), "a graded hatch is a hatch: the box still stands");
                    helper.assertValueEqual(furnace.energyStorage().capacity(), plain[0] + lent,
                            "and the buffer grew by what the netherite hatch lends");
                    helper.assertValueEqual(furnace.hatchEnergyBonus(), lent, "which the controller reports");
                    helper.assertTrue(hatch(helper, WALL).energyStorage() == furnace.energyStorage(),
                            "and the hatch's own window shows that buffer");
                    furnace.energyStorage().setEnergy(furnace.energyStorage().capacity());
                    helper.setBlock(WALL, ModBlocks.ENERGY_INPUT_HATCH.get());
                })
                .thenExecuteAfter(5, () -> {
                    ElectricBlastFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertValueEqual(furnace.energyStorage().capacity(), plain[0], "the plain hatch back: the plain buffer");
                    helper.assertValueEqual(furnace.energyStorage().stored(), plain[0] + lent,
                            "and every FE that was in it is still in it");
                    helper.assertTrue(furnace.energyStorage().isFull(), "over-full counts as full");
                    helper.assertValueEqual(furnace.energyStorage().generate(1), 0L, "so nothing more goes in");
                    helper.assertValueEqual(furnace.energyStorage().consume(lent), lent, "but all of it comes out");
                })
                .thenSucceed();
    }

    /** What a broken hatch held lies there in whole stacks: vanilla's own drop made three items on the floor of each. */
    @GameTest(template = ARENA)
    public static void aFullHatchFallsInWholeStacks(GameTestHelper helper) {
        helper.setBlock(CORNER, ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.ULTIMATE).get());
        var slots = hatch(helper, CORNER).items();
        int held = 0;
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            slots.setStackInSlot(slot, new ItemStack(Items.COBBLESTONE, slots.getSlotLimit(slot)));
            held += slots.getSlotLimit(slot);
        }
        helper.assertTrue(held > 1_000, "the rig: a full ultimate hatch holds " + held);
        LogicPadTests.testPlayer(helper).gameMode.destroyBlock(helper.absolutePos(CORNER));
        helper.assertBlockPresent(Blocks.AIR, CORNER);
        var fallen = helper.getEntities(EntityType.ITEM).stream().map(ItemEntity::getItem).filter(stack -> stack.is(Items.COBBLESTONE)).toList();
        helper.assertValueEqual(fallen.stream().mapToInt(ItemStack::getCount).sum(), held, "cobblestone on the floor");
        helper.assertValueEqual(fallen.size(), Math.ceilDiv(held, 64), "stacks on the floor");
        helper.succeed();
    }

    /** A config may ask for two billion items a slot; all of them would have to fall when the block breaks. */
    @GameTest(template = ARENA)
    public static void noSlotHoldsMoreThanMayFall(GameTestHelper helper) {
        for (int asked : new int[] {1, 64, 2_048, MachineItemHandler.MOST_PER_SLOT, Integer.MAX_VALUE}) {
            MachineItemHandler slots = new MachineItemHandler(1, () -> asked, () -> { });
            ItemStack left = slots.insertItem(0, new ItemStack(Items.COBBLESTONE, Integer.MAX_VALUE), false);
            int fits = Math.clamp(asked, 64, MachineItemHandler.MOST_PER_SLOT);
            helper.assertValueEqual(slots.getStackInSlot(0).getCount(), fits, "held by a slot that is to hold " + asked);
            helper.assertValueEqual(left.getCount(), Integer.MAX_VALUE - fits, "given back by it");
        }
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aGradedItemHatchHasMoreSlotsThatHoldMore(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 3);
        int plainSlots = ServerConfig.hatchItemSlots(MachineTier.NONE);
        int slots = ServerConfig.hatchItemSlots(MachineTier.NETHERITE);
        int each = ServerConfig.hatchItemsPerSlot(MachineTier.NETHERITE);
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildElectricFurnace(helper, CORNER, 1, ModBlocks.COPPER_HEATING_COIL.get(), pos -> !pos.equals(WALL));
                    helper.setBlock(WALL, ModBlocks.ITEM_INPUT_HATCH.get());
                })
                .thenExecuteAfter(5, () -> {
                    ElectricBlastFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(furnace.isFormed(), "the box stands");
                    helper.assertValueEqual(hatch(helper, WALL).items().getSlots(), plainSlots, "a plain hatch has the plain slots");
                    helper.assertValueEqual(furnace.inputItems().getSlots(), plainSlots, "which are what the furnace works from");
                    helper.assertValueEqual(furnace.inputItems().getSlotLimit(0), ServerConfig.hatchItemsPerSlot(MachineTier.NONE),
                            "a stack each");
                    helper.setBlock(WALL, ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NETHERITE).get());
                })
                .thenExecuteAfter(5, () -> {
                    ElectricBlastFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(furnace.isFormed(), "a graded hatch is a hatch");
                    HatchBlockEntity hatch = hatch(helper, WALL);
                    helper.assertValueEqual(hatch.items().getSlots(), slots, "a netherite hatch has the netherite slots");
                    helper.assertValueEqual(hatch.items().getSlotLimit(0), each, "holding the netherite count each");
                    helper.assertValueEqual(furnace.inputItems().getSlots(), slots, "and the furnace works from all of them");
                    helper.assertValueEqual(furnace.inputItems().capacity(), (long) slots * each, "at that capacity");
                    helper.assertTrue(hatch.items().insertItem(0, new ItemStack(Items.COBBLESTONE, each), false).isEmpty(),
                            "a slot takes the whole count");
                    helper.assertValueEqual(furnace.inputItems().count(), each, "which the furnace counts as held");
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aGradedFluidHatchHasABiggerTank(GameTestHelper helper) {
        BlockPos tap = MultiblockRigs.tapPos(CORNER, 5, 5);
        BlockPos hatch = MultiblockRigs.capCentre(CORNER, 5, 5).east();
        int plain = ServerConfig.hatchFluidCapacity(MachineTier.NONE);
        int graded = ServerConfig.hatchFluidCapacity(MachineTier.NETHERITE);
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildTap(helper, CORNER, 5, 5, pos -> !pos.equals(hatch));
                    helper.setBlock(hatch, ModBlocks.FLUID_OUTPUT_HATCH.get());
                })
                .thenExecuteAfter(5, () -> {
                    GeothermalTapBlockEntity entity = tap(helper, tap);
                    helper.assertTrue(entity.isFormed(), "the plate stands");
                    helper.assertValueEqual(hatch(helper, hatch).tank().getCapacity(), plain, "a plain hatch's tank is the plain size");
                    helper.assertValueEqual(entity.outputTanks().getTankCapacity(0), plain, "which is where the tap's corium goes");
                    helper.setBlock(hatch, ModBlocks.hatch(HatchKind.FLUID, HatchDirection.OUTPUT, MachineTier.NETHERITE).get());
                })
                .thenExecuteAfter(5, () -> {
                    GeothermalTapBlockEntity entity = tap(helper, tap);
                    helper.assertTrue(entity.isFormed(), "a graded hatch is a hatch");
                    helper.assertValueEqual(hatch(helper, hatch).tank().getCapacity(), graded, "a netherite hatch's tank is the netherite size");
                    helper.assertValueEqual(entity.outputTanks().getTankCapacity(0), graded, "and the tap sees it");
                })
                .thenSucceed();
    }

    private static ElectricBlastFurnaceBlockEntity furnace(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos);
    }

    private static GeothermalTapBlockEntity tap(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos);
    }

    /**
     * A hatch crouch-clicked into another's place is a break and a place by that player, and a
     * claim mod hears both. A refused break leaves the hatch standing, tank and all, and the held
     * hatch in hand; a refused place lets the old hatch come off the way a pickaxe takes it (its
     * item carrying its water) and keeps the held one. The first version asked only spawn
     * protection: a crouch-click took another player's hatch out of a claimed wall.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aHatchSwapTheClaimRefusesToBreakLeavesTheWallAsItWas(GameTestHelper helper) {
        swapInAClaim(helper, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aHatchSwapTheClaimRefusesToPlaceGivesTheOldHatchBack(GameTestHelper helper) {
        swapInAClaim(helper, false);
    }

    /**
     * A mod that takes the old hatch down itself while it is asked has given the player its item:
     * the swap hands over no second one, and the held hatch stays in hand.
     */
    @GameTest(template = ARENA)
    public static void aHatchSomebodyElseTookDownMeanwhileIsNotHandedOverAgain(GameTestHelper helper) {
        BlockPos spot = new BlockPos(2, 2, 2);
        BlockPos at = helper.absolutePos(spot);
        ServerPlayer player = LogicPadTests.testPlayer(helper, "hatch-swapper");
        Consumer<BlockEvent.BreakEvent> other = event -> {
            if (event.getPos().equals(at) && event.getPlayer() == player) {
                helper.setBlock(spot, Blocks.AIR);
            }
        };
        helper.setBlock(spot, ModBlocks.FLUID_INPUT_HATCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.ITEM_INPUT_HATCH.get()));
        NeoForge.EVENT_BUS.addListener(other);
        try {
            LogicPadTests.rightClick(helper, player, spot, true);
        } finally {
            NeoForge.EVENT_BUS.unregister(other);
        }
        helper.assertValueEqual(player.getInventory().countItem(ModBlocks.FLUID_INPUT_HATCH.get().asItem()), 0,
                "hatches handed over for one another mod took down");
        helper.assertValueEqual(player.getInventory().countItem(ModBlocks.ITEM_INPUT_HATCH.get().asItem()), 1,
                "the held hatch, which found no wall to go into");
        helper.assertValueEqual(LogicPadTests.heard(player), List.of("message.actualgenerators.break.gone"), "what the click said");
        helper.succeed();
    }

    /** Another mod throws over a swap: the old hatch is in no wall and in no hand by then. It comes back with its water, and the held one is in one place. */
    @GameTest(template = ARENA)
    public static void aHatchSwapSomebodyThrowsAtLosesNeither(GameTestHelper helper) {
        swapBesideOneThatThrows(helper, "a claim", BlockEvent.EntityPlaceEvent.class, false);
        swapBesideOneThatThrows(helper, "a neighbour", BlockEvent.NeighborNotifyEvent.class, true);
        helper.succeed();
    }

    private static <T extends BlockEvent> void swapBesideOneThatThrows(GameTestHelper helper, String who, Class<T> when, boolean stands) {
        BlockPos spot = new BlockPos(2, 2, 2);
        BlockPos at = helper.absolutePos(spot);
        ServerPlayer player = LogicPadTests.testPlayer(helper, "hatch-thrown");
        player.setGameMode(GameType.SURVIVAL);
        helper.setBlock(spot, ModBlocks.FLUID_INPUT_HATCH.get());
        hatch(helper, spot).tank().fill(new FluidStack(Fluids.WATER, 1_000), IFluidHandler.FluidAction.EXECUTE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.ITEM_INPUT_HATCH.get(), 2));
        List<BlockState> told = new ArrayList<>();
        Consumer<BlockEvent.NeighborNotifyEvent> neighbours = event -> {
            if (event.getPos().equals(at)) {
                told.add(event.getState());
            }
        };
        Consumer<T> broken = event -> {
            if (event.getPos().equals(at) && event.getState().is(ModBlocks.ITEM_INPUT_HATCH.get())) {
                throw new GameTestAssertException("a mod that throws, as the test wants it");
            }
        };
        boolean threw = false;
        NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class, neighbours);
        NeoForge.EVENT_BUS.addListener(when, broken);
        try {
            threw = Thrown.by(helper, () -> LogicPadTests.rightClick(helper, player, spot, true));
        } finally {
            NeoForge.EVENT_BUS.unregister(neighbours);
            NeoForge.EVENT_BUS.unregister(broken);
        }
        helper.assertTrue(threw, "the rig: " + who + " throws");
        helper.assertBlockPresent(stands ? ModBlocks.ITEM_INPUT_HATCH.get() : Blocks.AIR, spot);
        helper.assertValueEqual(told, List.of(helper.getBlockState(spot)), "what the neighbours heard with " + who + " that throws");
        helper.assertValueEqual(player.getInventory().countItem(ModBlocks.ITEM_INPUT_HATCH.get().asItem()), stands ? 1 : 2, "held hatches left of two with " + who + " that throws");
        List<ItemStack> back = player.getInventory().items.stream().filter(stack -> stack.is(ModBlocks.FLUID_INPUT_HATCH.get().asItem())).toList();
        helper.assertTrue(back.size() == 1 && back.getFirst().getCount() == 1, "the old hatch came to " + back + " with " + who + " that throws");
        List<SimpleFluidContent> carried = back.getFirst().getOrDefault(ModDataComponents.FLUIDS.get(), List.of());
        helper.assertTrue(carried.size() == 1 && carried.getFirst().is(Fluids.WATER) && carried.getFirst().getAmount() == 1_000, "and has its 1,000 mB of water with it");
        helper.setBlock(spot, Blocks.AIR);
    }

    private static void swapInAClaim(GameTestHelper helper, boolean refuseTheBreak) {
        BlockPos spot = new BlockPos(2, 2, 2);
        BlockPos at = helper.absolutePos(spot);
        // A connection, because NeoForge answers a refused break with a packet that puts the
        // block back on the client (CommonHooks.fireBlockBreak).
        ServerPlayer player = LogicPadTests.withAConnection(helper,
                LogicPadTests.testPlayer(helper, refuseTheBreak ? "hatch-breaker" : "hatch-placer"));
        Consumer<BlockEvent.BreakEvent> breaks = event -> {
            if (refuseTheBreak && event.getPos().equals(at) && event.getPlayer() == player) {
                event.setCanceled(true);
            }
        };
        Consumer<BlockEvent.EntityPlaceEvent> places = event -> {
            if (!refuseTheBreak && event.getPos().equals(at) && event.getEntity() == player) {
                event.setCanceled(true);
            }
        };
        helper.setBlock(spot, ModBlocks.FLUID_INPUT_HATCH.get());
        hatch(helper, spot).tank().fill(new FluidStack(Fluids.WATER, 1_000), IFluidHandler.FluidAction.EXECUTE);
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.ITEM_INPUT_HATCH.get()));
        // A hatch the claim refuses is told to no neighbour: they hear of the old one going and of nothing else.
        List<BlockState> told = new ArrayList<>();
        Consumer<BlockEvent.NeighborNotifyEvent> neighbours = event -> {
            if (event.getPos().equals(at)) {
                told.add(event.getState());
            }
        };
        NeoForge.EVENT_BUS.addListener(breaks);
        NeoForge.EVENT_BUS.addListener(places);
        NeoForge.EVENT_BUS.addListener(neighbours);
        try {
            LogicPadTests.rightClick(helper, player, spot, true);
            player.setShiftKeyDown(false);
            helper.assertValueEqual(told, refuseTheBreak ? List.of() : List.of(Blocks.AIR.defaultBlockState()),
                    "what the neighbours of a refused swap were told");
            helper.assertValueEqual(LogicPadTests.heard(player), List.of(refuseTheBreak ? "message.actualgenerators.wrench.refused"
                    : "message.actualgenerators.build.refused"), "what the player of a refused swap was told");
            if (refuseTheBreak) {
                helper.assertBlockPresent(ModBlocks.FLUID_INPUT_HATCH.get(), spot);
                helper.assertValueEqual(hatch(helper, spot).tank().getFluidAmount(), 1_000, "a refused break: the tank stays full");
                helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "and the held hatch stays in hand");
                helper.assertValueEqual(player.getInventory().countItem(ModBlocks.FLUID_INPUT_HATCH.get().asItem()), 0,
                        "and nothing came off the wall");
                helper.succeed();
                return;
            }
            helper.assertBlockPresent(Blocks.AIR, spot);
            helper.assertTrue(player.getMainHandItem().is(ModBlocks.ITEM_INPUT_HATCH.get().asItem())
                    && player.getMainHandItem().getCount() == 1, "a refused place: the held hatch stays in hand");
            ItemStack back = ItemStack.EMPTY;
            for (ItemStack stack : player.getInventory().items) {
                if (stack.is(ModBlocks.FLUID_INPUT_HATCH.get().asItem())) {
                    back = stack;
                }
            }
            List<SimpleFluidContent> carried = back.getOrDefault(ModDataComponents.FLUIDS.get(), List.of());
            helper.assertTrue(carried.size() == 1 && carried.get(0).is(Fluids.WATER) && carried.get(0).getAmount() == 1_000,
                    "and the old hatch came off as a pickaxe takes it, carrying its 1,000 mB of water");
        } finally {
            NeoForge.EVENT_BUS.unregister(breaks);
            NeoForge.EVENT_BUS.unregister(places);
        }
        helper.succeed();
    }

    private static HatchBlockEntity hatch(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos);
    }
}
