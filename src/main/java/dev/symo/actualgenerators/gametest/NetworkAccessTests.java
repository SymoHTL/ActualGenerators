package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadSummary;
import dev.symo.actualgenerators.logistics.Teams;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Nobody gets at a block that is on a network they are not part of. Every click a player can make on a linked pad and
 * a linked Energy Injector, by somebody the network does not let in, and by its owner to see that the click does
 * something. Taking one down is breaking it, and that is a claim's to forbid: the network does not stop it.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class NetworkAccessTests {
    private static final String PLATFORM = "platform";

    private NetworkAccessTests() {
    }

    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aStrangersClicksDoNothingToAPad(GameTestHelper helper) {
        LogicPadTests.barrel(helper, LogicPadTests.SOURCE);
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        ServerPlayer owner = LogicPadTests.testPlayer(helper, "access_owner");
        LogicPadTests.pad(helper, LogicPadTests.SOURCE_PAD, net.minecraft.core.Direction.NORTH);
        manager.join(LogicPadTests.face(helper, LogicPadTests.SOURCE_PAD), manager.create("Mine alone", helper.getLevel().dimension(), owner));
        // The Wrench takes a pad off, crouched or not, and a second pad goes on another face of the same spot.
        clicked(helper, owner, LogicPadTests.SOURCE_PAD, Set.of(ModItems.WRENCH.get()), Set.of(ModItems.WRENCH.get()), 6);
    }

    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aStrangersClicksDoNothingToAnInjector(GameTestHelper helper) {
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        ServerPlayer owner = LogicPadTests.testPlayer(helper, "access_owner");
        helper.setBlock(LogicPadTests.INJECTOR, ModBlocks.ENERGY_INJECTOR.get());
        manager.joinInjector(LogicPadTests.injector(helper), manager.create("Mine alone", helper.getLevel().dimension(), owner));
        clicked(helper, owner, LogicPadTests.INJECTOR, Set.of(), Set.of(ModItems.WRENCH.get()), 6);
    }

    /** Whoever is put off a network while their Energy Injector's chunk is away has it off the network when the chunk is back, as their pads. */
    @GameTest(template = PLATFORM)
    public static void anInjectorOfSomebodyPutOffWhileItWasAwayGoesToo(GameTestHelper helper) {
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        ServerPlayer owner = LogicPadTests.testPlayer(helper, "access_owner");
        ServerPlayer guest = LogicPadTests.testPlayer(helper, "access_guest");
        UUID network = manager.create("With a guest", helper.getLevel().dimension(), owner);
        manager.invite(network, owner, guest.getUUID(), "access_guest");
        helper.setBlock(LogicPadTests.INJECTOR, ModBlocks.ENERGY_INJECTOR.get());
        LogicPadTests.injector(helper).setPlacer(guest.getUUID());
        manager.joinInjector(LogicPadTests.injector(helper), network, guest);
        Saves.reload(helper, LogicPadTests.INJECTOR);
        // A block entity hears that it is in the world a tick after it is.
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertValueEqual(LogicPadTests.injector(helper).networkId(), network, "the rig: the network of a guest's injector that was away");
                    Saves.reload(helper, LogicPadTests.INJECTOR, saved -> helper.assertTrue(manager.removeMember(network, owner, guest.getUUID()),
                            "the rig: the owner puts the guest off"));
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(LogicPadTests.injector(helper).networkId() == null, "the injector of somebody who was put off still feeds the network");
                    manager.delete(network, owner);
                })
                .thenSucceed();
    }

    /** Every item of ours and the game's that is no block, fluid or egg, and the bare hand; crouched and not. */
    private static void clicked(GameTestHelper helper, ServerPlayer owner, BlockPos at, Set<Item> takesDown, Set<Item> takesDownCrouched, int least) {
        ServerPlayer stranger = LogicPadTests.testPlayer(helper, "access_stranger");
        List<ItemStack> items = new ArrayList<>();
        items.add(ItemStack.EMPTY);
        for (Item item : BuiltInRegistries.ITEM) {
            String from = BuiltInRegistries.ITEM.getKey(item).getNamespace();
            boolean ours = from.equals(ActualGenerators.MODID);
            if (ours && item != ModItems.LOGIC_PAD.get()
                    || from.equals("minecraft") && !(item instanceof BlockItem || item instanceof BucketItem || item instanceof SpawnEggItem)) {
                items.add(new ItemStack(item));
            }
        }
        // What somebody it lets in copied here, and a tool that goes on where the stranger's own network is.
        ItemStack card = new ItemStack(ModItems.CONFIG_CARD.get());
        owner.setItemInHand(InteractionHand.MAIN_HAND, card);
        LogicPadTests.rightClick(helper, owner, at, true);
        helper.assertTrue(!card.isComponentsPatchEmpty(), "the rig: its owner copies it");
        items.add(card.copy());
        ItemStack tool = new ItemStack(ModItems.LINKING_TOOL.get());
        tool.set(ModDataComponents.LAST_NETWORK.get(), LogicPadTests.manager(helper).create("Another", helper.getLevel().dimension(), stranger));
        items.add(tool);
        List<String> wrong = new ArrayList<>();
        List<String> owners = new ArrayList<>();
        for (ItemStack item : items) {
            for (boolean crouched : new boolean[]{false, true}) {
                if ((crouched ? takesDownCrouched : takesDown).contains(item.getItem())) {
                    continue;
                }
                String what = named(item, crouched);
                String done = click(helper, stranger, at, item, crouched);
                if (done != null) {
                    wrong.add(what + " " + done);
                }
                if (click(helper, owner, at, item, crouched) != null) {
                    owners.add(what);
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), "somebody the network does not let in, with " + String.join("; ", wrong.subList(0, Math.min(8, wrong.size()))));
        helper.assertTrue(owners.size() >= least, "the rig: the clicks that do something for its owner: " + owners);
        helper.succeed();
    }

    /** What a click did: null for nothing. Whatever it did to the block is undone. */
    private static String click(GameTestHelper helper, ServerPlayer player, BlockPos at, ItemStack item, boolean crouched) {
        BlockState stood = helper.getBlockState(at);
        CompoundTag before = saved(helper, at);
        player.setItemInHand(InteractionHand.MAIN_HAND, item.copy());
        LogicPadTests.rightClick(helper, player, at, crouched);
        boolean opened = player.containerMenu != player.inventoryMenu;
        player.closeContainer();
        // What one of ours read off the block; a Flint and Steel only wears, and a block of ours was laid beside it.
        ItemStack held = player.getMainHandItem();
        boolean read = held.is(item.getItem()) && !ItemStack.isSameItemSameComponents(held, item)
                && BuiltInRegistries.ITEM.getKey(held.getItem()).getNamespace().equals(ActualGenerators.MODID)
                && !listsItsKindAlone(held, stood);
        boolean turned = helper.getBlockState(at) != stood;
        boolean changed = turned || !before.equals(saved(helper, at));
        if (changed) {
            helper.getLevel().setBlock(helper.absolutePos(at), stood, 2);
            helper.getBlockEntity(at).loadWithComponents(before, helper.getLevel().registryAccess());
        }
        helper.setBlock(at.above(), Blocks.AIR);
        return turned ? "turned it into " + helper.getBlockState(at) : changed ? "changed what it keeps" : opened ? "opened a window" : read ? "has it on the item now" : null;
    }

    /** A Filter lists which block it is, as anyone sees, and nothing of what that keeps. */
    private static boolean listsItsKindAlone(ItemStack held, BlockState stood) {
        return held.is(ModItems.FILTER.get())
                && FilterItem.contents(held).entries().equals(List.of(FilterContents.Entry.ofItem(new ItemStack(stood.getBlock()))));
    }

    // ------------------------------------------------------------------ a network that was lost

    /** Alone: which mod answers for teams is one thing for the whole server. */
    private static final String LOST = "network_lost_doors";
    /** What a block keeps of the network it is on. */
    private static final List<String> OF_THE_NETWORK = List.of("Network", "NetworkName", "NetworkColour", "NetworkHome", "NetworkX", "NetworkY", "NetworkZ",
            "NetworkReach", "NetworkUnbound");

    /**
     * A pad whose network is not in the list any more (the list was lost, or is older than the chunk) is on none for whoever placed
     * it, their team and an operator: every click of theirs does what it does on a pad on no network. For anybody else it stays
     * another's. Mutation: a door asks for the network's number alone.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 400, batch = LOST)
    public static void aPadWhoseNetworkWasLostIsOnNoneForItsOwn(GameTestHelper helper) {
        LogicPadTests.barrel(helper, LogicPadTests.SOURCE);
        LogicPadTests.pad(helper, LogicPadTests.SOURCE_PAD, Direction.NORTH);
        ServerPlayer placer = LogicPadTests.testPlayer(helper, "lost_placer");
        LogicPadTests.face(helper, LogicPadTests.SOURCE_PAD).setPlacer(placer.getUUID());
        lostAndFree(helper, placer, LogicPadTests.SOURCE_PAD, 8);
    }

    /** The same for an Energy Injector, which also asks the network before an upgrade, a card or the Wrench does anything to it. */
    @GameTest(template = PLATFORM, timeoutTicks = 400, batch = LOST)
    public static void anInjectorWhoseNetworkWasLostIsOnNoneForItsOwn(GameTestHelper helper) {
        helper.setBlock(LogicPadTests.INJECTOR, ModBlocks.ENERGY_INJECTOR.get());
        ServerPlayer placer = LogicPadTests.testPlayer(helper, "lost_placer");
        LogicPadTests.injector(helper).setPlacer(placer.getUUID());
        lostAndFree(helper, placer, LogicPadTests.INJECTOR, 8);
    }

    private static void lostAndFree(GameTestHelper helper, ServerPlayer placer, BlockPos at, int least) {
        ServerPlayer mate = LogicPadTests.testPlayer(helper, "lost_mate");
        CompoundTag free = saved(helper, at);
        CompoundTag lost = onALostNetwork(helper, placer, at);
        Teams.Book together = new Teams.Book() {
            private final Set<UUID> team = Set.of(placer.getUUID(), mate.getUUID());

            @Override
            public boolean canTell() {
                return true;
            }

            @Override
            public boolean together(UUID one, UUID other) {
                return team.contains(one) && team.contains(other);
            }
        };
        List<ItemStack> items = new ArrayList<>();
        items.add(ItemStack.EMPTY);
        for (Item item : BuiltInRegistries.ITEM) {
            if (BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(ActualGenerators.MODID) && !(item instanceof BlockItem || item instanceof BucketItem)) {
                items.add(new ItemStack(item));
            }
        }
        // A card with settings on it, and a Linking Tool that was used before.
        ItemStack card = new ItemStack(ModItems.CONFIG_CARD.get());
        load(helper, at, free);
        placer.setItemInHand(InteractionHand.MAIN_HAND, card);
        LogicPadTests.rightClick(helper, placer, at, true);
        helper.assertTrue(!card.isComponentsPatchEmpty(), "the rig: a block on no network is copied");
        items.add(card.copy());

        Map<String, ServerPlayer> theirs = new LinkedHashMap<>();
        theirs.put("who placed it", placer);
        theirs.put("their team mate", mate);
        theirs.put("an operator", LogicPadTests.testPlayer(helper, "lost_operator", 2));
        ServerPlayer stranger = LogicPadTests.testPlayer(helper, "lost_stranger");
        List<String> wrong = new ArrayList<>();
        var steps = helper.startSequence();
        for (var viewer : theirs.entrySet()) {
            // Each in a tick of their own: the tool and the card are answered a few times a tick.
            steps.thenExecuteAfter(1, () -> under(together, () -> {
                List<String> different = new ArrayList<>();
                Map<Boolean, String> bareHand = new HashMap<>();
                int does = 0;
                for (ItemStack item : items) {
                    for (boolean crouched : new boolean[]{false, true}) {
                        String onNone = did(helper, viewer.getValue(), at, free, item, crouched);
                        String onLost = did(helper, viewer.getValue(), at, lost, item, crouched);
                        does += onNone.equals(NOTHING) ? 0 : 1;
                        String instead = onNone.equals(onLost) ? NOTHING : onLost + " and not " + onNone;
                        // Whatever the block does by itself is told once, for the bare hand.
                        if (item.isEmpty()) {
                            bareHand.put(crouched, instead);
                        }
                        if (!instead.equals(NOTHING) && (item.isEmpty() || !instead.equals(bareHand.get(crouched)))) {
                            different.add(different.isEmpty() ? named(item, crouched) + " (" + instead + ")" : named(item, crouched));
                        }
                    }
                }
                if (does < least) {
                    wrong.add("the rig: only " + does + " clicks do anything");
                }
                if (!different.isEmpty()) {
                    wrong.add(viewer.getKey() + ", with " + String.join("; ", different));
                }
            }));
        }
        steps.thenExecuteAfter(1, () -> under(together, () -> {
            load(helper, at, lost);
            if (helper.getBlockEntity(at) instanceof LogicPadBlockEntity pads) {
                // A look alone, as the tooltip in the world has it.
                for (ServerPlayer viewer : List.of(placer, mate, stranger)) {
                    boolean foreign = PadSummary.of(pads, viewer).pads().getFirst().foreign();
                    if (foreign != (viewer == stranger)) {
                        wrong.add(viewer.getGameProfile().getName() + " looks at it and is told that it is " + (foreign ? "another's" : "theirs"));
                    }
                }
                if (!lost.equals(saved(helper, at))) {
                    wrong.add("a look alone took it off its network");
                }
            }
            for (ItemStack item : items) {
                for (boolean crouched : new boolean[]{false, true}) {
                    if (item.is(ModItems.WRENCH.get())) {
                        continue;
                    }
                    load(helper, at, lost);
                    String done = click(helper, stranger, at, item, crouched);
                    if (done != null) {
                        wrong.add("a stranger with " + named(item, crouched) + " " + done);
                    }
                }
            }
        })).thenExecute(() -> {
            String all = String.join(" | ", wrong);
            helper.assertTrue(wrong.isEmpty(), "on a block whose network was lost: " + all.substring(0, Math.min(900, all.length())));
        }).thenSucceed();
    }

    private static final String NOTHING = "nothing";

    /** All a player sees of a click: the window, what is said over the hotbar, what is in the hand and what the block is and keeps now. */
    private static String did(GameTestHelper helper, ServerPlayer player, BlockPos at, CompoundTag was, ItemStack item, boolean crouched) {
        BlockState stood = helper.getBlockState(at);
        load(helper, at, was);
        int heard = LogicPadTests.heard(player).size();
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, item.copy());
        LogicPadTests.rightClick(helper, player, at, crouched);
        if (!crouched && item.has(ModDataComponents.PAD_CONFIG.get())) {
            // The client asks which pads are meant, and this is its answer.
            ConfigCardItem.applyPad(player, helper.absolutePos(at), Direction.NORTH, false);
        }
        List<String> done = new ArrayList<>();
        if (player.containerMenu != player.inventoryMenu) {
            done.add("opened " + player.containerMenu.getClass().getSimpleName());
        }
        player.closeContainer();
        List<String> told = LogicPadTests.heard(player);
        if (told.size() > heard) {
            done.add("said " + told.subList(heard, told.size()).stream().map(key -> key.substring(key.indexOf("actualgenerators.") + "actualgenerators.".length())).toList());
        }
        if (!ItemStack.matches(player.getMainHandItem(), item)) {
            done.add("changed the hand");
        }
        if (helper.getBlockState(at) != stood) {
            done.add("turned it");
        } else if (!settings(was).equals(settings(saved(helper, at)))) {
            done.add("changed what it keeps");
        }
        helper.getLevel().setBlock(helper.absolutePos(at), stood, 2);
        helper.setBlock(at.above(), Blocks.AIR);
        helper.killAllEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class);
        return done.isEmpty() ? NOTHING : String.join(" and ", done);
    }

    /** What is saved of the block, on a network that is taken off the list behind its back. */
    private static CompoundTag onALostNetwork(GameTestHelper helper, ServerPlayer owner, BlockPos at) {
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        UUID network = manager.create("Lost", helper.getLevel().dimension(), owner);
        boolean pad = helper.getBlockEntity(at) instanceof LogicPadBlockEntity;
        if (pad) {
            manager.join(LogicPadTests.face(helper, at), network);
        } else {
            manager.joinInjector(LogicPadTests.injectorAt(helper, at), network);
        }
        CompoundTag on = saved(helper, at);
        if (pad) {
            manager.leave(LogicPadTests.face(helper, at));
        } else {
            manager.leaveInjector(LogicPadTests.injectorAt(helper, at));
        }
        manager.delete(network, owner);
        if (settings(on).equals(on)) {
            throw new GameTestAssertException("the rig: the block keeps which network it is on");
        }
        return on;
    }

    /** What a block keeps but for its network, the pads of a block being a list or a map of such. */
    private static CompoundTag settings(CompoundTag saved) {
        CompoundTag settings = saved.copy();
        OF_THE_NETWORK.forEach(settings::remove);
        for (String key : List.copyOf(settings.getAllKeys())) {
            if (settings.get(key) instanceof CompoundTag inner) {
                settings.put(key, settings(inner));
            } else if (settings.get(key) instanceof net.minecraft.nbt.ListTag list) {
                net.minecraft.nbt.ListTag stripped = new net.minecraft.nbt.ListTag();
                list.forEach(each -> stripped.add(each instanceof CompoundTag inner ? settings(inner) : each.copy()));
                settings.put(key, stripped);
            }
        }
        return settings;
    }

    private static void load(GameTestHelper helper, BlockPos at, CompoundTag saved) {
        helper.getBlockEntity(at).loadWithComponents(saved.copy(), helper.getLevel().registryAccess());
    }

    private static void under(Teams.Book book, Runnable check) {
        Teams.Book before = Teams.open(book);
        try {
            check.run();
        } finally {
            Teams.open(before);
        }
    }

    private static String named(ItemStack item, boolean crouched) {
        return BuiltInRegistries.ITEM.getKey(item.getItem()).getPath() + (item.isComponentsPatchEmpty() ? "" : " with something on it") + (crouched ? ", crouched" : "");
    }

    private static CompoundTag saved(GameTestHelper helper, BlockPos at) {
        return helper.getBlockEntity(at).saveWithoutMetadata(helper.getLevel().registryAccess());
    }
}
