package dev.symo.actualgenerators.compat.jei;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.recipe.RecipePage;
import dev.symo.actualgenerators.recipe.Worth;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;

/** The pages of a machine that eats things: what each is worth to it ({@link Worth}). */
public class WorthCategory extends PageCategory<Worth> {
    public static final RecipeType<Worth> ANNIHILATION = type("annihilation");
    public static final RecipeType<Worth> PHOTOVORE = type("photovore");
    public static final RecipeType<Worth> COMBUSTOR = type("combustor");
    public static final RecipeType<Worth> FUEL = type("blast_fuel");
    public static final RecipeType<Worth> BRINE = type("brine");

    public WorthCategory(IGuiHelper helper, RecipeType<Worth> type, Component title, ItemLike icon) {
        super(helper, type, title, icon, type == BRINE ? RecipePage.GAUGED : RecipePage.SHORT);
    }

    private static RecipeType<Worth> type(String path) {
        return RecipeType.create(ActualGenerators.MODID, path, Worth.class);
    }

    @Override
    protected RecipePage lay(Worth worth) {
        return worth.page();
    }

    @Override
    protected void fill(Worth worth, Cells cells) {
        if (!worth.items().isEmpty()) {
            cells.items(worth.items());
        }
        if (!worth.left().isEmpty()) {
            cells.items(worth.left());
        }
        if (!worth.fluid().isEmpty()) {
            cells.fluids(java.util.List.of(worth.fluid()));
        }
    }

    @Override
    public ResourceLocation getRegistryName(Worth worth) {
        return ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, worth.name());
    }
}
