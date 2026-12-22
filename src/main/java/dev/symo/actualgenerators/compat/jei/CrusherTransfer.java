package dev.symo.actualgenerators.compat.jei;

import dev.symo.actualgenerators.menu.ResonanceCrusherMenu;
import dev.symo.actualgenerators.recipe.CrushingRecipe;
import dev.symo.actualgenerators.registry.ModMenus;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferInfo;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.List;
import java.util.Optional;

/**
 * Which slots of the crusher's window the viewer's "+" fills and out of which: the input, from the
 * player's own. The slots are told by what they are and never by a number, so an upgrade slot
 * added to the window cannot become one of them.
 */
final class CrusherTransfer implements IRecipeTransferInfo<ResonanceCrusherMenu, RecipeHolder<CrushingRecipe>> {
    @Override
    public Class<? extends ResonanceCrusherMenu> getContainerClass() {
        return ResonanceCrusherMenu.class;
    }

    @Override
    public Optional<MenuType<ResonanceCrusherMenu>> getMenuType() {
        return Optional.of(ModMenus.RESONANCE_CRUSHER.get());
    }

    @Override
    public RecipeType<RecipeHolder<CrushingRecipe>> getRecipeType() {
        return CrushingCategory.TYPE;
    }

    @Override
    public boolean canHandle(ResonanceCrusherMenu menu, RecipeHolder<CrushingRecipe> recipe) {
        return true;
    }

    @Override
    public List<Slot> getRecipeSlots(ResonanceCrusherMenu menu, RecipeHolder<CrushingRecipe> recipe) {
        return List.of(menu.getSlot(ResonanceCrusherMenu.INPUT_SLOT));
    }

    @Override
    public List<Slot> getInventorySlots(ResonanceCrusherMenu menu, RecipeHolder<CrushingRecipe> recipe) {
        return menu.slots.stream().filter(slot -> slot.container instanceof Inventory).toList();
    }
}
