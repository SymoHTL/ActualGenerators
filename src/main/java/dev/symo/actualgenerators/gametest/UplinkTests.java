package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FluxCouplerItem;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.item.gear.Gear;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.GearModules;
import dev.symo.actualgenerators.item.gear.GearPower;
import dev.symo.actualgenerators.item.gear.GearStats;
import dev.symo.actualgenerators.item.gear.Uplink;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkReach;
import dev.symo.actualgenerators.logistics.LinkedPlace;
import dev.symo.actualgenerators.logistics.Sharing;
import dev.symo.actualgenerators.logistics.Teams;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.menu.EnergyInjectorMenu;
import dev.symo.actualgenerators.menu.GearMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.NetworkPickerMenu;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.menu.UplinkStatus;
import dev.symo.actualgenerators.menu.WindowAnswer;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.stats.Subject;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static dev.symo.actualgenerators.gametest.GearRigs.DARMSTADTIUM;
import static dev.symo.actualgenerators.gametest.GearRigs.LEAD;
import static dev.symo.actualgenerators.gametest.GearRigs.NICKEL;
import static dev.symo.actualgenerators.gametest.GearRigs.crystal;
import static dev.symo.actualgenerators.gametest.GearRigs.fitted;
import static dev.symo.actualgenerators.gametest.GearRigs.module;
import static dev.symo.actualgenerators.gametest.LogicPadTests.injectorAt;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;

