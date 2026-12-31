package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.menu.DepotMenu.Take;
import dev.symo.actualgenerators.menu.FluxVaultMenu;
import dev.symo.actualgenerators.menu.WindowAnswer;
import dev.symo.actualgenerators.network.Costly;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.FluxRackBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * Crystals in and out of a Flux Vault through its window, so that a large vault is easy to fill and
 * to empty. Every test counts what is in the racks, on the cursor and in the bag before and after:
 * nothing a click does makes a crystal or an FE, or loses one.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class StoreCrystalTests {
    private static final String ARENA = "arena";
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    /** Ticks after which a store that was laid, or whose racks changed, has looked at itself. */
    private static final int STANDS = 5;
    private static final int LEAD = 0;
    private static final int NICKEL = 1;
    private static final int SILVER = 2;

    private StoreCrystalTests() {
    }

    /** The cells: a stack in, one in, a stack out, half out, into the bag; in creative as in survival. */
    @GameTest(template = ARENA)
    public static void aVaultsCellsPutCrystalsInAndTakeThemOut(GameTestHelper helper) {
        StoreRigs.Store rig = vault(helper, 3);
        ServerPlayer player = LogicPadTests.testPlayer(helper, "ag-hand");
        ServerPlayer creative = LogicPadTests.testPlayer(helper, "ag-creative");
        creative.setGameMode(GameType.CREATIVE);
        var sequence = helper.startSequence().thenIdle(STANDS);
        for (ServerPlayer each : new ServerPlayer[]{player, creative}) {
            FluxVaultMenu[] opened = new FluxVaultMenu[1];
            sequence.thenExecute(() -> {
                        FluxVaultMenu window = opened[0] = open(helper, each, rig);
                        window.setCarried(crystals(LEAD, 9, 0));
                        press(window, each, FluxVaultMenu.BUTTON_PUT_ONE);
                        helper.assertValueEqual(window.getCarried().getCount(), 8, "lead crystals on the cursor after a right click put one in");
                        press(window, each, FluxVaultMenu.BUTTON_PUT);
                        helper.assertTrue(window.getCarried().isEmpty(), "and none after a left click put in the rest");
                        helper.assertValueEqual(inRacks(helper, rig, LEAD), 9, "lead crystals in the racks");
                        window.setCarried(crystals(NICKEL, 5, 0));
                        press(window, each, FluxVaultMenu.BUTTON_PUT);
                        helper.assertValueEqual(window.getCarried().getCount(), 2, "nickel crystals left on the cursor, with 12 cells and 9 taken");
                        helper.assertValueEqual(inRacks(helper, rig, NICKEL), 3, "nickel crystals in the racks");
                    })
                    .thenExecuteAfter(STANDS, () -> {
                        FluxVaultMenu window = opened[0];
                        helper.assertValueEqual(window.crystals(LEAD) + " and " + window.crystals(NICKEL), "9 and 3", "crystals the window counts");
                        helper.assertValueEqual(window.freeCells(), 0, "free cells it counts");
                        helper.assertValueEqual(keyOf(window.refused()), "gui.actualgenerators.flux_vault.full", "why the two on the cursor stay there");
                        helper.assertTrue(!press(window, each, FluxVaultMenu.BUTTON_PUT), "a full vault takes no crystal");
                        helper.assertTrue(!press(window, each, FluxVaultMenu.takeButton(LEAD, Take.STACK)), "a full cursor takes none out");
                        helper.assertValueEqual(window.getCarried().getCount(), 2, "crystals on the cursor after both");
                        window.setCarried(new ItemStack(Items.DIRT, 3));
                        helper.assertValueEqual(keyOf(window.refused()), "gui.actualgenerators.flux_vault.only_crystals", "why dirt stays there");
                        helper.assertTrue(!press(window, each, FluxVaultMenu.BUTTON_PUT) && window.getCarried().getCount() == 3, "and it does");
                        window.setCarried(ItemStack.EMPTY);
                        helper.assertTrue(window.refused() == null, "an empty cursor is refused nothing");
                        press(window, each, FluxVaultMenu.takeButton(LEAD, Take.HALF));
                        same(helper, window.getCarried(), LEAD, 5, "on the cursor after a right click on the lead cell with 9 in it");
                        window.setCarried(ItemStack.EMPTY);
                        press(window, each, FluxVaultMenu.takeButton(NICKEL, Take.STACK));
                        same(helper, window.getCarried(), NICKEL, 3, "on the cursor after a click on the nickel cell with 3 in it");
                        window.setCarried(ItemStack.EMPTY);
                        press(window, each, FluxVaultMenu.takeButton(LEAD, Take.INTO_INVENTORY));
                        helper.assertValueEqual(inBag(each, LEAD), 4, "lead crystals a shift-click brought into the bag");
                        helper.assertTrue(!press(window, each, FluxVaultMenu.takeButton(LEAD, Take.STACK)), "a cell with none gives none");
                        helper.assertValueEqual(inRacks(helper, rig, LEAD) + inRacks(helper, rig, NICKEL), 0, "crystals left in the racks");
                        each.getInventory().clearContent();
                    })
                    .thenIdle(STANDS);
        }
        sequence.thenSucceed();
    }

    /** A vault that was built round no rack at all is not a full one. */
    @GameTest(template = ARENA)
    public static void aVaultWithoutARackSaysThatNoneIsThere(GameTestHelper helper) {
        StoreRigs.Store rig = vault(helper, 0);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    FluxVaultMenu window = open(helper, player, rig);
                    window.setCarried(crystals(LEAD, 2, 0));
                    helper.assertTrue(!window.canPutAll() && window.freeCells() == 0, "the rig: there is nowhere to put a crystal");
                    List<String> said = List.of(keyOf(window.refused()), keyOf(window.putAllTooltip().getLast()), keyOf(window.storeLines().getLast().fit(text -> 0)));
                    helper.assertValueEqual(said, Collections.nCopies(3, "gui.actualgenerators.flux_vault.no_racks"), "what a cell, the key and the last line say");
                })
                .thenSucceed();
    }

    /** Shift on a crystal in the bag puts its stack in, and the key puts in all the player carries; both leave the rest alone. */
    @GameTest(template = ARENA)
    public static void aVaultTakesAllThePlayerCarries(GameTestHelper helper) {
        StoreRigs.Store rig = vault(helper, 25);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        FluxVaultMenu[] opened = new FluxVaultMenu[1];
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    FluxVaultMenu window = opened[0] = open(helper, player, rig);
                    helper.assertValueEqual(window.freeCells(), 100, "free cells in 25 racks");
                    helper.assertTrue(!window.canPutAll(), "the key is no key while the player carries no crystal");
                    helper.assertValueEqual(keyOf(window.putAllTooltip().getLast()), "gui.actualgenerators.flux_vault.none_carried", "and says so");
                    player.getInventory().setItem(3, crystals(LEAD, 20, 0));
                    player.getInventory().setItem(4, new ItemStack(Items.DIRT, 7));
                    helper.assertTrue(window.quickMoveStack(player, slotOf(window, player, 3)).isEmpty(), "a shift-click asks for no second go");
                    window.quickMoveStack(player, slotOf(window, player, 4));
                    helper.assertValueEqual(inRacks(helper, rig, LEAD), 20, "lead crystals in the racks after a shift-click on 20");
                    helper.assertTrue(player.getInventory().getItem(3).isEmpty(), "none of them is left in the bag");
                    helper.assertValueEqual(player.getInventory().getItem(4).getCount(), 7, "dirt a shift-click left where it was");
                })
                .thenExecuteAfter(STANDS, () -> {
                    FluxVaultMenu window = opened[0];
                    window.setCarried(crystals(SILVER, 6, 0));
                    player.getInventory().setItem(3, crystals(LEAD, 30, 0));
                    player.getInventory().setItem(20, crystals(NICKEL, 64, 0));
                    helper.assertTrue(window.canPutAll(), "the key is one with crystals in the bag and 80 free cells");
                    helper.assertValueEqual(keyOf(window.putAllTooltip().getLast()), "gui.actualgenerators.flux_vault.free", "and says how many go in");
                    press(window, player, FluxVaultMenu.BUTTON_PUT_ALL);
                    helper.assertTrue(window.getCarried().isEmpty(), "what was on the cursor went in first");
                    helper.assertValueEqual(inRacks(helper, rig, SILVER) + ", " + inRacks(helper, rig, LEAD) + ", " + inRacks(helper, rig, NICKEL),
                            "6, 50, 44", "silver, lead and nickel crystals in the racks after the key");
                    helper.assertValueEqual(inBag(player, LEAD) + " and " + inBag(player, NICKEL), "0 and 20", "lead and nickel the full vault left in the bag");
                    helper.assertValueEqual(player.getInventory().getItem(4).getCount(), 7, "dirt in the bag");
                })
                .thenExecuteAfter(STANDS, () -> helper.assertTrue(!opened[0].canPutAll()
                        && keyOf(opened[0].putAllTooltip().getLast()).equals("gui.actualgenerators.flux_vault.full"), "a full vault's key is no key and says so"))
                .thenSucceed();
    }

    /**
     * What a crystal holds goes in with it and is the vault's; one taken out leaves empty, or with what
     * a vault that is full had no room for. The FE in the vault, its racks, on the cursor and in the
     * bag are one sum after every click.
     */
    @GameTest(template = ARENA)
    public static void noClickOnAVaultsCellsMakesOrLosesFe(GameTestHelper helper) {
        StoreRigs.Store rig = vault(helper, 4);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        FluxVaultMenu[] opened = new FluxVaultMenu[1];
        long half = ModItems.fluxCrystals().get(LEAD).get().capacity() / 2;
        long[] all = new long[1];
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    FluxVaultMenu window = opened[0] = open(helper, player, rig);
                    window.setCarried(crystals(LEAD, 8, half));
                    all[0] = fe(helper, rig, player, window);
                    helper.assertValueEqual(all[0], 8 * half, "the rig: FE in eight crystals, half full");
                    press(window, player, FluxVaultMenu.BUTTON_PUT);
                    helper.assertValueEqual(fe(helper, rig, player, window), all[0], "FE all together, the crystals just put in");
                })
                .thenExecuteAfter(STANDS, () -> {
                    FluxVaultMenu window = opened[0];
                    helper.assertValueEqual(rig.vault().energyStorage().stored(), all[0], "FE the vault took over from them");
                    press(window, player, FluxVaultMenu.takeButton(LEAD, Take.HALF));
                    same(helper, window.getCarried(), LEAD, 4, "taken out of a vault with room");
                    helper.assertValueEqual(FluxCrystalItem.energyOf(window.getCarried()), 0L, "FE in each of them");
                    helper.assertValueEqual(fe(helper, rig, player, window), all[0], "FE all together, four crystals taken out");
                    window.setCarried(ItemStack.EMPTY);
                    press(window, player, FluxVaultMenu.takeButton(LEAD, Take.HALF));
                    window.setCarried(ItemStack.EMPTY);
                })
                .thenExecuteAfter(STANDS, () -> {
                    FluxVaultMenu window = opened[0];
                    // More than there is room for, as a vault of an older version may hold: it takes nothing over from here on.
                    rig.vault().energyStorage().bring(20 * rig.vault().energyStorage().capacity());
                    helper.assertTrue(rig.vault().energyStorage().room() == 0, "the rig: a vault that holds more than it has room for");
                    window.setCarried(crystals(LEAD, 1, half));
                    all[0] = fe(helper, rig, player, window);
                    press(window, player, FluxVaultMenu.BUTTON_PUT);
                    helper.assertValueEqual(fe(helper, rig, player, window), all[0], "FE all together, a charged crystal in a full vault");
                    helper.assertValueEqual(inRacks(helper, rig, LEAD), 3, "the rig: lead crystals in the racks, two empty and one not");
                    helper.assertTrue(!press(window, player, FluxVaultMenu.takeButton(LEAD, Take.STACK)), "none of them leaves a vault that holds too much");
                    // Without its charge, and in the same tick: the two empty ones are the most alike, the charged one goes after them.
                    all[0] -= rig.vault().energyStorage().consume(Long.MAX_VALUE);
                    press(window, player, FluxVaultMenu.takeButton(LEAD, Take.STACK));
                    same(helper, window.getCarried(), LEAD, 2, "the first stack: those that are the same");
                    window.setCarried(ItemStack.EMPTY);
                    press(window, player, FluxVaultMenu.takeButton(LEAD, Take.INTO_INVENTORY));
                    helper.assertValueEqual(inBag(player, LEAD), 1, "lead crystals in the bag after a shift-click");
                    helper.assertValueEqual(player.getInventory().items.stream().mapToLong(FluxCrystalItem::energyOf).sum(), half, "FE it left with");
                    helper.assertValueEqual(fe(helper, rig, player, window), all[0], "FE all together, that crystal taken out again");
                })
                .thenSucceed();
    }

    /**
     * Two players at one vault in the same tick, and a rack broken under an open window: a click finds
     * what is in the racks then, not what the last look counted.
     */
    @GameTest(template = ARENA)
    public static void aVaultsClicksAnswerWhatIsInTheRacksThen(GameTestHelper helper) {
        StoreRigs.Store rig = vault(helper, 3);
        ServerPlayer one = LogicPadTests.testPlayer(helper, "ag-one");
        ServerPlayer other = LogicPadTests.testPlayer(helper, "ag-other");
        FluxVaultMenu[] opened = new FluxVaultMenu[2];
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    opened[0] = open(helper, one, rig);
                    opened[1] = open(helper, other, rig);
                    opened[0].setCarried(crystals(LEAD, 10, 0));
                    opened[1].setCarried(crystals(LEAD, 10, 0));
                    press(opened[0], one, FluxVaultMenu.BUTTON_PUT);
                    press(opened[1], other, FluxVaultMenu.BUTTON_PUT);
                    helper.assertValueEqual(inRacks(helper, rig, LEAD) + " in, " + opened[0].getCarried().getCount() + " and " + opened[1].getCarried().getCount(),
                            "12 in, 0 and 8", "crystals of two players with ten each, into twelve cells in one tick");
                    opened[1].setCarried(ItemStack.EMPTY);
                })
                .thenExecuteAfter(STANDS, () -> {
                    press(opened[0], one, FluxVaultMenu.takeButton(LEAD, Take.HALF));
                    press(opened[1], other, FluxVaultMenu.takeButton(LEAD, Take.STACK));
                    helper.assertValueEqual(opened[0].getCarried().getCount() + " and " + opened[1].getCarried().getCount() + ", " + inRacks(helper, rig, LEAD) + " left",
                            "6 and 6, 0 left", "crystals two players take out of twelve in one tick");
                    press(opened[0], one, FluxVaultMenu.BUTTON_PUT);
                    press(opened[1], other, FluxVaultMenu.BUTTON_PUT);
                })
                .thenExecuteAfter(STANDS, () -> {
                    helper.assertValueEqual(opened[0].crystalCount(), 12, "crystals the window counts before a rack goes");
                    helper.setBlock(rig.inside(0, 0, 0), Blocks.AIR);
                    press(opened[0], one, FluxVaultMenu.takeButton(LEAD, Take.STACK));
                    helper.assertValueEqual(opened[0].getCarried().getCount(), 8, "crystals a click takes once one of three racks is gone");
                    press(opened[0], one, FluxVaultMenu.BUTTON_PUT);
                    helper.setBlock(rig.inside(0, 0, 0), ModBlocks.FLUX_RACK.get());
                    helper.setBlock(rig.inside(1, 0, 0), Blocks.AIR);
                    opened[0].setCarried(crystals(NICKEL, 12, 0));
                    press(opened[0], one, FluxVaultMenu.BUTTON_PUT);
                    helper.assertValueEqual(opened[0].getCarried().getCount(), 8, "crystals left on the cursor with four free cells in a rack set a moment ago");
                })
                .thenSucceed();
    }

    /** A rack behind a claim stays as it is, whichever click it is; the others are filled and emptied, and with none left the player is told. */
    @GameTest(template = ARENA)
    public static void aVaultsWindowLeavesAClaimedRackAlone(GameTestHelper helper) {
        StoreRigs.Store rig = vault(helper, 2);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos claimed = helper.absolutePos(rig.inside(0, 0, 0));
        BlockPos second = helper.absolutePos(rig.inside(1, 0, 0));
        boolean[] both = {false};
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    FluxVaultMenu window = open(helper, player, rig);
                    Consumer<PlayerInteractEvent.RightClickBlock> claim = event -> {
                        if (event.getEntity() == player && (event.getPos().equals(claimed) || both[0] && event.getPos().equals(second))) {
                            event.setCanceled(true);
                        }
                    };
                    NeoForge.EVENT_BUS.addListener(claim);
                    try {
                        window.setCarried(crystals(LEAD, 8, 0));
                        press(window, player, FluxVaultMenu.BUTTON_PUT);
                        helper.assertValueEqual(window.getCarried().getCount(), 4, "crystals left on the cursor with one of two racks claimed");
                        both[0] = true;
                        helper.assertTrue(!press(window, player, FluxVaultMenu.BUTTON_PUT), "with both claimed none goes in");
                        window.setCarried(ItemStack.EMPTY);
                        helper.assertTrue(!press(window, player, FluxVaultMenu.takeButton(LEAD, Take.STACK)), "and none comes out");
                        helper.assertTrue(says(window, "gui.actualgenerators.halt.claimed"), "the window says why, and not the hotbar behind it");
                        helper.assertTrue(LogicPadTests.heard(player).isEmpty(), "the hotbar says nothing");
                        helper.assertValueEqual(inRacks(helper, rig, LEAD), 4, "crystals in the racks");
                    } finally {
                        NeoForge.EVENT_BUS.unregister(claim);
                    }
                    press(window, player, FluxVaultMenu.takeButton(LEAD, Take.STACK));
                    helper.assertValueEqual(window.getCarried().getCount(), 4, "crystals that come out once no claim is in the way");
                })
                .thenExecuteAfter(WindowAnswer.TICKS + 1, () -> helper.assertTrue(
                        !says((FluxVaultMenu) player.containerMenu, "gui.actualgenerators.halt.claimed"), "the window goes back to its own line after three seconds"))
                .thenSucceed();
    }

    /** Most of a kind lie behind a claim, all alike, and one of it with another charge does not: that one comes out. */
    @GameTest(template = ARENA)
    public static void aCrystalBesideAClaimedRackComesOut(GameTestHelper helper) {
        StoreRigs.Store rig = vault(helper, 2);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos claimed = helper.absolutePos(rig.inside(0, 0, 0));
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    FluxVaultMenu window = open(helper, player, rig);
                    window.setCarried(crystals(LEAD, 4, 0));
                    press(window, player, FluxVaultMenu.BUTTON_PUT);
                    window.setCarried(crystals(LEAD, 1, 500));
                    press(window, player, FluxVaultMenu.BUTTON_PUT);
                    Consumer<PlayerInteractEvent.RightClickBlock> claim = event -> {
                        if (event.getEntity() == player && event.getPos().equals(claimed)) {
                            event.setCanceled(true);
                        }
                    };
                    NeoForge.EVENT_BUS.addListener(claim);
                    try {
                        helper.assertTrue(press(window, player, FluxVaultMenu.takeButton(LEAD, Take.STACK)), "a crystal in a rack of the player's own comes out");
                        helper.assertTrue(ItemStack.matches(window.getCarried(), crystals(LEAD, 1, 500)), "what is on the cursor: " + window.getCarried());
                        helper.assertTrue(!says(window, "gui.actualgenerators.halt.claimed"), "and the window says nothing of a claim");
                        window.setCarried(ItemStack.EMPTY);
                        helper.assertTrue(!press(window, player, FluxVaultMenu.takeButton(LEAD, Take.STACK)), "the claimed ones stay");
                        helper.assertTrue(says(window, "gui.actualgenerators.halt.claimed"), "and the window says why");
                    } finally {
                        NeoForge.EVENT_BUS.unregister(claim);
                    }
                })
                .thenSucceed();
    }

    /**
     * Another mod throws in the middle of a click that takes crystals out of two racks: as it is asked about the second, or as it
     * hears of the first that is emptied. All of them are there after it, in the racks, on the cursor or in the bag.
     */
    @GameTest(template = ARENA)
    public static void aModThatThrowsAtARackTakesNoCrystal(GameTestHelper helper) {
        StoreRigs.Store rig = vault(helper, 2);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos first = helper.absolutePos(rig.inside(0, 0, 0));
        BlockPos second = helper.absolutePos(rig.inside(1, 0, 0));
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> BesideOneThatThrowsTests.swap(helper, rig.inside(0, 0, 0), BesideOneThatThrowsTests.Rack::new))
                .thenExecuteAfter(STANDS, () -> {
                    for (Take how : List.of(Take.STACK, Take.INTO_INVENTORY)) {
                        FluxVaultMenu window = open(helper, player, rig);
                        window.setCarried(crystals(LEAD, 8 - inRacks(helper, rig, LEAD), 0));
                        press(window, player, FluxVaultMenu.BUTTON_PUT);
                        helper.assertValueEqual(inRacks(helper, rig, LEAD), 8, "the rig: crystals in two racks, " + how);
                        Consumer<PlayerInteractEvent.RightClickBlock> asked = event -> {
                            if (event.getEntity() == player && event.getPos().equals(second)) {
                                throw new GameTestAssertException("a claim that throws, as the test wants it");
                            }
                        };
                        boolean threw = false;
                        NeoForge.EVENT_BUS.addListener(asked);
                        try {
                            threw = Thrown.by(helper, () -> press(window, player, FluxVaultMenu.takeButton(LEAD, how)));
                        } finally {
                            NeoForge.EVENT_BUS.unregister(asked);
                        }
                        helper.assertTrue(threw, "the rig: the claim is asked and throws, " + how);
                        helper.assertValueEqual(inRacks(helper, rig, LEAD) + window.getCarried().getCount() + inBag(player, LEAD), 8,
                                "crystals once a claim threw, " + how);
                        helper.assertTrue(BesideOneThatThrowsTests.whileItsNeighbourThrows(helper, first, () -> press(window, player, FluxVaultMenu.takeButton(LEAD, how))),
                                "the rig: the first rack's neighbour throws, " + how);
                        int out = window.getCarried().getCount() + inBag(player, LEAD);
                        helper.assertValueEqual(inRacks(helper, rig, LEAD) + out, 8, "crystals once a neighbour threw, " + how);
                        helper.assertTrue(out > 0, "the rig: some came out, " + how);
                        window.setCarried(ItemStack.EMPTY);
                        player.getInventory().clearContent();
                    }
                })
                .thenSucceed();
    }

    /** Each click looks through the inside of the vault: so many a tick are answered and no more. */
    @GameTest(template = ARENA)
    public static void aVaultAnswersSoManyClicksATick(GameTestHelper helper) {
        StoreRigs.Store rig = vault(helper, 4);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    FluxVaultMenu window = open(helper, player, rig);
                    window.setCarried(crystals(LEAD, 16, 0));
                    for (int click = 0; click < Costly.A_TICK + 4; click++) {
                        press(window, player, FluxVaultMenu.BUTTON_PUT_ONE);
                    }
                    helper.assertValueEqual(inRacks(helper, rig, LEAD), Costly.A_TICK, "crystals that went in with " + (Costly.A_TICK + 4) + " clicks in one tick");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the rig

    /** A standing vault, five wide, with so many empty racks on the lowest courses. */
    private static StoreRigs.Store vault(GameTestHelper helper, int racks) {
        StoreRigs.Store rig = StoreRigs.vault(helper, CORNER, 5);
        int left = racks;
        for (BlockPos pos : rig.inside()) {
            if (left-- > 0) {
                helper.setBlock(pos, ModBlocks.FLUX_RACK.get());
            }
        }
        return rig.lay(HatchKind.ENERGY);
    }

    static FluxVaultMenu open(GameTestHelper helper, ServerPlayer player, StoreRigs.Store rig) {
        player.setPos(helper.absoluteVec(Vec3.atBottomCenterOf(rig.controllerPos().north())));
        LogicPadTests.rightClick(helper, player, rig.controllerPos(), false);
        if (player.containerMenu instanceof FluxVaultMenu window) {
            return window;
        }
        throw new GameTestAssertException("a click on the vault opens its window");
    }

    static boolean says(FluxVaultMenu window, String key) {
        return window.storeLines().stream().anyMatch(line -> line.fit(text -> 0).getContents() instanceof TranslatableContents words && words.getKey().equals(key));
    }

    /** What the game does with a button's packet: the press, then the window told of what changed. */
    static boolean press(FluxVaultMenu window, ServerPlayer player, int button) {
        boolean done = window.clickMenuButton(player, button);
        window.broadcastChanges();
        return done;
    }

    private static ItemStack crystals(int kind, int count, long charge) {
        return FluxCrystalItem.withEnergy(new ItemStack(ModItems.fluxCrystals().get(kind).get()), count, charge);
    }

    private static void same(GameTestHelper helper, ItemStack stack, int kind, int count, String where) {
        helper.assertValueEqual(stack.getCount() + " of kind " + (FluxCrystalItem.rung(stack) - 1), count + " of kind " + kind, "crystals " + where);
    }

    private static int inRacks(GameTestHelper helper, StoreRigs.Store rig, int kind) {
        int count = 0;
        for (BlockPos pos : rig.inside()) {
            if (helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof FluxRackBlockEntity rack) {
                for (int cell = 0; cell < FluxRackBlockEntity.CELLS; cell++) {
                    count += FluxCrystalItem.rung(rack.crystal(cell)) == kind + 1 ? 1 : 0;
                }
            }
        }
        return count;
    }

    private static int inBag(Player player, int kind) {
        return player.getInventory().items.stream().filter(stack -> FluxCrystalItem.rung(stack) == kind + 1).mapToInt(ItemStack::getCount).sum();
    }

    /** All the FE a click could move: the vault's, its racks', the cursor's and the bag's. */
    private static long fe(GameTestHelper helper, StoreRigs.Store rig, Player player, FluxVaultMenu window) {
        long fe = rig.vault().energyStorage().stored() + FluxCrystalItem.energyOf(window.getCarried()) * window.getCarried().getCount()
                + player.getInventory().items.stream().mapToLong(stack -> FluxCrystalItem.energyOf(stack) * stack.getCount()).sum();
        for (BlockPos pos : rig.inside()) {
            if (helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof FluxRackBlockEntity rack) {
                for (int cell = 0; cell < FluxRackBlockEntity.CELLS; cell++) {
                    fe += FluxCrystalItem.energyOf(rack.crystal(cell));
                }
            }
        }
        return fe;
    }

    /** The window's slot over a place of the player's bag. */
    private static int slotOf(FluxVaultMenu window, Player player, int place) {
        for (Slot slot : window.slots) {
            if (slot.container == player.getInventory() && slot.getContainerSlot() == place) {
                return slot.index;
            }
        }
        throw new GameTestAssertException("the window has no slot over place " + place + " of the bag");
    }

    static String keyOf(Component line) {
        return line != null && line.getContents() instanceof TranslatableContents words ? words.getKey() : String.valueOf(line);
    }
}
