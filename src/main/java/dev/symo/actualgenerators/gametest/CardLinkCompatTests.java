package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.CardLink;
import dev.symo.actualgenerators.logistics.LinkedSystems;
import dev.symo.actualgenerators.logistics.LinkedSystems.Reach;
import dev.symo.actualgenerators.logistics.MachineRun;
import dev.symo.actualgenerators.logistics.PadSurvey;
import dev.symo.actualgenerators.logistics.SystemStore;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.menu.MachineCardMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static dev.symo.actualgenerators.gametest.CompatTests.click;
import static dev.symo.actualgenerators.gametest.CompatTests.item;
import static dev.symo.actualgenerators.gametest.CompatTests.itemsOf;
import static dev.symo.actualgenerators.gametest.CompatTests.place;
import static dev.symo.actualgenerators.gametest.LogicPadTests.rightClick;

/**
 * A Config Card linked to a system of AE2 and of Refined Storage themselves, the way a player does it: what the card sets up
 * is paid out of that system, from where that mod's own wireless terminals work and nowhere else. Registered by
 * {@link CompatTests}, so it runs with {@code -Pcompat} only; {@link MachineCardTests} has the same without the mods.
 */
@PrefixGameTestTemplate(false)
public final class CardLinkCompatTests {
    private static final String ARENA = "arena";
    /** In the floor, as the rigs of {@link CompatTests} are: its door, its power behind and what it stores in beside it. */
    private static final BlockPos DOOR = new BlockPos(4, 1, 4);
    private static final BlockPos POWER = DOOR.north();
    private static final BlockPos STORAGE = DOOR.east();
    /** What reaches out of the system: on top of the door. */
    private static final BlockPos ANTENNA = DOOR.above();
    private static final BlockPos MODEL = new BlockPos(2, 2, 7);
    private static final BlockPos NEXT = new BlockPos(5, 2, 7);

    private CardLinkCompatTests() {
    }

