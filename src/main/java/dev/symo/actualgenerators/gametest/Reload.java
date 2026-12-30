package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.RecipeManager;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** What {@code /reload} does to machines at work: every pack is read again, and what hung on the recipes or tags of before is stale. */
final class Reload {
    private Reload() {
    }

    /** The command itself, once in a test that plays so many ticks: a good third in, and in the middle of a round. */
    static void once(ServerLevel level, int tick, int ofTicks) {
        if (tick != ofTicks / 3 + 37) {
            return;
        }
        MinecraftServer server = level.getServer();
        RecipeManager before = server.getRecipeManager();
        long began = System.nanoTime();
        // On the server's own thread it waits until all of it is done.
        server.reloadResources(server.getPackRepository().getSelectedIds()).join();
        ActualGenerators.LOGGER.info("[random] /reload took {} ms", (System.nanoTime() - began) / 1_000_000);
        if (server.getRecipeManager() == before) {
            throw new GameTestAssertException("the rig: nothing was loaded again");
        }
    }

    /** The part of it a machine's caches hang on, for every round: another recipe manager with the same recipes in it. */
    static void recipes(ServerLevel level) {
        RecipeManager again = new RecipeManager(level.registryAccess());
        again.replaceRecipes(level.getRecipeManager().getRecipes());
        swap(level.getServer(), again);
    }

    static void swap(MinecraftServer server, RecipeManager recipes) {
        try {
            Method held = MinecraftServer.class.getMethod("getServerResources");
            Object resources = held.invoke(server);
            Method managers = resources.getClass().getDeclaredMethod("managers");
            managers.setAccessible(true);
            Field field = ReloadableServerResources.class.getDeclaredField("recipes");
            field.setAccessible(true);
            field.set(managers.invoke(resources), recipes);
        } catch (ReflectiveOperationException changed) {
            throw new GameTestAssertException("the rig: " + changed);
        }
        if (server.getRecipeManager() != recipes) {
            throw new GameTestAssertException("the rig: the recipes were not exchanged");
        }
    }
}
