package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkedPlace;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.Sharing;
import dev.symo.actualgenerators.logistics.Teams;
import dev.symo.actualgenerators.menu.NetworkPickerMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;

/**
 * Whose a network is and what it is called: a team's network, the new name and the search in the
 * picker. The teams are a stand-in's here; with FTB Teams itself in {@link FtbChunksClaimTests},
 * in the compat run.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadNetworkTests {
    private static final String PLATFORM = "platform";
    /** Alone: which mod answers for teams is one thing for the whole server. */
    private static final String TEAMS = "network_teams";

    private PadNetworkTests() {
    }

    /** Teams as a test says they are; whoever it does not know is asked of what was there before. */
    private static final class StandInTeams implements Teams.Book {
        private final Map<UUID, String> teams = new HashMap<>();
        private boolean loaded = true;

        @Override
        public boolean canTell() {
            return loaded;
        }

        @Override
        public boolean together(UUID one, UUID other) {
            return teams.containsKey(one) && teams.get(one).equals(teams.get(other));
        }
    }

    /**
     * While nobody can say who is in whose team, a team's network keeps the pads it has and takes no stranger's new one: a copy made in creative
     * of a pad or an injector came on. Mutation: {@code LinkNetworkManager.takesACopy} answering as {@code admitsId}.
     */
    @GameTest(template = PLATFORM, batch = TEAMS)
    public static void aTeamNetworkWithoutTeamsTakesNoStrangersCopy(GameTestHelper helper) {
        ServerPlayer owner = testPlayer(helper, "TeamOwner");
        ServerPlayer stranger = testPlayer(helper, "TeamStranger");
        LinkNetworkManager manager = manager(helper);
        UUID network = network(helper, owner);
        barrel(helper, SOURCE);
        manager.join(face(helper, SOURCE_PAD), network, owner);
        helper.setBlock(NEAR, ModBlocks.ENERGY_INJECTOR.get());
        EnergyInjectorBlockEntity injector = helper.getBlockEntity(NEAR);
        injector.setPlacer(owner.getUUID());
        manager.joinInjector(injector, network, owner);
        with(new StandInTeams(), () -> helper.assertTrue(manager.share(network, owner, Sharing.TEAM), "the rig: the network is the team's"));
        ItemStack pad = ModItems.LOGIC_PAD.toStack();
        helper.getBlockEntity(SOURCE_PAD).saveToItem(pad, helper.getLevel().registryAccess());
        ItemStack copy = new ItemStack(ModBlocks.ENERGY_INJECTOR.get());
        injector.saveToItem(copy, helper.getLevel().registryAccess());
        helper.setBlock(NEAR, Blocks.STONE);
        List<String> wrong = new ArrayList<>();
        with(null, () -> {
            for (ServerPlayer player : List.of(stranger, owner)) {
                String who = player == owner ? "the owner's" : "a stranger's";
                LogicPadTests.placePad(helper, player, NEAR, Direction.UP, pad.copy());
                UUID on = face(helper, NEAR.above(), Direction.DOWN).networkId();
                helper.setBlock(NEAR.above(), Blocks.AIR);
                LogicPadTests.placePad(helper, player, NEAR, Direction.UP, copy.copy());
                UUID paysFor = ((EnergyInjectorBlockEntity) helper.getBlockEntity(NEAR.above())).networkId();
                helper.setBlock(NEAR.above(), Blocks.AIR);
                if ((player == owner) != network.equals(on) || (player == owner) != network.equals(paysFor)) {
                    wrong.add(who + " copy of a pad is on " + on + " and of an injector on " + paysFor);
                }
            }
        });
        helper.assertTrue(wrong.isEmpty(), "the team's network is " + network + "; " + String.join("; ", wrong));
        helper.succeed();
    }

    /** A version of the team mod that lacks what is asked of it is a game without teams. Mutation: {@code Teams.says} without its catch. */
    @GameTest(template = PLATFORM, batch = TEAMS)
    public static void aTeamModThatMovedIsNoTeams(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (boolean canTell : new boolean[]{true, false}) {
            with(new Teams.Book() {
                @Override
                public boolean canTell() {
                    if (!canTell) {
                        throw new NoSuchMethodError("the stand-in for a team mod that is too old");
                    }
                    return true;
                }

                @Override
                public boolean together(UUID one, UUID other) {
                    throw new NoClassDefFoundError("the stand-in for a team mod that is too old");
                }
            }, () -> {
                String what = canTell ? "one that lacks the question itself" : "one that lacks its manager";
                try {
                    if (Teams.together(UUID.randomUUID(), UUID.randomUUID())) {
                        wrong.add(what + " puts two strangers in one team");
                    }
                    if (!Teams.unknown() || Teams.exist()) {
                        wrong.add(what + " is still asked");
                    }
                } catch (LinkageError through) {
                    wrong.add(what + " throws into the network's tick");
                }
            });
        }
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    /** Runs with another book in the door and puts the old one back, whatever happens. */
    private static void with(@Nullable Teams.Book book, Runnable check) {
        Teams.Book before = Teams.open(book);
        try {
            check.run();
        } finally {
            Teams.open(before);
        }
    }

    private static UUID network(GameTestHelper helper, ServerPlayer owner) {
        return manager(helper).create("Net " + UUID.randomUUID().toString().substring(0, 8), helper.getLevel().dimension(), owner);
    }

    private static NetworkPickerMenu open(GameTestHelper helper, ServerPlayer player, BlockPos pad) {
        player.setPos(helper.absoluteVec(new Vec3(2.5, 2.0, 2.5)));
        NetworkPickerMenu.open(player, helper.getLevel(), new LinkedPlace(helper.absolutePos(pad), Direction.NORTH));
        if (player.containerMenu instanceof NetworkPickerMenu picker) {
            return picker;
        }
        throw new GameTestAssertException("the picker did not open for " + player.getGameProfile().getName());
    }

    private static @Nullable LinkNetworkManager.Summary row(NetworkPickerMenu picker, UUID network) {
        return picker.choices().stream().filter(summary -> summary.id().equals(network)).findFirst().orElse(null);
    }

    /**
     * A network set to Team lets on whoever is in its owner's team, as an invited player and no
     * further, and asks at every use: a member who left is out at once, and the pads they placed
     * come off with the next tick, a mate's stay. A stranger is never let on.
     */
    @GameTest(template = PLATFORM, batch = TEAMS)
    public static void aTeamsNetworkIsForItsOwnersTeamAsLongAsTheyAreInIt(GameTestHelper helper) {
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "ag-owner");
        ServerPlayer mate = testPlayer(helper, "ag-mate");
        ServerPlayer leaver = testPlayer(helper, "ag-leaver");
        ServerPlayer stranger = testPlayer(helper, "ag-stranger");
        StandInTeams teams = new StandInTeams();
        for (ServerPlayer player : List.of(owner, mate, leaver)) {
            teams.teams.put(player.getUUID(), "builders");
        }
        teams.teams.put(stranger.getUUID(), "others");
        UUID network = network(helper, owner);
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        Teams.Book before = Teams.open(teams);
        try {
            helper.assertTrue(!manager.canAccess(network, mate), "a private network is nobody's but its owner's, their team or not");
            helper.assertTrue(manager.share(network, owner, Sharing.TEAM), "the owner opens it to their team");
            helper.assertTrue(manager.canAccess(network, mate), "a team mate may use a team's network");
            helper.assertTrue(!manager.canAccess(network, stranger), "a player of another team may not");
            helper.assertTrue(!manager.isOwner(network, mate), "a team mate does not run it");
            helper.assertTrue(!manager.rename(network, mate, "Theirs") && !manager.share(network, mate, Sharing.PUBLIC),
                    "nor name it or open it further");
            LinkNetworkManager.Summary listed = row(open(helper, mate, SOURCE_PAD), network);
            helper.assertTrue(listed != null && listed.access().sharing() == Sharing.TEAM && !listed.access().mine(),
                    "their picker lists it as a team's, but has " + listed);
            helper.assertTrue(row(open(helper, stranger, SOURCE_PAD), network) == null, "a stranger's does not list it");
            manager.join(face(helper, SOURCE_PAD), network, mate);
            manager.join(face(helper, NEAR_PAD), network, leaver);
        } catch (RuntimeException failed) {
            Teams.open(before);
            throw failed;
        }
        // A pad looks at its network once more when its block has loaded; that is not what is asked here.
        helper.runAfterDelay(5, () -> {
            boolean both = face(helper, SOURCE_PAD).isLinked() && face(helper, NEAR_PAD).isLinked();
            teams.teams.remove(leaver.getUUID());
            boolean out = !manager.canAccess(network, leaver);
            LinkNetworkManager.teamsChanged();
            helper.runAfterDelay(2, () -> {
                Teams.open(before);
                helper.assertTrue(both, "the rig: both mates have a pad on it");
                helper.assertTrue(out, "whoever left the team is off the network at once");
                helper.assertTrue(!face(helper, NEAR_PAD).isLinked(), "the pad of the one who left the team came off with them");
                helper.assertTrue(face(helper, SOURCE_PAD).isLinked(), "a team mate's stays on");
                helper.succeed();
            });
        });
    }

    /**
     * While nobody can say who is in whose team (FTB Teams was taken out, or has not read its save
     * yet), nobody is let on as a mate, and no pad is taken off: they would be gone for good after
     * one start without that mod. Set back to Private the mates' pads do come off.
     */
    @GameTest(template = PLATFORM, batch = TEAMS)
    public static void aTeamsNetworkKeepsItsPadsWhileNobodyCanSayWhoIsInIt(GameTestHelper helper) {
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "ag-owner");
        ServerPlayer mate = testPlayer(helper, "ag-mate");
        StandInTeams teams = new StandInTeams();
        teams.teams.put(owner.getUUID(), "builders");
        teams.teams.put(mate.getUUID(), "builders");
        UUID network = network(helper, owner);
        barrel(helper, SOURCE);
        with(teams, () -> {
            helper.assertTrue(manager.share(network, owner, Sharing.TEAM), "the rig: a team's network");
            manager.join(face(helper, SOURCE_PAD), network, mate);
            teams.loaded = false;
            manager.refresh(face(helper, SOURCE_PAD));
            helper.assertTrue(!manager.canAccess(network, mate), "nobody is a mate while the teams are not read yet");
            helper.assertTrue(face(helper, SOURCE_PAD).isLinked(), "but a mate's pad whose chunk loads meanwhile stays on");
        });
        with(null, () -> {
            manager.refresh(face(helper, SOURCE_PAD));
            helper.assertTrue(!manager.canAccess(network, mate), "nor is anybody without a mod that has teams");
            helper.assertTrue(face(helper, SOURCE_PAD).isLinked(), "and there too the pad stays on");
            helper.assertValueEqual(manager.sharing(network), Sharing.PRIVATE, "what a team's network is shown as without teams");
        });
        with(teams, () -> {
            helper.assertValueEqual(manager.sharing(network), Sharing.TEAM, "what it is once there are teams again");
            helper.assertTrue(manager.share(network, owner, Sharing.PRIVATE), "the owner closes it");
            helper.assertTrue(!face(helper, SOURCE_PAD).isLinked(), "and the mate's pad comes off");
        });
        helper.succeed();
    }

    /**
     * A pad and an injector that somebody else set up, linked by a player the network lets in: they stay on it when their
     * chunk comes back, though whoever set them up was never let in. They had been gone without a word. At an operator's
     * word they are the owner's, and one that is a guest's stays the guest's.
     */
    @GameTest(template = PLATFORM)
    public static void whatAFriendSetUpStaysOnTheNetworkItWasLinkedTo(GameTestHelper helper) {
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "ag-owner");
        ServerPlayer guest = testPlayer(helper, "ag-guest");
        ServerPlayer operator = testPlayer(helper, "ag-operator", 2);
        UUID friend = UUID.randomUUID();
        UUID network = network(helper, owner);
        manager.invite(network, owner, guest.getUUID(), "ag-guest");
        barrel(helper, SOURCE);
        PadFace pad = face(helper, SOURCE_PAD);
        EnergyInjectorBlockEntity injector = LogicPadTests.injectorAt(helper, LogicPadTests.INJECTOR);
        Map<String, UUID> wrong = new LinkedHashMap<>();
        record Case(String who, @Nullable UUID placedBy, ServerPlayer linkedBy, UUID whose) {
        }
        for (Case each : List.of(new Case("a stranger's, linked by the owner", friend, owner, owner.getUUID()),
                new Case("a stranger's, linked by a guest", friend, guest, guest.getUUID()),
                new Case("a stranger's, linked by an operator", friend, operator, owner.getUUID()),
                new Case("an operator's own", operator.getUUID(), operator, owner.getUUID()),
                new Case("nobody's, linked by a guest", null, guest, guest.getUUID()),
                new Case("a guest's, linked by the owner", guest.getUUID(), owner, guest.getUUID()))) {
            manager.leave(pad);
            manager.leaveInjector(injector);
            pad.setPlacer(each.placedBy());
            injector.setPlacer(each.placedBy());
            manager.join(pad, network, each.linkedBy());
            manager.joinInjector(injector, network, each.linkedBy());
            // What a chunk does when it comes back.
            manager.refresh(pad);
            manager.refreshInjector(injector);
            if (!network.equals(pad.networkId()) || !each.whose().equals(pad.placer())) {
                wrong.put("pad, " + each.who() + (pad.isLinked() ? "" : ", is off the network"), pad.placer());
            }
            if (!network.equals(injector.networkId()) || !each.whose().equals(injector.placer())) {
                wrong.put("injector, " + each.who() + (injector.networkId() != null ? "" : ", is off the network"), injector.placer());
            }
        }
        manager.leave(pad);
        manager.leaveInjector(injector);
        manager.delete(network, owner);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " are somebody else's or gone after a load: " + wrong.keySet());
        helper.succeed();
    }

    /**
     * An injector with an Unbound Link Card goes onto a network that has one already: it is let on, its card does nothing, and
     * whoever put it there is told, as they are where they put the card into one that is on. The first card and an injector
     * without one are not spoken of.
     */
    @GameTest(template = PLATFORM)
    public static void aSecondCardThatDoesNothingIsSpokenOf(GameTestHelper helper) {
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "ag-owner");
        owner.setPos(helper.absoluteVec(new Vec3(2.5, 2.0, 2.5)));
        UUID network = manager.create("One card", helper.getLevel().dimension(), owner);
        String taken = "item.actualgenerators.unbound_link_card.taken";
        List<String> wrong = new ArrayList<>();
        List<BlockPos> injectors = List.of(new BlockPos(1, 1, 1), new BlockPos(3, 1, 1), new BlockPos(3, 1, 3));
        for (int index = 0; index < injectors.size(); index++) {
            boolean card = index != 1;
            EnergyInjectorBlockEntity injector = LogicPadTests.injectorAt(helper, injectors.get(index));
            if (card) {
                injector.linkUpgrades().setStackInSlot(EnergyInjectorBlockEntity.SLOT_CARD, ModItems.UNBOUND_LINK_CARD.toStack());
            }
            int before = LogicPadTests.heard(owner).size();
            NetworkPickerMenu.open(owner, helper.getLevel(), new LinkedPlace(helper.absolutePos(injectors.get(index)), null));
            LogicPadTests.pick(helper, owner, "One card");
            helper.assertTrue(network.equals(injector.networkId()), "the rig: injector " + index + " goes onto the network");
            List<String> heard = LogicPadTests.heard(owner);
            boolean told = heard.subList(before, heard.size()).contains(taken);
            if (told != (index == 2)) {
                wrong.add((index == 0 ? "the first card" : index == 1 ? "no card" : "a second card") + (told ? " is spoken of" : " is not spoken of"));
            }
        }
        injectors.forEach(at -> manager.leaveInjector(LogicPadTests.injectorAt(helper, at)));
        manager.delete(network, owner);
        helper.assertTrue(wrong.isEmpty(), "an injector put onto a network with a card: " + wrong);
        helper.succeed();
    }

    /**
     * Handing over a network that is a team's says whose team counts from then on, and that is what happens: whoever gives it
     * away stays invited, their team mate's pad comes off. A private one says nothing of teams.
     */
    @GameTest(template = PLATFORM, batch = TEAMS)
    public static void handingATeamsNetworkOverSaysWhoseTeamCountsThen(GameTestHelper helper) {
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "ag-owner");
        ServerPlayer mate = testPlayer(helper, "ag-mate");
        ServerPlayer heir = testPlayer(helper, "ag-heir");
        StandInTeams teams = new StandInTeams();
        teams.teams.put(owner.getUUID(), "builders");
        teams.teams.put(mate.getUUID(), "builders");
        teams.teams.put(heir.getUUID(), "others");
        UUID network = network(helper, owner);
        manager.invite(network, owner, heir.getUUID(), "ag-heir");
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        with(teams, () -> {
            manager.join(face(helper, SOURCE_PAD), network, owner);
            String team = "gui.actualgenerators.picker.member.transfer.armed.team";
            for (Sharing sharing : List.of(Sharing.PRIVATE, Sharing.TEAM)) {
                manager.share(network, owner, sharing);
                NetworkPickerMenu picker = open(helper, owner, SOURCE_PAD);
                List<String> asked = picker.askedAgain(NetworkPickerMenu.BUTTON_TRANSFER_BASE).stream().map(PadPressTests::key).toList();
                helper.assertValueEqual(asked.contains(team), sharing == Sharing.TEAM, "whether handing a " + sharing + " network over speaks of the heir's team, in " + asked);
            }
            manager.join(face(helper, NEAR_PAD), network, mate);
            helper.assertTrue(face(helper, NEAR_PAD).isLinked(), "the rig: a team mate's pad is on it");
            NetworkPickerMenu picker = open(helper, owner, SOURCE_PAD);
            picker.clickMenuButton(owner, picker.pressOf(NetworkPickerMenu.BUTTON_TRANSFER_BASE));
            helper.assertTrue(manager.isOwner(network, heir), "the rig: it is the heir's now");
            helper.assertTrue(!face(helper, NEAR_PAD).isLinked(), "the pad of the old owner's team mate is off it, as the question says");
            helper.assertTrue(face(helper, SOURCE_PAD).isLinked(), "the old owner's stays, since they are invited");
        });
        helper.succeed();
    }

    /**
     * What the window says of the pads of somebody it takes off is what happens to them: they go from a private network, from a
     * team's unless they are of that team, and stay on one that is open to all.
     */
    @GameTest(template = PLATFORM, batch = TEAMS)
    public static void removingAMemberSaysWhatBecomesOfTheirPads(GameTestHelper helper) {
        LinkNetworkManager manager = manager(helper);
        StandInTeams teams = new StandInTeams();
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        with(teams, () -> {
            for (Sharing sharing : Sharing.values()) {
                for (boolean mate : new boolean[]{false, true}) {
                    String what = "on a " + sharing + " network, somebody " + (mate ? "of the owner's team" : "of no team");
                    ServerPlayer owner = testPlayer(helper, "ag-o" + sharing.ordinal() + mate);
                    ServerPlayer guest = testPlayer(helper, "ag-g" + sharing.ordinal() + mate);
                    // A team for each round: the pad remembers who linked it in the last one.
                    teams.teams.put(owner.getUUID(), what);
                    if (mate) {
                        teams.teams.put(guest.getUUID(), what);
                    }
                    UUID network = network(helper, owner);
                    manager.invite(network, owner, guest.getUUID(), "ag-guest");
                    manager.join(face(helper, SOURCE_PAD), network, owner);
                    manager.share(network, owner, sharing);
                    manager.join(face(helper, NEAR_PAD), network, guest);
                    helper.assertTrue(face(helper, NEAR_PAD).isLinked(), "the rig: their pad is on it, " + what);
                    NetworkPickerMenu picker = open(helper, owner, SOURCE_PAD);
                    List<String> asked = picker.askedAgain(NetworkPickerMenu.BUTTON_MEMBER_BASE).stream().map(PadPressTests::key).toList();
                    String says = "gui.actualgenerators.picker.member.remove.armed.hint" + switch (sharing) {
                        case PRIVATE -> "";
                        case TEAM -> ".team";
                        case PUBLIC -> ".public";
                    };
                    helper.assertValueEqual(asked.getLast(), says, "what the window says " + what);
                    picker.clickMenuButton(owner, picker.pressOf(NetworkPickerMenu.BUTTON_MEMBER_BASE));
                    boolean stays = sharing == Sharing.PUBLIC || sharing == Sharing.TEAM && mate;
                    helper.assertValueEqual(face(helper, NEAR_PAD).isLinked(), stays, "whether their pad stays " + what);
                    manager.leave(face(helper, NEAR_PAD));
                    manager.leave(face(helper, SOURCE_PAD));
                }
            }
        });
        helper.succeed();
    }

    /**
     * The button beside the owner goes through Private, Team and Public with a left click and
     * back with a right, and with no mod that has teams through Private and Public alone.
     */
    @GameTest(template = PLATFORM, batch = TEAMS)
    public static void whoMayUseANetworkGoesOnWithALeftClickAndBackWithARight(GameTestHelper helper) {
        LinkNetworkManager manager = manager(helper);
        barrel(helper, SOURCE);
        for (boolean there : new boolean[]{true, false}) {
            // Another player each time, and the pad theirs: one is answered eight presses a tick.
            ServerPlayer owner = testPlayer(helper, "ag-owner-" + there);
            UUID network = network(helper, owner);
            manager.leave(face(helper, SOURCE_PAD));
            face(helper, SOURCE_PAD).setPlacer(owner.getUUID());
            manager.join(face(helper, SOURCE_PAD), network, owner);
            List<Sharing> all = there ? List.of(Sharing.PRIVATE, Sharing.TEAM, Sharing.PUBLIC) : List.of(Sharing.PRIVATE, Sharing.PUBLIC);
            with(there ? new StandInTeams() : null, () -> {
                NetworkPickerMenu picker = open(helper, owner, SOURCE_PAD);
                helper.assertValueEqual(picker.sharings(), all, "what the button says it goes through, teams " + there);
                for (boolean back : new boolean[]{false, true}) {
                    List<Sharing> seen = new ArrayList<>(List.of(manager.sharing(network)));
                    for (int press = 0; press < all.size(); press++) {
                        helper.assertTrue(picker.clickMenuButton(owner, back ? NetworkPickerMenu.BUTTON_SHARED_BACK
                                : NetworkPickerMenu.BUTTON_SHARED), "a press of the button is taken");
                        LinkNetworkManager.Summary shown = row(picker, network);
                        helper.assertTrue(shown != null && shown.access().sharing() == manager.sharing(network),
                                "the window shows what the network is set to");
                        seen.add(manager.sharing(network));
                    }
                    List<Sharing> wanted = new ArrayList<>(back ? all.reversed() : all);
                    if (back) {
                        wanted.addFirst(Sharing.PRIVATE);
                    } else {
                        wanted.add(Sharing.PRIVATE);
                    }
                    helper.assertValueEqual(seen, wanted, (back ? "right" : "left") + " clicks with teams " + there);
                }
            });
        }
        helper.succeed();
    }

    /**
     * Who may use a network comes back from the world's save, each of the three; one saved before
     * there were teams is private or public, as it was.
     */
    @GameTest(template = PLATFORM, batch = TEAMS)
    public static void whoMayUseANetworkComesBackFromTheSave(GameTestHelper helper) {
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "ag-owner");
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        with(new StandInTeams(), () -> {
            for (Sharing sharing : Sharing.values()) {
                UUID network = network(helper, owner);
                helper.assertTrue(manager.share(network, owner, sharing), "the rig: a network set to " + sharing);
                CompoundTag saved = manager.save(new CompoundTag(), registries);
                helper.assertValueEqual(LinkNetworkManager.load(saved, registries).sharing(network), sharing, "a network saved as " + sharing);
                for (Tag entry : saved.getList("Networks", Tag.TAG_COMPOUND)) {
                    ((CompoundTag) entry).remove("Team");
                }
                helper.assertValueEqual(LinkNetworkManager.load(saved, registries).sharing(network),
                        sharing == Sharing.TEAM ? Sharing.PRIVATE : sharing, "and in a save from before there were teams");
            }
        });
        helper.succeed();
    }

    /**
     * The owner gives a network another name in the picker, whichever network the block is on:
     * its pads say the new one at once, and nothing else about it changes. A guest may not, a
     * blank name is none, a long one is cut, and a window its player lost renames nothing.
     */
    @GameTest(template = PLATFORM)
    public static void aNetworksOwnerGivesItAnotherName(GameTestHelper helper) {
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "ag-owner");
        ServerPlayer guest = testPlayer(helper, "ag-guest");
        UUID network = network(helper, owner);
        String old = manager.networkName(network);
        helper.assertTrue(manager.invite(network, owner, guest.getUUID(), "ag-guest"), "the rig: the guest is invited");
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        manager.join(face(helper, SOURCE_PAD), network, owner);
        int colour = manager.colour(network);

        NetworkPickerMenu guests = open(helper, guest, SOURCE_PAD);
        LinkNetworkManager.Summary theirs = row(guests, network);
        helper.assertTrue(theirs != null && !NetworkPickerMenu.canRename(theirs), "a guest's row has no pencil");
        guests.rename(guest, network, "Taken");
        helper.assertValueEqual(manager.networkName(network), old, "the name after a guest gave it another");

        // From a block on no network at all: the pencil is the row's.
        NetworkPickerMenu picker = open(helper, owner, NEAR_PAD);
        LinkNetworkManager.Summary mine = row(picker, network);
        helper.assertTrue(mine != null && NetworkPickerMenu.canRename(mine), "the owner's row has one");
        picker.rename(owner, network, "   ");
        helper.assertValueEqual(manager.networkName(network), old, "the name after a blank one");
        picker.rename(owner, network, "  Smelter line ");
        helper.assertValueEqual(manager.networkName(network), "Smelter line", "the name the owner gave it");
        helper.assertValueEqual(face(helper, SOURCE_PAD).networkName(), "Smelter line", "what its pad says at once");
        helper.assertTrue(row(picker, network) != null && row(picker, network).name().equals("Smelter line"), "and the open window");
        helper.assertTrue(face(helper, SOURCE_PAD).isLinked() && manager.colour(network) == colour && manager.canAccess(network, guest),
                "its pads, its colour and its guests stay");
        picker.rename(owner, network, "x".repeat(LinkNetworkManager.MAX_NAME_LENGTH + 5));
        helper.assertValueEqual(manager.networkName(network), "x".repeat(LinkNetworkManager.MAX_NAME_LENGTH), "a name too long");

        // The window over a pad that went onto somebody else's network is nobody's any more.
        ServerPlayer other = testPlayer(helper, "ag-other");
        manager.join(face(helper, NEAR_PAD), network(helper, other), other);
        picker.rename(owner, network, "Late");
        helper.assertValueEqual(manager.networkName(network), "x".repeat(LinkNetworkManager.MAX_NAME_LENGTH),
                "the name after a window its player may no longer use gave it another");
        helper.succeed();
    }

    /**
     * The search leaves the networks with the typed letters in their name or their owner's, in the
     * list's order and as their places in it: the row found presses its own network. Enter joins
     * the first of them, with nothing typed the Linking Tool's last network, and otherwise nothing.
     * The box is there only while there are more networks than rows.
     */
    @GameTest(template = PLATFORM)
    public static void theSearchInThePickerFindsNamesAndOwners(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper, "ag-search");
        List<LinkNetworkManager.Summary> choices = new ArrayList<>();
        for (String each : List.of("Base:Ada", "Iron smelter:Bo", "Ore line:Ada", "Quarry:Cy", "SMELTER two:Cy", "Storage:Bo", "Tunnel:Bo", "Workshop:Cy")) {
            choices.add(new LinkNetworkManager.Summary(UUID.randomUUID(), each.split(":")[0], 0, 0, 0,
                    new LinkNetworkManager.Access(each.split(":")[1], Sharing.PRIVATE, true)));
        }
        NetworkPickerMenu few = picker(helper, player, choices, null);
        helper.assertTrue(!few.searches(), "eight networks fit the eight rows, so there is no search box");
        choices.add(new LinkNetworkManager.Summary(UUID.randomUUID(), "Ada's farm", 0, 0, 0,
                new LinkNetworkManager.Access("", Sharing.PUBLIC, false)));
        NetworkPickerMenu many = picker(helper, player, choices, null);
        helper.assertTrue(many.searches(), "a ninth does not, so there is one");

        helper.assertValueEqual(many.found(" "), List.of(0, 1, 2, 3, 4, 5, 6, 7, 8), "nothing typed");
        helper.assertValueEqual(many.found("smelter"), List.of(1, 4), "a word of the name, in any case");
        helper.assertValueEqual(many.found("ada"), List.of(0, 2, 8), "an owner, and a name with the owner's in it");
        helper.assertValueEqual(many.found(" QUA "), List.of(3), "with blanks round it");
        helper.assertValueEqual(many.found("nether"), List.of(), "what none of them has");

        helper.assertValueEqual(many.enterJoins("smelter"), 1, "the row Enter joins with a word typed");
        helper.assertValueEqual(many.enterJoins("nether"), -1, "with nothing found");
        helper.assertValueEqual(many.enterJoins(""), -1, "with nothing typed and no last network");
        helper.assertValueEqual(picker(helper, player, choices, choices.get(5).id()).enterJoins(""), 5, "with nothing typed, the last network");
        helper.succeed();
    }

    private static NetworkPickerMenu picker(GameTestHelper helper, ServerPlayer player, List<LinkNetworkManager.Summary> choices,
                                            @Nullable UUID remembered) {
        return new NetworkPickerMenu(1, player.getInventory(), helper.absolutePos(SOURCE_PAD), Direction.NORTH,
                new NetworkPickerMenu.Snapshot(List.copyOf(choices), Optional.empty(), false, List.of(),
                        Optional.ofNullable(remembered), NetworkPickerMenu.Opening.HARMLESS));
    }

    /**
     * Closing a network, or claiming one that is nobody's, takes everybody else's pads off it, and opening it again brings none
     * back. So the first press only asks and the wheel leaves the button alone while there are any, and nobody is asked for
     * nothing. A window that has not heard of a pad yet is told, and closes nothing with that press.
     */
    @GameTest(template = PLATFORM)
    public static void closingANetworkAsksWhileSomebodyElsesPadIsOnIt(GameTestHelper helper) {
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "ag-owner");
        ServerPlayer guest = testPlayer(helper, "ag-guest");
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        UUID network = network(helper, owner);
        manager.join(face(helper, SOURCE_PAD), network, owner);
        helper.assertTrue(manager.share(network, owner, Sharing.PUBLIC), "the rig: the network is open");
        manager.join(face(helper, NEAR_PAD), network, guest);

        NetworkPickerMenu picker = open(helper, owner, SOURCE_PAD);
        for (int button : new int[] {NetworkPickerMenu.BUTTON_SHARED, NetworkPickerMenu.BUTTON_SHARED_BACK}) {
            helper.assertTrue(picker.asksTwice(button), "closing a network with a guest's pad on it asks first, button " + button);
        }
        helper.assertTrue(picker.turns().getFirst().asks(), "and the wheel leaves the button alone then");
        helper.assertTrue(picker.clickMenuButton(owner, NetworkPickerMenu.BUTTON_SHARED), "the second press is one the server takes");
        helper.assertTrue(manager.sharing(network) == Sharing.PRIVATE && !face(helper, NEAR_PAD).isLinked(), "it closes, and the guest's pad is off");
        helper.assertTrue(face(helper, SOURCE_PAD).isLinked(), "the owner's stays");

        helper.assertTrue(!picker.asksTwice(NetworkPickerMenu.BUTTON_SHARED) && !picker.turns().getFirst().asks(),
                "opening a network asks nothing");
        while (manager.sharing(network) != Sharing.PUBLIC) {
            helper.assertTrue(picker.clickMenuButton(owner, NetworkPickerMenu.BUTTON_SHARED), "the network opens step by step");
        }
        helper.assertTrue(!picker.asksTwice(NetworkPickerMenu.BUTTON_SHARED), "with the owner's own pad alone on it, closing it asks nothing either");
        // The guest is back while the window is open.
        manager.join(face(helper, NEAR_PAD), network, guest);
        picker.clickMenuButton(owner, NetworkPickerMenu.BUTTON_SHARED);
        helper.assertTrue(face(helper, NEAR_PAD).isLinked() && manager.sharing(network) == Sharing.PUBLIC,
                "a press of a window that has not heard of the guest's pad closed the network");
        helper.assertTrue(picker.asksTwice(NetworkPickerMenu.BUTTON_SHARED), "and it has heard of it now");

        // Nothing is loaded in a book that belongs to no world: whose the pads are it cannot say.
        manager.leave(face(helper, NEAR_PAD));
        helper.assertTrue(!manager.sharingTakesOff(network, Sharing.PRIVATE), "the guest's pad is off, and closing takes nothing");
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        helper.assertTrue(LinkNetworkManager.load(manager.save(new CompoundTag(), registries), registries).sharingTakesOff(network, Sharing.PRIVATE),
                "a pad in a chunk that is away counts as somebody else's");
        helper.succeed();
    }

    /** The same of a network from before networks had owners: whoever claims it closes it. */
    @GameTest(template = PLATFORM)
    public static void claimingANetworkAsksWhileSomebodyElsesPadIsOnIt(GameTestHelper helper) {
        LinkNetworkManager manager = manager(helper);
        ServerPlayer claimer = testPlayer(helper, "ag-claimer");
        ServerPlayer guest = testPlayer(helper, "ag-guest");
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        UUID network = manager.create("Old " + UUID.randomUUID(), helper.getLevel().dimension());
        manager.join(face(helper, SOURCE_PAD), network, claimer);
        helper.assertTrue(!open(helper, claimer, SOURCE_PAD).asksTwice(NetworkPickerMenu.BUTTON_CLAIM), "with their own pad alone on it a claim asks nothing");
        manager.join(face(helper, NEAR_PAD), network, guest);
        NetworkPickerMenu picker = open(helper, claimer, SOURCE_PAD);
        helper.assertTrue(picker.asksTwice(NetworkPickerMenu.BUTTON_CLAIM), "a claim with a guest's pad on the network asks first");
        helper.assertTrue(picker.clickMenuButton(claimer, NetworkPickerMenu.BUTTON_CLAIM), "the second press is one the server takes");
        helper.assertTrue(manager.isOwner(network, claimer) && !face(helper, NEAR_PAD).isLinked(), "it is theirs, and the guest's pad is off");
        helper.succeed();
    }

    /**
     * An old network without an owner that was open to all is private once it is claimed, as the button says ("make it yours and
     * private"): the claim says it would take a guest's pad off, takes it off, and lets nobody on after it.
     */
    @GameTest(template = PLATFORM)
    public static void claimingAnOpenNetworkClosesIt(GameTestHelper helper) {
        LinkNetworkManager manager = manager(helper);
        ServerPlayer claimer = testPlayer(helper, "ag-claimer");
        ServerPlayer guest = testPlayer(helper, "ag-guest");
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        UUID network = manager.create("Old " + UUID.randomUUID(), helper.getLevel().dimension());
        helper.assertTrue(manager.share(network, guest, Sharing.PUBLIC), "the rig: a network nobody owns is anybody's to open");
        manager.join(face(helper, SOURCE_PAD), network, claimer);
        manager.join(face(helper, NEAR_PAD), network, guest);
        NetworkPickerMenu picker = open(helper, claimer, SOURCE_PAD);
        boolean asks = picker.asksTwice(NetworkPickerMenu.BUTTON_CLAIM);
        helper.assertTrue(picker.clickMenuButton(claimer, NetworkPickerMenu.BUTTON_CLAIM), "the press is one the server takes");
        helper.assertValueEqual(manager.sharing(network), Sharing.PRIVATE, "who else may use a network that was open to all once somebody made it theirs and private");
        helper.assertTrue(!face(helper, NEAR_PAD).isLinked() && !manager.canAccess(network, guest), "a guest is still on the network that was claimed");
        helper.assertTrue(asks, "a claim that takes a guest's pad off an open network does not ask first");
        helper.succeed();
    }

    /** The first press on a member's cross says what becomes of their pads; where somebody set the network to Private since, the second one did something else. */
    @GameTest(template = PLATFORM)
    public static void aMemberGoesOnlyByTheSharingTheirRowSpokeOf(GameTestHelper helper) {
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "ag-owner");
        ServerPlayer operator = testPlayer(helper, "ag-operator", 4);
        ServerPlayer guest = testPlayer(helper, "ag-guest");
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        UUID network = network(helper, owner);
        manager.invite(network, owner, guest.getUUID(), "ag-guest");
        manager.share(network, owner, Sharing.PUBLIC);
        manager.join(face(helper, SOURCE_PAD), network, owner);
        manager.join(face(helper, NEAR_PAD), network, guest);
        NetworkPickerMenu picker = open(helper, owner, SOURCE_PAD);
        int cross = NetworkPickerMenu.BUTTON_MEMBER_BASE;
        helper.assertValueEqual(PadPressTests.key(picker.askedAgain(cross).getLast()), "gui.actualgenerators.picker.member.remove.armed.hint.public",
                "the rig: what the first press says");
        manager.share(network, operator, Sharing.PRIVATE);
        helper.assertTrue(picker.sharing() == Sharing.PUBLIC, "the rig: the owner's window has not heard of it");
        picker.clickMenuButton(owner, picker.pressOf(cross));
        helper.assertTrue(face(helper, NEAR_PAD).isLinked(), "a press that said their pads stay took them off");
        helper.assertTrue(picker.sharing() == Sharing.PRIVATE, "and the window has heard of the change now");
        helper.assertValueEqual(PadPressTests.key(picker.askedAgain(cross).getLast()), "gui.actualgenerators.picker.member.remove.armed.hint",
                "what the next press says");
        picker.clickMenuButton(owner, picker.pressOf(cross));
        helper.assertTrue(!face(helper, NEAR_PAD).isLinked(), "asked anew, the member goes and their pad with them");
        helper.succeed();
    }

    /** The same for the crown: the first press speaks of the heir's team only where the network is a team's, and a team's pads go with it. */
    @GameTest(template = PLATFORM)
    public static void aNetworkIsHandedOverOnlyByTheSharingItsWindowShows(GameTestHelper helper) {
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "ag-owner");
        ServerPlayer operator = testPlayer(helper, "ag-operator", 4);
        ServerPlayer heir = testPlayer(helper, "ag-heir");
        barrel(helper, SOURCE);
        UUID network = network(helper, owner);
        manager.invite(network, owner, heir.getUUID(), "ag-heir");
        manager.join(face(helper, SOURCE_PAD), network, owner);
        NetworkPickerMenu picker = open(helper, owner, SOURCE_PAD);
        int crown = NetworkPickerMenu.BUTTON_TRANSFER_BASE;
        manager.share(network, operator, Sharing.PUBLIC);
        helper.assertTrue(picker.sharing() == Sharing.PRIVATE, "the rig: the owner's window has not heard of it");
        picker.clickMenuButton(owner, picker.pressOf(crown));
        helper.assertTrue(manager.isOwner(network, owner), "a network went to its heir by a press of a window that knew it as private");
        helper.assertTrue(picker.sharing() == Sharing.PUBLIC, "and the window has heard of the change now");
        picker.clickMenuButton(owner, picker.pressOf(crown));
        helper.assertTrue(manager.isOwner(network, heir), "asked anew, it is the heir's");
        helper.succeed();
    }

    /** Two windows on one network: a press of the one that has not heard of the other's step would go on from there, to a setting nobody chose. */
    @GameTest(template = PLATFORM)
    public static void aPressGoesOnlyFromTheSharingItsWindowShows(GameTestHelper helper) {
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "ag-owner");
        ServerPlayer operator = testPlayer(helper, "ag-operator", 4);
        barrel(helper, SOURCE);
        UUID network = network(helper, owner);
        manager.join(face(helper, SOURCE_PAD), network, owner);
        for (int button : new int[] {NetworkPickerMenu.BUTTON_SHARED, NetworkPickerMenu.BUTTON_SHARED_BACK}) {
            NetworkPickerMenu first = open(helper, owner, SOURCE_PAD);
            NetworkPickerMenu second = open(helper, operator, SOURCE_PAD);
            Sharing before = manager.sharing(network);
            helper.assertTrue(second.clickMenuButton(operator, button) && manager.sharing(network) != before, "the rig: the operator's press takes it one on, button " + button);
            Sharing chosen = manager.sharing(network);
            helper.assertTrue(first.sharing() == before, "the rig: the owner's window has not heard of it");
            first.clickMenuButton(owner, button);
            helper.assertTrue(manager.sharing(network) == chosen, "a press of a window that shows " + before + " took " + chosen + " to " + manager.sharing(network));
            helper.assertTrue(first.sharing() == chosen, "and its window has heard of it now");
        }
        helper.succeed();
    }
}
