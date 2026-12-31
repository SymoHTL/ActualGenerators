package dev.symo.actualgenerators.compat;

import net.neoforged.fml.ModList;

/** Whether there is a list of everything beside our windows, to look a recipe up in and to drag from: no text of ours speaks of one that is not there. */
public final class RecipeViewer {
    private RecipeViewer() {
    }

    public static boolean isThere() {
        return ModList.get().isLoaded("jei");
    }
}
