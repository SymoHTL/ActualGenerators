package dev.symo.actualgenerators.gametest;

import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.phys.BlockHitResult;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.generator.GeothermalTapBlockEntity;
import dev.symo.actualgenerators.generator.HeatPockets;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.menu.CrudeBlastFurnaceMenu;
import dev.symo.actualgenerators.menu.HatchMenu;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.processing.BlastMode;
import dev.symo.actualgenerators.processing.CrudeBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.SurgeBankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;

/**
 * Things that move on their own: a hatch told to pull or push, and a bank that never has to be told.
 *
 * <p>What matters: a hatch is set up in its own window, opened by clicking the hatch, and what
 * is set there survives a save; a hatch nobody set up moves nothing by itself; a pulling item
 * hatch empties the chest beside it into its own slots; a pushing energy hatch
 * charges the machine beside it; a held hatch takes a casing's place; a side panel offers only
 * what the machine moves; and a placed bank charges its neighbour with nobody touching it. A
 * pulling fluid hatch has no target of ours to pull from that a test could fill without the
 * tap, so it is the one mover checked in the game only.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class AutoIoTests {
    private static final String ARENA = "arena";
    private static final String PLATFORM = "platform";
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    /** In the west wall of a 3x3x3 Crude Blast Furnace, half way up. */
    private static final BlockPos ITEM_HATCH = CORNER.offset(0, 1, 1);
    /** In the south-west edge of that box, half way up: a face free to the west and one to the south. */
    private static final BlockPos EDGE_HATCH = CORNER.offset(0, 1, 2);
    private static final long POCKET = 50_000_000L;

    private AutoIoTests() {
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aHatchIsSetUpFaceByFaceInTheMachineSidePanelAndKeepsIt(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 3);
        helper.startSequence()
                .thenExecute(() -> MultiblockRigs.buildBox(helper, CORNER, ModBlocks.CRUDE_BLAST_FURNACE.get(), 3, 3, 3,
                        pos -> !pos.equals(ITEM_HATCH)))
                .thenExecute(() -> helper.setBlock(ITEM_HATCH, ModBlocks.ITEM_INPUT_HATCH.get()))
                .thenExecuteAfter(5, () -> {
                    HatchBlockEntity hatch = hatch(helper, ITEM_HATCH);
                    helper.assertTrue(hatch.controller() != null, "the box formed round the hatch");
                    // The hatch stands in the west wall: only its west face looks out of the structure.
                    RelativeSide outward = RelativeSide.fromDirection(hatch.facing(), Direction.WEST);
                    helper.assertValueEqual(Integer.bitCount(hatch.blockedMask()), 5, "five faces look into the structure");
                    helper.assertTrue(!hatch.blocked(outward), "the west face does not");
                    for (RelativeSide side : RelativeSide.all()) {
                        helper.assertValueEqual(hatch.mode(side), IoMode.INPUT, "a fresh input hatch is open inward on " + side);
                    }
                    helper.assertTrue(!hatch.auto(), "and moves nothing itself");

                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    LogicPadTests.rightClick(helper, player, ITEM_HATCH, false);
                    helper.assertTrue(player.containerMenu instanceof HatchMenu,
                            "a click on the hatch opens the hatch's own window, but " + player.containerMenu.getClass().getSimpleName());
                    HatchMenu window = (HatchMenu) player.containerMenu;
                    helper.assertTrue(window.formed(), "which knows a box stands behind it");
                    helper.assertValueEqual(window.slots.size() - 36, window.machine().items().getSlots() + 1,
                            "and shows the hatch's own slots and the one for its Filter");
                    helper.assertTrue(window.hasSideConfig() && window.sidePanelOpenAtStart(), "and shows the side panel at once");
                    helper.assertTrue(window.showsAutoToggle(false) && !window.showsAutoToggle(true),
                            "with the IN toggle and not the OUT one: an input hatch can only pull");
                    helper.assertValueEqual(window.sideKinds(), List.of(TransferKind.ITEM), "with the hatch's kind and no other");
                    helper.assertValueEqual(window.sideMode(TransferKind.ITEM, outward), IoMode.INPUT, "reading the hatch's faces");
                    helper.assertTrue(!window.sideBlocked(outward), "the outward face is free");
                    RelativeSide inward = RelativeSide.fromDirection(hatch.facing(), Direction.EAST);
                    helper.assertTrue(window.sideBlocked(inward), "the face into the box is not");

                    int westButton = MachineMenu.BUTTON_SIDES_START + TransferKind.ITEM.ordinal() * 6 + outward.ordinal();
                    helper.assertTrue(window.clickMenuButton(player, westButton), "the west face is a button");
                    helper.assertValueEqual(hatch.mode(Direction.WEST), IoMode.DISABLED, "open, then off");
                    helper.assertTrue(helper.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                            helper.absolutePos(ITEM_HATCH), Direction.WEST) == null, "a face set to nothing hands out nothing");
                    helper.assertTrue(window.clickMenuButton(player, westButton), "again");
                    helper.assertValueEqual(hatch.mode(Direction.WEST), IoMode.NONE, "then left to others");
                    helper.assertTrue(window.clickMenuButton(player, westButton), "and again");
                    helper.assertValueEqual(hatch.mode(Direction.WEST), IoMode.INPUT, "then open again: an input hatch has no fourth setting");
                    helper.assertValueEqual(hatch.mode(Direction.UP), IoMode.INPUT, "the other faces are untouched");

                    int inToggle = MachineMenu.BUTTON_AUTO_START + TransferKind.ITEM.ordinal() * 2;
                    helper.assertTrue(window.clickMenuButton(player, inToggle), "the IN toggle is a button");
                    helper.assertTrue(hatch.auto() && window.autoEnabled(TransferKind.ITEM, false), "and the hatch now pulls in itself");
                    helper.assertTrue(!window.clickMenuButton(player, inToggle + 1), "the OUT toggle is not there on an input hatch");
                    helper.assertTrue(hatch.auto(), "and changed nothing");
                    helper.assertTrue(window.clickMenuButton(player, inToggle), "IN again");
                    helper.assertTrue(!hatch.auto(), "and it stops");

                    int inwardButton = MachineMenu.BUTTON_SIDES_START + TransferKind.ITEM.ordinal() * 6 + inward.ordinal();
                    helper.assertTrue(!window.clickMenuButton(player, inwardButton), "a face into the box is refused");
                    helper.assertValueEqual(hatch.mode(Direction.EAST), IoMode.INPUT, "and left alone");
                    helper.assertTrue(!window.clickMenuButton(player, MachineMenu.BUTTON_SIDES_START + TransferKind.FLUID.ordinal() * 6),
                            "an item hatch has no fluid faces");

                    hatch.setAuto(true);
                    HolderLookup.Provider registries = helper.getLevel().registryAccess();
                    CompoundTag saved = hatch.saveWithoutMetadata(registries);
                    HatchBlockEntity copy = new HatchBlockEntity(hatch.getBlockPos(), hatch.getBlockState());
                    copy.loadWithComponents(saved, registries);
                    helper.assertValueEqual(copy.mode(Direction.WEST), IoMode.INPUT, "a save keeps the faces");
                    helper.assertTrue(copy.auto(), "and whether it moves things itself");
                    player.closeContainer();

                    LogicPadTests.rightClick(helper, player, controller, false);
                    helper.assertTrue(player.containerMenu instanceof CrudeBlastFurnaceMenu controllerWindow
                            && !controllerWindow.hasSideConfig() && controllerWindow.slots.size() == 36,
                            "the controller's own window has no panel and no slots");
                    player.closeContainer();
                })
                .thenSucceed();
    }

    /**
     * Crouch-click a hatch with the wrench and it moves things itself, or stops -- the panel's IN or
     * OUT toggle, from the world. A plain click is a click.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void theWrenchTogglesAHatchsAutoWithACrouchClick(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildBox(helper, CORNER, ModBlocks.CRUDE_BLAST_FURNACE.get(), 3, 3, 3,
                            pos -> !pos.equals(ITEM_HATCH));
                    helper.setBlock(ITEM_HATCH, ModBlocks.ITEM_INPUT_HATCH.get());
                })
                .thenExecuteAfter(5, () -> {
                    HatchBlockEntity hatch = hatch(helper, ITEM_HATCH);
                    player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.WRENCH.toStack());

                    clickFace(helper, player, ITEM_HATCH, Direction.WEST, false);
                    helper.assertTrue(!hatch.auto(), "a plain click with the wrench changes nothing");
                    helper.assertTrue(player.containerMenu instanceof HatchMenu, "it is a click: the window opened");
                    player.closeContainer();

                    clickFace(helper, player, ITEM_HATCH, Direction.WEST, true);
                    helper.assertTrue(hatch.auto(), "a crouch-click: the hatch pulls in itself");
                    helper.assertTrue(!(player.containerMenu instanceof HatchMenu), "and no window opened");
                    clickFace(helper, player, ITEM_HATCH, Direction.WEST, true);
                    helper.assertTrue(!hatch.auto(), "again: it stops");
                    helper.assertValueEqual(hatch.mode(Direction.WEST), IoMode.INPUT, "the faces are the panel's business, not the wrench's");
                })
                .thenSucceed();
    }

    /**
     * Another mod knows a wrench by the shared tag, or by what the item says it can do, so ours has
     * to have both. What the others then do with it is {@code WrenchTests}, among them.
     */
    @GameTest(template = ARENA)
    public static void theWrenchSaysItIsAWrench(GameTestHelper helper) {
        ItemStack wrench = ModItems.WRENCH.toStack();
        helper.assertTrue(wrench.is(Tags.Items.TOOLS_WRENCH), "the Wrench is in c:tools/wrench");
        for (String ability : List.of("wrench", "wrench_rotate", "wrench_dismantle")) {
            helper.assertTrue(wrench.canPerformAction(ItemAbility.get(ability)), "the Wrench can " + ability);
        }
        helper.assertFalse(wrench.canPerformAction(ItemAbility.get("wrench_empty")), "it empties nothing");
        helper.succeed();
    }

    /** The furnace takes what any furnace smelts, so that its hatches pull cobblestone. */
    private static void smelts(GameTestHelper helper) {
        CrudeBlastFurnaceBlockEntity furnace = helper.getBlockEntity(MultiblockRigs.controllerPos(CORNER, 3));
        furnace.setMode(BlastMode.SMELTING);
    }

    /** Clicks one face of a block with what is in the main hand, crouching or not, as the game would. */
    private static void clickFace(GameTestHelper helper, ServerPlayer player, BlockPos pos, Direction face, boolean crouching) {
        player.setShiftKeyDown(crouching);
        BlockPos worldPos = helper.absolutePos(pos);
        BlockHitResult hit = new BlockHitResult(worldPos.getCenter().relative(face, 0.5), face, worldPos, false);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aPullingItemHatchEmptiesTheChestBesideIt(GameTestHelper helper) {
        BlockPos barrel = ITEM_HATCH.west();
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildBox(helper, CORNER, ModBlocks.CRUDE_BLAST_FURNACE.get(), 3, 3, 3,
                            pos -> !pos.equals(ITEM_HATCH));
                    helper.setBlock(ITEM_HATCH, ModBlocks.ITEM_INPUT_HATCH.get());
                    helper.setBlock(barrel, Blocks.BARREL);
                    BarrelBlockEntity chest = helper.getBlockEntity(barrel);
                    chest.setItem(0, new ItemStack(Items.COBBLESTONE, 8));
                    smelts(helper);
                })
                .thenExecuteAfter(30, () -> {
                    helper.assertTrue(hatch(helper, ITEM_HATCH).controller() != null, "the box formed");
                    helper.assertValueEqual(count(helper, barrel), 8, "a hatch nobody set up takes nothing on its own");
                    hatch(helper, ITEM_HATCH).setAuto(true);
                })
                .thenExecuteAfter(30, () -> {
                    helper.assertValueEqual(count(helper, barrel), 0, "a pulling hatch emptied the barrel");
                    CrudeBlastFurnaceBlockEntity furnace = helper.getBlockEntity(MultiblockRigs.controllerPos(CORNER, 3));
                    IItemHandler inside = hatch(helper, ITEM_HATCH).items();
                    int held = 0;
                    for (int slot = 0; slot < inside.getSlots(); slot++) {
                        held += inside.getStackInSlot(slot).getCount();
                    }
                    helper.assertValueEqual(held, 8, "into its own slots");
                    helper.assertValueEqual(furnace.inputItems().count(), 8, "which the furnace reads as its charge");
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aPushingEnergyHatchChargesTheMachineBesideIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos tap = MultiblockRigs.tapPos(CORNER, 5, 5);
        BlockPos hatch = MultiblockRigs.capCentre(CORNER, 5, 5).east();
        BlockPos crusher = hatch.east();
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildTap(helper, CORNER, 5, 5, pos -> !pos.equals(hatch));
                    helper.setBlock(hatch, ModBlocks.ENERGY_OUTPUT_HATCH.get());
                    helper.setBlock(crusher, ModBlocks.RESONANCE_CRUSHER.get());
                })
                .thenExecuteAfter(5, () -> {
                    GeothermalTapBlockEntity entity = helper.getBlockEntity(tap);
                    helper.assertTrue(entity.isFormed(), "the tap formed with the crusher standing past the cap");
                    for (ChunkPos under : entity.tappedChunks()) {
                        HeatPockets.get(level).set(under, POCKET, POCKET, level.getGameTime());
                    }
                })
                .thenExecuteAfter(60, () -> {
                    GeothermalTapBlockEntity entity = helper.getBlockEntity(tap);
                    helper.assertTrue(entity.energyStorage().stored() > 0, "the tap made something");
                    ResonanceCrusherBlockEntity target = helper.getBlockEntity(crusher);
                    helper.assertValueEqual(target.energyStorage().stored(), 0L, "a hatch nobody set up gave none of it away");
                    hatch(helper, hatch).setAuto(true);
                })
                .thenExecuteAfter(30, () -> {
                    ResonanceCrusherBlockEntity target = helper.getBlockEntity(crusher);
                    helper.assertTrue(target.energyStorage().stored() > 0, "a pushing hatch charged the crusher");
                })
                .thenSucceed();
    }

    /**
     * A hatch has no redstone mode, only the auto input and auto output setting the machines have: a
     * redstone block against a hatch on IN changes nothing, and its window has no redstone button to
     * press.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aPoweredHatchStillMovesAndItsWindowHasNoRedstoneButton(GameTestHelper helper) {
        BlockPos barrel = EDGE_HATCH.west();
        BlockPos power = EDGE_HATCH.south();
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildBox(helper, CORNER, ModBlocks.CRUDE_BLAST_FURNACE.get(), 3, 3, 3,
                            pos -> !pos.equals(EDGE_HATCH));
                    helper.setBlock(EDGE_HATCH, ModBlocks.ITEM_INPUT_HATCH.get());
                    helper.setBlock(barrel, Blocks.BARREL);
                    BarrelBlockEntity chest = helper.getBlockEntity(barrel);
                    chest.setItem(0, new ItemStack(Items.COBBLESTONE, 8));
                    helper.setBlock(power, Blocks.REDSTONE_BLOCK);
                    smelts(helper);
                })
                .thenExecuteAfter(5, () -> {
                    HatchBlockEntity hatch = hatch(helper, EDGE_HATCH);
                    helper.assertTrue(hatch.controller() != null, "the box formed round a hatch in its edge");
                    helper.assertTrue(hatch.isPowered(), "the redstone block against it powers the hatch");
                    hatch.setAuto(true);
                })
                .thenExecuteAfter(30, () -> {
                    helper.assertValueEqual(count(helper, barrel), 0,
                            "a powered hatch on IN pulls all the same: a hatch has no redstone mode");
                    LogicPadTests.rightClick(helper, player, EDGE_HATCH, false);
                    helper.assertTrue(player.containerMenu instanceof HatchMenu, "the hatch's window opened");
                    HatchMenu window = (HatchMenu) player.containerMenu;
                    helper.assertTrue(!window.hasRedstoneButton(), "and it draws no redstone button");
                    helper.assertTrue(!window.clickMenuButton(player, MachineMenu.BUTTON_CYCLE_REDSTONE),
                            "and refuses the redstone click");
                    player.closeContainer();
                })
                .thenSucceed();
    }

    /**
     * An output hatch's slots give and never take by hand: a stack on the cursor stays there, a
     * shift-click stays in the inventory, what the structure put there comes out. An input hatch's
     * take both ways.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void anOutputHatchOnlyGivesByHandAndAnInputHatchTakes(GameTestHelper helper) {
        BlockPos out = new BlockPos(1, 1, 1);
        BlockPos in = new BlockPos(3, 1, 1);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.setBlock(out, ModBlocks.ITEM_OUTPUT_HATCH.get());
        helper.setBlock(in, ModBlocks.ITEM_INPUT_HATCH.get());
        helper.runAfterDelay(2, () -> {
            LogicPadTests.rightClick(helper, player, out, false);
            helper.assertTrue(player.containerMenu instanceof HatchMenu, "the output hatch's window opened");
            HatchMenu window = (HatchMenu) player.containerMenu;
            int firstPlayerSlot = window.slots.size() - Inventory.INVENTORY_SIZE;
            window.setCarried(new ItemStack(Items.COBBLESTONE, 8));
            window.clicked(0, 0, ClickType.PICKUP, player);
            helper.assertValueEqual(window.getCarried().getCount(), 8, "an output hatch takes nothing from the cursor");
            helper.assertTrue(hatch(helper, out).items().getStackInSlot(0).isEmpty(), "and its slot stays empty");
            window.getSlot(firstPlayerSlot).set(new ItemStack(Items.COBBLESTONE, 8));
            helper.assertTrue(window.quickMoveStack(player, firstPlayerSlot).isEmpty(), "a shift-click puts nothing in either");
            helper.assertValueEqual(window.getSlot(firstPlayerSlot).getItem().getCount(), 8, "the stack stays in the inventory");
            hatch(helper, out).items().insertItem(0, new ItemStack(ModItems.STEEL_INGOT.get(), 4), false);
            window.setCarried(ItemStack.EMPTY);
            window.clicked(0, 0, ClickType.PICKUP, player);
            helper.assertValueEqual(window.getCarried().getCount(), 4, "what the structure put there comes out on the cursor");
            helper.assertTrue(hatch(helper, out).items().getStackInSlot(0).isEmpty(), "and leaves the slot");
            window.clicked(0, 0, ClickType.PICKUP, player);
            helper.assertValueEqual(window.getCarried().getCount(), 4, "and cannot be put back");
            window.setCarried(ItemStack.EMPTY);
            window.getSlot(firstPlayerSlot).set(ItemStack.EMPTY);
            player.closeContainer();

            LogicPadTests.rightClick(helper, player, in, false);
            helper.assertTrue(player.containerMenu instanceof HatchMenu, "the input hatch's window opened");
            HatchMenu inWindow = (HatchMenu) player.containerMenu;
            int firstIn = inWindow.slots.size() - Inventory.INVENTORY_SIZE;
            inWindow.setCarried(new ItemStack(Items.COBBLESTONE, 8));
            inWindow.clicked(0, 0, ClickType.PICKUP, player);
            helper.assertTrue(inWindow.getCarried().isEmpty(), "an input hatch takes from the cursor");
            helper.assertValueEqual(hatch(helper, in).items().getStackInSlot(0).getCount(), 8, "into its slot");
            inWindow.getSlot(firstIn).set(new ItemStack(Items.COBBLESTONE, 8));
            inWindow.quickMoveStack(player, firstIn);
            helper.assertValueEqual(hatch(helper, in).items().getStackInSlot(0).getCount(), 16, "and a shift-click too");
            inWindow.setCarried(ItemStack.EMPTY);
            player.closeContainer();
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aCrouchedHatchTakesACasingsPlaceAndHandsItBack(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos casing = CORNER.offset(2, 1, 1);
        helper.startSequence()
                .thenExecute(() -> MultiblockRigs.buildBox(helper, CORNER, ModBlocks.CRUDE_BLAST_FURNACE.get(), 3, 3, 3, pos -> true))
                .thenExecuteAfter(5, () -> {
                    CrudeBlastFurnaceBlockEntity furnace = helper.getBlockEntity(MultiblockRigs.controllerPos(CORNER, 3));
                    helper.assertTrue(furnace.isFormed(), "the plain box formed");
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.ITEM_OUTPUT_HATCH.get()));
                    // A plain click is a plain block placement against the casing, not a swap.
                    LogicPadTests.rightClick(helper, player, casing, false);
                    helper.assertBlockPresent(ModBlocks.REFRACTORY_BRICKS.get(), casing);

                    LogicPadTests.rightClick(helper, player, casing, true);
                    helper.assertBlockPresent(ModBlocks.ITEM_OUTPUT_HATCH.get(), casing);
                    // The casing comes back into the first free slot, which is the emptied hand: a bucket's way.
                    helper.assertTrue(!player.getMainHandItem().is(ModItems.ITEM_OUTPUT_HATCH.get()), "the hatch left the hand");
                    helper.assertValueEqual(player.getInventory().countItem(ModItems.REFRACTORY_BRICKS.get()), 1, "and the bricks came back");
                })
                .thenExecuteAfter(5, () -> {
                    CrudeBlastFurnaceBlockEntity furnace = helper.getBlockEntity(MultiblockRigs.controllerPos(CORNER, 3));
                    helper.assertTrue(furnace.isFormed(), "the box stands with its new door");
                    helper.assertTrue(hatch(helper, casing).controller() == furnace, "which is on it");
                    // A hatch of the same kind is not swapped for itself: the click reaches the block and opens the window.
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.ITEM_OUTPUT_HATCH.get()));
                    LogicPadTests.rightClick(helper, player, casing, false);
                    helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "the same hatch stays in the hand");
                    helper.assertTrue(player.containerMenu instanceof HatchMenu, "and the hatch's window opened");
                    player.closeContainer();
                })
                .thenSucceed();
    }

    @GameTest(template = PLATFORM, timeoutTicks = 100)
    public static void aBankChargesItsNeighbourWithNobodyTouchingItAndOffersOnlyEnergyFaces(GameTestHelper helper) {
        BlockPos bankPos = new BlockPos(2, 1, 2);
        BlockPos crusherPos = bankPos.north();
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.setBlock(bankPos, ModBlocks.SURGE_BANK.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        helper.setBlock(crusherPos, ModBlocks.RESONANCE_CRUSHER.get());
        SurgeBankBlockEntity bank = helper.getBlockEntity(bankPos);
        bank.energyStorage().generate(100_000);
        helper.assertTrue(bank.sideConfig().autoPush(TransferKind.ENERGY) && bank.sideConfig().autoPull(TransferKind.ENERGY),
                "a placed bank pulls and pushes on its own");

        helper.runAfterDelay(30, () -> {
            ResonanceCrusherBlockEntity crusher = helper.getBlockEntity(crusherPos);
            helper.assertTrue(crusher.energyStorage().stored() > 0, "the crusher at the bank's front got charged");

            LogicPadTests.rightClick(helper, player, bankPos, false);
            helper.assertTrue(player.containerMenu instanceof MachineMenu, "the bank's window opened");
            MachineMenu window = (MachineMenu) player.containerMenu;
            helper.assertTrue(!window.supportsKind(TransferKind.ITEM) && !window.supportsKind(TransferKind.FLUID),
                    "a battery has no item or fluid faces to offer");
            helper.assertTrue(window.supportsKind(TransferKind.ENERGY), "only energy");
            helper.assertValueEqual(window.sideKinds(), List.of(TransferKind.ENERGY), "one tab");
            helper.assertTrue(!window.clickMenuButton(player, MachineMenu.BUTTON_SIDES_START), "and an item face button is refused");

            LogicPadTests.rightClick(helper, player, crusherPos, false);
            MachineMenu crusherWindow = (MachineMenu) player.containerMenu;
            helper.assertTrue(crusherWindow.supportsKind(TransferKind.ITEM), "a crusher offers item faces");
            helper.assertTrue(!crusherWindow.supportsKind(TransferKind.FLUID), "but has no tank");
            player.closeContainer();
            helper.succeed();
        });
    }

    private static HatchBlockEntity hatch(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos);
    }

    private static int count(GameTestHelper helper, BlockPos barrel) {
        BarrelBlockEntity chest = helper.getBlockEntity(barrel);
        int count = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            count += chest.getItem(slot).getCount();
        }
        return count;
    }
}
