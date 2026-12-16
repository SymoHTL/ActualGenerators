package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.locating.IModFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Every window class the mod ships, read off its own files.
 *
 * <p>So a test about windows covers the next one somebody writes without being edited. The same
 * trick {@link MachineWindowText} uses for the language files: in development the mod "file" is a
 * directory of classes, in a jar it is the jar.
 */
final class MenuClasses {
    private static List<Class<?>> cached;

    private MenuClasses() {
    }

    static List<Class<?>> all() {
        if (cached == null) {
            cached = read();
        }
        return cached;
    }

    private static List<Class<?>> read() {
        List<Class<?>> menus = new ArrayList<>();
        IModFile file = ModList.get().getModFileById(ActualGenerators.MODID) == null
                ? null
                : ModList.get().getModFileById(ActualGenerators.MODID).getFile();
        Path directory = file == null ? null : file.findResource("dev/symo/actualgenerators/menu");
        if (directory == null || !Files.isDirectory(directory)) {
            throw new GameTestAssertException("no menu package to walk");
        }
        try (Stream<Path> files = Files.list(directory)) {
            files.map(path -> path.getFileName().toString())
                    .filter(name -> name.endsWith(".class") && !name.contains("$"))
                    .sorted()
                    .forEach(name -> {
                        Class<?> found = load("dev.symo.actualgenerators.menu."
                                + name.substring(0, name.length() - ".class".length()));
                        if (found != null && AbstractContainerMenu.class.isAssignableFrom(found)) {
                            menus.add(found);
                        }
                    });
        } catch (IOException failed) {
            throw new GameTestAssertException("cannot walk the menu package: " + failed);
        }
        if (menus.isEmpty()) {
            throw new GameTestAssertException("no windows found to check");
        }
        return List.copyOf(menus);
    }

    private static Class<?> load(String name) {
        try {
            return Class.forName(name, false, MenuClasses.class.getClassLoader());
        } catch (ClassNotFoundException | NoClassDefFoundError missing) {
            return null;
        }
    }
}
