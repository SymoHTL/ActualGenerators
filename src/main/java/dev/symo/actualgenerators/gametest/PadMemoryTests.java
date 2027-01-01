package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkedPlace;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadChannels;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.logistics.PadSummary;
import dev.symo.actualgenerators.logistics.PatternParts;
import dev.symo.actualgenerators.logistics.PatternTargets;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.StatisticsMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** What a pad keeps in memory: a base has thousands of them, and each is set up on a channel or two of its sixteen. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadMemoryTests {
    private static final String ARENA = "arena";
    private static final List<BlockPos> MACHINES = List.of(new BlockPos(4, 2, 2), new BlockPos(6, 2, 2));
    private static final BlockPos DOOR = PatternPushTests.PUSHER.south();
    private static final BlockPos ELSEWHERE = new BlockPos(9, 2, 4);

    private PadMemoryTests() {
    }

    /** A network its owner deleted is gone from memory too, with all it was set to, also where it was the last one. */
    @GameTest(template = ARENA)
    public static void aDeletedNetworkIsKeptByNothing(GameTestHelper helper) {
        LinkNetworkManager manager = LinkNetworkManager.load(new CompoundTag(), helper.getLevel().registryAccess());
        Player player = LogicPadTests.testPlayer(helper);
        UUID id = manager.create("last", Level.OVERWORLD, player);
        Map<?, ?> due = Objects.requireNonNull(ObfuscationReflectionHelper.getPrivateValue(LinkNetworkManager.class, manager, "due"));
        helper.assertValueEqual(due.size(), 1, "the rig: ticks a new network waits for");
        helper.assertTrue(manager.delete(id, player), "the rig: its owner deletes a network with nothing on it");
        helper.assertTrue(due.isEmpty(), "a network that was deleted still waits for its turn, and nothing ticks to pass it over");
        helper.succeed();
    }

    /**
     * A pad makes a channel's card when somebody sets it or has it on the screen. Each thing that walks all sixteen channels of
     * a pad only looks: with every card made up front a pad was twelve kilobytes, and a look that makes them brings that back.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void whateverLooksAtAPadMakesNoCardOnIt(GameTestHelper helper) {
        MACHINES.forEach(at -> helper.setBlock(at, Blocks.BARREL));
        PadFace door = PatternPushTests.mixedRig(helper, MACHINES, TransferKind.ITEM);
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        UUID network = Objects.requireNonNull(door.networkId());
        List<BlockPos> pads = List.of(DOOR, MACHINES.get(0).south(), MACHINES.get(1).south(), ELSEWHERE);
        helper.setBlock(ELSEWHERE.north(), Blocks.BARREL);
        LogicPadTests.pad(helper, ELSEWHERE, Direction.NORTH);
        PadFace other = LogicPadTests.face(helper, ELSEWHERE);
        manager.join(other, network);
        // One that sends of itself, a redstone level that is read off the block and one that is put out.
        other.link(3, TransferKind.ITEM).setRole(false, true);
        other.link(3, TransferKind.ITEM).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        other.link(4, TransferKind.REDSTONE).setRole(false, true);
        other.link(4, TransferKind.REDSTONE).setSignalSource(SignalSource.COMPARATOR);
        door.link(4, TransferKind.REDSTONE).setRole(true, false);
        LogicPadTests.face(helper, pads.get(1)).link(3, TransferKind.ITEM).setRole(true, false);
        LogicPadTests.barrel(helper, ELSEWHERE.north()).setItem(0, new ItemStack(Items.RAW_IRON, 5));
        ServerPlayer player = LogicPadTests.testPlayer(helper);

        Map<String, String> made = new LinkedHashMap<>();
        swept(helper, pads);
        var steps = helper.startSequence();
        steps.thenExecuteAfter(60, () -> {
            helper.assertTrue(LogicPadTests.barrel(helper, ELSEWHERE.north()).getItem(0).isEmpty(), "the rig: the network moved what lay there");
            made.put("a pass of its network", swept(helper, pads));

            pads.forEach(at -> LogicPadTests.padBlock(helper, at).getUpdateTag(helper.getLevel().registryAccess()));
            made.put("what a client is told", swept(helper, pads));

            pads.forEach(at -> PadSummary.of(LogicPadTests.padBlock(helper, at), player));
            made.put("what Jade shows", swept(helper, pads));

            manager.pads(network).forEach(ref -> manager.overviewPad(network, ref));
            made.put("the overview's list", swept(helper, pads));

            PadFace door1 = LogicPadTests.face(helper, DOOR);
            helper.assertTrue(door1.patternTargets(EnumSet.of(Direction.SOUTH), PatternTargets.Eye.PLAIN).lines().size() > 1,
                    "the rig: the door leads to the machines");
            made.put("where a Push leads", swept(helper, pads));

            helper.assertTrue(door1.pushWhole(new PatternParts(List.of(new ItemStack(Items.RAW_IRON)), List.of(), List.of()),
                    EnumSet.of(Direction.SOUTH), null), "the rig: the door pushes a pattern");
            made.put("a pattern pushed whole", swept(helper, pads));

            helper.setBlock(ELSEWHERE.south(), Blocks.REDSTONE_BLOCK);
            helper.setBlock(ELSEWHERE.south(), Blocks.AIR);
            made.put("a signal beside it", swept(helper, pads));

            // A card that is there is wiped where it lies, for a paste does not start its clock again: so this pad has none.
            made(LogicPadTests.face(helper, pads.get(2))).clear();
            PadSnapshot.of(LogicPadTests.face(helper, ELSEWHERE)).applyTo(LogicPadTests.face(helper, pads.get(2)), player, true);
            made.put("a Config Card", swept(helper, pads));

            LogicPadTests.face(helper, pads.get(1)).hasAnythingSet();
            pads.forEach(at -> Saves.reload(helper, at));
            made.put("a save and a load", swept(helper, pads));

            LogicPadMenu window = PadLabelFilterTests.window(helper, player, ELSEWHERE);
            for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
                for (PadAction action : PadAction.values()) {
                    window.worksOn(channel, null, action);
                }
                PadWindowText.doneOn(LogicPadTests.face(helper, ELSEWHERE), channel);
            }
            window.broadcastChanges();
            made.put("its window", swept(helper, pads));
            player.closeContainer();

            NetworkOverviewMenu.open(player, new LinkedPlace(helper.absolutePos(DOOR), Direction.NORTH),
                    Objects.requireNonNull(manager.overview(network)), NetworkOverviewMenu.Tab.LIVE);
        });
        steps.thenExecuteFor(30, () -> player.containerMenu.broadcastChanges());
        steps.thenExecute(() -> {
            made.put("the overview, open", swept(helper, pads));
            StatisticsMenu.openNetwork(player, network, null);
        });
        steps.thenExecuteFor(30, () -> player.containerMenu.broadcastChanges());
        steps.thenExecute(() -> {
            helper.assertTrue(player.containerMenu instanceof StatisticsMenu, "the rig: the statistics are open");
            made.put("the statistics, open", swept(helper, pads));
            made.values().removeIf(String::isEmpty);
            helper.assertTrue(made.isEmpty(), "cards nobody set, made by whatever only looks at a pad: " + made);
            int kept = pads.stream().mapToInt(at -> made(LogicPadTests.face(helper, at)).all().length).sum();
            helper.assertTrue(kept > 5 && kept < 12, "four pads keep the cards that are set and no more, and they keep " + kept);
        });
        steps.thenSucceed();
    }

    /** How many cards those pads have that say nothing and where the first one lies, or "" for none; they are taken off again. */
    private static String swept(GameTestHelper helper, List<BlockPos> pads) {
        int blank = 0;
        String first = "";
        for (BlockPos at : pads) {
            PadChannels cards = made(LogicPadTests.face(helper, at));
            PadChannel[] all = cards.all();
            cards.clear();
            for (PadChannel card : all) {
                if (!card.isBlank()) {
                    cards.add(card);
                } else if (blank++ == 0) {
                    first = ", the first on pad " + pads.indexOf(at) + " on channel " + card.index() + " for " + card.kind();
                }
            }
        }
        return blank == 0 ? "" : blank + first;
    }

    private static PadChannels made(PadFace face) {
        return Objects.requireNonNull(ObfuscationReflectionHelper.getPrivateValue(PadFace.class, face, "links"), "the rig: a pad's cards");
    }
}
