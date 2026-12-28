package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.network.ModNetwork;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforgespi.language.ModFileScanData;

import java.io.IOException;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * What server and client send each other has the form both sides know. A window's status, a role or a tab goes over as the
 * number of an enum's value, a payload as its fields in order: a client of an older jar reads a new value as another one, or as none.
 * On 2026-12-27 a status was added and the protocol number stayed, so such a client could have joined and seen a machine
 * stand still for no reason. The forms are lines of {@code frozen-wire-forms.txt}; one that changes while
 * {@link ModNetwork#PROTOCOL} is still the list's is red.
 *
 * <p>Every enum of ours is in it, since nothing tells which of them are sent. Not seen: a codec that writes the same fields in
 * another way, and the order of a window's container data.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class WireFormTests {
    private static final String EMPTY = "empty";
    private static final String OURS = "dev.symo.actualgenerators.";
    /** Packages that send nothing, or whose classes a server cannot load. */
    private static final List<String> LEFT_OUT = List.of("gametest.", "bench.", "datagen.", "client.", "compat.");
    private static final String PROTOCOL = "protocol ";
    private static final String HEADER = """
            # What Actual Generators sends between server and client: the protocol number these forms belong to, every enum's
            # values in order, and the fields of every record that is sent.
            # Checked by gametest/WireFormTests on every gametest run. When a line changes: raise ModNetwork.PROTOCOL, then
            # ./gradlew runGameTestServer -Pwriteids (a run that writes fails, since it checked nothing).
            """;

    private WireFormTests() {
    }

    @GameTest(template = EMPTY)
    public static void aChangedWireFormRaisesTheProtocol(GameTestHelper helper) {
        String ids = System.getProperty("actualgenerators.frozenIds");
        if (ids == null) {
            throw new GameTestAssertException("no -Dactualgenerators.frozenIds: the list of wire forms was not read, so nothing was checked");
        }
        Path file = Path.of(ids).resolveSibling("frozen-wire-forms.txt");
        List<String> listed = read(file);
        SortedSet<String> now = forms();
        helper.assertTrue(now.stream().anyMatch(line -> line.startsWith("enum ")) && now.stream().anyMatch(line -> line.startsWith("record ")),
                "found no enum or no record, so nothing was checked");
        boolean raised = !listed.contains(PROTOCOL + ModNetwork.PROTOCOL);
        List<String> gone = listed.stream().filter(line -> !line.startsWith(PROTOCOL) && !now.contains(line)).toList();
        List<String> added = now.stream().filter(line -> !listed.contains(line)).toList();
        boolean changed = !gone.isEmpty() || !added.isEmpty();
        if (changed && !raised) {
            throw new GameTestAssertException("what is sent has changed and the protocol is still " + ModNetwork.PROTOCOL
                    + ": raise ModNetwork.PROTOCOL, then write the list with -Pwriteids. Gone: " + gone + " New: " + added);
        }
        if (Boolean.getBoolean("actualgenerators.writeFrozenIds")) {
            write(file, now);
            throw new GameTestAssertException("wrote " + now.size() + " forms to " + file + "; a run that writes the list checks nothing");
        }
        if (raised) {
            throw new GameTestAssertException("frozen-wire-forms.txt is not of protocol " + ModNetwork.PROTOCOL + ": write it with -Pwriteids");
        }
        helper.succeed();
    }

    private static List<String> read(Path file) {
        try {
            return Files.exists(file) ? Files.readAllLines(file, StandardCharsets.UTF_8).stream().map(String::strip)
                    .filter(line -> !line.isEmpty() && !line.startsWith("#")).toList() : List.of();
        } catch (IOException failed) {
            throw new GameTestAssertException("could not read " + file + ": " + failed);
        }
    }

    private static void write(Path file, SortedSet<String> forms) {
        try {
            Files.writeString(file, HEADER + PROTOCOL + ModNetwork.PROTOCOL + "\n" + String.join("\n", forms) + "\n", StandardCharsets.UTF_8);
        } catch (IOException failed) {
            throw new GameTestAssertException("could not write " + file + ": " + failed);
        }
    }

    /** Every enum of ours that a world may meet, by its name under our package. */
    static SortedMap<String, Class<?>> enums() {
        SortedMap<String, Class<?>> found = new TreeMap<>();
        for (ModFileScanData.ClassData scanned : ModList.get().getModFileById(ActualGenerators.MODID).getFile().getScanResult().getClasses()) {
            String name = scanned.clazz().getClassName();
            if (isOurs(name) && scanned.parent() != null && scanned.parent().getClassName().equals(Enum.class.getName())) {
                found.put(shortName(name), load(name));
            }
        }
        return found;
    }

    private static boolean isOurs(String name) {
        return name.startsWith(OURS) && LEFT_OUT.stream().noneMatch(name.substring(OURS.length())::startsWith);
    }

    private static SortedSet<String> forms() {
        SortedSet<String> lines = new TreeSet<>();
        Deque<Class<?>> sent = new ArrayDeque<>();
        enums().forEach((name, type) -> lines.add("enum " + name + " " + Arrays.stream(type.getEnumConstants())
                .map(value -> ((Enum<?>) value).name()).collect(Collectors.joining(", "))));
        for (ModFileScanData.ClassData scanned : ModList.get().getModFileById(ActualGenerators.MODID).getFile().getScanResult().getClasses()) {
            String name = scanned.clazz().getClassName();
            if (!isOurs(name) || scanned.parent() == null || !scanned.parent().getClassName().equals(Record.class.getName())) {
                continue;
            }
            Class<?> type = load(name);
            if (Arrays.stream(type.getDeclaredFields()).anyMatch(field -> Modifier.isStatic(field.getModifiers())
                    && StreamCodec.class.isAssignableFrom(field.getType()))) {
                sent.add(type);
            }
        }
        Set<Class<?>> seen = new HashSet<>();
        while (!sent.isEmpty()) {
            Class<?> type = sent.remove();
            if (!seen.add(type)) {
                continue;
            }
            List<String> fields = new ArrayList<>();
            for (RecordComponent field : type.getRecordComponents()) {
                fields.add(field.getName() + ": " + shortName(field.getGenericType().getTypeName()));
                recordsIn(field.getGenericType(), sent);
            }
            // One with no field at all ends at its name: the list is read without the blanks at a line's end.
            lines.add(("record " + shortName(type.getName()) + " " + String.join(", ", fields)).strip());
        }
        return lines;
    }

    private static void recordsIn(Type type, Deque<Class<?>> found) {
        if (type instanceof ParameterizedType generic) {
            Arrays.stream(generic.getActualTypeArguments()).forEach(argument -> recordsIn(argument, found));
        } else if (type instanceof Class<?> plain && plain.isRecord() && plain.getName().startsWith(OURS)) {
            found.add(plain);
        }
    }

    private static Class<?> load(String name) {
        try {
            return Class.forName(name, false, WireFormTests.class.getClassLoader());
        } catch (ClassNotFoundException gone) {
            throw new GameTestAssertException("a class of ours that is not there: " + name);
        }
    }

    private static String shortName(String name) {
        return name.replace(OURS, "");
    }
}
