package dev.symo.actualgenerators.compat.jei;

import dev.symo.actualgenerators.client.BoxPicture;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.recipe.Calculator;
import net.minecraft.client.Minecraft;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The one calculator a controller has, shared by its own page and the strip of every recipe page
 * it runs: a size set on one is the size on the others. Made anew whenever the viewer reads the
 * recipes.
 */
final class Calculators {
    private List<Calculator> all = List.of();

    void read(RecipeManager recipes, HolderLookup.Provider registries) {
        // The pictures belong to the calculators there were: nobody would ever close them.
        Minecraft.getInstance().execute(BoxPicture::forgetAll);
        all = Calculator.all(recipes, registries);
    }

    List<Calculator> all() {
        return all;
    }

    /** Null for a controller a pack took the recipe of out. */
    @Nullable Calculator of(Block controller) {
        for (Calculator calculator : all) {
            if (calculator.block() == controller) {
                return calculator;
            }
        }
        return null;
    }

    static @Nullable MultiblockPlan plan(@Nullable Calculator calculator) {
        return calculator == null ? null : calculator.plan();
    }
}
