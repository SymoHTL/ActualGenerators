package dev.symo.actualgenerators.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.locating.IModFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Every language the mod ships, read straight off its own files.
 *
 * <p>A dedicated server loads no mod translations at all — {@code Component.getString()} on a
 * translatable there gives back the key — so the width test reads them itself. All of them, not
 * just English: a line that fits in English and not in Chinese is still a line that overflows,
 * and full-width glyphs are half again as wide ({@link dev.symo.actualgenerators.menu.TextWidth}).
 * Today that is one file; the day somebody sends a translation it is covered without touching
 * this.
 */
final class MachineWindowText {
    private static Map<String, Map<String, String>> cached;

    private MachineWindowText() {
    }

    /** Language code to key-value map, English first. */
    static Map<String, Map<String, String>> languages() {
        if (cached == null) {
            cached = read();
        }
        return cached;
    }

    private static Map<String, Map<String, String>> read() {
        Map<String, Map<String, String>> languages = new LinkedHashMap<>();
        Optional<Path> directory = ModList.get().getModFileById(ActualGenerators.MODID) == null
                ? Optional.empty()
                : Optional.ofNullable(ModList.get().getModFileById(ActualGenerators.MODID).getFile())
                        .map(MachineWindowText::langDirectory);
        if (directory.isPresent()) {
            try (Stream<Path> files = Files.list(directory.get())) {
                files.filter(path -> path.getFileName().toString().endsWith(".json"))
                        .sorted()
                        .forEach(path -> languages.put(name(path.getFileName().toString()), parse(path)));
            } catch (IOException failed) {
                throw new GameTestAssertException("cannot read the mod's language files: " + failed);
            }
        }
        if (languages.isEmpty()) {
            // Nothing found through the mod file: fall back to the one on the classpath.
            languages.put("en_us", classpath());
        }
        return languages;
    }

    private static Path langDirectory(IModFile file) {
        Path path = file.findResource("assets/" + ActualGenerators.MODID + "/lang");
        return Files.isDirectory(path) ? path : null;
    }

    private static String name(String fileName) {
        return fileName.substring(0, fileName.length() - ".json".length());
    }

    private static Map<String, String> parse(Path path) {
        try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return entries(JsonParser.parseReader(reader));
        } catch (IOException failed) {
            throw new GameTestAssertException("cannot read " + path + ": " + failed);
        }
    }

    private static Map<String, String> classpath() {
        String resource = "/assets/" + ActualGenerators.MODID + "/lang/en_us.json";
        try (InputStream stream = MachineWindowText.class.getResourceAsStream(resource)) {
            if (stream == null) {
                throw new GameTestAssertException("no " + resource + " to measure windows against");
            }
            return entries(JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)));
        } catch (IOException failed) {
            throw new GameTestAssertException("cannot read " + resource + ": " + failed);
        }
    }

    private static Map<String, String> entries(JsonElement json) {
        Map<String, String> entries = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject().entrySet()) {
            if (entry.getValue().isJsonPrimitive()) {
                entries.put(entry.getKey(), entry.getValue().getAsString());
            }
        }
        return entries;
    }

    /** Kept so an empty file reads as an empty language rather than a crash. */
    private static Map<String, String> empty(JsonObject ignored) {
        return Map.of();
    }
}
