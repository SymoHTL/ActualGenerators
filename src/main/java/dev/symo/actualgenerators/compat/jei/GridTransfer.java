package dev.symo.actualgenerators.compat.jei;

import dev.symo.actualgenerators.menu.CraftingAddOnMenu;
import dev.symo.actualgenerators.network.CraftingRecipePayload;
import dev.symo.actualgenerators.registry.ModMenus;
import dev.symo.actualgenerators.storage.CraftingGrid;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * The "+" of a crafting page beside a Depot's crafting grid: it marks what the recipe takes and moves no item, so it works
 * with things missing too. Only the recipe's name is sent, and the server reads its ingredients itself.
 */
final class GridTransfer implements IRecipeTransferHandler<CraftingAddOnMenu, RecipeHolder<CraftingRecipe>> {
    private final IRecipeTransferHandlerHelper helper;

    GridTransfer(IRecipeTransferHandlerHelper helper) {
        this.helper = helper;
    }

    @Override
    public Class<? extends CraftingAddOnMenu> getContainerClass() {
        return CraftingAddOnMenu.class;
    }

    @Override
    public Optional<MenuType<CraftingAddOnMenu>> getMenuType() {
        return Optional.of(ModMenus.CRAFTING_ADD_ON.get());
    }

    @Override
    public RecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() {
        return RecipeTypes.CRAFTING;
    }

    @Override
    public @Nullable IRecipeTransferError transferRecipe(CraftingAddOnMenu menu, RecipeHolder<CraftingRecipe> recipe, IRecipeSlotsView slots, Player player,
                                                         boolean asManyAsGo, boolean isPressed) {
        if (!CraftingGrid.canMark(recipe)) {
            return helper.createUserErrorWithTooltip(Component.translatable("gui.actualgenerators.crafting_add_on.no_grid"));
        }
        if (isPressed) {
            PacketDistributor.sendToServer(new CraftingRecipePayload(menu.containerId, recipe.id()));
        }
        return null;
    }
}
