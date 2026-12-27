package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Two players and a pipe at one window of ours, at random: whatever they click, in whatever order, no item is made and
 * none is lost, and nobody gets a piece larger than a stack. A walker clicks each slot the ways somebody thought of; this
 * one finds the orders nobody did.
 *
 * <p>Everything happens in one tick, so no machine works meanwhile. The numbers come from a seed made of the window's name
 * and the round, so a red comes back; {@code -Prounds=50} plays longer, with other seeds each.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class RandomClickTests {
    private static final String EMPTY = "empty";
    /** How often each window is played, {@code -Prounds} on the command line. */
    static final int ROUNDS = Integer.getInteger("actualgenerators.rounds", 1);
    private static final int CLICKS = 1_200;
    /** After so many clicks both players get new things in their hands. */
    private static final int HAND = 120;
    /** What a click on nothing is sent as. */
    private static final int OUTSIDE = -999;

    private RandomClickTests() {
    }

    @GameTest(template = EMPTY, batch = "random_clicks")
    public static void noClickAtRandomMakesOrLosesAnItem(GameTestHelper helper) {
        List<ServerPlayer> players = List.of(LogicPadTests.testPlayer(helper, "ag-one"), LogicPadTests.testPlayer(helper, "ag-two"));
        players.forEach(player -> player.setPos(Vec3.atCenterOf(helper.absolutePos(MachineFrameworkTests.WINDOW_SPOT.above(2)))));
        List<String> windows = new ArrayList<>();
        List<String> wrong = new ArrayList<>();
        int[] did = {0};
        int clicks = MachineFrameworkTests.everyWindow(helper, players.getFirst(), windows, entity -> {
        }, (entity, name) -> {
            BlockPos clicked = name.startsWith("logic_pad") ? MachineFrameworkTests.WINDOW_SPOT.above() : MachineFrameworkTests.WINDOW_SPOT;
            int made = 0;
            for (int round = 0; round < ROUNDS; round++) {
                Play play = new Play(helper, players, name, round) {
                    @Override
                    void open(ServerPlayer player) {
                        ItemStack held = player.getMainHandItem();
                        // With an empty hand, as nothing in it may go first.
                        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                        LogicPadTests.rightClick(helper, player, clicked, false);
                        player.setItemInHand(InteractionHand.MAIN_HAND, held);
                    }
                };
                // The block behind a pad is not in the pad's window.
                play.block = helper.absolutePos(clicked);
                play.pipes = !name.startsWith("logic_pad");
                play.reload = () -> Saves.reload(helper, clicked);
                String what = play.run(CLICKS);
                made += play.made;
                did[0] += play.did;
                if (what != null) {
                    wrong.add(what);
                    break;
                }
                Saves.survivesASave(helper, name, helper.getBlockEntity(clicked));
            }
            return made;
        });
        report(helper, "every window", windows, clicks, did[0], wrong);
        helper.assertTrue(windows.size() > 20, "the walk opened the windows: " + windows.size());
        helper.succeed();
    }

    /** The same in the windows of things held in the hand, whose slots are written into the item itself. */
    @GameTest(template = EMPTY, batch = "random_clicks")
    public static void noClickAtRandomInAnItemsWindowMakesOrLosesAnItem(GameTestHelper helper) {
        List<String> windows = new ArrayList<>();
        List<String> wrong = new ArrayList<>();
        int clicks = 0;
        int did = 0;
        for (var entry : ModItems.ITEMS.getEntries()) {
            for (boolean crouching : new boolean[] {false, true}) {
                ServerPlayer player = LogicPadTests.testPlayer(helper, "ag-holder");
                player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 3, 1))));
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(entry.get()));
                GearRigs.useInTheAir(helper, player, crouching);
                if (player.containerMenu == player.inventoryMenu) {
                    continue;
                }
                String name = entry.getId().getPath() + (crouching ? " crouched" : "");
                windows.add(name);
                for (int round = 0; round < ROUNDS; round++) {
                    Play play = new Play(helper, List.of(player), name, round) {
                        @Override
                        void open(ServerPlayer one) {
                            // Whatever the clicks did with it, it comes back into the hand it is used from.
                            Inventory bag = one.getInventory();
                            for (int slot = 0; slot < bag.getContainerSize(); slot++) {
                                if (bag.getItem(slot).is(entry.get()) && slot != bag.selected) {
                                    ItemStack thing = bag.getItem(slot);
                                    bag.setItem(slot, one.getMainHandItem());
                                    bag.setItem(bag.selected, thing);
                                    break;
                                }
                            }
                            GearRigs.useInTheAir(helper, one, crouching);
                        }
                    };
                    play.held = new ItemStack(entry.get());
                    String what = play.run(CLICKS);
                    clicks += play.made;
                    did += play.did;
                    if (what != null) {
                        wrong.add(what);
                        break;
                    }
                }
                player.closeContainer();
            }
        }
        report(helper, "every item's window", windows, clicks, did, wrong);
        helper.assertTrue(windows.size() >= 9, "the Filter, the Flux Coupler and the seven tools and pieces have windows: " + windows);
        helper.succeed();
    }

    private static void report(GameTestHelper helper, String what, List<String> windows, int clicks, int did, List<String> wrong) {
        ActualGenerators.LOGGER.info("[random] {}: {} clicks in {} windows, {} of them moved something, {} went wrong", what, clicks, windows.size(),
                did, wrong.size());
        wrong.forEach(line -> ActualGenerators.LOGGER.info("[random] {}", line));
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " of " + windows.size() + " windows make or lose something, each in the log as [random]; the first: "
                + (wrong.isEmpty() ? "" : wrong.getFirst().substring(0, Math.min(500, wrong.getFirst().length()))));
        helper.assertTrue(did > clicks / 8, "clicks move things: " + did + " of " + clicks);
    }

    /** One window, played for a while. */
    private abstract static class Play {
        private final GameTestHelper helper;
        private final List<ServerPlayer> players;
        private final String name;
        private final long seed;
        private final RandomSource random;
        /** What the last clicks were, oldest first. */
        private final Deque<String> last = new ArrayDeque<>();
        /** What a pipe holds between taking it out and putting it in. */
        private final List<ItemStack> pipe = new ArrayList<>();
        /** What lay on the floor and was taken off it, item by item. */
        private Tally swept = new Tally();
        private List<Item> kinds = List.of();
        private BlockPos block;
        private boolean pipes;
        private Runnable reload;
        /** The thing whose window this is, for a window without a block. */
        private ItemStack held = ItemStack.EMPTY;
        private int made;
        /** Clicks after which something lay elsewhere. */
        private int did;
        /** What a face said it would hand out and did not. */
        private String brokenWord;
        /** The window the block's things are counted by, and the block entity it was made for. */
        private AbstractContainerMenu counter;
        private BlockEntity counted;

        Play(GameTestHelper helper, List<ServerPlayer> players, String name, int round) {
            this.helper = helper;
            this.players = players;
            this.name = name;
            this.seed = name.hashCode() * 31L + round;
            this.random = RandomSource.create(seed);
        }

        abstract void open(ServerPlayer player);

        /** Null, or what went wrong and the clicks before it. */
        String run(int clicks) {
            Tally before = new Tally();
            ServerPlayer first = players.getFirst();
            if (first.containerMenu == first.inventoryMenu) {
                // The round before this one closed it.
                open(first);
            }
            if (first.containerMenu.slots.isEmpty()) {
                return null;
            }
            Class<?> theirs = first.containerMenu.getClass();
            helper.assertTrue(first.containerMenu != first.inventoryMenu, "the rig: the window of " + name + " does not open again");
            for (int click = 0; click < clicks; click++) {
                if (click % HAND == 0) {
                    // What lies there already, from the block before this one, is nobody's here.
                    sweep();
                    swept = new Tally();
                    fill();
                    before = count();
                }
                for (ServerPlayer player : players) {
                    // The server closes a window that is no longer good at the player's next tick; a button may have opened another.
                    if (player.containerMenu.getClass() != theirs || !player.containerMenu.stillValid(player)) {
                        player.closeContainer();
                        open(player);
                    }
                }
                ServerPlayer player = players.get(random.nextInt(players.size()));
                String what;
                try {
                    what = step(player, player.containerMenu);
                } catch (RuntimeException thrown) {
                    return failed(click, "threw " + (thrown.getCause() == null ? thrown : thrown.getCause()));
                }
                last.addLast(what);
                if (last.size() > 8) {
                    last.removeFirst();
                }
                made++;
                Tally now = count();
                if (!now.equals(before)) {
                    // Something may lie on the floor by now; it is looked for only when something is missing.
                    sweep();
                    now = count();
                }
                if (now.tooLarge() != null) {
                    return failed(click, now.tooLarge());
                }
                if (brokenWord != null) {
                    return failed(click, brokenWord);
                }
                if (!now.equals(before)) {
                    return failed(click, now.since(before));
                }
            }
            players.forEach(ServerPlayer::closeContainer);
            sweep();
            Tally now = count();
            return now.equals(before) ? null : failed(clicks, "after the windows closed " + now.since(before));
        }

        private String failed(int click, String what) {
            return name + ", seed " + seed + ", click " + click + ": " + what + "; the last: " + String.join(" | ", last);
        }

        /** A click of the game, and whether anything lies elsewhere in the window or in the hand after it. */
        private void click(AbstractContainerMenu window, int slot, int button, ClickType type, ServerPlayer player) {
            int before = look(window);
            window.clicked(slot, button, type, player);
            did += look(window) != before ? 1 : 0;
        }

        private static int look(AbstractContainerMenu window) {
            int seen = window.getCarried().getItem().hashCode() * 31 + window.getCarried().getCount();
            for (Slot slot : window.slots) {
                seen = (seen * 31 + slot.getItem().getItem().hashCode()) * 31 + slot.getItem().getCount();
            }
            return seen;
        }

        private String step(ServerPlayer player, AbstractContainerMenu window) {
            String who = players.indexOf(player) + " ";
            int slot = somewhere(player, window);
            String at = " on " + slot;
            int chance = random.nextInt(100);
            if (chance < 30) {
                int button = random.nextInt(2);
                if (random.nextInt(25) == 0) {
                    click(window, OUTSIDE, button, ClickType.PICKUP, player);
                    return who + (button == 0 ? "left" : "right") + " outside";
                }
                click(window, slot, button, ClickType.PICKUP, player);
                return who + (button == 0 ? "left" : "right") + at;
            }
            if (chance < 45) {
                click(window, slot, random.nextInt(2), ClickType.QUICK_MOVE, player);
                return who + "shift" + at;
            }
            if (chance < 57) {
                int key = random.nextInt(5) == 0 ? Inventory.SLOT_OFFHAND : random.nextInt(9);
                click(window, slot, key, ClickType.SWAP, player);
                return who + "key " + key + at;
            }
            if (chance < 62) {
                int button = random.nextInt(2);
                click(window, slot, button, ClickType.THROW, player);
                return who + (button == 0 ? "Q" : "ctrl Q") + at;
            }
            if (chance < 68) {
                click(window, slot, random.nextInt(2), ClickType.PICKUP_ALL, player);
                return who + "double" + at;
            }
            if (chance < 76) {
                int kind = random.nextInt(2);
                click(window, OUTSIDE, AbstractContainerMenu.getQuickcraftMask(0, kind), ClickType.QUICK_CRAFT, player);
                StringBuilder over = new StringBuilder();
                for (int touched = 0; touched < 1 + random.nextInt(6); touched++) {
                    int next = somewhere(player, window);
                    over.append(' ').append(next);
                    click(window, next, AbstractContainerMenu.getQuickcraftMask(1, kind), ClickType.QUICK_CRAFT, player);
                }
                click(window, OUTSIDE, AbstractContainerMenu.getQuickcraftMask(2, kind), ClickType.QUICK_CRAFT, player);
                return who + (kind == 0 ? "drag over" : "right drag over") + over;
            }
            if (chance < 79) {
                // Half a drag, or one no client sends. In its middle the game itself looks for the slot, so there is one.
                int button = random.nextInt(12);
                int over = AbstractContainerMenu.getQuickcraftHeader(button) != 1 && random.nextInt(3) == 0 ? OUTSIDE : slot;
                click(window, over, button, ClickType.QUICK_CRAFT, player);
                return who + "drag " + button + " on " + over;
            }
            if (chance < 81) {
                ClickType type = List.of(ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.PICKUP_ALL).get(random.nextInt(3));
                click(window, -1, random.nextInt(2), type, player);
                return who + type + " on -1";
            }
            if (chance < 85) {
                int button = random.nextInt(4) == 0 ? random.nextInt() : random.nextInt(160);
                window.clickMenuButton(player, button);
                return who + "button " + button;
            }
            if (chance < 87) {
                window.broadcastChanges();
                return who + "a tick's look";
            }
            if (chance < 89) {
                Inventory bag = player.getInventory();
                bag.selected = random.nextInt(Inventory.getSelectionSize());
                return who + "holds " + bag.selected;
            }
            if (chance < 90) {
                ItemStack main = player.getMainHandItem();
                player.setItemInHand(InteractionHand.MAIN_HAND, player.getOffhandItem());
                player.setItemInHand(InteractionHand.OFF_HAND, main);
                return who + "F";
            }
            if (chance < 91) {
                player.closeContainer();
                return who + "closes";
            }
            if (chance < 92 && reload != null) {
                reload.run();
                return "the chunk comes back";
            }
            return pipes ? pipe() : who + "waits";
        }

        /** A slot of the window, as often one of the block's as one of the player's. */
        private int somewhere(ServerPlayer player, AbstractContainerMenu window) {
            int slot = random.nextInt(window.slots.size());
            for (int again = 0; again < 3 && random.nextBoolean() && window.getSlot(slot).container == player.getInventory(); again++) {
                slot = random.nextInt(window.slots.size());
            }
            return slot;
        }

        /** What a hopper, a pipe or a pad does at any face of the block while the window is open. */
        private String pipe() {
            Direction side = random.nextInt(7) == 0 ? null : Direction.getRandom(random);
            IItemHandler handler = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, block, side);
            if (handler == null || handler.getSlots() == 0) {
                return "no pipe at " + side;
            }
            int slot = random.nextInt(handler.getSlots());
            if (random.nextBoolean() || pipe.isEmpty()) {
                int most = 1 + random.nextInt(200);
                ItemStack planned = handler.extractItem(slot, most, true);
                ItemStack taken = handler.extractItem(slot, most, false);
                if (!ItemStack.matches(planned, taken)) {
                    brokenWord = "a pipe was promised " + planned + " and got " + taken;
                }
                if (!taken.isEmpty()) {
                    pipe.add(taken);
                }
                return "pipe takes " + taken + " from " + slot + " at " + side;
            }
            int which = random.nextInt(pipe.size());
            ItemStack giving = pipe.get(which);
            String what = "pipe gives " + giving + " to " + slot + " at " + side;
            ItemStack left = handler.insertItem(slot, giving, false);
            pipe.set(which, left);
            pipe.removeIf(ItemStack::isEmpty);
            return what;
        }

        /** New things for everybody: what the slots of this window take, and what they do not. */
        private void fill() {
            if (kinds.isEmpty()) {
                kinds = kinds(players.getFirst());
            }
            for (ServerPlayer player : players) {
                Inventory bag = player.getInventory();
                if (held.isEmpty()) {
                    bag.clearContent();
                }
                for (int slot = 0; slot < bag.items.size(); slot++) {
                    boolean itsWindow = !held.isEmpty() && ItemStack.isSameItem(bag.getItem(slot), held);
                    if (itsWindow) {
                        continue;
                    }
                    ItemStack stack = random.nextInt(3) == 0 ? ItemStack.EMPTY : new ItemStack(kinds.get(random.nextInt(kinds.size())));
                    stack.setCount(stack.isEmpty() ? 0 : 1 + random.nextInt(stack.getMaxStackSize()));
                    bag.setItem(slot, stack);
                }
            }
        }

        private List<Item> kinds(ServerPlayer player) {
            if (player.containerMenu == player.inventoryMenu) {
                open(player);
            }
            Set<Item> found = new LinkedHashSet<>(List.of(Items.COBBLESTONE, Items.ENDER_PEARL, Items.DIAMOND_SWORD, Items.ENCHANTED_BOOK,
                    Items.WATER_BUCKET, Items.BUCKET));
            for (Slot slot : player.containerMenu.slots) {
                if (slot.container == player.getInventory()) {
                    continue;
                }
                found.add(MachineFrameworkTests.somethingFor(slot).getItem());
                for (var entry : ModItems.ITEMS.getEntries()) {
                    if (slot.mayPlace(new ItemStack(entry.get()))) {
                        found.add(entry.get());
                    }
                }
            }
            return List.copyOf(found);
        }

        private void sweep() {
            AABB around = new AABB(players.getFirst().blockPosition()).inflate(8);
            for (ItemEntity dropped : helper.getLevel().getEntitiesOfClass(ItemEntity.class, around)) {
                swept.addPiece(dropped.getItem(), "on the floor");
                dropped.discard();
            }
        }

        private Tally count() {
            Tally all = new Tally(swept);
            for (ServerPlayer player : players) {
                Inventory bag = player.getInventory();
                for (int slot = 0; slot < bag.getContainerSize(); slot++) {
                    all.addPiece(bag.getItem(slot), "in the inventory");
                }
                all.addPiece(player.containerMenu.getCarried(), "on the cursor");
            }
            pipe.forEach(all::add);
            if (block != null) {
                ofTheBlock(all);
            }
            return all;
        }

        /** What the block holds, by a window of its own: a player's may be closed, or an old one. */
        private void ofTheBlock(Tally all) {
            BlockEntity entity = helper.getLevel().getBlockEntity(block);
            if (entity != counted) {
                ServerPlayer looking = players.getFirst();
                MenuProvider opens = entity instanceof LogicPadBlockEntity pad
                        ? new LogicPadMenu.Opener(pad, Arrays.stream(Direction.values()).filter(side -> pad.face(side) != null).findFirst().orElseThrow())
                        : (MenuProvider) entity;
                counter = opens.createMenu(0, looking.getInventory(), looking);
                counted = entity;
            }
            for (Slot slot : counter.slots) {
                if (!(slot.container instanceof Inventory)) {
                    all.add(slot.getItem());
                }
            }
            IFluidHandler tanks = pipes ? helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, block, null) : null;
            for (int tank = 0; tanks != null && tank < tanks.getTanks(); tank++) {
                all.add(tanks.getFluidInTank(tank));
            }
        }
    }
}