/**
 * The Uplink Module: the tool in the hand charges itself out of the Energy Injectors of its player's networks. Whose
 * they are, from where, how much, and what the window says while nothing comes.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class UplinkTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String ARENA = "arena";
    private static final BlockPos INJECTOR = new BlockPos(3, 2, 3);

    private UplinkTests() {
    }

    // ---- the rigs

    /** An empty tool with an Uplink. */
    private static ItemStack uplinked(int grade, long energy) {
        return fitted(ModItems.TUNING_DRILL.toStack(), crystal(grade, energy), module(GearModule.UPLINK));
    }

    private static UUID network(GameTestHelper helper, @Nullable ServerPlayer owner, EnergyInjectorBlockEntity... injectors) {
        UUID network = manager(helper).create("Up " + UUID.randomUUID().toString().substring(0, 8), helper.getLevel().dimension(), owner);
        for (EnergyInjectorBlockEntity injector : injectors) {
            manager(helper).joinInjector(injector, network);
        }
        return network;
    }

    private static ServerPlayer standing(GameTestHelper helper, Vec3 at, ItemStack tool) {
        ServerPlayer player = testPlayer(helper);
        player.setPos(helper.absoluteVec(at));
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        return player;
    }

    private static ServerPlayer beside(GameTestHelper helper, BlockPos injector, ItemStack tool) {
        return standing(helper, injector.getCenter().add(0, 1, 0), tool);
    }

    private static void invite(GameTestHelper helper, UUID network, ServerPlayer owner, ServerPlayer guest) {
        helper.assertTrue(manager(helper).invite(network, owner, guest.getUUID(), guest.getGameProfile().getName()), "the rig: the guest is a member");
    }

    /** What an injector keeps for its pads. */
    private static long floor(EnergyInjectorBlockEntity injector) {
        return injector.energyStorage().capacity() / 100 * GearStats.uplinkLeaves();
    }

    private static long aPass(int grade) {
        return (long) ModItems.fluxCrystals().get(grade).get().transferRate() * FluxCouplerItem.intervalTicks();
    }

    private static long held(ServerPlayer player) {
        return GearPower.energy(player.getMainHandItem());
    }

    // ---- whose power

    /**
     * A tool charges out of the network its player made and out of one they are a member of. Not out of a stranger's that is Public,
     * nor one that is not, nor one nobody made, and an operator has no more of it than anybody.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void anUplinkTakesOnlyWhatIsItsPlayers(GameTestHelper helper) {
        record Case(ServerPlayer player, EnergyInjectorBlockEntity injector, boolean charges) {
        }
        ServerPlayer stranger = testPlayer(helper, "ag-stranger");
        Map<String, Case> cases = new LinkedHashMap<>();
        for (String whose : List.of("own", "member", "public", "private", "nobody's", "a stranger's, for an operator")) {
            BlockPos at = new BlockPos(1 + 2 * (cases.size() % 3), 2, 2 + 2 * (cases.size() / 3));
            EnergyInjectorBlockEntity injector = injectorAt(helper, at);
            ServerPlayer player = whose.endsWith("operator") ? testPlayer(helper, "ag-operator", 4) : testPlayer(helper);
            player.setPos(helper.absoluteVec(at.getCenter()));
            player.setItemInHand(InteractionHand.MAIN_HAND, uplinked(LEAD, 0));
            UUID network = network(helper, whose.equals("own") ? player : whose.equals("nobody's") ? null : stranger, injector);
            if (whose.equals("member")) {
                invite(helper, network, stranger, player);
            } else if (whose.equals("public")) {
                helper.assertTrue(manager(helper).share(network, stranger, Sharing.PUBLIC) && manager(helper).canAccess(network, player),
                        "the rig: the Public network is open to all");
            }
            cases.put(whose, new Case(player, injector, whose.equals("own") || whose.equals("member")));
        }
        helper.assertTrue(manager(helper).isOwner(cases.get("a stranger's, for an operator").injector().networkId(),
                cases.get("a stranger's, for an operator").player()), "the rig: an operator runs every network");
        helper.startSequence()
                .thenExecuteFor(FluxCouplerItem.intervalTicks(), () -> cases.values().forEach(one -> one.player().doTick()))
                .thenExecute(() -> cases.forEach((whose, one) -> {
                    long got = held(one.player());
                    helper.assertValueEqual(got, one.charges() ? aPass(LEAD) : 0L, "FE a second brings into the tool out of a network that is " + whose);
                    helper.assertValueEqual(one.injector().energyStorage().capacity() - one.injector().energyStorage().stored(), got,
                            "FE the injector gave, on a network that is " + whose);
                }))
                .thenSucceed();
    }

    /**
     * A visitor on a Public network can not take somebody else's injector to a network of theirs, where their Uplink would drink it
     * up: not by a row of the picker, a new network, Leave, nor the injector's own window, and neither window offers it. Whoever
     * placed it can, whoever was let in can, and so can an operator.
     */
    @GameTest(template = ARENA)
    public static void aVisitorTakesNobodysInjectorToTheirOwnNetwork(GameTestHelper helper) {
        ServerPlayer owner = testPlayer(helper, "ag-owner");
        UUID open = network(helper, owner);
        helper.assertTrue(manager(helper).share(open, owner, Sharing.PUBLIC), "the rig: the network is Public");
        record Case(String who, boolean moves) {
        }
        for (Case each : List.of(new Case("a visitor", false), new Case("a visitor who placed it", true), new Case("a member", true),
                new Case("an operator", true), new Case("a visitor, once more", false))) {
            ServerPlayer player = testPlayer(helper, "ag-comer", each.who().equals("an operator") ? 4 : 0);
            EnergyInjectorBlockEntity injector = injectorAt(helper, INJECTOR);
            injector.setPlacer(each.who().endsWith("placed it") ? player.getUUID() : owner.getUUID());
            player.setPos(helper.absoluteVec(INJECTOR.getCenter().add(0, 1, 0)));
            UUID theirs = network(helper, player);
            if (each.who().equals("a member")) {
                invite(helper, open, owner, player);
            }
            LinkedPlace place = new LinkedPlace(injector.getBlockPos(), null);
            List<Runnable> ways = List.of(
                    () -> {
                        NetworkPickerMenu picker = LogicPadTests.picker(helper, player);
                        picker.clickMenuButton(player, picker.pressOf(NetworkPickerMenu.BUTTON_PICK_BASE
                                + picker.choices().stream().map(LinkNetworkManager.Summary::id).toList().indexOf(theirs)));
                    },
                    () -> LogicPadTests.picker(helper, player).create(player, "Taken"),
                    () -> LogicPadTests.picker(helper, player).clickMenuButton(player, NetworkPickerMenu.BUTTON_LEAVE),
                    () -> {
                        LogicPadTests.rightClick(helper, player, INJECTOR, false);
                        EnergyInjectorMenu window = (EnergyInjectorMenu) player.containerMenu;
                        helper.assertValueEqual(window.canLeave(), each.moves(), each.who() + ": the injector's window offers to take it off");
                        helper.assertValueEqual(window.asksTwice(EnergyInjectorMenu.BUTTON_NETWORK_LEAVE), each.moves(), each.who() + ": and asks whether to");
                        helper.assertValueEqual(window.networkTooltip().contains(WindowAnswer.NOT_YOURS.whole().withStyle(ChatFormatting.GRAY)), !each.moves(),
                                each.who() + ": the button says why it cannot be moved");
                        window.clickMenuButton(player, EnergyInjectorMenu.BUTTON_NETWORK_LEAVE);
                    });
            for (int way = 0; way < ways.size(); way++) {
                manager(helper).joinInjector(injector, open);
                int networks = manager(helper).summaries(player).size();
                NetworkPickerMenu.open(player, helper.getLevel(), place);
                NetworkPickerMenu picker = LogicPadTests.picker(helper, player);
                helper.assertValueEqual(picker.canLeave(), each.moves(), each.who() + ": the picker has a Leave button");
                ways.get(way).run();
                helper.assertValueEqual(!open.equals(injector.networkId()), each.moves(), each.who() + ", way " + (way + 1) + ": the injector is off the network");
                if (!each.moves()) {
                    helper.assertTrue(way > 1 || picker.answer() == WindowAnswer.NOT_YOURS, each.who() + ", way " + (way + 1) + ": told " + picker.answer());
                    helper.assertValueEqual(manager(helper).summaries(player).size(), networks, each.who() + ", way " + (way + 1) + ": networks there are");
                }
                player.closeContainer();
            }
            manager(helper).removeMember(open, owner, player.getUUID());
        }
        helper.succeed();
    }

    /** A network its owner opened to their team is a team mate's to charge from, as long as they are in it. */
    @GameTest(template = ARENA, batch = "uplink_team")
    public static void anUplinkTakesOutOfItsTeamsNetwork(GameTestHelper helper) {
        ServerPlayer owner = testPlayer(helper, "ag-owner");
        ServerPlayer mate = beside(helper, INJECTOR, uplinked(LEAD, 0));
        UUID network = network(helper, owner, injectorAt(helper, INJECTOR));
        List<UUID> team = new ArrayList<>(List.of(owner.getUUID(), mate.getUUID()));
        Teams.Book before = Teams.open(new Teams.Book() {
            @Override
            public boolean canTell() {
                return true;
            }

            @Override
            public boolean together(UUID one, UUID other) {
                return team.contains(one) && team.contains(other);
            }
        });
        try {
            Uplink.State closed = Uplink.look(mate, mate.getMainHandItem());
            boolean opened = manager(helper).share(network, owner, Sharing.TEAM);
            Uplink.State open = Uplink.look(mate, mate.getMainHandItem());
            team.remove(mate.getUUID());
            helper.assertTrue(opened, "the rig: the owner opens it to the team");
            helper.assertValueEqual(List.of(closed, open, Uplink.look(mate, mate.getMainHandItem())),
                    List.of(Uplink.State.OUT_OF_RANGE, Uplink.State.CHARGING, Uplink.State.OUT_OF_RANGE),
                    "before the network is the team's, while it is, and after the mate left the team");
        } finally {
            Teams.open(before);
        }
        helper.succeed();
    }

    // ---- from where

    /**
     * The reach is the pads': from the middle of them, as far as the network's upgrades go, wherever the injector stands. Without a pad
     * it is measured from the injector. With the card for every dimension a tool still takes nothing out of another one.
     */
    @GameTest(template = ARENA)
    public static void anUplinkReachesAsFarAsThePads(GameTestHelper helper) {
        int range = LinkReach.NONE.range();
        ItemStack tool = uplinked(LEAD, 0);
        ServerPlayer player = beside(helper, INJECTOR, tool);
        EnergyInjectorBlockEntity injector = injectorAt(helper, INJECTOR);
        UUID network = network(helper, player, injector);
        Vec3 from = helper.absolutePos(INJECTOR).getCenter();
        Map<String, Uplink.State> said = new LinkedHashMap<>();
        Map<String, Uplink.State> right = new LinkedHashMap<>();
        for (boolean near : new boolean[] {true, false}) {
            player.setPos(from.add(0, near ? range : range + 1, 0));
            said.put("no pad, " + (near ? "a range" : "a block more") + " from the injector", Uplink.look(player, tool));
            right.put("no pad, " + (near ? "a range" : "a block more") + " from the injector", near ? Uplink.State.CHARGING : Uplink.State.OUT_OF_RANGE);
        }
        // The one pad is the middle, twelve blocks above the injector.
        BlockPos pad = INJECTOR.above(12);
        helper.setBlock(pad.north(), Blocks.BARREL);
        LogicPadTests.pad(helper, pad, Direction.NORTH);
        manager(helper).join(LogicPadTests.face(helper, pad), network);
        Vec3 middle = helper.absolutePos(pad).getCenter();
        for (boolean near : new boolean[] {true, false}) {
            player.setPos(middle.add(0, near ? range : range + 1, 0));
            said.put((near ? "a range" : "a block more") + " from the pads", Uplink.look(player, tool));
            right.put((near ? "a range" : "a block more") + " from the pads", near ? Uplink.State.CHARGING : Uplink.State.OUT_OF_RANGE);
        }
        player.setPos(middle.add(0, -range - 1, 0));
        said.put("a block too far from the pads, beside the injector", Uplink.look(player, tool));
        right.put("a block too far from the pads, beside the injector", Uplink.State.OUT_OF_RANGE);

        injector.linkUpgrades().setStackInSlot(EnergyInjectorBlockEntity.SLOT_CARD, ModItems.UNBOUND_LINK_CARD.toStack());
        said.put("with the card, there", Uplink.look(player, tool));
        right.put("with the card, there", Uplink.State.CHARGING);
        player.setServerLevel(helper.getLevel().getServer().getLevel(Level.NETHER));
        said.put("with the card, in the Nether", Uplink.look(player, tool));
        right.put("with the card, in the Nether", Uplink.State.OUT_OF_RANGE);
        player.setServerLevel(helper.getLevel());
        helper.assertValueEqual(said, right, "where a tool charges");
        helper.succeed();
    }

    /** An injector whose chunk is gone gives nothing, whether its blocks are still in memory or not. */
    @GameTest(template = ARENA, timeoutTicks = 600, batch = "uplink_chunk")
    public static void anUplinkTakesNothingOutOfAChunkThatIsGone(GameTestHelper helper) {
        HeldChunks chunk = new HeldChunks(helper, -73_500, -72_200);
        chunk.hold(HeldChunks.TICKED);
        ServerPlayer player = testPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, uplinked(LEAD, 0));
        List<Uplink.State> said = new ArrayList<>();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && chunk.isNextThere(), "the rig: the chunks are there"))
                .thenExecute(() -> {
                    BlockPos at = chunk.of(8, 120, 8);
                    helper.setBlock(at.below(), Blocks.STONE);
                    network(helper, player, injectorAt(helper, at));
                    player.setPos(helper.absolutePos(at).getCenter());
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    said.add(Uplink.look(player, player.getMainHandItem()));
                    chunk.hold(HeldChunks.ALONE);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    said.add(Uplink.look(player, player.getMainHandItem()));
                    chunk.hold(HeldChunks.ONLY_IN_MEMORY);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    said.add(Uplink.look(player, player.getMainHandItem()));
                    boolean gone = !chunk.isThere();
                    chunk.letGo();
                    helper.assertTrue(gone, "the rig: the chunk is gone");
                    helper.assertValueEqual(said, List.of(Uplink.State.CHARGING, Uplink.State.OUT_OF_RANGE, Uplink.State.OUT_OF_RANGE),
                            "with the chunk there, there but standing still, and gone");
                })
                .thenSucceed();
    }

    // ---- how much

    /**
     * What an injector loses is in the crystal, to the FE: with a few FE to spare, with a few FE of room, and out of two networks,
     * the player's own first. The pads' share stays. The injector's usage and both statistics have it as energy that went out.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void whatAnUplinkTakesIsInTheCrystal(GameTestHelper helper) {
        ServerPlayer player = beside(helper, INJECTOR, uplinked(LEAD, 0));
        ServerPlayer friend = testPlayer(helper, "ag-friend");
        EnergyInjectorBlockEntity mine = injectorAt(helper, INJECTOR);
        EnergyInjectorBlockEntity theirs = injectorAt(helper, INJECTOR.east(2));
        UUID network = network(helper, player, mine);
        invite(helper, network(helper, friend, theirs), friend, player);
        LinkNetworkManager manager = manager(helper);
        ItemStack tool = player.getMainHandItem();
        long most = FluxCrystalItem.capacity(GearPower.crystal(tool));
        // Asked in every tick: a pass in the first of them is out of the last second by the end.
        long[] paid = new long[1];

        helper.startSequence()
                .thenExecute(() -> {
                    mine.energyStorage().setEnergy(floor(mine) + 12_345);
                    theirs.energyStorage().setEnergy(floor(theirs) + 1);
                })
                .thenExecuteFor(FluxCouplerItem.intervalTicks(), () -> {
                    manager.watch(network);
                    mine.counting().watch(helper.getLevel(), mine);
                    player.doTick();
                    paid[0] = Math.max(paid[0], mine.paidOverTheLastSecond());
                })
                .thenExecute(() -> {
                    helper.assertValueEqual(GearPower.energy(tool), 12_346L, "FE in the crystal, out of 12,345 to spare and 1");
                    helper.assertValueEqual(mine.energyStorage().stored(), floor(mine), "FE left in the player's injector: the pads' share");
                    helper.assertValueEqual(theirs.energyStorage().stored(), floor(theirs), "FE left in the friend's");
                    helper.assertValueEqual(paid[0], 12_345L, "FE its window says it gave over the last second");
                    helper.assertValueEqual(StatisticsTests.sum(manager.watch(network), Subject.ENERGY_OUT), 12_345L, "FE the network's statistics say went out");
                    helper.assertValueEqual(StatisticsTests.sum(mine.counting().watch(helper.getLevel(), mine), Subject.ENERGY_OUT), 12_345L,
                            "FE the injector's own say went out");
                    mine.energyStorage().setEnergy(mine.energyStorage().capacity());
                    theirs.energyStorage().setEnergy(theirs.energyStorage().capacity());
                })
                .thenExecuteFor(FluxCouplerItem.intervalTicks(), player::doTick)
                .thenExecute(() -> {
                    helper.assertValueEqual(GearPower.energy(tool), 12_346 + aPass(LEAD), "FE in the crystal a second later: as fast as it takes them");
                    helper.assertValueEqual(mine.energyStorage().capacity() - mine.energyStorage().stored(), aPass(LEAD), "FE out of the player's own injector");
                    helper.assertValueEqual(theirs.energyStorage().stored(), theirs.energyStorage().capacity(), "and none out of the friend's");
                    GearPower.slots(tool).setStackInSlot(GearPower.SLOT_CRYSTAL, crystal(LEAD, most - 777));
                    mine.energyStorage().setEnergy(mine.energyStorage().capacity());
                })
                .thenExecuteFor(2 * FluxCouplerItem.intervalTicks(), player::doTick)
                .thenExecute(() -> {
                    helper.assertValueEqual(GearPower.energy(tool), most, "FE in the crystal that had room for 777");
                    helper.assertValueEqual(mine.energyStorage().capacity() - mine.energyStorage().stored(), 777L, "FE out of the injector for it");
                })
                .thenSucceed();
    }

    // ---- when

    /** It works in either hand and nowhere else, while it is switched on and the crystal opens its slot. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void anUplinkWorksInAHandAndSwitchedOn(GameTestHelper helper) {
        ServerPlayer owner = testPlayer(helper, "ag-owner");
        UUID network = network(helper, owner, injectorAt(helper, INJECTOR));
        Map<String, ItemStack> tools = new LinkedHashMap<>();
        List<ServerPlayer> players = new ArrayList<>();
        for (String how : List.of("in the main hand", "in the off hand", "in the bag", "switched off", "in a slot that is closed")) {
            ItemStack tool = uplinked(LEAD, 0);
            ServerPlayer player = beside(helper, INJECTOR, how.endsWith("hand") || how.equals("in the bag") ? ItemStack.EMPTY : tool);
            invite(helper, network, owner, player);
            switch (how) {
                case "in the main hand" -> player.setItemInHand(InteractionHand.MAIN_HAND, tool);
                case "in the off hand" -> player.setItemInHand(InteractionHand.OFF_HAND, tool);
                case "in the bag" -> player.getInventory().setItem(20, tool);
                case "switched off" -> GearModules.flip(tool, GearModule.UPLINK);
                default -> {
                    GearPower.slots(tool).setStackInSlot(1, ItemStack.EMPTY);
                    GearPower.slots(tool).setStackInSlot(2, module(GearModule.UPLINK));
                }
            }
            tools.put(how, tool);
            players.add(player);
        }
        helper.startSequence()
                .thenExecuteFor(FluxCouplerItem.intervalTicks(), () -> players.forEach(ServerPlayer::doTick))
                .thenExecute(() -> tools.forEach((how, tool) -> helper.assertValueEqual(GearPower.energy(tool), how.endsWith("hand") ? aPass(LEAD) : 0L,
                        "FE in a tool " + how)))
                .thenSucceed();
    }

    /** [perf] What a pass costs among a server's networks: sixty-four with an injector each, eight of them the player's. */
    @GameTest(template = ARENA, batch = "uplink_cost")
    public static void aPassIsCheapAmongManyNetworks(GameTestHelper helper) {
        ServerPlayer player = beside(helper, INJECTOR, uplinked(DARMSTADTIUM, 0));
        ServerPlayer stranger = testPlayer(helper, "ag-stranger");
        for (int place = 0; place < 64; place++) {
            EnergyInjectorBlockEntity injector = injectorAt(helper, new BlockPos(1 + place % 4, 2 + place / 16, 1 + place / 4 % 4));
            injector.energyStorage().setEnergy(floor(injector) + 1);
            network(helper, place % 8 == 0 ? player : stranger, injector);
        }
        ItemStack coupler = ModItems.FLUX_COUPLER.toStack();
        FluxCouplerItem.slots(coupler).setStackInSlot(FluxCouplerItem.SLOT_WORKING, crystal(DARMSTADTIUM, 0));
        FluxCouplerItem.slots(coupler).setStackInSlot(FluxCouplerItem.SLOT_UPLINK, module(GearModule.UPLINK));
        helper.assertValueEqual(manager(helper).injectorsFor(player).size(), 8, "injectors the player charges from");
        for (ItemStack item : List.of(player.getMainHandItem(), coupler)) {
            helper.assertValueEqual(Uplink.look(player, item), Uplink.State.CHARGING, "what a pass of " + item + " comes to");
            double best = Double.MAX_VALUE;
            for (int round = 0; round < 200; round++) {
                long start = System.nanoTime();
                for (int look = 0; look < 50; look++) {
                    Uplink.look(player, item);
                }
                best = Math.min(best, (System.nanoTime() - start) / 1e3);
            }
            LOGGER.info("[perf] an Uplink's pass in {} takes {} us among 64 networks, 8 of them the player's; fifty players' come once in {} ticks",
                    item, String.format(Locale.ROOT, "%.2f", best / 50), FluxCouplerItem.intervalTicks());
            helper.assertTrue(best < 5_000, "fifty passes of " + item + " take " + best + " us");
        }
        helper.succeed();
    }

    // ---- the last slot

    /** Of every tool with the best crystal: whatever is in it already, some module goes into the next free slot, up to the last. */
    @GameTest(template = "empty")
    public static void everyToolHasAModuleForEverySlot(GameTestHelper helper) {
        List<String> seen = new ArrayList<>();
        for (var item : ModItems.gear()) {
            Gear gear = (Gear) item.get();
            if (!gear.host().isTool()) {
                continue;
            }
            int slots = GearModules.openSlots(gear, DARMSTADTIUM);
            for (int some = 0; some < 1 << gear.modules().size(); some++) {
                ItemStack tool = fitted(item.toStack(), GearRigs.full(DARMSTADTIUM));
                List<GearModule> in = new ArrayList<>();
                for (int place = 0; place < gear.modules().size(); place++) {
                    ItemStack module = module(gear.modules().get(place));
                    if ((some & 1 << place) != 0 && gear.slotFor(tool, module) > 0) {
                        fitted(tool, module);
                        in.add(gear.modules().get(place));
                    }
                }
                helper.assertTrue(in.size() == slots || gear.modules().stream().anyMatch(module -> gear.slotFor(tool, module(module)) > 0),
                        item.getId().getPath() + " has " + slots + " slots and nothing goes into the next one beside " + in);
            }
            seen.add(item.getId().getPath());
        }
        helper.assertValueEqual(seen.size(), 3, "tools the walk found, " + seen);
        helper.succeed();
    }

    // ---- what the window says

    /** While nothing charges the tool's window says why and what to do, in words that fit, a second at least, and follows the passes. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void theWindowSaysWhyAToolDoesNotCharge(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        MachineWindowText.languages().forEach((language, lang) -> {
            for (Uplink.State state : Uplink.State.values()) {
                MachineMenu.TextLine line = UplinkStatus.line(state);
                List<Component> tip = UplinkStatus.tip(state);
                if (line == null || tip.isEmpty()) {
                    if (state != Uplink.State.NOTHING || line != null || !tip.isEmpty()) {
                        wrong.add(state + " says " + line + " and " + tip);
                    }
                    continue;
                }
                int wide = TextWidth.width(TextWidth.asWritten(line.text(), lang));
                String help = TextWidth.asWritten(tip.getLast(), lang);
                if (wide > MachineLayout.STATUS.width() || help.contains("actualgenerators")) {
                    wrong.add(language + " " + state + " is " + wide + " wide of " + MachineLayout.STATUS.width() + ", its help: " + help);
                } else if (!help.endsWith(".") || TextWidth.width(help) > StatusHelpTests.LONGEST) {
                    wrong.add(language + " " + state + " has no short sentence of help: " + help);
                }
            }
        });
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + wrong);

        ServerPlayer player = beside(helper, INJECTOR, uplinked(NICKEL, 0));
        ItemStack tool = player.getMainHandItem();
        opens(helper, player, Uplink.State.OUT_OF_RANGE, "with no network");
        EnergyInjectorBlockEntity injector = injectorAt(helper, INJECTOR);
        injector.energyStorage().setEnergy(floor(injector));
        network(helper, player, injector);
        opens(helper, player, Uplink.State.LOW, "with an injector at the pads' share");
        GearModules.flip(tool, GearModule.UPLINK);
        opens(helper, player, Uplink.State.NOTHING, "switched off");
        GearModules.flip(tool, GearModule.UPLINK);
        injector.energyStorage().setEnergy(injector.energyStorage().capacity());
        GearMenu window = opens(helper, player, Uplink.State.CHARGING, "with a full injector");
        long empty = GearPower.energy(tool);
        helper.assertValueEqual(empty, 0L, "FE that opening the window moved");

        GearPower.slots(tool).setStackInSlot(GearPower.SLOT_CRYSTAL, GearRigs.full(NICKEL));
        helper.startSequence()
                // Up to the pass and no further: its turn goes by the player's number, and what it said stands for a second from there.
                .thenWaitUntil(() -> {
                    player.doTick();
                    helper.assertValueEqual(window.uplink(), Uplink.State.FULL, "what the open window says after a pass with a full crystal");
                })
                .thenExecute(() -> {
                    window.uplinkDid(Uplink.State.LOW);
                    helper.assertValueEqual(window.uplink(), Uplink.State.FULL, "what it says when a pass a moment later comes to something else");
                })
                .thenIdle(MachineBlockEntity.HALT_HOLD_TICKS)
                .thenExecute(() -> {
                    window.uplinkDid(Uplink.State.LOW);
                    helper.assertValueEqual(window.uplink(), Uplink.State.LOW, "and when one a second later does");
                    player.closeContainer();
                })
                .thenSucceed();
    }

    private static GearMenu opens(GameTestHelper helper, ServerPlayer player, Uplink.State says, String how) {
        GearMenu.open(player, player.getInventory().selected);
        if (!(player.containerMenu instanceof GearMenu window)) {
            throw new GameTestAssertException("the rig: the tool's window did not open");
        }
        helper.assertValueEqual(window.uplink(), says, "what the window says as it opens " + how);
        return window;
    }
}
