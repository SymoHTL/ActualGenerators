package dev.symo.actualgenerators.compat.jei;

import java.util.List;

import net.minecraft.client.renderer.Rect2i;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

import mezz.jei.api.gui.handlers.IGuiContainerHandler;

import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.menu.MachineLayout;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModRecipes;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Teaches JEI about the recipes only this mod's machines can run.
 *
 * <p>Loaded by JEI itself, so nothing here runs when JEI is absent — which is why the mod has no
 * hard dependency on it.
 */
@JeiPlugin
public class ActualGeneratorsJeiPlugin implements IModPlugin {
    private static final ResourceLocation UID =
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "jei");

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new CrushingCategory(registration.getJeiHelpers().getGuiHelper()));
        registration.addRecipeCategories(new BlastSmeltingCategory(registration.getJeiHelpers().getGuiHelper()));
        for (ChemicalRecipe.Kind kind : ChemicalRecipe.Kind.values()) {
            registration.addRecipeCategories(new ChemicalCategory(registration.getJeiHelpers().getGuiHelper(), kind));
        }
    }

    /**
     * Dragging an ingredient out of JEI onto a filter slot is how a filter gets filled, and the
     * bay off a window's right edge is ours, not JEI's.
     *
     * <p>JEI lays its item list from {@code guiLeft + xSize} rightwards, which is exactly where a
     * tab in the bay stands ({@link MachineLayout#BAY_WIDTH}: the controller's Build tab, the
     * pad's export and import tabs). Undeclared, JEI draws over it and swallows the click — a
     * button that does nothing and says nothing. Every window of ours reserves the strip.
     */
    @Override
    public void registerGuiHandlers(mezz.jei.api.registration.IGuiHandlerRegistration registration) {
        registration.addGhostIngredientHandler(dev.symo.actualgenerators.client.FilterScreen.class,
                new FilterGhostHandler());
        registration.addGhostIngredientHandler(dev.symo.actualgenerators.client.LogicPadScreen.class,
                new PadFilterGhostHandler());
        bay(registration, dev.symo.actualgenerators.client.MachineScreen.class);
        bay(registration, dev.symo.actualgenerators.client.LogicPadScreen.class);
        bay(registration, dev.symo.actualgenerators.client.FilterScreen.class);
    }

    private static <T extends AbstractContainerScreen<?>> void bay(
            mezz.jei.api.registration.IGuiHandlerRegistration registration, Class<T> screen) {
        registration.addGuiContainerHandler(screen, new IGuiContainerHandler<T>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(T gui) {
                List<Rect2i> areas = new java.util.ArrayList<>();
                areas.add(new Rect2i(gui.getGuiLeft() + gui.getXSize(), gui.getGuiTop(),
                        MachineLayout.BAY_WIDTH, gui.getYSize()));
                if (gui instanceof dev.symo.actualgenerators.client.MachineScreen<?> machine && machine.isSidePanelOpen()) {
                    // The side panel and its one-pixel border, while it is out.
                    MachineLayout.Box panel = machine.getMenu().sidePanel();
                    areas.add(new Rect2i(gui.getGuiLeft() + panel.x() - 1, gui.getGuiTop() + panel.y() - 1,
                            panel.width() + 2, panel.height() + 2));
                }
                if (gui instanceof dev.symo.actualgenerators.client.MachineScreen<?> machine && machine.isUpgradePanelOpen()) {
                    // And the upgrade panel off the left edge, the same.
                    MachineLayout.Box panel = machine.getMenu().upgradePanel();
                    areas.add(new Rect2i(gui.getGuiLeft() + panel.x() - 1, gui.getGuiTop() + panel.y() - 1,
                            panel.width() + 2, panel.height() + 2));
                }
                return areas;
            }
        });
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        registration.addRecipes(CrushingCategory.TYPE,
                level.getRecipeManager().getAllRecipesFor(ModRecipes.CRUSHING.get()));
        registration.addRecipes(BlastSmeltingCategory.TYPE,
                level.getRecipeManager().getAllRecipesFor(ModRecipes.BLAST_SMELTING.get()));
        for (ChemicalRecipe.Kind kind : ChemicalRecipe.Kind.values()) {
            registration.addRecipes(ChemicalCategory.type(kind), level.getRecipeManager().getAllRecipesFor(kind.type()));
        }

        // The items whose point is not obvious from a recipe.
        for (var crystal : ModItems.fluxCrystals()) {
            registration.addItemStackInfo(crystal.get().getDefaultInstance(),
                    Component.translatable("jei.actualgenerators.flux_crystal"));
        }
        registration.addItemStackInfo(ModItems.LINKING_TOOL.get().getDefaultInstance(),
                Component.translatable("jei.actualgenerators.linking_tool"));
        registration.addItemStackInfo(ModItems.FILTER.get().getDefaultInstance(),
                Component.translatable("jei.actualgenerators.filter"));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(ModBlocks.RESONANCE_CRUSHER.get(), CrushingCategory.TYPE);
        registration.addRecipeCatalyst(ModBlocks.CRUDE_BLAST_FURNACE.get(), BlastSmeltingCategory.TYPE);
        // The page's heat line says which furnace a recipe needs: 1 the crude one, 2 and 3 this one's coils.
        registration.addRecipeCatalyst(ModBlocks.ELECTRIC_BLAST_FURNACE.get(), BlastSmeltingCategory.TYPE);
        registration.addRecipeCatalyst(ModBlocks.REFINERY.get(), ChemicalCategory.REFINING);
        registration.addRecipeCatalyst(ModBlocks.CHEMICAL_REACTOR.get(), ChemicalCategory.REACTING);
    }
}
