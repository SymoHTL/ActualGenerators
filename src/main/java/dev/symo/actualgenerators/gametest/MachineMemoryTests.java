package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadChannels;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.LazySlots;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.InaccessibleObjectException;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** What a block of ours keeps in memory for as long as it is loaded: a base has thousands of pads and injectors, and most of what one could do it never does. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class MachineMemoryTests {
    private static final String PLATFORM = "platform";
    private static final BlockPos ONE = new BlockPos(1, 2, 2);
    private static final BlockPos TWIN = new BlockPos(3, 2, 2);
    /** Bytes a block may keep that has no line in {@link #MOST}: a hatch, a machine with a few slots. */
    private static final long MOST_OF_A_SMALL_ONE = 1_200;
    /** Bytes the others may keep: what they had on 2026-12-31, and a tenth; the Block Shifter 20 more, for what waits in it, and 240 for its two tanks and its second Filter slot; the Harvester 40 for such a slot. Of the three stores ten kilobytes are the rings of their statistics. */
    private static final Map<String, Long> MOST = Map.ofEntries(
            Map.entry("logic_pad", 560L), Map.entry("energy_injector", 900L), Map.entry("crate", 200L), Map.entry("flux_rack", 200L),
            Map.entry("photovore", 1_570L), Map.entry("geothermal_tap", 1_900L),
            Map.entry("tesla_array", 1_900L), Map.entry("crude_blast_furnace", 1_960L), Map.entry("electric_blast_furnace", 2_000L),
            Map.entry("chemical_reactor", 2_160L), Map.entry("refinery", 2_160L), Map.entry("growth_chamber", 2_160L),
            Map.entry("resonance_crusher", 2_320L), Map.entry("particle_collider", 2_200L), Map.entry("drilling_rig", 2_370L), Map.entry("arc_pylon", 2_640L), Map.entry("containment_cell", 3_200L),
            Map.entry("block_shifter", 5_040L), Map.entry("pump", 5_100L), Map.entry("harvester", 5_340L),
            Map.entry("flux_vault", 14_900L), Map.entry("stratum_tank", 15_000L), Map.entry("depot", 15_100L));
    /** Past a transfer pass, in which a machine looks at what stands beside it. */
    private static final int A_PASS = 12;

    private MachineMemoryTests() {
    }

    // ------------------------------------------------------------------ the whole of it

    /**
     * What every block entity of ours holds on to that another of its kind does not hold too, laid down alone and left for a
     * while, and again once it came out of a save, as nearly all of a base did. An array with room for everything a block might be set to one day shows here as soon as it is written.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 4000)
    public static void noBlockNobodyHasSetUpKeepsMoreThanItNeeds(GameTestHelper helper) {
        Map<String, Long> weights = new TreeMap<>();
        List<String> tooMuch = new ArrayList<>();
        var steps = helper.startSequence();
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            BlockState state = entry.get().defaultBlockState();
            if (!state.hasBlockEntity()) {
                continue;
            }
            String name = entry.getId().getPath();
            steps.thenExecute(() -> {
                for (BlockPos at : List.of(ONE, TWIN)) {
                    helper.setBlock(at, state);
                    if (helper.getBlockEntity(at) instanceof LogicPadBlockEntity) {
                        helper.setBlock(at.north(), Blocks.BARREL);
                        LogicPadTests.pad(helper, at, Direction.NORTH);
                    }
                }
            });
            steps.thenIdle(A_PASS);
            steps.thenExecute(() -> {
                weigh(helper, name, "", weights, tooMuch);
                List.of(ONE, TWIN).forEach(at -> Saves.reload(helper, at));
            });
            steps.thenIdle(A_PASS);
            steps.thenExecute(() -> {
                weigh(helper, name, " out of a save", weights, tooMuch);
                for (BlockPos at : List.of(ONE, TWIN)) {
                    helper.setBlock(at, Blocks.AIR);
                    helper.setBlock(at.north(), Blocks.AIR);
                }
            });
        }
        steps.thenExecute(() -> {
            ActualGenerators.LOGGER.info("[weight] {}", weights);
            helper.assertTrue(weights.size() > 40, "the rig: only " + weights.size() / 2 + " blocks weighed");
            helper.assertTrue(tooMuch.isEmpty(), tooMuch.size() + " blocks keep more than they may, nobody having touched them: "
                    + tooMuch.stream().limit(3).toList());
        });
        steps.thenSucceed();
    }

    private static void weigh(GameTestHelper helper, String block, String when, Map<String, Long> weights, List<String> tooMuch) {
        Map<String, Long> kept = keptByOne(helper);
        long bytes = kept.values().stream().mapToLong(Long::longValue).sum();
        weights.put(block + when, bytes);
        if (bytes > MOST.getOrDefault(block, MOST_OF_A_SMALL_ONE)) {
            tooMuch.add(block + when + " keeps " + bytes + " bytes: " + heaviest(kept));
        }
    }

    /** What only the block at {@link #ONE} keeps, by class, and not the same one at {@link #TWIN} too. */
    private static Map<String, Long> keptByOne(GameTestHelper helper) {
        Set<Object> theirs = Collections.newSetFromMap(new IdentityHashMap<>());
        kept(helper.getBlockEntity(TWIN), Set.of(), theirs);
        return kept(helper.getBlockEntity(ONE), theirs, Collections.newSetFromMap(new IdentityHashMap<>()));
    }

    /** All that hangs on something of ours, in bytes. */
    static long bytesOf(Object root) {
        return kept(root, Set.of(), Collections.newSetFromMap(new IdentityHashMap<>())).values().stream().mapToLong(Long::longValue).sum();
    }

    private static String heaviest(Map<String, Long> kept) {
        return kept.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(6)
                .map(each -> each.getKey() + " " + each.getValue()).collect(Collectors.joining(", "));
    }

    /** Bytes by class of all that hangs on {@code root} and is not in {@code shared}, as a machine with 4-byte pointers lays it out. */
    private static Map<String, Long> kept(Object root, Set<Object> shared, Set<Object> seen) {
        Map<String, Long> bytes = new TreeMap<>();
        Deque<Object> open = new ArrayDeque<>(List.of(root));
        while (!open.isEmpty()) {
            Object at = open.pop();
            if (isTheGames(at) || shared.contains(at) || !seen.add(at)) {
                continue;
            }
            List<Object> inside = new ArrayList<>();
            long own = (weigh(at, inside) + 7) / 8 * 8;
            bytes.merge(at.getClass().getSimpleName().isEmpty() ? at.getClass().getName().replaceAll(".*\\.", "") : at.getClass().getSimpleName(), own, Long::sum);
            inside.stream().filter(Objects::nonNull).forEach(open::push);
        }
        return bytes;
    }

    private static boolean isTheGames(Object at) {
        return at instanceof Level || at instanceof MinecraftServer || at instanceof BlockState || at instanceof Block || at instanceof Item
                || at instanceof BlockEntityType<?> || at instanceof Enum<?> || at instanceof Class<?> || at instanceof ResourceKey<?>
                || at instanceof Holder<?> || at instanceof Registry<?> || at instanceof BlockCapability<?, ?>
                || at instanceof DataComponentType<?> || at instanceof DataComponentMap || at instanceof LinkNetworkManager;
    }

    /** The bytes of one object without what it points at, which goes into {@code inside}. */
    private static long weigh(Object at, List<Object> inside) {
        Class<?> type = at.getClass();
        if (at instanceof Object[] row) {
            Collections.addAll(inside, row);
        }
        if (type.isArray()) {
            return 16 + (long) Array.getLength(at) * size(type.getComponentType());
        }
        if (at instanceof String text) {
            return 24 + 16 + text.length();
        }
        if (type.getName().startsWith("java.")) {
            // The JDK shows nobody its fields: a table's row and what a node of it takes.
            if (at instanceof Map<?, ?> map) {
                inside.addAll(map.keySet());
                inside.addAll(map.values());
                return 64 + 48L * map.size();
            }
            if (at instanceof Collection<?> all) {
                inside.addAll(all);
                return 40 + 4L * all.size();
            }
            return 24;
        }
        // Each lookup NeoForge keeps is listened for at its block, by an object that hangs there and not here.
        long bytes = at instanceof BlockCapabilityCache<?, ?> ? 12 + 40 : 12;
        for (Class<?> each = type; each != null && each != Object.class; each = each.getSuperclass()) {
            for (Field field : each.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                bytes += size(field.getType());
                if (!field.getType().isPrimitive()) {
                    try {
                        field.setAccessible(true);
                        inside.add(field.get(at));
                    } catch (IllegalAccessException | InaccessibleObjectException e) {
                        throw new GameTestAssertException("the rig: cannot look into " + each.getName() + "." + field.getName() + ": " + e);
                    }
                }
            }
        }
        return bytes;
    }

    private static int size(Class<?> type) {
        return type == long.class || type == double.class ? 8 : type == short.class || type == char.class ? 2
                : type == byte.class || type == boolean.class ? 1 : 4;
    }

    /**
     * What the record of a network keeps beside its pads and its injector: one sends, one receives, on one channel for one
     * kind. A row with room for every channel and kind there is shows here.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aNetworkOfTwoPadsKeepsNoMoreThanItNeeds(GameTestHelper helper) {
        PadFace from = sending(helper);
        helper.startSequence()
                .thenExecuteAfter(40, () -> {
                    helper.assertTrue(LogicPadTests.barrel(helper, ONE.north()).getItem(0).isEmpty(), "the rig: the network has sent something");
                    LinkNetworkManager manager = LogicPadTests.manager(helper);
                    Map<?, ?> networks = Objects.requireNonNull(ObfuscationReflectionHelper.getPrivateValue(LinkNetworkManager.class, manager, "networks"));
                    Set<Object> blocks = Collections.newSetFromMap(new IdentityHashMap<>());
                    for (BlockPos at : List.of(ONE, TWIN)) {
                        kept(helper.getBlockEntity(at), Set.of(), blocks);
                    }
                    kept(LogicPadTests.injector(helper), Set.of(), blocks);
                    Map<String, Long> kept = kept(networks.get(from.networkId()), blocks, Collections.newSetFromMap(new IdentityHashMap<>()));
                    ActualGenerators.LOGGER.info("[weight] a network {}", kept);
                    // One for each chunk its pads stand in, and the edge of a chunk may run through the plot.
                    helper.assertTrue(kept.remove("ChunkSeen") != null, "the rig: a network knows no chunk");
                    long bytes = kept.values().stream().mapToLong(Long::longValue).sum();
                    helper.assertTrue(bytes > 200 && bytes < 1_720, "a network of two pads keeps " + bytes + " bytes: " + heaviest(kept));
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ slots

    /** Slots nobody has put anything into are one list for all blocks, and nothing that goes into one block's shows in another's. */
    @GameTest(template = PLATFORM)
    public static void emptySlotsAreSharedAndFullOnesAreNot(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ItemStack iron = new ItemStack(Items.IRON_INGOT, 5);
        LazySlots other = new LazySlots(4);
        helper.assertValueEqual(other.serializeNBT(registries), new ItemStackHandler(4).serializeNBT(registries), "what is saved of four empty slots");
        for (int way = 0; way < 3; way++) {
            LazySlots slots = new LazySlots(4) {
                @Override
                public boolean isItemValid(int slot, ItemStack stack) {
                    return stack.is(Items.IRON_INGOT);
                }
            };
            helper.assertTrue(list(slots) == list(other), "two blocks with four empty slots each keep a list of their own");
            slots.setStackInSlot(1, ItemStack.EMPTY);
            slots.insertItem(1, new ItemStack(Items.DIRT), false);
            slots.insertItem(1, iron.copy(), true);
            slots.extractItem(1, 1, false);
            helper.assertTrue(list(slots) == list(other), "slots nothing went into have a list of their own");
            if (way == 0) {
                slots.setStackInSlot(1, iron.copy());
            } else if (way == 1) {
                helper.assertTrue(slots.insertItem(1, iron.copy(), false).isEmpty(), "five ingots go into an empty slot");
            } else {
                LazySlots saved = new LazySlots(4);
                saved.setStackInSlot(1, iron.copy());
                slots.deserializeNBT(registries, saved.serializeNBT(registries));
            }
            helper.assertTrue(slots.getStackInSlot(1).getCount() == 5 && slots.getStackInSlot(0).isEmpty() && slots.getSlots() == 4,
                    "what lies in slots filled the way " + way + ": " + list(slots));
            for (int slot = 0; slot < 4; slot++) {
                helper.assertTrue(other.getStackInSlot(slot).isEmpty() && new LazySlots(4).getStackInSlot(slot).isEmpty(),
                        "what went into one block's slots the way " + way + " lies in another's");
            }
            helper.assertValueEqual(slots.extractItem(1, 64, false).getCount(), 5, "ingots taken out again");
            CompoundTag empty = slots.serializeNBT(registries);
            slots.deserializeNBT(registries, empty);
            helper.assertTrue(list(slots) == list(other), "slots that came empty out of a save have a list of their own");
        }
        helper.succeed();
    }

    private static NonNullList<ItemStack> list(ItemStackHandler slots) {
        return Objects.requireNonNull(ObfuscationReflectionHelper.getPrivateValue(ItemStackHandler.class, slots, "stacks"));
    }

    // ------------------------------------------------------------------ channels

    /** The card of each of the eighty channels and kinds of a pad is found again, whichever were set before it, and none that was not. */
    @GameTest(template = PLATFORM)
    public static void everyChannelAndKindOfAPadIsFoundAgain(GameTestHelper helper) {
        helper.setBlock(ONE, ModBlocks.LOGIC_PAD.get());
        helper.setBlock(ONE.north(), Blocks.BARREL);
        LogicPadTests.pad(helper, ONE, Direction.NORTH);
        PadFace face = LogicPadTests.face(helper, ONE);
        Random random = new Random(80);
        PadChannels cards = Objects.requireNonNull(ObfuscationReflectionHelper.getPrivateValue(PadFace.class, face, "links"));
        TransferKind[] kinds = TransferKind.all();
        for (int round = 0; round < 20; round++) {
            cards.clear();
            PadChannel[] laid = new PadChannel[PadFace.CHANNELS * kinds.length];
            for (int left : random.ints(0, laid.length).distinct().limit(laid.length).toArray()) {
                laid[left] = face.link(left / kinds.length, kinds[left % kinds.length]);
                for (int place = 0; place < laid.length; place++) {
                    PadChannel found = face.linkIfSet(place / kinds.length, kinds[place % kinds.length]);
                    if (found != laid[place] || found != null && (found.index() != place / kinds.length || found.kind() != kinds[place % kinds.length])) {
                        throw new GameTestAssertException("after the card of place " + left + " was laid, place " + place + " has "
                                + (found == null ? "none" : "the one of channel " + found.index() + " for " + found.kind()));
                    }
                }
                helper.assertTrue(List.of(cards.all()).equals(Arrays.stream(laid).filter(Objects::nonNull).toList()), "the cards of a pad are out of order");
            }
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ what stands beside

    /** A pad that was put on a block has looked at it once, and keeps only the lookup of what it moves. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aPadKeepsOnlyTheLookupOfWhatItMoves(GameTestHelper helper) {
        PadFace from = sending(helper);
        helper.assertValueEqual(lookups(from), List.of(), "what a pad that was just put on goes on listening for");
        helper.startSequence()
                .thenExecuteAfter(40, () -> {
                    helper.assertTrue(LogicPadTests.barrel(helper, ONE.north()).getItem(0).isEmpty(), "the rig: the pad sent what lay in its barrel");
                    helper.assertValueEqual(lookups(from).stream().filter(each -> !each.equals("systemTarget")).toList(), List.of("itemTarget"),
                            "what a pad that sends items goes on listening for");
                })
                .thenSucceed();
    }

    /** Two pads on two barrels, on the network of an injector: the first sends what lies in its barrel. */
    private static PadFace sending(GameTestHelper helper) {
        for (BlockPos at : List.of(ONE, TWIN)) {
            helper.setBlock(at.north(), Blocks.BARREL);
            LogicPadTests.pad(helper, at, Direction.NORTH);
        }
        LogicPadTests.linkAll(helper, ONE, TWIN);
        PadFace from = LogicPadTests.face(helper, ONE);
        from.link(0, TransferKind.ITEM).setRole(false, true);
        from.link(0, TransferKind.ITEM).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        LogicPadTests.face(helper, TWIN).link(0, TransferKind.ITEM).setRole(true, false);
        LogicPadTests.barrel(helper, ONE.north()).setItem(0, new ItemStack(Items.IRON_INGOT, 4));
        return from;
    }

    private static List<String> lookups(PadFace face) {
        return List.of("itemTarget", "fluidTarget", "energyTarget", "chemicalTarget", "systemTarget").stream()
                .filter(field -> ObfuscationReflectionHelper.getPrivateValue(PadFace.class, face, field) != null).toList();
    }

    /**
     * A machine at rest has asked each face once and only listens. A store that comes up past one of them without a block update is
     * drawn from the first time, and the second, and past the face where there was none until then.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 1200)
    public static void whatComesUpBesideAMachineAtRestIsFoundEveryTime(GameTestHelper helper) {
        helper.setBlock(ONE, ModBlocks.ENERGY_INJECTOR.get());
        EnergyInjectorBlockEntity injector = helper.getBlockEntity(ONE);
        List<BlockPos> sides = List.of(ONE.above(), ONE.north(), ONE.above(), ONE.above(), ONE.south());
        sides.forEach(at -> helper.setBlock(at, ForeignInventories.STAND_IN));
        var steps = helper.startSequence();
        long[] had = new long[1];
        // A word from a neighbour that still has nothing is not the last one the injector listens to.
        steps.thenIdle(60);
        steps.thenExecute(() -> sides.forEach(at -> ForeignInventories.offer(helper, at, "nothing")));
        for (int round = 0; round < sides.size(); round++) {
            BlockPos at = sides.get(round);
            String which = "the store of FE that came up in round " + round;
            steps.thenIdle(60);
            steps.thenExecute(() -> {
                helper.assertTrue(injector.isAtRest(), "the rig: with nothing beside it, an Energy Injector rests before " + which);
                had[0] = injector.energyStorage().stored();
                ForeignInventories.offer(helper, at, new ForeignInventories.Battery(1_000, 1_000, 1_000));
            });
            steps.thenIdle(A_PASS);
            steps.thenExecute(() -> {
                helper.assertValueEqual(injector.energyStorage().stored() - had[0], 1_000L, "FE an Energy Injector drew from " + which);
                ForeignInventories.offer(helper, at, "nothing");
            });
        }
        steps.thenSucceed();
    }
}
