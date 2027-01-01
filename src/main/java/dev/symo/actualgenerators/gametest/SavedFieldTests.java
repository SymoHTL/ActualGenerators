package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.generator.TeslaArrayBlockEntity;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Every field of a block entity of ours that can change comes back from a save, or says why not
 * ({@link NotSaved}). {@link Saves#survivesASave} compares what a save WRITES, so a field the
 * save never writes is invisible to it: the Impact Dynamo's warm window (2026-12-12) ended on
 * every reload, and the Resonance Crusher's progress was saved while the recipe it belonged to
 * was not, so the first tick after every load started the crush again (2026-12-13).
 *
 * <p>The walk: every block of ours with a block entity, placed fresh (a pad block with a pad on
 * one face); every non-static field declared by a class of ours from the entity down, and through
 * any object of ours it holds (a field, an array's or a list's first element, a map's first
 * value), four deep. A field it can set is set to another value of its type, the entity is saved
 * and loaded the way a chunk loads it, the copy's field is read, and the field is put back. Where
 * a type has more than one other value, more are tried (one up, one down, each of the low bits of
 * an int, every other constant of an enum), so a field held in a range or a mask still has one
 * that comes back. An element of an array is walked at both ends; a collection is walked by adding
 * one element. A field that did not come back alone is tried once more with every other field set
 * too, for a save that writes a field only beside another (the lot's recipe and whether it makes
 * a fluid).
 *
 * <p>What it cannot set it names: a final field of another mod's type, and a field of a type it
 * has no second value for (a record, a list of block entities). Those go into the {@code [fields]}
 * lines of the log, by type, never into the pass.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class SavedFieldTests {
    private static final String EMPTY = "empty";
    private static final String OURS = "dev.symo.actualgenerators.";
    /** From a pad block to its pad, to what that is set to, to one channel's card, to what is in it. */
    private static final int DEPTH = 4;
    /** A plain field, not an element of it. */
    private static final int WHOLE = -1;
    /** A collection, walked by adding one element. */
    private static final int GROWS = -2;

    private SavedFieldTests() {
    }

    /** How a walk got from the block entity to the object that holds a field. */
    private record Step(Field field, Object key) {
        Object from(Object holder) throws IllegalAccessException {
            Object value = field.get(holder);
            if (key == null || value == null) {
                return value;
            }
            if (value.getClass().isArray()) {
                int index = (Integer) key;
                return index < Array.getLength(value) ? Array.get(value, index) : null;
            }
            if (value instanceof List<?> list) {
                int index = (Integer) key;
                return index < list.size() ? list.get(index) : null;
            }
            if (value instanceof Map<?, ?> map) {
                return map.get(key);
            }
            return null;
        }

        String name() {
            return field.getDeclaringClass().getSimpleName() + "." + field.getName() + (key == null ? "" : "[]");
        }
    }

    /** One field (or one element of an array field, or a collection field), reached from the block entity through {@code steps}. */
    private record Reach(List<Step> steps, Field field, int element) {
        Object holder(Object entity) throws IllegalAccessException {
            Object at = entity;
            for (Step step : steps) {
                at = at == null ? null : step.from(at);
            }
            return at;
        }

        /** The type of what is set: the field's, the array's element's or the collection's element's. */
        Class<?> type() {
            if (element == GROWS) {
                return elementType(field);
            }
            return element == WHOLE ? field.getType() : field.getType().getComponentType();
        }

        Object read(Object holder) throws IllegalAccessException {
            Object value = field.get(holder);
            return element >= 0 && value != null ? Array.get(value, element) : value;
        }

        void write(Object holder, Object value) throws IllegalAccessException {
            if (element >= 0) {
                Array.set(field.get(holder), element, value);
            } else {
                field.set(holder, value);
            }
        }

        String name() {
            StringBuilder name = new StringBuilder();
            for (Step step : steps) {
                name.append(step.name()).append(" > ");
            }
            name.append(field.getDeclaringClass().getSimpleName()).append('.').append(field.getName());
            if (element == GROWS) {
                name.append(" (one more)");
            } else if (element >= 0) {
                name.append('[').append(element).append(']');
            }
            return name.toString();
        }
    }

    /** What the walk found for one field, over every block entity it was reached on. */
    private static final class Outcome {
        final Set<String> cameBackOn = new TreeSet<>();
        final Map<String, String> lostOn = new TreeMap<>();
        NotSaved mark;
    }

    @GameTest(template = EMPTY)
    public static void everyFieldOfABlockEntityComesBackFromASaveOrSaysWhyNot(GameTestHelper helper) {
        BlockPos spot = new BlockPos(1, 1, 1);
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        Map<String, Outcome> outcomes = new TreeMap<>();
        Map<String, Set<String>> notWalked = new TreeMap<>();
        Set<String> markedHolders = new TreeSet<>();
        Set<String> entities = new TreeSet<>();
        int blocks = 0;
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            BlockState state = entry.get().defaultBlockState();
            if (!state.hasBlockEntity()) {
                continue;
            }
            helper.setBlock(spot, state);
            if (helper.getBlockEntity(spot) instanceof LogicPadBlockEntity) {
                // A pad block holds its pads; a fresh one has none, so one goes on, on a barrel. And that has no card for a channel nobody set.
                helper.setBlock(spot.north(), Blocks.BARREL);
                LogicPadTests.pad(helper, spot, Direction.NORTH);
                LogicPadTests.face(helper, spot).link(0, TransferKind.ITEM);
            }
            BlockEntity entity = helper.getBlockEntity(spot);
            helper.assertTrue(entity != null, entry.getId() + " has a block entity once placed");
            entities.add(entity.getClass().getSimpleName());
            blocks++;
            String on = entry.getId().getPath();
            List<Reach> reaches = new ArrayList<>();
            reach(entity, List.of(), reaches, notWalked, markedHolders, Collections.newSetFromMap(new IdentityHashMap<>()));
            Map<Reach, String> lostHere = new java.util.LinkedHashMap<>();
            for (Reach reach : reaches) {
                String lost = comesBack(entity, reach, registries);
                if (lost != null) {
                    lostHere.put(reach, lost);
                }
            }
            if (!lostHere.isEmpty()) {
                lostHere.keySet().removeAll(comeBackBesideTheRest(entity, reaches, lostHere.keySet(), registries));
            }
            for (Reach reach : reaches) {
                Outcome outcome = outcomes.computeIfAbsent(reach.name(), name -> new Outcome());
                outcome.mark = reach.field().getAnnotation(NotSaved.class);
                if (lostHere.containsKey(reach)) {
                    outcome.lostOn.put(on, lostHere.get(reach));
                } else {
                    outcome.cameBackOn.add(on);
                }
            }
            helper.setBlock(spot, Blocks.AIR);
            helper.setBlock(spot.north(), Blocks.AIR);
        }
        helper.killAllEntitiesOfClass(ItemEntity.class);
        List<String> lost = new ArrayList<>();
        List<String> corrected = new ArrayList<>();
        List<String> wrongMarks = new ArrayList<>();
        int marked = 0;
        for (var each : outcomes.entrySet()) {
            Outcome outcome = each.getValue();
            if (outcome.mark != null) {
                marked++;
                if (outcome.mark.value().isBlank()) {
                    wrongMarks.add(each.getKey() + " is marked @NotSaved without a reason");
                } else if (!outcome.cameBackOn.isEmpty()) {
                    wrongMarks.add(each.getKey() + " is marked @NotSaved and comes back from a save on "
                            + outcome.cameBackOn + ": take the mark off");
                }
            } else if (!outcome.lostOn.isEmpty() && outcome.cameBackOn.isEmpty()) {
                String first = outcome.lostOn.values().iterator().next();
                lost.add(each.getKey() + " (" + first + ", on " + outcome.lostOn.keySet() + ")");
            } else if (!outcome.lostOn.isEmpty()) {
                // The save writes it (it came back elsewhere); these blocks' loads hold it to what they allow.
                corrected.add(each.getKey() + " on " + outcome.lostOn.keySet());
            }
        }
        Map<String, Integer> notWalkedCount = new TreeMap<>();
        notWalked.forEach((type, fields) -> notWalkedCount.put(type, fields.size()));
        ActualGenerators.LOGGER.info("[fields] {} fields walked over {} blocks ({} block entity classes): {} come back,"
                        + " {} marked not saved, {} lost; {} holders marked not saved as a whole; not walked: {}",
                outcomes.size(), blocks, entities.size(), outcomes.size() - marked - lost.size(), marked, lost.size(),
                markedHolders.size(), notWalkedCount);
        notWalked.forEach((type, fields) -> ActualGenerators.LOGGER.info("[fields] not walked, {}: {}", type, fields));
        for (String line : corrected) {
            ActualGenerators.LOGGER.info("[fields] saved, and corrected by the load {}", line);
        }
        for (String line : lost) {
            ActualGenerators.LOGGER.info("[fields] LOST {}", line);
        }
        for (String line : wrongMarks) {
            ActualGenerators.LOGGER.info("[fields] MARK {}", line);
        }
        helper.assertTrue(outcomes.keySet().stream().anyMatch(name -> name.contains("PadChannel.")), "the walk gets to what one channel of a pad is set to");
        helper.assertTrue(blocks > 20 && outcomes.size() > 50,
                "the walk found the blocks with block entities and their fields: " + blocks + " blocks, " + outcomes.size() + " fields");
        if (!lost.isEmpty()) {
            throw new GameTestAssertException(lost.size() + " fields of our block entities do not come back from a save"
                    + " and are not marked @NotSaved with why: " + String.join("; ", lost));
        }
        if (!wrongMarks.isEmpty()) {
            throw new GameTestAssertException(String.join("; ", wrongMarks));
        }
        helper.succeed();
    }

    /**
     * Every block of ours that hears redstone hears it again after a chunk load. What a block
     * heard is not saved (a save would be a lie about a lever moved while the chunk was away),
     * and it was read only when the block was placed and when a neighbour changed, so a machine
     * set to run with a signal stood still beside a lever that was on after every relog, and one
     * set to run without it ran (2026-12-13, found by the walk above). Every block of ours with
     * a machine's block entity, and a pad on a barrel: a redstone block beside it, a reload, and the
     * block says it is powered a few ticks later.
     */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void everyBlockThatHearsRedstoneHearsItAgainAfterALoad(GameTestHelper helper) {
        BlockPos spot = new BlockPos(1, 1, 1);
        List<String> deaf = new ArrayList<>();
        int[] checked = new int[1];
        var sequence = helper.startSequence();
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            BlockState state = entry.get().defaultBlockState();
            if (!state.hasBlockEntity()) {
                continue;
            }
            String name = entry.getId().getPath();
            sequence.thenExecute(() -> {
                        helper.setBlock(spot, state);
                        if (helper.getBlockEntity(spot) instanceof LogicPadBlockEntity) {
                            helper.setBlock(spot.north(), Blocks.BARREL);
                            LogicPadTests.pad(helper, spot, Direction.NORTH);
                        }
                        helper.setBlock(spot.east(), Blocks.REDSTONE_BLOCK);
                    })
                    .thenIdle(1)
                    .thenExecute(() -> {
                        Boolean heard = hears(helper.getBlockEntity(spot));
                        if (heard == null) {
                            return;
                        }
                        helper.assertTrue(heard, "the rig: " + name + " hears the redstone block beside it before the reload");
                        Saves.reload(helper, spot);
                    })
                    .thenIdle(3)
                    .thenExecute(() -> {
                        Boolean heard = hears(helper.getBlockEntity(spot));
                        if (heard != null) {
                            checked[0]++;
                            if (!heard) {
                                deaf.add(name);
                            }
                        }
                        helper.setBlock(spot.east(), Blocks.AIR);
                        helper.setBlock(spot, Blocks.AIR);
                        helper.setBlock(spot.north(), Blocks.AIR);
                    });
        }
        sequence.thenExecute(() -> {
                    helper.killAllEntitiesOfClass(ItemEntity.class);
                    helper.assertTrue(checked[0] > 15, "the walk found the blocks that hear redstone: " + checked[0]);
                    helper.assertTrue(deaf.isEmpty(), deaf.size() + " of " + checked[0] + " blocks no longer hear the"
                            + " redstone block beside them three ticks after a reload: " + deaf);
                })
                .thenSucceed();
    }

    /** Whether the block entity says it is powered; null for one that hears no redstone. */
    private static Boolean hears(BlockEntity entity) {
        if (entity instanceof HatchBlockEntity) {
            // A hatch has no redstone mode and no tick of its own (HatchBlock has no ticker), so
            // nothing reads its power; a redstone hatch hears for its controller, never for itself.
            return null;
        }
        if (entity instanceof MachineBlockEntity machine) {
            return machine.isPowered();
        }
        if (entity instanceof LogicPadBlockEntity padBlock) {
            return padBlock.isPowered();
        }
        return null;
    }

    /** Every field reachable from {@code holder} that a value can be set into, added to {@code into}. */
    private static void reach(Object holder, List<Step> steps, List<Reach> into, Map<String, Set<String>> notWalked,
                              Set<String> markedHolders, Set<Object> seen) {
        if (holder == null || steps.size() > DEPTH || !seen.add(holder)) {
            return;
        }
        for (Class<?> type = holder.getClass(); type != null && type.getName().startsWith(OURS); type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                int modifiers = field.getModifiers();
                if (Modifier.isStatic(modifiers) || field.isSynthetic()) {
                    continue;
                }
                field.setAccessible(true);
                Object value;
                try {
                    value = field.get(holder);
                } catch (IllegalAccessException e) {
                    throw new GameTestAssertException("cannot read " + type.getSimpleName() + "." + field.getName() + ": " + e);
                }
                if (value != null && value.getClass().isHidden()) {
                    // A lambda: what it captures is the entity itself, which is being walked.
                    continue;
                }
                Class<?> kind = field.getType();
                if (!Modifier.isFinal(modifiers) && othersThan(kind, value) != null) {
                    into.add(new Reach(steps, field, WHOLE));
                    continue;
                }
                String name = new Reach(steps, field, WHOLE).name();
                if (field.isAnnotationPresent(NotSaved.class)) {
                    // Marked as a whole: someone else's object (a network), or one worked out again on load.
                    markedHolders.add(name);
                    continue;
                }
                if (kind.isArray() && kind.getComponentType().isArray() && (!Modifier.isFinal(modifiers) || ours(firstOf(value)))) {
                    // The walk goes one row deep: twelve fields of a pad's links were never looked at behind such an array.
                    throw new GameTestAssertException(name + " is an array of arrays, and nobody can say what in it comes back from a save: make it one row");
                }
                if (value != null && kind.isArray() && kind.getComponentType().isPrimitive()) {
                    int length = Array.getLength(value);
                    if (length > 0 && othersThan(kind.getComponentType(), Array.get(value, 0)) != null) {
                        into.add(new Reach(steps, field, 0));
                        if (length > 1) {
                            into.add(new Reach(steps, field, length - 1));
                        }
                        continue;
                    }
                }
                if (value instanceof Collection<?> && elementType(field) != null && othersThan(elementType(field), null) != null) {
                    into.add(new Reach(steps, field, GROWS));
                    continue;
                }
                Object inner = null;
                Object key = null;
                if (value != null && kind.isArray() && !kind.getComponentType().isPrimitive()) {
                    for (int index = 0; index < Array.getLength(value) && inner == null; index++) {
                        inner = Array.get(value, index);
                        key = index;
                    }
                } else if (value instanceof List<?> list && !list.isEmpty()) {
                    inner = list.getFirst();
                    key = 0;
                } else if (value instanceof Map<?, ?> map && !map.isEmpty()) {
                    var first = map.entrySet().iterator().next();
                    inner = first.getValue();
                    key = first.getKey();
                } else {
                    inner = value;
                }
                if (ours(inner)) {
                    List<Step> deeper = new ArrayList<>(steps);
                    deeper.add(new Step(field, key));
                    reach(inner, deeper, into, notWalked, markedHolders, seen);
                } else if (!Modifier.isFinal(modifiers) || value != null && !(value instanceof Number)
                        && !(value instanceof Boolean) && !(value instanceof Enum<?>) && !(value instanceof String)) {
                    String typeName = (Modifier.isFinal(modifiers) ? "final " : "") + kind.getSimpleName();
                    notWalked.computeIfAbsent(typeName, any -> new TreeSet<>()).add(name);
                }
            }
        }
    }

    /** The first thing in an array, however many arrays it lies in; null where there is none. */
    private static Object firstOf(Object value) {
        Object first = value;
        while (first != null && first.getClass().isArray()) {
            first = Array.getLength(first) == 0 ? null : Array.get(first, 0);
        }
        return first;
    }

    /** An object of ours worth walking into: not an enum or a record (nothing to set) and not a block entity. */
    private static boolean ours(Object value) {
        return value != null && value.getClass().getName().startsWith(OURS) && !(value instanceof Enum<?>)
                && !value.getClass().isRecord() && !value.getClass().isHidden() && !(value instanceof BlockEntity);
    }

    /** The element type a collection field names, or null when it names none a walk can make. */
    private static Class<?> elementType(Field field) {
        if (field.getGenericType() instanceof ParameterizedType parameterized) {
            Type[] arguments = parameterized.getActualTypeArguments();
            if (arguments.length == 1 && arguments[0] instanceof Class<?> element) {
                return element;
            }
        }
        return null;
    }

    /** Null when the field comes back; otherwise what happened, for the message. */
    private static String comesBack(BlockEntity entity, Reach reach, HolderLookup.Provider registries) {
        String trouble = "not in the save";
        try {
            Object holder = reach.holder(entity);
            if (holder == null) {
                return "its holder is gone";
            }
            if (reach.element() == GROWS) {
                return grows(entity, reach, holder, registries);
            }
            Object original = reach.read(holder);
            for (Object value : candidates(entity, reach, original, registries)) {
                reach.write(holder, value);
                try {
                    BlockEntity copy = reload(entity, registries);
                    if (copy == null) {
                        trouble = "the entity does not load with " + value;
                        continue;
                    }
                    Object copyHolder = reach.holder(copy);
                    if (copyHolder != null && same(reach.read(copyHolder), value)) {
                        return null;
                    }
                } catch (RuntimeException e) {
                    trouble = "the save throws with " + value + ": " + e;
                } finally {
                    reach.write(holder, original);
                }
            }
        } catch (IllegalAccessException e) {
            throw new GameTestAssertException("cannot set " + reach.name() + ": " + e);
        }
        return trouble;
    }

    /** A collection with one more element in it: null when the copy has it too. */
    @SuppressWarnings("unchecked")
    private static String grows(BlockEntity entity, Reach reach, Object holder, HolderLookup.Provider registries)
            throws IllegalAccessException {
        Collection<Object> collection = (Collection<Object>) reach.read(holder);
        Object value = othersThan(reach.type(), null).getFirst();
        // Four cells are four cells: a list of a fixed length holds the value in its first place instead.
        List<Object> fixed = collection instanceof net.minecraft.core.NonNullList<?> && !canGrow(collection)
                ? (List<Object>) collection : null;
        Object before = fixed == null ? null : fixed.set(0, value);
        if (fixed == null) {
            collection.add(value);
        }
        try {
            BlockEntity copy = reload(entity, registries);
            if (copy == null) {
                return "the entity does not load with one more " + value;
            }
            Object copyHolder = reach.holder(copy);
            if (copyHolder != null && reach.read(copyHolder) instanceof Collection<?> back
                    && back.stream().anyMatch(each -> same(each, value))) {
                return null;
            }
            return "one more " + value + " is not in the save";
        } catch (RuntimeException e) {
            return "the save throws with one more " + value + ": " + e;
        } finally {
            if (fixed == null) {
                collection.removeIf(each -> each == value);
            } else {
                fixed.set(0, before);
            }
        }
    }

    private static boolean canGrow(Collection<Object> collection) {
        try {
            Object more = collection.iterator().next();
            collection.add(more);
            ((List<Object>) collection).removeLast();
            return true;
        } catch (UnsupportedOperationException | java.util.NoSuchElementException e) {
            return !(e instanceof UnsupportedOperationException);
        }
    }

    /**
     * The fields of {@code lost} that come back when every field the walk can set is set at once:
     * a save that writes a field only beside another one (a lot's recipe and whether it makes a
     * fluid) does keep it.
     */
    private static Set<Reach> comeBackBesideTheRest(BlockEntity entity, List<Reach> reaches, Set<Reach> lost,
                                                   HolderLookup.Provider registries) {
        Set<Reach> cameBack = new java.util.HashSet<>();
        List<Runnable> undo = new ArrayList<>();
        Map<Reach, Object> set = new java.util.HashMap<>();
        try {
            for (Reach reach : reaches) {
                Object holder = reach.holder(entity);
                if (holder == null || reach.element() == GROWS) {
                    continue;
                }
                Object original = reach.read(holder);
                List<Object> values = candidates(entity, reach, original, registries);
                if (values.isEmpty()) {
                    continue;
                }
                Object value = values.getFirst();
                reach.write(holder, value);
                set.put(reach, value);
                undo.addFirst(() -> {
                    try {
                        reach.write(holder, original);
                    } catch (IllegalAccessException e) {
                        throw new GameTestAssertException("cannot put back " + reach.name() + ": " + e);
                    }
                });
            }
            BlockEntity copy = reload(entity, registries);
            for (Reach reach : lost) {
                Object copyHolder = copy == null || !set.containsKey(reach) ? null : reach.holder(copy);
                if (copyHolder != null && same(reach.read(copyHolder), set.get(reach))) {
                    cameBack.add(reach);
                }
            }
        } catch (IllegalAccessException | RuntimeException e) {
            ActualGenerators.LOGGER.info("[fields] {} with every field set at once: {}", entity.getClass().getSimpleName(), e.toString());
        } finally {
            undo.forEach(Runnable::run);
        }
        return cameBack;
    }

    /**
     * The values to try for a field: every other value of its type but the one a copy loaded
     * from the save as it stands has. A field the save never writes takes its fresh value on
     * every load, and that value set and read back would look saved.
     */
    private static List<Object> candidates(BlockEntity entity, Reach reach, Object original, HolderLookup.Provider registries)
            throws IllegalAccessException {
        BlockEntity copy = reload(entity, registries);
        Object copyHolder = copy == null ? null : reach.holder(copy);
        Object fresh = copyHolder == null ? null : reach.read(copyHolder);
        List<Object> values = new ArrayList<>();
        for (Object value : othersThan(reach.type(), original)) {
            if (copyHolder == null || !same(value, fresh)) {
                values.add(value);
            }
        }
        return values;
    }

    /** Saved and loaded the way a chunk loads it; null when the load fails. */
    private static BlockEntity reload(BlockEntity entity, HolderLookup.Provider registries) {
        CompoundTag saved = entity.saveWithFullMetadata(registries);
        return BlockEntity.loadStatic(entity.getBlockPos(), entity.getBlockState(), saved, registries);
    }

    /** Values of {@code type} other than {@code now}, or null when the walk has no second value for it. */
    private static List<Object> othersThan(Class<?> type, Object now) {
        if (type == int.class || type == Integer.class) {
            int value = now == null ? 0 : (Integer) now;
            List<Object> others = new ArrayList<>(List.of(value + 1, value - 1));
            for (int bit = 0; bit < 8; bit++) {
                others.add(value ^ (1 << bit));
            }
            return others;
        }
        if (type == long.class || type == Long.class) {
            long value = now == null ? 0 : (Long) now;
            return List.of(value + 1, value - 1);
        }
        if (type == short.class) {
            short value = (Short) now;
            return List.of((short) (value + 1), (short) (value - 1));
        }
        if (type == byte.class) {
            byte value = (Byte) now;
            List<Object> others = new ArrayList<>(List.of((byte) (value + 1), (byte) (value - 1)));
            for (byte small = 0; small < 8; small++) {
                if (small != value && small != value + 1 && small != value - 1) {
                    others.add(small);
                }
            }
            return others;
        }
        if (type == float.class) {
            float value = (Float) now;
            return List.of(value + 0.25F, value - 0.25F);
        }
        if (type == double.class) {
            double value = (Double) now;
            return List.of(value + 0.25, value - 0.25);
        }
        if (type == boolean.class) {
            return List.of(!(Boolean) now);
        }
        if (type.isEnum()) {
            List<Object> others = new ArrayList<>();
            for (Object constant : type.getEnumConstants()) {
                if (constant != now) {
                    others.add(constant);
                }
            }
            return others;
        }
        if (type == String.class) {
            return List.of(now == null ? "walked" : now + "x");
        }
        if (type == UUID.class) {
            return List.of(new UUID(7, 11));
        }
        if (type == BlockPos.class) {
            return List.of(now == null ? new BlockPos(3, 4, 5) : ((BlockPos) now).offset(1, 2, 3));
        }
        if (type == ResourceLocation.class) {
            return List.of(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "walked"));
        }
        if (type == ItemStack.class) {
            return List.of(new ItemStack(Items.COBBLESTONE, 3));
        }
        if (type == FluidStack.class) {
            return List.of(new FluidStack(Fluids.WATER, 250));
        }
        return null;
    }

    private static boolean same(Object a, Object b) {
        if (a instanceof ItemStack one && b instanceof ItemStack other) {
            return ItemStack.matches(one, other);
        }
        if (a instanceof FluidStack one && b instanceof FluidStack other) {
            return FluidStack.matches(one, other);
        }
        return Objects.equals(a, b);
    }

    /**
     * A game time out of the future, from a world whose clock was set back or from another world's
     * building: the wait it stands for is one whole wait at most, and not years. A beam that was
     * driven in the future would hold until then with nothing driving it.
     */
    @GameTest(template = "platform")
    public static void aSavedTimeIsNeverFurtherAwayThanItsWait(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        long far = helper.getLevel().getGameTime() + 50_000_000;
        BlockPos beside = new BlockPos(0, 1, 0);
        BlockPos ring = new BlockPos(4, 1, 4);
        helper.setBlock(ring, ModBlocks.PARTICLE_COLLIDER.get());
        helper.setBlock(at, ModBlocks.TESLA_ARRAY.get());
        helper.setBlock(beside, ModBlocks.GROWTH_CHAMBER.get());
        Saves.reload(helper, at, saved -> {
            saved.putLong("NextSeed", far);
            saved.putLong("StormUntil", far);
        });
        Saves.reload(helper, beside, saved -> saved.putLong("QuietUntil", far));
        Saves.reload(helper, ring, saved -> saved.putLong("DrivenAt", far));
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            if (!(helper.getBlockEntity(at) instanceof TeslaArrayBlockEntity array)) {
                throw new GameTestAssertException("no Tesla Array");
            }
            aWaitOf(helper, array.seedCooldownLeft(), ServerConfig.valueOr(ServerConfig.TESLA_SEED_COOLDOWN, 48_000), "to the next seeding");
            aWaitOf(helper, array.stormTicksLeft(), ServerConfig.valueOr(ServerConfig.TESLA_STORM_TICKS, 24_000), "of its storm");
            BlockEntity chamber = helper.getBlockEntity(beside);
            aWaitOf(helper, chamber.saveWithoutMetadata(helper.getLevel().registryAccess()).getLong("QuietUntil") - helper.getLevel().getGameTime(),
                    ServerConfig.valueOr(ServerConfig.CHAMBER_SHAKE_INTERVAL, 100), "a shaken chamber stays quiet");
            drivenByNow(helper, ring, "that came into the world");
            // What a command reads into a block that stands there comes by no loading of a chunk.
            HolderLookup.Provider registries = helper.getLevel().registryAccess();
            CompoundTag saved = helper.getBlockEntity(ring).saveWithoutMetadata(registries);
            saved.putLong("DrivenAt", far);
            helper.getBlockEntity(ring).loadWithComponents(saved, registries);
            drivenByNow(helper, ring, "whose data was put into it");
            Saves.reload(helper, ring, broken -> broken.putLong("DrivenAt", Long.MIN_VALUE));
        }).thenIdle(2).thenExecute(() -> {
            long idle = helper.getLevel().getGameTime()
                    - helper.getBlockEntity(ring).saveWithoutMetadata(helper.getLevel().registryAccess()).getLong("DrivenAt");
            helper.assertTrue(idle >= 0, "the ticks since the beam was driven, for a save that says longer ago than a long counts: " + idle);
        }).thenSucceed();
    }

    private static void drivenByNow(GameTestHelper helper, BlockPos ring, String which) {
        long from = helper.getBlockEntity(ring).saveWithoutMetadata(helper.getLevel().registryAccess()).getLong("DrivenAt")
                - helper.getLevel().getGameTime();
        helper.assertTrue(from <= 0, "the beam of a collider " + which + " was last driven " + from + " ticks from now");
    }

    /** All of the wait, but for the few ticks since the load. */
    private static void aWaitOf(GameTestHelper helper, long left, int whole, String what) {
        helper.assertTrue(left <= whole && left > whole - 5, "ticks " + what + ": " + left + " and the whole of it is " + whole);
    }
}