    /** The link slot of a Wireless Access Point takes the card, and the card comes out of it linked. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = ARENA, timeoutTicks = 900)
    public static void aCardFromAWirelessAccessPointPaysOutOfItsMeSystem(GameTestHelper helper) {
        ServerPlayer[] player = new ServerPlayer[1];
        helper.startSequence()
                .thenExecute(() -> {
                    place(helper, DOOR, "ae2:interface", Direction.SOUTH);
                    place(helper, POWER, "ae2:creative_energy_cell", Direction.SOUTH);
                    place(helper, STORAGE, "ae2:drive", Direction.SOUTH);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(itemsOf(helper, STORAGE).insertItem(0, new ItemStack(item("ae2:item_storage_cell_1k")), false).isEmpty(), "the rig: a cell goes into the drive");
                    player[0] = CompatTests.aPlayerWhoCanBeToldThings(helper);
                    click(helper, player[0], new ItemStack(item("ae2:wireless_access_point")), DOOR, Direction.UP, true);
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    copied(helper, player[0]);
                    ItemStack card = player[0].getMainHandItem().copy();
                    player[0].setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    rightClick(helper, player[0], ANTENNA, false);
                    Slot in = player[0].containerMenu.slots.stream().filter(slot -> slot.container != player[0].getInventory() && slot.mayPlace(card)).findFirst()
                            .orElseThrow(() -> new GameTestAssertException("no slot of the access point takes the card: " + player[0].containerMenu));
                    in.set(card);
                    player[0].containerMenu.broadcastChanges();
                    ItemStack linked = player[0].containerMenu.slots.stream().filter(slot -> slot.container != player[0].getInventory() && slot.getItem().is(ModItems.CONFIG_CARD.get()))
                            .map(Slot::getItem).findFirst().orElseThrow(() -> new GameTestAssertException("no card comes out of the access point"));
                    player[0].setItemInHand(InteractionHand.MAIN_HAND, linked.copy());
                    linked.setCount(0);
                    player[0].closeContainer();
                    helper.assertValueEqual(link(player[0]), new CardLink("ae2", GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(ANTENNA))), "the link on the card");
                    setUpOutOf(helper, player[0]);
                })
                .thenIdle(3)
                .thenExecute(() -> isSetUp(helper, player[0]))
                .thenExecute(() -> helper.setBlock(POWER, Blocks.AIR))
                .thenWaitUntil(() -> helper.assertValueEqual(reach(player[0]), Reach.OFF, "what the link says of a system without power"))
                .thenExecute(() -> helper.setBlock(ANTENNA, Blocks.AIR))
                .thenIdle(2)
                .thenExecute(() -> helper.assertValueEqual(reach(player[0]), Reach.GONE, "what it says with the access point gone"))
                .thenSucceed();
    }

    /** Sneak and use on a block of the network links it; the network answers within the range of its transmitter. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = ARENA, timeoutTicks = 900)
    public static void aCardUsedOnARefinedStorageBlockPaysOutOfItsNetwork(GameTestHelper helper) {
        ServerPlayer[] player = new ServerPlayer[1];
        helper.startSequence()
                .thenExecute(() -> place(helper, DOOR, "refinedstorage:interface", Direction.SOUTH))
                .thenIdle(10)
                .thenExecute(() -> place(helper, POWER, "refinedstorage:creative_controller", Direction.SOUTH))
                .thenIdle(10)
                .thenExecute(() -> place(helper, STORAGE, "refinedstorage:1k_storage_block", Direction.SOUTH))
                .thenIdle(40)
                .thenExecute(() -> {
                    player[0] = CompatTests.aPlayerWhoCanBeToldThings(helper);
                    copied(helper, player[0]);
                    rightClick(helper, player[0], DOOR, true);
                    player[0].setShiftKeyDown(false);
                    helper.assertValueEqual(link(player[0]), new CardLink("refinedstorage", GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(DOOR))), "the link on the card");
                    helper.assertValueEqual(reach(player[0]), Reach.TOO_FAR, "what the link says of a network without a transmitter");
                    ItemStack card = player[0].getMainHandItem();
                    click(helper, player[0], new ItemStack(item("refinedstorage:wireless_transmitter")), DOOR, Direction.UP, true);
                    player[0].setShiftKeyDown(false);
                    player[0].setItemInHand(InteractionHand.MAIN_HAND, card);
                })
                .thenIdle(40)
                .thenExecute(() -> setUpOutOf(helper, player[0]))
                .thenIdle(3)
                .thenExecute(() -> isSetUp(helper, player[0]))
                .thenExecute(() -> helper.setBlock(POWER, Blocks.AIR))
                .thenWaitUntil(() -> helper.assertValueEqual(reach(player[0]), Reach.OFF, "what the link says of a network without power"))
                .thenExecute(() -> helper.setBlock(DOOR, Blocks.AIR))
                .thenIdle(2)
                .thenExecute(() -> helper.assertValueEqual(reach(player[0]), Reach.GONE, "what it says with the block gone it was linked at"))
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the same for both

    /** A card in the hand with a crusher of three Speed Upgrades on it. */
    private static void copied(GameTestHelper helper, ServerPlayer player) {
        helper.setBlock(MODEL, ModBlocks.RESONANCE_CRUSHER.get());
        helper.setBlock(NEXT, ModBlocks.RESONANCE_CRUSHER.get());
        MachineCardTests.fit(machine(helper, MODEL), "speed", ModItems.SPEED_UPGRADE.get(), 3);
        player.setPos(helper.absoluteVec(new Vec3(4.5, 2.0, 6.5)));
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.CONFIG_CARD.toStack());
        rightClick(helper, player, MODEL, true);
        player.setShiftKeyDown(false);
    }

    private static MachineBlockEntity machine(GameTestHelper helper, BlockPos pos) {
        return MachineCardTests.machine(helper, pos);
    }

    private static CardLink link(ServerPlayer player) {
        return LinkedSystems.linkOf(player.getMainHandItem());
    }

    private static Reach reach(ServerPlayer player) {
        return LinkedSystems.reach(player, link(player)).reach();
    }

    private static SystemStore system(GameTestHelper helper, ServerPlayer player) {
        LinkedSystems.Answer answer = LinkedSystems.reach(player, link(player));
        helper.assertValueEqual(answer.reach(), Reach.FINE, "what the link says by the system");
        return answer.store();
    }

    /** Ten upgrades in the system: the window counts them, from afar it does not, and the press takes what it needs. */
    private static void setUpOutOf(GameTestHelper helper, ServerPlayer player) {
        player.setPos(helper.absoluteVec(new Vec3(4.5, 2.0, 6.5)));
        helper.assertValueEqual(system(helper, player).insert(ModItems.SPEED_UPGRADE.toStack(), 10, false), 10L, "the rig: ten upgrades go into the system");
        Vec3 here = player.position();
        player.setPos(here.add(200, 0, 0));
        helper.assertValueEqual(reach(player), Reach.TOO_FAR, "what the link says two hundred blocks away");
        player.setPos(here);
        rightClick(helper, player, NEXT, false);
        MachineCardMenu window = (MachineCardMenu) player.containerMenu;
        PadSurvey.Cost cost = window.state().found().costs().getFirst();
        helper.assertValueEqual(cost.needed() + ", " + cost.carried() + " + " + cost.stored(), "3, 0 + 10", "what the window says of the upgrades");
        helper.assertTrue(window.head().trouble().isEmpty(), "the window finds fault with the link: " + window.head().trouble());
        helper.assertTrue(window.clickMenuButton(player, MachineCardMenu.BUTTON_SET_UP), "the press on Set Up");
    }

    private static void isSetUp(GameTestHelper helper, ServerPlayer player) {
        helper.assertTrue(!MachineRun.isGoing(player), "the run is over");
        helper.assertValueEqual(MachineCardTests.in(machine(helper, NEXT), "speed").getCount(), 3, "upgrades in the next machine");
        helper.assertValueEqual(system(helper, player).extract(ModItems.SPEED_UPGRADE.toStack(), 100, true), 7L, "upgrades left in the system");
        helper.assertValueEqual(player.getInventory().countItem(ModItems.SPEED_UPGRADE.get()), 0, "upgrades with the player");
    }
}
