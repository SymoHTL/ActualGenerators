package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.item.FluxCouplerItem;
import dev.symo.actualgenerators.item.gear.Gear;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.menu.GearMenu;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerSynchronizer;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static dev.symo.actualgenerators.gametest.GearRigs.fitted;
import static dev.symo.actualgenerators.gametest.GearRigs.full;
import static dev.symo.actualgenerators.gametest.GearRigs.module;
import static dev.symo.actualgenerators.gametest.GearRigs.stand;

/**
 * The windows that are opened on an item. Such a window draws what is on the item, and the client knows of the item
 * only what a slot of the open window tells it: on 2026-12-28 a switch pressed in the window of a worn piece of the
 * Arc Suit changed the piece and not the picture, since no window has a slot for what is worn or in the off hand.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class ItemWindowTests {
    private static final String EMPTY = "empty";
    /** One more than the highest button any of these windows has with what the rig puts in it. */
    private static final int BUTTONS = 100;

    private ItemWindowTests() {
    }

    /** What a player's own game knows while a window is open: it was told everything before, and since then what the window's slots say. */
    private static final class Client implements ContainerSynchronizer {
        final Inventory inventory;
        final AbstractContainerMenu window;

        Client(GameTestHelper helper, ServerPlayer player, ServerPlayer viewer) {
            inventory = viewer.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                inventory.setItem(slot, player.getInventory().getItem(slot).copy());
            }
            AbstractContainerMenu open = player.containerMenu;
            window = open.getType().create(open.containerId, inventory, new RegistryFriendlyByteBuf(LogicPadTests.openedWith(player).copy(),
                    helper.getLevel().registryAccess(), ConnectionType.NEOFORGE));
            LogicPadTests.forgetSlots(player);
            open.setSynchronizer(this);
        }

        @Override
        public void sendInitialData(AbstractContainerMenu open, NonNullList<ItemStack> items, ItemStack carried, int[] data) {
            window.initializeContents(open.getStateId(), items.stream().map(ItemStack::copy).toList(), carried.copy());
            for (int index = 0; index < data.length; index++) {
                window.setData(index, data[index]);
            }
        }

        @Override
        public void sendSlotChange(AbstractContainerMenu open, int slot, ItemStack stack) {
            window.setItem(slot, open.getStateId(), stack.copy());
        }

        @Override
        public void sendCarriedChange(AbstractContainerMenu open, ItemStack stack) {
            window.setCarried(stack.copy());
        }

        @Override
        public void sendDataChange(AbstractContainerMenu open, int index, int value) {
            window.setData(index, value);
        }

        /** The places of the player's own inventory this game has another stack for than the server. */
        List<String> wrong(ServerPlayer player) {
            LogicPadTests.slotsTold(player).forEach(slot -> inventory.setItem(slot, player.getInventory().getItem(slot).copy()));
            List<String> wrong = new ArrayList<>();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                ItemStack there = player.getInventory().getItem(slot);
                if (!ItemStack.matches(there, inventory.getItem(slot))) {
                    wrong.add("slot " + slot + " (" + there.getItem() + ")");
                }
            }
            return wrong;
        }
    }

    /** An item with everything in it that a button of its window could be for. */
    static ItemStack readyFor(Item item) {
        ItemStack stack = new ItemStack(item);
        if (item instanceof Gear gear) {
            if (gear.takesCrystal()) {
                // The best one opens every slot of a tool.
                fitted(stack, full(GearRigs.DARMSTADTIUM));
            }
            for (GearModule module : gear.modules()) {
                if (gear.slotFor(stack, module(module)) >= 0) {
                    fitted(stack, module(module));
                }
            }
        } else if (item instanceof FilterItem) {
            FilterItem.setContents(stack, FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.IRON_INGOT))));
        } else if (item instanceof FluxCouplerItem) {
            FluxCouplerItem.slots(stack).setStackInSlot(FluxCouplerItem.SLOT_INPUT, full(GearRigs.LEAD));
        }
        return stack;
    }

    /** Opens the window of an item that lies in this slot of the player's, as a player does; false when it has none. */
    private static boolean open(GameTestHelper helper, ServerPlayer player, int slot, Item item) {
        player.getInventory().clearContent();
        player.getInventory().setItem(slot, readyFor(item));
        for (boolean crouching : new boolean[] {true, false}) {
            if (slot >= Inventory.INVENTORY_SIZE && slot != Inventory.SLOT_OFFHAND) {
                GearMenu.open(player, slot);
            } else {
                InteractionHand hand = slot == Inventory.SLOT_OFFHAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
                player.setShiftKeyDown(crouching);
                player.gameMode.useItem(player, helper.getLevel(), player.getItemInHand(hand), hand);
                player.setShiftKeyDown(false);
            }
            if (player.containerMenu != player.inventoryMenu) {
                return true;
            }
        }
        return false;
    }

    /** The places of the player's inventory the open window has no slot for: what changes there is not seen before it closes. */
    static List<Integer> untold(ServerPlayer player) {
        return IntStream.range(0, player.getInventory().getContainerSize()).filter(place -> player.containerMenu.slots.stream()
                .noneMatch(slot -> slot.container == player.getInventory() && slot.getContainerSlot() == place)).boxed().toList();
    }

    /**
     * Every button of the window of every item of ours, with the item in the main hand, in the off hand and, for a piece of
     * armour, worn: after the press and one pass of the window the player's own game has the item the server has.
     */
    @GameTest(template = EMPTY)
    public static void aPressInTheWindowOfAnItemIsSeenAtOnce(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper, "ag-presses");
        ServerPlayer viewer = LogicPadTests.testPlayer(helper, "ag-sees");
        stand(helper, player, new Vec3(1.5, 30, 1.5), new BlockPos(1, 60, 1));
        List<String> opened = new ArrayList<>();
        List<String> unseen = new ArrayList<>();
        for (var entry : ModItems.ITEMS.getEntries()) {
            Item item = entry.get();
            List<Integer> places = new ArrayList<>(List.of(player.getInventory().selected, Inventory.SLOT_OFFHAND));
            if (item instanceof ArmorItem piece && item instanceof Gear) {
                places.add(player.getInventory().items.size() + piece.getEquipmentSlot().getIndex());
            }
            for (int place : places) {
                if (!open(helper, player, place, item)) {
                    continue;
                }
                String name = entry.getId().getPath() + " in slot " + place;
                if (!untold(player).isEmpty()) {
                    unseen.add("whatever changes in the places " + untold(player) + " while the window of " + name + " is open");
                }
                Client client = new Client(helper, player, viewer);
                helper.assertValueEqual(client.wrong(player), List.of(), "the rig: what the client does not know when the window of " + name + " opens");
                int pressed = 0;
                for (int button = 0; button < BUTTONS; button++) {
                    ItemStack before = player.getInventory().getItem(place).copy();
                    if (!player.containerMenu.clickMenuButton(player, button)) {
                        continue;
                    }
                    pressed++;
                    if (ItemStack.matches(before, player.getInventory().getItem(place))) {
                        continue;
                    }
                    player.containerMenu.broadcastChanges();
                    List<String> wrong = client.wrong(player);
                    if (!wrong.isEmpty()) {
                        unseen.add("button " + button + " of " + name);
                    }
                    // The next button finds the item as the first did.
                    player.closeContainer();
                    open(helper, player, place, item);
                    client = new Client(helper, player, viewer);
                }
                helper.assertTrue(pressed > 0, "the rig: no button of the window of " + name + " takes a press");
                opened.add(name);
                player.closeContainer();
            }
        }
        helper.assertTrue(opened.size() >= 22, "the Filter, the Coupler, three tools and four pieces, in both hands and worn: " + opened);
        helper.assertTrue(unseen.isEmpty(), unseen.size() + " presses the player's own game never hears of: " + unseen);
        helper.succeed();
    }
}
