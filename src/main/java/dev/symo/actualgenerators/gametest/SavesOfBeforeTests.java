package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.machine.TransferKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntUnaryOperator;

/**
 * What versions before this one saved, read by this one: every block entity, item, network and heat pocket that {@link SaveRecorder}
 * wrote down back then comes back with every value it had. The frozen lists see a key that is gone; only this sees one
 * that is read as another type, a constant that has another name or place, a value that is thrown away.
 *
 * <p>A file is only ever added, one a release, and never written again: the version that made it is gone.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class SavesOfBeforeTests {
    private static final String FOLDER = "saves_of_before";
    private static final byte NO_SWITCH = -1;

    private SavesOfBeforeTests() {
    }

    @GameTest(template = "empty")
    public static void whatAnOlderVersionSavedIsReadWithNothingLost(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        Map<ResourceLocation, Resource> files = helper.getLevel().getServer().getResourceManager()
                .listResources(FOLDER, file -> file.getNamespace().equals(ActualGenerators.MODID));
        Map<String, String> wrong = new LinkedHashMap<>();
        int[] read = {0};
        files.forEach((file, resource) -> {
            ListTag samples;
            try (InputStream in = resource.open()) {
                samples = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap()).getList(SaveRecorder.SAMPLES, Tag.TAG_COMPOUND);
            } catch (IOException e) {
                throw new GameTestAssertException(file + " is not to be read: " + e.getMessage());
            }
            for (Tag entry : samples) {
                read[0]++;
                sample(file.getPath(), (CompoundTag) entry, registries, wrong);
            }
        });
        helper.assertTrue(!files.isEmpty() && read[0] > 200 * files.size(), "only " + read[0] + " samples in " + files.keySet());
        if (!wrong.isEmpty()) {
            throw new GameTestAssertException(wrong.size() + " values of older saves are lost: "
                    + String.join("; ", wrong.values().stream().limit(5).toList()));
        }
        helper.succeed();
    }

    private static void sample(String file, CompoundTag sample, HolderLookup.Provider registries, Map<String, String> wrong) {
        CompoundTag old = sample.getCompound(SaveRecorder.SAVED);
        String name = file.substring(file.lastIndexOf('/') + 1) + ", " + old.getString("id");
        switch (sample.getString(SaveRecorder.KIND)) {
            case SaveRecorder.BLOCK -> {
                CompoundTag wasState = sample.getCompound(SaveRecorder.STATE);
                BlockState state = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), wasState);
                compare(name, "state", wasState, NbtUtils.writeBlockState(state), wrong);
                BlockPos at = new BlockPos(old.getInt("x"), old.getInt("y"), old.getInt("z"));
                BlockEntity entity = BlockEntity.loadStatic(at, state, old.copy(), registries);
                if (entity == null) {
                    wrong.putIfAbsent(name, name + " does not load (the log has why)");
                } else {
                    compare(name, "", old, entity.saveWithFullMetadata(registries), wrong);
                }
            }
            case SaveRecorder.ITEM -> compare(name, "", old, SaveRecorder.readItem(old, registries), wrong);
            case SaveRecorder.NETWORK, SaveRecorder.POCKET -> compare(name + "a " + sample.getString(SaveRecorder.KIND), "", old,
                    SaveRecorder.readFile(sample.getString(SaveRecorder.KIND), old, registries), wrong);
            default -> wrong.putIfAbsent(name, name + " is no kind of sample");
        }
    }

    /** Whatever was saved is there again with its value; what has come since is not asked about. */
    private static void compare(String name, String at, Tag old, Tag now, Map<String, String> wrong) {
        if (old instanceof CompoundTag was && now instanceof CompoundTag is) {
            CompoundTag expected = asReadToday(at, was);
            for (String key : expected.getAllKeys()) {
                if (is.contains(key)) {
                    compare(name, at + "/" + key, expected.get(key), is.get(key), wrong);
                } else {
                    wrong(name, at + "/" + key, "is gone, it was " + expected.get(key), wrong);
                }
            }
        } else if (old instanceof ListTag was && now instanceof ListTag is && was.size() == is.size()) {
            for (int index = 0; index < was.size(); index++) {
                compare(name, at, was.get(index), is.get(index), wrong);
            }
        } else if (old instanceof NumericTag was && now instanceof NumericTag is) {
            // One kept in more room than before reads the old one as well: only the number counts.
            if (was.getAsLong() != is.getAsLong() || was.getAsDouble() != is.getAsDouble()) {
                wrong(name, at, "was " + old + " and is " + now, wrong);
            }
        } else if (!old.equals(now)) {
            wrong(name, at, "was " + old + " and is " + now, wrong);
        }
    }

    private static void wrong(String name, String at, String what, Map<String, String> wrong) {
        wrong.putIfAbsent(name + at, name + at + " " + (what.length() > 160 ? what.substring(0, 160) : what));
    }

    /**
     * The one thing that is meant to be read as something else: the kinds of a channel are switched by nobody any
     * more, and a card that stood still under a kind switched off is off itself. A pad on no network goes by its own
     * switches, a label by its network's. A pad on a network does it once it stands in the world, a Config Card when
     * it is used: until then both keep what they were saved with.
     */
    private static CompoundTag asReadToday(String at, CompoundTag was) {
        if (at.endsWith("/Faces") && !was.hasUUID("Network")) {
            byte[] own = was.getByteArray("KindMasks");
            return withoutSwitches(was, channel -> own[channel]);
        }
        CompoundTag expected = was.copy();
        if (at.endsWith("/" + SaveRecorder.NETWORKS)) {
            ListTag channels = was.getList("Channels", Tag.TAG_COMPOUND);
            CompoundTag labels = expected.getCompound("Labels");
            for (String label : Set.copyOf(labels.getAllKeys())) {
                labels.put(label, withoutSwitches(labels.getCompound(label), channel -> channels.getCompound(channel).getInt("Kinds")));
            }
            if (was.getList("Pads", Tag.TAG_COMPOUND).isEmpty()) {
                expected.getList("Channels", Tag.TAG_COMPOUND).forEach(channel -> ((CompoundTag) channel).remove("Kinds"));
            }
        }
        return expected;
    }

    /** These settings with every card off whose kind was not switched on; one with nothing else set is then no card at all. */
    private static CompoundTag withoutSwitches(CompoundTag settings, IntUnaryOperator switchedOn) {
        CompoundTag expected = settings.copy();
        byte[] switches = settings.getByteArray("KindMasks");
        if (switches.length == 0 || switches[0] == NO_SWITCH) {
            return expected;
        }
        expected.remove("KindMasks");
        ListTag cards = new ListTag();
        for (Tag entry : settings.getList("Channels", Tag.TAG_COMPOUND)) {
            CompoundTag card = ((CompoundTag) entry).copy();
            if ((switchedOn.applyAsInt(card.getByte("Channel")) & 1 << card.getByte("Kind")) == 0) {
                List.of("Insert", "Extract", "Push").forEach(way -> card.putByte(way, (byte) 0));
            }
            if (!saysNothing(card)) {
                cards.add(card);
            }
        }
        expected.put("Channels", cards);
        return expected;
    }

    private static boolean saysNothing(CompoundTag card) {
        TransferKind kind = TransferKind.byOrdinal(card.getByte("Kind"));
        return card.getByte("RedstoneOut") == PadAction.OUT.startsWith(kind).ordinal()
                && card.getAllKeys().stream().filter(key -> !Set.of("Channel", "Kind", "RedstoneOut").contains(key))
                .allMatch(key -> card.get(key) instanceof NumericTag number && number.getAsDouble() == 0);
    }
}
